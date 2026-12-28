package io.fahad.stretch;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.widget.*;

public final class RecordingActivity extends Activity {
    private CheckBox microphone, hide;
    private LinearLayout history;
    private String lastHistory;
    private RadioGroup quality;
    private Button start, pause, stop;
    private TextView status;
    private int height;
    private boolean audio;

    private Button button(LinearLayout layout, String title, Runnable click) {
        Button b = new Button(this);
        b.setText(title);
        b.setOnClickListener(v -> click.run());
        layout.addView(b);
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            height = state.getInt("height");
            audio = state.getBoolean("audio");
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.setBackgroundColor(0xff101414);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(28 * getResources().getDisplayMetrics().density);
        box.setPadding(pad,2*pad,pad,2*pad);
        scroll.addView(box);
        TextView title = new TextView(this);
        title.setText("Screen recording");
        title.setTextSize(26);
        title.setTextColor(0xffbafa54);
        box.addView(title);
        status = new TextView(this);
        status.setTextSize(16);
        box.addView(status);
        quality = new RadioGroup(this);
        for (int n : new int[]{480,720,1080}) {
            RadioButton item = new RadioButton(this);
            item.setId(n);
            item.setText("Up to " + n + "p · 30 fps");
            quality.addView(item);
        }
        quality.check(height == 0 ? 720 : height);
        box.addView(quality);
        microphone = new CheckBox(this);
        microphone.setText("Include microphone audio");
        microphone.setChecked(audio);
        box.addView(microphone);
        hide = new CheckBox(this);
        hide.setText("Hide Stretch Screen dashboard during recording");
        hide.setChecked(state == null || state.getBoolean("hide",true));
        box.addView(hide);
        start = button(box, "Choose what to record", () -> {
            if (RecordingService.busy()) return;
            if (Coordinator.automatic || Coordinator.until > 0 || GameMonitor.running()) {
                Toast.makeText(this,"Stop game monitoring and finish your preview before recording.",Toast.LENGTH_LONG).show();
                return;
            }
            height = quality.getCheckedRadioButtonId();
            audio = microphone.isChecked();
            if (audio && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            else consent();
        });
        pause = button(box, "Pause", () -> send(RecordingService.PAUSE));
        stop = button(box, "Stop and save", () -> send(RecordingService.STOP));
        button(box, "Back", this::finish);
        history = new LinearLayout(this);
        history.setOrientation(LinearLayout.VERTICAL);
        box.addView(history);
        setContentView(scroll);
    }

    private void send(String action) {
        if (RecordingService.running) startService(new Intent(this, RecordingService.class).setAction(action));
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(code, permissions, grants);
        if (code != 1) return;
        if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) consent();
        else {
            microphone.setChecked(false);
            Toast.makeText(this,"Microphone disabled. Start again for silent video.",Toast.LENGTH_LONG).show();
        }
    }

    private void consent() {
        startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),2);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("height",quality.getCheckedRadioButtonId());
        state.putBoolean("audio",microphone.isChecked());
        state.putBoolean("hide",hide.isChecked());
        super.onSaveInstanceState(state);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code,result,data);
        if (code == 2 && result == RESULT_OK && data != null) {
            try {
                if (RecordingService.busy() || GameMonitor.running() || Coordinator.until > 0) return;
                RecordingService.starting = true;
                start.setEnabled(false);
                startForegroundService(new Intent(this,RecordingService.class)
                    .putExtra("grant",data).putExtra("hide",hide.isChecked()).putExtra("audio",audio).putExtra("height",height));
            } catch (RuntimeException e) {
                RecordingService.starting = false;
                Toast.makeText(this,"Android refused recording. Open the app and try again.",Toast.LENGTH_LONG).show();
            }
        }
    }

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            boolean on = RecordingService.running;
            status.setText((on ? (RecordingService.paused ? "Paused" : "Recording") :
                "Choose orientation first. Rotation or resizing ends the clip. Stop game monitoring and keep a manual profile first. If notifications are off, return here to stop. Secure content can appear black. Only microphone audio is supported.")
                + "\n\n" + RecordingService.location(RecordingActivity.this) + "\n");
            for (int i=0; i<quality.getChildCount(); i++) quality.getChildAt(i).setEnabled(!on);
            start.setEnabled(!RecordingService.busy());
            microphone.setEnabled(!on);
            hide.setEnabled(!on);
            String recent = RecordingHistory.read(RecordingActivity.this);
            if (!recent.equals(lastHistory)) {
                lastHistory = recent;
                RecordingHistory.render(RecordingActivity.this,history,recent);
            }
            pause.setEnabled(on);
            pause.setText(RecordingService.paused ? "Resume" : "Pause");
            stop.setEnabled(on);
            status.postDelayed(this,500);
        }
    };
    @Override protected void onResume() { super.onResume(); refresh.run(); }
    @Override protected void onPause() { status.removeCallbacks(refresh); super.onPause(); }
}
