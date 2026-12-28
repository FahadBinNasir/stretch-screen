package io.fahad.stretch;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

/** Read only recent activity transitions, while the user explicitly runs monitoring. */
public final class GameMonitor extends Service implements Runnable {
    private static final String STOP = "io.fahad.stretch.STOP_GAMES";
    private static final String CHANNEL = "game-profiles";
    private static volatile boolean running;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastEvent, cursor, lastHeartbeat, lostAt;
    private String foreground, active, applied;

    static boolean running() { return running; }

    static boolean allowed(Context context) {
        AppOpsManager ops = context.getSystemService(AppOpsManager.class);
        try {
            return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), context.getPackageName()) == AppOpsManager.MODE_ALLOWED;
        } catch (RuntimeException e) { return false; }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || STOP.equals(intent.getAction()) || !allowed(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL, "Game profiles", NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop = PendingIntent.getService(this, 724,
            new Intent(this, GameMonitor.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification note = new Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Game profiles enabled")
            .setContentText("Watching app switches. Tap to stop and restore.")
            .setContentIntent(stop).setOngoing(true)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,
                "Stop and restore", stop).build()).build();
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(724, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(724, note);
        if (!running) {
            lastEvent = cursor = System.currentTimeMillis();
            running = true;
            handler.post(this);
        }
        return START_NOT_STICKY;
    }

    @Override public void run() {
        try {
            if (!Coordinator.connected() || !allowed(this)) { stopSelf(); return; }
            long now = System.currentTimeMillis();
            if (now < cursor || now - cursor > 30000) {
                leave();
                foreground = null;
                cursor = now - 5000; lastEvent = cursor;
            }
            UsageEvents events = getSystemService(UsageStatsManager.class).queryEvents(cursor - 5000, now);
            cursor = now;
            if (events == null || !getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) {
                foreground = null;
                lastEvent = now;
                leave();
            } else {
                UsageEvents.Event event = new UsageEvents.Event();
                while (events.getNextEvent(event)) {
                    if (event.getTimeStamp() < lastEvent) continue;
                    if (event.getEventType() != UsageEvents.Event.MOVE_TO_FOREGROUND &&
                        event.getEventType() != UsageEvents.Event.MOVE_TO_BACKGROUND) continue;
                    lastEvent = event.getTimeStamp();
                    String pkg = event.getPackageName();
                    if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) foreground = pkg;
                    else if (event.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND
                        && pkg != null && pkg.equals(foreground)) foreground = null;
                }
                update(SystemClock.elapsedRealtime());
            }
            handler.postDelayed(this, 1200);
        } catch (RuntimeException unavailable) {
            stopSelf();
        }
    }

    private void update(long now) {
        // Ignore a brief pause during an activity restart caused by a size change.
        if (foreground == null && active != null) {
            if (lostAt == 0) lostAt = now;
            if (now - lostAt < 1800) return;
        }
        lostAt = 0;
        String spec = foreground == null ? null : Games.store(this).getString(foreground, null);
        if (active != null && (!active.equals(foreground) || !applied.equals(spec))) {
            leave();
            return;
        }
        if (spec == null || RecordingService.busy()) return;
        if (active == null) {
            int[] values = Games.parse(spec);
            active = foreground;
            applied = spec;
            lastHeartbeat = now;
            String requested = active;
            Coordinator.auto(this, active, values[0], values[1], values[2], () -> {
                if (requested.equals(active)) {
                    android.widget.Toast.makeText(this,"Profile not applied. Check Shizuku and restore your display.",
                        android.widget.Toast.LENGTH_LONG).show();
                    stopSelf();
                }
            });
        } else if (now - lastHeartbeat >= 6000) {
            String requested = active;
            Coordinator.heartbeat(this, active, () -> {
                if (requested.equals(active)) stopSelf();
            });
            lastHeartbeat = now;
        }
    }

    private void leave() {
        if (active != null) {
            active = null;
            Coordinator.leave(this);
        }
    }

    @Override public void onDestroy() {
        running = false;
        handler.removeCallbacks(this);
        leave();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
