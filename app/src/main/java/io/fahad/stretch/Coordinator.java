package io.fahad.stretch;

import android.content.*;
import android.os.*;
import java.io.IOException;
import java.util.concurrent.*;
import rikka.shizuku.Shizuku;
import static io.fahad.stretch.DisplayService.*;

/** Serializes every display mutation. The privileged service owns the timeout. */
final class Coordinator {
    static final ExecutorService queue = Executors.newSingleThreadExecutor();
    static final Handler ui = new Handler(Looper.getMainLooper());
    static volatile IBinder remote;
    static volatile long until;
    static volatile boolean automatic, active;
    static volatile String message = "Connect Shizuku before changing the display.";
    static Runnable listener;
    private static volatile String game = "";
    private static boolean restoreOnConnect;
    static boolean connected() { IBinder b = remote; return b != null && b.isBinderAlive(); }
    static void notifyUi(String text) {
        message = text;
        ui.post(() -> { if (listener != null) listener.run(); });
    }

    static void connect(Context context, boolean restore) {
        Context app = context.getApplicationContext();
        if (connected()) { request(app, restore ? RESTORE : STATUS, 0,0,0); return; }
        restoreOnConnect |= restore;
        try {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != 0) {
                notifyUi("Start Shizuku and grant access to connect.");
                return;
            }
            Shizuku.bindUserService(new Shizuku.UserServiceArgs(new ComponentName(app, DisplayService.class))
                .daemon(true).processNameSuffix("display").version(3), connection(app));
        } catch (RuntimeException e) { notifyUi("Shizuku unavailable. Check permission."); }
    }
    private static ServiceConnection connection(Context app) {
        return new ServiceConnection() {
            public void onServiceConnected(ComponentName n, IBinder binder) {
                remote = binder;
                boolean restore = restoreOnConnect;
                restoreOnConnect = false;
                request(app, restore ? RESTORE : STATUS,0,0,0);
            }
            public void onServiceDisconnected(ComponentName n) {
                remote = null;
                notifyUi("Connection lost. Reconnect to restore.");
            }
        };
    }

    private static String call(int action, String snapshot, int factor, int dpi, int quality) throws Exception {
        Parcel in = Parcel.obtain(), out = Parcel.obtain();
        try {
            IBinder binder = remote;
            in.writeInterfaceToken(TOKEN);
            in.writeString(snapshot);
            in.writeInt(factor); in.writeInt(dpi); in.writeInt(quality);
            if (binder == null || !binder.transact(action,in,out,0)) throw new RemoteException();
            out.readException();
            String error = out.readString(), value = out.readString();
            until = out.readLong();
            automatic = out.readInt() == 1;
            if (action != PLAN) active = !value.isEmpty();
            if (!error.isEmpty()) throw new IOException(error);
            return value;
        } finally { in.recycle(); out.recycle(); }
    }

    private static boolean execute(Context app, int action, int factor, int dpi, int quality) {
        try {
            String backup = Recovery.load(app);
            if (action == PREVIEW || action == AUTO) {
                if (RecordingService.busy()) throw new IOException("Stop recording before resizing.");
                if (!backup.isEmpty() || active) throw new IOException("Restore the previous profile first.");
                backup = call(PLAN,"",factor,dpi,quality);
                if (backup.isEmpty() || !Recovery.save(app,backup)) throw new IOException("Cannot save recovery data.");
            }
            String live = call(action,backup,0,0,0);
            if (action == RESTORE) {
                if (!Recovery.clear(app)) throw new IOException("Could not remove saved profile.");
                game = "";
            } else if ((action == STATUS || action == PULSE || action == KEEP) && live.isEmpty() && !backup.isEmpty()) {
                // The service might have restarted. Reconcile via guarded restore.
                call(RESTORE,backup,0,0,0);
                if (!Recovery.clear(app)) throw new IOException("Could not remove saved profile.");
                game = "";
            }
            notifyUi(action == KEEP && !active ? "Preview expired. Check display settings." : !active ? "Ready · no active profile" : automatic ? "Game profile active" :
                until == 0 ? "Custom size active" : "Temporary size · confirm or wait for restore");
            if (active && !automatic && until > 0) {
                long stamp = until;
                ui.postDelayed(() -> {
                    if (until == stamp && connected()) request(app, STATUS,0,0,0);
                }, Math.max(1200,stamp-SystemClock.elapsedRealtime()+700));
            }
            return true;
        } catch (Exception e) {
            notifyUi("Display check failed. " + e.getMessage() + " Reconnect or restore.");
            return false;
        }
    }
    static void request(Context c,int action,int factor,int dpi,int quality) {
        Context app = c.getApplicationContext();
        queue.execute(() -> execute(app,action,factor,dpi,quality));
    }
    static void restore(Context c) { connect(c,true); }
    static void auto(Context c,String pkg,int percent,int dpi,int quality,Runnable failed) {
        Context app = c.getApplicationContext();
        queue.execute(() -> {
            if (!connected() || active) { ui.post(failed); return; }
            execute(app,AUTO,percent,dpi,quality);
            if (active && automatic) game = pkg; else ui.post(failed);
        });
    }
    static void heartbeat(Context c,String pkg,Runnable failed) {
        Context app = c.getApplicationContext();
        queue.execute(() -> {
            if (!automatic || !game.equals(pkg) || !execute(app,PULSE,0,0,0) || !automatic)
                ui.post(failed);
        });
    }
    private static final ExecutorService sampling = Executors.newSingleThreadExecutor();
    private static volatile boolean measuring;
    private static volatile long sampled;
    private static volatile String measuredGame = "";
    private static volatile int rate;
    static synchronized String fps() {
        String pkg = game;
        long now = SystemClock.elapsedRealtime();
        if (!automatic || pkg.isEmpty() || !connected()) return "FPS unavailable";
        if (!measuring && now-sampled>1500) {
            measuring = true;
            sampling.execute(() -> {
                Parcel in=Parcel.obtain(), out=Parcel.obtain();
                try {
                    in.writeInterfaceToken(TOKEN);
                    in.writeString(pkg);
                    remote.transact(FRAMES,in,out,0);
                    out.readException();
                    rate = out.readInt();
                } catch (Exception e) { rate=0; }
                finally {
                    in.recycle(); out.recycle();
                    measuredGame=pkg;
                    sampled=SystemClock.elapsedRealtime();
                    measuring=false;
                }
            });
        }
        return rate>0 && pkg.equals(measuredGame) && now-sampled<4500 ? rate+" surface FPS" : "FPS unavailable";
    }
    static void leave(Context c) {
        Context app = c.getApplicationContext();
        queue.execute(() -> { if (automatic) execute(app,RESTORE,0,0,0); });
    }
}
