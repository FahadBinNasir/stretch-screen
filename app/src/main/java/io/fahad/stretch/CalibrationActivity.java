package io.fahad.stretch;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

public final class CalibrationActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(0xff101414);
        root.addView(new Grid());
        setContentView(root);
    }

    private final class Grid extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int percent = Math.max(100, Math.min(115, getIntent().getIntExtra("percent", 110)));
        private final float[] tx = new float[CalibrationMap.COUNT], ty = new float[CalibrationMap.COUNT];
        private CalibrationMap map;
        private float unit;
        private static final int LIME = 0xffbafa54, GREY = 0xffc2d3cb;

        Grid() {
            super(CalibrationActivity.this);
            setClickable(true);
            setFocusable(true);
            paint.setTextAlign(Paint.Align.CENTER);
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            if (w <= 0 || h <= 0) return;
            float density = getResources().getDisplayMetrics().density;
            unit = Math.min(density, Math.min(w / 340f, h / 320f));
            map = new CalibrationMap(w, h, density);
            describe();
        }

        private void describe() {
            setContentDescription(map.complete() ? result() + ". Tap to retry." :
                "Touch target " + (map.count() + 1) + " of 5. " +
                new String[]{"Top left", "Top right", "Bottom right", "Bottom left", "Center"}[map.count()]);
        }

        private String result() {
            return (map.aligned() ? "Within tolerance" : "Check alignment") +
                "  /  max error " + Math.round(map.maxError) + " px";
        }

        private void label(Canvas canvas, String text, float y, int color, float size) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            paint.setTextSize(size * unit);
            float width = paint.measureText(text);
            if (width > getWidth() * .85f) paint.setTextSize(paint.getTextSize() * getWidth() * .85f / width);
            canvas.drawText(text, getWidth() / 2f, y, paint);
        }

        @Override protected void onDraw(Canvas c) {
            if (map == null) return;
            float w = getWidth(), h = getHeight(), x = w / 2, y = h / 2;
            paint.setColor(0xff263331);
            paint.setStrokeWidth(1);
            for (int i=1; i<12; i++) {
                c.drawLine(w*i/12,0,w*i/12,h,paint);
                c.drawLine(0,h*i/12,w,h*i/12,paint);
            }
            label(c, map.complete() ? result() : "Tap the green ring  /  " + (map.count()+1) + " of 5",
                y-87*unit, map.complete() && !map.aligned() ? 0xffffae70 : LIME, 19);
            label(c, (map.complete() ? "Tap to retry" : "Aim for the center") +
                "  ·  tolerance " + Math.round(map.tolerance) + " px", y-63*unit, GREY, 13);
            if (!map.complete()) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(3*unit);
                paint.setColor(LIME);
                c.drawCircle(map.x(map.count()),map.y(map.count()),map.tolerance,paint);
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(map.x(map.count()),map.y(map.count()),2*unit,paint);
            }
            for (int i=0; i<map.count(); i++) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2*unit);
                paint.setColor(GREY);
                c.drawCircle(map.x(i),map.y(i),map.tolerance,paint);
                paint.setColor(Math.hypot(tx[i]-map.x(i),ty[i]-map.y(i)) > map.tolerance ? 0xffff7351 : LIME);
                c.drawLine(tx[i],ty[i],map.x(i),map.y(i),paint);
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(tx[i],ty[i],4*unit,paint);
            }
            float r = 17*unit, cy = y+56*unit;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2*unit);
            paint.setColor(GREY);
            c.drawCircle(x-76*unit,cy,r,paint);
            float center = x+76*unit;
            paint.setColor(LIME);
            c.drawOval(new RectF(CalibrationMap.projectedX(center-r,center,percent),cy-r,
                    CalibrationMap.projectedX(center+r,center,percent),cy+r),paint);
            label(c,"100%    →    "+percent+"%",cy+4*unit,GREY,12);
            label(c,"Local preview only · global projection unavailable",y+94*unit,GREY,12);
            android.view.Display screen = getDisplay();
            String mode = screen == null ? "No display" : screen.getMode().getPhysicalWidth()+"×"+
                screen.getMode().getPhysicalHeight()+" panel";
            String state = isInMultiWindowMode() ? "Split view · retest full screen" :
                    screen == null || screen.getDisplayId() != 0 ? "Use primary display" :
                    "Logical size fallback · Android " + Build.VERSION.SDK_INT + " API";
            label(c,mode+"  /  "+getWidth()+"×"+getHeight()+" window",y+110*unit,GREY,12);
            label(c,state,y+126*unit,GREY,12);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP && map != null) {
                if (map.complete()) map = new CalibrationMap(getWidth(),getHeight(),getResources().getDisplayMetrics().density);
                else {
                    tx[map.count()] = event.getX();
                    ty[map.count()] = event.getY();
                    map.record(event.getX(), event.getY());
                }
                describe();
                invalidate();
                performClick();
            }
            return true;
        }

        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
