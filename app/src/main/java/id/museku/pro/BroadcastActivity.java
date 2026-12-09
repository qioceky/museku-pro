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

/** Layar kirim broadcast ke banyak akun. */
public class BroadcastActivity extends Activity {
    private final Set<Integer> selected = new HashSet<>();
    private TextView status;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String t(String id, String en) { return Store.t(this, id, en); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = Ui.col(this);
        Ui.applyWallpaper(this, root);
        root.setPadding(0, Ui.dp(this, 32), 0, 0);
        TextView title = Ui.text(this, t("Kirim Broadcast", "Send Broadcast"), 22, true);
        title.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        root.addView(title);
        TextView sub = Ui.muted(this, t("Satu pesan dikirim sebagai chat baru ke tiap akun terpilih, satu per satu.",
                "One message is sent as a new chat to each selected account, one by one."), 13);
        sub.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 8));
        root.addView(sub);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = Ui.col(this);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout pick = Ui.cardView(this);
        pick.addView(Ui.text(this, t("Pilih akun tujuan", "Choose target accounts"), 16, true));
        boolean any = false;
        for (int slot = 1; slot <= Store.SLOT_TOTAL; slot++) {
            if (!Store.slotUsed(this, slot)) continue;
            any = true;
            CheckBox cb = new CheckBox(this);
            cb.setText(Store.slotName(this, slot));
            cb.setTextColor(Ui.text(this));
            final int s = slot;
            cb.setOnCheckedChangeListener((b, checked) -> { if (checked) selected.add(s); else selected.remove(s); });
            pick.addView(cb);
        }
        if (!any) pick.addView(Ui.muted(this, t("Belum ada akun tertaut.", "No linked accounts yet."), 14));
        content.addView(pick);

        LinearLayout compose = Ui.cardView(this);
        EditText message = new EditText(this);
        message.setHint(t("Tulis pesan broadcast…", "Write a broadcast message…"));
        message.setMinLines(4);
        message.setTextColor(Ui.text(this));
        compose.addView(message);
        Button send = Ui.button(this, t("Kirim ke akun terpilih", "Send to selected accounts"), true);
        send.setOnClickListener(v -> {
            String text = message.getText().toString().trim();
            if (text.isEmpty()) { toast(t("Tulis pesan dulu.", "Write a message first.")); return; }
            if (selected.isEmpty()) { toast(t("Pilih minimal satu akun.", "Choose at least one account.")); return; }
            List<Integer> targets = new ArrayList<>(selected);
            targets.sort(Integer::compareTo);
            Jobs.start(this, "broadcast", text, targets);
            status.setText(t("Mengirim…", "Sending…"));
            poll();
        });
        compose.addView(send);
        status = Ui.muted(this, "", 14);
        compose.addView(status);
        content.addView(compose);
        setContentView(root);
    }
    private void poll() {
        ui.postDelayed(new Runnable() {
            int ticks = 0;
            @Override public void run() {
                JSONObject st = Store.json(BroadcastActivity.this, "job_status.json");
                StringBuilder sb = new StringBuilder();
                sb.append(st.optInt("done")).append("/").append(st.optInt("total"));
                if (!st.optString("current", "").isEmpty()) sb.append(" · ").append(st.optString("current"));
                sb.append("\n");
                JSONArray results = st.optJSONArray("results");
                if (results != null) for (int i = 0; i < results.length(); i++) {
                    JSONObject r = results.optJSONObject(i);
                    if (r != null) sb.append(r.optBoolean("ok", false) ? "✓ " : "✗ ")
                            .append(r.optString("name")).append(" — ").append(r.optString("detail")).append("\n");
                }
                status.setText(sb.toString().trim());
                if (!"done".equals(st.optString("state", "")) && ++ticks < 200) ui.postDelayed(this, 2000);
            }
        }, 1500);
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
