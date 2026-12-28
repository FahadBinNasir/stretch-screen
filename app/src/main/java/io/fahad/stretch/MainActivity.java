package io.fahad.stretch;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;

import rikka.shizuku.Shizuku;
import static io.fahad.stretch.DisplayService.*;

public final class MainActivity extends Activity {
    private EditText density;
    private SeekBar quality;
    private TextView qualityLabel;
    private TextView status;
    private Button apply, reset;
    private SeekBar slider;
    private Dial dial;


    private static final int LIME = 0xffbafa54;

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private final class Dial extends View {
        final RectF bounds = new RectF();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Dial() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            float x = getWidth()/2f, y = getHeight()/2f + dp(12);
            float r = Math.min(x - dp(15), y - dp(24));
            bounds.set(x-r,y-r,x+r,y+r);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(12));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xff343e3d);
            c.drawArc(bounds,135,270,false,paint);
            paint.setColor(LIME);
            c.drawArc(bounds,135,270*(slider.getProgress())/15f,false,paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(dp(38));
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextAlign(Paint.Align.CENTER);
            String value = String.format(java.util.Locale.US,"%.2f×",(100+slider.getProgress())/100.0);
            c.drawText(value,x,y+dp(10),paint);
        }
    }

    private final Shizuku.OnRequestPermissionResultListener permission = (id,result) -> {
        if (result == PackageManager.PERMISSION_GRANTED) Coordinator.connect(this,false);
        else status.setText("Permission denied. No change made.");
    };

    private void connect() {
        try {
            if (!Shizuku.pingBinder()) { status.setText("Start Shizuku, then connect again."); return; }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1);
                return;
            }
            Coordinator.connect(this,false);
        } catch (RuntimeException e) { status.setText("Check Shizuku and its permissions."); }
    }

    private void update() {
        boolean linked = Coordinator.connected(), backup = !Recovery.load(this).isEmpty();
        boolean keep = Coordinator.active && Coordinator.until > SystemClock.elapsedRealtime() && !Coordinator.automatic;
        boolean edit = !backup && !Coordinator.active;
        slider.setEnabled(edit);
        density.setEnabled(edit);
        quality.setEnabled(edit);
        reset.setEnabled(!edit);
        apply.setEnabled(!linked || keep || edit);
        apply.setText(!linked ? "Connect Shizuku" : keep ? "Keep this profile" : edit ? "Preview for 15 seconds" : "Profile locked");
        status.setText(!linked && backup ? "Saved recovery available. Reconnect to check the display." : Coordinator.message);
        if (backup) {
            String[] fields = Recovery.load(this).split(":");
            if (fields.length == 10) {
                slider.setProgress(Integer.parseInt(fields[5])-100);
                quality.setProgress(Integer.parseInt(fields[7])-80);
                density.setText(fields[6].equals("0") ? "" : fields[6]);
            }
        }
    }

    private void preview() {
        if (!Coordinator.connected()) { connect(); return; }
        if (Coordinator.active) { Coordinator.request(this,KEEP,0,0,0); return; }
        String value = density.getText().toString().trim();
        int dpi;
        try { dpi = value.isEmpty() ? 0 : Integer.parseInt(value); }
        catch (NumberFormatException e) { density.setError("Use digits only"); return; }
        if (dpi != 0 && (dpi < 120 || dpi > 640)) { density.setError("Use 120–640"); return; }
        apply.setEnabled(false);
        status.setText("Saving original display…");
        Coordinator.request(this,PREVIEW,100+slider.getProgress(),dpi,80+quality.getProgress());
    }

    private TextView label(String text,int size,int color) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setPadding(0,dp(8),0,dp(8));
        return v;
    }
    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff293231));
        return b;
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xff101414);
        scroll.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(24),dp(36),dp(24),dp(40));
        scroll.addView(column);
        column.addView(label("DISPLAY   /   LANDSCAPE",12,LIME));
        column.addView(label("Stretch Screen",32,Color.WHITE));
        dial = new Dial();
        column.addView(dial,-1,dp(224));
        slider = new SeekBar(this);
        slider.setMax(15);
        slider.setProgress(10);
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(LIME));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
            public void onProgressChanged(SeekBar bar,int i,boolean user) {
                dial.invalidate();
                bar.setContentDescription("Stretch " + i + " percent");
            }
        });
        slider.setContentDescription("Stretch 10 percent");
        column.addView(slider,-1,dp(48));
        LinearLayout presets = new LinearLayout(this);
        for (int n : new int[]{5,10,15}) {
            Button b = button("+"+n+"%");
            b.setOnClickListener(v -> { if (slider.isEnabled()) slider.setProgress(n); });
            presets.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));
        }
        column.addView(presets);
        qualityLabel = label("Render size   100%",15,LIME);
        column.addView(qualityLabel);
        quality = new SeekBar(this);
        quality.setMax(20);
        quality.setProgress(20);
        quality.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
            public void onProgressChanged(SeekBar bar,int n,boolean user) {
                qualityLabel.setText("Render size   " + (80+n) + "%");
            }
        });
        column.addView(quality,-1,dp(42));
        density = new EditText(this);
        density.setHint("DPI · blank keeps current density");
        density.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        column.addView(density);
        column.addView(label("Affects all apps. Save your work first.",14,0xffc5cfcc));
        status = label("Connect to preview a system-wide change. Other apps may resize or restart.",15,0xffc5cfcc);
        column.addView(status);
        apply = button("");
        apply.setTextColor(Color.BLACK);
        apply.setBackgroundTintList(android.content.res.ColorStateList.valueOf(LIME));
        apply.setOnClickListener(v -> preview());
        column.addView(apply,-1,dp(58));
        reset = button("Restore previous size");
        reset.setOnClickListener(v -> Coordinator.restore(this));
        column.addView(reset,-1,dp(54));
        column.addView(label("TOOLS",13,LIME));
        add(column,"Touch calibration & preview",v -> startActivity(new Intent(this,CalibrationActivity.class)
            .putExtra("percent",100+slider.getProgress())));
        add(column,"Game profiles",v -> Games.open(this));
        add(column,"Floating dashboard",v -> Dashboard.open(this));
        add(column,"Screen recorder",v -> startActivity(new Intent(this, RecordingActivity.class)));
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            add(column,"Allow recovery notifications",v -> requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7));
        column.addView(label("Press Volume Up three times here to restore. Outside the app, use the Restore display tile or recovery notification.",14,0xffc5cfcc));
        column.addView(label(Build.MANUFACTURER+" "+Build.MODEL+" · Android "+Build.VERSION.RELEASE+
            " · "+getResources().getDisplayMetrics().densityDpi+" dpi",13,0xffa3b1af));
        setContentView(scroll);
        Shizuku.addRequestPermissionResultListener(permission);
        if (Recovery.isRestoreIntent(this,getIntent())) Coordinator.restore(this);
    }

    private void add(LinearLayout column,String text,View.OnClickListener click) {
        Button b=button(text);
        b.setOnClickListener(click);
        column.addView(b,-1,dp(55));
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (Recovery.isRestoreIntent(this,i)) Coordinator.restore(this);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (Recovery.volume(e)) { Coordinator.restore(this); return true; }
        return super.dispatchKeyEvent(e);
    }
    @Override protected void onResume() {
        super.onResume();
        Coordinator.listener = this::update;
        update();
        if (Coordinator.connected()) Coordinator.request(this,STATUS,0,0,0);
    }
    @Override protected void onPause() {
        Coordinator.listener = null;
        Recovery.resetVolume();
        super.onPause();
    }
    @Override protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permission);
        super.onDestroy();
    }
}
