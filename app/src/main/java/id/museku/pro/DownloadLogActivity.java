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
        root.setPadding(0, Ui.dp(this, 32), 0, 0);
        TextView title = Ui.text(this, Store.t(this, "Log Unduhan", "Download Log"), 22, true);
        title.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        root.addView(title);
        TextView sub = Ui.muted(this, Store.t(this, "30 percobaan unduhan terakhir, semua akun",
                "Last 30 download attempts, all accounts"), 13);
        sub.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 8));
        root.addView(sub);
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = Ui.col(this);
        scroll.addView(content);
        root.addView(scroll);
        String log = Store.read(this, "download-log.txt", "");
        LinearLayout c = Ui.cardView(this);
        TextView body = Ui.muted(this, log.isEmpty()
                ? Store.t(this, "Belum ada percobaan unduhan tercatat.", "No download attempts recorded yet.") : log, 13);
        body.setTextIsSelectable(true);
        c.addView(body);
        content.addView(c);
        setContentView(root);
    }
}
