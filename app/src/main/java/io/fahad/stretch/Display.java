package io.fahad.stretch;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Display {
    interface WindowManager { String run(String size) throws IOException; }
    private final WindowManager wm;
    private String original, applied;
    private static final Pattern SIZE = Pattern.compile("(?m)^(Physical|Override) size: (\\d+)x(\\d+)\\s*$");

    Display(WindowManager wm) { this.wm = wm; }

    static String current(String output) throws IOException {
        Matcher m = SIZE.matcher(output);
        String size = null;
        while (m.find()) size = m.group(2) + "x" + m.group(3);
        if (size == null) throw new IOException("Display size unavailable");
        return size;
    }

    static String target(String base, int percent) {
        if (percent < 101 || percent > 115) throw new IllegalArgumentException("Invalid factor");
        String[] parts = base.split("x");
        int w = Integer.parseInt(parts[0]), h = Integer.parseInt(parts[1]);
        // Reduce the long logical axis, leaving physical pixels unchanged.
        if (w > h) w = Math.round(w * 100f / percent);
        else h = Math.round(h * 100f / percent);
        return w + "x" + h;
    }

    boolean active() { return original != null; }
    void preview(int percent) throws IOException {
        if (active()) throw new IOException("Restore the current profile first");
        String output = wm.run(null);
        String base = current(output);
        String next = target(base, percent);
        original = output.contains("Override size:") ? base : "reset";
        applied = next;
        wm.run(next);
        if (!current(wm.run(null)).equals(next)) throw new IOException("Display override rejected");
    }

    void restore() throws IOException {
        if (!active()) return;
        String now = current(wm.run(null));
        if (now.equals(applied)) {
            wm.run(original);
            String result = wm.run(null);
            if (original.equals("reset") ? result.contains("Override size:") : !current(result).equals(original))
                throw new IOException("Check display settings before continuing");
        }
        original = applied = null;
    }
}
