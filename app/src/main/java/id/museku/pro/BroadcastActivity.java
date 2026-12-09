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
        root.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        Ui.applyInsetsIme(root);
        LinearLayout inner = Ui.centeredColumn(this);
        root.addView(inner);
        TextView title = Ui.text(this, t("Kirim Broadcast", "Send Broadcast"), 22, true);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), 0);
        inner.addView(title);
        TextView sub = Ui.muted(this, t("Satu pesan dikirim sebagai chat baru ke tiap akun terpilih, satu per satu.",
                "One message is sent as a new chat to each selected account, one by one."), 13);
        sub.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8));
        inner.addView(sub);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = Ui.col(this);
        content.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24));
        scroll.addView(content);
        scroll.setFillViewport(true);
        inner.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout pick = Ui.cardView(this);
        pick.addView(Ui.text(this, t("Pilih akun tujuan", "Choose target accounts"), 16, true));
        boolean any = false;
        for (int slot = 1; slot <= Store.SLOT_TOTAL; slot++) {
            if (!Store.slotUsed(this, slot)) continue;
            any = true;
            CheckBox cb = new CheckBox(this);
            cb.setText(Store.slotName(this, slot));
            Ui.styleCompound(cb);
            cb.setSingleLine(true);
            cb.setMinHeight(Ui.dp(this, 48));
            cb.setEllipsize(android.text.TextUtils.TruncateAt.END);
            final int s = slot;
            cb.setOnCheckedChangeListener((b, checked) -> { if (checked) selected.add(s); else selected.remove(s); });
            pick.addView(cb);
        }
        if (!any) pick.addView(Ui.muted(this, t("Belum ada akun tertaut", "No linked accounts yet"), 14));
        content.addView(pick);

        LinearLayout compose = Ui.cardView(this);
        compose.addView(Ui.text(this, t("Pesan", "Message"), 16, true));
        EditText message = new EditText(this);
        message.setHint(t("Tulis pesan broadcast…", "Write a broadcast message…"));
        message.setMinLines(4);
        Ui.input(message);
        message.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        compose.addView(message);
        Button send = Ui.button(this, t("Kirim ke akun terpilih", "Send to selected accounts"), true);
        Ui.setIconText(send, Ui.I_SEND, t("Kirim ke akun terpilih", "Send to selected accounts"));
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
        send.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        compose.addView(send);
        Button saveTpl = Ui.button(this, t("Simpan sebagai template", "Save as template"), false);
        Ui.setIconText(saveTpl, Ui.I_SAVE, t("Simpan sebagai template", "Save as template"));
        saveTpl.setOnClickListener(v -> {
            String text = message.getText().toString().trim();
            if (text.isEmpty()) { toast(t("Tulis pesan dulu.", "Write a message first.")); return; }
            Store.bcTemplateAdd(this, text);
            toast(t("Template tersimpan", "Template saved"));
            recreate();
        });
        saveTpl.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        compose.addView(saveTpl);
        status = Ui.muted(this, "", 14);
        compose.addView(status);
        content.addView(compose);

        JSONArray templates = Store.bcTemplates(this);
        if (templates.length() > 0) {
            LinearLayout tplCard = Ui.cardView(this);
            tplCard.addView(Ui.text(this, t("Template pesan", "Message templates"), 16, true));
            tplCard.addView(Ui.muted(this, t("Ketuk untuk memakai, ketuk lama untuk menghapus.",
                    "Tap to use, long-press to delete."), 12));
            for (int i = 0; i < templates.length(); i++) {
                final int idx = i;
                String tpl = templates.optString(i);
                Button b = Ui.button(this, tpl.length() > 60 ? tpl.substring(0, 60) + "…" : tpl, false);
                b.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
                b.setMaxLines(2);
                b.setEllipsize(android.text.TextUtils.TruncateAt.END);
                b.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                b.setOnClickListener(v -> message.setText(tpl));
                b.setOnLongClickListener(v -> {
                    Store.bcTemplateRemove(this, idx);
                    toast(t("Template dihapus", "Template deleted"));
                    recreate();
                    return true;
                });
                tplCard.addView(b);
            }
            content.addView(tplCard);
        }

        JSONArray history = Store.bcHistory(this);
        if (history.length() > 0) {
            LinearLayout histCard = Ui.cardView(this);
            histCard.addView(Ui.text(this, t("Riwayat broadcast", "Broadcast history"), 16, true));
            for (int i = history.length() - 1; i >= 0; i--) {
                JSONObject h = history.optJSONObject(i);
                if (h == null) continue;
                String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                        .format(new Date(h.optLong("at", 0)));
                String msg = h.optString("message", "");
                Button b = Ui.button(this, when + " · " + h.optInt("ok") + "/" + h.optInt("total")
                        + " · " + (msg.length() > 50 ? msg.substring(0, 50) + "…" : msg), false);
                b.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
                b.setMaxLines(2);
                b.setEllipsize(android.text.TextUtils.TruncateAt.END);
                b.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                b.setOnClickListener(v -> message.setText(msg));
                histCard.addView(b);
            }
            content.addView(histCard);
        }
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
                    if (r != null) sb.append(r.optBoolean("ok", false) ? "OK · " : t("Gagal · ", "Failed · "))
                            .append(r.optString("name")).append(" — ").append(r.optString("detail")).append("\n");
                }
                status.setText(sb.toString().trim());
                if (!"done".equals(st.optString("state", "")) && ++ticks < 200) ui.postDelayed(this, 2000);
            }
        }, 1500);
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
