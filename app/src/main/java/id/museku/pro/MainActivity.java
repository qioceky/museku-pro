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
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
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
    private String searchQuery = "";
    private String pendingExportPassword = "";
    private static boolean pinUnlocked = false;

    String appVersion() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "1.1.2"; }
    }

    private String t(String id, String en) { return Store.t(this, id, en); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        buildUi();
        maybePinGate();
        if ("1".equals(Store.setting(this, "keepalive", "0"))) startKeepAlive();
    }
    @Override protected void onResume() { super.onResume(); render(); maybeAutoSyncUsage(); }

    private void buildUi() {
        LinearLayout root = Ui.col(this);
        root.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Ui.applyWallpaper(this, root);
        Ui.applyInsets(root);
        LinearLayout inner = Ui.centeredColumn(this);
        root.addView(inner);

        // Header gaya Musenatix: logo + nama/subjudul satu baris, aksi = tombol ikon lingkaran.
        LinearLayout header = Ui.row(this);
        header.setBackground(Ui.glass(this, 28));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 8));
        header.setLayoutParams(hlp);
        header.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        header.addView(Ui.logo(this, 44));
        LinearLayout titles = Ui.col(this);
        titles.setPadding(Ui.dp(this, 12), 0, 0, 0);
        TextView appName = Ui.text(this, "MuseKu Pro", 20, true);
        appName.setSingleLine(true);
        appName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(appName);
        TextView appSub = Ui.muted(this, t("Semua akun Muse, satu tempat", "All your Muse accounts, one place"), 12);
        appSub.setTextColor(Ui.subtitle(this));
        appSub.setSingleLine(true);
        appSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(appSub);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button talk = Ui.iconButton(this, Ui.I_COMMENTS, "Muse Talk", true);
        talk.setOnClickListener(v -> startActivity(new Intent(this, TalkActivity.class)));
        header.addView(talk);
        Button bc = Ui.iconButton(this, Ui.I_BULLHORN, "Broadcast", false);
        bc.setOnClickListener(v -> startActivity(new Intent(this, BroadcastActivity.class)));
        header.addView(bc);
        inner.addView(header);

        ScrollView scroll = new ScrollView(this);
        content = Ui.col(this);
        content.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24));
        scroll.setFillViewport(true);
        scroll.addView(content);
        inner.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navBar = Ui.row(this);
        navBar.setBackground(Ui.glass(this, 28));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 12));
        navBar.setLayoutParams(nlp);
        navBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        String[] labels = {t("Akun", "Accounts"), "Monitor", t("Sesi", "Sessions"), t("Pengaturan", "Settings")};
        String[] icons = {Ui.I_USERS, Ui.I_GAUGE, Ui.I_LAYERS, Ui.I_GEAR};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout cell = Ui.col(this);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            cell.setMinimumHeight(Ui.dp(this, 48));
            cell.setClickable(true);
            cell.setFocusable(true);
            cell.setContentDescription(labels[i]);
            cell.addView(Ui.icon(this, icons[i], 18, Ui.muted(this)));
            TextView lab = Ui.muted(this, labels[i], 12);
            lab.setGravity(Gravity.CENTER);
            cell.addView(lab);
            cell.setOnClickListener(v -> { tab = idx; render(); });
            navBar.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        inner.addView(navBar);
        setContentView(root);
    }

    private void render() {
        if (content == null) return;
        for (int i = 0; i < navBar.getChildCount(); i++) {
            LinearLayout cell = (LinearLayout) navBar.getChildAt(i);
            boolean active = i == tab;
            cell.setBackground(active
                    ? Ui.rounded(Ui.dark(this) ? 0x407C4DFF : Ui.GLOW, 20, this) : null);
            int navColor = active ? (Ui.dark(this) ? 0xFFC4B5FD : Ui.VIOLET) : Ui.muted(this);
            ((TextView) cell.getChildAt(0)).setTextColor(navColor);
            TextView navLab = (TextView) cell.getChildAt(1);
            navLab.setTextColor(navColor);
            navLab.setTypeface(active ? android.graphics.Typeface.DEFAULT_BOLD
                    : android.graphics.Typeface.DEFAULT);
            navLab.setSingleLine(true);
            navLab.setEllipsize(android.text.TextUtils.TruncateAt.END);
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
        used.sort((a, b) -> Boolean.compare(Store.slotFav(this, b), Store.slotFav(this, a)));
        if (!searchQuery.trim().isEmpty()) {
            String q = searchQuery.trim().toLowerCase();
            used.removeIf(slot -> !Store.slotName(this, slot).toLowerCase().contains(q)
                    && !String.valueOf(slot).equals(q));
        }
        LinearLayout searchCard = Ui.cardView(this);
        LinearLayout searchRow = Ui.row(this);
        searchRow.addView(Ui.icon(this, Ui.I_SEARCH, 16, Ui.muted(this)));
        EditText search = new EditText(this);
        search.setHint(t("Cari akun…", "Search accounts…"));
        search.setText(searchQuery);
        search.setSelection(searchQuery.length());
        Ui.input(search);
        search.setSingleLine(true);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                String v = e.toString();
                if (!v.equals(searchQuery)) { searchQuery = v; ui.postDelayed(() -> { if (tab == 0) render(); }, 350); }
            }
        });
        searchRow.addView(search, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        searchCard.addView(searchRow);
        content.addView(searchCard);
        TextView head = Ui.muted(this, t("AKUN TERTAUT DI PERANGKAT INI", "ACCOUNTS LINKED ON THIS DEVICE")
                + " · " + used.size() + "/" + Store.SLOT_TOTAL, 12);
        head.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 4));
        content.addView(head);
        if (grid) {
            GridLayout g = new GridLayout(this);
            g.setColumnCount(Ui.gridColumns(this));
            g.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
            for (int slot : used) g.addView(accountCell(slot));
            if (!free.isEmpty()) g.addView(addCell(free.get(0)));
            content.addView(g);
        } else {
            for (int slot : used) content.addView(accountRow(slot));
            if (!free.isEmpty()) {
                LinearLayout card = Ui.cardView(this);
                Button add = Ui.button(this, t("Tambahkan akun", "Add Account"), true);
                Ui.setIconText(add, Ui.I_PLUS, t("Tambahkan akun", "Add Account"));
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
        cell.setGravity(Gravity.CENTER);
        cell.setBackground(Ui.glass(this, 24));
        cell.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0; lp.height = Ui.dp(this, 152);
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        cell.setLayoutParams(lp);
        cell.addView(Ui.avatar(this, slot, 52));
        TextView name = Ui.text(this, (Store.slotFav(this, slot) ? "★ " : "")
                + Store.slotName(this, slot), 14, true);
        name.setGravity(Gravity.CENTER); name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setPadding(0, Ui.dp(this, 8), 0, 0);
        cell.addView(name, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView status = Ui.muted(this, statusLine(slot), 12);
        status.setGravity(Gravity.CENTER); status.setMaxLines(1);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(status, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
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
        TextView rowName = Ui.text(this, Store.slotName(this, slot), 16, true);
        rowName.setSingleLine(true);
        rowName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(rowName);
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
        cell.setGravity(Gravity.CENTER);
        cell.setBackground(Ui.glass(this, 24));
        cell.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0; lp.height = Ui.dp(this, 152);
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        cell.setLayoutParams(lp);
        TextView plus = Ui.icon(this, Ui.I_PLUS, 20, Ui.VIOLET);
        plus.setBackground(Ui.rounded(Ui.dark(this) ? 0x407C4DFF : Ui.GLOW, 26, this));
        cell.addView(plus, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));
        TextView addLab = Ui.muted(this, t("Tambah", "Add"), 13);
        addLab.setGravity(Gravity.CENTER);
        addLab.setPadding(0, Ui.dp(this, 8), 0, 0);
        cell.addView(addLab, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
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
        if (Store.slotDesktop(this, slot)) base += " · " + t("desktop", "desktop");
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
            t("Ganti nama akun", "Rename account"),
            Store.slotFav(this, slot) ? t("Lepas sematan favorit", "Unpin favorite") : t("Sematkan favorit", "Pin favorite"),
            Store.slotDesktop(this, slot) ? t("Mode desktop: mati", "Desktop mode: off") : t("Mode desktop: nyala", "Desktop mode: on"),
            t("Tambah pintasan di launcher", "Add launcher shortcut"),
            t("Pasang avatar khusus", "Set custom avatar"),
            t("Hapus avatar khusus", "Remove custom avatar"),
            t("Proxy akun ini", "Proxy for this account"),
            t("Reset akun (hapus login)", "Reset account (delete login)"),
        };
        Ui.dialog(this).setTitle(Store.slotName(this, slot))
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: openSlot(slot); break;
                        case 1: renameSlot(slot); break;
                        case 2: Store.setSlotFav(this, slot, !Store.slotFav(this, slot)); render(); break;
                        case 3:
                            Store.setSlotDesktop(this, slot, !Store.slotDesktop(this, slot));
                            toast(t("Mode desktop diubah. Buka ulang akun agar berlaku.",
                                    "Desktop mode changed. Reopen the account to apply."));
                            render(); break;
                        case 4: pinShortcut(slot); break;
                        case 5: pickAvatar(slot); break;
                        case 6: Store.customAvatarFile(this, slot).delete(); render(); break;
                        case 7: proxyDialog("slot" + slot, Store.slotName(this, slot)); break;
                        case 8: confirmReset(slot); break;
                    }
                }).show();
    }
    private void renameSlot(int slot) {
        EditText input = new EditText(this); Ui.input(input);
        input.setText(Store.slotName(this, slot));
        Ui.dialog(this).setTitle(t("Nama akun", "Account name")).setView(input)
                .setPositiveButton(t("Simpan", "Save"), (d, w) -> {
                    Store.setSlotName(this, slot, input.getText().toString().trim());
                    render();
                }).setNegativeButton(t("Batal", "Cancel"), null).show();
    }
    private void confirmReset(int slot) {
        Ui.dialog(this).setTitle(t("Reset ", "Reset ") + Store.slotName(this, slot) + "?")
                .setMessage(t("Semua data login, cookie, dan penyimpanan akun ini akan dihapus. Akun lain tidak terpengaruh.",
                        "All login data, cookies, and storage for this account will be deleted. Other accounts are not affected."))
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
        card.addView(Ui.muted(this, t("Probe membaca seksi pemakaian di halaman Muse tiap akun. Hasil jujur: bila tidak terbaca, ditampilkan apa adanya.",
                "The probe reads the Usage section on each account's Muse page. Honest results: unreadable is shown as-is."), 13));
        LinearLayout row = Ui.row(this);
        Button syncAll = Ui.button(this, t("Sinkronkan semua", "Sync all"), true);
        Ui.setIconText(syncAll, Ui.I_SYNC, t("Sinkronkan semua", "Sync all"));
        syncAll.setOnClickListener(v -> startJob("usage", "", usedSlots()));
        row.addView(syncAll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        Button diag = Ui.button(this, t("Diagnostik", "Diagnostics"), false);
        diag.setOnClickListener(v -> startActivity(new Intent(this, DiagnosticsActivity.class)));
        row.addView(diag, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);
        Button log = Ui.button(this, t("Log unduhan", "Download Log"), false);
        Ui.setIconText(log, Ui.I_DOWNLOAD, t("Log unduhan", "Download Log"));
        log.setOnClickListener(v -> startActivity(new Intent(this, DownloadLogActivity.class)));
        LinearLayout.LayoutParams logLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        logLp.setMargins(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        log.setLayoutParams(logLp);
        card.addView(log);
        LinearLayout notifyRow = Ui.row(this);
        TextView notifyLabel = Ui.text(this, t("Notifikasi pesan baru (tab hangat)", "New-message notifications (warm tabs)"), 14, false);
        notifyRow.addView(notifyLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this); Ui.styleCompound(sw);
        sw.setChecked("1".equals(Store.setting(this, "acc_notify", "0")));
        sw.setOnCheckedChangeListener((b, checked) -> {
            if (checked && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 61);
            Store.setSetting(this, "acc_notify", checked ? "1" : "0");
        });
        notifyRow.addView(sw);
        card.addView(notifyRow);
        LinearLayout autoRow = Ui.row(this);
        TextView autoLabel = Ui.text(this, t("Sinkron pemakaian otomatis (tab hangat)", "Auto-sync usage (warm tabs)"), 14, false);
        autoRow.addView(autoLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch asw = new Switch(this); Ui.styleCompound(asw);
        asw.setChecked("1".equals(Store.setting(this, "usage_auto", "0")));
        asw.setOnCheckedChangeListener((b, checked) -> {
            Store.setSetting(this, "usage_auto", checked ? "1" : "0");
            if (checked) maybeAutoSyncUsage();
        });
        autoRow.addView(asw);
        card.addView(autoRow);
        card.addView(choiceRow(t("Interval sinkron otomatis", "Auto-sync interval"), new String[][]{
                {"15", "15 " + t("menit", "min")}, {"30", "30 " + t("menit", "min")}, {"60", "60 " + t("menit", "min")}}, "usage_auto_min"));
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
            TextView acctName = Ui.text(this, Store.slotName(this, slot), 16, true);
            acctName.setSingleLine(true);
            acctName.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(acctName);
            texts.addView(Ui.muted(this, statusLine(slot), 13));
            r.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button sync = Ui.button(this, t("Baca pemakaian", "Read usage"), false);
            sync.setOnClickListener(v -> startJob("usage", "", List.of(slot)));
            r.addView(sync);
            c.addView(r);
            JSONObject u = Store.usage(this, slot);
            if (u.length() == 0) {
                c.addView(Ui.muted(this, t("Pemakaian belum terbaca. Ketuk Baca pemakaian.", "Usage not read yet. Tap Read usage."), 13));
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
                String warn = usageWarning(u);
                if (!warn.isEmpty()) {
                    LinearLayout wr = Ui.row(this);
                    wr.addView(Ui.icon(this, Ui.I_WARN, 14, 0xFFF59E0B));
                    TextView wt = Ui.text(this, "  " + warn, 13, true);
                    wt.setTextColor(0xFFF59E0B);
                    wr.addView(wt);
                    c.addView(wr);
                }
            }
            JSONArray hist = Store.usageHistory(this, slot);
            if (hist.length() > 1) {
                c.addView(Ui.muted(this, t("Riwayat pemakaian", "Usage history"), 13));
                for (int hi = hist.length() - 1; hi >= Math.max(0, hist.length() - 5); hi--) {
                    JSONObject h = hist.optJSONObject(hi);
                    if (h == null) continue;
                    c.addView(Ui.muted(this, "• " + stamp(h.optLong("at", 0))
                            + (h.optString("tokensLeft", "").isEmpty() ? ""
                                : " · " + t("token tersisa ", "tokens left ") + h.optString("tokensLeft")), 12));
                }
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
        if (targets.isEmpty()) { toast(t("Belum ada akun tertaut", "No linked accounts yet")); return; }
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
            TextView acctName = Ui.text(this, Store.slotName(this, slot), 16, true);
            acctName.setSingleLine(true);
            acctName.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(acctName);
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
        cookieCard.addView(Ui.text(this, t("Cookie login tersimpan", "Saved Login Cookies"), 16, true));
        for (int slot : usedSlots())
            cookieCard.addView(Ui.muted(this, "• " + Store.slotName(this, slot)
                    + (Store.isWarm(this, slot) ? " · " + t("hangat", "warm") : ""), 13));
        LinearLayout row = Ui.row(this);
        Button exp = Ui.button(this, t("Ekspor sesi", "Export sessions"), true);
        Ui.setIconText(exp, Ui.I_EXPORT, t("Ekspor sesi", "Export sessions"));
        exp.setOnClickListener(v -> startExport());
        row.addView(exp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button imp = Ui.button(this, t("Impor sesi", "Import sessions"), false);
        Ui.setIconText(imp, Ui.I_IMPORT, t("Impor sesi", "Import sessions"));
        imp.setOnClickListener(v -> {
            pendingSaf = "import";
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.setType("application/json"); pick.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(pick, 71);
        });
        row.addView(imp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cookieCard.addView(row);
        cookieCard.addView(Ui.muted(this, t("Ekspor berisi cookie muse.ai per akun (tanpa password proxy) dan bisa dienkripsi kata sandi. Jaga file-nya seperti kata sandi.",
                "Export contains per-account muse.ai cookies (no proxy passwords) and can be password-encrypted. Guard the file like a password."), 12));
        content.addView(cookieCard);
    }

    private void startExport() {
        List<Integer> used = usedSlots();
        if (used.isEmpty()) { toast(t("Belum ada akun tertaut", "No linked accounts yet")); return; }
        EditText pw = new EditText(this); Ui.input(pw);
        pw.setHint(t("Kata sandi enkripsi (kosongkan bila tanpa enkripsi)", "Encryption password (leave empty for none)"));
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Ui.dialog(this).setTitle(t("Ekspor sesi", "Export sessions")).setView(pw)
                .setPositiveButton(t("Lanjut", "Continue"), (d, w) -> {
                    pendingExportPassword = pw.getText().toString();
                    collectExport(used);
                }).setNegativeButton(t("Batal", "Cancel"), null).show();
    }
    private void collectExport(List<Integer> used) {
        toast(t("Mengumpulkan cookie dari tiap akun…", "Collecting cookies from each account…"));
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
                else toast(t("Ekspor kehabisan waktu, coba lagi.", "Export timed out, try again."));
            }
        }, 2000);
    }

    // ---------- tab Pengaturan ----------
    private void renderSettings() {
        LinearLayout appearance = Ui.cardView(this);
        appearance.addView(Ui.text(this, t("Tampilan, wallpaper, dan tema", "Appearance, wallpaper, and theme"), 17, true));
        appearance.addView(choiceRow(t("Tema", "Theme"), new String[][]{
                {"light", t("Krem terang", "Cream light")}, {"dark", t("Gelap aurora", "Dark aurora")},
                {"system", t("Sistem", "System")}}, "theme"));
        appearance.addView(choiceRow("Wallpaper", new String[][]{
                {"none", t("Polos", "Plain")}, {"aurora", "Aurora"}, {"senja", t("Senja", "Dusk")},
                {"hutan", t("Hutan", "Forest")}, {"laut", t("Laut", "Sea")}}, "wallpaper"));
        Button customWp = Ui.button(this, t("Wallpaper khusus dari galeri", "Custom wallpaper from gallery"), false);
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

        LinearLayout pinCard = Ui.cardView(this);
        LinearLayout pinHead = Ui.row(this);
        pinHead.addView(Ui.icon(this, Ui.I_LOCK, 16, Ui.ACCENT));
        pinHead.addView(Ui.text(this, "  " + t("Kunci aplikasi PIN", "App PIN lock"), 17, true));
        pinCard.addView(pinHead);
        boolean pinSet = !Store.setting(this, "pin_hash", "").isEmpty();
        pinCard.addView(Ui.muted(this, (pinSet
                ? t("PIN aktif. Diminta setiap aplikasi dibuka dari awal. ", "PIN is on. Asked each time the app starts fresh. ")
                : t("PIN belum dipasang. ", "No PIN set yet. "))
                + t("Lupa PIN berarti reset data aplikasi (semua sesi login hilang).",
                    "Forgetting the PIN means resetting app data (all login sessions are lost)."), 13));
        LinearLayout pinRow = Ui.row(this);
        Button setPin = Ui.button(this, pinSet ? t("Ganti PIN", "Change PIN") : t("Pasang PIN", "Set PIN"), true);
        Ui.setIconText(setPin, Ui.I_KEY, pinSet ? t("Ganti PIN", "Change PIN") : t("Pasang PIN", "Set PIN"));
        setPin.setOnClickListener(v -> pinSetupDialog());
        pinRow.addView(setPin, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (pinSet) {
            Button clearPin = Ui.button(this, t("Hapus PIN", "Remove PIN"), false);
            clearPin.setOnClickListener(v -> {
                Store.setSetting(this, "pin_hash", "");
                Store.setSetting(this, "pin_salt", "");
                toast(t("PIN dihapus", "PIN removed"));
                render();
            });
            pinRow.addView(clearPin, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        pinCard.addView(pinRow);
        content.addView(pinCard);

        LinearLayout keep = Ui.cardView(this);
        keep.addView(Ui.text(this, t("Jaga akun tetap hidup", "Keep accounts alive"), 17, true));
        keep.addView(Ui.muted(this, t("Membantu Android tidak menutup tab hangat di latar belakang. Baterai lebih boros saat menyala.",
                "Helps Android keep warm tabs open in the background. Uses more battery while on."), 13));
        Switch ksw = new Switch(this); Ui.styleCompound(ksw);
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
        proxy.addView(Ui.muted(this, t("Proxy sendiri per akun (ketuk lama kartu akun), atau satu proxy untuk semua akun di sini. Berlaku saat akun dibuka ulang.",
                "Your own proxy per account (long-press an account card), or one proxy for all accounts here. Applies when the account is reopened."), 13));
        JSONObject g = Store.proxyRaw(this, "global");
        proxy.addView(Ui.muted(this, t("Semua akun: ", "All accounts: ") + (g.optBoolean("enabled", false)
                ? g.optString("type", "http") + "://" + g.optString("host") + ":" + g.optInt("port")
                : t("mati", "off")), 13));
        Button gp = Ui.button(this, t("Proxy semua akun", "Proxy for all accounts"), false);
        Ui.setIconText(gp, Ui.I_GLOBE, t("Proxy semua akun", "Proxy for all accounts"));
        gp.setOnClickListener(v -> proxyDialog("global", t("Semua akun", "All accounts")));
        proxy.addView(gp);
        content.addView(proxy);

        LinearLayout vpn = Ui.cardView(this);
        vpn.addView(Ui.text(this, t("VPN & IP keluar", "VPN & outgoing IP"), 17, true));
        vpnText = Ui.muted(this, t("Belum dicek.", "Not checked yet."), 14);
        vpn.addView(vpnText);
        LinearLayout vrow = Ui.row(this);
        Button check = Ui.button(this, t("Cek sekarang", "Check now"), true);
        Ui.setIconText(check, Ui.I_WIFI, t("Cek sekarang", "Check now"));
        check.setOnClickListener(v -> checkVpnIp());
        vrow.addView(check, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button checkAcc = Ui.button(this, t("IP per akun (proxy)", "Per-account IP (proxy)"), false);
        checkAcc.setOnClickListener(v -> { startJob("ip", "", usedSlots()); ui.postDelayed(this::showAccountIps, 20000); });
        vrow.addView(checkAcc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        vpn.addView(vrow);
        content.addView(vpn);

        LinearLayout update = Ui.cardView(this);
        update.addView(Ui.text(this, t("Pembaruan aplikasi", "App updates"), 17, true));
        updateText = Ui.muted(this, t("Versi saat ini ", "Current version ") + appVersion()
                + t(". Cek rilis terbaru di GitHub.", ". Check the latest GitHub release."), 14);
        update.addView(updateText);
        Button upd = Ui.button(this, t("Cek pembaruan", "Check for updates"), true);
        Ui.setIconText(upd, Ui.I_CLOUD_DOWN, t("Cek pembaruan", "Check for updates"));
        upd.setOnClickListener(v -> checkUpdate());
        update.addView(upd);
        content.addView(update);

        LinearLayout about = Ui.cardView(this);
        about.addView(Ui.text(this, t("Tentang MuseKu Pro", "About MuseKu Pro"), 17, true));
        about.addView(Ui.muted(this, t("Wrapper multi-akun Muse: 20 slot terisolasi proses, Broadcast, Muse Talk, proxy per akun, monitor pemakaian. Login langsung ke muse.ai; kredensial tidak disentuh aplikasi.",
                "Multi-account Muse wrapper: 20 process-isolated slots, Broadcast, Muse Talk, per-account proxy, usage monitor. You sign in directly on muse.ai; the app never touches credentials."), 13));
        content.addView(about);
    }

    private View choiceRow(String label, String[][] options, String key) {
        LinearLayout wrap = Ui.col(this);
        wrap.addView(Ui.muted(this, label, 13));
        String current = Store.setting(this, key, options[0][0]);
        LinearLayout row = null;
        for (int i = 0; i < options.length; i++) {
            if (i % 3 == 0) { row = Ui.row(this); wrap.addView(row); }
            final String[] opt = options[i];
            Button b = Ui.button(this, opt[1], opt[0].equals(current));
            b.setTextSize(13);
            b.setOnClickListener(v -> {
                Store.setSetting(this, key, opt[0]);
                if ("lang".equals(key) || "theme".equals(key) || "wallpaper".equals(key)) recreate();
                else render();
            });
            row.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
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
        Switch enabled = new Switch(this); Ui.styleCompound(enabled);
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
        EditText quick = field(form, t("Impor cepat host:port:user:pass", "Quick import host:port:user:pass"), "");
        Button fill = Ui.button(this, t("Isi dari teks", "Fill from text"), false);
        Ui.setIconText(fill, Ui.I_IMPORT, t("Isi dari teks", "Fill from text"));
        fill.setOnClickListener(v -> {
            String[] parts = quick.getText().toString().trim().split(":", -1);
            if (parts.length < 2) { toast(t("Format: host:port:user:pass", "Format: host:port:user:pass")); return; }
            host.setText(parts[0].trim());
            port.setText(parts[1].trim());
            if (parts.length > 2) user.setText(parts[2].trim());
            if (parts.length > 3) pass.setText(String.join(":", java.util.Arrays.copyOfRange(parts, 3, parts.length)));
            enabled.setChecked(true);
        });
        form.addView(fill);
        TextView testResult = Ui.muted(this, "", 13);
        Button test = Ui.button(this, t("Tes proxy", "Test proxy"), false);
        Ui.setIconText(test, Ui.I_BOLT, t("Tes proxy", "Test proxy"));
        test.setOnClickListener(v -> {
            String ty = type.getText().toString().trim().toLowerCase();
            int prt = 0;
            try { prt = Integer.parseInt(port.getText().toString().trim()); } catch (Exception ignored) {}
            testProxy("socks5".equals(ty) ? "socks5" : "http", host.getText().toString().trim(), prt,
                    user.getText().toString().trim(), pass.getText().toString(), testResult);
        });
        form.addView(test);
        form.addView(testResult);
        Ui.dialog(this).setTitle("Proxy — " + title).setView(form)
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
                        toast(t("Proxy tersimpan. Buka ulang akun agar berlaku.", "Proxy saved. Reopen the account to apply."));
                        render();
                    } catch (Exception e) { toast("Gagal: " + e.getMessage()); }
                }).setNegativeButton(t("Batal", "Cancel"), null).show();
    }
    private EditText field(LinearLayout form, String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setText(value); e.setSingleLine(true);
        Ui.input(e);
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
        Ui.dialog(this).setTitle(t("IP per akun", "Per-account IP"))
                .setMessage(sb.toString().trim())
                .setPositiveButton("OK", null).show();
    }
    private String fetchText(String url) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000); conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", "MuseKuPro/" + appVersion());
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
                ui.post(() -> { if (updateText != null) updateText.setText(t("Gagal mengecek pembaruan.", "Update check failed.")); });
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
                    if (compareVersion(latest, appVersion()) <= 0) {
                        if (updateText != null) updateText.setText(t("Sudah versi terbaru (", "Already up to date (") + latest + ").");
                    } else if (fUrl.isEmpty()) {
                        if (updateText != null) updateText.setText(t("Versi ", "Version ") + latest + t(" tersedia, tapi tanpa aset APK.", " available, but no APK asset."));
                    } else {
                        Ui.dialog(this).setTitle(t("Pembaruan tersedia", "Update available"))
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
        toast(t("Mengunduh pembaruan…", "Downloading update…"));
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
                ui.post(() -> toast(t("Unduhan pembaruan gagal: ", "Update download failed: ") + e.getMessage()));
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
                    toast(t("Avatar khusus dipasang", "Custom avatar set"));
                }
                pendingAvatarSlot = -1;
                render();
            } else if (code == 52) {
                Bitmap bmp = decodeUri(uri);
                if (bmp != null) {
                    int maxDim = 1600;
                    if (Math.max(bmp.getWidth(), bmp.getHeight()) > maxDim) {
                        float scale = (float) maxDim / Math.max(bmp.getWidth(), bmp.getHeight());
                        bmp = Bitmap.createScaledBitmap(bmp,
                                Math.round(bmp.getWidth() * scale), Math.round(bmp.getHeight() * scale), true);
                    }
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
                String payload = root.toString(2);
                boolean encrypted = !pendingExportPassword.isEmpty();
                if (encrypted) payload = SessionCrypto.encrypt(payload, pendingExportPassword.toCharArray()).toString(2);
                pendingExportPassword = "";
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out != null) out.write(payload.getBytes(StandardCharsets.UTF_8));
                }
                toast(encrypted ? t("Sesi diekspor terenkripsi.", "Sessions exported encrypted.")
                        : t("Sesi diekspor.", "Sessions exported."));
            } else if (code == 71) { // import SAF
                String text;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                JSONObject root = new JSONObject(text);
                if (root.optBoolean("encrypted", false)) {
                    EditText pw = new EditText(this); Ui.input(pw);
                    pw.setHint(t("Kata sandi berkas ekspor", "Export file password"));
                    pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    Ui.dialog(this).setTitle(t("Berkas terenkripsi", "Encrypted file")).setView(pw)
                            .setPositiveButton(t("Buka", "Unlock"), (d, w) -> {
                                try {
                                    String plain = SessionCrypto.decrypt(root, pw.getText().toString().toCharArray());
                                    importSessions(new JSONObject(plain));
                                } catch (Exception e) {
                                    toast(t("Kata sandi salah atau berkas rusak.", "Wrong password or corrupted file."));
                                }
                            }).setNegativeButton(t("Batal", "Cancel"), null).show();
                } else {
                    importSessions(root);
                }
            }
        } catch (Exception e) {
            toast("Gagal: " + e.getMessage());
        }
    }
    private Bitmap decodeUri(Uri uri) throws Exception {
        // Downsample saat decode: batas 1600px cukup untuk wallpaper/avatar,
        // foto galeri penuh tidak pernah masuk memori apa adanya.
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = Ui.sampleSize(bounds.outWidth, bounds.outHeight, 1600, 1600);
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, opts);
        }
    }
    private Bitmap centerSquare(Bitmap bmp, int size) {
        int side = Math.min(bmp.getWidth(), bmp.getHeight());
        Bitmap cropped = Bitmap.createBitmap(bmp, (bmp.getWidth() - side) / 2, (bmp.getHeight() - side) / 2, side, side);
        return Bitmap.createScaledBitmap(cropped, size, size, true);
    }
    private void importSessions(JSONObject root) {
        JSONArray slots = root.optJSONArray("slots");
        List<JSONObject> sessions = new ArrayList<>();
        if (slots != null) for (int i = 0; i < slots.length(); i++) {
            JSONObject s = slots.optJSONObject(i);
            if (s != null && (!s.optString("cookie", "").isEmpty() || !s.optString("cookie_www", "").isEmpty()))
                sessions.add(s);
        }
        if (sessions.isEmpty()) { toast(t("File tidak berisi sesi valid.", "File contains no valid sessions.")); return; }
        // pilih akun tujuan per sesi (ketuk nomor untuk mengganti)
        int[] dest = new int[sessions.size()];
        LinearLayout form = Ui.col(this);
        form.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        form.addView(Ui.muted(this, t("Ketuk nomor untuk memilih akun tujuan tiap sesi. Sesi tujuan akan ditimpa.",
                "Tap the number to choose each session's destination account. The destination session is overwritten."), 13));
        for (int i = 0; i < sessions.size(); i++) {
            JSONObject s = sessions.get(i);
            int origin = s.optInt("slot", i + 1);
            dest[i] = Math.max(1, Math.min(Store.SLOT_TOTAL, origin));
            LinearLayout r = Ui.row(this);
            String label = s.optString("name", t("Akun ", "Account ") + origin);
            r.addView(Ui.text(this, label, 14, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button pick = Ui.button(this, String.valueOf(dest[i]), false);
            final int idx = i;
            pick.setOnClickListener(v -> {
                dest[idx] = dest[idx] % Store.SLOT_TOTAL + 1;
                pick.setText(String.valueOf(dest[idx]));
            });
            r.addView(pick);
            form.addView(r);
        }
        Ui.dialog(this).setTitle(t("Impor sesi", "Import sessions")).setView(form)
                .setPositiveButton(t("Impor", "Import"), (d, w) -> {
                    List<Integer> targets = new ArrayList<>();
                    for (int i = 0; i < sessions.size(); i++) {
                        JSONObject s = sessions.get(i);
                        int slot = dest[i];
                        try { s.put("slot", slot); } catch (Exception ignored) {}
                        Store.putJson(this, "import_" + slot + ".json", s);
                        if (!s.optString("name", "").isEmpty()) Store.setSlotName(this, slot, s.optString("name"));
                        if (!targets.contains(slot)) targets.add(slot);
                    }
                    startJob("import", "", targets);
                }).setNegativeButton(t("Batal", "Cancel"), null).show();
    }

    private void testProxy(String type, String host, int port, String user, String pass, TextView out) {
        if (host.isEmpty() || port <= 0) { out.setText(t("Isi host dan port dulu.", "Fill host and port first.")); return; }
        out.setText(t("Menguji…", "Testing…"));
        new Thread(() -> {
            long start = System.currentTimeMillis();
            String result;
            try {
                if (!user.isEmpty()) {
                    java.net.Authenticator.setDefault(new java.net.Authenticator() {
                        @Override protected java.net.PasswordAuthentication getPasswordAuthentication() {
                            return new java.net.PasswordAuthentication(user, pass.toCharArray());
                        }
                    });
                }
                java.net.Proxy proxy = new java.net.Proxy(
                        "socks5".equals(type) ? java.net.Proxy.Type.SOCKS : java.net.Proxy.Type.HTTP,
                        new java.net.InetSocketAddress(host, port));
                HttpURLConnection conn = (HttpURLConnection) new URL("https://api.ipify.org").openConnection(proxy);
                conn.setConnectTimeout(12000); conn.setReadTimeout(12000);
                conn.setRequestProperty("User-Agent", "MuseKuPro/" + appVersion());
                String ip;
                try (InputStream in = conn.getInputStream()) {
                    ip = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
                }
                long ms = System.currentTimeMillis() - start;
                result = t("Berhasil · IP keluar ", "OK · outgoing IP ") + ip + " · " + ms + " ms";
            } catch (Exception e) {
                result = t("Gagal: ", "Failed: ") + e.getMessage();
            } finally {
                try { java.net.Authenticator.setDefault(null); } catch (Exception ignored) {}
            }
            final String fResult = result;
            ui.post(() -> out.setText(fResult));
        }).start();
    }

    private String usageWarning(JSONObject u) {
        String tokens = u.optString("tokensLeft", "").replaceAll("[^0-9]", "");
        if (!tokens.isEmpty()) {
            try {
                long left = Long.parseLong(tokens);
                if (left < 50_000) return t("Token ekstra menipis (", "Extra tokens running low (") + u.optString("tokensLeft") + ")";
            } catch (Exception ignored) {}
        }
        String summary = u.optString("summary", "");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,3})\\s*%").matcher(summary);
        while (m.find()) {
            try {
                if (Integer.parseInt(m.group(1)) >= 90)
                    return t("Pemakaian sudah ", "Usage already at ") + m.group(1) + "%";
            } catch (Exception ignored) {}
        }
        String reset = u.optString("weeklyReset", "").toLowerCase();
        if (reset.contains("today") || reset.contains("hari ini") || reset.contains("tomorrow") || reset.contains("besok"))
            return t("Batas mingguan reset sebentar lagi: ", "Weekly limit resets soon: ") + u.optString("weeklyReset");
        return "";
    }

    private void maybeAutoSyncUsage() {
        if (!"1".equals(Store.setting(this, "usage_auto", "0"))) return;
        long intervalMin = 30;
        try { intervalMin = Long.parseLong(Store.setting(this, "usage_auto_min", "30")); } catch (Exception ignored) {}
        long last = 0;
        try { last = Long.parseLong(Store.setting(this, "usage_auto_last", "0")); } catch (Exception ignored) {}
        if (System.currentTimeMillis() - last < intervalMin * 60_000) return;
        List<Integer> warm = new ArrayList<>();
        for (int slot : Store.warmSlots(this)) if (Store.slotUsed(this, slot)) warm.add(slot);
        if (warm.isEmpty()) return;
        Store.setSetting(this, "usage_auto_last", String.valueOf(System.currentTimeMillis()));
        startJob("usage", "", warm);
    }

    private void pinShortcut(int slot) {
        try {
            ShortcutManager sm = getSystemService(ShortcutManager.class);
            if (sm == null || !sm.isRequestPinShortcutSupported()) {
                toast(t("Launcher tidak mendukung pintasan.", "Launcher does not support shortcuts."));
                return;
            }
            Intent open = new Intent(this, Store.accClass(slot));
            open.setAction(Intent.ACTION_VIEW);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Icon icon;
            File avatar = Store.displayAvatar(this, slot);
            Bitmap bmp = avatar != null ? Ui.decodeSampled(avatar, 192) : null;
            icon = bmp != null ? Icon.createWithBitmap(bmp)
                    : Icon.createWithResource(this, R.mipmap.ic_launcher);
            ShortcutInfo info = new ShortcutInfo.Builder(this, "acc" + slot)
                    .setShortLabel(Store.slotName(this, slot))
                    .setLongLabel(Store.slotName(this, slot) + " — MuseKu Pro")
                    .setIcon(icon).setIntent(open).build();
            sm.requestPinShortcut(info, null);
            toast(t("Pintasan diminta ke launcher.", "Shortcut requested from launcher."));
        } catch (Exception e) {
            toast(t("Gagal membuat pintasan: ", "Could not create shortcut: ") + e.getMessage());
        }
    }

    // ---------- kunci PIN ----------
    private String pinHash(String pin, String salt) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + pin).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }
    private void maybePinGate() {
        String hash = Store.setting(this, "pin_hash", "");
        if (hash.isEmpty() || pinUnlocked) return;
        EditText input = new EditText(this);
        input.setHint("PIN");
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        AlertDialog dialog = Ui.dialog(this)
                .setTitle(t("Masukkan PIN", "Enter PIN"))
                .setMessage(t("Lupa PIN berarti reset data aplikasi (semua sesi login hilang).",
                        "Forgetting the PIN means resetting app data (all login sessions are lost)."))
                .setView(input).setCancelable(false)
                .setPositiveButton(t("Buka", "Unlock"), null)
                .setNegativeButton(t("Keluar", "Exit"), (d, w) -> finish())
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String pin = input.getText().toString();
            if (pinHash(pin, Store.setting(this, "pin_salt", "")).equals(hash)) {
                pinUnlocked = true;
                dialog.dismiss();
            } else {
                input.setText("");
                toast(t("PIN salah.", "Wrong PIN."));
            }
        }));
        dialog.show();
    }
    private void pinSetupDialog() {
        LinearLayout form = Ui.col(this);
        form.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        EditText pin1 = field(form, t("PIN baru (min. 4 angka)", "New PIN (min. 4 digits)"), "");
        pin1.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        EditText pin2 = field(form, t("Ulangi PIN", "Repeat PIN"), "");
        pin2.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        form.addView(Ui.muted(this, t("Lupa PIN berarti reset data aplikasi (semua sesi login hilang).",
                "Forgetting the PIN means resetting app data (all login sessions are lost)."), 13));
        Ui.dialog(this).setTitle(t("Kunci aplikasi PIN", "App PIN lock")).setView(form)
                .setPositiveButton(t("Simpan", "Save"), (d, w) -> {
                    String a = pin1.getText().toString(), b = pin2.getText().toString();
                    if (a.length() < 4) { toast(t("PIN minimal 4 angka.", "PIN must be at least 4 digits.")); return; }
                    if (!a.equals(b)) { toast(t("PIN tidak sama.", "PINs do not match.")); return; }
                    String salt = String.valueOf(System.nanoTime());
                    Store.setSetting(this, "pin_salt", salt);
                    Store.setSetting(this, "pin_hash", pinHash(a, salt));
                    pinUnlocked = true;
                    toast(t("PIN dipasang", "PIN set"));
                    render();
                }).setNegativeButton(t("Batal", "Cancel"), null).show();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
