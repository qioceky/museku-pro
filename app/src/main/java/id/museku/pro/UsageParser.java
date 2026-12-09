package id.museku.pro;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import org.json.JSONArray;
import org.json.JSONObject;

/** Parser teks Usage dari halaman Muse. */
public final class UsageParser {
    private UsageParser() {}
    static JSONObject parse(String text) {
        if (text == null || text.isEmpty()) return null;
        String low = text.toLowerCase();
        int idx = low.indexOf("usage");
        if (idx < 0) return null;
        String around = text.substring(Math.max(0, idx - 200), Math.min(text.length(), idx + 1500));
        String aroundLow = around.toLowerCase();
        if (!aroundLow.contains("token") && !aroundLow.contains("weekly") && !aroundLow.contains("limit")
                && !aroundLow.contains("reset")) return null;
        JSONObject o = new JSONObject();
        try {
            o.put("ok", true);
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\\(?\\s*([0-9][0-9.,]*)\\s*(?:tokens?\\s+left|token\\s+tersisa)", java.util.regex.Pattern.CASE_INSENSITIVE)
                    .matcher(around);
            if (m.find()) o.put("tokensLeft", m.group(1));
            m = java.util.regex.Pattern
                    .compile("(?:weekly limit resets on|batas mingguan[^\\n]*|resets on)\\s*[:]?\\s*([^\\n]{3,40})", java.util.regex.Pattern.CASE_INSENSITIVE)
                    .matcher(around);
            if (m.find()) o.put("weeklyReset", m.group(1).trim());
            // ringkasan baris-baris relevan
            StringBuilder sb = new StringBuilder();
            for (String line : around.split("\n")) {
                String l = line.trim();
                String ll = l.toLowerCase();
                if (l.isEmpty() || l.length() > 120) continue;
                if (ll.contains("usage") || ll.contains("token") || ll.contains("weekly")
                        || ll.contains("limit") || ll.contains("reset") || ll.contains("%"))
                    sb.append(l).append("\n");
                if (sb.length() > 600) break;
            }
            o.put("summary", sb.toString().trim());
            if (o.optString("summary", "").isEmpty()) return null;
        } catch (Exception e) { return null; }
        return o;
    }
}
