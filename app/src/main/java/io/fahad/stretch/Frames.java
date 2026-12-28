package io.fahad.stretch;

import java.util.TreeSet;
import java.util.regex.Pattern;

/** Only report recent compositor presentation timestamps from one matching layer. */
final class Frames {
    static String layer(String list, String pkg) {
        if (pkg == null || !pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")) return null;
        Pattern match = Pattern.compile("(?<![A-Za-z0-9_.])" + Pattern.quote(pkg) + "(?![A-Za-z0-9_.])");
        String result = null;
        for (String line : list.split("\n")) {
            if (!line.contains("SurfaceView") || !match.matcher(line).find() ||
                    line.contains("Background") || line.contains("Container") || line.length()>400) continue;
            if (result != null) return null;
            result = line;
        }
        return result;
    }

    static int fps(String latency, long now) {
        TreeSet<Long> frames = new TreeSet<>();
        for (String line : latency.split("\n")) {
            String[] fields = line.trim().split("\\s+");
            if (fields.length != 3) continue;
            try {
                Long.parseLong(fields[0]);
                Long.parseLong(fields[2]);
                long t = Long.parseLong(fields[1]);
                if (t > 0 && t <= now && t >= now-1_000_000_000L) frames.add(t);
            } catch (NumberFormatException ignored) {}
        }
        if (frames.size()<5 || now-frames.last()>300_000_000L) return 0;
        long duration = frames.last()-frames.first();
        if (duration<200_000_000L) return 0;
        int result = (int)Math.round((frames.size()-1)*1e9/duration);
        return result > 500 ? 0 : result;
    }
}
