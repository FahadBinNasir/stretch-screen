package io.fahad.stretch;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A single display transaction. Persist plan() before calling apply(). */
final class Display {
    interface WindowManager { String run(String kind, String value) throws IOException; }
    private final WindowManager wm;
    // Only undo attempted writes when a transaction fails during preflight.
    private boolean wroteSize, wroteDensity;
    private static final String SIZE = "size", DPI = "density";
    private static final String DIM = "[1-9][0-9]{2,4}x[1-9][0-9]{2,4}";
    private static final String DENSITY = "[1-9][0-9]{1,3}";

    Display(WindowManager wm) { this.wm = wm; }

    private static final class State {
        final String physical, override;
        State(String physical, String override) {
            this.physical = physical;
            this.override = override;
        }
        String value() { return override.equals("reset") ? physical : override; }
        boolean same(State other) {
            return physical.equals(other.physical) && override.equals(other.override);
        }
    }

    private static State parse(String kind, String text) throws IOException {
        String format = SIZE.equals(kind) ? DIM : DENSITY;
        Matcher match = Pattern.compile("(?m)^(Physical|Override) " + kind + ":\\h*(" + format + ")\\h*$")
                .matcher(text);
        String physical = null, override = null;
        while (match.find()) {
            if ("Physical".equals(match.group(1))) physical = match.group(2);
            else override = match.group(2);
        }
        if (physical == null || (override == null && text.contains("Override ")))
            throw new IOException("Cannot read display " + kind);
        return new State(physical, override == null ? "reset" : override);
    }

    private State read(String kind) throws IOException { return parse(kind, wm.run(kind, null)); }
    static String current(String output) throws IOException { return parse(SIZE, output).value(); }
    static String target(String base, int percent) { return target(base, percent, 100); }

    private static String target(String base, int percent, int quality) {
        if (!base.matches(DIM) || percent < 100 || percent > 115 || quality < 80 || quality > 100)
            throw new IllegalArgumentException("Invalid size, stretch or quality");
        String[] parts = base.split("x");
        int w = Integer.parseInt(parts[0]), h = Integer.parseInt(parts[1]);
        int width = Math.round(w * (float)quality / (w > h ? percent : 100));
        int height = Math.round(h * (float)quality / (w > h ? 100 : percent));
        String result = width + "x" + height;
        if (!result.matches(DIM)) throw new IllegalArgumentException("Resolution too small");
        return result;
    }

    private static final class Plan {
        final State size, density;
        final String nextSize, nextDensity;

        Plan(State size, State density, int percent, int dpi, int quality) {
            if (dpi != 0 && (dpi < 120 || dpi > 640))
                throw new IllegalArgumentException("DPI must be 120–640 or zero");
            this.size = size;
            this.density = density;
            nextSize = target(size.value(), percent, quality);
            nextDensity = dpi == 0 ? density.value() : Integer.toString(dpi);
        }

        static Plan decode(String snapshot) {
            String[] p = snapshot.split(":", -1);
            if (p.length != 10 || !p[0].equals("1") || !p[1].matches(DIM) ||
                    !p[2].matches("reset|" + DIM) || !p[3].matches(DENSITY) ||
                    !p[4].matches("reset|" + DENSITY))
                throw new IllegalArgumentException("Invalid display backup");
            Plan plan = new Plan(new State(p[1], p[2]), new State(p[3], p[4]),
                    Integer.parseInt(p[5]), Integer.parseInt(p[6]), Integer.parseInt(p[7]));
            if (!plan.nextSize.equals(p[8]) || !plan.nextDensity.equals(p[9]))
                throw new IllegalArgumentException("Inconsistent display backup");
            return plan;
        }
    }

    String plan(int percent, int dpi, int quality) throws IOException {
        State size = read(SIZE), density = read(DPI);
        Plan p = new Plan(size, density, percent, dpi, quality);
        return "1:" + size.physical + ":" + size.override + ":" + density.physical + ":" +
                density.override + ":" + percent + ":" + dpi + ":" + quality + ":" +
                p.nextSize + ":" + p.nextDensity;
    }

    private void change(String kind, State original, String next) throws IOException {
        if (!read(kind).same(original)) throw new IOException("Display changed. Try again.");
        if (original.value().equals(next)) return;
        if (SIZE.equals(kind)) wroteSize = true; else wroteDensity = true;
        wm.run(kind, next);
        if (!read(kind).value().equals(next)) throw new IOException("Device refused " + kind);
    }

    void apply(String snapshot) throws IOException {
        wroteSize = wroteDensity = false;
        Plan p = Plan.decode(snapshot);
        if (!read(DPI).same(p.density)) throw new IOException("Density changed. Try again.");
        change(SIZE, p.size, p.nextSize);
        try {
            change(DPI, p.density, p.nextDensity);
        } catch (IOException error) {
            try { if (wroteSize) undo(SIZE, p.size, p.nextSize); }
            catch (IOException failure) { error.addSuppressed(failure); }
            throw error;
        }
    }

    private void undo(String kind, State original, String next) throws IOException {
        if (next.equals(original.value())) return;
        State now = read(kind);
        if (!now.physical.equals(original.physical) || !now.override.equals(next)) return;
        wm.run(kind, original.override);
        if (!read(kind).same(original)) throw new IOException("Could not restore " + kind);
    }

    void restore(String snapshot) throws IOException { restore(snapshot, false); }

    void restore(String snapshot, boolean attemptedOnly) throws IOException {
        Plan p = Plan.decode(snapshot);
        IOException failure = null;
        try { if (!attemptedOnly || wroteDensity) undo(DPI, p.density, p.nextDensity); }
        catch (IOException e) { failure = e; }
        try { if (!attemptedOnly || wroteSize) undo(SIZE, p.size, p.nextSize); }
        catch (IOException e) {
            if (failure == null) throw e;
            failure.addSuppressed(e);
        }
        if (failure != null) throw failure;
    }
}
