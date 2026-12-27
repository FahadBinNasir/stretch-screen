package io.fahad.stretch;

import android.os.Binder;
import android.os.Parcel;
import java.io.*;
import java.util.concurrent.*;

public final class DisplayService extends Binder {
    static final int PREVIEW = 1, KEEP = 2, RESTORE = 3, STATUS = 4;
    static final String TOKEN = "io.fahad.stretch.DisplayService";
    private final Display display = new Display(DisplayService::wm);
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> rollback;
    private long deadline;
    private int factor;

    public DisplayService() {}

    private static String wm(String size) throws IOException {
        Process process = (size == null ? new ProcessBuilder("/system/bin/wm", "size")
            : new ProcessBuilder("/system/bin/wm", "size", size)).redirectErrorStream(true).start();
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

    private synchronized void expire() {
        if (deadline == 0 || android.os.SystemClock.elapsedRealtime() < deadline) return;
        try { display.restore(); deadline = 0; }
        catch (IOException e) { rollback = timer.schedule(this::expire, 5, TimeUnit.SECONDS); }
    }

    @Override protected synchronized boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
        if (code == 16777114) {
            try { display.restore(); } catch (IOException ignored) {}
            System.exit(0);
        }
        if (code < PREVIEW || code > STATUS || reply == null) return false;
        data.enforceInterface(TOKEN);
        String error = "";
        try {
            if (code == PREVIEW && !display.active()) {
                try { factor = data.readInt(); display.preview(factor); }
                finally {
                    if (display.active()) {
                        deadline = android.os.SystemClock.elapsedRealtime() + 15000;
                        rollback = timer.schedule(this::expire, 15, TimeUnit.SECONDS);
                    }
                }
            } else if (code == RESTORE) {
                display.restore();
                deadline = 0;
                if (rollback != null) rollback.cancel(false);
            } else if (code == KEEP && deadline > android.os.SystemClock.elapsedRealtime()) {
                rollback.cancel(false);
                deadline = 0;
            }
        } catch (Exception e) { error = e.toString(); }
        reply.writeNoException();
        reply.writeString(error);
        reply.writeInt(display.active() ? 1 : 0);
        reply.writeLong(deadline);
        reply.writeInt(factor);
        return true;
    }
}
