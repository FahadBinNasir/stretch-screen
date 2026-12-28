package io.fahad.stretch;

import android.app.*;
import android.content.*;
import android.view.KeyEvent;
import java.util.UUID;

final class Recovery {
    private static final String NAME = "display_recovery_v1";
    private static final String ACTION = "io.fahad.stretch.RESTORE";
    private static final int ID = 5376;
    private static final VolumeGesture taps = new VolumeGesture();

    private static SharedPreferences store(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static String load(Context c) {
        return store(c).getString("baseline", "");
    }

    // The privileged caller must not apply a profile unless this succeeds.
    static synchronized boolean save(Context c, String snapshot) {
        if (snapshot == null || snapshot.isEmpty()) return false;
        String prior = load(c);
        if (!prior.isEmpty() && !prior.equals(snapshot)) return false;
        boolean saved = store(c).edit().putString("baseline", snapshot)
            .putString("token", UUID.randomUUID().toString()).commit();
        if (saved) remind(c);
        return saved;
    }

    static synchronized boolean clear(Context c) {
        boolean ok = store(c).edit().clear().commit();
        if (ok) c.getSystemService(NotificationManager.class).cancel(ID);
        return ok;
    }

    static boolean volume(KeyEvent e) {
        return e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP &&
            e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 &&
            !e.isCanceled() && taps.tap(e.getEventTime());
    }

    static void resetVolume() { taps.reset(); }

    static boolean isRestoreIntent(Context c, Intent i) {
        if (i == null || !ACTION.equals(i.getAction())) return false;
        String token = store(c).getString("token", "");
        return !token.isEmpty() && token.equals(i.getStringExtra("restore_token"));
    }

    static Intent intent(Context c) {
        return new Intent(c, MainActivity.class).setAction(ACTION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP |
                      Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("restore_token", store(c).getString("token", ""));
    }

    static PendingIntent launch(Context c) {
        return PendingIntent.getActivity(c, ID, intent(c),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static synchronized void remind(Context c) {
        if (load(c).isEmpty()) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (!nm.areNotificationsEnabled()) return;
        try {
            nm.createNotificationChannel(new NotificationChannel(NAME,
                "Display recovery", NotificationManager.IMPORTANCE_DEFAULT));
            nm.notify(ID, new Notification.Builder(c, NAME)
                .setSmallIcon(android.R.drawable.ic_menu_revert)
                .setContentTitle("Restore your display")
                .setContentText("Tap to restore the saved size and density using Shizuku.")
                .setOnlyAlertOnce(true).setOngoing(true)
                .setContentIntent(launch(c)).build());
        } catch (SecurityException ignored) {
            // Notification permission can change while posting.
        }
    }
}
