package id.museku.pro;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;

/** Helper UI programatik + tema. */
public final class Ui {
    private Ui() {}
    public static boolean dark(Context c) {
        String m = Store.setting(c, "theme", "system");
        if ("dark".equals(m)) return true;
        if ("light".equals(m)) return false;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    public static int bg(Context c) { return dark(c) ? 0xFF141824 : 0xFFF3F6FB; }
    public static int card(Context c) { return dark(c) ? 0xFF202637 : 0xFFFFFFFF; }
    public static int text(Context c) { return dark(c) ? 0xFFF1F4FA : 0xFF1F2430; }
    public static int muted(Context c) { return dark(c) ? 0xFF9AA5BC : 0xFF64748B; }
    public static final int ACCENT = 0xFF4F46E5;
    public static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(c, (int) radiusDp));
        return g;
    }
    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    public static TextView text(Context c, String s, int sp, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(text(c));
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }
    public static TextView muted(Context c, String s, int sp) {
        TextView t = text(c, s, sp, false); t.setTextColor(muted(c)); return t;
    }
    public static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c); b.setText(s); b.setAllCaps(false); b.setTextSize(14);
        b.setTextColor(primary ? Color.WHITE : text(c));
        b.setBackground(rounded(primary ? ACCENT : (dark(c) ? 0xFF2A3147 : 0xFFEEF2FF), 14, c));
        b.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 4), dp(c, 8), dp(c, 4)); b.setLayoutParams(lp);
        return b;
    }
    public static LinearLayout cardView(Context c) {
        LinearLayout l = col(c);
        l.setBackground(rounded(card(c), 18, c));
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(c, 16), dp(c, 6), dp(c, 16), dp(c, 6)); l.setLayoutParams(lp);
        l.setElevation(dp(c, 2));
        return l;
    }
    public static ImageView avatar(Context c, int slot, int sizeDp) {
        ImageView iv = new ImageView(c);
        int s = dp(c, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        File f = Store.displayAvatar(c, slot);
        Bitmap bmp = f != null ? BitmapFactory.decodeFile(f.getAbsolutePath()) : null;
        if (bmp != null) {
            iv.setImageBitmap(bmp);
            iv.setClipToOutline(true);
            iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() / 2f);
                }
            });
        } else {
            iv.setBackground(rounded(0xFFEEF2FF, sizeDp / 2f, c));
            iv.setImageBitmap(letterBitmap(Store.slotName(c, slot)));
        }
        return iv;
    }
    public static Bitmap letterBitmap(String name) {
        int s = 128; Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(ACCENT); p.setTextSize(64); p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        String ch = name.trim().isEmpty() ? "M" : name.trim().substring(0, 1).toUpperCase();
        cv.drawText(ch, s / 2f, s / 2f + 22, p);
        return b;
    }
    /** Latar wallpaper: gradasi bawaan atau gambar custom. */
    public static void applyWallpaper(Context c, View root) {
        String wp = Store.setting(c, "wallpaper", "none");
        if ("custom".equals(wp)) {
            File f = Store.file(c, "wallpaper.jpg");
            Bitmap bmp = f.exists() ? BitmapFactory.decodeFile(f.getAbsolutePath()) : null;
            if (bmp != null) { root.setBackground(new android.graphics.drawable.BitmapDrawable(c.getResources(), bmp)); return; }
        }
        int[] colors;
        switch (wp) {
            case "aurora": colors = new int[]{0xFF1E3A8A, 0xFF6D28D9, 0xFF0F766E}; break;
            case "senja": colors = new int[]{0xFFF59E0B, 0xFFEC4899, 0xFF7C3AED}; break;
            case "hutan": colors = new int[]{0xFF14532D, 0xFF16A34A, 0xFFA3E635}; break;
            case "laut": colors = new int[]{0xFF0C4A6E, 0xFF0284C7, 0xFF67E8F9}; break;
            default: root.setBackgroundColor(bg(c)); return;
        }
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        root.setBackground(g);
    }
}
