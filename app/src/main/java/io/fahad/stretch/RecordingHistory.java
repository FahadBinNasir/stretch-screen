package io.fahad.stretch;

import android.app.*;
import android.content.Context;
import android.net.Uri;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;
import org.json.*;

/** An app-private list of our own recordings, without scanning other media. */
final class RecordingHistory {
    static String read(Context c) {
        return c.getSharedPreferences("recordings",Context.MODE_PRIVATE).getString("recent","[]");
    }

    static void add(Context c, Uri file) {
        try {
            JSONArray old = new JSONArray(read(c));
            JSONArray next = new JSONArray();
            next.put(new JSONObject().put("uri",file.toString()).put("time",System.currentTimeMillis()));
            for (int i=0;i<old.length() && i<19;i++) next.put(old.get(i));
            c.getSharedPreferences("recordings",Context.MODE_PRIVATE).edit().putString("recent",next.toString()).apply();
        } catch (JSONException ignored) {}
    }

    static void render(Activity activity, LinearLayout box, String json) {
        box.removeAllViews();
        try {
            JSONArray rows = new JSONArray(json);
            TextView label = new TextView(activity);
            label.setText(rows.length()==0 ? "No recordings yet" : "Recent recordings · Tap to play");
            box.addView(label);
            for (int i=0;i<rows.length();i++) {
                JSONObject row = rows.getJSONObject(i);
                Uri uri = Uri.parse(row.getString("uri"));
                Button entry = new Button(activity);
                entry.setAllCaps(false);
                entry.setText(DateFormat.getDateTimeInstance().format(new Date(row.getLong("time"))));
                entry.setOnClickListener(v -> {
                    VideoView player = new VideoView(activity);
                    MediaController controls = new MediaController(activity);
                    player.setMediaController(controls);
                    AlertDialog dialog = new AlertDialog.Builder(activity).setView(player)
                        .setPositiveButton("Close",null).create();
                    dialog.setOnDismissListener(d -> player.stopPlayback());
                    player.setOnErrorListener((mp,what,extra) -> {
                        dialog.dismiss();
                        Toast.makeText(activity,"Recording moved, deleted or unavailable.",Toast.LENGTH_SHORT).show();
                        return true;
                    });
                    dialog.show();
                    player.setVideoURI(uri);
                    player.start();
                });
                box.addView(entry);
            }
        } catch (JSONException ignored) {}
    }
}
