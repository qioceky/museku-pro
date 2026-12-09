package id.museku.pro;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.TypefaceSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;

/** Helper UI programatik + tema Dark Liquid Glass + ikon Font Awesome. */
public final class Ui {
    private Ui() {}

    // Kode ikon Font Awesome Free Solid 6.5.2 (subset di assets/fonts).
    public static final String I_USERS = "\uf0c0", I_CHART = "\uf201", I_LAYERS = "\uf5fd", I_GEAR = "\uf013",
            I_BULLHORN = "\uf0a1", I_COMMENTS = "\uf086", I_DOWNLOAD = "\uf019", I_SHIELD = "\uf3ed",
            I_STAR = "\uf005", I_PLUS = "\uf067", I_SEARCH = "\uf002", I_COPY = "\uf0c5", I_RETRY = "\uf2f9",
            I_SEND = "\uf1d8", I_GAUGE = "\uf625", I_CLOCK = "\uf017", I_LOCK = "\uf023", I_DESKTOP = "\uf108",
            I_EXPORT = "\uf56e", I_IMPORT = "\uf56f", I_CHECK = "\uf00c", I_X = "\uf00d", I_WARN = "\uf071",
            I_BELL = "\uf0f3", I_WIFI = "\uf1eb", I_GLOBE = "\uf0ac", I_KEY = "\uf084", I_PIN = "\uf08d",
            I_ELLIPSIS = "\uf141", I_CHEVRON = "\uf054", I_PLUS_CIRCLE = "\uf055", I_SYNC = "\uf021",
            I_CLOUD_DOWN = "\uf0ed", I_FILE = "\uf15c", I_WRENCH = "\uf0ad", I_PALETTE = "\uf53f",
            I_LANG = "\uf1ab", I_MOON = "\uf186", I_SUN = "\uf185", I_TRASH = "\uf1f8", I_PEN = "\uf304",
            I_CAMERA = "\uf030", I_IMAGE = "\uf03e", I_SERVER = "\uf233", I_BOLT = "\uf0e7", I_USER = "\uf007",
            I_LIST = "\uf03a", I_GRID = "\uf009", I_DOT = "\uf192", I_MOBILE = "\uf3ce", I_CALENDAR = "\uf073",
            I_SAVE = "\uf0c7";

    private static Typeface faTypeface;
    public static Typeface fa(Context c) {
        if (faTypeface == null) {
            try { faTypeface = Typeface.createFromAsset(c.getAssets(), "fonts/fa-solid-900.ttf"); }
            catch (Exception e) { faTypeface = Typeface.DEFAULT; }
        }
        return faTypeface;
    }
    /** TextView ikon FA. */
    public static TextView icon(Context c, String code, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(code); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(fa(c)); t.setGravity(Gravity.CENTER);
        return t;
    }
    /** Pasang teks tombol dengan ikon FA di depan label. */
    public static void setIconText(Button b, String code, String label) {
        SpannableString s = new SpannableString(code + "  " + label);
        s.setSpan(new TypefaceSpan(fa(b.getContext())), 0, code.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setText(s);
    }

    public static boolean dark(Context c) {
        String m = Store.setting(c, "theme", "dark"); // default: Dark Liquid Glass
        if ("dark".equals(m)) return true;
        if ("light".equals(m)) return false;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    public static int bg(Context c) { return dark(c) ? 0xFF0B1026 : 0xFFF3F6FB; }
    /** Warna kartu kaca: tembus pandang agar gradasi/wallpaper di belakang terlihat. */
    public static int card(Context c) { return dark(c) ? 0x2EFFFFFF : 0xB8FFFFFF; }
    public static int glassStroke(Context c) { return dark(c) ? 0x59FFFFFF : 0x660F172A; }
    public static int text(Context c) { return dark(c) ? 0xFFF4F7FF : 0xFF1F2430; }
    public static int muted(Context c) { return dark(c) ? 0xFFB9C4DE : 0xFF64748B; }
    public static final int ACCENT = 0xFF6366F1;
    public static final int ACCENT2 = 0xFF14B8A6;
    public static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(c, (int) radiusDp));
        return g;
    }
    /** Latar kaca: isian tembus pandang + garis putih tipis. */
    public static GradientDrawable glass(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                dark(c) ? new int[]{0x38FFFFFF, 0x14FFFFFF} : new int[]{0xCFFFFFFF, 0x8CFFFFFF});
        g.setCornerRadius(dp(c, (int) radiusDp));
        g.setStroke(Math.max(1, dp(c, 1)), glassStroke(c));
        return g;
    }
    /** Blur asli (RenderEffect) untuk lapisan dekoratif di Android 12+; di bawahnya tanpa blur. */
    public static void blurBackdrop(View v, float radiusPx) {
        if (Build.VERSION.SDK_INT >= 31) {
            try { v.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                    radiusPx, radiusPx, android.graphics.Shader.TileMode.CLAMP)); }
            catch (Exception ignored) {}
        }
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
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    public static TextView muted(Context c, String s, int sp) {
        TextView t = text(c, s, sp, false); t.setTextColor(muted(c)); return t;
    }
    public static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c); b.setText(s); b.setAllCaps(false); b.setTextSize(14);
        b.setTextColor(primary ? Color.WHITE : text(c));
        if (primary) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{ACCENT, ACCENT2});
            g.setCornerRadius(dp(c, 20));
            b.setBackground(g);
        } else {
            b.setBackground(glass(c, 20));
        }
        b.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 4), dp(c, 8), dp(c, 4)); b.setLayoutParams(lp);
        return b;
    }
    public static LinearLayout cardView(Context c) {
        LinearLayout l = col(c);
        l.setBackground(glass(c, 24));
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
            iv.setBackground(rounded(dark(c) ? 0x33FFFFFF : 0xFFEEF2FF, sizeDp / 2f, c));
            iv.setImageBitmap(letterBitmap(Store.slotName(c, slot)));
        }
        return iv;
    }
    public static Bitmap letterBitmap(String name) {
        int s = 128; Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF818CF8); p.setTextSize(64); p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        String ch = name.trim().isEmpty() ? "M" : name.trim().substring(0, 1).toUpperCase();
        cv.drawText(ch, s / 2f, s / 2f + 22, p);
        return b;
    }
    /**
     * Latar: wallpaper khusus / gradasi pilihan / mesh Dark Liquid Glass bawaan.
     * Kartu kaca tembus pandang di atasnya, jadi wallpaper tetap terlihat.
     */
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
            case "senja": colors = new int[]{0xFF7C2D12, 0xFF9D174D, 0xFF4C1D95}; break;
            case "hutan": colors = new int[]{0xFF14532D, 0xFF166534, 0xFF365314}; break;
            case "laut": colors = new int[]{0xFF0C4A6E, 0xFF0369A1, 0xFF155E75}; break;
            default:
                // mesh gelap biru→ungu→toska (Dark Liquid Glass) / terang lembut
                colors = dark(c)
                        ? new int[]{0xFF0B1026, 0xFF1D1B4B, 0xFF3B1470, 0xFF0F3D3E}
                        : new int[]{0xFFF3F6FB, 0xFFE0E7FF, 0xFFCCFBF1};
                break;
        }
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        root.setBackground(g);
    }
}
