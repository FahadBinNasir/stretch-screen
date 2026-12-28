package io.fahad.stretch;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class DashboardService extends Service implements Runnable {
    private static final String STOP = "io.fahad.stretch.DISMISS_PANEL";
    private static final String CHANNEL = "display-panel";
    private static final int LIME = 0xffbafa54;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager manager;
    private WindowManager.LayoutParams frame;
    private LinearLayout panel, details;
    private TextView handle, stats;
    private boolean attached;
    private static volatile java.lang.ref.WeakReference<DashboardService> current = new java.lang.ref.WeakReference<>(null);

    static void refresh() {
        DashboardService service = current.get();
        if (service != null) service.handler.post(() -> {
            if (current.get() != service) return;
            service.handler.removeCallbacks(service);
            service.run();
        });
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent == null || STOP.equals(intent.getAction()) || !Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Floating dashboard", NotificationManager.IMPORTANCE_LOW));
            PendingIntent stop = PendingIntent.getService(this, 725,
                new Intent(this, DashboardService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
            Notification note = new Notification.Builder(this,CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("Stretch Screen dashboard")
                .setContentText("Tap to hide the floating panel")
                .setOngoing(true).setContentIntent(stop).build();
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(725,note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(725,note);
            if (!attached) createPanel();
            SharedPreferences p = getSharedPreferences(Dashboard.PREFS,MODE_PRIVATE);
            frame.alpha = p.getInt("opacity",90)/100f;
            handle.setTextSize(p.getInt("size",14));
            stats.setTextSize(p.getInt("size",14));
            handler.removeCallbacks(this);
            run();
        } catch (RuntimeException e) {
            Toast.makeText(this,"Unable to display dashboard",Toast.LENGTH_SHORT).show();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private TextView label(LinearLayout parent, int color) {
        TextView text = new TextView(this);
        text.setTextColor(color);
        text.setPadding(dp(12),dp(8),dp(12),dp(8));
        text.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(text,new LinearLayout.LayoutParams(-1,-2));
        return text;
    }

    private void action(String title, View.OnClickListener click) {
        TextView b = label(details,LIME);
        b.setText(title);
        b.setMinHeight(dp(45));
        b.setOnClickListener(click);
    }

    private void createPanel() {
        manager = getSystemService(WindowManager.class);
        frame = new WindowManager.LayoutParams(-2,-2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT);
        frame.gravity = Gravity.TOP | Gravity.LEFT;
        frame.x = dp(18);
        frame.y = dp(60);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(19));
        bg.setColor(0xff101414);
        bg.setStroke(dp(1),0xff536d3b);
        panel.setBackground(bg);
        handle = label(panel,LIME);
        handle.setMinHeight(dp(44));
        handle.setTypeface(Typeface.DEFAULT_BOLD);
        details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        panel.addView(details);
        details.setVisibility(View.GONE);
        stats = label(details,Color.WHITE);
        stats.setMaxWidth(dp(275));
        action("Restore display",v -> Coordinator.restore(this));
        action("Open recorder",v -> {
            try { startActivity(new Intent(this, RecordingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (RuntimeException e) { Toast.makeText(this,"Open the recorder in Stretch Screen",Toast.LENGTH_SHORT).show(); }
        });
        action("Close panel",v -> stopSelf());
        handle.setOnClickListener(v -> {
            details.setVisibility(details.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            handler.removeCallbacks(this);
            run();
        });
        handle.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean dragged;
            final int slop = ViewConfiguration.get(DashboardService.this).getScaledTouchSlop();
            public boolean onTouch(View view, MotionEvent e) {
                float dx = e.getRawX()-downX, dy = e.getRawY()-downY;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY();
                        startX = frame.x; startY = frame.y; dragged = false;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.hypot(dx,dy) > slop) dragged = true;
                        if (dragged) {
                            frame.x = startX + Math.round(dx);
                            frame.y = startY + Math.round(dy);
                            position();
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                        if (!dragged) view.performClick();
                        break;
                }
                return true;
            }
        });
        manager.addView(panel, frame);
        attached = true;
        current = new java.lang.ref.WeakReference<>(this);
    }

    private void position() {
        if (!attached) return;
        try {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            panel.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels,View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(dm.heightPixels,View.MeasureSpec.AT_MOST));
            frame.x = Math.max(0,Math.min(frame.x,dm.widthPixels-panel.getMeasuredWidth()));
            frame.y = Math.max(0,Math.min(frame.y,dm.heightPixels-panel.getMeasuredHeight()-dp(48)));
            manager.updateViewLayout(panel,frame);
        } catch (RuntimeException e) { stopSelf(); }
    }

    @Override public void run() {
        if (!attached || !Settings.canDrawOverlays(this)) { stopSelf(); return; }
        try {
            panel.setVisibility(RecordingService.hideOverlay ? View.GONE : View.VISIBLE);
            if (RecordingService.hideOverlay) {
                handler.postDelayed(this, 2000);
                return;
            }
            boolean expanded = details.getVisibility() == View.VISIBLE;
            Intent battery = registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
            int scale = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
            int temp = battery == null ? Integer.MIN_VALUE : battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);
            String percent = level < 0 || scale <= 0 ? "—" : Math.round(100f*level/scale)+"%";
            String heat = temp == Integer.MIN_VALUE ? "unavailable" : String.format(Locale.US,"%.1f °C",temp/10f);
            float hz = manager.getDefaultDisplay().getRefreshRate();
            handle.setText((expanded ? "−   " : "+   ")+Math.round(hz)+" Hz    ·    "+percent);
            if (expanded) {
                ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
                getSystemService(ActivityManager.class).getMemoryInfo(info);
                stats.setText("Battery   "+heat+"\nAvailable RAM   "+(info.availMem/1048576)+" MiB\n"+Coordinator.fps());
            }
            position();
            handler.postDelayed(this, expanded ? 2000 : 5000);
        } catch (RuntimeException error) { stopSelf(); }
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        position();
    }

    @Override public void onDestroy() {
        current.clear();
        handler.removeCallbacksAndMessages(null);
        if (attached) {
            attached = false;
            try { manager.removeViewImmediate(panel); } catch (IllegalArgumentException ignored) {}
        }
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
