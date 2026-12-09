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

/**
 * Orkestrator job berurutan (broadcast / talk / usage / ip / export / import).
 * Job dibaca dari file job.json; progres ditulis ke job_status.json.
 */
public class BroadcastService extends Service {
    private volatile boolean running = false;
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (running) return START_NOT_STICKY;
        running = true;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel("job",
                    Store.t(this, "Progres pengiriman", "Sending progress"), NotificationManager.IMPORTANCE_LOW));
        Notification n = buildNotif(Store.t(this, "Menyiapkan…", "Preparing…"));
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(7002, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            else startForeground(7002, n);
        } catch (Exception ignored) {}
        new Thread(this::runJob).start();
        return START_NOT_STICKY;
    }

    private Notification buildNotif(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 8, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "job")
                .setSmallIcon(android.R.drawable.ic_menu_send)
                .setContentTitle("MuseKu Pro")
                .setContentText(text).setContentIntent(pi).setOngoing(true).build();
    }
    private void updateNotif(String text) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) try { nm.notify(7002, buildNotif(text)); } catch (Exception ignored) {}
    }

    private void runJob() {
        JSONObject job = Store.json(this, "job.json");
        String mode = job.optString("mode", "broadcast");
        String message = job.optString("message", "");
        String jobId = job.optString("id", String.valueOf(System.currentTimeMillis()));
        JSONArray targets = job.optJSONArray("targets");
        JSONArray results = new JSONArray();
        writeStatus(jobId, mode, "running", 0, targets == null ? 0 : targets.length(), results, "");
        if (targets != null) {
            for (int i = 0; i < targets.length(); i++) {
                int slot = targets.optInt(i, -1);
                if (slot < 1 || slot > Store.SLOT_TOTAL) continue;
                updateNotif(Store.slotName(this, slot) + " (" + (i + 1) + "/" + targets.length() + ")");
                writeStatus(jobId, mode, "running", i, targets.length(), results, Store.slotName(this, slot));
                JSONObject r = runOne(mode, message, jobId, slot);
                results.put(r);
                if ("talk".equals(mode)) {
                    try {
                        JSONObject msg = new JSONObject();
                        msg.put("from", Store.slotName(this, slot));
                        msg.put("slot", slot);
                        msg.put("text", r.optBoolean("ok", false) && !r.optString("reply", "").isEmpty()
                                ? r.optString("reply") : r.optString("detail", Store.t(this, "gagal", "failed")));
                        msg.put("ok", r.optBoolean("ok", false));
                        msg.put("prompt", message);
                        msg.put("at", System.currentTimeMillis());
                        Store.talkAppend(this, msg);
                    } catch (Exception ignored) {}
                }
                writeStatus(jobId, mode, "running", i + 1, targets.length(), results, "");
            }
        }
        if ("broadcast".equals(mode)) {
            try {
                int okCount = 0;
                for (int i = 0; i < results.length(); i++)
                    if (results.optJSONObject(i) != null && results.optJSONObject(i).optBoolean("ok", false)) okCount++;
                JSONObject entry = new JSONObject();
                entry.put("at", System.currentTimeMillis());
                entry.put("message", message);
                entry.put("ok", okCount);
                entry.put("total", results.length());
                Store.bcHistoryAdd(this, entry);
            } catch (Exception ignored) {}
        }
        writeStatus(jobId, mode, "done", targets == null ? 0 : targets.length(),
                targets == null ? 0 : targets.length(), results, "");
        running = false;
        stopForeground(true);
        stopSelf();
    }

    private JSONObject runOne(String mode, String message, String jobId, int slot) {
        Store.file(this, "job_result_" + slot + ".json").delete();
        Intent intent = new Intent(this, Store.accClass(slot));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra("job_mode", mode);
        intent.putExtra("job_message", message);
        intent.putExtra("job_id", jobId);
        try { startActivity(intent); } catch (Exception e) {
            return result(slot, false, "gagal membuka akun: " + e.getMessage(), "");
        }
        long budget = "talk".equals(mode) ? 260_000 : "usage".equals(mode) ? 90_000
                : ("export".equals(mode) || "import".equals(mode)) ? 30_000 : 140_000;
        long deadline = System.currentTimeMillis() + budget;
        while (System.currentTimeMillis() < deadline) {
            JSONObject r = Store.json(this, "job_result_" + slot + ".json");
            if (jobId.equals(r.optString("job", ""))) {
                return result(slot, r.optBoolean("ok", false), r.optString("detail", ""), r.optString("reply", ""));
            }
            try { Thread.sleep(800); } catch (InterruptedException e) { break; }
        }
        JSONObject stage = Store.json(this, "job_stage_" + slot + ".json");
        boolean clicked = jobId.equals(stage.optString("job", "")) && stage.optBoolean("clicked", false);
        return result(slot, false, clicked
                ? Store.t(this, "timeout sesudah kirim, tidak diulang agar tidak dobel", "timed out after sending, not retried to avoid duplicates")
                : Store.t(this, "akun tidak merespons", "account did not respond"), "");
    }

    private JSONObject result(int slot, boolean ok, String detail, String reply) {
        JSONObject r = new JSONObject();
        try {
            r.put("slot", slot); r.put("name", Store.slotName(this, slot));
            r.put("ok", ok); r.put("detail", detail); r.put("reply", reply);
        } catch (Exception ignored) {}
        return r;
    }
    private void writeStatus(String id, String mode, String state, int done, int total, JSONArray results, String current) {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("mode", mode); o.put("state", state);
            o.put("done", done); o.put("total", total); o.put("current", current);
            o.put("results", results); o.put("at", System.currentTimeMillis());
            Store.putJson(this, "job_status.json", o);
        } catch (Exception ignored) {}
    }
}
