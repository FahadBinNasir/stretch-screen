package io.fahad.stretch;

public final class RecoveryTest {
    public static void main(String[] args) {
        VolumeGesture taps = new VolumeGesture();
        assert !taps.tap(0);
        assert !taps.tap(0);
        assert !taps.tap(500);
        assert taps.tap(1200);
        assert !taps.tap(1300);
        assert !taps.tap(3000);
        assert !taps.tap(3250);
        assert taps.tap(3500);
        assert !taps.tap(4000);
        assert !taps.tap(4200);
        taps.reset();
        assert !taps.tap(4400);
        System.out.println("Volume recovery gesture tests passed");
    }
}
