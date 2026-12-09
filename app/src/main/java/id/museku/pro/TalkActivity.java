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
import android.content.ClipData;
import android.content.ClipboardManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Ruangan Muse Talk lokal. */
public class TalkActivity extends Activity {
    private LinearLayout messages;
    private ScrollView scroll;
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
        TextView title = Ui.text(this, "Muse Talk", 22, true);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), 0);
        inner.addView(title);
        TextView sub = Ui.muted(this, t("Chat dengan semua Muse kamu dalam satu ruangan. Sebut @NamaAkun untuk akun tertentu; tanpa sebutan, semua akun tertaut menjawab. Balasan dibaca dengan polling halaman, jadi tidak real-time.",
                "Chat with all your Muses in one room. Mention @AccountName for a specific account; without a mention, all linked accounts reply. Replies are read by page polling, so not real-time."), 13);
        sub.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8));
        inner.addView(sub);

        scroll = new ScrollView(this);
        messages = Ui.col(this);
        messages.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 16));
        scroll.setFillViewport(true);
        scroll.addView(messages);
        inner.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout compose = Ui.row(this);
        compose.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 12));
        EditText input = new EditText(this);
        input.setHint(t("Tulis pesan ke ruangan… (@NamaAkun untuk target)", "Message the room… (@AccountName to target)"));
        Ui.input(input);
        input.setSingleLine(true);
        input.setEllipsize(android.text.TextUtils.TruncateAt.END);
        compose.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button send = Ui.button(this, t("Kirim", "Send"), true);
        Ui.setIconText(send, Ui.I_SEND, t("Kirim", "Send"));
        send.setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) return;
            List<Integer> targets = parseMentions(text);
            if (targets.isEmpty()) {
                toast(t("Belum ada akun tertaut", "No linked accounts yet"));
                return;
            }
            try {
                JSONObject msg = new JSONObject();
                msg.put("from", t("Kamu", "You")); msg.put("slot", 0);
                msg.put("text", text); msg.put("at", System.currentTimeMillis());
                Store.talkAppend(this, msg);
            } catch (Exception ignored) {}
            input.setText("");
            renderMessages();
            Jobs.start(this, "talk", text, targets);
            toast(t("Menunggu balasan ", "Waiting for replies from ") + targets.size() + t(" akun…", " accounts…"));
            pollReplies();
        });
        compose.addView(send);
        inner.addView(compose);
        setContentView(root);
        renderMessages();
    }

    private List<Integer> parseMentions(String text) {
        List<Integer> mentioned = new ArrayList<>();
        List<Integer> used = new ArrayList<>();
        for (int slot = 1; slot <= Store.SLOT_TOTAL; slot++) {
            if (!Store.slotUsed(this, slot)) continue;
            used.add(slot);
            String name = Store.slotName(this, slot);
            if (text.toLowerCase().contains("@" + name.toLowerCase())
                    || text.toLowerCase().contains("@akun" + slot)
                    || text.toLowerCase().contains("@acc" + slot)) mentioned.add(slot);
        }
        return mentioned.isEmpty() ? used : mentioned;
    }

    private void renderMessages() {
        messages.removeAllViews();
        JSONArray history = Store.talkHistory(this);
        if (history.length() == 0) {
            LinearLayout c = Ui.cardView(this);
            c.addView(Ui.muted(this, t("Ruangan masih kosong. Kirim pesan pertamamu.",
                    "The room is empty. Send your first message."), 14));
            messages.addView(c);
        }
        for (int i = 0; i < history.length(); i++) {
            JSONObject m = history.optJSONObject(i);
            if (m == null) continue;
            int slot = m.optInt("slot", 0);
            LinearLayout c = Ui.cardView(this);
            // Gelembung maks ~85% lebar: sisakan ruang di sisi berlawanan pengirim.
            int sideGap = Math.round(Ui.dp(this, Ui.screenWidthDp(this)) * 0.15f);
            LinearLayout.LayoutParams bubbleLp = (LinearLayout.LayoutParams) c.getLayoutParams();
            if (slot == 0) bubbleLp.setMargins(Ui.dp(this, 16) + sideGap, Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 6));
            else bubbleLp.setMargins(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16) + sideGap, Ui.dp(this, 6));
            c.setLayoutParams(bubbleLp);
            LinearLayout head = Ui.row(this);
            if (slot > 0) head.addView(Ui.avatar(this, slot, 32));
            TextView name = Ui.text(this, m.optString("from", "?"), 14, true);
            name.setPadding(Ui.dp(this, 8), 0, 0, 0);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            head.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(Ui.muted(this, "  " + new SimpleDateFormat("HH:mm", Locale.US)
                    .format(new Date(m.optLong("at", 0))), 12));
            c.addView(head);
            boolean failed = slot > 0 && m.has("ok") && !m.optBoolean("ok", true);
            TextView body = Ui.text(this, (failed ? t("Gagal: ", "Failed: ") : "") + m.optString("text", ""), 15, false);
            body.setTextIsSelectable(true);
            c.addView(body);
            LinearLayout actions = Ui.row(this);
            Button copy = Ui.button(this, t("Salin", "Copy"), false);
            Ui.setIconText(copy, Ui.I_COPY, t("Salin", "Copy"));
            final String copyText = m.optString("text", "");
            copy.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Muse Talk", copyText));
                toast(t("Balasan disalin", "Reply copied"));
            });
            actions.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (failed && !m.optString("prompt", "").isEmpty()) {
                Button retry = Ui.button(this, t("Kirim ulang", "Retry"), true);
                Ui.setIconText(retry, Ui.I_RETRY, t("Kirim ulang", "Retry"));
                final int fSlot = slot;
                final String prompt = m.optString("prompt", "");
                retry.setOnClickListener(v -> {
                    Jobs.start(this, "talk", prompt, List.of(fSlot));
                    toast(t("Mengirim ulang ke ", "Retrying to ") + Store.slotName(this, fSlot) + "…");
                    pollReplies();
                });
                actions.addView(retry, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            c.addView(actions);
            messages.addView(c);
        }
        // indikator "sedang menjawab" per akun selama job talk berjalan
        JSONObject st = Store.json(this, "job_status.json");
        if ("talk".equals(st.optString("mode", "")) && "running".equals(st.optString("state", ""))) {
            JSONObject job = Store.json(this, "job.json");
            JSONArray targets = job.optJSONArray("targets");
            JSONArray done = st.optJSONArray("results");
            java.util.Set<Integer> doneSlots = new java.util.HashSet<>();
            if (done != null) for (int i = 0; i < done.length(); i++) {
                JSONObject r = done.optJSONObject(i);
                if (r != null) doneSlots.add(r.optInt("slot", -1));
            }
            if (targets != null) for (int i = 0; i < targets.length(); i++) {
                int tSlot = targets.optInt(i, -1);
                if (tSlot < 1 || doneSlots.contains(tSlot)) continue;
                LinearLayout c = Ui.cardView(this);
                LinearLayout r = Ui.row(this);
                r.addView(Ui.avatar(this, tSlot, 32));
                r.addView(Ui.muted(this, "  " + Store.slotName(this, tSlot)
                        + t(" sedang menjawab…", " is replying…"), 14));
                c.addView(r);
                messages.addView(c);
            }
        }
        scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
    }
    private void pollReplies() {
        ui.postDelayed(new Runnable() {
            int ticks = 0; int lastCount = -1;
            @Override public void run() {
                int count = Store.talkHistory(TalkActivity.this).length();
                JSONObject stNow = Store.json(TalkActivity.this, "job_status.json");
                int doneNow = stNow.optInt("done", 0) * 1000 + count;
                if (doneNow != lastCount) { lastCount = doneNow; renderMessages(); }
                JSONObject st = Store.json(TalkActivity.this, "job_status.json");
                if ("done".equals(st.optString("state", "")) && "talk".equals(st.optString("mode", ""))) {
                    renderMessages();
                    return;
                }
                if (++ticks < 160) ui.postDelayed(this, 3000);
            }
        }, 3000);
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
