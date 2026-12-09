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

/** Log probe terakhir per slot. */
public class DiagnosticsActivity extends Activity {
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = Ui.col(this);
        Ui.applyWallpaper(this, root);
        root.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        Ui.applyInsetsIme(root);
        LinearLayout inner = Ui.centeredColumn(this);
        root.addView(inner);
        TextView title = Ui.text(this, Store.t(this, "Diagnostik probe", "Probe diagnostics"), 22, true);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        inner.addView(title);
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = Ui.col(this);
        content.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24));
        scroll.addView(content);
        scroll.setFillViewport(true);
        inner.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        boolean any = false;
        for (int slot = 1; slot <= Store.SLOT_TOTAL; slot++) {
            String log = Store.read(this, "probe_log_" + slot + ".txt", "");
            if (log.isEmpty()) continue;
            any = true;
            LinearLayout c = Ui.cardView(this);
            c.addView(Ui.text(this, Store.slotName(this, slot), 16, true));
            TextView body = Ui.muted(this, log, 12);
            body.setTextIsSelectable(true);
            c.addView(body);
            content.addView(c);
        }
        if (!any) {
            LinearLayout c = Ui.cardView(this);
            c.addView(Ui.muted(this, Store.t(this, "Probe belum pernah dijalankan. Jalankan Baca pemakaian atau Broadcast dulu.",
                    "No probe has run yet. Run Read usage or Broadcast first."), 14));
            content.addView(c);
        }
        setContentView(root);
    }
}
