package id.museku.pro;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.content.res.ColorStateList;
import android.view.WindowInsets;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Switch;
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
import java.util.LinkedHashMap;
import java.util.Map;

/** Helper UI programatik: krem/violet (terang) + aurora (gelap) + ikon Font Awesome. */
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

    // Palet terukur gaya Musenatix, digambar ulang dengan kode sendiri.
    public static final int CREAM = 0xFFFAF7F2, CARD_LIGHT = 0xFFFFFFFF, STROKE_LIGHT = 0xFFF1E9E0;
    public static final int TEXT_DARK = 0xFF2B2320, MUTED_LIGHT = 0xFF9A8B81, SUBTITLE = 0xFFA08B7D;
    public static final int VIOLET = 0xFF6C3CE9, VIOLET_END = 0xFF8B5CF6, GLOW = 0xFFEFE6FF;
    public static final int HAIRLINE = 0xFFD9C8F5, AVATAR_RING = 0xFFF6F1EA, AURORA_BG = 0xFF14101F;
    public static final int ACCENT = VIOLET;
    public static final int ACCENT2 = VIOLET_END;

    public static boolean dark(Context c) {
        String m = Store.setting(c, "theme", "light"); // default baru: krem terang
        if ("dark".equals(m)) return true;
        if ("light".equals(m)) return false;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    public static int bg(Context c) { return dark(c) ? AURORA_BG : CREAM; }
    public static int card(Context c) { return dark(c) ? 0x24FFFFFF : CARD_LIGHT; }
    public static int glassStroke(Context c) { return dark(c) ? 0x33FFFFFF : STROKE_LIGHT; }
    public static int text(Context c) { return dark(c) ? 0xFFFFFFFF : TEXT_DARK; }
    public static int muted(Context c) { return dark(c) ? 0xB3FFFFFF : MUTED_LIGHT; }
    public static int subtitle(Context c) { return dark(c) ? 0x99FFFFFF : SUBTITLE; }
    public static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** Lebar layar saat ini dalam dp (mengikuti rotasi/ukuran jendela). */
    public static int screenWidthDp(Context c) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return Math.round(dm.widthPixels / dm.density);
    }
    /** Kolom grid akun: 2 di HP sempit, 3 mulai 600dp, 4 mulai 840dp. */
    public static int gridColumns(Context c) {
        int w = screenWidthDp(c);
        return w >= 840 ? 4 : (w >= 600 ? 3 : 2);
    }
    /** Lebar konten maksimum agar kartu tidak melar di layar lebar. */
    public static final int CONTENT_MAX_DP = 720;

    /** Kolom vertikal yang lebarnya dibatasi CONTENT_MAX_DP dan rata tengah di induknya. */
    public static class CenteredColumn extends LinearLayout {
        public CenteredColumn(Context c) {
            super(c);
            setOrientation(VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            setLayoutParams(lp);
        }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int maxW = dp(getContext(), CONTENT_MAX_DP);
            int mode = MeasureSpec.getMode(widthSpec);
            int size = MeasureSpec.getSize(widthSpec);
            if (mode != MeasureSpec.UNSPECIFIED && size > maxW)
                widthSpec = MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.EXACTLY);
            super.onMeasure(widthSpec, heightSpec);
        }
    }
    public static CenteredColumn centeredColumn(Context c) { return new CenteredColumn(c); }

    // Cache bitmap kecil (avatar/huruf) agar render daftar 20 akun tidak decode berulang.
    private static final Map<String, Bitmap> BMP_CACHE = new LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) { return size() > 48; }
    };
    /** Decode berkas gambar ter-downsample mendekati ukuran tampil (reqPx), dengan cache. */
    public static Bitmap decodeSampled(File f, int reqPx) {
        if (f == null || !f.exists()) return null;
        String key = f.getAbsolutePath() + "|" + f.lastModified() + "|" + f.length() + "|" + reqPx;
        synchronized (BMP_CACHE) {
            Bitmap hit = BMP_CACHE.get(key);
            if (hit != null && !hit.isRecycled()) return hit;
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, reqPx, reqPx);
        Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        if (bmp != null) synchronized (BMP_CACHE) { BMP_CACHE.put(key, bmp); }
        return bmp;
    }
    public static int sampleSize(int w, int h, int reqW, int reqH) {
        int sample = 1;
        while (w / (sample * 2) >= reqW && h / (sample * 2) >= reqH) sample *= 2;
        return sample;
    }

    public static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(c, (int) radiusDp));
        return g;
    }
    /** Permukaan kartu: putih krem di terang, tembus pandang di aurora gelap. Tanpa blur diri. */
    public static GradientDrawable glass(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                dark(c) ? new int[]{0x2BFFFFFF, 0x17FFFFFF} : new int[]{0xFFFFFFFF, 0xFFFFFDF9});
        g.setCornerRadius(dp(c, (int) radiusDp));
        g.setStroke(Math.max(1, dp(c, 1)), glassStroke(c));
        return g;
    }
    /** Dialog mengikuti tema aplikasi (bukan tema sistem), dengan animasi pop. */
    public static android.app.AlertDialog.Builder dialog(Context c) {
        return new android.app.AlertDialog.Builder(c, dark(c) ? R.style.DialogDark : R.style.DialogLight);
    }
    /** Padding root mengikuti status bar + gesture bar sungguhan. */
    public static void applyInsets(View root) {
        final int l = root.getPaddingLeft(), t = root.getPaddingTop();
        final int r = root.getPaddingRight(), b = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom);
            return insets;
        });
        root.requestApplyInsets();
    }
    /** Seperti applyInsets, tetapi padding bawah mengikuti keyboard (IME) agar composer naik. */
    public static void applyInsetsIme(View root) {
        final int l = root.getPaddingLeft(), t = root.getPaddingTop();
        final int r = root.getPaddingRight(), b = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
            v.setPadding(l + bars.left, t + bars.top, r + bars.right,
                    b + Math.max(bars.bottom, ime.bottom));
            return insets;
        });
        root.requestApplyInsets();
    }
    /** Logo MuseKu gambar sendiri: kotak violet membulat + huruf M putih. */
    public static ImageView logo(Context c, int sizeDp) {
        ImageView iv = new ImageView(c);
        int s = dp(c, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        iv.setContentDescription("MuseKu Pro");
        int px = 192;
        Bitmap bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setShader(new android.graphics.LinearGradient(0, 0, px, px, VIOLET, VIOLET_END,
                android.graphics.Shader.TileMode.CLAMP));
        cv.drawRoundRect(0, 0, px, px, px * 0.30f, px * 0.30f, p);
        p.setShader(null); p.setColor(Color.WHITE);
        p.setTextSize(px * 0.58f); p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawText("M", px / 2f, px * 0.71f, p);
        iv.setImageBitmap(bmp);
        return iv;
    }
    /** Tombol ikon lingkaran (header): label lewat contentDescription + tooltip. */
    public static Button iconButton(Context c, String code, String description, boolean primary) {
        Button b = new Button(c);
        b.setText(code); b.setTypeface(fa(c)); b.setTextSize(17); b.setAllCaps(false);
        b.setTextColor(primary ? Color.WHITE : (dark(c) ? Color.WHITE : VIOLET));
        b.setContentDescription(description);
        if (Build.VERSION.SDK_INT >= 26) b.setTooltipText(description);
        if (primary) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{VIOLET, VIOLET_END});
            g.setCornerRadius(dp(c, 24)); b.setBackground(g);
        } else {
            GradientDrawable g = new GradientDrawable();
            g.setColor(dark(c) ? 0x24FFFFFF : GLOW);
            g.setCornerRadius(dp(c, 24));
            g.setStroke(Math.max(1, dp(c, 1)), dark(c) ? 0x33FFFFFF : HAIRLINE);
            b.setBackground(g);
        }
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48));
        lp.setMargins(dp(c, 8), 0, 0, 0); b.setLayoutParams(lp);
        return b;
    }
    /** Gaya kolom isian: kartu membulat + garis krem/hairline. */
    public static void input(EditText e) {
        Context c = e.getContext();
        GradientDrawable g = new GradientDrawable();
        g.setColor(dark(c) ? 0x1FFFFFFF : 0xFFFFFDF9);
        g.setCornerRadius(dp(c, 16));
        g.setStroke(Math.max(1, dp(c, 1)), dark(c) ? 0x33FFFFFF : STROKE_LIGHT);
        e.setBackground(g);
        e.setTextColor(text(c));
        e.setHintTextColor(muted(c));
        e.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        e.setMinHeight(dp(c, 48));
        e.setTextSize(15);
    }
    public static void styleCompound(CompoundButton b) {
        Context c = b.getContext();
        ColorStateList tint = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{VIOLET, dark(c) ? 0x66FFFFFF : 0xFFD8CCC2});
        b.setButtonTintList(tint);
        if (b instanceof Switch) {
            ((Switch) b).setThumbTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{Color.WHITE, dark(c) ? 0xFFB9B0C4 : Color.WHITE}));
            ((Switch) b).setTrackTintList(tint);
        }
        b.setTextColor(text(c));
        b.setMinHeight(dp(c, 48)); b.setMinWidth(dp(c, 48));
        b.setMinWidth(dp(c, 48));
    }
    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    public static TextView text(Context c, String s, int sp, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(Math.max(12, sp)); t.setTextColor(text(c));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    public static TextView muted(Context c, String s, int sp) {
        TextView t = text(c, s, sp, false); t.setTextColor(muted(c)); return t;
    }
    public static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c); b.setText(s); b.setAllCaps(false); b.setTextSize(14);
        b.setTextColor(primary ? Color.WHITE : (dark(c) ? Color.WHITE : VIOLET));
        b.setSingleLine(false);
        b.setEllipsize(null);
        b.setMinHeight(dp(c, 48));
        if (primary) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{VIOLET, VIOLET_END});
            g.setCornerRadius(dp(c, 20));
            b.setBackground(g);
        } else {
            GradientDrawable g = new GradientDrawable();
            g.setColor(dark(c) ? 0x24FFFFFF : GLOW);
            g.setCornerRadius(dp(c, 20));
            g.setStroke(Math.max(1, dp(c, 1)), dark(c) ? 0x33FFFFFF : HAIRLINE);
            b.setBackground(g);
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
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(dark(c) ? 0x24FFFFFF : GLOW);
        ring.setStroke(Math.max(2, dp(c, 2)), dark(c) ? 0x40FFFFFF : AVATAR_RING);
        iv.setBackground(ring);
        iv.setPadding(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
        File f = Store.displayAvatar(c, slot);
        Bitmap bmp = f != null ? decodeSampled(f, Math.max(96, s * 2)) : null;
        if (bmp != null) {
            iv.setImageBitmap(bmp);
            iv.setClipToOutline(true);
            iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() / 2f);
                }
            });
        } else {
            iv.setImageBitmap(letterBitmap(Store.slotName(c, slot)));
        }
        return iv;
    }
    public static Bitmap letterBitmap(String name) {
        String ch0 = name.trim().isEmpty() ? "M" : name.trim().substring(0, 1).toUpperCase();
        synchronized (BMP_CACHE) {
            Bitmap hit = BMP_CACHE.get("letter|" + ch0);
            if (hit != null && !hit.isRecycled()) return hit;
        }
        int s = 128; Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(VIOLET); p.setTextSize(64); p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawText(ch0, s / 2f, s / 2f + 22, p);
        synchronized (BMP_CACHE) { BMP_CACHE.put("letter|" + ch0, b); }
        return b;
    }
    /**
     * Latar: wallpaper khusus, gradasi pilihan, krem terang, atau aurora gelap
     * (dasar #14101F + cahaya radial violet/teal/pink + overlay tipis).
     */
    public static void applyWallpaper(Context c, View root) {
        String wp = Store.setting(c, "wallpaper", "none");
        if ("custom".equals(wp)) {
            File f = Store.file(c, "wallpaper.jpg");
            android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
            Bitmap bmp = f.exists() ? decodeSampled(f, Math.max(dm.widthPixels, dm.heightPixels)) : null;
            if (bmp != null) { root.setBackground(new android.graphics.drawable.BitmapDrawable(c.getResources(), bmp)); return; }
        }
        if ("none".equals(wp)) {
            root.setBackground(dark(c) ? aurora(c) : creamGlow(c));
            return;
        }
        int[] colors;
        switch (wp) {
            case "aurora": root.setBackground(aurora(c)); return;
            case "senja": colors = dark(c) ? new int[]{0xFF2B1220, 0xFF7C2D4E, 0xFF3B1470}
                    : new int[]{0xFFFFF3E6, 0xFFFFE3EC, 0xFFEFE6FF}; break;
            case "hutan": colors = dark(c) ? new int[]{0xFF0C2118, 0xFF14532D, 0xFF123B2A}
                    : new int[]{0xFFF2F8EE, 0xFFE2F2DC, 0xFFFAF7F2}; break;
            case "laut": colors = dark(c) ? new int[]{0xFF0A1B2E, 0xFF0C4A6E, 0xFF123B4F}
                    : new int[]{0xFFEFF7FB, 0xFFDFF1F7, 0xFFEFE6FF}; break;
            default: root.setBackground(dark(c) ? aurora(c) : creamGlow(c)); return;
        }
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors));
    }
    private static GradientDrawable radial(int color, float cx, float cy, int radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientCenter(cx, cy);
        g.setGradientRadius(dp(c, radiusDp));
        g.setColors(new int[]{color, color & 0x00FFFFFF});
        return g;
    }
    private static LayerDrawable aurora(Context c) {
        GradientDrawable base = new GradientDrawable();
        base.setColor(AURORA_BG);
        GradientDrawable overlay = new GradientDrawable();
        overlay.setColor(0x6614101F);
        return new LayerDrawable(new android.graphics.drawable.Drawable[]{
                base,
                radial(0xD97C4DFF, 0.08f, 0.0f, 1100, c),
                radial(0xBF0EA5B7, 1.0f, 0.26f, 1050, c),
                radial(0x8CDB2777, 0.55f, 1.08f, 1250, c),
                overlay});
    }
    private static LayerDrawable creamGlow(Context c) {
        GradientDrawable base = new GradientDrawable();
        base.setColor(CREAM);
        return new LayerDrawable(new android.graphics.drawable.Drawable[]{
                base,
                radial(0x66EFE6FF, 0.05f, 0.0f, 700, c),
                radial(0x40F6E8FF, 1.0f, 0.9f, 800, c)});
    }
}
