package com.gathin.tvhome;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Visual On-TV Theme Gallery (v2.8) — 7 Material You Palettes + 29 Official CleanYourTV Themes
 * (25 bundled offline HD wallpapers in assets/themes/) + Custom Photos.
 */
public final class ThemeGallery {

    private static final String TAG = "TvHome.ThemeGallery";
    public static final String KEY_ACTIVE_THEME_ID = "m3_active_theme_id";
    private static final String RAW_BASE = "https://raw.githubusercontent.com/mirelli33/Aura-TV-Home/main/themes/";

    private static final ExecutorService DOWNLOAD_POOL = Executors.newFixedThreadPool(2);
    private static final ExecutorService THUMB_POOL = Executors.newFixedThreadPool(2);
    private static final ConcurrentHashMap<String, String> BUNDLED_ASSET_CACHE = new ConcurrentHashMap<>();
    private static volatile WeakReference<MainActivity> activeActivityRef = new WeakReference<>(null);
    private static Handler mainHandler;

    private static Handler main() {
        if (mainHandler == null) mainHandler = new Handler(Looper.getMainLooper());
        return mainHandler;
    }

    public static void setActiveActivity(MainActivity activity) {
        activeActivityRef = new WeakReference<>(activity);
    }

    private static MainActivity getLiveActivity() {
        MainActivity a = activeActivityRef.get();
        if (a == null || a.isFinishing() || a.isDestroyed()) return null;
        return a;
    }

    public static String getBundledAssetPath(Context ctx, ThemeSpec spec) {
        if (ctx == null || spec == null || spec.wallpaperRelPath == null || spec.wallpaperRelPath.isEmpty()) {
            return null;
        }
        String cached = BUNDLED_ASSET_CACHE.get(spec.id);
        if (cached != null) {
            return cached.isEmpty() ? null : cached;
        }
        String[] exts = {".webp", ".jpg", ".png"};
        for (String ext : exts) {
            String candidate = "themes/" + spec.id + ext;
            try (InputStream is = ctx.getAssets().open(candidate)) {
                BUNDLED_ASSET_CACHE.put(spec.id, candidate);
                return candidate;
            } catch (Throwable ignored) {
            }
        }
        BUNDLED_ASSET_CACHE.put(spec.id, "");
        return null;
    }

    public static final class ThemeSpec {
        public final String id;
        public final String name;
        public final String category; // "m3" | "cleanyourtv" | "festival"
        public final String subtitle;
        public final String preset;
        public final String wallpaperRelPath; // "" if procedural/solid only
        public final int columns;
        public final int rowsBelow;
        public final boolean dockGlass;
        public final boolean singleRow;
        public final String glassStyle; // "glass" | "rim" | "halo"
        public final int skyIntensity;
        public final String festival;   // "" | "halloween" | "diwali" | "dussehra"
        public final int bgTop;
        public final int bgBottom;
        public final int accent;

        public ThemeSpec(String id, String name, String category, String subtitle, String preset,
                         String wallpaperRelPath, int columns, int rowsBelow, boolean dockGlass,
                         boolean singleRow, String glassStyle, int skyIntensity, String festival,
                         int bgTop, int bgBottom, int accent) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.subtitle = subtitle;
            this.preset = preset;
            this.wallpaperRelPath = wallpaperRelPath;
            this.columns = columns;
            this.rowsBelow = rowsBelow;
            this.dockGlass = dockGlass;
            this.singleRow = singleRow;
            this.glassStyle = glassStyle;
            this.skyIntensity = skyIntensity;
            this.festival = festival;
            this.bgTop = bgTop;
            this.bgBottom = bgBottom;
            this.accent = accent;
        }
    }

    private static final List<ThemeSpec> ALL_THEMES = buildCatalog();

    private ThemeGallery() {
    }

    public static List<ThemeSpec> getCatalog() {
        return ALL_THEMES;
    }

    public static ThemeSpec findById(String id) {
        if (id == null) return null;
        for (ThemeSpec t : ALL_THEMES) {
            if (t.id.equalsIgnoreCase(id)) return t;
        }
        return null;
    }

    public static String getActiveThemeId(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_THEME_ID, "m3_indigo");
    }

    private static List<ThemeSpec> buildCatalog() {
        List<ThemeSpec> l = new ArrayList<>();

        // --- 7 Material You Palettes ---
        l.add(new ThemeSpec("m3_solar", "☀️ Ciclo Solar M3", "m3", "Cambia según el sol real", MaterialThemeHelper.PRESET_SOLAR,
                "", 5, 0, true, false, "glass", 35, "", 0xFF15588D, 0xFF0C131B, 0xFF9ECAFF));
        l.add(new ThemeSpec("m3_indigo", "💜 Lavanda Material 3", "m3", "Clásico M3 equilibrado", MaterialThemeHelper.PRESET_INDIGO,
                "", 5, 0, true, false, "glass", 0, "", 0xFF3E2970, 0xFF121017, 0xFFD0BCFF));
        l.add(new ThemeSpec("m3_aurora", "💚 Aurora Esmeralda", "m3", "Verdes nórdicos M3", MaterialThemeHelper.PRESET_AURORA,
                "", 5, 0, true, false, "glass", 0, "", 0xFF126E62, 0xFF0C1513, 0xFF80D5C8));
        l.add(new ThemeSpec("m3_ocean", "🌊 Océano Azul", "m3", "Azul profundo luminoso", MaterialThemeHelper.PRESET_OCEAN,
                "", 5, 0, true, false, "glass", 0, "", 0xFF15588D, 0xFF0C131B, 0xFF9ECAFF));
        l.add(new ThemeSpec("m3_sunset", "🌇 Atardecer Cálido", "m3", "Ámbar y coral suave", MaterialThemeHelper.PRESET_SUNSET,
                "", 5, 0, true, false, "glass", 0, "", 0xFF8C382B, 0xFF18100E, 0xFFFFB4A8));
        l.add(new ThemeSpec("m3_forest", "🌲 Bosque Profundo", "m3", "Verde salvia relajante", MaterialThemeHelper.PRESET_FOREST,
                "", 5, 0, true, false, "glass", 0, "", 0xFF2E6036, 0xFF0F1510, 0xFFA5D3A6));
        l.add(new ThemeSpec("m3_amoled", "🖤 Negro Puro OLED", "m3", "Contraste infinito 0% brillo", MaterialThemeHelper.PRESET_AMOLED,
                "", 5, 0, false, false, "rim", 0, "", 0xFF050507, 0xFF000000, 0xFFD0BCFF));

        // --- 3 Animated Festival Themes ---
        l.add(new ThemeSpec("halloween", "🎃 Halloween Animado", "festival", "Murciélagos + calabaza + HD", MaterialThemeHelper.PRESET_SUNSET,
                "wallpapers/001.jpg", 5, 0, true, false, "halo", 0, "halloween", 0xFF2E1208, 0xFF07050B, 0xFFFF7A1A));
        l.add(new ThemeSpec("diwali", "🪔 Diwali Dorado", "festival", "Lámparas Diya + pétalos + HD", MaterialThemeHelper.PRESET_SUNSET,
                "wallpapers/01-row-of-diyas.jpg", 5, 0, true, false, "halo", 0, "diwali", 0xFF3A1D08, 0xFF0A0508, 0xFFFFB23C));
        l.add(new ThemeSpec("dussehra", "🌼 Dussehra Festivo", "festival", "Campana + caléndulas + HD", MaterialThemeHelper.PRESET_SUNSET,
                "wallpaper.jpg", 5, 0, true, false, "halo", 0, "dussehra", 0xFF3A140A, 0xFF120809, 0xFFFFB23C));

        // --- 27 Official HD & Special Themes ---
        l.add(new ThemeSpec("marc-marquez-93", "🏍️ Marc Márquez #93 · MotoGP", "cleanyourtv", "Rojo racing · Halo carmesí + HD", MaterialThemeHelper.PRESET_RACING,
                "wallpaper.jpg", 5, 0, true, false, "halo", 0, "", 0xFF8E0F1D, 0xFF0A0608, 0xFFFF4D4F));
        l.add(new ThemeSpec("dock-glass", "💎 Dock Glass (1 Fila)", "cleanyourtv", "Cristal esmerilado Apple TV", MaterialThemeHelper.PRESET_INDIGO,
                "", 5, 0, true, true, "glass", 0, "", 0xFF23253A, 0xFF0B0C14, 0xFFD0BCFF));
        l.add(new ThemeSpec("ambient-glass", "🏔️ Ambient Glass", "cleanyourtv", "Alpes suizos + Dock cristal", MaterialThemeHelper.PRESET_OCEAN,
                "wallpapers/01-alps-switzerland.jpg", 5, 0, true, true, "glass", 0, "", 0xFF193C59, 0xFF09121B, 0xFF9ECAFF));
        l.add(new ThemeSpec("cinematic", "🎬 Cinematic Shelf", "cleanyourtv", "6 columnas + ambiente cine", MaterialThemeHelper.PRESET_INDIGO,
                "wallpaper.jpg", 6, 0, true, false, "glass", 0, "", 0xFF291D3D, 0xFF09070F, 0xFFEADDFF));
        l.add(new ThemeSpec("glass", "🪟 Glass Studio", "cleanyourtv", "6 columnas + cristal pulido", MaterialThemeHelper.PRESET_OCEAN,
                "wallpaper.jpg", 6, 0, true, false, "glass", 0, "", 0xFF16324A, 0xFF080F17, 0xFF9ECAFF));
        l.add(new ThemeSpec("glass-gallery", "🖼️ Glass Gallery (7 cols)", "cleanyourtv", "7 columnas + marea HD", MaterialThemeHelper.PRESET_AURORA,
                "wallpapers/01-tidal.jpg", 7, 0, true, false, "glass", 0, "", 0xFF0E3B3C, 0xFF071316, 0xFF80D5C8));
        l.add(new ThemeSpec("aurora", "🌌 Aurora Boreal", "cleanyourtv", "Cielo ártico + halo verde", MaterialThemeHelper.PRESET_AURORA,
                "wallpaper.jpg", 5, 0, true, false, "halo", 35, "", 0xFF0E4F46, 0xFF070A14, 0xFF80D5C8));
        l.add(new ThemeSpec("aerial", "✈️ Aerial Europa", "cleanyourtv", "Amanecer aéreo + cristal", MaterialThemeHelper.PRESET_OCEAN,
                "wallpapers/01-northern-europe-sunrise.jpg", 5, 0, true, false, "glass", 35, "", 0xFF23405E, 0xFF06080D, 0xFF9ECAFF));
        l.add(new ThemeSpec("twilight", "🌆 Fuji Twilight", "cleanyourtv", "Monte Fuji al anochecer", MaterialThemeHelper.PRESET_INDIGO,
                "wallpapers/01-fuji-twilight.jpg", 5, 0, true, false, "glass", 35, "", 0xFF392359, 0xFF0B0915, 0xFFD0BCFF));
        l.add(new ThemeSpec("storm", "⛈️ Storm Dark", "cleanyourtv", "Tormenta eléctrica + cristal", MaterialThemeHelper.PRESET_OCEAN,
                "wallpapers/001.jpg", 5, 0, true, false, "halo", 0, "", 0xFF152538, 0xFF02050A, 0xFF8AB4F8));
        l.add(new ThemeSpec("red-rain", "🌧️ Red Rain", "cleanyourtv", "Neón carmesí + 6 columnas", MaterialThemeHelper.PRESET_SUNSET,
                "wallpaper.jpg", 6, 0, true, false, "halo", 0, "", 0xFF5A161C, 0xFF0E0507, 0xFFFF897D));
        l.add(new ThemeSpec("ruska", "🍂 Ruska Otoño", "cleanyourtv", "Otoño finlandés cálido", MaterialThemeHelper.PRESET_SUNSET,
                "wallpaper.jpg", 5, 0, true, false, "glass", 0, "", 0xFF5C3118, 0xFF07080D, 0xFFFFB4A8));
        l.add(new ThemeSpec("nature-calm", "🌿 Nature Calm", "cleanyourtv", "Bosque sereno + 6 columnas", MaterialThemeHelper.PRESET_FOREST,
                "wallpapers/001.jpg", 6, 0, true, false, "glass", 0, "", 0xFF1D452B, 0xFF08120B, 0xFFA5D3A6));
        l.add(new ThemeSpec("ridgelines", "⛰️ Ridgelines", "cleanyourtv", "Cumbres y luz alpina", MaterialThemeHelper.PRESET_INDIGO,
                "wallpapers/01-first-light.jpg", 5, 0, true, false, "glass", 35, "", 0xFF2B2246, 0xFF0A0712, 0xFFD0BCFF));
        l.add(new ThemeSpec("scenes", "🏞️ Scenes Dusk", "cleanyourtv", "Montañas al atardecer", MaterialThemeHelper.PRESET_SUNSET,
                "wallpapers/01-dusk-peaks.jpg", 5, 0, true, false, "glass", 35, "", 0xFF4B283A, 0xFF0D0B14, 0xFFFFB4A8));
        l.add(new ThemeSpec("stockholm", "🇸🇪 Stockholm", "cleanyourtv", "Amanecer escandinavo", MaterialThemeHelper.PRESET_OCEAN,
                "wallpapers/01-gryning.jpg", 5, 0, true, false, "glass", 35, "", 0xFF1A2C47, 0xFF04060E, 0xFF9ECAFF));
        l.add(new ThemeSpec("sweden", "🌲 Sweden 6-Col", "cleanyourtv", "6 columnas + paisaje nórdico", MaterialThemeHelper.PRESET_FOREST,
                "wallpapers/001.jpg", 6, 0, true, false, "glass", 0, "", 0xFF18362F, 0xFF08100E, 0xFF80D5C8));
        l.add(new ThemeSpec("christmas", "🎄 Christmas Winter", "cleanyourtv", "Noche invernal + dock suave", MaterialThemeHelper.PRESET_OCEAN,
                "wallpaper.jpg", 5, 0, true, false, "halo", 0, "", 0xFF102854, 0xFF050A1C, 0xFF9ECAFF));
        l.add(new ThemeSpec("istanbul", "🕌 Istanbul", "cleanyourtv", "6 columnas + borde fino Rim", MaterialThemeHelper.PRESET_SUNSET,
                "wallpapers/evening.jpg", 6, 0, false, false, "rim", 0, "", 0xFF3E2218, 0xFF050507, 0xFFFFD88D));
        l.add(new ThemeSpec("istanbul_v2", "🌉 Istanbul v2", "cleanyourtv", "Bósforo nocturno + Rim", MaterialThemeHelper.PRESET_OCEAN,
                "wallpapers/evening.jpg", 6, 0, false, false, "rim", 0, "", 0xFF1C2C46, 0xFF050507, 0xFF9ECAFF));
        l.add(new ThemeSpec("retro", "🕹️ Retro Arcade", "cleanyourtv", "5 columnas + estilo retro Rim", MaterialThemeHelper.PRESET_INDIGO,
                "wallpapers/4pm_9pm.jpg", 5, 0, false, false, "rim", 0, "", 0xFF3B144A, 0xFF050507, 0xFFFF6EC7));
        l.add(new ThemeSpec("blocky", "🟩 Blocky Voxel", "cleanyourtv", "Paisajes voxel luminosos", MaterialThemeHelper.PRESET_FOREST,
                "wallpapers/01-meadow-day.png", 5, 0, true, false, "glass", 0, "", 0xFF285934, 0xFF0D1710, 0xFFA5D3A6));
        l.add(new ThemeSpec("weeb", "⛩️ Amber Anime", "cleanyourtv", "4 columnas grandes + arte HD", MaterialThemeHelper.PRESET_SUNSET,
                "wallpapers/01-amber-demon.jpg", 4, 0, false, false, "halo", 0, "", 0xFF561D12, 0xFF050505, 0xFFFFB4A8));
        l.add(new ThemeSpec("family", "👨‍👩‍👧 Family Clean", "cleanyourtv", "6 columnas limpias + Rim", MaterialThemeHelper.PRESET_OCEAN,
                "wallpapers/evening.jpg", 6, 0, false, false, "rim", 0, "", 0xFF1B2B40, 0xFF000000, 0xFF9ECAFF));
        l.add(new ThemeSpec("six-columns", "⊞ Six Columns OLED", "cleanyourtv", "6 cols + 1 fila extra · OLED", MaterialThemeHelper.PRESET_AMOLED,
                "", 6, 1, false, false, "rim", 0, "", 0xFF101014, 0xFF000000, 0xFFD0BCFF));
        l.add(new ThemeSpec("minimal", "▫️ Minimal Clean", "cleanyourtv", "5 cols + 1 fila · sin ruido", MaterialThemeHelper.PRESET_AMOLED,
                "", 5, 1, false, false, "rim", 0, "", 0xFF121218, 0xFF000000, 0xFFFFFFFF));
        l.add(new ThemeSpec("default", "🏠 Aura Clásico", "cleanyourtv", "4 columnas clásicas grandes", MaterialThemeHelper.PRESET_INDIGO,
                "", 4, 0, true, false, "glass", 0, "", 0xFF2A2142, 0xFF0E0C14, 0xFFD0BCFF));

        return Collections.unmodifiableList(l);
    }

    public static JSONArray catalogToJson(Context ctx) {
        JSONArray arr = new JSONArray();
        String activeId = getActiveThemeId(ctx);
        for (ThemeSpec t : ALL_THEMES) {
            try {
                boolean bundled = getBundledAssetPath(ctx, t) != null;
                arr.put(new JSONObject()
                        .put("id", t.id)
                        .put("name", t.name)
                        .put("category", t.category)
                        .put("subtitle", t.subtitle)
                        .put("columns", t.columns)
                        .put("glassStyle", t.glassStyle)
                        .put("singleRow", t.singleRow)
                        .put("festival", t.festival)
                        .put("hasHdWallpaper", !t.wallpaperRelPath.isEmpty())
                        .put("bundled", bundled)
                        .put("bgTop", String.format(Locale.US, "#%06X", t.bgTop & 0xFFFFFF))
                        .put("bgBottom", String.format(Locale.US, "#%06X", t.bgBottom & 0xFFFFFF))
                        .put("accent", String.format(Locale.US, "#%06X", t.accent & 0xFFFFFF))
                        .put("active", t.id.equals(activeId)));
            } catch (Throwable ignored) {
            }
        }
        return arr;
    }

    public static void applyTheme(final MainActivity activity, final ThemeSpec spec) {
        if (activity == null || spec == null) return;
        setActiveActivity(activity);
        SharedPreferences sp = activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        Config oldCfg = Config.load(activity);
        String oldFest = sp.getString("festival", "");

        boolean layoutChanged = oldCfg.columns != spec.columns
                || oldCfg.rowsBelowDock != spec.rowsBelow
                || oldCfg.dockGlass != spec.dockGlass
                || oldCfg.singleRow != spec.singleRow
                || !spec.glassStyle.equals(oldCfg.glassStyle)
                || oldCfg.skyIntensity != spec.skyIntensity
                || !spec.festival.equals(oldFest);

        String bundledAsset = getBundledAssetPath(activity, spec);
        File cachedImg = (bundledAsset == null) ? getCachedWallpaperFile(activity, spec) : null;
        boolean hasCachedFile = cachedImg != null && cachedImg.isFile() && cachedImg.length() > 1024;
        String presetToSet;
        if (bundledAsset != null) {
            presetToSet = "asset:" + bundledAsset;
        } else if (hasCachedFile) {
            presetToSet = "file:" + cachedImg.getAbsolutePath();
        } else {
            presetToSet = spec.preset;
        }

        SharedPreferences.Editor ed = sp.edit();
        ed.putString(KEY_ACTIVE_THEME_ID, spec.id);
        ed.putString(MaterialThemeHelper.KEY_COLOR_PALETTE, spec.preset);
        ed.putString(MaterialThemeHelper.KEY_WALLPAPER_PRESET, presetToSet);
        ed.putString(Config.WALLPAPER_CHOICE_KEY, WallpaperRotation.CHOICE_NONE);
        ed.putInt("columns", spec.columns);
        ed.putInt(Config.ROWS_BELOW_DOCK_KEY, spec.rowsBelow);
        ed.putBoolean("dock_glass", spec.dockGlass);
        ed.putBoolean("single_row", spec.singleRow);
        ed.putString("glass_style", spec.glassStyle);
        ed.putInt("sky_intensity", spec.skyIntensity);
        ed.putString("festival", spec.festival);
        ed.putLong(Config.SETTINGS_REVISION_KEY, sp.getLong(Config.SETTINGS_REVISION_KEY, 0L) + 1L);
        ed.apply();

        MaterialThemeHelper.invalidateWallpaperCache();

        if (layoutChanged) {
            activity.recreate();
        } else {
            activity.syncSettingsRevision();
            activity.refreshCompanionUi();
        }

        if (!spec.wallpaperRelPath.isEmpty() && bundledAsset == null && !hasCachedFile) {
            Toast.makeText(activity, "🎨 Tema " + spec.name + " aplicado · Descargando fondo HD...", Toast.LENGTH_SHORT).show();
            downloadThemeWallpaperAsync(activity.getApplicationContext(), spec);
        } else {
            Toast.makeText(activity, "🎨 Tema aplicado: " + spec.name, Toast.LENGTH_SHORT).show();
        }
    }

    public static void applyRandomTheme(MainActivity activity) {
        if (activity == null || ALL_THEMES.isEmpty()) return;
        String currentId = getActiveThemeId(activity);
        List<ThemeSpec> candidates = new ArrayList<>();
        for (ThemeSpec t : ALL_THEMES) {
            if (!t.id.equalsIgnoreCase(currentId)) {
                candidates.add(t);
            }
        }
        if (candidates.isEmpty()) candidates.addAll(ALL_THEMES);
        ThemeSpec chosen = candidates.get(new Random().nextInt(candidates.size()));
        applyTheme(activity, chosen);
    }

    public static void applyCustomPhoto(MainActivity activity, File photo) {
        if (activity == null || photo == null || !photo.isFile()) return;
        setActiveActivity(activity);
        SharedPreferences sp = activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        sp.edit()
                .putString(KEY_ACTIVE_THEME_ID, "photo:" + photo.getAbsolutePath())
                .putString(MaterialThemeHelper.KEY_WALLPAPER_PRESET, "file:" + photo.getAbsolutePath())
                .putString(Config.WALLPAPER_CHOICE_KEY, WallpaperRotation.CHOICE_NONE)
                .apply();
        MaterialThemeHelper.invalidateWallpaperCache();
        activity.refreshCompanionUi();
        Toast.makeText(activity, "📷 Fondo aplicado: " + photo.getName(), Toast.LENGTH_SHORT).show();
    }

    private static File getCachedWallpaperFile(Context ctx, ThemeSpec spec) {
        if (spec.wallpaperRelPath == null || spec.wallpaperRelPath.isEmpty()) return null;
        File dir = new File(ctx.getFilesDir(), "theme_wallpapers");
        if (!dir.exists()) dir.mkdirs();
        String ext = spec.wallpaperRelPath.endsWith(".png") ? ".png" : ".jpg";
        return new File(dir, spec.id + ext);
    }

    private static void downloadThemeWallpaperAsync(final Context appCtx, final ThemeSpec spec) {
        DOWNLOAD_POOL.execute(() -> {
            HttpURLConnection conn = null;
            boolean ok = false;
            try {
                String urlStr = RAW_BASE + spec.id + "/" + spec.wallpaperRelPath;
                File dest = getCachedWallpaperFile(appCtx, spec);
                if (dest == null) return;
                File tmp = new File(dest.getAbsolutePath() + ".tmp");
                conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(12000);
                conn.setRequestProperty("User-Agent", "AuraTVHome/2.8");
                int code = conn.getResponseCode();
                if (code == HttpURLConnection.HTTP_OK) {
                    try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    }
                    if (tmp.length() > 1024) {
                        if (dest.exists()) dest.delete();
                        tmp.renameTo(dest);
                        ok = true;
                        SharedPreferences sp = appCtx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
                        if (spec.id.equals(sp.getString(KEY_ACTIVE_THEME_ID, ""))) {
                            sp.edit().putString(MaterialThemeHelper.KEY_WALLPAPER_PRESET, "file:" + dest.getAbsolutePath()).apply();
                            MaterialThemeHelper.invalidateWallpaperCache();
                            main().post(() -> {
                                MainActivity live = getLiveActivity();
                                if (live != null) {
                                    live.refreshCompanionUi();
                                    Toast.makeText(live, "🖼️ Fondo HD listo: " + spec.name, Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    } else {
                        Log.w(TAG, "Downloaded wallpaper too small for " + spec.id + " (" + tmp.length() + " B)");
                        tmp.delete();
                    }
                } else {
                    Log.w(TAG, "HTTP " + code + " downloading wallpaper for " + spec.id + " (" + urlStr + ")");
                }
            } catch (Throwable t) {
                Log.w(TAG, "Failed downloading wallpaper for " + spec.id + ": " + t.getMessage(), t);
            } finally {
                if (conn != null) conn.disconnect();
            }
            if (!ok) {
                main().post(() -> {
                    MainActivity live = getLiveActivity();
                    if (live != null) {
                        Toast.makeText(live, "⚠️ Sin conexión para fondo HD · Usando paleta del tema", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    // =============================================================================================
    // 10-FOOT VISUAL THEME GALLERY DIALOG ON TV
    // =============================================================================================

    public static void showThemeGalleryDialog(final MainActivity activity) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            int screenH = activity.getResources().getDisplayMetrics().heightPixels;
            w.setLayout((int) (screenW * 0.90f), (int) (screenH * 0.86f));
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.74f);
        }

        // Per-dialog RGB_565 thumbnail cache (~240x135 ≈ 64 KB each, capped at ~6 MB)
        final LruCache<String, Bitmap> thumbCache = new LruCache<String, Bitmap>(6 * 1024) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return Math.max(1, value.getByteCount() / 1024);
            }
        };
        final AtomicBoolean dialogDismissed = new AtomicBoolean(false);
        dialog.setOnDismissListener(d -> {
            dialogDismissed.set(true);
            thumbCache.evictAll();
        });

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = dp(activity, 20);
        root.setPadding(pad, pad, pad, pad);
        root.setClipChildren(false);
        root.setClipToPadding(false);

        // Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView kicker = new TextView(activity);
        kicker.setText("🎨 GALERÍA VISUAL AURA TV HOME · 37 TEMAS HD + MIS FOTOS");
        kicker.setTextColor(0xFFD0BCFF);
        kicker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        kicker.setTypeface(Typeface.DEFAULT_BOLD);
        kicker.setLetterSpacing(0.08f);
        titleBox.addView(kicker);

        TextView sub = new TextView(activity);
        sub.setText("Pulsa OK sobre cualquier tarjeta para aplicar paleta, dock, columnas y fondo HD al instante");
        sub.setTextColor(0xE6FFFFFF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        sub.setPadding(0, dp(activity, 2), 0, 0);
        titleBox.addView(sub);
        header.addView(titleBox);

        TextView btnSurprise = SmartTvFeatures.createActionPill(activity, "🎲 Sorpréndeme", v -> {
            dialog.dismiss();
            applyRandomTheme(activity);
        });
        LinearLayout.LayoutParams surpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 36));
        surpLp.rightMargin = dp(activity, 8);
        header.addView(btnSurprise, surpLp);

        TextView btnAdvanced = SmartTvFeatures.createActionPill(activity, "⚙️ Ajustes Finos", v -> {
            dialog.dismiss();
            SmartTvFeatures.showThemeAndFestivalDialog(activity);
        });
        LinearLayout.LayoutParams advLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 36));
        advLp.rightMargin = dp(activity, 8);
        header.addView(btnAdvanced, advLp);

        TextView btnClose = SmartTvFeatures.createActionPill(activity, "Cerrar", v -> dialog.dismiss());
        header.addView(btnClose, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 36)));
        root.addView(header);

        // Category filter pills
        HorizontalScrollView tabScroll = new HorizontalScrollView(activity);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setClipChildren(false);
        tabScroll.setClipToPadding(false);
        LinearLayout.LayoutParams tsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tsLp.topMargin = dp(activity, 10);
        tsLp.bottomMargin = dp(activity, 10);
        tabScroll.setLayoutParams(tsLp);

        LinearLayout tabRow = new LinearLayout(activity);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setClipChildren(false);
        tabRow.setClipToPadding(false);
        tabRow.setPadding(dp(activity, 2), dp(activity, 3), dp(activity, 2), dp(activity, 3));

        final LinearLayout gridContainer = new LinearLayout(activity);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        gridContainer.setClipChildren(false);
        gridContainer.setClipToPadding(false);
        gridContainer.setPadding(dp(activity, 4), dp(activity, 4), dp(activity, 4), dp(activity, 12));

        final String[][] cats = {
                {"all", "✨ Todos (37)"},
                {"m3", "🎨 Material You (7)"},
                {"cleanyourtv", "🖼️ Galería HD (27)"},
                {"festival", "🎉 Festivales (3)"},
                {"photos", "📷 Mis Fotos"}
        };
        final List<TextView> tabViews = new ArrayList<>();

        final Runnable[] renderCategory = new Runnable[1];
        final String[] activeCat = {"all"};

        renderCategory[0] = () -> {
            gridContainer.removeAllViews();
            String currentActiveId = getActiveThemeId(activity);

            if ("photos".equals(activeCat[0])) {
                List<File> photos = new ArrayList<>(MaterialThemeHelper.findCustomWallpapers(activity));
                File auraCustom = new File(activity.getFilesDir(), "aura_custom_wallpaper.jpg");
                if (auraCustom.isFile()) photos.add(0, auraCustom);
                if (photos.isEmpty()) {
                    TextView empty = new TextView(activity);
                    empty.setText("📷 No hay fotos locales en Pictures/Wallpapers ni subidas desde TV Aura.\nSube una foto desde la app móvil TV Aura (pestaña Look Sheet) o copia imágenes .jpg/.png a la carpeta Pictures del televisor.");
                    empty.setTextColor(0xCCF3EDF7);
                    empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                    empty.setPadding(dp(activity, 12), dp(activity, 24), dp(activity, 12), dp(activity, 24));
                    gridContainer.addView(empty);
                    return;
                }
                LinearLayout row = null;
                for (int i = 0; i < photos.size(); i++) {
                    if (i % 3 == 0) {
                        row = new LinearLayout(activity);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setClipChildren(false);
                        row.setClipToPadding(false);
                        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        rlp.bottomMargin = dp(activity, 12);
                        gridContainer.addView(row, rlp);
                    }
                    final File f = photos.get(i);
                    boolean isAct = ("photo:" + f.getAbsolutePath()).equals(currentActiveId);
                    View card = buildPhotoCard(activity, f, isAct, thumbCache, dialogDismissed, () -> {
                        dialog.dismiss();
                        applyCustomPhoto(activity, f);
                    });
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (i % 3 != 2) clp.rightMargin = dp(activity, 12);
                    row.addView(card, clp);
                }
                int rem = photos.size() % 3;
                if (rem != 0 && row != null) {
                    for (int k = rem; k < 3; k++) {
                        View spacer = new View(activity);
                        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
                    }
                }
                return;
            }

            List<ThemeSpec> filtered = new ArrayList<>();
            for (ThemeSpec t : ALL_THEMES) {
                if ("all".equals(activeCat[0]) || activeCat[0].equals(t.category)) {
                    filtered.add(t);
                }
            }

            LinearLayout row = null;
            for (int i = 0; i < filtered.size(); i++) {
                if (i % 3 == 0) {
                    row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setClipChildren(false);
                    row.setClipToPadding(false);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = dp(activity, 12);
                    gridContainer.addView(row, rlp);
                }
                final ThemeSpec spec = filtered.get(i);
                boolean isAct = spec.id.equals(currentActiveId);
                View card = buildThemeCard(activity, spec, isAct, thumbCache, dialogDismissed, () -> {
                    dialog.dismiss();
                    applyTheme(activity, spec);
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (i % 3 != 2) clp.rightMargin = dp(activity, 12);
                row.addView(card, clp);
            }
            int rem = filtered.size() % 3;
            if (rem != 0 && row != null) {
                for (int k = rem; k < 3; k++) {
                    View spacer = new View(activity);
                    row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
        };

        for (String[] c : cats) {
            final String catKey = c[0];
            final TextView tab = SmartTvFeatures.createActionPill(activity, c[1], v -> {
                activeCat[0] = catKey;
                for (TextView tv : tabViews) tv.setSelected(tv == v);
                renderCategory[0].run();
            });
            tab.setSelected("all".equals(catKey));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 36));
            tlp.rightMargin = dp(activity, 8);
            tabRow.addView(tab, tlp);
            tabViews.add(tab);
        }
        tabScroll.addView(tabRow);
        root.addView(tabScroll);

        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipChildren(false);
        sv.setClipToPadding(false);
        sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        sv.addView(gridContainer);
        root.addView(sv);

        renderCategory[0].run();

        dialog.setContentView(root);
        dialog.show();
        if (gridContainer.getChildCount() > 0 && gridContainer.getChildAt(0) instanceof LinearLayout) {
            LinearLayout firstRow = (LinearLayout) gridContainer.getChildAt(0);
            if (firstRow.getChildCount() > 0) firstRow.getChildAt(0).requestFocus();
        }
    }

    private static View buildThemeCard(Context ctx, ThemeSpec spec, boolean isActive,
                                       LruCache<String, Bitmap> thumbCache, AtomicBoolean dismissed,
                                       Runnable onClick) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.fmtv_card_frame);
        card.setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10));
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnClickListener(v -> onClick.run());
        SmartTvFeatures.attachMicroSpring(card);

        // 16:9 Mini TV Mockup Preview (instant vector placeholder + async real HD thumbnail)
        int radiusPx = dp(ctx, 10);
        FrameLayout previewFrame = new FrameLayout(ctx);
        clipRounded(previewFrame, radiusPx);

        ImageView thumbIv = new ImageView(ctx);
        thumbIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbIv.setVisibility(View.GONE);
        previewFrame.addView(thumbIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ThemePreviewDrawable overlayDrawable = new ThemePreviewDrawable(spec, isActive, radiusPx, dp(ctx, 1));
        View overlayView = new View(ctx);
        overlayView.setBackground(overlayDrawable);
        previewFrame.addView(overlayView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        card.addView(previewFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 96)));

        // Load real HD thumbnail asynchronously if bundled or cached
        String bundledAsset = getBundledAssetPath(ctx, spec);
        File cachedImg = (bundledAsset == null) ? getCachedWallpaperFile(ctx, spec) : null;
        final String thumbKey = bundledAsset != null ? ("asset:" + bundledAsset)
                : (cachedImg != null && cachedImg.isFile() && cachedImg.length() > 1024
                ? ("file:" + cachedImg.getAbsolutePath()) : null);
        if (thumbKey != null) {
            Bitmap cachedBmp = thumbCache.get(thumbKey);
            if (cachedBmp != null && !cachedBmp.isRecycled()) {
                thumbIv.setImageBitmap(cachedBmp);
                thumbIv.setVisibility(View.VISIBLE);
                overlayDrawable.setHasThumbnail(true);
            } else {
                final Context appCtx = ctx.getApplicationContext();
                final String assetPath = bundledAsset;
                final File fileRef = cachedImg;
                THUMB_POOL.execute(() -> {
                    if (dismissed.get()) return;
                    Bitmap bmp = assetPath != null
                            ? decodeAssetThumbnail(appCtx, assetPath, 240, 135)
                            : decodeFileThumbnail(fileRef, 240, 135);
                    if (bmp == null || dismissed.get()) return;
                    thumbCache.put(thumbKey, bmp);
                    main().post(() -> {
                        if (dismissed.get()) return;
                        thumbIv.setImageBitmap(bmp);
                        thumbIv.setAlpha(0f);
                        thumbIv.setVisibility(View.VISIBLE);
                        thumbIv.animate().alpha(1f).setDuration(160).start();
                        overlayDrawable.setHasThumbnail(true);
                    });
                });
            }
        }

        TextView title = new TextView(ctx);
        title.setText((isActive ? "✓ " : "") + spec.name);
        title.setTextColor(isActive ? 0xFF80D5C8 : 0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(dp(ctx, 2), dp(ctx, 8), dp(ctx, 2), dp(ctx, 2));
        card.addView(title);

        String metaText = spec.subtitle + " · " + spec.columns + " cols"
                + (!spec.wallpaperRelPath.isEmpty() ? " · HD" : "");
        TextView meta = new TextView(ctx);
        meta.setText(metaText);
        meta.setTextColor(0xB3F3EDF7);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        meta.setPadding(dp(ctx, 2), 0, dp(ctx, 2), 0);
        card.addView(meta);

        return card;
    }

    private static View buildPhotoCard(Context ctx, File photo, boolean isActive,
                                       LruCache<String, Bitmap> thumbCache, AtomicBoolean dismissed,
                                       Runnable onClick) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.fmtv_card_frame);
        card.setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10));
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnClickListener(v -> onClick.run());
        SmartTvFeatures.attachMicroSpring(card);

        // 16:9 Photo Thumbnail Preview
        int radiusPx = dp(ctx, 10);
        FrameLayout previewFrame = new FrameLayout(ctx);
        clipRounded(previewFrame, radiusPx);

        ImageView thumbIv = new ImageView(ctx);
        thumbIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbIv.setVisibility(View.GONE);
        previewFrame.addView(thumbIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ThemeSpec photoStub = new ThemeSpec("photo", photo.getName(), "photos", "", MaterialThemeHelper.PRESET_INDIGO,
                "photo", 5, 0, true, false, "glass", 0, "", 0xFF2B2440, 0xFF100E17, 0xFFD0BCFF);
        ThemePreviewDrawable overlayDrawable = new ThemePreviewDrawable(photoStub, isActive, radiusPx, dp(ctx, 1));
        View overlayView = new View(ctx);
        overlayView.setBackground(overlayDrawable);
        previewFrame.addView(overlayView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        card.addView(previewFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 96)));

        final String thumbKey = "photo:" + photo.getAbsolutePath() + "@" + photo.lastModified();
        Bitmap cachedBmp = thumbCache.get(thumbKey);
        if (cachedBmp != null && !cachedBmp.isRecycled()) {
            thumbIv.setImageBitmap(cachedBmp);
            thumbIv.setVisibility(View.VISIBLE);
            overlayDrawable.setHasThumbnail(true);
        } else {
            THUMB_POOL.execute(() -> {
                if (dismissed.get()) return;
                Bitmap bmp = decodeFileThumbnail(photo, 240, 135);
                if (bmp == null || dismissed.get()) return;
                thumbCache.put(thumbKey, bmp);
                main().post(() -> {
                    if (dismissed.get()) return;
                    thumbIv.setImageBitmap(bmp);
                    thumbIv.setAlpha(0f);
                    thumbIv.setVisibility(View.VISIBLE);
                    thumbIv.animate().alpha(1f).setDuration(160).start();
                    overlayDrawable.setHasThumbnail(true);
                });
            });
        }

        TextView name = new TextView(ctx);
        name.setText((isActive ? "✓ " : "📷 ") + photo.getName());
        name.setTextColor(isActive ? 0xFF80D5C8 : 0xFFFFFFFF);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(dp(ctx, 2), dp(ctx, 8), dp(ctx, 2), dp(ctx, 2));
        card.addView(name);

        TextView size = new TextView(ctx);
        long kb = Math.max(1L, photo.length() / 1024L);
        size.setText(kb + " KB · Pulsa OK para aplicar");
        size.setTextColor(0xB3F3EDF7);
        size.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        size.setPadding(dp(ctx, 2), 0, dp(ctx, 2), 0);
        card.addView(size);
        return card;
    }

    private static Bitmap decodeAssetThumbnail(Context ctx, String relPath, int reqW, int reqH) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream is = ctx.getAssets().open(relPath)) {
                BitmapFactory.decodeStream(is, null, opts);
            }
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            int sample = 1;
            while (opts.outWidth / (sample * 2) >= reqW && opts.outHeight / (sample * 2) >= reqH) {
                sample *= 2;
            }
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            try (InputStream is = ctx.getAssets().open(relPath)) {
                return BitmapFactory.decodeStream(is, null, opts);
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap decodeFileThumbnail(File file, int reqW, int reqH) {
        if (file == null || !file.isFile()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), opts);
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            int sample = 1;
            while (opts.outWidth / (sample * 2) >= reqW && opts.outHeight / (sample * 2) >= reqH) {
                sample *= 2;
            }
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(file.getPath(), opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void clipRounded(View v, final float radiusPx) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        v.setClipToOutline(true);
    }

    /**
     * Crisp 16:9 TV home mockup preview drawable.
     * Renders full vector gradient placeholder before an HD thumbnail finishes decoding,
     * then switches to a translucent scrim + mini dock/clock silhouette + HD/ACTIVO badges over the photo.
     */
    private static final class ThemePreviewDrawable extends Drawable {
        private final ThemeSpec spec;
        private final boolean active;
        private final float radius;
        private final float dpPx;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final RectF badgeRf = new RectF();
        private boolean hasThumbnail;

        ThemePreviewDrawable(ThemeSpec spec, boolean active, float radius, float dpPx) {
            this.spec = spec;
            this.active = active;
            this.radius = radius;
            this.dpPx = Math.max(1f, dpPx);
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextSize(8.5f * this.dpPx);
        }

        void setHasThumbnail(boolean hasThumb) {
            if (this.hasThumbnail != hasThumb) {
                this.hasThumbnail = hasThumb;
                invalidateSelf();
            }
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            rf.set(b);

            paint.setStyle(Paint.Style.FILL);
            if (!hasThumbnail) {
                // 1. Placeholder background gradient + subtle accent glow
                paint.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom,
                        spec.bgTop, spec.bgBottom, Shader.TileMode.CLAMP));
                c.drawRoundRect(rf, radius, radius, paint);
                paint.setShader(null);

                paint.setColor((0x44 << 24) | (spec.accent & 0x00FFFFFF));
                c.drawCircle(b.right - b.width() * 0.22f, b.top + b.height() * 0.28f, b.height() * 0.34f, paint);
            } else {
                // 1b. Subtle top+bottom scrim over real HD thumbnail for crisp silhouette & badges
                paint.setShader(new LinearGradient(0, b.top, 0, b.bottom,
                        new int[]{0x55000000, 0x08000000, 0x8A000000},
                        new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
                c.drawRoundRect(rf, radius, radius, paint);
                paint.setShader(null);
            }

            // 2. Mini clock bar top-left (hidden when ✓ ACTIVO badge occupies top-left) & status pill top-right
            if (!active) {
                paint.setColor(hasThumbnail ? 0xCCFFFFFF : 0xDDFFFFFF);
                c.drawRoundRect(b.left + b.width() * 0.07f, b.top + b.height() * 0.14f,
                        b.left + b.width() * 0.26f, b.top + b.height() * 0.25f, 4f, 4f, paint);
            }
            if (spec.wallpaperRelPath.isEmpty()) {
                paint.setColor(0x66FFFFFF);
                c.drawRoundRect(b.right - b.width() * 0.24f, b.top + b.height() * 0.16f,
                        b.right - b.width() * 0.07f, b.top + b.height() * 0.23f, 6f, 6f, paint);
            }

            // 3. Mini Dock tray at bottom
            float dockL = b.left + b.width() * 0.06f;
            float dockR = b.right - b.width() * 0.06f;
            float dockT = b.bottom - b.height() * (spec.singleRow ? 0.34f : 0.40f);
            float dockB = b.bottom - b.height() * 0.10f;
            if (spec.dockGlass) {
                paint.setColor(hasThumbnail ? 0x36FFFFFF : 0x28FFFFFF);
                c.drawRoundRect(dockL, dockT, dockR, dockB, 8f, 8f, paint);
            }

            int cols = Math.max(4, Math.min(7, spec.columns));
            float gap = b.width() * 0.025f;
            float innerW = (dockR - dockL) - gap * (cols + 1);
            float tileW = innerW / cols;
            float tileT = dockT + (dockB - dockT) * 0.18f;
            float tileB = dockB - (dockB - dockT) * 0.18f;
            for (int i = 0; i < cols; i++) {
                float tl = dockL + gap + i * (tileW + gap);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(i == 0 ? ((0xCC << 24) | (spec.accent & 0x00FFFFFF)) : 0x45FFFFFF);
                c.drawRoundRect(tl, tileT, tl + tileW, tileB, 5f, 5f, paint);
                if (i == 0) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth("halo".equals(spec.glassStyle) ? 3.2f : 1.8f);
                    paint.setColor(0xFF000000 | (spec.accent & 0x00FFFFFF));
                    c.drawRoundRect(tl - 1f, tileT - 1f, tl + tileW + 1f, tileB + 1f, 5f, 5f, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }

            // 4. HD badge top-right
            if (!spec.wallpaperRelPath.isEmpty()) {
                drawBadge(c, "HD", b.right - 6f * dpPx, b.top + 6f * dpPx, true, 0xB80A0C12, 0xFFFFFFFF);
            }

            // 5. ✓ ACTIVO badge top-left & active teal border
            if (active) {
                drawBadge(c, "✓ ACTIVO", b.left + 6f * dpPx, b.top + 6f * dpPx, false, 0xE60D4A43, 0xFF80D5C8);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.6f * dpPx);
                paint.setColor(0xFF80D5C8);
                c.drawRoundRect(rf, radius, radius, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }

        private void drawBadge(Canvas c, String label, float anchorX, float topY, boolean alignRight, int bgColor, int fgColor) {
            float textW = textPaint.measureText(label);
            float padH = 5f * dpPx;
            float badgeH = 14f * dpPx;
            float badgeW = textW + padH * 2f;
            float left = alignRight ? (anchorX - badgeW) : anchorX;
            badgeRf.set(left, topY, left + badgeW, topY + badgeH);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(bgColor);
            c.drawRoundRect(badgeRf, 5f * dpPx, 5f * dpPx, paint);
            textPaint.setColor(fgColor);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = badgeRf.centerY() - (fm.ascent + fm.descent) / 2f;
            c.drawText(label, left + padH, baseline, textPaint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static int dp(Context ctx, int val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
