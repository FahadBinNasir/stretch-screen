package io.fahad.stretch;

import android.os.Binder;
import android.os.Parcel;
import java.io.*;
import java.util.concurrent.*;

public final class DisplayService extends Binder {
    static final int PREVIEW = 1, KEEP = 2, RESTORE = 3, STATUS = 4, PLAN = 5, AUTO = 6, PULSE = 7;
    static final String TOKEN = "io.fahad.stretch.DisplayService";
    private final Display display = new Display(DisplayService::wm);
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> rollback;
    private long deadline;
    private String active = "", pending = "";
    private boolean automatic, confirmable, attemptedOnly;
    private String completed = "";
    static final int FRAMES = 8;

    public DisplayService() {}

    private static String wm(String kind, String size) throws IOException {
        Process process = (size == null ? new ProcessBuilder("/system/bin/wm", kind)
            : new ProcessBuilder("/system/bin/wm", kind, size)).redirectErrorStream(true).start();
        try {
            if (!process.waitFor(4, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IOException("Window manager timed out");
            }
            if (process.exitValue() != 0) throw new IOException("Device refused the size change");
            try (BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                StringBuilder out = new StringBuilder();
                for (String line; (line = in.readLine()) != null;) out.append(line).append('\n');
                return out.toString();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    private void arm(int seconds) {
        if (rollback != null) rollback.cancel(false);
        deadline = android.os.SystemClock.elapsedRealtime() + seconds * 1000L;
        rollback = timer.schedule(this::expire, seconds, TimeUnit.SECONDS);
    }

    private void restore(String snapshot) throws IOException {
        confirmable = false;
        automatic = false;
        if (!snapshot.isEmpty() && !snapshot.equals(completed)) display.restore(snapshot, attemptedOnly);
        completed = snapshot;
        attemptedOnly = false;
        active = pending = "";
        automatic = false;
        deadline = 0;
        if (rollback != null) rollback.cancel(false);
    }

    private synchronized void expire() {
        if (deadline == 0) return;
        if (android.os.SystemClock.elapsedRealtime() < deadline) {
            rollback = timer.schedule(this::expire, 1, TimeUnit.SECONDS);
            return;
        }
        try { restore(active); }
        catch (Exception e) { arm(5); }
    }

    private static String dump(String... args) throws Exception {
        Process p = new ProcessBuilder(args).redirectErrorStream(true).start();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            StringBuilder text = new StringBuilder();
            for (String line; (line = reader.readLine()) != null && text.length()<262144;)
                text.append(line).append('\n');
            return text.toString();
        } finally { p.destroyForcibly(); }
    }

    @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
        if (code == FRAMES && reply != null) {
            data.enforceInterface(TOKEN);
            int rate = 0;
            try {
                String pkg = data.readString();
                String layer = Frames.layer(dump("/system/bin/dumpsys","-t","1","SurfaceFlinger","--list"),pkg);
                if (layer != null) rate = Frames.fps(dump("/system/bin/dumpsys","-t","1",
                    "SurfaceFlinger","--latency",layer),System.nanoTime());
            } catch (Exception unavailable) { rate = 0; }
            reply.writeNoException();
            reply.writeInt(rate);
            return true;
        }
        return mutate(code,data,reply,flags);
    }

    private synchronized boolean mutate(int code, Parcel data, Parcel reply, int flags) {
        if (code == 16777114) {
            try { restore(active); } catch (Exception ignored) {}
            System.exit(0);
        }
        if (code < PREVIEW || code > PULSE || reply == null) return false;
        data.enforceInterface(TOKEN);
        String snapshot = data.readString();
        String error = "";
        try {
            if (code == PLAN) {
                if (!active.isEmpty()) throw new IOException("Restore first");
                pending = display.plan(data.readInt(), data.readInt(), data.readInt());
            } else if (code == PREVIEW || code == AUTO) {
                if (pending.isEmpty() || !pending.equals(snapshot) || !active.isEmpty())
                    throw new IOException("Expired plan");
                completed = "";
                active = pending;
                pending = "";
                automatic = code == AUTO;
                try {
                    attemptedOnly = true;
                    display.apply(active);
                    attemptedOnly = false;
                    confirmable = !automatic;
                    arm(automatic ? 30 : 15);
                } catch (Exception e) {
                    automatic = false;
                    try { restore(active); } catch (Exception failed) { arm(5); }
                    throw e;
                }
            } else if (code == RESTORE) {
                if (active.isEmpty()) active = snapshot;
                try { restore(active); }
                catch (Exception failed) { if (!active.isEmpty()) arm(5); throw failed; }
            } else if (code == KEEP && confirmable && deadline > android.os.SystemClock.elapsedRealtime()) {
                confirmable = false;
                rollback.cancel(false);
                deadline = 0;
            } else if (code == KEEP && confirmable) {
                expire();
            } else if (code == PULSE && automatic && deadline > android.os.SystemClock.elapsedRealtime()) {
                arm(30);
            } else if (code == PULSE && automatic) {
                expire();
            }
        } catch (Exception e) { error = e.toString(); }
        reply.writeNoException();
        reply.writeString(error);
        reply.writeString(code == PLAN ? pending : active);
        reply.writeLong(confirmable || automatic ? deadline : 0);
        reply.writeInt(automatic ? 1 : 0);
        return true;
    }
}
