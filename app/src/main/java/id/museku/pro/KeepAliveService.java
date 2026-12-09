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

/** Foreground service penjaga slot hangat (opt-in pengguna). */
public class KeepAliveService extends Service {
    private PowerManager.WakeLock wake;
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel("keepalive",
                    Store.t(this, "Akun tetap hidup", "Keep accounts alive"), NotificationManager.IMPORTANCE_LOW));
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 7, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "keepalive")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("MuseKu Pro")
                .setContentText(Store.t(this, "Menjaga tab hangat tetap hidup", "Keeping warm tabs alive"))
                .setContentIntent(pi).setOngoing(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(7001, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(7001, n);
        } catch (Exception ignored) {}
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "museku:keepalive");
                wake.setReferenceCounted(false);
                wake.acquire(12L * 60 * 60 * 1000);
            }
        } catch (Exception ignored) {}
        return START_STICKY;
    }
    @Override public void onDestroy() {
        try { if (wake != null && wake.isHeld()) wake.release(); } catch (Exception ignored) {}
        super.onDestroy();
    }
}

