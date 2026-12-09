package id.museku.pro;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Penulis job.json + penyala BroadcastService. */
public final class Jobs {
    private Jobs() {}
    static void start(Activity activity, String mode, String message, List<Integer> targets) {
        try {
            JSONObject job = new JSONObject();
            job.put("id", String.valueOf(System.currentTimeMillis()));
            job.put("mode", mode);
            job.put("message", message);
            JSONArray arr = new JSONArray();
            for (int s : targets) arr.put(s);
            job.put("targets", arr);
            Store.putJson(activity, "job.json", job);
        } catch (Exception ignored) {}
        Intent svc = new Intent(activity, BroadcastService.class);
        if (Build.VERSION.SDK_INT >= 26) activity.startForegroundService(svc);
        else activity.startService(svc);
    }
}
