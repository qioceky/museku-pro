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

/** Riwayat unduhan semua akun. */
public class DownloadLogActivity extends Activity {
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = Ui.col(this);
        Ui.applyWallpaper(this, root);
        root.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        Ui.applyInsetsIme(root);
        LinearLayout inner = Ui.centeredColumn(this);
        root.addView(inner);
        TextView title = Ui.text(this, Store.t(this, "Log unduhan", "Download Log"), 22, true);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), 0);
        inner.addView(title);
        TextView sub = Ui.muted(this, Store.t(this, "30 percobaan unduhan terakhir, semua akun",
                "Last 30 download attempts, all accounts"), 13);
        sub.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8));
        inner.addView(sub);
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = Ui.col(this);
        content.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24));
        scroll.addView(content);
        scroll.setFillViewport(true);
        inner.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        String log = Store.read(this, "download-log.txt", "");
        if (log.isEmpty()) {
            LinearLayout c = Ui.cardView(this);
            c.addView(Ui.muted(this, Store.t(this, "Belum ada percobaan unduhan tercatat.",
                    "No download attempts recorded yet."), 14));
            content.addView(c);
        } else {
            for (String line : log.split("\n")) {
                if (line.trim().isEmpty()) continue;
                LinearLayout c = Ui.cardView(this);
                TextView body = Ui.muted(this, line, 13);
                body.setTextIsSelectable(true);
                c.addView(body);
                String filename = okFilename(line);
                if (filename != null) {
                    Button open = Ui.button(this, Store.t(this, "Buka berkas", "Open file"), true);
                    Ui.setIconText(open, Ui.I_FILE, Store.t(this, "Buka berkas", "Open file"));
                    open.setOnClickListener(v -> openDownload(filename));
                    c.addView(open);
                }
                content.addView(c);
            }
        }
        setContentView(root);
    }

    /** Nama berkas dari baris log OK: "stamp · OK · akun · nama (N B)". */
    private String okFilename(String line) {
        String[] parts = line.split(" · ");
        if (parts.length < 4 || !"OK".equals(parts[1].trim())) return null;
        String name = parts[3].trim();
        int paren = name.lastIndexOf(" (");
        if (paren > 0 && name.endsWith(" B)")) name = name.substring(0, paren);
        return name.isEmpty() ? null : name;
    }
    private void openDownload(String filename) {
        try {
            android.net.Uri uri = null;
            String mime = null;
            try (android.database.Cursor cur = getContentResolver().query(
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    new String[]{android.provider.MediaStore.Downloads._ID,
                            android.provider.MediaStore.Downloads.MIME_TYPE},
                    android.provider.MediaStore.Downloads.DISPLAY_NAME + "=?",
                    new String[]{filename}, null)) {
                if (cur != null && cur.moveToFirst()) {
                    uri = android.content.ContentUris.withAppendedId(
                            android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cur.getLong(0));
                    mime = cur.getString(1);
                }
            }
            if (uri == null) {
                Toast.makeText(this, Store.t(this, "Berkas tidak ditemukan di Unduhan.",
                        "File not found in Downloads."), Toast.LENGTH_SHORT).show();
                return;
            }
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(uri, mime == null ? "*/*" : mime);
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(view);
        } catch (Exception e) {
            Toast.makeText(this, Store.t(this, "Gagal membuka berkas: ", "Could not open file: ")
                    + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
