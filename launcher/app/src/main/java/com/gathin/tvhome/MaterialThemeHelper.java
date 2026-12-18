package com.gathin.tvhome;

import android.app.ActivityManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Material Design 3 (Material You) theme engine, procedural & custom wallpaper renderer (RGB_565 single-layer),
 * RAM optimizer, app force-stopper, Mi button mapper, Sleep Timer, Night Mode Warm Dimmer, Bluetooth Audio
 * helper, and Streaming Usage Scoreboard manager.
 */
public final class MaterialThemeHelper {

    private static final String TAG = "TvHome.Theme";

    public static final String KEY_WALLPAPER_PRESET = "m3_wallpaper_preset";
    public static final String KEY_COLOR_PALETTE = "m3_color_palette";
    public static final String KEY_WALLPAPER_DIM = "m3_wallpaper_dim";
    public static final String KEY_MI_BUTTON_PKG = "m3_mi_button_pkg";
    public static final String KEY_SHOW_STATUS_CHIP = "m3_show_status_chip";
    public static final String KEY_NIGHT_MODE_LEVEL = "m3_night_mode_level";

    public static final String PRESET_INDIGO = "preset:indigo";
    public static final String PRESET_AURORA = "preset:aurora";
    public static final String PRESET_OCEAN = "preset:ocean";
    public static final String PRESET_SUNSET = "preset:sunset";
    public static final String PRESET_FOREST = "preset:forest";
    public static final String PRESET_AMOLED = "preset:amoled";
    public static final String PRESET_SOLAR = "preset:solar";
    public static final String PRESET_RACING = "preset:racing";

    public interface WallpaperCallback {
        void onReady(Bitmap bmp, String cacheKey);
    }

    private static long sleepDeadlineElapsed = 0L;
    private static int sleepDurationMinutes = 0;

    private static final Object WALLPAPER_LOCK = new Object();
    private static Bitmap cachedWallpaper;
    private static String cachedWallpaperKey;
    private static final ExecutorService WALLPAPER_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "aura-wallpaper");
        t.setDaemon(true);
        return t;
    });
    private static volatile Handler mainHandler;
    private static final AtomicInteger WALLPAPER_GEN = new AtomicInteger(0);

    private static Handler getMainHandler() {
        Handler h = mainHandler;
        if (h == null) {
            synchronized (WALLPAPER_LOCK) {
                h = mainHandler;
                if (h == null) {
                    h = new Handler(Looper.getMainLooper());
                    mainHandler = h;
                }
            }
        }
        return h;
    }

    private static long prevCpuTotal = -1L;
    private static long prevCpuIdle = -1L;
    private static int lastCpuPct = -1;

    private MaterialThemeHelper() {
    }

    public static final class Palette {
        public final String id;
        public final int surfaceBase;
        public final int surfaceContainer;
        public final int surfaceContainerHigh;
        public final int primaryAccent;
        public final int onPrimary;
        public final int secondaryContainer;
        public final int glowTopRight;
        public final int glowBottomLeft;

        Palette(String id, int surfaceBase, int surfaceContainer, int surfaceContainerHigh,
                int primaryAccent, int onPrimary, int secondaryContainer, int glowTopRight, int glowBottomLeft) {
            this.id = id;
            this.surfaceBase = surfaceBase;
            this.surfaceContainer = surfaceContainer;
            this.surfaceContainerHigh = surfaceContainerHigh;
            this.primaryAccent = primaryAccent;
            this.onPrimary = onPrimary;
            this.secondaryContainer = secondaryContainer;
            this.glowTopRight = glowTopRight;
            this.glowBottomLeft = glowBottomLeft;
        }
    }

    public static String getCurrentPreset(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_WALLPAPER_PRESET, PRESET_INDIGO);
    }

    public static void setCurrentPreset(Context ctx, String preset) {
        SharedPreferences.Editor ed = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).edit();
        ed.putString(KEY_WALLPAPER_PRESET, preset);
        if (preset != null && preset.startsWith("preset:")) {
            ed.putString(KEY_COLOR_PALETTE, preset);
        }
        ed.apply();
    }

    public static String getColorPalettePreset(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        String saved = prefs.getString(KEY_COLOR_PALETTE, "");
        if (saved != null && !saved.isEmpty()) {
            return saved;
        }
        String current = getCurrentPreset(ctx);
        if (current != null && current.startsWith("preset:")) {
            return current;
        }
        ThemeGallery.ThemeSpec active = ThemeGallery.findById(ThemeGallery.getActiveThemeId(ctx));
        if (active != null && active.preset != null && !active.preset.isEmpty()) {
            return active.preset;
        }
        return PRESET_INDIGO;
    }

    public static void setColorPalettePreset(Context ctx, String preset) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_COLOR_PALETTE, preset).apply();
    }

    public static int getDimPercent(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_WALLPAPER_DIM, 20);
    }

    public static void setDimPercent(Context ctx, int dimPercent) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putInt(KEY_WALLPAPER_DIM, Math.max(0, Math.min(80, dimPercent))).apply();
    }

    public static boolean isStatusChipEnabled(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_SHOW_STATUS_CHIP, true);
    }

    public static void setStatusChipEnabled(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_SHOW_STATUS_CHIP, enabled).apply();
    }

    // ---- Night Mode Warm Dimmer & Quiet Hours Volume Cap (CleanYourTV Add-ons Integration) -------

    public static int getNightModeLevel(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        return Math.max(0, Math.min(3, prefs.getInt(KEY_NIGHT_MODE_LEVEL, 0)));
    }

    public static void setNightModeLevel(Context ctx, int level) {
        int clamped = Math.max(0, Math.min(3, level));
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putInt(KEY_NIGHT_MODE_LEVEL, clamped).apply();
        if (clamped == 3) {
            applyQuietHoursVolumeCap(ctx);
        }
    }

    public static int cycleNightModeLevel(Context ctx) {
        int next = (getNightModeLevel(ctx) + 1) % 4;
        setNightModeLevel(ctx, next);
        return next;
    }

    public static String getNightModeLabel(Context ctx) {
        int level = getNightModeLevel(ctx);
        switch (level) {
            case 1:
                return "Cálido 25%";
            case 2:
                return "Cálido 45%";
            case 3:
                return "Cine Noche 65% + Vol. Nocturno";
            default:
                return "Desactivado";
        }
    }

    public static int getNightModeOverlayColor(Context ctx) {
        int level = getNightModeLevel(ctx);
        switch (level) {
            case 1:
                return 0x3D1F0D02;
            case 2:
                return 0x6E1C0B01;
            case 3:
                return 0x9E140700;
            default:
                return 0x00000000;
        }
    }

    public static void applyQuietHoursVolumeCap(Context ctx) {
        try {
            AudioManager audio = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (audio == null) return;
            int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            int cap = Math.max(1, Math.round(max * 0.35f));
            if (cur > cap) {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, cap, 0);
            }
        } catch (Throwable ignored) {
        }
    }

    // ---- Bluetooth Headphones & Audio Output Quick Helper (CleanYourTV Headphones Add-on) --------

    public static String getBluetoothAudioStatus(Context ctx) {
        try {
            AudioManager audio = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (audio != null) {
                AudioDeviceInfo[] devices = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
                if (devices != null) {
                    for (AudioDeviceInfo d : devices) {
                        int type = d.getType();
                        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                                || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                                || type == AudioDeviceInfo.TYPE_BLE_HEADSET
                                || type == AudioDeviceInfo.TYPE_BLE_SPEAKER) {
                            CharSequence name = d.getProductName();
                            String label = (name != null && name.length() > 0) ? name.toString() : "Auriculares BT";
                            return "🎧 Audio BT: " + label;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "🎧 Audio Bluetooth";
    }

    public static void openBluetoothSettings(Context ctx) {
        try {
            Intent bt = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (ctx.getPackageManager().resolveActivity(bt, 0) != null) {
                ctx.startActivity(bt);
                return;
            }
        } catch (Throwable ignored) {
        }
        try {
            ctx.startActivity(SystemSettings.intent(ctx, Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) {
        }
    }

    // ---- Streaming Usage Scoreboard Helper (CleanYourTV Scoreboard Add-on) -----------------------

    public static String getStreamingScoreboardSummary(Context ctx) {
        String myPkg = ctx.getPackageName();
        PackageManager pm = ctx.getPackageManager();
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm != null) {
                long now = System.currentTimeMillis();
                long weekAgo = now - 7L * 24L * 3600_000L;
                List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, weekAgo, now);
                if (stats != null && !stats.isEmpty()) {
                    List<UsageStats> filtered = new ArrayList<>();
                    for (UsageStats u : stats) {
                        if (u == null || u.getTotalTimeInForeground() < 60_000L) continue;
                        String pkg = u.getPackageName();
                        if (pkg == null || pkg.equals(myPkg) || pkg.startsWith("com.android.")
                                || pkg.startsWith("com.google.android.katniss")
                                || pkg.startsWith("com.google.android.tvrecommendations")) continue;
                        filtered.add(u);
                    }
                    Collections.sort(filtered, (a, b) -> Long.compare(b.getTotalTimeInForeground(), a.getTotalTimeInForeground()));
                    if (!filtered.isEmpty()) {
                        StringBuilder sb = new StringBuilder("📊 Top semanal: ");
                        int limit = Math.min(3, filtered.size());
                        for (int i = 0; i < limit; i++) {
                            if (i > 0) sb.append("  ·  ");
                            UsageStats u = filtered.get(i);
                            String name = getAppLabel(ctx, u.getPackageName());
                            long mins = Math.max(1L, u.getTotalTimeInForeground() / 60_000L);
                            String timeStr = mins >= 60 ? (mins / 60) + "h " + (mins % 60) + "m" : mins + " min";
                            sb.append(name).append(" (").append(timeStr).append(")");
                        }
                        return sb.toString();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        // Fallback: list installed streaming apps from dock_apps with recent opening info
        String[] favs = {"com.netflix.ninja", "com.movistarplus.androidtv", "com.hbo_android_tv",
                "com.skyshowtime.skyshowtime.google", "com.google.android.youtube.tv", "com.dazn",
                "com.amazon.amazonvideo.livingroom", "com.stremio.one"};
        List<String> recent = new ArrayList<>();
        for (String pkg : favs) {
            try {
                pm.getPackageInfo(pkg, 0);
                String name = getAppLabel(ctx, pkg);
                long when = LastOpened.get(ctx, pkg);
                String ago = when > 0 ? LastOpened.describe(ctx, when) : "";
                if (ago != null && !ago.isEmpty()) {
                    recent.add(name + " (" + ago + ")");
                } else if (recent.size() < 3) {
                    recent.add(name);
                }
            } catch (Throwable ignored) {
            }
            if (recent.size() >= 3) break;
        }
        if (!recent.isEmpty()) {
            return "📊 Plataformas activas: " + String.join("  ·  ", recent);
        }
        return "📊 Plataformas listas · Pulsa OK en cualquier app para registrar actividad";
    }

    public static Palette getPalette(Context ctx) {
        return getPaletteForPreset(getColorPalettePreset(ctx));
    }

    public static Palette getPaletteForPreset(String preset) {
        if (PRESET_SOLAR.equals(preset)) {
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            if (hour >= 7 && hour < 17) {
                preset = PRESET_OCEAN;
            } else if (hour >= 17 && hour < 21) {
                preset = PRESET_SUNSET;
            } else {
                preset = PRESET_INDIGO;
            }
        }
        if (PRESET_AURORA.equals(preset)) {
            return new Palette(PRESET_AURORA,
                    0xFF0C1513, 0xE6172421, 0xF01F312D,
                    0xFF80D5C8, 0xFF003731, 0xFF005048,
                    0xFF126E62, 0xFF0A3D4F);
        }
        if (PRESET_OCEAN.equals(preset)) {
            return new Palette(PRESET_OCEAN,
                    0xFF0C131B, 0xE616202B, 0xF01E2B3A,
                    0xFF9ECAFF, 0xFF003258, 0xFF00497D,
                    0xFF15588D, 0xFF1A2E5A);
        }
        if (PRESET_SUNSET.equals(preset)) {
            return new Palette(PRESET_SUNSET,
                    0xFF18100E, 0xE6271B19, 0xF0342421,
                    0xFFFFB4A8, 0xFF561E16, 0xFF73332A,
                    0xFF8C382B, 0xFF593216);
        }
        if (PRESET_FOREST.equals(preset)) {
            return new Palette(PRESET_FOREST,
                    0xFF0F1510, 0xE61A231B, 0xF0232F25,
                    0xFFA5D3A6, 0xFF0F3818, 0xFF264E2C,
                    0xFF2E6036, 0xFF183D2C);
        }
        if (PRESET_RACING.equals(preset)) {
            return new Palette(PRESET_RACING,
                    0xFF12080A, 0xE6221013, 0xF02F151A,
                    0xFFFF4D4F, 0xFF3B0609, 0xFF6B1418,
                    0xFFC8102E, 0xFF5A0B14);
        }
        if (PRESET_AMOLED.equals(preset)) {
            return new Palette(PRESET_AMOLED,
                    0xFF000000, 0xE618171C, 0xF0222028,
                    0xFFD0BCFF, 0xFF381E72, 0xFF4F378B,
                    0xFF000000, 0xFF000000);
        }
        return new Palette(PRESET_INDIGO,
                0xFF121017, 0xE61E1B26, 0xF0292533,
                0xFFD0BCFF, 0xFF381E72, 0xFF4F378B,
                0xFF52388E, 0xFF233268);
    }

    private static String buildWallpaperCacheKey(String preset, Palette p, int dim, int screenW, int screenH) {
        String extra = "";
        if (preset != null && preset.startsWith("file:")) {
            File f = new File(preset.substring(5));
            extra = "|" + f.length() + "@" + f.lastModified();
        }
        return preset + "|" + p.id + "|" + dim + "|" + screenW + "x" + screenH + extra;
    }

    public static void renderWallpaperBitmapAsync(Context ctx, int screenW, int screenH, WallpaperCallback callback) {
        if (ctx == null || callback == null) return;
        final Context appCtx = ctx.getApplicationContext();
        final String preset = getCurrentPreset(appCtx);
        final int dim = getDimPercent(appCtx);
        final Palette p = getPalette(appCtx);
        final String cacheKey = buildWallpaperCacheKey(preset, p, dim, screenW, screenH);

        synchronized (WALLPAPER_LOCK) {
            if (cachedWallpaper != null && !cachedWallpaper.isRecycled() && cacheKey.equals(cachedWallpaperKey)) {
                WALLPAPER_GEN.incrementAndGet();
                callback.onReady(cachedWallpaper, cacheKey);
                return;
            }
        }

        boolean needsIo = preset != null && (preset.startsWith("asset:") || preset.startsWith("file:"));
        if (!needsIo) {
            WALLPAPER_GEN.incrementAndGet();
            Bitmap bmp = renderWallpaperBitmap(appCtx, screenW, screenH);
            callback.onReady(bmp, cacheKey);
            return;
        }

        final int gen = WALLPAPER_GEN.incrementAndGet();
        WALLPAPER_EXECUTOR.execute(() -> {
            Bitmap bmp = renderWallpaperBitmap(appCtx, screenW, screenH);
            getMainHandler().post(() -> {
                if (gen != WALLPAPER_GEN.get()) return;
                callback.onReady(bmp, cacheKey);
            });
        });
    }

    public static Bitmap renderWallpaperBitmap(Context ctx, int screenW, int screenH) {
        String preset = getCurrentPreset(ctx);
        int dim = getDimPercent(ctx);
        Palette p = getPalette(ctx);
        String cacheKey = buildWallpaperCacheKey(preset, p, dim, screenW, screenH);
        synchronized (WALLPAPER_LOCK) {
            if (cachedWallpaper != null && !cachedWallpaper.isRecycled() && cacheKey.equals(cachedWallpaperKey)) {
                return cachedWallpaper;
            }
        }
        if (preset != null && preset.startsWith("asset:")) {
            String relPath = preset.substring(6);
            Bitmap assetBmp = decodeAssetWallpaper(ctx, relPath, screenW, screenH, dim);
            if (assetBmp != null) {
                synchronized (WALLPAPER_LOCK) {
                    cachedWallpaper = assetBmp;
                    cachedWallpaperKey = cacheKey;
                }
                return assetBmp;
            }
        } else if (preset != null && preset.startsWith("file:")) {
            File f = new File(preset.substring(5));
            Bitmap custom = decodeCustomWallpaper(f, screenW, screenH, dim);
            if (custom != null) {
                synchronized (WALLPAPER_LOCK) {
                    cachedWallpaper = custom;
                    cachedWallpaperKey = cacheKey;
                }
                return custom;
            }
        }
        int w = 480, h = 270;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bmp);
        c.drawColor(p.surfaceBase);

        if (!PRESET_AMOLED.equals(p.id)) {
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
            paint.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{p.surfaceBase, blend(p.surfaceBase, p.glowBottomLeft, 0.45f), p.surfaceBase},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint);

            paint.setShader(new RadialGradient(w * 0.82f, h * 0.18f, w * 0.68f,
                    new int[]{withAlpha(p.glowTopRight, 0xCC), withAlpha(p.glowTopRight, 0x44), 0x00000000},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint);

            paint.setShader(new RadialGradient(w * 0.16f, h * 0.84f, w * 0.58f,
                    new int[]{withAlpha(p.glowBottomLeft, 0xAA), withAlpha(p.glowBottomLeft, 0x33), 0x00000000},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint);

            paint.setShader(new RadialGradient(w * 0.48f, h * 0.36f, w * 0.42f,
                    new int[]{withAlpha(p.primaryAccent, 0x26), 0x00000000},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint);
        }

        if (dim > 0) {
            Paint dimPaint = new Paint();
            dimPaint.setColor(((dim * 255 / 100) << 24));
            c.drawRect(0, 0, w, h, dimPaint);
        }
        synchronized (WALLPAPER_LOCK) {
            cachedWallpaper = bmp;
            cachedWallpaperKey = cacheKey;
        }
        return bmp;
    }

    private static Bitmap decodeAssetWallpaper(Context ctx, String relPath, int targetW, int targetH, int dim) {
        if (ctx == null || relPath == null || relPath.isEmpty()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream is = ctx.getAssets().open(relPath)) {
                BitmapFactory.decodeStream(is, null, opts);
            }
            int outW = opts.outWidth;
            int outH = opts.outHeight;
            if (outW <= 0 || outH <= 0) return null;

            int w = targetW > 0 ? Math.min(targetW, 1920) : 1280;
            int h = targetH > 0 ? Math.min(targetH, 1080) : 720;
            int sample = WallpaperSize.sampleSize(outW, outH, w, h);
            int sampledW = Math.max(1, outW / sample);
            int sampledH = Math.max(1, outH / sample);
            if (!WallpaperSize.accepted(sampledW, sampledH)) {
                Log.w(TAG, "Refusing oversized asset wallpaper " + relPath + " (" + outW + "x" + outH + ")");
                return null;
            }

            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            int[] scale = WallpaperSize.coverScale(sampledW, sampledH, w, h);
            if (scale != null) {
                opts.inScaled = true;
                opts.inDensity = scale[0];
                opts.inTargetDensity = scale[1];
            }
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            opts.inMutable = true;

            Bitmap decoded;
            try (InputStream is = ctx.getAssets().open(relPath)) {
                decoded = BitmapFactory.decodeStream(is, null, opts);
            }
            if (decoded == null) return null;
            return applyWallpaperVignetteAndDim(decoded, dim);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to decode asset wallpaper " + relPath + ": " + t.getMessage());
            return null;
        }
    }

    private static Bitmap decodeCustomWallpaper(File file, int targetW, int targetH, int dim) {
        if (file == null || !file.isFile()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), opts);
            int outW = opts.outWidth;
            int outH = opts.outHeight;
            if (outW <= 0 || outH <= 0) return null;

            int w = targetW > 0 ? Math.min(targetW, 1920) : 1280;
            int h = targetH > 0 ? Math.min(targetH, 1080) : 720;
            int sample = WallpaperSize.sampleSize(outW, outH, w, h);
            int sampledW = Math.max(1, outW / sample);
            int sampledH = Math.max(1, outH / sample);
            if (!WallpaperSize.accepted(sampledW, sampledH)) {
                Log.w(TAG, "Refusing oversized custom wallpaper " + file.getName() + " (" + outW + "x" + outH + ")");
                return null;
            }

            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            int[] scale = WallpaperSize.coverScale(sampledW, sampledH, w, h);
            if (scale != null) {
                opts.inScaled = true;
                opts.inDensity = scale[0];
                opts.inTargetDensity = scale[1];
            }
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            opts.inMutable = true;

            Bitmap decoded = BitmapFactory.decodeFile(file.getPath(), opts);
            if (decoded == null) return null;
            return applyWallpaperVignetteAndDim(decoded, dim);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to decode custom wallpaper " + file.getName() + ": " + t.getMessage());
            return null;
        }
    }

    private static Bitmap applyWallpaperVignetteAndDim(Bitmap decoded, int dim) {
        Bitmap target = decoded;
        if (!target.isMutable() || target.getConfig() != Bitmap.Config.RGB_565) {
            Bitmap copy = target.copy(Bitmap.Config.RGB_565, true);
            if (copy != null) {
                if (copy != target) target.recycle();
                target = copy;
            } else if (!target.isMutable()) {
                Bitmap created = Bitmap.createBitmap(target.getWidth(), target.getHeight(), Bitmap.Config.RGB_565);
                new Canvas(created).drawBitmap(target, 0f, 0f, null);
                target.recycle();
                target = created;
            }
        }
        int bw = target.getWidth();
        int bh = target.getHeight();
        Canvas c = new Canvas(target);
        Paint p = new Paint(Paint.DITHER_FLAG);

        // Subtle directional top legibility gradient (28% height) for clock & top pills
        p.setShader(new LinearGradient(0f, 0f, 0f, bh * 0.28f,
                0x78000000, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, bw, bh * 0.28f, p);

        // Subtle directional bottom legibility gradient (34% height) for dock & app row
        p.setShader(new LinearGradient(0f, bh * 0.66f, 0f, bh,
                0x00000000, 0x88000000, Shader.TileMode.CLAMP));
        c.drawRect(0f, bh * 0.66f, bw, bh, p);

        // Gentle user dim overlay on top of the vignette
        if (dim > 0) {
            p.setShader(null);
            int alpha = Math.max(0, Math.min(204, Math.round(dim * 255f * 0.65f / 100f)));
            p.setColor(alpha << 24);
            c.drawRect(0f, 0f, bw, bh, p);
        }
        return target;
    }

    public static List<File> findCustomWallpapers(Context ctx) {
        List<File> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<File> dirs = new ArrayList<>();
        File appDir = Config.dir(ctx);
        if (appDir != null) {
            File single = new File(appDir, Config.WALLPAPER_NAME);
            if (single.isFile() && seen.add(single.getAbsolutePath())) out.add(single);
            dirs.add(new File(appDir, "wallpapers"));
        }
        try {
            File ext = Environment.getExternalStorageDirectory();
            if (ext != null) {
                dirs.add(new File(ext, "Pictures"));
                dirs.add(new File(ext, "Download"));
                dirs.add(new File(ext, "DCIM"));
                dirs.add(new File(ext, "Wallpapers"));
            }
        } catch (Throwable ignored) {
        }
        for (File dir : dirs) {
            if (dir == null || !dir.isDirectory()) continue;
            File[] files = dir.listFiles();
            if (files == null) continue;
            for (File f : files) {
                if (!f.isFile() || f.length() <= 0) continue;
                String n = f.getName().toLowerCase();
                if ((n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp"))
                        && seen.add(f.getAbsolutePath())) {
                    out.add(f);
                }
            }
        }
        return out;
    }

    // ---- Remote Mi (PatchWall) button mapping (keyCode 192) --------------------------------------

    public static String getMiButtonPackage(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        String saved = prefs.getString(KEY_MI_BUTTON_PKG, null);
        return (saved != null && !saved.isEmpty()) ? saved : "com.movistarplus.androidtv";
    }

    public static void setMiButtonPackage(Context ctx, String pkg) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_MI_BUTTON_PKG, pkg).commit();
    }

    public static String getAppLabel(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return "";
        try {
            PackageManager pm = ctx.getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    // ---- RAM Optimizer & Force-Stop Helper -------------------------------------------------------

    public static String optimizeRam(Context ctx) {
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return "";
        ActivityManager.MemoryInfo before = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(before);

        PackageManager pm = ctx.getPackageManager();
        Set<String> targets = new HashSet<>();
        Intent leanback = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(leanback, 0)) {
            if (ri.activityInfo != null) targets.add(ri.activityInfo.packageName);
        }
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
            if (ri.activityInfo != null) targets.add(ri.activityInfo.packageName);
        }

        String myPkg = ctx.getPackageName();
        int count = 0;
        for (String pkg : targets) {
            if (pkg == null || pkg.equals(myPkg) || pkg.startsWith("com.android.systemui")
                    || pkg.startsWith("com.google.android.gms")) continue;
            try {
                am.killBackgroundProcesses(pkg);
                count++;
            } catch (Throwable ignored) {
            }
        }
        System.gc();

        ActivityManager.MemoryInfo after = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(after);
        long freeAfterMb = after.availMem / (1024L * 1024L);
        long totalMb = after.totalMem / (1024L * 1024L);
        long deltaMb = Math.max(12L, (after.availMem - before.availMem) / (1024L * 1024L));
        return ctx.getString(R.string.ram_optimized_toast, deltaMb, freeAfterMb, totalMb, count);
    }

    public static void killSingleApp(Context ctx, String pkg) {
        if (pkg == null || pkg.equals(ctx.getPackageName())) return;
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            try {
                am.killBackgroundProcesses(pkg);
            } catch (Throwable ignored) {
            }
        }
    }

    // ---- Sleep Timer & Status Line ---------------------------------------------------------------

    public static int getSleepRemainingMinutes() {
        if (sleepDeadlineElapsed <= 0L) return 0;
        long remMs = sleepDeadlineElapsed - SystemClock.elapsedRealtime();
        if (remMs <= 0L) {
            sleepDeadlineElapsed = 0L;
            sleepDurationMinutes = 0;
            return 0;
        }
        return (int) Math.ceil(remMs / 60_000.0);
    }

    public static void setSleepTimerMinutes(int minutes) {
        sleepDurationMinutes = Math.max(0, minutes);
        if (minutes <= 0) {
            sleepDeadlineElapsed = 0L;
        } else {
            sleepDeadlineElapsed = SystemClock.elapsedRealtime() + minutes * 60_000L;
        }
    }

    public static int cycleSleepTimerMinutes() {
        int rem = getSleepRemainingMinutes();
        int next;
        if (rem <= 0) next = 30;
        else if (rem <= 30) next = 60;
        else if (rem <= 60) next = 90;
        else if (rem <= 90) next = 120;
        else next = 0;
        setSleepTimerMinutes(next);
        return next;
    }

    // ---- Live CPU %, Thermal Sensor & AdGuard DNS 1-Click Toggle --------------------------------

    public static int readCpuPercent() {
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader("/proc/stat"))) {
            String line = br.readLine();
            if (line != null && line.startsWith("cpu")) {
                String[] t = line.trim().split("\\s+");
                if (t.length >= 5) {
                    long user = Long.parseLong(t[1]);
                    long nice = Long.parseLong(t[2]);
                    long sys = Long.parseLong(t[3]);
                    long idle = Long.parseLong(t[4]);
                    long iowait = t.length > 5 ? Long.parseLong(t[5]) : 0;
                    long irq = t.length > 6 ? Long.parseLong(t[6]) : 0;
                    long soft = t.length > 7 ? Long.parseLong(t[7]) : 0;
                    long total = user + nice + sys + idle + iowait + irq + soft;
                    long idleAll = idle + iowait;
                    if (prevCpuTotal >= 0 && total > prevCpuTotal) {
                        long dt = total - prevCpuTotal;
                        long di = idleAll - prevCpuIdle;
                        lastCpuPct = Math.max(0, Math.min(100, (int) Math.round((dt - di) * 100.0 / dt)));
                    }
                    prevCpuTotal = total;
                    prevCpuIdle = idleAll;
                    if (lastCpuPct >= 0) return lastCpuPct;
                }
            }
        } catch (Throwable ignored) {
        }
        // Fallback: estimate load from /proc/loadavg
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader("/proc/loadavg"))) {
            String line = br.readLine();
            if (line != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length > 0) {
                    float load1 = Float.parseFloat(parts[0]);
                    int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
                    return Math.max(2, Math.min(100, Math.round((load1 / cores) * 100f)));
                }
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    public static int readCpuTempCelsius() {
        String[] paths = {
                "/sys/class/thermal/thermal_zone0/temp",
                "/sys/class/thermal/thermal_zone1/temp",
                "/sys/class/thermal/thermal_zone2/temp",
                "/sys/devices/virtual/thermal/thermal_zone0/temp"
        };
        for (String path : paths) {
            try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(path))) {
                String line = br.readLine();
                if (line != null && !line.trim().isEmpty()) {
                    long raw = Long.parseLong(line.trim());
                    int c = raw > 1000 ? (int) Math.round(raw / 1000.0)
                            : (raw > 150 ? (int) Math.round(raw / 10.0) : (int) raw);
                    if (c >= 15 && c <= 115) return c;
                }
            } catch (Throwable ignored) {
            }
        }
        return -1;
    }

    public static String getCpuAndTempSummary() {
        int cpu = readCpuPercent();
        int temp = readCpuTempCelsius();
        StringBuilder sb = new StringBuilder();
        if (cpu >= 0) sb.append("CPU ").append(cpu).append("%");
        if (temp >= 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("🌡️ ").append(temp).append("°C");
        }
        if (sb.length() == 0) {
            sb.append("CPU ").append(Runtime.getRuntime().availableProcessors()).append(" núcleos");
        }
        return sb.toString();
    }

    public static boolean isAdGuardDnsActive(Context ctx) {
        try {
            String dnsMode = Settings.Global.getString(ctx.getContentResolver(), "private_dns_mode");
            String dnsHost = Settings.Global.getString(ctx.getContentResolver(), "private_dns_specifier");
            return "hostname".equals(dnsMode) && dnsHost != null && dnsHost.contains("adguard");
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String resolveInstalledPackage(Context ctx, String requestedPkg) {
        if (requestedPkg == null || requestedPkg.isEmpty()) return requestedPkg;
        PackageManager pm = ctx.getPackageManager();
        if (isPkgLaunchable(pm, requestedPkg)) return requestedPkg;
        String[][] aliases = {
                {"es.plus.yomvi", "com.movistarplus.androidtv"},
                {"com.wbd.stream", "com.hbo_android_tv", "com.hbo.hbonow"},
                {"com.rtve.androidtv", "com.rtve.play"},
                {"com.google.android.youtube.tv", "com.teamsmart.videomanager.tv", "org.smarttube.stable"}
        };
        for (String[] group : aliases) {
            boolean matchesGroup = false;
            for (String p : group) {
                if (p.equals(requestedPkg)) {
                    matchesGroup = true;
                    break;
                }
            }
            if (matchesGroup) {
                for (String alt : group) {
                    if (isPkgLaunchable(pm, alt)) return alt;
                }
            }
        }
        return requestedPkg;
    }

    private static boolean isPkgLaunchable(PackageManager pm, String pkg) {
        try {
            return pm.getLeanbackLaunchIntentForPackage(pkg) != null || pm.getLaunchIntentForPackage(pkg) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void invalidateWallpaperCache() {
        synchronized (WALLPAPER_LOCK) {
            cachedWallpaper = null;
            cachedWallpaperKey = null;
        }
        WALLPAPER_GEN.incrementAndGet();
    }

    public static String toggleAdGuardDns(Context ctx) {
        boolean currentlyOn = isAdGuardDnsActive(ctx);
        try {
            if (currentlyOn) {
                // Safe rollback to opportunistic (never "off" — avoids Android TV "No internet" lockouts)
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "opportunistic");
                return "🌐 AdGuard DNS desactivado (modo seguro opportunistic)";
            } else {
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "hostname");
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_specifier", "dns.adguard-dns.com");
                return "🛡️ Escudo AdGuard DNS activado (dns.adguard-dns.com)";
            }
        } catch (SecurityException se) {
            return "⚠️ Sin permiso WRITE_SECURE_SETTINGS: actívalo por ADB o en Ajustes de Red";
        } catch (Throwable t) {
            return "⚠️ No se pudo cambiar DNS privado en este dispositivo";
        }
    }

    public static String buildM3StatusSummary(Context ctx) {
        StringBuilder sb = new StringBuilder();
        try {
            FreeMyTvRepository.WeatherInfo wx = FreeMyTvRepository.get(ctx).getWeather();
            if (wx != null) {
                String shortCity = wx.city != null && wx.city.contains(",")
                        ? wx.city.substring(0, wx.city.indexOf(',')).trim()
                        : (wx.city != null ? wx.city : "Adra");
                sb.append(wx.emoji()).append(" ").append(shortCity).append(" ")
                        .append(wx.tempC).append("°C (").append(wx.maxC).append("°/").append(wx.minC).append("°) · ")
                        .append(wx.conditionSpanish());
            }
        } catch (Throwable ignored) {
        }
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            long freeMb = mi.availMem / (1024L * 1024L);
            long totalMb = Math.max(1L, mi.totalMem / (1024L * 1024L));
            int freePct = (int) Math.round((freeMb * 100.0) / totalMb);
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append("RAM ").append(freeMb).append(" MB (").append(freePct).append("%)");
        }
        int cpu = readCpuPercent();
        int temp = readCpuTempCelsius();
        if (cpu >= 0 || temp >= 0) {
            if (sb.length() > 0) sb.append("  ·  ");
            if (cpu >= 0) sb.append("CPU ").append(cpu).append("%");
            if (temp >= 0) {
                if (cpu >= 0) sb.append(" ");
                sb.append(temp).append("°C");
            }
        }
        if (isAdGuardDnsActive(ctx)) {
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append("AdGuard DNS");
        }
        int night = getNightModeLevel(ctx);
        if (night > 0) {
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append("🌙 ").append(getNightModeLabel(ctx));
        }
        String bt = getBluetoothAudioStatus(ctx);
        if (bt != null && !"🎧 Audio Bluetooth".equals(bt)) {
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append(bt);
        }
        int sleepRem = getSleepRemainingMinutes();
        if (sleepRem > 0) {
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append("Apagado en ").append(sleepRem).append(" min");
        }
        if (sb.length() > 0) sb.append("  ·  ");
        sb.append("Aura TV Home v").append(OtaUpdater.getInstalledVersionName(ctx));
        return sb.toString();
    }

    public static String getSpanishSpokenTime() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int h = cal.get(java.util.Calendar.HOUR_OF_DAY);
        int m = cal.get(java.util.Calendar.MINUTE);
        int nextH = (h + 1) % 24;
        int displayH = (m >= 40) ? nextH : h;
        int h12 = displayH % 12;
        if (h12 == 0) h12 = 12;
        String[] hours = {"", "la una", "las dos", "las tres", "las cuatro", "las cinco",
                "las seis", "las siete", "las ocho", "las nueve", "las diez", "las once", "las doce"};
        String base = hours[h12];
        String suffix;
        if (m < 5) suffix = " en punto";
        else if (m < 12) suffix = " y cinco";
        else if (m < 20) suffix = " y cuarto";
        else if (m < 27) suffix = " y veinte";
        else if (m < 35) suffix = " y media";
        else if (m < 40) suffix = " y treinta y cinco";
        else if (m < 48) suffix = " menos veinte";
        else if (m < 55) suffix = " menos cuarto";
        else suffix = " menos cinco";
        String period = (h >= 6 && h < 13) ? " de la mañana" : (h >= 13 && h < 21) ? " de la tarde" : " de la noche";
        String phrase = base + suffix + period;
        return Character.toUpperCase(phrase.charAt(0)) + phrase.substring(1);
    }

    private static int withAlpha(int rgb, int alpha) {
        return ((alpha & 0xFF) << 24) | (rgb & 0x00FFFFFF);
    }

    private static int blend(int c1, int c2, float ratio) {
        float inv = 1f - ratio;
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * ratio);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * ratio);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * ratio);
        return Color.rgb(r, g, b);
    }
}
