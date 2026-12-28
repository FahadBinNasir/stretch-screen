package io.fahad.stretch;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.Build;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import java.util.*;

final class Games {
    static SharedPreferences store(Context c) {
        return c.getSharedPreferences("game_profiles", Context.MODE_PRIVATE);
    }

    static int[] parse(String spec) {
        if (spec == null || !spec.matches("[0-9]{3},[0-9]{1,3},[0-9]{2,3}"))
            throw new IllegalArgumentException();
        String[] v = spec.split(",");
        int p = Integer.parseInt(v[0]), d = Integer.parseInt(v[1]), q = Integer.parseInt(v[2]);
        if (p < 100 || p > 115 || (d != 0 && (d < 120 || d > 640)) || q < 80 || q > 100)
            throw new IllegalArgumentException();
        return new int[]{p,d,q};
    }

    private static void note(Activity a, String message) {
        Toast.makeText(a, message, Toast.LENGTH_LONG).show();
    }

    static void open(Activity a) {
        boolean running = GameMonitor.running();
        String[] actions = {"Choose an app", running ? "Stop monitoring and restore" : "Start automatic profiles",
            "Usage access settings", "Copy profiles", "Import profiles"};
        new AlertDialog.Builder(a).setTitle("Game profiles")
            .setItems(actions, (dialog,i) -> {
                try {
                    switch (i) {
                        case 0: choose(a); break;
                        case 1:
                            Intent service = new Intent(a, GameMonitor.class);
                            if (running) a.stopService(service);
                            else if (!GameMonitor.allowed(a)) access(a);
                            else confirm(a);
                            break;
                        case 2: access(a); break;
                        case 3:
                            StringBuilder text = new StringBuilder();
                            for (Map.Entry<String,?> e : store(a).getAll().entrySet())
                                text.append(e.getKey()).append('=').append(e.getValue()).append('\n');
                            if (text.length() == 0) { note(a, "Save a profile first."); break; }
                            a.getSystemService(ClipboardManager.class).setPrimaryClip(
                                ClipData.newPlainText("Stretch Screen profiles", text.toString()));
                            note(a,"Copied package names and profile values.");
                            break;
                        case 4: importProfiles(a); break;
                    }
                } catch (RuntimeException e) { note(a, "Option unavailable on this device."); }
            }).show();
    }

    private static void confirm(Activity a) {
        if (RecordingService.busy()) { note(a,"Stop recording first."); return; }
        if (!Coordinator.connected()) { note(a,"Connect Shizuku first."); return; }
        if (!Recovery.load(a).isEmpty()) { note(a,"Restore your display before monitoring."); return; }
        new AlertDialog.Builder(a).setTitle("Apply profiles automatically?")
            .setMessage("Connect Shizuku first. While monitoring is on, recent app switches are read locally. Saved apps can resize the entire display without another prompt. Leaving the app requests restoration. Test settings manually first.")
            .setNegativeButton("Cancel",null).setPositiveButton("Start", (d,i) -> {
                try {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},724);
                        note(a,"Allow notifications for the stop control, then start again.");
                        return;
                    }
                    a.startForegroundService(new Intent(a,GameMonitor.class));
                } catch (RuntimeException e) { note(a,"Monitoring could not start."); }
            }).show();
    }

    private static void access(Activity a) {
        note(a,"Allow Stretch Screen to read app switches, then return and start monitoring.");
        a.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
    }

    private static void choose(Activity a) {
        PackageManager pm = a.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        TreeMap<String,String> apps = new TreeMap<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : pm.queryIntentActivities(intent,0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(a.getPackageName()) || !seen.add(pkg)) continue;
            boolean game = r.activityInfo.applicationInfo.category == ApplicationInfo.CATEGORY_GAME;
            String prefix = store(a).contains(pkg) ? "1 · Saved" : game ? "2 · Game" : "3 · App";
            apps.put(prefix + "   " + r.loadLabel(pm) + "\n" + pkg, pkg);
        }
        for (String pkg : store(a).getAll().keySet())
            if (!seen.contains(pkg)) apps.put("4 · Unavailable\n"+pkg,pkg);
        String[] keys = apps.keySet().toArray(new String[0]);
        new AlertDialog.Builder(a).setTitle("Choose a profile")
            .setItems(keys, (d,i) -> edit(a,apps.get(keys[i]))).show();
    }

    private static EditText field(Activity a, LinearLayout view, String label, int value) {
        TextView title = new TextView(a);
        title.setText(label);
        view.addView(title);
        EditText field = new EditText(a);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setText(String.valueOf(value));
        view.addView(field);
        return field;
    }

    private static void edit(Activity a,String pkg) {
        int[] v = parse(store(a).getString(pkg,"105,0,100"));
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(42,20,42,20);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        EditText p = field(a,box,"Stretch (%) · 100–115",v[0]);
        EditText d = field(a,box,"DPI · 120–640 or 0 to keep",v[1]);
        EditText q = field(a,box,"Resolution (%) · 80–100",v[2]);
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle(pkg).setView(scroll)
            .setNegativeButton("Delete",(b,i) -> store(a).edit().remove(pkg).apply())
            .setPositiveButton("Save",null).setNeutralButton("Save & launch",null).show();
        for (int id : new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEUTRAL}) {
            dialog.getButton(id).setOnClickListener(button -> {
                String spec = p.getText()+","+d.getText()+","+q.getText();
                try { parse(spec); } catch (IllegalArgumentException e) { note(a,"Check the three ranges."); return; }
                store(a).edit().putString(pkg,spec).apply();
                dialog.dismiss();
                if (id == AlertDialog.BUTTON_NEUTRAL) {
                    if (!GameMonitor.running()) note(a,"Monitoring off. Launching without a profile.");
                    try {
                        Intent launch = a.getPackageManager().getLaunchIntentForPackage(pkg);
                        if (launch != null) a.startActivity(launch);
                        else note(a,"No launcher available.");
                    } catch (RuntimeException e) { note(a,"Unable to launch this app."); }
                }
            });
        }
    }

    private static void importProfiles(Activity a) {
        if (GameMonitor.running()) { note(a,"Stop monitoring before importing."); return; }
        EditText text = new EditText(a);
        text.setHint("Paste package=105,0,100 lines here");
        new AlertDialog.Builder(a).setTitle("Merge profiles")
            .setMessage("Review entries first. Matching profiles will be replaced.")
            .setView(text).setNegativeButton("Cancel",null).setPositiveButton("Merge",(d,i) -> {
                String raw = text.getText().toString().trim();
                SharedPreferences.Editor editor = store(a).edit();
                try {
                    if (raw.length() > 32768) throw new IllegalArgumentException();
                    for (String line : raw.split("\\n")) {
                        String[] kv = line.trim().split("=", -1);
                        if (kv.length != 2 || kv[0].equals(a.getPackageName()) ||
                            !kv[0].matches("[A-Za-z0-9_.]{1,255}") ||
                            a.getPackageManager().getLaunchIntentForPackage(kv[0]) == null)
                            throw new IllegalArgumentException();
                        parse(kv[1]);
                        editor.putString(kv[0],kv[1]);
                    }
                    editor.apply();
                    note(a,"Profiles saved.");
                } catch (RuntimeException e) { note(a,"Invalid values or unavailable apps. No changes saved."); }
            }).show();
    }
}
