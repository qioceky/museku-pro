package id.museku.pro;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Penyimpanan berbasis file di filesDir — terbaca semua proses slot. */
public final class Store {
    public static final int SLOT_TOTAL = 20;
    public static final int WARM_CAP = 5;
    public static final String HOME_URL = "https://muse.ai";
    private Store() {}

    public static File dir(Context c) { File d = new File(c.getFilesDir(), "museku"); if (!d.exists()) d.mkdirs(); return d; }
    public static File file(Context c, String name) { return new File(dir(c), name); }

    public static synchronized void write(Context c, String name, String text) {
        try {
            File tmp = file(c, name + ".tmp" + android.os.Process.myPid());
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(text.getBytes(StandardCharsets.UTF_8)); }
            File dst = file(c, name);
            if (!tmp.renameTo(dst)) { try (FileOutputStream o = new FileOutputStream(dst)) { o.write(text.getBytes(StandardCharsets.UTF_8)); } tmp.delete(); }
        } catch (Exception ignored) {}
    }
    public static String read(Context c, String name, String def) {
        try {
            File f = file(c, name); if (!f.exists()) return def;
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] b = new byte[(int) Math.min(f.length(), 4_000_000)];
                int n = in.read(b); return n <= 0 ? def : new String(b, 0, n, StandardCharsets.UTF_8);
            }
        } catch (Exception e) { return def; }
    }
    public static JSONObject json(Context c, String name) {
        try { return new JSONObject(read(c, name, "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    public static void putJson(Context c, String name, JSONObject o) { write(c, name, o.toString()); }

    // --- pengaturan umum ---
    public static String setting(Context c, String key, String def) { return json(c, "settings.json").optString(key, def); }
    public static void setSetting(Context c, String key, String val) {
        JSONObject o = json(c, "settings.json"); try { o.put(key, val); } catch (Exception ignored) {} putJson(c, "settings.json", o);
    }
    public static boolean en(Context c) { return "en".equals(setting(c, "lang", "id")); }
    public static String t(Context c, String id, String en) { return en(c) ? en : id; }

    // --- slot ---
    public static String slotName(Context c, int slot) {
        String n = json(c, "slots.json").optString("name" + slot, "");
        return n.isEmpty() ? t(c, "Akun ", "Account ") + slot : n;
    }
    public static void setSlotName(Context c, int slot, String name) {
        JSONObject o = json(c, "slots.json"); try { o.put("name" + slot, name); } catch (Exception ignored) {} putJson(c, "slots.json", o);
    }
    public static boolean slotUsed(Context c, int slot) { return json(c, "slots.json").optBoolean("used" + slot, false); }
    public static void setSlotUsed(Context c, int slot, boolean used) {
        JSONObject o = json(c, "slots.json"); try { o.put("used" + slot, used); } catch (Exception ignored) {} putJson(c, "slots.json", o);
    }
    public static Class<?> accClass(int slot) {
        try { return Class.forName("id.museku.pro.Acc" + slot + "Activity"); }
        catch (Exception e) { return MainActivity.class; }
    }

    // --- tab hangat: file heartbeat per slot ---
    public static void touchWarm(Context c, int slot) { write(c, "warm_" + slot + ".txt", String.valueOf(System.currentTimeMillis())); }
    public static void clearWarm(Context c, int slot) { file(c, "warm_" + slot + ".txt").delete(); }
    public static long warmAt(Context c, int slot) {
        try { return Long.parseLong(read(c, "warm_" + slot + ".txt", "0").trim()); } catch (Exception e) { return 0; }
    }
    public static boolean isWarm(Context c, int slot) { return System.currentTimeMillis() - warmAt(c, slot) < 90_000; }
    public static List<Integer> warmSlots(Context c) {
        List<Integer> out = new ArrayList<>();
        for (int i = 1; i <= SLOT_TOTAL; i++) if (isWarm(c, i)) out.add(i);
        out.sort((a, b) -> Long.compare(warmAt(c, a), warmAt(c, b)));
        return out;
    }

    // --- avatar ---
    public static File avatarFile(Context c, int slot) { return file(c, "avatar_" + slot + ".png"); }
    public static File customAvatarFile(Context c, int slot) { return file(c, "avatar_custom_" + slot + ".png"); }
    public static File displayAvatar(Context c, int slot) {
        File cu = customAvatarFile(c, slot); if (cu.exists()) return cu;
        File a = avatarFile(c, slot); return a.exists() ? a : null;
    }

    // --- usage / status kerja ---
    public static JSONObject usage(Context c, int slot) { return json(c, "usage_" + slot + ".json"); }
    public static void saveUsage(Context c, int slot, JSONObject o) {
        putJson(c, "usage_" + slot + ".json", o);
        if (o.optBoolean("ok", false)) { // snapshot riwayat pemakaian (maks 50)
            try {
                JSONArray h = usageHistory(c, slot);
                JSONObject snap = new JSONObject();
                snap.put("at", o.optLong("at", System.currentTimeMillis()));
                snap.put("tokensLeft", o.optString("tokensLeft", ""));
                snap.put("weeklyReset", o.optString("weeklyReset", ""));
                snap.put("summary", o.optString("summary", ""));
                if (h.length() == 0 || h.optJSONObject(h.length() - 1) == null
                        || h.optJSONObject(h.length() - 1).optLong("at", 0) != snap.optLong("at", 0)) h.put(snap);
                while (h.length() > 50) h.remove(0);
                write(c, "usage_hist_" + slot + ".json", h.toString());
            } catch (Exception ignored) {}
        }
    }
    public static JSONArray usageHistory(Context c, int slot) {
        try { return new JSONArray(read(c, "usage_hist_" + slot + ".json", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    public static JSONObject work(Context c, int slot) { return json(c, "work_" + slot + ".json"); }

    // --- proxy: per slot + global. Password hanya di file internal aplikasi. ---
    public static JSONObject proxy(Context c, int slot) {
        JSONObject all = json(c, "proxy.json");
        JSONObject p = all.optJSONObject("slot" + slot);
        if (p != null && p.optBoolean("enabled", false)) return p;
        JSONObject g = all.optJSONObject("global");
        return g != null ? g : new JSONObject();
    }
    public static JSONObject proxyRaw(Context c, String key) {
        JSONObject p = json(c, "proxy.json").optJSONObject(key);
        return p != null ? p : new JSONObject();
    }
    public static void saveProxy(Context c, String key, JSONObject p) {
        JSONObject all = json(c, "proxy.json"); try { all.put(key, p); } catch (Exception ignored) {} putJson(c, "proxy.json", all);
    }

    // --- log unduhan (30 terakhir) ---
    public static synchronized void logDownload(Context c, String line) {
        String cur = read(c, "download-log.txt", "");
        String[] lines = cur.isEmpty() ? new String[0] : cur.split("\n");
        StringBuilder sb = new StringBuilder(line);
        for (int i = 0; i < Math.min(lines.length, 29); i++) sb.append("\n").append(lines[i]);
        write(c, "download-log.txt", sb.toString());
    }

    // --- riwayat Muse Talk ---
    public static JSONArray talkHistory(Context c) {
        try { return new JSONArray(read(c, "talk.json", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    public static synchronized void talkAppend(Context c, JSONObject msg) {
        JSONArray a = talkHistory(c); a.put(msg);
        while (a.length() > 300) a.remove(0);
        write(c, "talk.json", a.toString());
    }

    // --- favorit & mode desktop per akun ---
    public static boolean slotFav(Context c, int slot) { return json(c, "slots.json").optBoolean("fav" + slot, false); }
    public static void setSlotFav(Context c, int slot, boolean fav) {
        JSONObject o = json(c, "slots.json"); try { o.put("fav" + slot, fav); } catch (Exception ignored) {} putJson(c, "slots.json", o);
    }
    public static boolean slotDesktop(Context c, int slot) { return json(c, "slots.json").optBoolean("desk" + slot, false); }
    public static void setSlotDesktop(Context c, int slot, boolean desk) {
        JSONObject o = json(c, "slots.json"); try { o.put("desk" + slot, desk); } catch (Exception ignored) {} putJson(c, "slots.json", o);
    }

    // --- template & riwayat broadcast ---
    public static JSONArray bcTemplates(Context c) {
        try { return new JSONArray(read(c, "bc_templates.json", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    public static synchronized void bcTemplateAdd(Context c, String text) {
        JSONArray a = bcTemplates(c);
        for (int i = 0; i < a.length(); i++) if (text.equals(a.optString(i))) return;
        a.put(text);
        while (a.length() > 20) a.remove(0);
        write(c, "bc_templates.json", a.toString());
    }
    public static synchronized void bcTemplateRemove(Context c, int idx) {
        JSONArray a = bcTemplates(c);
        if (idx >= 0 && idx < a.length()) a.remove(idx);
        write(c, "bc_templates.json", a.toString());
    }
    public static JSONArray bcHistory(Context c) {
        try { return new JSONArray(read(c, "bc_history.json", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    public static synchronized void bcHistoryAdd(Context c, JSONObject entry) {
        JSONArray a = bcHistory(c); a.put(entry);
        while (a.length() > 20) a.remove(0);
        write(c, "bc_history.json", a.toString());
    }
}
