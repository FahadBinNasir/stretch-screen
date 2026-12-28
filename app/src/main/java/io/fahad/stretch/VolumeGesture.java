package io.fahad.stretch;

/** Three distinct taps within a 1.2 second rolling window. */
final class VolumeGesture {
    private long first = -1, second = -1;
    void reset() { first = second = -1; }

    boolean tap(long now) {
        if (now < 0 || now == second) return false;
        if (now < second) reset();
        if (first >= 0 && now - first <= 1200) {
            reset();
            return true;
        }
        first = second;
        second = now;
        return false;
    }
}
