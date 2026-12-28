package io.fahad.stretch;

import java.io.IOException;

public final class DisplayTest {
    static class Fake implements Display.WindowManager {
        String size, dpi;
        boolean reject;
        public String run(String kind, String value) throws IOException {
            boolean dim = kind.equals("size");
            if (value != null) {
                if (!dim && reject) throw new IOException("Rejected");
                if (value.equals("reset")) value = null;
                if (dim) size = value;
                else dpi = value;
            }
            String override = dim ? size : dpi;
            return "Physical " + kind + ": " + (dim ? "1080x2400" : "420") + "\n"
                    + (override == null ? "" : "Override " + kind + ": " + override + "\n");
        }
    }
    public static void main(String[] args) throws Exception {
        Fake f = new Fake();
        Display display = new Display(f);
        String first = display.plan(110, 360, 100);
        display.apply(first);
        assert f.size.equals("1080x2182") && f.dpi.equals("360");
        new Display(f).restore(first);
        assert f.size == null && f.dpi == null;
        f.size = "2100x1000";
        f.dpi = "450";
        String second = display.plan(105, 0, 80);
        display.apply(second);
        assert f.size.equals("1600x800") && f.dpi.equals("450");
        display.restore(second);
        assert f.size.equals("2100x1000");
        String third = display.plan(115, 300, 100);
        display.apply(third);
        f.size = "1920x1080";
        display.restore(third);
        assert f.size.equals("1920x1080") && f.dpi.equals("450");
        try { display.apply(second); throw new AssertionError(); }
        catch (IOException expected) { assert f.size.equals("1920x1080"); }
        f.reject = true;
        try { display.apply(display.plan(110, 350, 90)); throw new AssertionError(); }
        catch (IOException expected) { assert f.size.equals("1920x1080"); }
        for (int[] invalid : new int[][]{{116,0,100},{101,119,100},{100,641,100},{101,0,79}}) {
            try { display.plan(invalid[0],invalid[1],invalid[2]); throw new AssertionError(); }
            catch (IllegalArgumentException expected) {}
        }
        try { display.restore(first + "junk"); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        try { Display.current("Unavailable"); throw new AssertionError(); }
        catch (java.io.IOException expected) {}
        System.out.println("Display tests passed");
    }
}
