package io.fahad.stretch;

/** Coordinates are relative to the visible client area, never physical screen pixels. */
final class CalibrationMap {
    static final int COUNT = 5;
    private static final float[] X = {0, 1, 1, 0, .5f}, Y = {0, 0, 1, 1, .5f};
    private final int width, height;
    private final float margin;
    final float tolerance;
    private int index;
    float maxError;

    CalibrationMap(int width, int height, float density) {
        if (width <= 0 || height <= 0 || !Float.isFinite(density) || density <= 0) throw new IllegalArgumentException();
        this.width = width;
        this.height = height;
        float shorter = Math.min(width, height);
        margin = Math.min(36f * density, shorter * .15f);
        tolerance = Math.min(18f * density, shorter * .075f);
    }

    float x(int i) { return margin + X[i] * (width - margin * 2); }
    float y(int i) { return margin + Y[i] * (height - margin * 2); }
    int count() { return index; }
    boolean complete() { return index == COUNT; }
    boolean aligned() { return complete() && maxError <= tolerance; }
    void record(float x, float y) {
        if (complete()) throw new IllegalStateException();
        float error = (float)Math.hypot(x - x(index), y - y(index));
        maxError = Math.max(maxError, error);
        index++;
    }

    static float projectedX(float x, float center, int percent) {
        return center + (x - center) * Math.max(100, Math.min(115, percent)) / 100f;
    }
}
