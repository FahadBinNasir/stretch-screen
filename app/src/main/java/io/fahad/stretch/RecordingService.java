package io.fahad.stretch;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.hardware.display.*;
import android.media.MediaRecorder;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.widget.Toast;
import java.io.*;

public final class RecordingService extends Service {
    static final String STOP = "record.stop", PAUSE = "record.pause";
    private static final String CHANNEL = "capture";
    private static final int ID = 4096;
    static volatile boolean running, starting, paused, hideOverlay;
    static boolean busy() { return starting || running; }
    private int rotation, width, height;
    private final DisplayManager.DisplayListener monitor = new DisplayManager.DisplayListener() {
        public void onDisplayAdded(int id) {}
        public void onDisplayRemoved(int id) {
            if (id == android.view.Display.DEFAULT_DISPLAY) finishCapture();
        }
        public void onDisplayChanged(int id) {
            if (finished || id != android.view.Display.DEFAULT_DISPLAY) return;
            android.view.Display screen = getSystemService(DisplayManager.class).getDisplay(id);
            if (screen == null) { finishCapture(); return; }
            DisplayMetrics metrics = new DisplayMetrics();
            screen.getRealMetrics(metrics);
            if (rotation != screen.getRotation() || width != metrics.widthPixels ||
                height != metrics.heightPixels) finishCapture();
        }
    };

    private MediaRecorder recorder;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ParcelFileDescriptor descriptor;
    private File legacy;
    private Uri uri;
    private boolean finished;
    private final MediaProjection.Callback callback = new MediaProjection.Callback() {
        @Override public void onStop() { finishCapture(); }
    };

    static String location(Context c) {
        if (Build.VERSION.SDK_INT >= 29) return "Saved to Movies/Stretch Screen";
        return "Saved in the app folder: " + c.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
    }

    private PendingIntent command(String action,int id) {
        return PendingIntent.getService(this,id,new Intent(this,RecordingService.class)
            .setAction(action),PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification notice() {
        return new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(paused ? "Screen recording paused" : "Recording screen")
            .setContentIntent(PendingIntent.getActivity(this,1,new Intent(this,RecordingActivity.class),
                PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null,paused ? "Resume" : "Pause",command(PAUSE,2)).build())
            .addAction(new Notification.Action.Builder(null,"Stop",command(STOP,3)).build()).build();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (finished || i == null || STOP.equals(i.getAction())) {
            finishCapture();
            return START_NOT_STICKY;
        }
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (PAUSE.equals(i.getAction())) {
                if (!running) return START_NOT_STICKY;
                else {
                    if (paused) recorder.resume(); else recorder.pause();
                    paused = !paused;
                    nm.notify(ID,notice());
                }
            } else if (projection == null) {
                boolean mic = i.getBooleanExtra("audio",false);
                nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Recording",NotificationManager.IMPORTANCE_LOW));
                if (Build.VERSION.SDK_INT >= 29) {
                    int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
                    if (mic && Build.VERSION.SDK_INT >= 30) type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                    startForeground(ID,notice(),type);
                } else startForeground(ID,notice());
                Intent grant = i.getParcelableExtra("grant");
                projection = getSystemService(MediaProjectionManager.class)
                    .getMediaProjection(Activity.RESULT_OK,grant);
                projection.registerCallback(callback,new Handler(Looper.getMainLooper()));
                hideOverlay = i.getBooleanExtra("hide",true);
                DashboardService.refresh();
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (finished) return;
                    try { begin(mic,i.getIntExtra("height",720)); }
                    catch (Exception e) {
                        Toast.makeText(this,"Cannot start encoder. Try a lower resolution.",Toast.LENGTH_LONG).show();
                        finishCapture();
                    }
                }, 300);
            }
        } catch (Exception e) {
            Toast.makeText(this,"Recording unavailable. Check permissions or lower the quality.",Toast.LENGTH_LONG).show();
            finishCapture();
        }
        return START_NOT_STICKY;
    }

    private void begin(boolean mic, int limit) throws IOException {
        DisplayMetrics m = new DisplayMetrics();
        DisplayManager dm = getSystemService(DisplayManager.class);
        android.view.Display screen = dm.getDisplay(android.view.Display.DEFAULT_DISPLAY);
        screen.getRealMetrics(m);
        rotation = screen.getRotation();
        width = m.widthPixels;
        height = m.heightPixels;
        dm.registerDisplayListener(monitor,new Handler(Looper.getMainLooper()));
        float scale = Math.min(1f, Math.min(limit/(float)Math.min(m.widthPixels,m.heightPixels),
            1920f/Math.max(m.widthPixels,m.heightPixels)));
        int w = ((int)(m.widthPixels*scale)/16)*16, h = ((int)(m.heightPixels*scale)/16)*16;
        recorder = new MediaRecorder();
        if (mic) recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        if (mic) recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setVideoSize(w,h);
        recorder.setVideoFrameRate(30);
        recorder.setVideoEncodingBitRate(Math.max(1500000,w*h*4));
        String name = "Stretch-"+System.currentTimeMillis()+".mp4";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.DISPLAY_NAME,name);
            values.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
            values.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/Stretch Screen");
            values.put(MediaStore.Video.Media.IS_PENDING,1);
            uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values);
            if (uri == null) throw new IOException();
            descriptor = getContentResolver().openFileDescriptor(uri,"rw");
            if (descriptor == null) throw new IOException();
            recorder.setOutputFile(descriptor.getFileDescriptor());
        } else {
            File dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
            if (dir == null) throw new IOException();
            legacy = new File(dir,name);
            recorder.setOutputFile(legacy);
        }
        recorder.setOnErrorListener((r,what,extra) -> finishCapture());
        recorder.prepare();
        display = projection.createVirtualDisplay("Stretch recording",w,h,m.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,recorder.getSurface(),null,null);
        if (display == null) throw new IOException();
        recorder.start();
        running = true;
        starting = false;
    }

    private void finishCapture() {
        if (finished) return;
        finished = true;
        getSystemService(DisplayManager.class).unregisterDisplayListener(monitor);
        boolean saved = false;
        boolean started = running;
        running = starting = paused = false;
        try {
            if (started) { recorder.stop(); saved = true; }
        } catch (RuntimeException ignored) {}
        try { if (display != null) display.release(); } catch (RuntimeException ignored) {}
        try { if (recorder != null) recorder.release(); } catch (RuntimeException ignored) {}
        try { if (projection != null) { projection.unregisterCallback(callback); projection.stop(); } }
        catch (RuntimeException ignored) {}
        try {
            if (descriptor != null) descriptor.close();
        } catch (Exception e) { saved = false; }
        try {
            if (legacy != null && !saved) legacy.delete();
            if (uri != null && Build.VERSION.SDK_INT >= 29) {
                if (saved) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Video.Media.IS_PENDING,0);
                    saved = getContentResolver().update(uri,values,null,null) == 1;
                }

            }
        } catch (Exception e) { saved = false; }
        if (!saved && uri != null) {
            try { getContentResolver().delete(uri,null,null); } catch (RuntimeException ignored) {}
        }
        hideOverlay = false;
        DashboardService.refresh();
        if (saved) RecordingHistory.add(this,uri != null ? uri : Uri.fromFile(legacy));
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (started) Toast.makeText(this,saved ? location(this) : "Could not save recording",Toast.LENGTH_LONG).show();
        stopSelf();
    }
    @Override public void onDestroy() { finishCapture(); super.onDestroy(); }
}
