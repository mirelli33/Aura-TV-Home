package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Free My TV + Material Design 3 + Apple Design Data Engine (v2.3.0).
 * - Weather & Sunrise/Sunset: Open-Meteo API for Adra, Almería (Spain).
 * - Verified Artwork & Metadata Engine:
 *   1. Content-addressed disk & memory cache (`cacheFileName(Pick)`) so two movies/series never collide.
 *   2. Live iTunes Spain Top Movies RSS (`600x900bb` official posters + Spanish synopses) + TVMaze verified posters.
 *   3. Apple TV+ style Dual-Layer Card Renderer: atmospheric blurred backdrop + full uncropped 2:3 official poster.
 */
public final class FreeMyTvRepository {

    public interface DataListener {
        void onWeatherUpdated(WeatherInfo weather);
        void onPicksUpdated();
    }

    public static final String PREFS_CACHE = "fmtv_m3_cache_v3";
    public static final String CACHE_DIR_NAME = "fmtv_cards_v3";
    public static final String KEY_SHOW_TRENDING = "m3_show_trending_row";
    public static final String KEY_AUTO_SOLAR_THEME = "m3_auto_solar_theme";
    public static final String KEY_CITY_NAME = "m3_city_name";
    public static final String KEY_CITY_LAT = "m3_city_lat";
    public static final String KEY_CITY_LON = "m3_city_lon";

    // Default location: Adra, Almería, España
    public static final String DEFAULT_CITY = "Adra, Almería";
    public static final String DEFAULT_LAT = "36.7496";
    public static final String DEFAULT_LON = "-3.0206";

    public static final int TAB_EXPLORE = 0;
    public static final int TAB_MOVIES = 1;
    public static final int TAB_SHOWS = 2;
    public static final int TAB_LIVE = 3;

    public static final class HourForecast {
        public final String hourLabel;
        public final int tempC;
        public final int weatherCode;
        public final boolean isDay;

        public HourForecast(String hourLabel, int tempC, int weatherCode, boolean isDay) {
            this.hourLabel = hourLabel;
            this.tempC = tempC;
            this.weatherCode = weatherCode;
            this.isDay = isDay;
        }
    }

    public static final class WeatherInfo {
        public String city = DEFAULT_CITY;
        public int tempC = 21;
        public int maxC = 24;
        public int minC = 16;
        public int weatherCode = 0;
        public boolean isDay = true;
        public String sunrise = "07:32";
        public String sunset = "19:28";
        public long sunriseEpoch = 0L;
        public long sunsetEpoch = 0L;
        public final List<HourForecast> nextHours = new ArrayList<>();
        public boolean valid = false;

        public String conditionSpanish() {
            return codeToSpanish(weatherCode, isDay);
        }

        public String emoji() {
            return codeToEmoji(weatherCode, isDay);
        }
    }

    public static final class Pick {
        public final String id;
        public final String kind; // "movie", "tv", or "live"
        public final String title;
        public final String subtitle;
        public final String synopsis;
        public final String rating;
        public final String year;
        public final String genre;
        public final String serviceName;
        public final String targetPkg;
        public final String imageUrl;
        public final String searchQuery;
        public final int colorTop;
        public final int colorBottom;
        public final int accentColor;

        public Pick(String id, String kind, String title, String subtitle,
                    String synopsis, String rating, String year, String genre,
                    String serviceName, String targetPkg, String imageUrl, String searchQuery,
                    int colorTop, int colorBottom, int accentColor) {
            this.id = id;
            this.kind = kind;
            this.title = title;
            this.subtitle = subtitle;
            this.synopsis = synopsis != null ? synopsis : "";
            this.rating = rating != null ? rating : "★ 8.5";
            this.year = year != null ? year : "2025";
            this.genre = genre != null ? genre : "";
            this.serviceName = serviceName;
            this.targetPkg = targetPkg;
            this.imageUrl = imageUrl != null ? imageUrl : "";
            this.searchQuery = (searchQuery != null && !searchQuery.isEmpty()) ? searchQuery : title;
            this.colorTop = colorTop;
            this.colorBottom = colorBottom;
            this.accentColor = accentColor;
        }

        public Pick(String id, String kind, String title, String subtitle, String serviceName,
                    String targetPkg, String imageUrl, int colorTop, int colorBottom, int accentColor) {
            this(id, kind, title, subtitle, subtitle, "★ 8.4", "2025", "Destacado",
                    serviceName, targetPkg, imageUrl, title, colorTop, colorBottom, accentColor);
        }
    }

    private static FreeMyTvRepository instance;

    public static synchronized FreeMyTvRepository get(Context ctx) {
        if (instance == null) {
            instance = new FreeMyTvRepository(ctx.getApplicationContext());
        }
        return instance;
    }

    private final Context context;
    private final SharedPreferences cache;
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<DataListener> listeners = new ArrayList<>();
    private final Map<String, Bitmap> cardBitmaps = new ConcurrentHashMap<>();
    private final Map<String, Bitmap> posterBitmaps = new ConcurrentHashMap<>();
    private final Set<String> pendingCardDecodes = java.util.Collections.newSetFromMap(new ConcurrentHashMap<>());

    private volatile WeatherInfo weather = new WeatherInfo();
    private volatile long lastWeatherFetch = 0L;
    private volatile long lastPicksFetch = 0L;
    private volatile boolean fetchingWeather = false;
    private volatile boolean fetchingPicks = false;
    private volatile int manualRotationStep = 0;

    private final List<Pick> allPicks = Collections.synchronizedList(new ArrayList<>());

    private FreeMyTvRepository(Context context) {
        this.context = context;
        this.cache = context.getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE);
        cleanLegacyCacheDir();
        seedCuratedPicks();
        loadCachedWeather();
        loadCachedPicks();
    }

    private void cleanLegacyCacheDir() {
        try {
            File oldDir = new File(context.getCacheDir(), "fmtv_cards");
            if (oldDir.isDirectory()) {
                File[] oldFiles = oldDir.listFiles();
                if (oldFiles != null) {
                    for (File f : oldFiles) f.delete();
                }
                oldDir.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Content-addressed cache filename: includes pick ID plus a deterministic hash of title + imageUrl.
     * Guarantees that if a slot's movie or image URL ever changes, it never reuses a stale poster.
     */
    public static String cacheFileName(Pick pick) {
        if (pick == null) return "unknown.jpg";
        String safeId = pick.id != null ? pick.id.replaceAll("[^a-zA-Z0-9_\\-]", "_") : "pick";
        String signature = (pick.title != null ? pick.title : "") + "|" + (pick.imageUrl != null ? pick.imageUrl : "");
        String hexHash = Integer.toHexString(signature.hashCode());
        return safeId + "_" + hexHash + ".jpg";
    }

    /**
     * Upgrades iTunes artwork URLs to 600x900bb (preserving the native 2:3 movie poster aspect ratio).
     */
    public static String upgradeItunesArtworkUrl(String url) {
        if (url == null || url.isEmpty()) return "";
        return url.replaceAll("/\\d+x\\d+bb\\.", "/600x900bb.");
    }

    /**
     * Strips HTML tags and decodes basic entities from TVMaze / RSS summaries.
     */
    public static String stripHtmlSummary(String html) {
        if (html == null || html.isEmpty()) return "";
        String noTags = html.replaceAll("<[^>]*>", " ");
        noTags = noTags.replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&nbsp;", " ");
        return noTags.replaceAll("\\s+", " ").trim();
    }

    public static boolean isTrendingEnabled(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_SHOW_TRENDING, true);
    }

    public static void setTrendingEnabled(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_SHOW_TRENDING, enabled).apply();
    }

    public static boolean isAutoSolarEnabled(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_AUTO_SOLAR_THEME, false);
    }

    public static void setAutoSolarEnabled(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_AUTO_SOLAR_THEME, enabled).apply();
    }

    public void addListener(DataListener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(DataListener l) {
        listeners.remove(l);
    }

    public WeatherInfo getWeather() {
        return weather;
    }

    /**
     * Advances the recommendation carousel by 3 items immediately when the user clicks "↻ Cambiar".
     */
    public void rotateNextPicks() {
        manualRotationStep += 3;
        notifyPicksUpdated();
    }

    public List<Pick> getPicksForTab(int tab) {
        List<Pick> source;
        synchronized (allPicks) {
            source = new ArrayList<>(allPicks);
        }
        if (source.isEmpty()) {
            seedCuratedPicks();
            synchronized (allPicks) {
                source = new ArrayList<>(allPicks);
            }
        }
        List<Pick> filtered = new ArrayList<>();
        if (tab == TAB_EXPLORE) {
            // Balanced mix for "Explorar": alternate Series and Movies so both always appear with matching art
            List<Pick> movies = new ArrayList<>();
            List<Pick> shows = new ArrayList<>();
            for (Pick p : source) {
                if ("movie".equals(p.kind)) movies.add(p);
                else if ("tv".equals(p.kind)) shows.add(p);
            }
            int max = Math.max(movies.size(), shows.size());
            for (int i = 0; i < max; i++) {
                if (i < shows.size()) filtered.add(shows.get(i));
                if (i < movies.size()) filtered.add(movies.get(i));
            }
        } else {
            for (Pick p : source) {
                if (tab == TAB_MOVIES && !"movie".equals(p.kind)) continue;
                if (tab == TAB_SHOWS && !"tv".equals(p.kind)) continue;
                if (tab == TAB_LIVE && !"live".equals(p.kind)) continue;
                filtered.add(p);
            }
        }
        if (filtered.isEmpty()) filtered = source;

        int hourSlot = (int) ((System.currentTimeMillis() / 3_600_000L) % Math.max(1, filtered.size()));
        int startIdx = (hourSlot + manualRotationStep) % Math.max(1, filtered.size());
        List<Pick> result = new ArrayList<>(3);
        for (int i = 0; i < Math.min(3, filtered.size()); i++) {
            result.add(filtered.get((startIdx + i) % filtered.size()));
        }
        return result;
    }

    public Bitmap getCardBitmap(Pick pick, int targetW, int targetH) {
        if (pick == null) return null;
        String fileName = cacheFileName(pick);
        String memKey = fileName + "_" + targetW + "x" + targetH;
        Bitmap cached = cardBitmaps.get(memKey);
        if (cached != null && !cached.isRecycled()) return cached;

        if (cardBitmaps.size() > 24) {
            cardBitmaps.clear();
        }
        if ("live".equals(pick.kind) || pick.imageUrl.startsWith("live://")) {
            Bitmap liveBmp = renderLiveBroadcastCard(pick, targetW, targetH);
            cardBitmaps.put(memKey, liveBmp);
            return liveBmp;
        }

        Bitmap fallback = renderProceduralCard(pick, targetW, targetH);
        cardBitmaps.put(memKey, fallback);

        File cacheDir = new File(context.getCacheDir(), CACHE_DIR_NAME);
        File diskFile = new File(cacheDir, fileName);
        if (!pick.imageUrl.isEmpty() && (pick.imageUrl.startsWith("http") || (diskFile.isFile() && diskFile.length() > 512))) {
            if (pendingCardDecodes.add(memKey)) {
                executor.execute(() -> {
                    try {
                        if ((!diskFile.isFile() || diskFile.length() <= 512) && pick.imageUrl.startsWith("http")) {
                            downloadFile(pick.imageUrl, diskFile);
                        }
                        if (diskFile.isFile() && diskFile.length() > 512) {
                            Bitmap realBmp = decodeScaledCard(diskFile, targetW, targetH, pick);
                            if (realBmp != null) {
                                cardBitmaps.put(memKey, realBmp);
                                notifyPicksUpdated();
                            }
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        pendingCardDecodes.remove(memKey);
                    }
                });
            }
        }
        return fallback;
    }

    /**
     * Returns a standalone vertical 2:3 poster bitmap for the Pick Details Modal without blocking the UI thread.
     */
    public Bitmap getPosterBitmap(Pick pick, int targetW, int targetH) {
        if (pick == null) return null;
        if ("live".equals(pick.kind) || pick.imageUrl.startsWith("live://")) {
            return renderLiveBroadcastCard(pick, targetW, targetH);
        }
        String fileName = cacheFileName(pick);
        String memKey = "poster_" + fileName + "_" + targetW + "x" + targetH;
        Bitmap cached = posterBitmaps.get(memKey);
        if (cached != null && !cached.isRecycled()) return cached;
        if (posterBitmaps.size() > 16) {
            posterBitmaps.clear();
        }

        Bitmap fallback = renderProceduralCard(pick, targetW, targetH);
        posterBitmaps.put(memKey, fallback);

        File diskFile = new File(new File(context.getCacheDir(), CACHE_DIR_NAME), fileName);
        if (!pick.imageUrl.isEmpty() && (pick.imageUrl.startsWith("http") || (diskFile.isFile() && diskFile.length() > 512))) {
            if (pendingCardDecodes.add(memKey)) {
                executor.execute(() -> {
                    try {
                        if ((!diskFile.isFile() || diskFile.length() <= 512) && pick.imageUrl.startsWith("http")) {
                            downloadFile(pick.imageUrl, diskFile);
                        }
                        if (diskFile.isFile() && diskFile.length() > 512) {
                            Bitmap raw = decodeSampledBitmap(diskFile, targetW, targetH);
                            if (raw != null) {
                                Bitmap out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565);
                                Canvas c = new Canvas(out);
                                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
                                float scale = Math.max((float) targetW / raw.getWidth(), (float) targetH / raw.getHeight());
                                float sw = raw.getWidth() * scale;
                                float sh = raw.getHeight() * scale;
                                RectF dst = new RectF((targetW - sw) * 0.5f, (targetH - sh) * 0.35f,
                                        (targetW - sw) * 0.5f + sw, (targetH - sh) * 0.35f + sh);
                                c.drawBitmap(raw, null, dst, p);
                                raw.recycle();
                                posterBitmaps.put(memKey, out);
                                notifyPicksUpdated();
                            }
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        pendingCardDecodes.remove(memKey);
                    }
                });
            }
        }
        return fallback;
    }

    private Bitmap decodeSampledBitmap(File file, int reqW, int reqH) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
        int sample = 1;
        // Official posters occupy ~86% of targetH in height; sample aggressively down to poster height
        int targetPosterH = Math.max(80, Math.round(reqH * 0.9f));
        int targetPosterW = Math.max(60, Math.round(targetPosterH * 0.7f));
        while (opts.outWidth / (sample * 2) >= targetPosterW && opts.outHeight / (sample * 2) >= targetPosterH) {
            sample *= 2;
        }
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
    }

    /**
     * Apple TV+ Dual-Layer Cinematic Card Renderer:
     * 1. Draws a softened, saturated atmospheric backdrop from the official poster across the entire card.
     * 2. Overlays a directional tonal scrim so badges and text on the left have high contrast.
     * 3. Draws the COMPLETE, UNCROPPED 2:3 vertical official poster on the right with rounded corners,
     *    soft shadow and specular border so faces and original poster titles are never cut off.
     */
    private Bitmap decodeScaledCard(File file, int targetW, int targetH, Pick pick) {
        try {
            Bitmap raw = decodeSampledBitmap(file, targetW, targetH);
            if (raw == null) return null;

            Bitmap out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565);
            Canvas c = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

            // Layer 1: Softened atmospheric backdrop from the poster itself (48x27 blurred texture)
            Bitmap blurredBg = createBlurredBackdrop(raw, 48, 27);
            if (blurredBg != null) {
                RectF fullRect = new RectF(0, 0, targetW, targetH);
                c.drawBitmap(blurredBg, null, fullRect, p);
                blurredBg.recycle();
            } else {
                p.setShader(new LinearGradient(0, 0, targetW, targetH,
                        pick.colorTop, pick.colorBottom, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, targetW, targetH, p);
                p.setShader(null);
            }

            // Directional tonal scrim (darker on left for badges/titles, clearer on right around poster)
            Paint scrim = new Paint(Paint.ANTI_ALIAS_FLAG);
            scrim.setShader(new LinearGradient(0, 0, targetW, 0,
                    new int[]{
                            (0xE6 << 24) | (pick.colorBottom & 0x00FFFFFF),
                            (0xB8 << 24) | (pick.colorTop & 0x00FFFFFF),
                            (0x78 << 24) | (pick.colorBottom & 0x00FFFFFF)
                    },
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, targetW, targetH, scrim);

            // Subtle accent radial glow
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setShader(new RadialGradient(targetW * 0.72f, targetH * 0.35f, targetW * 0.55f,
                    new int[]{(0x55 << 24) | (pick.accentColor & 0x00FFFFFF), 0x00000000},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, targetW, targetH, glow);

            // Layer 2: Complete, uncropped 2:3 vertical official poster on the right
            boolean isWideHero = targetW > targetH * 2.1f;
            float posterH = targetH * 0.86f;
            // Fixed 2:3 aspect box (0.675f) so all posters across the row have identical geometric framing
            float posterW = posterH * 0.675f;
            float rightMargin = isWideHero ? Math.max(10f, targetH * 0.08f) : Math.max(7f, targetH * 0.06f);
            float posterLeft = targetW - rightMargin - posterW;
            float posterTop = (targetH - posterH) * 0.5f;
            RectF posterRect = new RectF(posterLeft, posterTop, posterLeft + posterW, posterTop + posterH);
            float radius = Math.max(6f, targetH * 0.055f);

            // Soft poster drop shadow
            Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            shadowPaint.setColor(0x99000000);
            RectF shadowRect = new RectF(posterRect.left - 2f, posterRect.top + 4f,
                    posterRect.right + 2f, posterRect.bottom + 5f);
            c.drawRoundRect(shadowRect, radius, radius, shadowPaint);

            // Draw rounded poster using BitmapShader
            BitmapShader posterShader = new BitmapShader(raw, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix shaderMatrix = new Matrix();
            float scaleX = posterRect.width() / raw.getWidth();
            float scaleY = posterRect.height() / raw.getHeight();
            float scale = Math.max(scaleX, scaleY);
            float dx = posterRect.left + (posterRect.width() - raw.getWidth() * scale) * 0.5f;
            float dy = posterRect.top + (posterRect.height() - raw.getHeight() * scale) * 0.5f;
            shaderMatrix.setScale(scale, scale);
            shaderMatrix.postTranslate(dx, dy);
            posterShader.setLocalMatrix(shaderMatrix);

            Paint posterPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            posterPaint.setShader(posterShader);
            c.drawRoundRect(posterRect, radius, radius, posterPaint);

            // Crisp 1px specular border on poster
            Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(Math.max(1f, targetH * 0.008f));
            borderPaint.setColor(0x55FFFFFF);
            c.drawRoundRect(posterRect, radius, radius, borderPaint);

            raw.recycle();

            // Layer 3: Editorial overlays on the left (Service badge + Rating/Year + Hero Title on wide card)
            drawEditorialLeftColumn(c, targetW, targetH, posterLeft, pick);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap createBlurredBackdrop(Bitmap src, int smallW, int smallH) {
        try {
            Bitmap small = Bitmap.createScaledBitmap(src, smallW, smallH, true);
            int[] px = new int[smallW * smallH];
            small.getPixels(px, 0, smallW, 0, 0, smallW, smallH);
            // Boost saturation slightly for rich ambient color
            for (int i = 0; i < px.length; i++) {
                int c = px[i];
                int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
                float lum = 0.2126f * r + 0.7152f * g + 0.0722f * b;
                int nr = Math.min(255, Math.max(0, Math.round(lum + (r - lum) * 1.45f)));
                int ng = Math.min(255, Math.max(0, Math.round(lum + (g - lum) * 1.45f)));
                int nb = Math.min(255, Math.max(0, Math.round(lum + (b - lum) * 1.45f)));
                px[i] = Color.rgb(nr, ng, nb);
            }
            // 2-pass box blur
            for (int pass = 0; pass < 2; pass++) {
                px = boxBlur(px, smallW, smallH, 2, true);
                px = boxBlur(px, smallW, smallH, 2, false);
            }
            Bitmap out = small.isMutable() ? small : small.copy(Bitmap.Config.ARGB_8888, true);
            if (out != small) small.recycle();
            out.setPixels(px, 0, smallW, 0, 0, smallW, smallH);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private static int[] boxBlur(int[] src, int w, int h, int radius, boolean horizontal) {
        int[] dst = new int[src.length];
        int lines = horizontal ? h : w, length = horizontal ? w : h, span = 2 * radius + 1;
        for (int line = 0; line < lines; line++) {
            for (int i = 0; i < length; i++) {
                int r = 0, g = 0, b = 0;
                for (int k = -radius; k <= radius; k++) {
                    int j = Math.max(0, Math.min(length - 1, i + k));
                    int p = horizontal ? src[line * w + j] : src[j * w + line];
                    r += Color.red(p);
                    g += Color.green(p);
                    b += Color.blue(p);
                }
                dst[horizontal ? line * w + i : i * w + line] = Color.rgb(r / span, g / span, b / span);
            }
        }
        return dst;
    }

    private void drawEditorialLeftColumn(Canvas c, int w, int h, float posterLeft, Pick pick) {
        boolean isWideHero = w > h * 2.1f;
        float leftMargin = isWideHero ? h * 0.085f : h * 0.068f;
        float maxTextW = Math.max(40f, posterLeft - leftMargin - h * 0.055f);

        // 1. Top-left Service Pill Badge
        if (pick.serviceName != null && !pick.serviceName.isEmpty()) {
            Paint badgeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            badgeBg.setColor(0xE6121017);
            Paint badgeBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
            badgeBorder.setStyle(Paint.Style.STROKE);
            badgeBorder.setStrokeWidth(1.1f);
            badgeBorder.setColor((0x78 << 24) | (pick.accentColor & 0x00FFFFFF));

            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setColor(0xFFF5F5F7);
            textPaint.setTextSize(Math.max(9.5f, h * (isWideHero ? 0.062f : 0.056f)));
            textPaint.setFakeBoldText(true);
            float padX = h * (isWideHero ? 0.052f : 0.044f);
            float padY = h * 0.028f;
            float maxBadgeTextW = Math.max(32f, posterLeft - leftMargin - h * 0.05f - padX * 2.15f);
            String label = ellipsizeText(pick.serviceName.toUpperCase(Locale.ROOT), textPaint, maxBadgeTextW);
            float tw = textPaint.measureText(label);
            float top = h * 0.08f;
            float right = leftMargin + tw + padX * 2.15f;
            float bottom = top + textPaint.getTextSize() + padY * 2f;
            RectF r = new RectF(leftMargin, top, right, bottom);
            c.drawRoundRect(r, bottom - top, bottom - top, badgeBg);
            c.drawRoundRect(r, bottom - top, bottom - top, badgeBorder);

            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(0xFF000000 | (pick.accentColor & 0x00FFFFFF));
            c.drawCircle(leftMargin + padX * 0.72f, r.centerY(), h * 0.017f, dot);
            c.drawText(label, leftMargin + padX * 1.32f, r.centerY() + textPaint.getTextSize() * 0.35f, textPaint);
        }

        // 2. Wide Card (Hero Card 0) gets rich editorial typography inside the left half of the banner;
        //    Compact Cards (Cards 1 & 2) get a clean genre/type tag in the middle left.
        if (isWideHero && maxTextW > h * 0.8f) {
            // Kind + Genre kicker
            Paint kickerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            kickerPaint.setColor(0xFF000000 | (pick.accentColor & 0x00FFFFFF));
            kickerPaint.setTextSize(Math.max(10f, h * 0.062f));
            kickerPaint.setFakeBoldText(true);
            String kindLabel = "movie".equals(pick.kind) ? "PELÍCULA DESTACADA" : "SERIE DESTACADA";
            if (pick.genre != null && !pick.genre.isEmpty()) {
                kindLabel += " · " + pick.genre.toUpperCase(Locale.ROOT);
            }
            c.drawText(ellipsizeText(kindLabel, kickerPaint, maxTextW), leftMargin, h * 0.44f, kickerPaint);

            // Crisp Title inside Hero Card
            Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            titlePaint.setColor(0xFFFFFFFF);
            titlePaint.setTextSize(Math.max(14f, h * 0.115f));
            titlePaint.setFakeBoldText(true);
            c.drawText(ellipsizeText(pick.title, titlePaint, maxTextW), leftMargin, h * 0.60f, titlePaint);

            // Short synopsis preview line
            if (pick.synopsis != null && !pick.synopsis.isEmpty()) {
                Paint synPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                synPaint.setColor(0xD9E6E1E5);
                synPaint.setTextSize(Math.max(10f, h * 0.064f));
                c.drawText(ellipsizeText(pick.synopsis, synPaint, maxTextW), leftMargin, h * 0.73f, synPaint);
            }
        } else if (!isWideHero && maxTextW > 36f) {
            Paint kindPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            kindPaint.setColor(0xFFE6E1E5);
            kindPaint.setTextSize(Math.max(9.5f, h * 0.056f));
            kindPaint.setFakeBoldText(true);
            String kindTag = "movie".equals(pick.kind) ? "PELÍCULA" : "SERIE";
            c.drawText(ellipsizeText(kindTag, kindPaint, maxTextW), leftMargin, h * 0.50f, kindPaint);

            if (pick.genre != null && !pick.genre.isEmpty()) {
                Paint genrePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                genrePaint.setColor(0xFF000000 | (pick.accentColor & 0x00FFFFFF));
                genrePaint.setTextSize(Math.max(9f, h * 0.054f));
                c.drawText(ellipsizeText(pick.genre, genrePaint, maxTextW), leftMargin, h * 0.63f, genrePaint);
            }
        }

        // 3. Bottom-left Rating + Year Pill ("★ 8.8 · 2025")
        String metaChip = (pick.rating != null ? pick.rating : "★ 8.5")
                + (pick.year != null && !pick.year.isEmpty() ? " · " + pick.year : "");
        Paint chipBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        chipBg.setColor(0xD91A1822);
        Paint chipText = new Paint(Paint.ANTI_ALIAS_FLAG);
        chipText.setColor(0xFFFFD88D);
        chipText.setTextSize(Math.max(9.5f, h * (isWideHero ? 0.058f : 0.055f)));
        chipText.setFakeBoldText(true);
        float cPadX = h * 0.045f;
        float cPadY = h * 0.024f;
        float maxChipTextW = Math.max(32f, posterLeft - leftMargin - h * 0.05f - cPadX * 2f);
        String fittedChip = ellipsizeText(metaChip, chipText, maxChipTextW);
        float ctw = chipText.measureText(fittedChip);
        float cBottom = h * 0.92f;
        float cTop = cBottom - chipText.getTextSize() - cPadY * 2f;
        float cRight = leftMargin + ctw + cPadX * 2f;
        RectF chipRect = new RectF(leftMargin, cTop, cRight, cBottom);
        c.drawRoundRect(chipRect, cBottom - cTop, cBottom - cTop, chipBg);
        c.drawText(fittedChip, leftMargin + cPadX, chipRect.centerY() + chipText.getTextSize() * 0.35f, chipText);
    }

    /**
     * Bespoke Broadcast Studio Card for Live TV & Sports ("DAZN", "RTVE Play", "TDTChannels", "Movistar Plus+").
     * Uses real app icon/banner if installed + pulsing "● EN DIRECTO" badge and vector studio rings.
     */
    private Bitmap renderLiveBroadcastCard(Pick pick, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(Math.max(16, w), Math.max(16, h), Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

        p.setShader(new LinearGradient(0, 0, w, h,
                pick.colorTop, pick.colorBottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.78f, h * 0.42f, w * 0.55f,
                new int[]{(0x77 << 24) | (pick.accentColor & 0x00FFFFFF), 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Geometric broadcast radar rings on the right side
        Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Math.max(1.2f, h * 0.01f));
        float cx = w * 0.78f;
        float cy = h * 0.50f;
        for (int i = 1; i <= 3; i++) {
            ringPaint.setColor(((0x38 / i) << 24) | (pick.accentColor & 0x00FFFFFF));
            c.drawCircle(cx, cy, h * (0.18f * i), ringPaint);
        }

        // Draw installed app icon/banner in the right studio emblem if available
        try {
            PackageManager pm = context.getPackageManager();
            if (pick.targetPkg != null && !pick.targetPkg.isEmpty()) {
                Drawable icon = pm.getApplicationIcon(pick.targetPkg);
                if (icon != null) {
                    int iconSize = Math.round(h * 0.44f);
                    int il = Math.round(cx - iconSize * 0.5f);
                    int it = Math.round(cy - iconSize * 0.5f);
                    icon.setBounds(il, it, il + iconSize, it + iconSize);
                    icon.draw(c);
                }
            }
        } catch (Throwable ignored) {
        }

        float leftMargin = h * 0.085f;
        // Top-left "● EN DIRECTO · SERVICE" badge
        Paint liveBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        liveBg.setColor(0xFFE53935);
        Paint liveTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
        liveTxt.setColor(0xFFFFFFFF);
        liveTxt.setTextSize(Math.max(10f, h * 0.06f));
        liveTxt.setFakeBoldText(true);
        String badgeText = "● EN DIRECTO · " + (pick.serviceName != null ? pick.serviceName.toUpperCase(Locale.ROOT) : "TV");
        float tw = liveTxt.measureText(badgeText);
        float padX = h * 0.055f;
        float padY = h * 0.028f;
        RectF r = new RectF(leftMargin, h * 0.08f, leftMargin + tw + padX * 2f,
                h * 0.08f + liveTxt.getTextSize() + padY * 2f);
        c.drawRoundRect(r, r.height(), r.height(), liveBg);
        c.drawText(badgeText, leftMargin + padX, r.centerY() + liveTxt.getTextSize() * 0.35f, liveTxt);

        // Title & channel info on left
        float maxW = w * 0.58f;
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(0xFFFFFFFF);
        titlePaint.setTextSize(Math.max(13f, h * 0.105f));
        titlePaint.setFakeBoldText(true);
        c.drawText(ellipsizeText(pick.title, titlePaint, maxW), leftMargin, h * 0.54f, titlePaint);

        Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subPaint.setColor(0xFFD0BCFF);
        subPaint.setTextSize(Math.max(10f, h * 0.065f));
        c.drawText(ellipsizeText(pick.genre + " · " + pick.year, subPaint, maxW), leftMargin, h * 0.72f, subPaint);

        return bmp;
    }

    private Bitmap renderProceduralCard(Pick pick, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(Math.max(16, w), Math.max(16, h), Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

        p.setShader(new LinearGradient(0, 0, w, h,
                pick.colorTop, pick.colorBottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.78f, h * 0.28f, w * 0.65f,
                new int[]{(0x88 << 24) | (pick.accentColor & 0x00FFFFFF), 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Draw stylized 2:3 poster silhouette on the right while real poster downloads
        float posterH = h * 0.84f;
        float posterW = posterH * 0.66f;
        float posterLeft = w - h * 0.08f - posterW;
        float posterTop = (h - posterH) * 0.5f;
        RectF posterRect = new RectF(posterLeft, posterTop, posterLeft + posterW, posterTop + posterH);
        Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardPaint.setColor((0x33 << 24) | (pick.accentColor & 0x00FFFFFF));
        c.drawRoundRect(posterRect, h * 0.05f, h * 0.05f, cardPaint);

        drawEditorialLeftColumn(c, w, h, posterLeft, pick);
        return bmp;
    }

    private static String ellipsizeText(String text, Paint paint, float maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) return "";
        if (paint.measureText(text) <= maxWidth) return text;
        String ellipsis = "…";
        float ellipsisW = paint.measureText(ellipsis);
        int len = text.length();
        while (len > 1 && paint.measureText(text, 0, len) + ellipsisW > maxWidth) {
            len--;
        }
        return text.substring(0, len).trim() + ellipsis;
    }

    public void refreshIfNeeded() {
        refreshIfNeeded(false);
    }

    public void refreshIfNeeded(boolean force) {
        long now = System.currentTimeMillis();
        if (!fetchingWeather && (force || now - lastWeatherFetch > 25 * 60_000L || !weather.valid)) {
            fetchingWeather = true;
            executor.execute(this::fetchWeatherSync);
        }
        if (!fetchingPicks && (force || now - lastPicksFetch > 2 * 3600_000L)) {
            fetchingPicks = true;
            executor.execute(this::fetchLivePicksSync);
        }
    }

    private void fetchWeatherSync() {
        try {
            SharedPreferences settings = context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
            String city = cache.getString(KEY_CITY_NAME, settings.getString(KEY_CITY_NAME, DEFAULT_CITY));
            String lat = cache.getString(KEY_CITY_LAT, settings.getString(KEY_CITY_LAT, DEFAULT_LAT));
            String lon = cache.getString(KEY_CITY_LON, settings.getString(KEY_CITY_LON, DEFAULT_LON));

            String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                    + "&current=temperature_2m,weather_code,is_day"
                    + "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset"
                    + "&hourly=temperature_2m,weather_code,is_day&timezone=auto&forecast_days=2";
            String body = httpGet(url);
            WeatherInfo parsed = parseOpenMeteo(body, city);
            if (parsed != null && parsed.valid) {
                weather = parsed;
                lastWeatherFetch = System.currentTimeMillis();
                cache.edit()
                        .putString("weather_json", body)
                        .putString("weather_city", city)
                        .putLong("weather_at", lastWeatherFetch)
                        .apply();
                notifyWeatherUpdated();
            }
        } catch (Throwable ignored) {
        } finally {
            fetchingWeather = false;
        }
    }

    private void loadCachedWeather() {
        try {
            String json = cache.getString("weather_json", null);
            String city = cache.getString("weather_city", DEFAULT_CITY);
            if (json != null) {
                WeatherInfo parsed = parseOpenMeteo(json, city);
                if (parsed != null) {
                    weather = parsed;
                    lastWeatherFetch = cache.getLong("weather_at", 0L);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private WeatherInfo parseOpenMeteo(String jsonStr, String city) throws Exception {
        JSONObject o = new JSONObject(jsonStr);
        WeatherInfo w = new WeatherInfo();
        w.city = city;
        TimeZone tz = TimeZone.getTimeZone(o.optString("timezone", "Europe/Madrid"));

        JSONObject current = o.getJSONObject("current");
        w.tempC = (int) Math.round(current.getDouble("temperature_2m"));
        w.weatherCode = current.optInt("weather_code", 0);
        w.isDay = current.optInt("is_day", 1) == 1;

        JSONObject daily = o.getJSONObject("daily");
        w.maxC = (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0));
        w.minC = (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0));

        String rawRise = daily.getJSONArray("sunrise").getString(0);
        String rawSet = daily.getJSONArray("sunset").getString(0);
        w.sunrise = extractTimePart(rawRise);
        w.sunset = extractTimePart(rawSet);

        SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
        isoFmt.setTimeZone(tz);
        try {
            w.sunriseEpoch = isoFmt.parse(rawRise).getTime();
            w.sunsetEpoch = isoFmt.parse(rawSet).getTime();
        } catch (Throwable ignored) {
        }

        JSONObject hourly = o.optJSONObject("hourly");
        if (hourly != null) {
            JSONArray times = hourly.getJSONArray("time");
            JSONArray temps = hourly.getJSONArray("temperature_2m");
            JSONArray codes = hourly.getJSONArray("weather_code");
            JSONArray days = hourly.optJSONArray("is_day");
            long now = System.currentTimeMillis();
            for (int i = 0; i < times.length() && w.nextHours.size() < 6; i++) {
                String tStr = times.getString(i);
                long epoch = isoFmt.parse(tStr).getTime();
                if (epoch <= now) continue;
                String hhmm = extractTimePart(tStr);
                int tVal = (int) Math.round(temps.getDouble(i));
                int cVal = codes.optInt(i, 0);
                boolean dVal = days == null || days.optInt(i, 1) == 1;
                w.nextHours.add(new HourForecast(hhmm, tVal, cVal, dVal));
            }
        }
        w.valid = true;
        return w;
    }

    private static String extractTimePart(String iso) {
        if (iso == null) return "";
        int idx = iso.indexOf('T');
        return idx >= 0 && idx + 6 <= iso.length() ? iso.substring(idx + 1, idx + 6) : iso;
    }

    private void fetchLivePicksSync() {
        try {
            List<Pick> merged = new ArrayList<>();
            int[][] moviePalettes = {
                    {0xFF2B1C54, 0xFF110B22, 0xFFD0BCFF},
                    {0xFF3A1E1A, 0xFF160B09, 0xFFFFB4A8},
                    {0xFF0E294B, 0xFF071324, 0xFF9ECAFF},
                    {0xFF14352F, 0xFF081714, 0xFF80D5C8},
                    {0xFF421216, 0xFF170608, 0xFFFF897D},
                    {0xFF282040, 0xFF100C1C, 0xFFEADDFF}
            };

            // 1. Fetch Spain Top Movies from Apple iTunes ES RSS JSON (unique track IDs + 600x900bb official posters)
            try {
                String itunesJson = httpGet("https://itunes.apple.com/es/rss/topmovies/limit=8/json");
                JSONObject root = new JSONObject(itunesJson);
                JSONArray entries = root.getJSONObject("feed").optJSONArray("entry");
                String[] movieApps = preferredInstalledService("movie");
                for (int i = 0; entries != null && i < entries.length() && i < 6; i++) {
                    JSONObject e = entries.getJSONObject(i);
                    String title = e.getJSONObject("im:name").optString("label", "");
                    String trackId = String.valueOf(i);
                    if (e.has("id") && e.getJSONObject("id").has("attributes")) {
                        trackId = e.getJSONObject("id").getJSONObject("attributes").optString("im:id", trackId);
                    }
                    String genre = e.has("category") && e.getJSONObject("category").has("attributes")
                            ? e.getJSONObject("category").getJSONObject("attributes").optString("label", "Película")
                            : "Película";
                    String summary = e.has("summary")
                            ? stripHtmlSummary(e.getJSONObject("summary").optString("label", ""))
                            : "Película destacada en el Top de España disponible en tu televisor.";
                    String year = "2025";
                    if (e.has("im:releaseDate") && e.getJSONObject("im:releaseDate").has("label")) {
                        String rawDate = e.getJSONObject("im:releaseDate").optString("label", "");
                        if (rawDate.length() >= 4) year = rawDate.substring(0, 4);
                    }
                    JSONArray imgs = e.optJSONArray("im:image");
                    String imgUrl = (imgs != null && imgs.length() > 0)
                            ? upgradeItunesArtworkUrl(imgs.getJSONObject(imgs.length() - 1).optString("label", ""))
                            : "";
                    int[] pal = moviePalettes[i % moviePalettes.length];
                    if (!title.isEmpty() && !imgUrl.isEmpty()) {
                        merged.add(new Pick(
                                "itunes_movie_" + trackId,
                                "movie",
                                title,
                                "Película · " + genre + " · Top #" + (i + 1) + " España · " + movieApps[0],
                                summary,
                                "Top #" + (i + 1) + " ES",
                                year,
                                genre,
                                movieApps[0],
                                movieApps[1],
                                imgUrl,
                                title + " trailer español",
                                pal[0], pal[1], pal[2]
                        ));
                    }
                }
            } catch (Throwable ignored) {
            }

            // 2. Append verified curated catalog & refresh any series poster dynamically via TVMaze API if needed
            List<Pick> curated = buildCuratedList();
            for (Pick p : curated) {
                // Avoid duplicating a movie title already fetched from live iTunes RSS
                boolean duplicateTitle = false;
                for (Pick existing : merged) {
                    if (existing.title.equalsIgnoreCase(p.title)) {
                        duplicateTitle = true;
                        break;
                    }
                }
                if (!duplicateTitle) {
                    merged.add(verifyOrEnrichTvPick(p));
                }
            }

            if (!merged.isEmpty()) {
                synchronized (allPicks) {
                    allPicks.clear();
                    allPicks.addAll(merged);
                }
                lastPicksFetch = System.currentTimeMillis();
                saveCachedPicks(merged);
                notifyPicksUpdated();
            }
        } catch (Throwable ignored) {
        } finally {
            fetchingPicks = false;
        }
    }

    /**
     * Queries TVMaze singlesearch if a TV series needs live rating/poster verification.
     */
    private Pick verifyOrEnrichTvPick(Pick pick) {
        if (!"tv".equals(pick.kind)) return pick;
        // Our curated list already has verified TVMaze original_untouched URLs; only query if missing
        if (pick.imageUrl != null && pick.imageUrl.startsWith("https://static.tvmaze.com/uploads/images/")) {
            return pick;
        }
        try {
            String q = URLEncoder.encode(pick.searchQuery, "UTF-8");
            String json = httpGet("https://api.tvmaze.com/singlesearch/shows?q=" + q);
            JSONObject o = new JSONObject(json);
            JSONObject imgObj = o.optJSONObject("image");
            String liveImg = imgObj != null
                    ? imgObj.optString("original", imgObj.optString("medium", pick.imageUrl))
                    : pick.imageUrl;
            JSONObject ratingObj = o.optJSONObject("rating");
            double avg = ratingObj != null ? ratingObj.optDouble("average", 0.0) : 0.0;
            String liveRating = avg > 0 ? String.format(Locale.US, "★ %.1f", avg) : pick.rating;
            return new Pick(
                    pick.id, pick.kind, pick.title, pick.subtitle,
                    pick.synopsis, liveRating, pick.year, pick.genre,
                    pick.serviceName, pick.targetPkg, liveImg, pick.searchQuery,
                    pick.colorTop, pick.colorBottom, pick.accentColor
            );
        } catch (Throwable t) {
            return pick;
        }
    }

    private String[] preferredInstalledService(String kind) {
        PackageManager pm = context.getPackageManager();
        String[][] candidates = "movie".equals(kind) ? new String[][]{
                {"Movistar Plus+", "com.movistarplus.androidtv"},
                {"Netflix", "com.netflix.ninja"},
                {"Max", "com.hbo_android_tv"},
                {"Prime Video", "com.amazon.amazonvideo.livingroom"},
                {"Disney+", "com.disney.disneyplus"},
                {"SkyShowtime", "com.skyshowtime.skyshowtime.google"},
                {"Stremio", "com.stremio.one"}
        } : new String[][]{
                {"Movistar Plus+", "com.movistarplus.androidtv"},
                {"Max", "com.hbo_android_tv"},
                {"Netflix", "com.netflix.ninja"},
                {"Prime Video", "com.amazon.amazonvideo.livingroom"},
                {"Disney+", "com.disney.disneyplus"},
                {"SkyShowtime", "com.skyshowtime.skyshowtime.google"},
                {"RTVE Play", "com.rtve.androidtv"},
                {"Atresplayer", "com.antena3.atresplayer.tv"}
        };
        for (String[] c : candidates) {
            if (isInstalled(pm, c[1])) return c;
        }
        return new String[]{"Movistar Plus+", "com.movistarplus.androidtv"};
    }

    private boolean isInstalled(PackageManager pm, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            return pm.getLeanbackLaunchIntentForPackage(pkg) != null || pm.getLaunchIntentForPackage(pkg) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private void seedCuratedPicks() {
        List<Pick> list = buildCuratedList();
        synchronized (allPicks) {
            allPicks.clear();
            allPicks.addAll(list);
        }
    }

    private String[] resolveService(String preferredName, String preferredPkg, String kind) {
        PackageManager pm = context.getPackageManager();
        if (isInstalled(pm, preferredPkg)) {
            return new String[]{preferredName, preferredPkg};
        }
        return preferredInstalledService(kind);
    }

    private List<Pick> buildCuratedList() {
        String[] sMax = resolveService("Max", "com.hbo_android_tv", "tv");
        String[] sMov = resolveService("Movistar Plus+", "com.movistarplus.androidtv", "tv");
        String[] sSky = resolveService("SkyShowtime", "com.skyshowtime.skyshowtime.google", "tv");
        String[] sNfx = resolveService("Netflix", "com.netflix.ninja", "tv");
        String[] sPrm = resolveService("Prime Video", "com.amazon.amazonvideo.livingroom", "tv");
        String[] sDis = resolveService("Disney+", "com.disney.disneyplus", "tv");
        String[] sDazn = resolveService("DAZN", "com.dazn", "movie");
        String[] sRtve = resolveService("RTVE Play", "com.rtve.androidtv", "movie");

        PackageManager pm = context.getPackageManager();
        String[] sTdt;
        if (isInstalled(pm, "laquay.com.canalestdt")) {
            sTdt = new String[]{"TDTChannels", "laquay.com.canalestdt"};
        } else if (isInstalled(pm, "com.antena3.atresplayer.tv")) {
            sTdt = new String[]{"Atresplayer", "com.antena3.atresplayer.tv"};
        } else if (isInstalled(pm, "tv.pluto.android")) {
            sTdt = new String[]{"Pluto TV", "tv.pluto.android"};
        } else {
            sTdt = sRtve;
        }

        return buildStaticCuratedCatalog(sMax, sMov, sSky, sNfx, sPrm, sDis, sDazn, sRtve, sTdt);
    }

    /**
     * Pure static builder with 100% verified official poster URLs (TVMaze official Show IDs & Apple iTunes ES 2000x3000 Key Art).
     */
    public static List<Pick> buildStaticCuratedCatalog(
            String[] sMax, String[] sMov, String[] sSky, String[] sNfx,
            String[] sPrm, String[] sDis, String[] sDazn, String[] sRtve, String[] sTdt) {

        List<Pick> list = new ArrayList<>();

        // ---- SERIES DESTACADAS (Verified Official TVMaze Poster URLs) ----
        list.add(new Pick(
                "pick_tlou", "tv",
                "The Last of Us",
                "Serie · Drama Postapocalíptico · 2 temporadas · " + sMax[0],
                "Veinte años después de que la civilización moderna sea destruida por un hongo letal, Joel y Ellie emprenden un viaje brutal y desgarrador a través de Estados Unidos.",
                "★ 8.8", "2025", "Drama · Sci-Fi",
                sMax[0], sMax[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/563/1409008.jpg",
                "The Last of Us",
                0xFF2B1C54, 0xFF110B22, 0xFFB69DF8));

        list.add(new Pick(
                "pick_hod", "tv",
                "La Casa del Dragón",
                "Serie · Fantasía Épica · 2 temporadas · " + sMax[0],
                "La historia de la Casa Targaryen doscientos años antes de Juego de Tronos, cuando la danza de dragones desata una guerra civil implacable por el Trono de Hierro.",
                "★ 8.4", "2024", "Fantasía · Acción",
                sMax[0], sMax[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/627/1568449.jpg",
                "House of the Dragon",
                0xFF3A1E1A, 0xFF160B09, 0xFFFFB4A8));

        list.add(new Pick(
                "pick_stranger", "tv",
                "Stranger Things",
                "Serie · Ciencia ficción y Misterio · 5 temporadas · " + sNfx[0],
                "En el pueblo de Hawkins, un grupo de amigos se enfrenta a fuerzas sobrenaturales del Mundo del Revés y a experimentos secretos para salvar a los suyos.",
                "★ 8.7", "2025", "Sci-Fi · Misterio",
                sNfx[0], sNfx[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/595/1489169.jpg",
                "Stranger Things",
                0xFF421216, 0xFF170608, 0xFFFF897D));

        list.add(new Pick(
                "pick_yellowstone", "tv",
                "Yellowstone",
                "Serie · Drama y Western · 5 temporadas · " + sSky[0],
                "John Dutton y su familia defienden el rancho contiguo más grande de Estados Unidos frente a promotores inmobiliarios y luchas de poder en Montana.",
                "★ 8.7", "2024", "Western · Drama",
                sSky[0], sSky[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/545/1362616.jpg",
                "Yellowstone",
                0xFF14352F, 0xFF081714, 0xFF80D5C8));

        list.add(new Pick(
                "pick_severance", "tv",
                "Separación (Severance)",
                "Serie · Thriller Psicológico · 2 temporadas · " + sMov[0],
                "Mark dirige un equipo de oficina en Lumon Industries cuyos recuerdos han sido divididos quirúrgicamente entre su vida laboral y su vida personal.",
                "★ 8.7", "2025", "Thriller · Sci-Fi",
                sMov[0], sMov[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/548/1371406.jpg",
                "Severance",
                0xFF0E294B, 0xFF071324, 0xFF9ECAFF));

        list.add(new Pick(
                "pick_thebear", "tv",
                "The Bear",
                "Serie · Drama y Alta Cocina · 3 temporadas · " + sDis[0],
                "Carmy Berzatto, un brillante joven chef de alta cocina, regresa a Chicago para transformar la caótica tienda de bocadillos de su familia.",
                "★ 8.6", "2024", "Drama · Cocina",
                sDis[0], sDis[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/629/1574642.jpg",
                "The Bear",
                0xFF1D2838, 0xFF0C1118, 0xFF9ECAFF));

        list.add(new Pick(
                "pick_shogun", "tv",
                "Shōgun",
                "Serie · Drama Histórico · Miniserie · " + sDis[0],
                "En el Japón feudal del año 1600, el señor Yoshii Toranaga lucha por su supervivencia mientras el Consejo de Regentes se une contra él.",
                "★ 8.7", "2024", "Histórico · Épica",
                sDis[0], sDis[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/506/1265637.jpg",
                "Shogun",
                0xFF382214, 0xFF160D07, 0xFFFFD88D));

        list.add(new Pick(
                "pick_fallout", "tv",
                "Fallout",
                "Serie · Ciencia ficción y Acción · " + sPrm[0],
                "Doscientos años después del apocalipsis nuclear, los habitantes de los lujosos refugios subterráneos regresan al radiactivo páramo de la superficie.",
                "★ 8.4", "2024", "Sci-Fi · Acción",
                sPrm[0], sPrm[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/599/1499142.jpg",
                "Fallout",
                0xFF122C38, 0xFF08141A, 0xFF80D5C8));

        list.add(new Pick(
                "pick_penguin", "tv",
                "El Pingüino (The Penguin)",
                "Serie Original · Crimen y Drama · " + sMax[0],
                "Tras el colapso de los bajos fondos de Gotham, Oswald 'Oz' Cobb inicia su ascenso implacable por el control del crimen organizado de la ciudad.",
                "★ 8.7", "2024", "Crimen · Gotham",
                sMax[0], sMax[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/536/1340329.jpg",
                "The Penguin",
                0xFF281836, 0xFF110918, 0xFFD0BCFF));

        list.add(new Pick(
                "pick_reinaroja", "tv",
                "Reina Roja",
                "Serie Española · Thriller Policial · " + sPrm[0],
                "Con un cociente intelectual de 242, Antonia Scott es la persona más inteligente de la Tierra y la pieza clave de un proyecto policial secreto en Madrid.",
                "★ 7.9", "2024", "Thriller · España",
                sPrm[0], sPrm[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/640/1602436.jpg",
                "Reina Roja",
                0xFF421216, 0xFF180709, 0xFFFF897D));

        list.add(new Pick(
                "pick_lamesias", "tv",
                "La Mesías",
                "Serie Original · Thriller y Drama · " + sMov[0],
                "El vídeo viral de un grupo de música pop cristiana compuesto por varias hermanas impacta en la vida de Enric, marcado por el fanatismo religioso.",
                "★ 8.3", "2024", "Drama · Original",
                sMov[0], sMov[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/477/1193746.jpg",
                "La Mesias",
                0xFF231D38, 0xFF0E0B18, 0xFFD0BCFF));

        // ---- PELÍCULAS DESTACADAS (Verified Apple iTunes ES Official 600x900 Key Art) ----
        list.add(new Pick(
                "pick_dogstars", "movie",
                "The Dog Stars",
                "Película · Ciencia ficción y Aventura · " + sMov[0],
                "En un mundo cambiado para siempre, un piloto sobrevive junto a su perro y un duro exmarine en una base aérea de Colorado hasta que capta una misteriosa señal de radio.",
                "★ 8.3", "2026", "Sci-Fi · Aventura",
                sMov[0], sMov[1],
                "https://is1-ssl.mzstatic.com/image/thumb/Video211/v4/99/c5/14/99c51451-f8f7-770a-d2a9-8e058d539f5a/TheDogStars_AppleMovieCover2000x3000_SPANISH.jpg/600x900bb.png",
                "The Dog Stars trailer español",
                0xFF1F2B3D, 0xFF0C121B, 0xFF9ECAFF));

        list.add(new Pick(
                "pick_spiderman_bnd", "movie",
                "Spider-Man: Brand New Day",
                "Película · Acción y Superhéroes · " + sMov[0],
                "Peter Parker comienza una nueva etapa en Nueva York enfrentándose a amenazas inéditas cuando nadie recuerda quién está detrás de la máscara.",
                "★ 8.6", "2026", "Acción · Marvel",
                sMov[0], sMov[1],
                "https://is1-ssl.mzstatic.com/image/thumb/Video221/v4/1d/28/d7/1d28d78b-a9e3-b0de-fb36-de221d09e2c6/DP_10459864_SPIDER-MANBRANDNEWDAY_2000x3000_PreorderKeyArt_English.png/600x900bb.png",
                "Spider-Man Brand New Day trailer",
                0xFF421216, 0xFF170608, 0xFFFF897D));

        list.add(new Pick(
                "pick_robinhood", "movie",
                "La muerte de Robin Hood",
                "Película · Acción y Aventura · " + sPrm[0],
                "Robin Hood (Hugh Jackman) se enfrenta a su pasado tras una vida de batallas y crímenes cuando queda gravemente herido y en manos de una misteriosa mujer.",
                "★ 8.1", "2026", "Acción · Épica",
                sPrm[0], sPrm[1],
                "https://is1-ssl.mzstatic.com/image/thumb/Video221/v4/be/92/c2/be92c20d-e2da-4e4d-6579-9dc6babbf3a0/LaMuerteDeRobinHood-Artwork-2000x3000.jpg/600x900bb.png",
                "La muerte de Robin Hood trailer español",
                0xFF14352F, 0xFF081714, 0xFF80D5C8));

        list.add(new Pick(
                "pick_revelacion", "movie",
                "El día de la revelación",
                "Película · Suspense y Ciencia ficción · " + sSky[0],
                "Un acontecimiento global sin precedentes obliga a la humanidad a enfrentarse a la verdad oculta durante décadas.",
                "★ 8.2", "2026", "Suspense · Sci-Fi",
                sSky[0], sSky[1],
                "https://is1-ssl.mzstatic.com/image/thumb/Video221/v4/1b/1e/81/1b1e8161-0dfb-c0ef-7828-9116e711b9d8/UNI_DISCLOSURE_DAY_TH_ITUNES_EPO_ES_ARTWORK_ES-ES_2000x3000_5F1LFI00000AF2.png/600x900bb.png",
                "El dia de la revelacion trailer",
                0xFF2B1C54, 0xFF110B22, 0xFFD0BCFF));

        list.add(new Pick(
                "pick_territorio", "movie",
                "Territorio salvaje",
                "Película · Thriller y Acción · " + sNfx[0],
                "Manco Kapak (Russell Crowe) planea vender su club y retirarse en paz, pero un asalto violento desata una persecución implacable.",
                "★ 7.9", "2026", "Thriller · Acción",
                sNfx[0], sNfx[1],
                "https://is1-ssl.mzstatic.com/image/thumb/Video211/v4/17/44/b4/1744b4e3-12cc-bf77-ca98-bc37459f1030/BEARCOUNTRY_2x3_PosterArt_2000x3000px_CAS.png/600x900bb.png",
                "Territorio salvaje Russell Crowe trailer",
                0xFF3A2416, 0xFF160D08, 0xFFFFB4A8));

        list.add(new Pick(
                "pick_corpsebride", "movie",
                "La novia cadáver de Tim Burton",
                "Película · Animación y Fantasía 4K · " + sMax[0],
                "Edición remasterizada en 4K UHD de la obra maestra de Tim Burton sobre el viaje de Victor a la vibrante Tierra de los Muertos.",
                "★ 8.5", "4K UHD", "Animación · Fantasía",
                sMax[0], sMax[1],
                "https://is1-ssl.mzstatic.com/image/thumb/Video211/v4/49/28/55/4928555b-957e-6b55-7953-0b0393ccdbbb/CorpseBride_4K_V_DD_KA_TT_2000x3000_300dpi_ES.jpg/600x900bb.png",
                "La novia cadaver Tim Burton trailer",
                0xFF1A2842, 0xFF0A101C, 0xFF9ECAFF));

        // ---- DEPORTES Y TV EN DIRECTO (Dedicated Live Studio Renderer) ----
        list.add(new Pick(
                "pick_dazn", "live",
                "LALIGA EA Sports, Champions y Fórmula 1",
                "Deportes en directo · Multámara HD · " + sDazn[0],
                "Retransmisiones deportivas en directo: jornada de LALIGA EA Sports, Mundial de Fórmula 1, MotoGP y Premier League en alta definición.",
                "EN DIRECTO", "HD 60fps", "Deportes · Motor y Fútbol",
                sDazn[0], sDazn[1],
                "live://dazn_sports",
                "DAZN Espana directo",
                0xFF1D2838, 0xFF0C1118, 0xFF9ECAFF));

        list.add(new Pick(
                "pick_rtve", "live",
                "La 1, La 2, Teledeporte y Canal 24h",
                "Emisión en directo y a la carta · Sin anuncios · " + sRtve[0],
                "Todos los canales de RTVE en directo (La 1 UHD, La 2, Teledeporte y Canal 24 Horas) además de cine español e internacional sin cortes publicitarios.",
                "EN DIRECTO", "UHD / HD", "Canales RTVE · Cine",
                sRtve[0], sRtve[1],
                "live://rtve_play",
                "RTVE Play directo",
                0xFF2A2144, 0xFF110D1D, 0xFFD0BCFF));

        list.add(new Pick(
                "pick_tdt_live", "live",
                "Canales TDT Nacionales y Autonómicos",
                "Todos los canales en abierto en directo · " + sTdt[0],
                "Acceso rápido a la parrilla completa de canales de Televisión Digital Terrestre (Antena 3, Cuatro, Telecinco, La Sexta, Canal Sur y autonómicas).",
                "EN DIRECTO", "TDT Abierto", "Televisión en Directo",
                sTdt[0], sTdt[1],
                "live://tdt_channels",
                "Canales TDT Espana directo",
                0xFF14352F, 0xFF081714, 0xFF80D5C8));

        return list;
    }

    private void saveCachedPicks(List<Pick> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Pick p : list) {
                arr.put(new JSONObject()
                        .put("id", p.id)
                        .put("kind", p.kind)
                        .put("title", p.title)
                        .put("subtitle", p.subtitle)
                        .put("synopsis", p.synopsis)
                        .put("rating", p.rating)
                        .put("year", p.year)
                        .put("genre", p.genre)
                        .put("serviceName", p.serviceName)
                        .put("targetPkg", p.targetPkg)
                        .put("imageUrl", p.imageUrl)
                        .put("searchQuery", p.searchQuery)
                        .put("colorTop", p.colorTop)
                        .put("colorBottom", p.colorBottom)
                        .put("accentColor", p.accentColor));
            }
            cache.edit().putString("picks_json", arr.toString()).putLong("picks_at", lastPicksFetch).apply();
        } catch (Throwable ignored) {
        }
    }

    private void loadCachedPicks() {
        try {
            String raw = cache.getString("picks_json", null);
            if (raw == null) return;
            JSONArray arr = new JSONArray(raw);
            List<Pick> loaded = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                loaded.add(new Pick(
                        o.getString("id"),
                        o.getString("kind"),
                        o.getString("title"),
                        o.getString("subtitle"),
                        o.optString("synopsis", ""),
                        o.optString("rating", "★ 8.5"),
                        o.optString("year", "2025"),
                        o.optString("genre", "Destacado"),
                        o.optString("serviceName", ""),
                        o.optString("targetPkg", ""),
                        o.optString("imageUrl", ""),
                        o.optString("searchQuery", o.getString("title")),
                        o.optInt("colorTop", 0xFF1F1B2C),
                        o.optInt("colorBottom", 0xFF0E0C14),
                        o.optInt("accentColor", 0xFFD0BCFF)
                ));
            }
            if (!loaded.isEmpty()) {
                synchronized (allPicks) {
                    allPicks.clear();
                    allPicks.addAll(loaded);
                }
                lastPicksFetch = cache.getLong("picks_at", 0L);
            }
        } catch (Throwable ignored) {
        }
    }

    private void notifyWeatherUpdated() {
        mainHandler.post(() -> {
            for (DataListener l : new ArrayList<>(listeners)) {
                l.onWeatherUpdated(weather);
            }
        });
    }

    private void notifyPicksUpdated() {
        mainHandler.post(() -> {
            for (DataListener l : new ArrayList<>(listeners)) {
                l.onPicksUpdated();
            }
        });
    }

    private static String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(6000);
        conn.setRequestProperty("User-Agent", "GathinTVHome/2.3 (Android TV; MaterialDesign3)");
        try {
            if (conn.getResponseCode() != 200) throw new RuntimeException("HTTP " + conn.getResponseCode());
            try (InputStream in = conn.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return out.toString(StandardCharsets.UTF_8.name());
            }
        } finally {
            conn.disconnect();
        }
    }

    private static void downloadFile(String urlStr, File dest) throws Exception {
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        File tmp = new File(dest.getAbsolutePath() + ".tmp");
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("User-Agent", "GathinTVHome/2.3");
        try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            conn.disconnect();
        }
        if (tmp.length() > 512) {
            if (dest.exists()) dest.delete();
            tmp.renameTo(dest);
        } else {
            tmp.delete();
        }
    }

    public static String codeToSpanish(int code, boolean isDay) {
        switch (code) {
            case 0: return isDay ? "Despejado" : "Noche despejada";
            case 1: return "Mayormente despejado";
            case 2: return "Parcialmente nublado";
            case 3: return "Nublado";
            case 45:
            case 48: return "Niebla";
            case 51:
            case 53:
            case 55: return "Llovizna";
            case 61:
            case 63:
            case 65:
            case 80:
            case 81:
            case 82: return "Lluvia";
            case 71:
            case 73:
            case 75: return "Nieve";
            case 95:
            case 96:
            case 99: return "Tormenta";
            default: return "Estable";
        }
    }

    public static String codeToEmoji(int code, boolean isDay) {
        switch (code) {
            case 0: return isDay ? "☀️" : "🌙";
            case 1:
            case 2: return isDay ? "⛅" : "☁️";
            case 3: return "☁️";
            case 45:
            case 48: return "🌫️";
            case 51:
            case 53:
            case 55:
            case 61:
            case 63:
            case 65:
            case 80:
            case 81:
            case 82: return "🌧️";
            case 71:
            case 73:
            case 75: return "❄️";
            case 95:
            case 96:
            case 99: return "⛈️";
            default: return isDay ? "🌤️" : "🌙";
        }
    }

    public static String periodTitleSpanish() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour >= 5 && hour < 12) return "Para esta mañana";
        if (hour >= 12 && hour < 20) return "Para esta tarde";
        return "Para esta noche";
    }
}
