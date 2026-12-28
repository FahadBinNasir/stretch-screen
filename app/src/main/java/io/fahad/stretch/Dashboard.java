package io.fahad.stretch;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.*;

final class Dashboard {
    static final String PREFS = "dashboard";

    static void open(Activity a) {
        SharedPreferences prefs = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        LinearLayout controls = new LinearLayout(a);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(48,20,48,20);
        TextView info = new TextView(a);
        info.setText("Drag the bar to move it. Tap to expand. The floating panel appears over other apps and may be visible in recordings.");
        controls.addView(info);
        adjust(a, controls, prefs, "opacity", "Opacity", 45, 100, 90, "%");
        adjust(a, controls, prefs, "size", "Text size", 12, 18, 14, " sp");
        new AlertDialog.Builder(a).setTitle("Floating dashboard").setView(controls)
            .setNegativeButton("Close", null)
            .setNeutralButton("Stop", (d,i) -> a.stopService(new Intent(a, DashboardService.class)))
            .setPositiveButton(Settings.canDrawOverlays(a) ? "Show" : "Grant access", (d,i) -> {
                try {
                    if (!Settings.canDrawOverlays(a)) {
                        a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + a.getPackageName())));
                        Toast.makeText(a,"Allow display over other apps, then return and tap Show.",Toast.LENGTH_LONG).show();
                    } else if (Build.VERSION.SDK_INT >= 33 &&
                        a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},725);
                        Toast.makeText(a,"Enable the stop notification, then tap Show again.",Toast.LENGTH_LONG).show();
                    } else {
                        a.startForegroundService(new Intent(a, DashboardService.class));
                    }
                } catch (RuntimeException e) {
                    Toast.makeText(a,"Dashboard unavailable. Check overlay permissions.",Toast.LENGTH_LONG).show();
                }
            }).show();
    }

    private static void adjust(Activity a, LinearLayout controls, SharedPreferences prefs,
            String key, String title, int min, int max, int initial, String unit) {
        TextView label = new TextView(a);
        label.setPadding(0,26,0,14);
        controls.addView(label);
        SeekBar slider = new SeekBar(a);
        slider.setContentDescription(title);
        slider.setMax(max-min);
        int current = prefs.getInt(key, initial);
        slider.setProgress(current-min);
        label.setText(title+"   "+current+unit);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {
                prefs.edit().putInt(key, bar.getProgress()+min).apply();
            }
            public void onProgressChanged(SeekBar bar, int n, boolean user) {
                label.setText(title+"   "+(n+min)+unit);
            }
        });
        controls.addView(slider);
    }
}
