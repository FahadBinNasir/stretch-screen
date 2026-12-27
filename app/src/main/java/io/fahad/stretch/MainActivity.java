package io.fahad.stretch;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import rikka.shizuku.Shizuku;
import static io.fahad.stretch.DisplayService.*;

public final class MainActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private IBinder remote;
    private boolean bound;
    private final Shizuku.UserServiceArgs serviceArgs = new Shizuku.UserServiceArgs(
        new ComponentName("io.fahad.stretch", DisplayService.class.getName()))
        .daemon(true).processNameSuffix("display").version(1);
    private TextView status;
    private Button apply, reset;
    private SeekBar slider;
    private Dial dial;
    private boolean active, busy;
    private long until;
    private static final int LIME = 0xffbafa54;

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private final class Dial extends View {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Dial() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            float x = getWidth()/2f, y = getHeight()/2f + dp(12);
            float r = Math.min(x - dp(15), y - dp(24));
            RectF bounds = new RectF(x-r,y-r,x+r,y+r);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(12));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xff343e3d);
            c.drawArc(bounds,135,270,false,paint);
            paint.setColor(LIME);
            c.drawArc(bounds,135,270*(slider.getProgress()+1)/15f,false,paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(dp(38));
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextAlign(Paint.Align.CENTER);
            String value = String.format(java.util.Locale.US,"%.2f×",(101+slider.getProgress())/100.0);
            c.drawText(value,x,y+dp(10),paint);
        }
    }

    private final ServiceConnection connection = new ServiceConnection() {
        public void onServiceConnected(ComponentName n, IBinder service) {
            remote = service;
            request(STATUS);
        }
        public void onServiceDisconnected(ComponentName n) {
            remote = null;
            status.setText("Connection lost. Reconnect Shizuku to check the display.");
            update();
        }
    };
    private final Shizuku.OnRequestPermissionResultListener permission = (id,result) -> {
        if (result == PackageManager.PERMISSION_GRANTED) connect();
        else status.setText("Permission denied. No change made.");
    };
    private void connect() {
        try {
            if (!Shizuku.pingBinder()) {
                status.setText("Start Shizuku, then tap Connect again.");
                return;
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1);
                return;
            }
            Shizuku.bindUserService(serviceArgs, connection);
            bound = true;
            status.setText("Connecting…");
        } catch (RuntimeException e) { status.setText("Could not connect. Check Shizuku permissions."); }
    }

    private void update() {
        apply.setEnabled(!busy);
        reset.setEnabled(!busy && active && remote != null);
        slider.setEnabled(!busy && !active);
        apply.setText(remote == null ? "Connect Shizuku" : !active ? "Try for 15 seconds" :
            until != 0 ? "Keep this size" : "Profile active");
        if (active && until == 0 && remote != null) apply.setEnabled(false);
    }
    private void request(int action) {
        if (busy || remote == null) return;
        busy = true;
        update();
        int percent = 101 + slider.getProgress();
        IBinder service = remote;
        worker.execute(() -> {
            Parcel data = Parcel.obtain(), reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(TOKEN);
                data.writeInt(percent);
                if (!service.transact(action,data,reply,0)) throw new RemoteException();
                reply.readException();
                String error = reply.readString();
                boolean on = reply.readInt() == 1;
                long deadline = reply.readLong();
                int factor = reply.readInt();
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    busy = false;
                    active = on;
                    if (on) slider.setProgress(factor - 101);
                    until = deadline;
                    update();
                    status.setText(!error.isEmpty() ? error : !on ? "Ready. Changes affect all apps." :
                        deadline == 0 ? "Size kept. Restore when you finish." : "Temporary change. Restores automatically in 15 seconds.");
                    if (deadline != 0) status.postDelayed(() -> {
                        if (!isDestroyed() && until == deadline) request(STATUS);
                    }, Math.max(1000,deadline-SystemClock.elapsedRealtime()+500));
                });
            } catch (Exception e) {
                runOnUiThread(() -> { busy = false; remote = null; update();
                    status.setText("Reconnect to check the display."); });
            } finally { data.recycle(); reply.recycle(); }
        });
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
        slider.setMax(14);
        slider.setProgress(9);
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(LIME));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
            public void onProgressChanged(SeekBar bar,int i,boolean user) {
                dial.invalidate();
                bar.setContentDescription("Stretch " + (i+1) + " percent");
            }
        });
        slider.setContentDescription("Stretch 10 percent");
        column.addView(slider,-1,dp(48));
        LinearLayout presets = new LinearLayout(this);
        for (int n : new int[]{5,10,15}) {
            Button b = button("+"+n+"%");
            b.setOnClickListener(v -> { if (slider.isEnabled()) slider.setProgress(n-1); });
            presets.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));
        }
        column.addView(presets);
        status = label("Connect to preview a system-wide change. Other apps may resize or restart.",15,0xffc5cfcc);
        column.addView(status);
        apply = button("");
        apply.setTextColor(Color.BLACK);
        apply.setBackgroundTintList(android.content.res.ColorStateList.valueOf(LIME));
        apply.setOnClickListener(v -> { if (remote == null) connect(); else request(active ? KEEP : PREVIEW); });
        column.addView(apply,-1,dp(58));
        reset = button("Restore previous size");
        reset.setOnClickListener(v -> request(RESTORE));
        column.addView(reset,-1,dp(54));
        column.addView(label("If the service stops, use a trusted computer with USB debugging to run adb shell wm size reset.",14,0xffacb7b5));
        setContentView(scroll);
        Shizuku.addRequestPermissionResultListener(permission);
        update();
    }
    @Override protected void onResume() {
        super.onResume();
        if (remote != null) request(STATUS);
    }
    @Override protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permission);
        if (bound && Shizuku.pingBinder()) {
            try { Shizuku.unbindUserService(serviceArgs, connection, false); }
            catch (RuntimeException ignored) { /* Service already stopped. */ }
        }
        worker.shutdown();
        super.onDestroy();
    }
}
