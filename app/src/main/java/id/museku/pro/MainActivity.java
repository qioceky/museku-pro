package id.museku.pro;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private int tab = 0; // 0 Akun 1 Monitor 2 Sesi 3 Pengaturan
    private LinearLayout content;
    private LinearLayout navBar;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int pendingAvatarSlot = -1;
    private String pendingSaf = ""; // export|import
    private TextView vpnText;
    private TextView updateText;

    private String t(String id, String en) { return Store.t(this, id, en); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        buildUi();
        if ("1".equals(Store.setting(this, "keepalive", "0"))) startKeepAlive();
    }
    @Override protected void onResume() { super.onResume(); render(); }

    private void buildUi() {
        LinearLayout root = Ui.col(this);
        root.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Ui.applyWallpaper(this, root);

        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 20), Ui.dp(this, 36), Ui.dp(this, 16), Ui.dp(this, 8));
        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.text(this, "MuseKu Pro", 24, true));
        titles.addView(Ui.muted(this, t("Semua akun Muse, satu tempat", "All your Muse accounts, one place"), 13));
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button talk = Ui.button(this, "Muse Talk", true);
        talk.setOnClickListener(v -> startActivity(new Intent(this, TalkActivity.class)));
        header.addView(talk);
        Button bc = Ui.button(this, "Broadcast", false);
        bc.setOnClickListener(v -> startActivity(new Intent(this, BroadcastActivity.class)));
        header.addView(bc);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        content = Ui.col(this);
        content.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navBar = Ui.row(this);
        navBar.setBackground(Ui.rounded(Ui.card(this), 0, this));
        navBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 20));
        String[] labels = {t("Akun", "Accounts"), "Monitor", t("Sesi", "Sessions"), t("Pengaturan", "Settings")};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(labels[i]); b.setAllCaps(false); b.setTextSize(13);
            b.setOnClickListener(v -> { tab = idx; render(); });
            navBar.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(navBar);
        setContentView(root);
    }

    private void render() {
        if (content == null) return;
        for (int i = 0; i < navBar.getChildCount(); i++) {
            Button b = (Button) navBar.getChildAt(i);
            b.setBackground(Ui.rounded(i == tab ? Ui.ACCENT : Ui.card(this), 14, this));
            b.setTextColor(i == tab ? 0xFFFFFFFF : Ui.text(this));
        }
        content.removeAllViews();
        switch (tab) {
            case 0: renderAccounts(); break;
            case 1: renderMonitor(); break;
            case 2: renderSessions(); break;
            default: renderSettings();
        }
    }

    // ---------- tab Akun ----------
    private void renderAccounts() {
        boolean grid = !"list".equals(Store.setting(this, "layout", "grid"));
        List<Integer> used = new ArrayList<>(), free = new ArrayList<>();
        for (int i = 1; i <= Store.SLOT_TOTAL; i++) (Store.slotUsed(this, i) ? used : free).add(i);
        TextView head = Ui.muted(this, t("AKUN TERTAUT DI PERANGKAT INI", "ACCOUNTS LINKED ON THIS DEVICE")
                + " · " + used.size() + "/" + Store.SLOT_TOTAL, 12);
        head.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 4));
        content.addView(head);
        if (grid) {
            GridLayout g = new GridLayout(this);
            g.setColumnCount(4);
            g.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
            for (int slot : used) g.addView(accountCell(slot));
            if (!free.isEmpty()) g.addView(addCell(free.get(0)));
            content.addView(g);
        } else {
            for (int slot : used) content.addView(accountRow(slot));
            if (!free.isEmpty()) {
                LinearLayout card = Ui.cardView(this);
                Button add = Ui.button(this, "+ " + t("Tambahkan Akun", "Add Account"), true);
                int next = free.get(0);
                add.setOnClickListener(v -> openSlot(next));
                card.addView(add);
                content.addView(card);
            }
        }
        if (used.isEmpty()) {
            LinearLayout card = Ui.cardView(this);
            card.addView(Ui.text(this, t("Belum ada akun tertaut", "No linked accounts yet"), 16, true));
            card.addView(Ui.muted(this, t("Ketuk tombol tambah untuk masuk akun Muse pertamamu.",
                    "Tap add to sign in to your first Muse account."), 14));
            content.addView(card);
        }
    }

    private View accountCell(int slot) {
        LinearLayout cell = Ui.col(this);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setBackground(Ui.rounded(Ui.card(this), 18, this));
        cell.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0; lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        cell.setLayoutParams(lp);
        cell.addView(Ui.avatar(this, slot, 52));
        TextView name = Ui.text(this, Store.slotName(this, slot), 13, true);
        name.setGravity(Gravity.CENTER); name.setMaxLines(1);
        cell.addView(name);
        cell.addView(Ui.muted(this, statusLine(slot), 11));
        cell.setOnClickListener(v -> openSlot(slot));
        cell.setOnLongClickListener(v -> { slotMenu(slot); return true; });
        return cell;
    }
    private View accountRow(int slot) {
        LinearLayout card = Ui.cardView(this);
        LinearLayout row = Ui.row(this);
        row.addView(Ui.avatar(this, slot, 48));
        LinearLayout texts = Ui.col(this);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(Ui.text(this, Store.slotName(this, slot), 16, true));
        texts.addView(Ui.muted(this, statusLine(slot), 13));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button open = Ui.button(this, t("Buka", "Open"), true);
        open.setOnClickListener(v -> openSlot(slot));
        row.addView(open);
        card.addView(row);
        card.setOnLongClickListener(v -> { slotMenu(slot); return true; });
        return card;
    }
    private View addCell(int next) {
        LinearLayout cell = Ui.col(this);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setBackground(Ui.rounded(Ui.card(this), 18, this));
        cell.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0; lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        cell.setLayoutParams(lp);
        TextView plus = Ui.text(this, "+", 34, true);
        plus.setTextColor(Ui.ACCENT); plus.setGravity(Gravity.CENTER);
        cell.addView(plus);
        cell.addView(Ui.muted(this, t("Tambah", "Add"), 12));
        cell.setOnClickListener(v -> openSlot(next));
        return cell;
    }
    private String statusLine(int slot) {
        JSONObject w = Store.work(this, slot);
        String base;
        if (Store.isWarm(this, slot)) base = w.optBoolean("working", false)
                ? t("Sedang bekerja", "Working") : t("Tab hangat", "Warm tab");
        else base = t("Diam", "Idle");
        JSONObject p = Store.proxy(this, slot);
        if (p.optBoolean("enabled", false)) base += " · proxy";
        return base;
    }
    private void openSlot(int slot) {
        Intent i = new Intent(this, Store.accClass(slot));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }
    private void slotMenu(int slot) {
        String[] items = {
            t("Buka akun", "Open account"),
            t("Ganti nama slot", "Rename slot"),
            t("Pasang custom avatar", "Set custom avatar"),
            t("Hapus custom avatar", "Remove custom avatar"),
            t("Proxy akun ini", "Proxy for this account"),
            t("Reset slot (hapus login)", "Reset slot (delete login)"),
        };
        new AlertDialog.Builder(this).setTitle(Store.slotName(this, slot))
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: openSlot(slot); break;
                        case 1: renameSlot(slot); break;
                        case 2: pickAvatar(slot); break;
                        case 3: Store.customAvatarFile(this, slot).delete(); render(); break;
                        case 4: proxyDialog("slot" + slot, Store.slotName(this, slot)); break;
                        case 5: confirmReset(slot); break;
                    }
                }).show();
    }
    private void renameSlot(int slot) {
        EditText input = new EditText(this);
        input.setText(Store.slotName(this, slot));
        new AlertDialog.Builder(this).setTitle(t("Nama slot", "Slot name")).setView(input)
                .setPositiveButton(t("Simpan", "Save"), (d, w) -> {
                    Store.setSlotName(this, slot, input.getText().toString().trim());
                    render();
                }).setNegativeButton(t("Batal", "Cancel"), null).show();
    }
    private void confirmReset(int slot) {
        new AlertDialog.Builder(this).setTitle(t("Reset ", "Reset ") + Store.slotName(this, slot) + "?")
                .setMessage(t("Semua data login, cookie, dan penyimpanan slot ini akan dihapus. Slot lain tidak terpengaruh.",
                        "All login data, cookies, and storage for this slot will be deleted. Other slots are not affected."))
                .setPositiveButton("Reset", (d, w) -> {
                    Intent i = new Intent(BaseAccountActivity.ACTION_RESET);
                    i.setPackage(getPackageName()); i.putExtra("slot", slot);
                    sendBroadcast(i);
                    // bila proses slot mati, tandai tidak terpakai; cookie dibersihkan saat slot dibuka berikutnya lewat reset ulang
                    Store.setSlotUsed(this, slot, false);
                    Store.clearWarm(this, slot);
                    render();
                }).setNegativeButton(t("Batal", "Cancel"), null).show();
    }
    private void pickAvatar(int slot) {
        pendingAvatarSlot = slot;
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
        pick.setType("image/*"); pick.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(pick, t("Pilih gambar", "Choose image")), 51);
    }

    // ---------- tab Monitor ----------
    private void renderMonitor() {
        LinearLayout card = Ui.cardView(this);
        card.addView(Ui.text(this, t("Pemakaian & status akun", "Account usage & status"), 17, true));
        card.addView(Ui.muted(this, t("Probe membaca seksi Usage di halaman Muse tiap akun. Hasil jujur: bila tidak terbaca, ditampilkan apa adanya.",
                "The probe reads the Usage section on each account's Muse page. Honest results: unreadable is shown as-is."), 13));
        LinearLayout row = Ui.row(this);
        Button syncAll = Ui.button(this, t("Sinkronkan semua", "Sync all"), true);
        syncAll.setOnClickListener(v -> startJob("usage", "", usedSlots()));
        row.addView(syncAll);
        Button diag = Ui.button(this, t("Diagnostik", "Diagnostics"), false);
        diag.setOnClickListener(v -> startActivity(new Intent(this, DiagnosticsActivity.class)));
        row.addView(diag);
        Button log = Ui.button(this, t("Log Unduhan", "Download Log"), false);
        log.setOnClickListener(v -> startActivity(new Intent(this, DownloadLogActivity.class)));
        row.addView(log);
        card.addView(row);
        LinearLayout notifyRow = Ui.row(this);
        TextView notifyLabel = Ui.text(this, t("Notifikasi pesan baru (slot hangat)", "New-message notifications (warm slots)"), 14, false);
        notifyRow.addView(notifyLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked("1".equals(Store.setting(this, "acc_notify", "0")));
        sw.setOnCheckedChangeListener((b, checked) -> {
            if (checked && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 61);
            Store.setSetting(this, "acc_notify", checked ? "1" : "0");
        });
        notifyRow.addView(sw);
        card.addView(notifyRow);
        content.addView(card);

        List<Integer> used = usedSlots();
        if (used.isEmpty()) {
            LinearLayout c = Ui.cardView(this);
            c.addView(Ui.muted(this, t("Belum ada akun yang masuk.", "No signed-in accounts yet."), 14));
            content.addView(c);
        }
        for (int slot : used) {
            LinearLayout c = Ui.cardView(this);
            LinearLayout r = Ui.row(this);
            r.addView(Ui.avatar(this, slot, 40));
            LinearLayout texts = Ui.col(this);
            texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
            texts.addView(Ui.text(this, Store.slotName(this, slot), 16, true));
            texts.addView(Ui.muted(this, statusLine(slot), 13));
            r.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button sync = Ui.button(this, t("Baca usage", "Read usage"), false);
            sync.setOnClickListener(v -> startJob("usage", "", List.of(slot)));
            r.addView(sync);
            c.addView(r);
            JSONObject u = Store.usage(this, slot);
            if (u.length() == 0) {
                c.addView(Ui.muted(this, t("Pemakaian belum terbaca. Ketuk Baca usage.", "Usage not read yet. Tap Read usage."), 13));
            } else if (!u.optBoolean("ok", false)) {
                c.addView(Ui.muted(this, t("Pemakaian belum terbaca dari halaman akun", "Usage could not be read from the account page")
                        + " · " + stamp(u.optLong("at", 0)), 13));
            } else {
                String summary = u.optString("summary", "");
                if (!u.optString("tokensLeft", "").isEmpty())
                    c.addView(Ui.text(this, t("Token ekstra tersisa: ", "Extra tokens left: ") + u.optString("tokensLeft"), 14, true));
                if (!u.optString("weeklyReset", "").isEmpty())
                    c.addView(Ui.muted(this, t("Batas mingguan reset: ", "Weekly limit resets: ") + u.optString("weeklyReset"), 13));
                if (!summary.isEmpty()) c.addView(Ui.muted(this, summary, 12));
                c.addView(Ui.muted(this, t("Terakhir diperbarui: ", "Last updated: ") + stamp(u.optLong("at", 0)), 12));
            }
            content.addView(c);
        }
    }
    private String stamp(long at) {
        if (at <= 0) return "-";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(at));
    }
    private List<Integer> usedSlots() {
        List<Integer> out = new ArrayList<>();
        for (int i = 1; i <= Store.SLOT_TOTAL; i++) if (Store.slotUsed(this, i)) out.add(i);
        return out;
    }
    void startJob(String mode, String message, List<Integer> targets) {
        if (targets.isEmpty()) { toast(t("Belum ada akun tertaut.", "No linked accounts yet.")); return; }
        try {
            JSONObject job = new JSONObject();
            job.put("id", String.valueOf(System.currentTimeMillis()));
            job.put("mode", mode);
            job.put("message", message);
            JSONArray arr = new JSONArray();
            for (int s : targets) arr.put(s);
            job.put("targets", arr);
            Store.putJson(this, "job.json", job);
        } catch (Exception ignored) {}
        Intent svc = new Intent(this, BroadcastService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc); else startService(svc);
        toast(t("Proses berjalan di latar belakang…", "Running in background…"));
        pollJobStatus();
    }
    private void pollJobStatus() {
        ui.postDelayed(new Runnable() {
            int ticks = 0;
            @Override public void run() {
                JSONObject st = Store.json(MainActivity.this, "job_status.json");
                if ("done".equals(st.optString("state", "")) || ++ticks > 120) { render(); return; }
                ui.postDelayed(this, 3000);
            }
        }, 3000);
    }

    // ---------- tab Sesi ----------
    private void renderSessions() {
        LinearLayout card = Ui.cardView(this);
        card.addView(Ui.text(this, t("Tab hangat & cookie login", "Warm tabs & login cookies"), 17, true));
        card.addView(Ui.muted(this, t("Maks ", "Max ") + Store.WARM_CAP + t(" tab hangat di RAM. Menutup tab melepaskan memori WebView tanpa menghapus cookie login.",
                " warm tabs in RAM. Closing a tab releases WebView memory without deleting login cookies."), 13));
        content.addView(card);
        List<Integer> warm = Store.warmSlots(this);
        if (warm.isEmpty()) {
            LinearLayout c = Ui.cardView(this);
            c.addView(Ui.muted(this, t("Tidak ada tab hangat saat ini.", "No warm tabs right now."), 14));
            content.addView(c);
        }
        for (int slot : warm) {
            LinearLayout c = Ui.cardView(this);
            LinearLayout r = Ui.row(this);
            r.addView(Ui.avatar(this, slot, 40));
            LinearLayout texts = Ui.col(this);
            texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
            texts.addView(Ui.text(this, Store.slotName(this, slot), 16, true));
            texts.addView(Ui.muted(this, statusLine(slot), 13));
            r.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button close = Ui.button(this, t("Tutup tab", "Close tab"), false);
            close.setOnClickListener(v -> {
                Intent i = new Intent(BaseAccountActivity.ACTION_CLOSE);
                i.setPackage(getPackageName()); i.putExtra("slot", slot);
                sendBroadcast(i);
                Store.clearWarm(this, slot);
                ui.postDelayed(this::render, 600);
            });
            r.addView(close);
            c.addView(r);
            content.addView(c);
        }
        LinearLayout cookieCard = Ui.cardView(this);
        cookieCard.addView(Ui.text(this, t("Cookie Login Tersimpan", "Saved Login Cookies"), 16, true));
        for (int slot : usedSlots())
            cookieCard.addView(Ui.muted(this, "• " + Store.slotName(this, slot)
                    + (Store.isWarm(this, slot) ? " · " + t("hangat", "warm") : ""), 13));
        LinearLayout row = Ui.row(this);
        Button exp = Ui.button(this, t("Export sesi", "Export sessions"), true);
        exp.setOnClickListener(v -> startExport());
        row.addView(exp);
        Button imp = Ui.button(this, t("Import sesi", "Import sessions"), false);
        imp.setOnClickListener(v -> {
            pendingSaf = "import";
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.setType("application/json"); pick.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(pick, 71);
        });
        row.addView(imp);
        cookieCard.addView(row);
        cookieCard.addView(Ui.muted(this, t("Export berisi cookie muse.ai per slot (tanpa password proxy). Jaga file-nya seperti kata sandi.",
                "Export contains per-slot muse.ai cookies (no proxy passwords). Guard the file like a password."), 12));
        content.addView(cookieCard);
    }

    private void startExport() {
        List<Integer> used = usedSlots();
        if (used.isEmpty()) { toast(t("Belum ada akun tertaut.", "No linked accounts yet.")); return; }
        toast(t("Mengumpulkan cookie dari tiap slot…", "Collecting cookies from each slot…"));
        startJob("export", "", used);
        ui.postDelayed(new Runnable() {
            int ticks = 0;
            @Override public void run() {
                JSONObject st = Store.json(MainActivity.this, "job_status.json");
                if ("done".equals(st.optString("state", "")) && "export".equals(st.optString("mode", ""))) {
                    pendingSaf = "export";
                    Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    create.setType("application/json");
                    create.putExtra(Intent.EXTRA_TITLE, "museku-sesi.json");
                    create.addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(create, 72);
                    return;
                }
                if (++ticks < 40) ui.postDelayed(this, 2000);
                else toast(t("Export timeout, coba lagi.", "Export timed out, try again."));
            }
        }, 2000);
    }

    // ---------- tab Pengaturan ----------
    private void renderSettings() {
        LinearLayout appearance = Ui.cardView(this);
        appearance.addView(Ui.text(this, t("Tampilan, wallpaper, dan tema", "Appearance, wallpaper, and theme"), 17, true));
        appearance.addView(choiceRow(t("Tema", "Theme"), new String[][]{
                {"system", t("Sistem", "System")}, {"light", t("Terang", "Light")}, {"dark", t("Gelap", "Dark")}}, "theme"));
        appearance.addView(choiceRow("Wallpaper", new String[][]{
                {"none", t("Polos", "Plain")}, {"aurora", "Aurora"}, {"senja", t("Senja", "Dusk")},
                {"hutan", t("Hutan", "Forest")}, {"laut", t("Laut", "Sea")}}, "wallpaper"));
        Button customWp = Ui.button(this, t("Wallpaper custom dari galeri", "Custom wallpaper from gallery"), false);
        customWp.setOnClickListener(v -> {
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.setType("image/*"); pick.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(pick, "Wallpaper"), 52);
        });
        appearance.addView(customWp);
        appearance.addView(choiceRow(t("Tampilan daftar akun", "Account list layout"), new String[][]{
                {"grid", "Grid"}, {"list", t("Daftar", "List")}}, "layout"));
        appearance.addView(choiceRow(t("Bahasa", "Language"), new String[][]{
                {"id", "Bahasa Indonesia"}, {"en", "English"}}, "lang"));
        content.addView(appearance);

        LinearLayout keep = Ui.cardView(this);
        keep.addView(Ui.text(this, t("Jaga slot tetap hidup", "Keep slots alive"), 17, true));
        keep.addView(Ui.muted(this, t("Membantu Android tidak menutup slot hangat di latar belakang. Baterai lebih boros saat menyala.",
                "Helps Android keep warm slots open in the background. Uses more battery while on."), 13));
        Switch ksw = new Switch(this);
        ksw.setChecked("1".equals(Store.setting(this, "keepalive", "0")));
        ksw.setOnCheckedChangeListener((b, checked) -> {
            if (checked && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 62);
            Store.setSetting(this, "keepalive", checked ? "1" : "0");
            if (checked) startKeepAlive(); else stopService(new Intent(this, KeepAliveService.class));
        });
        keep.addView(ksw);
        content.addView(keep);

        LinearLayout proxy = Ui.cardView(this);
        proxy.addView(Ui.text(this, "Proxy", 17, true));
        proxy.addView(Ui.muted(this, t("Proxy sendiri per akun (ketuk lama kartu akun), atau satu proxy untuk semua akun di sini. Berlaku saat slot dibuka ulang.",
                "Your own proxy per account (long-press an account card), or one proxy for all accounts here. Applies when the slot is reopened."), 13));
        JSONObject g = Store.proxyRaw(this, "global");
        proxy.addView(Ui.muted(this, t("Global: ", "Global: ") + (g.optBoolean("enabled", false)
                ? g.optString("type", "http") + "://" + g.optString("host") + ":" + g.optInt("port")
                : t("mati", "off")), 13));
        Button gp = Ui.button(this, t("Proxy semua akun", "Proxy for all accounts"), false);
        gp.setOnClickListener(v -> proxyDialog("global", t("Semua akun", "All accounts")));
        proxy.addView(gp);
        content.addView(proxy);

        LinearLayout vpn = Ui.cardView(this);
        vpn.addView(Ui.text(this, t("VPN & IP keluar", "VPN & outgoing IP"), 17, true));
        vpnText = Ui.muted(this, t("Belum dicek.", "Not checked yet."), 14);
        vpn.addView(vpnText);
        LinearLayout vrow = Ui.row(this);
        Button check = Ui.button(this, t("Cek sekarang", "Check now"), true);
        check.setOnClickListener(v -> checkVpnIp());
        vrow.addView(check);
        Button checkAcc = Ui.button(this, t("IP per akun (proxy)", "Per-account IP (proxy)"), false);
        checkAcc.setOnClickListener(v -> { startJob("ip", "", usedSlots()); ui.postDelayed(this::showAccountIps, 20000); });
        vrow.addView(checkAcc);
        vpn.addView(vrow);
        content.addView(vpn);

        LinearLayout update = Ui.cardView(this);
        update.addView(Ui.text(this, t("Update aplikasi", "App update"), 17, true));
        updateText = Ui.muted(this, t("Versi saat ini 1.0.0. Cek rilis terbaru di GitHub.",
                "Current version 1.0.0. Check the latest GitHub release."), 14);
        update.addView(updateText);
        Button upd = Ui.button(this, t("Cek update", "Check for updates"), true);
        upd.setOnClickListener(v -> checkUpdate());
        update.addView(upd);
        content.addView(update);

        LinearLayout about = Ui.cardView(this);
        about.addView(Ui.text(this, t("Tentang MuseKu Pro", "About MuseKu Pro"), 17, true));
        about.addView(Ui.muted(this, t("Wrapper multi-akun Muse: 20 slot terisolasi proses, Broadcast, Muse Talk, proxy per akun, monitor usage. Login langsung ke muse.ai; kredensial tidak disentuh aplikasi.",
                "Multi-account Muse wrapper: 20 process-isolated slots, Broadcast, Muse Talk, per-account proxy, usage monitor. You sign in directly on muse.ai; the app never touches credentials."), 13));
        content.addView(about);
    }

    private View choiceRow(String label, String[][] options, String key) {
        LinearLayout wrap = Ui.col(this);
        wrap.addView(Ui.muted(this, label, 13));
        LinearLayout row = Ui.row(this);
        String current = Store.setting(this, key, options[0][0]);
        for (String[] opt : options) {
            Button b = Ui.button(this, opt[1], opt[0].equals(current));
            b.setOnClickListener(v -> {
                Store.setSetting(this, key, opt[0]);
                if ("lang".equals(key) || "theme".equals(key) || "wallpaper".equals(key)) recreate();
                else render();
            });
            row.addView(b);
        }
        wrap.addView(row);
        return wrap;
    }

    private void startKeepAlive() {
        Intent svc = new Intent(this, KeepAliveService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc); else startService(svc);
        } catch (Exception ignored) {}
    }

    void proxyDialog(String key, String title) {
        JSONObject p = Store.proxyRaw(this, key);
        LinearLayout form = Ui.col(this);
        form.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        Switch enabled = new Switch(this);
        enabled.setText(t("Aktif", "Enabled"));
        enabled.setChecked(p.optBoolean("enabled", false));
        form.addView(enabled);
        EditText type = field(form, t("Tipe (http/socks5)", "Type (http/socks5)"), p.optString("type", "http"));
        EditText host = field(form, "Host", p.optString("host", ""));
        EditText port = field(form, "Port", p.optInt("port", 0) > 0 ? String.valueOf(p.optInt("port")) : "");
        port.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        EditText user = field(form, "Username (opsional)", p.optString("user", ""));
        EditText pass = field(form, "Password (opsional)", p.optString("pass", ""));
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("Proxy — " + title).setView(form)
                .setPositiveButton(t("Simpan", "Save"), (d, w) -> {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("enabled", enabled.isChecked());
                        String ty = type.getText().toString().trim().toLowerCase();
                        o.put("type", "socks5".equals(ty) ? "socks5" : "http");
                        o.put("host", host.getText().toString().trim());
                        o.put("port", Integer.parseInt(port.getText().toString().trim().isEmpty() ? "0" : port.getText().toString().trim()));
                        o.put("user", user.getText().toString().trim());
                        o.put("pass", pass.getText().toString());
                        Store.saveProxy(this, key, o);
                        toast(t("Proxy tersimpan. Buka ulang slot agar berlaku.", "Proxy saved. Reopen the slot to apply."));
                        render();
                    } catch (Exception e) { toast("Error: " + e.getMessage()); }
                }).setNegativeButton(t("Batal", "Cancel"), null).show();
    }
    private EditText field(LinearLayout form, String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setText(value); e.setSingleLine(true);
        form.addView(e);
        return e;
    }

    // ---------- VPN & IP ----------
    private void checkVpnIp() {
        vpnText.setText(t("Mengecek…", "Checking…"));
        new Thread(() -> {
            boolean vpn = false;
            try {
                ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
                Network net = cm != null ? cm.getActiveNetwork() : null;
                NetworkCapabilities caps = net != null ? cm.getNetworkCapabilities(net) : null;
                vpn = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
            } catch (Exception ignored) {}
            String ip = fetchText("https://api.ipify.org");
            final boolean fVpn = vpn;
            ui.post(() -> {
                if (vpnText != null) vpnText.setText(
                        (fVpn ? t("VPN aktif", "VPN active") : t("VPN tidak terdeteksi", "No VPN detected"))
                        + "\nIP: " + (ip == null ? t("gagal dibaca", "could not read") : ip.trim()));
            });
        }).start();
    }
    private void showAccountIps() {
        StringBuilder sb = new StringBuilder();
        for (int slot : usedSlots()) {
            JSONObject o = Store.json(this, "ip_" + slot + ".json");
            sb.append(Store.slotName(this, slot)).append(": ")
              .append(o.optString("ip", "").isEmpty() ? t("belum terbaca", "not read") : o.optString("ip"))
              .append("\n");
        }
        new AlertDialog.Builder(this).setTitle(t("IP per akun", "Per-account IP"))
                .setMessage(sb.toString().trim())
                .setPositiveButton("OK", null).show();
    }
    private String fetchText(String url) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000); conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", "MuseKuPro/1.0.0");
            try (InputStream in = conn.getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) { return null; }
    }

    // ---------- update in-app ----------
    private void checkUpdate() {
        updateText.setText(t("Mengecek GitHub…", "Checking GitHub…"));
        new Thread(() -> {
            String body = fetchText("https://api.github.com/repos/qioceky/museku-pro/releases/latest");
            if (body == null) {
                ui.post(() -> { if (updateText != null) updateText.setText(t("Gagal mengecek update.", "Update check failed.")); });
                return;
            }
            try {
                JSONObject rel = new JSONObject(body);
                String tag = rel.optString("tag_name", "");
                String latest = tag.replaceFirst("^v", "");
                JSONArray assets = rel.optJSONArray("assets");
                String apkUrl = "";
                if (assets != null) for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a != null && a.optString("name", "").endsWith(".apk"))
                        apkUrl = a.optString("browser_download_url", "");
                }
                final String fLatest = latest, fUrl = apkUrl;
                ui.post(() -> {
                    if (compareVersion(latest, "1.0.0") <= 0) {
                        if (updateText != null) updateText.setText(t("Sudah versi terbaru (", "Already up to date (") + latest + ").");
                    } else if (fUrl.isEmpty()) {
                        if (updateText != null) updateText.setText(t("Versi ", "Version ") + latest + t(" tersedia, tapi tanpa aset APK.", " available, but no APK asset."));
                    } else {
                        new AlertDialog.Builder(this).setTitle(t("Update tersedia", "Update available"))
                                .setMessage(t("Versi ", "Version ") + fLatest + t(" tersedia. Unduh dan pasang sekarang?",
                                        " is available. Download and install now?"))
                                .setPositiveButton(t("Unduh", "Download"), (d, w) -> downloadUpdate(fUrl))
                                .setNegativeButton(t("Nanti", "Later"), null).show();
                    }
                });
            } catch (Exception e) {
                ui.post(() -> { if (updateText != null) updateText.setText(t("Gagal membaca data rilis.", "Could not parse release data.")); });
            }
        }).start();
    }
    private int compareVersion(String a, String b) {
        String[] pa = a.split("\\."), pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int va = i < pa.length ? parseIntSafe(pa[i]) : 0;
            int vb = i < pb.length ? parseIntSafe(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }
    private int parseIntSafe(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); } catch (Exception e) { return 0; }
    }
    private void downloadUpdate(String url) {
        toast(t("Mengunduh update…", "Downloading update…"));
        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setInstanceFollowRedirects(true);
                File out = new File(getCacheDir(), "update.apk");
                try (InputStream in = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
                    in.transferTo(fos);
                }
                ui.post(() -> {
                    Uri uri = Uri.parse("content://id.museku.pro.update/update.apk");
                    Intent install = new Intent(Intent.ACTION_VIEW);
                    install.setDataAndType(uri, "application/vnd.android.package-archive");
                    install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { startActivity(install); }
                    catch (Exception e) { toast(t("Gagal membuka installer: ", "Could not open installer: ") + e.getMessage()); }
                });
            } catch (Exception e) {
                ui.post(() -> toast(t("Unduhan update gagal: ", "Update download failed: ") + e.getMessage()));
            }
        }).start();
    }

    // ---------- hasil picker / SAF ----------
    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (code == 51 && pendingAvatarSlot > 0) {
                Bitmap bmp = decodeUri(uri);
                if (bmp != null) {
                    Bitmap sq = centerSquare(bmp, 320);
                    try (FileOutputStream out = new FileOutputStream(Store.customAvatarFile(this, pendingAvatarSlot))) {
                        sq.compress(Bitmap.CompressFormat.PNG, 100, out);
                    }
                    toast(t("Custom avatar dipasang", "Custom avatar set"));
                }
                pendingAvatarSlot = -1;
                render();
            } else if (code == 52) {
                Bitmap bmp = decodeUri(uri);
                if (bmp != null) {
                    try (FileOutputStream out = new FileOutputStream(Store.file(this, "wallpaper.jpg"))) {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out);
                    }
                    Store.setSetting(this, "wallpaper", "custom");
                    recreate();
                }
            } else if (code == 72) { // export SAF
                JSONObject root = new JSONObject();
                root.put("app", "MuseKu Pro");
                root.put("version", 1);
                JSONArray slots = new JSONArray();
                for (int slot : usedSlots()) slots.put(Store.json(this, "export_" + slot + ".json"));
                root.put("slots", slots);
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out != null) out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                }
                toast(t("Sesi diexport.", "Sessions exported."));
            } else if (code == 71) { // import SAF
                String text;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                JSONObject root = new JSONObject(text);
                JSONArray slots = root.optJSONArray("slots");
                List<Integer> targets = new ArrayList<>();
                if (slots != null) for (int i = 0; i < slots.length(); i++) {
                    JSONObject s = slots.optJSONObject(i);
                    if (s == null) continue;
                    int slot = s.optInt("slot", -1);
                    if (slot < 1 || slot > Store.SLOT_TOTAL) continue;
                    Store.putJson(this, "import_" + slot + ".json", s);
                    if (!s.optString("name", "").isEmpty()) Store.setSlotName(this, slot, s.optString("name"));
                    targets.add(slot);
                }
                if (targets.isEmpty()) toast(t("File tidak berisi sesi valid.", "File contains no valid sessions."));
                else startJob("import", "", targets);
            }
        } catch (Exception e) {
            toast("Error: " + e.getMessage());
        }
    }
    private Bitmap decodeUri(Uri uri) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in);
        }
    }
    private Bitmap centerSquare(Bitmap bmp, int size) {
        int side = Math.min(bmp.getWidth(), bmp.getHeight());
        Bitmap cropped = Bitmap.createBitmap(bmp, (bmp.getWidth() - side) / 2, (bmp.getHeight() - side) / 2, side, side);
        return Bitmap.createScaledBitmap(cropped, size, size, true);
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
