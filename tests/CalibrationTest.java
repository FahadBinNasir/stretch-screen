package io.fahad.stretch;

public final class CalibrationTest {
    public static void main(String[] args) {
        for (int w : new int[]{1080,2400}) {
            int h = 3480-w;
            CalibrationMap m = new CalibrationMap(w,h,3);
            assert !m.aligned();
            assert m.x(4)==w/2f && m.y(4)==h/2f;
            for (int i=0; i<5; i++) m.record(m.x(i)+3,m.y(i)+4);
            assert m.aligned() && m.maxError==5;
            m = new CalibrationMap(w,h,3);
            for (int i=0; i<5; i++) m.record(m.x(i)+(i==0 ? 55 : 0),m.y(i));
            assert m.complete() && !m.aligned();
        }
        assert CalibrationMap.projectedX(200,100,110)==210;
        assert CalibrationMap.projectedX(0,100,150)==-15;
        assert CalibrationMap.projectedX(100,100,110)==100;
        System.out.println("Calibration tests passed");
    }
}
