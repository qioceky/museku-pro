package id.museku.pro;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.HttpAuthHandler;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executor;

/**
 * Satu slot akun = satu proses + direktori data WebView sendiri.
 * Menangani job tersembunyi: broadcast, talk, usage, ip, export/import cookie.
 */
public abstract class BaseAccountActivity extends Activity {
    public static final String ACTION_CLOSE = "id.museku.pro.CLOSE_SLOT";
    public static final String ACTION_RESET = "id.museku.pro.RESET_SLOT";
    private static final String UA = "Mozilla/5.0 (Linux; Android 15; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.6834.83 Mobile Safari/537.36";
    private static final String UA_DESKTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.0.0 Safari/537.36";
    private String ua() { return Store.slotDesktop(this, slot()) ? UA_DESKTOP : UA; }
    private static final long BLOB_MAX = 500L * 1024 * 1024;

    protected abstract int slot();
    private WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingPerm;
    private boolean pageReady = false;
    private boolean hiddenJob = false;

    // state job
    private String jobMode = ""; // broadcast|talk|usage|ip
    private String jobMessage = "";
    private String jobId = "";
    private int jobPhase = 0;
    private int jobAttempts = 0;
    private boolean jobClicked = false;
    private boolean jobSentVerified = false;
    private String baselineReply = "";
    private long jobDeadline = 0;
    private int usageTick = 0;
    private final StringBuilder probeLog = new StringBuilder();

    private BroadcastReceiver receiver;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        int slot = slot();
        try { WebView.setDataDirectorySuffix("acc" + slot); } catch (Exception ignored) {}
        applyProxy();
        Store.touchWarm(this, slot);
        Store.setSlotUsed(this, slot, true);

        web = new WebView(this);
        configureWebView(web);
        // Toolbar akun ringkas 48dp: nama akun + muat ulang + kecilkan.
        LinearLayout root = Ui.col(this);
        Ui.applyWallpaper(this, root);
        Ui.applyInsets(root);
        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.glass(this, 0));
        bar.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 8), 0);
        bar.setMinimumHeight(Ui.dp(this, 48));
        android.widget.TextView barName = Ui.text(this, Store.slotName(this, slot), 15, true);
        barName.setSingleLine(true);
        barName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(barName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.Button reload = Ui.iconButton(this, Ui.I_SYNC,
                Store.t(this, "Muat ulang", "Reload"), false);
        reload.setOnClickListener(v -> { if (web != null) web.reload(); });
        bar.addView(reload);
        android.widget.Button minimize = Ui.iconButton(this, Ui.I_CHEVRON,
                Store.t(this, "Kecilkan", "Minimize"), false);
        minimize.setRotation(90f);
        minimize.setOnClickListener(v -> moveTaskToBack(true));
        bar.addView(minimize);
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        setTitle(Store.slotName(this, slot));

        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (i.getIntExtra("slot", -1) != slot()) return;
                if (ACTION_CLOSE.equals(i.getAction())) closeWarm();
                else if (ACTION_RESET.equals(i.getAction())) resetSlot();
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(ACTION_CLOSE); f.addAction(ACTION_RESET);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, f);

        enforceWarmCap();
        handleIntent(getIntent());
        if (web.getUrl() == null) web.loadUrl(Store.HOME_URL);
        scheduleWatch();
        scheduleHeartbeat();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String mode = intent.getStringExtra("job_mode");
        if (mode == null) { hiddenJob = false; return; }
        hiddenJob = true;
        jobMode = mode;
        jobMessage = intent.getStringExtra("job_message");
        if (jobMessage == null) jobMessage = "";
        jobId = intent.getStringExtra("job_id");
        if (jobId == null) jobId = "";
        jobPhase = 0; jobAttempts = 0; jobClicked = false; jobSentVerified = false;
        baselineReply = ""; usageTick = 0;
        probeLog.setLength(0);
        long budget = "talk".equals(mode) ? 240_000 : "usage".equals(mode) ? 75_000 : 120_000;
        jobDeadline = System.currentTimeMillis() + budget;
        writeJobStage("mulai");
        if ("export".equals(mode)) { doExportCookies(); return; }
        if ("import".equals(mode)) { doImportCookies(); return; }
        if (pageReady) ui.postDelayed(this::jobTick, 600);
        // bila halaman belum siap, onPageFinished yang memicu jobTick
        ui.postDelayed(() -> { if (!jobMode.isEmpty() && jobPhase == 0) jobTick(); }, 8000);
    }

    // ---------- proxy per proses ----------
    private void applyProxy() {
        try {
            JSONObject p = Store.proxy(this, slot());
            if (!p.optBoolean("enabled", false) || !WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return;
            String host = p.optString("host", "").trim();
            int port = p.optInt("port", 0);
            if (host.isEmpty() || port <= 0) return;
            String type = p.optString("type", "http");
            String rule = type + "://" + host + ":" + port;
            ProxyConfig cfg = new ProxyConfig.Builder().addProxyRule(rule).addDirect().build();
            Executor direct = Runnable::run;
            ProxyController.getInstance().setProxyOverride(cfg, direct, () -> {});
        } catch (Exception ignored) {}
    }

    private void configureWebView(WebView w) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSafeBrowsingEnabled(true);
        s.setUserAgentString(ua());
        s.setUseWideViewPort(Store.slotDesktop(this, slot()));
        s.setLoadWithOverviewMode(Store.slotDesktop(this, slot()));
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        w.addJavascriptInterface(new Bridge(), "MusekuBridge");
        w.addJavascriptInterface(new BlobBridge(), "MusekuBlob");
        w.addJavascriptInterface(new JobBridge(), "MusekuJob");
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                String url = req.getUrl().toString();
                if (url.startsWith("http://") || url.startsWith("https://")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}
                return true;
            }
            @Override public void onPageFinished(WebView v, String url) {
                pageReady = true;
                v.evaluateJavascript(Js.BLOB_HOOK, null);
                ui.postDelayed(() -> { if (web != null) web.evaluateJavascript(Js.AVATAR_PROBE, null); }, 2500);
                if (!jobMode.isEmpty() && jobPhase == 0) ui.postDelayed(BaseAccountActivity.this::jobTick, 800);
            }
            @Override public void onReceivedHttpAuthRequest(WebView v, HttpAuthHandler handler, String host, String realm) {
                JSONObject p = Store.proxy(BaseAccountActivity.this, slot());
                String user = p.optString("user", "");
                if (!user.isEmpty()) handler.proceed(user, p.optString("pass", ""));
                else handler.cancel();
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("*/*");
                String[] types = params.getAcceptTypes();
                if (types != null && types.length > 0 && types[0] != null && !types[0].isEmpty())
                    pick.putExtra(Intent.EXTRA_MIME_TYPES, types);
                try { startActivityForResult(Intent.createChooser(pick, Store.t(BaseAccountActivity.this, "Pilih file", "Choose file")), 41); }
                catch (Exception e) { fileCallback = null; cb.onReceiveValue(null); }
                return true;
            }
            @Override public void onPermissionRequest(PermissionRequest req) {
                pendingPerm = req;
                ArrayList<String> need = new ArrayList<>();
                for (String r : req.getResources()) {
                    if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)
                            && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
                        need.add(Manifest.permission.CAMERA);
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)
                            && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
                        need.add(Manifest.permission.RECORD_AUDIO);
                }
                if (need.isEmpty()) req.grant(req.getResources());
                else requestPermissions(need.toArray(new String[0]), 42);
            }
            @Override public boolean onCreateWindow(WebView v, boolean dialog, boolean userGesture, android.os.Message resultMsg) {
                WebView popup = new WebView(BaseAccountActivity.this);
                configureWebView(popup);
                popup.setWebViewClient(new WebViewClient() {
                    @Override public boolean shouldOverrideUrlLoading(WebView pv, WebResourceRequest req) {
                        web.loadUrl(req.getUrl().toString());
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }
        });
        w.setDownloadListener((url, ua, disposition, mime, len) -> startDownload(url, disposition, mime));
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(code, perms, grants);
        if (code == 42 && pendingPerm != null) {
            boolean ok = grants.length > 0;
            for (int g : grants) if (g != PackageManager.PERMISSION_GRANTED) ok = false;
            if (ok) pendingPerm.grant(pendingPerm.getResources()); else pendingPerm.deny();
            pendingPerm = null;
        }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == 41 && fileCallback != null) {
            Uri[] uris = null;
            if (result == RESULT_OK && data != null && data.getData() != null) uris = new Uri[]{data.getData()};
            fileCallback.onReceiveValue(uris);
            fileCallback = null;
        }
    }

    // ---------- hangat / tutup / reset ----------
    private void scheduleHeartbeat() {
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                Store.touchWarm(BaseAccountActivity.this, slot());
                ui.postDelayed(this, 40_000);
            }
        }, 40_000);
    }
    private void enforceWarmCap() {
        java.util.List<Integer> warm = Store.warmSlots(this);
        int excess = warm.size() - Store.WARM_CAP;
        for (int i = 0; i < excess; i++) {
            int victim = warm.get(i);
            if (victim == slot()) continue;
            Intent close = new Intent(ACTION_CLOSE);
            close.setPackage(getPackageName());
            close.putExtra("slot", victim);
            sendBroadcast(close);
        }
    }
    private void closeWarm() {
        Store.clearWarm(this, slot());
        finishAndRemoveTask();
    }
    private void resetSlot() {
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(null);
            cm.flush();
            web.clearCache(true);
            web.clearHistory();
            web.clearFormData();
            android.webkit.WebStorage.getInstance().deleteAllData();
        } catch (Exception ignored) {}
        Store.avatarFile(this, slot()).delete();
        Store.file(this, "usage_" + slot() + ".json").delete();
        Store.file(this, "work_" + slot() + ".json").delete();
        Store.setSlotUsed(this, slot(), false);
        web.loadUrl(Store.HOME_URL);
        toast(Store.t(this, "Akun direset", "Account reset"));
    }

    // ---------- probe berkala: notifikasi + status kerja ----------
    private void scheduleWatch() {
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (web != null && pageReady && jobMode.isEmpty()) web.evaluateJavascript(Js.WATCH_PROBE, null);
                ui.postDelayed(this, 60_000);
            }
        }, 20_000);
    }

    public class Bridge {
        @JavascriptInterface public void onAvatar(String json) {
            try {
                JSONObject o = new JSONObject(json);
                String url = o.optString("avatar", "");
                int score = o.optInt("score", 0);
                if (url.isEmpty() || score < 4) return;
                if (Store.customAvatarFile(BaseAccountActivity.this, slot()).exists()) return;
                new Thread(() -> {
                    try {
                        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                        conn.setRequestProperty("User-Agent", ua());
                        String cookie = CookieManager.getInstance().getCookie(url);
                        if (cookie != null) conn.setRequestProperty("Cookie", cookie);
                        try (InputStream in = conn.getInputStream()) {
                            byte[] data = in.readAllBytes();
                            android.graphics.BitmapFactory.Options bounds =
                                    new android.graphics.BitmapFactory.Options();
                            bounds.inJustDecodeBounds = true;
                            android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
                            android.graphics.BitmapFactory.Options opts =
                                    new android.graphics.BitmapFactory.Options();
                            opts.inSampleSize = Ui.sampleSize(bounds.outWidth, bounds.outHeight, 320, 320);
                            Bitmap bmp = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, opts);
                            if (bmp == null) return;
                            Bitmap sq = Bitmap.createScaledBitmap(bmp, 160, 160, true);
                            try (FileOutputStream out = new FileOutputStream(Store.avatarFile(BaseAccountActivity.this, slot()))) {
                                sq.compress(Bitmap.CompressFormat.PNG, 100, out);
                            }
                        }
                    } catch (Exception ignored) {}
                }).start();
            } catch (Exception ignored) {}
        }

        @JavascriptInterface public void onWatch(String json) {
            try {
                JSONObject o = new JSONObject(json);
                if (!o.optBoolean("login", false)) return;
                String sig = o.optString("sig", "");
                boolean working = o.optBoolean("working", false);
                JSONObject prev = Store.work(BaseAccountActivity.this, slot());
                String prevSig = prev.optString("sig", "");
                long now = System.currentTimeMillis();
                JSONObject w = new JSONObject();
                w.put("sig", sig);
                w.put("working", working);
                w.put("conv", o.optString("conv", ""));
                w.put("checkedAt", now);
                w.put("changedAt", sig.equals(prevSig) ? prev.optLong("changedAt", now) : now);
                Store.putJson(BaseAccountActivity.this, "work_" + slot() + ".json", w);
                boolean notifyOn = "1".equals(Store.setting(BaseAccountActivity.this, "acc_notify", "0"));
                if (notifyOn && !prevSig.isEmpty() && !sig.equals(prevSig) && !working) postNewMessageNotification(o.optString("conv", ""));
            } catch (Exception ignored) {}
        }
    }

    private void postNewMessageNotification(String conv) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel("acc", Store.t(this, "Pesan akun", "Account messages"), NotificationManager.IMPORTANCE_DEFAULT));
        Intent open = new Intent(this, Store.accClass(slot()));
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, slot(), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        android.app.Notification n = new android.app.Notification.Builder(this, "acc")
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(Store.slotName(this, slot()))
                .setContentText(conv.isEmpty() ? Store.t(this, "Ada pesan baru di akun ini", "New message in this account") : conv)
                .setContentIntent(pi).setAutoCancel(true).build();
        try { nm.notify(1000 + slot(), n); } catch (Exception ignored) {}
    }

    // ---------- unduhan ----------
    private void startDownload(String url, String disposition, String mime) {
        String filename = guessFilename(url, disposition, mime);
        if (url.startsWith("blob:")) {
            String id = "b" + System.currentTimeMillis();
            web.evaluateJavascript(Js.blobDownload(id, url, filename), null);
            toast(Store.t(this, "Mengunduh ", "Downloading ") + filename);
        } else if (url.startsWith("data:")) {
            new Thread(() -> {
                try {
                    int comma = url.indexOf(',');
                    String meta = url.substring(0, comma);
                    byte[] bytes = meta.contains(";base64")
                            ? Base64.decode(url.substring(comma + 1), Base64.DEFAULT)
                            : Uri.decode(url.substring(comma + 1)).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    saveToDownloads(bytes, filename, mime);
                } catch (Exception e) { logDownloadFail(filename, "data: " + e.getMessage()); }
            }).start();
        } else if (url.startsWith("http://") || url.startsWith("https://")) {
            new Thread(() -> httpDownload(url, filename, mime)).start();
            toast(Store.t(this, "Mengunduh ", "Downloading ") + filename);
        } else {
            logDownloadFail(filename, Store.t(this, "skema URL tidak didukung", "unsupported URL scheme"));
        }
    }

    private String guessFilename(String url, String disposition, String mime) {
        if (disposition != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("filename\\*?=(?:UTF-8'')?\"?([^\";]+)\"?").matcher(disposition);
            if (m.find()) return Uri.decode(m.group(1)).replaceAll("[\\\\/:*?\"<>|]", "_");
        }
        try {
            String path = Uri.parse(url).getLastPathSegment();
            if (path != null && path.contains(".")) return path.replaceAll("[\\\\/:*?\"<>|]", "_");
        } catch (Exception ignored) {}
        String ext = mime != null && mime.contains("/") ? mime.substring(mime.indexOf('/') + 1).split(";")[0] : "bin";
        return "museku-" + System.currentTimeMillis() + "." + ext;
    }

    private void httpDownload(String url, String filename, String mime) {
        String current = url;
        for (int hop = 0; hop <= 10; hop++) {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent", ua());
                String cookie = CookieManager.getInstance().getCookie(current);
                if (cookie != null) conn.setRequestProperty("Cookie", cookie);
                int code = conn.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null) { logDownloadFail(filename, "redirect tanpa lokasi"); return; }
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                if (code != 200) { logDownloadFail(filename, "HTTP " + code); return; }
                try (InputStream in = conn.getInputStream()) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[65536]; int n; long total = 0;
                    while ((n = in.read(buf)) > 0) {
                        total += n;
                        if (total > BLOB_MAX) { logDownloadFail(filename, Store.t(this, "berkas terlalu besar", "file too large")); return; }
                        bos.write(buf, 0, n);
                    }
                    saveToDownloads(bos.toByteArray(), filename, mime);
                }
                return;
            } catch (Exception e) { logDownloadFail(filename, String.valueOf(e.getMessage())); return; }
        }
        logDownloadFail(filename, Store.t(this, "terlalu banyak redirect", "too many redirects"));
    }

    private void saveToDownloads(byte[] bytes, String filename, String mime) {
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, filename);
            if (mime != null) cv.put(MediaStore.Downloads.MIME_TYPE, mime);
            cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) { logDownloadFail(filename, "MediaStore null"); return; }
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) { logDownloadFail(filename, "output null"); return; }
                out.write(bytes);
            }
            String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            Store.logDownload(this, stamp + " · OK · " + Store.slotName(this, slot()) + " · " + filename + " (" + bytes.length + " B)");
            toast(Store.t(this, "Tersimpan di Unduhan: ", "Saved to Downloads: ") + filename);
        } catch (Exception e) { logDownloadFail(filename, String.valueOf(e.getMessage())); }
    }
    private void logDownloadFail(String filename, String reason) {
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        Store.logDownload(this, stamp + " · GAGAL · " + Store.slotName(this, slot()) + " · " + filename + " · " + reason);
        toast(Store.t(this, "Unduhan gagal: ", "Download failed: ") + reason);
    }

    public class BlobBridge {
        private FileOutputStream out;
        private String filename = "unduhan.bin";
        private long received = 0;
        @JavascriptInterface public boolean onBegin(String id, long total, String name) {
            try {
                if (total > BLOB_MAX) { logDownloadFail(name, Store.t(BaseAccountActivity.this, "berkas terlalu besar (batas 500 MB)", "file too large (500 MB limit)")); return false; }
                filename = name == null || name.isEmpty() ? "unduhan.bin" : name.replaceAll("[\\\\/:*?\"<>|]", "_");
                received = 0;
                out = new FileOutputStream(new File(getCacheDir(), "blob_" + id + ".part"));
                return true;
            } catch (Exception e) { return false; }
        }
        @JavascriptInterface public boolean onChunk(String id, String base64) {
            try {
                byte[] b = Base64.decode(base64, Base64.DEFAULT);
                received += b.length;
                if (received > BLOB_MAX) { closeOut(); logDownloadFail(filename, "melebihi batas"); return false; }
                out.write(b);
                return true;
            } catch (Exception e) { return false; }
        }
        @JavascriptInterface public void onFinish(String id) {
            closeOut();
            new Thread(() -> {
                try {
                    File part = new File(getCacheDir(), "blob_" + id + ".part");
                    byte[] bytes = java.nio.file.Files.readAllBytes(part.toPath());
                    part.delete();
                    saveToDownloads(bytes, filename, null);
                } catch (Exception e) { logDownloadFail(filename, String.valueOf(e.getMessage())); }
            }).start();
        }
        @JavascriptInterface public void onError(String id, String message) {
            closeOut();
            logDownloadFail(filename, "blob: " + message);
        }
        private void closeOut() { try { if (out != null) out.close(); } catch (Exception ignored) {} out = null; }
    }

    // ---------- export / import cookie ----------
    private void doExportCookies() {
        CookieManager cm = CookieManager.getInstance();
        JSONObject o = new JSONObject();
        try {
            o.put("slot", slot());
            o.put("name", Store.slotName(this, slot()));
            o.put("url", Store.HOME_URL);
            String cookie = cm.getCookie(Store.HOME_URL);
            o.put("cookie", cookie == null ? "" : cookie);
            String cookieWww = cm.getCookie("https://www.muse.ai");
            o.put("cookie_www", cookieWww == null ? "" : cookieWww);
        } catch (Exception ignored) {}
        Store.putJson(this, "export_" + slot() + ".json", o);
        finishJob(true, "export-ok", "");
    }
    private void doImportCookies() {
        JSONObject o = Store.json(this, "import_" + slot() + ".json");
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        int count = 0;
        for (String key : new String[]{"cookie", "cookie_www"}) {
            String all = o.optString(key, "");
            if (all.isEmpty()) continue;
            String url = "cookie_www".equals(key) ? "https://www.muse.ai" : Store.HOME_URL;
            for (String pair : all.split(";")) {
                String p = pair.trim();
                if (p.contains("=")) { cm.setCookie(url, p + "; Path=/; Secure"); count++; }
            }
        }
        cm.flush();
        Store.file(this, "import_" + slot() + ".json").delete();
        web.loadUrl(Store.HOME_URL);
        finishJob(count > 0, "import-" + count, "");
    }

    // ---------- mesin job ----------
    private void writeJobStage(String stage) {
        try {
            JSONObject o = new JSONObject();
            o.put("job", jobId); o.put("slot", slot()); o.put("stage", stage);
            o.put("clicked", jobClicked); o.put("at", System.currentTimeMillis());
            Store.putJson(this, "job_stage_" + slot() + ".json", o);
        } catch (Exception ignored) {}
    }
    private void finishJob(boolean ok, String detail, String reply) {
        try {
            JSONObject o = new JSONObject();
            o.put("job", jobId); o.put("slot", slot()); o.put("ok", ok);
            o.put("detail", detail); o.put("reply", reply == null ? "" : reply);
            o.put("clicked", jobClicked); o.put("at", System.currentTimeMillis());
            Store.putJson(this, "job_result_" + slot() + ".json", o);
        } catch (Exception ignored) {}
        probeLog.append("selesai ok=").append(ok).append(" detail=").append(detail).append("\n");
        Store.write(this, "probe_log_" + slot() + ".txt", probeLog.toString());
        jobMode = "";
        if (hiddenJob) { hiddenJob = false; moveTaskToBack(true); }
    }

    private void jobTick() {
        if (jobMode.isEmpty() || web == null) return;
        if (System.currentTimeMillis() > jobDeadline) {
            // anti-dobel: bila klik kirim sudah terjadi, tandai tidak pasti, jangan ulang
            finishJob(jobSentVerified, jobClicked
                    ? Store.t(this, "timeout sesudah kirim, tidak diulang agar tidak dobel", "timed out after sending, not retried to avoid duplicates")
                    : Store.t(this, "timeout sebelum kirim", "timeout before sending"), "");
            return;
        }
        switch (jobMode) {
            case "ip":
                web.evaluateJavascript(Js.IP_PROBE, null);
                ui.postDelayed(this::jobTick, 6000);
                break;
            case "usage":
                usageTick++;
                web.evaluateJavascript(Js.usageStep(usageTick), null);
                ui.postDelayed(this::jobTick, 3500);
                break;
            case "broadcast":
            case "talk":
                if (jobPhase == 0) web.evaluateJavascript(Js.BC_DETECT, null);
                else if (jobPhase == 1) {
                    if ("talk".equals(jobMode) && baselineReply.isEmpty() && jobAttempts == 0)
                        web.evaluateJavascript(Js.LAST_REPLY, null);
                    else web.evaluateJavascript(Js.bcInsert(jobMessage), null);
                }
                else if (jobPhase == 2) web.evaluateJavascript(Js.bcSend(jobMessage, true, jobClicked), null);
                else if (jobPhase == 3) web.evaluateJavascript(Js.bcVerify(jobMessage, jobClicked), null);
                else if (jobPhase == 4) web.evaluateJavascript(Js.LAST_REPLY, null);
                ui.postDelayed(this::jobTick, jobPhase == 4 ? 5000 : 3000);
                break;
            default:
                finishJob(false, "mode tidak dikenal", "");
        }
    }

    public class JobBridge {
        @JavascriptInterface public void onEvent(String json) {
            ui.post(() -> handleJobEvent(json));
        }
    }

    private void handleJobEvent(String json) {
        if (jobMode.isEmpty()) return;
        try {
            JSONObject o = new JSONObject(json);
            String step = o.optString("step", "");
            probeLog.append(step).append(" ").append(json.length() > 300 ? json.substring(0, 300) : json).append("\n");
            switch (step) {
                case "ip": {
                    String ip = o.optString("ip", "");
                    JSONObject r = new JSONObject();
                    r.put("ip", ip); r.put("at", System.currentTimeMillis());
                    Store.putJson(this, "ip_" + slot() + ".json", r);
                    finishJob(!ip.isEmpty(), ip.isEmpty() ? o.optString("err", "gagal") : ip, ip);
                    break;
                }
                case "usage": {
                    String text = o.optString("text", "");
                    JSONObject parsed = UsageParser.parse(text);
                    if (parsed != null) {
                        parsed.put("at", System.currentTimeMillis());
                        Store.saveUsage(this, slot(), parsed);
                        finishJob(true, "usage-ok", "");
                    } else if (usageTick >= 12) {
                        JSONObject fail = new JSONObject();
                        fail.put("ok", false); fail.put("at", System.currentTimeMillis());
                        fail.put("detail", Store.t(this, "seksi pemakaian tidak ditemukan", "Usage section not found"));
                        Store.saveUsage(this, slot(), fail);
                        finishJob(false, "usage-tidak-terbaca", "");
                    }
                    break;
                }
                case "detect": {
                    String state = o.optString("state", "");
                    if ("composer".equals(state)) { jobPhase = 1; jobAttempts = 0; writeJobStage("composer"); }
                    else if ("login".equals(state)) finishJob(false, Store.t(this, "akun belum login", "account not signed in"), "");
                    else if (++jobAttempts > 15) finishJob(false, Store.t(this, "halaman/composer tidak siap", "page/composer not ready"), "");
                    break;
                }
                case "reply": {
                    String text = o.optString("text", "").trim();
                    boolean working = o.optBoolean("working", false);
                    if (jobPhase == 1) { baselineReply = text; jobAttempts = 1; break; }
                    if (jobPhase == 4) {
                        boolean changed = !text.isEmpty() && !text.equals(baselineReply)
                                && !text.contains(jobMessage.trim());
                        if (changed && !working) finishJob(true, "talk-ok", text);
                        else if (System.currentTimeMillis() > jobDeadline - 6000)
                            finishJob(jobSentVerified, Store.t(this, "terkirim, balasan belum terbaca", "sent, reply not read yet"), "");
                    }
                    break;
                }
                case "insert": {
                    if (o.optBoolean("ok", false)) { jobPhase = 2; jobAttempts = 0; writeJobStage("insert-ok"); }
                    else if (++jobAttempts > 5) finishJob(false, Store.t(this, "teks tidak masuk composer", "text did not enter composer"), "");
                    break;
                }
                case "send": {
                    if (o.optBoolean("clicked", false)) { jobClicked = true; writeJobStage("clicked"); }
                    if (o.optBoolean("ok", false)) { jobPhase = 3; jobAttempts = 0; }
                    else if (++jobAttempts > 8) {
                        if (jobClicked) { jobPhase = 3; jobAttempts = 0; }
                        else finishJob(false, Store.t(this, "tombol kirim tidak aktif", "send button not active"), "");
                    }
                    break;
                }
                case "verify": {
                    boolean found = o.optBoolean("found", false);
                    boolean clear = o.optBoolean("composerClear", false);
                    if (found || (jobClicked && clear)) {
                        jobSentVerified = true;
                        if ("talk".equals(jobMode)) { jobPhase = 4; jobAttempts = 0; writeJobStage("menunggu-balasan"); }
                        else finishJob(true, "broadcast-ok", "");
                    } else if (++jobAttempts > 10) {
                        if (jobClicked) {
                            jobSentVerified = false;
                            if ("talk".equals(jobMode)) { jobPhase = 4; jobAttempts = 0; }
                            else finishJob(false, Store.t(this, "terkirim belum terverifikasi, tidak diulang agar tidak dobel",
                                    "sent but not verified, not retried to avoid duplicates"), "");
                        } else finishJob(false, Store.t(this, "pesan belum terkirim", "message not sent yet"), "");
                    }
                    break;
                }
            }
        } catch (Exception e) {
            probeLog.append("event-error ").append(e.getMessage()).append("\n");
        }
    }

    private void toast(String s) { ui.post(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show()); }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else moveTaskToBack(true);
    }
    @Override protected void onResume() {
        super.onResume();
        Store.touchWarm(this, slot());
        if (web != null) web.onResume();
    }
    @Override protected void onPause() {
        super.onPause();
        if (web != null && jobMode.isEmpty()) web.onPause();
        CookieManager.getInstance().flush();
    }
    @Override protected void onDestroy() {
        if (receiver != null) try { unregisterReceiver(receiver); } catch (Exception ignored) {}
        Store.clearWarm(this, slot());
        super.onDestroy();
    }
}
