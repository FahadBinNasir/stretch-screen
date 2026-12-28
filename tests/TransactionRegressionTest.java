package io.fahad.stretch;

import java.io.IOException;
import java.util.Objects;

/** Tests coordinator-style recovery after a simulated binder/WM interruption.
 * No Android runtime or device display changes are involved. */
public final class TransactionRegressionTest {
    static final class Device implements Display.WindowManager {
        String size, density;
        int call, fail, writes;
        boolean late;
        Device(boolean overridden) {
            if (overridden) { size = "1000x2200"; density = "390"; }
        }
        public String run(String axis, String value) throws IOException {
            boolean sizeAxis = axis.equals("size");
            if (!sizeAxis && !axis.equals("density")) throw new AssertionError(axis);
            boolean fault = ++call == fail;
            if (fault && !late) throw new IOException("Request failed");
            if (value != null) {
                writes++;
                String v = value.equals("reset") ? null : value;
                if (sizeAxis) size = v; else density = v;
            }
            if (fault) throw new IOException("Reply lost");
            String override = sizeAxis ? size : density;
            return "Physical " + axis + ": " + (sizeAxis ? "1080x2400" : "420") + "\r\n"
                + (override == null ? "" : "Override " + axis + ": " + override + "\r\n");
        }
        void check(Device other) {
            if (!Objects.equals(size, other.size) || !Objects.equals(density, other.density))
                throw new AssertionError("Unexpected final state " + size + ", " + density);
        }
    }

    static int inject(boolean overridden, boolean duringRestore, boolean late) throws IOException {
        int failures = 0;
        for (int i=1; i<=50; i++) {
            Device d = new Device(overridden);
            Display display = new Display(d);
            String snapshot = display.plan(110, 350, 90);
            if (duringRestore) display.apply(snapshot);
            d.call = 0;
            d.fail = i;
            d.late = late;
            try {
                if (duringRestore) display.restore(snapshot);
                else display.apply(snapshot);
                if (i > d.call) return failures;
                throw new AssertionError("Lost failure at " + i);
            } catch (IOException expected) {
                failures++;
            }
            // Simulate reloading the persisted snapshot after a service restart.
            new Display(d).restore(snapshot);
            d.check(new Device(overridden));
            int before = d.writes;
            new Display(d).restore(snapshot);
            assert before == d.writes;
        }
        throw new AssertionError("Unbounded operation");
    }

    public static void main(String[] args) throws Exception {
        int faults = 0, profiles = 0;
        for (boolean overridden : new boolean[]{false,true}) {
            for (boolean late : new boolean[]{false,true}) {
                faults += inject(overridden, true, late);
                faults += inject(overridden, false, late);
            }
            for (int factor=100;factor<=115;factor++) for (int quality=80;quality<=100;quality++)
                for (int dpi : new int[]{0,120,350,640}) {
                    Device d = new Device(overridden);
                    Display display = new Display(d);
                    String snapshot = display.plan(factor,dpi,quality);
                    display.apply(snapshot);
                    if (dpi != 0) assert d.density.equals(Integer.toString(dpi));
                    if (factor==100 && quality==100 && dpi==0) assert d.writes==0;
                    new Display(d).restore(snapshot);
                    d.check(new Device(overridden));
                    profiles++;
                }
        }
        Device d = new Device(true);
        Display display = new Display(d);
        String backup = display.plan(110,350,90);
        display.apply(backup);
        d.density = "335";
        display.restore(backup);
        assert d.density.equals("335") && d.size.equals("1000x2200");
        int before = d.writes;
        for (String invalid : new String[]{"",backup+":extra",backup.replace(":110:",":500:"),backup+"1"}) {
            try { display.restore(invalid); throw new AssertionError("Accepted invalid snapshot"); }
            catch (IllegalArgumentException expected) { assert before==d.writes; }
        }
        System.out.println(profiles+" profile round trips and "+faults+" injected faults passed");
    }
}
