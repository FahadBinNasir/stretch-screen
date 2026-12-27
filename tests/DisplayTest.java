package io.fahad.stretch;
public final class DisplayTest {
    static class Fake implements Display.WindowManager {
        String override;
        public String run(String size) {
            if (size != null) override = size.equals("reset") ? null : size;
            return "Physical size: 1080x2400\n" + (override == null ? "" : "Override size: "+override+"\n");
        }
    }
    public static void main(String[] args) throws Exception {
        Fake f = new Fake();
        Display display = new Display(f);
        display.preview(110);
        assert f.override.equals("1080x2182");
        display.restore();
        assert f.override == null;
        f.override = "2100x1000";
        display.preview(105);
        assert f.override.equals("2000x1000");
        display.restore();
        assert f.override.equals("2100x1000");
        display.preview(115);
        f.override = "1920x1080";
        display.restore();
        assert f.override.equals("1920x1080");
        try { display.preview(130); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { assert !display.active(); }
        try { Display.current("Unavailable"); throw new AssertionError(); }
        catch (java.io.IOException expected) {}
        System.out.println("Display tests passed");
    }
}
