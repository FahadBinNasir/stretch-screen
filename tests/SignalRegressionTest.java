package io.fahad.stretch;

import java.util.ArrayList;
import java.util.List;

/** No Android hardware required. Run with the project's verify.ps1. */
public final class SignalRegressionTest {
    static final long NOW = 7_000_000_000L;
    static final List<String> failures = new ArrayList<>();
    static int checks;

    private static void check(boolean pass, String message) {
        checks++;
        if (!pass) failures.add(message);
    }

    private static String series(int hz, String prefix, String suffix) {
        StringBuilder rows = new StringBuilder("16666667\n");
        for (int i = 0; i <= hz; i++) {
            long t = NOW - i * 1_000_000_000L / hz;
            rows.append(prefix).append('\t').append(t).append(' ').append(suffix).append('\n');
        }
        return rows.toString();
    }

    public static void main(String[] args) {
        String layer = "SurfaceView[com.game.play/Main]#389";
        String others = "SurfaceView[com.game.play.beta/Main]\nSurfaceView[org.com.game.play/Main]";
        check(layer.equals(Frames.layer(others+"\n"+layer,"com.game.play")), "exact package boundaries");
        check(Frames.layer(layer+"\n"+layer+"(BLAST)","com.game.play")==null, "ambiguous layer");
        check(Frames.layer(others,"com.game.play")==null, "prefix and suffix excluded");
        check(Frames.layer(layer,"") == null, "empty package");
        for (int hz : new int[]{15,24,30,45,60,90,120}) {
            String timing = series(hz, "1","1");
            check(Frames.fps(timing+timing,NOW)==hz, "duplicate/reversed rows at "+hz);
            check(Frames.fps(timing,NOW+301_000_000L)==0, "stale at "+hz);
            check(Frames.fps(timing,NOW-1_100_000_000L)==0, "future at "+hz);
        }
        check(Frames.fps(series(60,"bad","bad"),NOW)==0,"non-numeric timing columns");
        check(Frames.fps(series(60,"1","invalid"),NOW)==0,"invalid third column");
        check(Frames.fps(series(600,"1","1"),NOW)==0,"implausible rate");

        for (int w : new int[]{240,320,1080,2400}) {
            for (int h : new int[]{280,480,1080,2400}) {
                for (float density : new float[]{0.75f,1,2,3,4}) {
                    CalibrationMap grid = new CalibrationMap(w,h,density);
                    for (int i=0; i<CalibrationMap.COUNT; i++) {
                        float x=grid.x(i), y=grid.y(i), r=grid.tolerance;
                        check(x>=r && y>=r && x+r<=w && y+r<=h,"target in viewport");
                        grid.record(x,y);
                    }
                    check(grid.aligned(), "exact center taps");
                    CalibrationMap miss = new CalibrationMap(w,h,density);
                    for (int i=0; i<CalibrationMap.COUNT; i++) {
                        miss.record(miss.x(i)+(i==1 ? miss.tolerance+1 : 0),miss.y(i));
                    }
                    check(!miss.aligned() && miss.complete(), "one miss persists");
                }
            }
        }
        for (float density : new float[]{Float.NaN,Float.POSITIVE_INFINITY}) {
            boolean rejected=false;
            try { new CalibrationMap(320,640,density); }
            catch (IllegalArgumentException e) { rejected=true; }
            check(rejected,"non-finite density "+density);
        }
        System.out.println("Signal checks: "+checks+", failed: "+failures.size());
        if (!failures.isEmpty()) throw new AssertionError(failures);
    }
}
