package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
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
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Free My TV + Material Design 3 Data Engine for Adra, Almería (Spain) & Trending Streaming Picks.
 * - Weather & Sunrise/Sunset: Open-Meteo API (zero API key required, cached in SharedPreferences).
 * - Trending Picks ("Explorar", "Películas", "Series"): Live iTunes ES Top Movies + TVMaze Top Streaming Shows
 *   + Curated Spanish Streaming Catalog mapped directly to installed TV apps (Movistar Plus+, Netflix, Max,
 *   Prime Video, SkyShowtime, Disney+, RTVE Play, Atresplayer, Pluto TV, DAZN, Stremio, Plex).
 */
public final class FreeMyTvRepository {

    public interface DataListener {
        void onWeatherUpdated(WeatherInfo weather);
        void onPicksUpdated();
    }

    public static final String PREFS_CACHE = "fmtv_m3_cache";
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
        public final String kind; // "movie" or "tv"
        public final String title;
        public final String subtitle; // e.g. "Serie · Ciencia ficción · 2 temporadas · Movistar Plus+"
        public final String serviceName;
        public final String targetPkg;
        public final String imageUrl;
        public final int colorTop;
        public final int colorBottom;
        public final int accentColor;

        public Pick(String id, String kind, String title, String subtitle, String serviceName,
                    String targetPkg, String imageUrl, int colorTop, int colorBottom, int accentColor) {
            this.id = id;
            this.kind = kind;
            this.title = title;
            this.subtitle = subtitle;
            this.serviceName = serviceName;
            this.targetPkg = targetPkg;
            this.imageUrl = imageUrl;
            this.colorTop = colorTop;
            this.colorBottom = colorBottom;
            this.accentColor = accentColor;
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
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<DataListener> listeners = new ArrayList<>();
    private final Map<String, Bitmap> cardBitmaps = new ConcurrentHashMap<>();

    private volatile WeatherInfo weather = new WeatherInfo();
    private volatile long lastWeatherFetch = 0L;
    private volatile long lastPicksFetch = 0L;
    private volatile boolean fetchingWeather = false;
    private volatile boolean fetchingPicks = false;

    private final List<Pick> allPicks = Collections.synchronizedList(new ArrayList<>());

    private FreeMyTvRepository(Context context) {
        this.context = context;
        this.cache = context.getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE);
        seedCuratedPicks();
        loadCachedWeather();
        loadCachedPicks();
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
        for (Pick p : source) {
            if (tab == TAB_MOVIES && !"movie".equals(p.kind)) continue;
            if (tab == TAB_SHOWS && !"tv".equals(p.kind)) continue;
            if (tab == TAB_LIVE && !"live".equals(p.kind)) continue;
            if (tab == TAB_EXPLORE && "live".equals(p.kind)) continue;
            filtered.add(p);
        }
        if (filtered.isEmpty()) filtered = source;

        // Rotate 3 picks per hour so the billboard feels alive like free-my-tv
        int hourSlot = (int) ((System.currentTimeMillis() / 3_600_000L) % Math.max(1, filtered.size()));
        List<Pick> result = new ArrayList<>(3);
        for (int i = 0; i < Math.min(3, filtered.size()); i++) {
            result.add(filtered.get((hourSlot + i) % filtered.size()));
        }
        return result;
    }

    public Bitmap getCardBitmap(Pick pick, int targetW, int targetH) {
        if (pick == null) return null;
        String key = pick.id + "_" + targetW + "x" + targetH;
        Bitmap cached = cardBitmaps.get(key);
        if (cached != null && !cached.isRecycled()) return cached;

        // Check disk cache
        File diskFile = new File(new File(context.getCacheDir(), "fmtv_cards"), pick.id + ".jpg");
        if (diskFile.isFile() && diskFile.length() > 512) {
            Bitmap decoded = decodeScaledCard(diskFile, targetW, targetH, pick);
            if (decoded != null) {
                cardBitmaps.put(key, decoded);
                return decoded;
            }
        }

        // Generate procedural Material 3 cinematic artwork immediately while downloading real artwork in background
        Bitmap fallback = renderProceduralCard(pick, targetW, targetH);
        cardBitmaps.put(key, fallback);

        if (pick.imageUrl != null && !pick.imageUrl.isEmpty()) {
            executor.execute(() -> {
                try {
                    if (!diskFile.isFile() || diskFile.length() <= 512) {
                        downloadFile(pick.imageUrl, diskFile);
                    }
                    if (diskFile.isFile() && diskFile.length() > 512) {
                        Bitmap realBmp = decodeScaledCard(diskFile, targetW, targetH, pick);
                        if (realBmp != null) {
                            cardBitmaps.put(key, realBmp);
                            notifyPicksUpdated();
                        }
                    }
                } catch (Throwable ignored) {
                }
            });
        }
        return fallback;
    }

    private Bitmap decodeScaledCard(File file, int targetW, int targetH, Pick pick) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            int sample = 1;
            while (opts.outWidth / (sample * 2) >= targetW && opts.outHeight / (sample * 2) >= targetH) {
                sample *= 2;
            }
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap raw = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            if (raw == null) return null;

            Bitmap out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565);
            Canvas c = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

            // Center-crop scale
            float scale = Math.max((float) targetW / raw.getWidth(), (float) targetH / raw.getHeight());
            float sw = raw.getWidth() * scale;
            float sh = raw.getHeight() * scale;
            float dx = (targetW - sw) * 0.5f;
            float dy = (targetH - sh) * 0.35f; // keep faces near upper third
            android.graphics.RectF dst = new android.graphics.RectF(dx, dy, dx + sw, dy + sh);
            c.drawBitmap(raw, null, dst, p);
            raw.recycle();

            // Subtle Material 3 bottom vignette + service badge pill
            drawCardOverlayBadge(c, targetW, targetH, pick);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap renderProceduralCard(Pick pick, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(Math.max(16, w), Math.max(16, h), Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

        p.setShader(new LinearGradient(0, 0, w, h,
                pick.colorTop, pick.colorBottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.78f, h * 0.24f, w * 0.65f,
                new int[]{(0x88 << 24) | (pick.accentColor & 0x00FFFFFF), 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        drawCardOverlayBadge(c, w, h, pick);
        return bmp;
    }

    private void drawCardOverlayBadge(Canvas c, int w, int h, Pick pick) {
        Paint scrim = new Paint(Paint.ANTI_ALIAS_FLAG);
        scrim.setShader(new LinearGradient(0, h * 0.45f, 0, h,
                new int[]{0x00000000, 0x8808070C, 0xE608070C},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.45f, w, h, scrim);

        // Service pill in top-left corner
        if (pick.serviceName != null && !pick.serviceName.isEmpty()) {
            Paint badgeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            badgeBg.setColor(0xD9141218);
            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setColor(0xFFF5F5F7);
            textPaint.setTextSize(Math.max(11f, h * 0.064f));
            textPaint.setFakeBoldText(true);
            String label = pick.serviceName.toUpperCase(Locale.ROOT);
            float tw = textPaint.measureText(label);
            float padX = h * 0.06f;
            float padY = h * 0.032f;
            float left = h * 0.08f;
            float top = h * 0.075f;
            float right = left + tw + padX * 2.4f;
            float bottom = top + textPaint.getTextSize() + padY * 2;
            android.graphics.RectF r = new android.graphics.RectF(left, top, right, bottom);
            c.drawRoundRect(r, bottom - top, bottom - top, badgeBg);

            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(0xFF000000 | (pick.accentColor & 0x00FFFFFF));
            c.drawCircle(left + padX * 0.75f, r.centerY(), h * 0.018f, dot);
            c.drawText(label, left + padX * 1.45f, r.centerY() + textPaint.getTextSize() * 0.35f, textPaint);
        }
    }

    public void refreshIfNeeded() {
        long now = System.currentTimeMillis();
        if (!fetchingWeather && (now - lastWeatherFetch > 25 * 60_000L || !weather.valid)) {
            fetchingWeather = true;
            executor.execute(this::fetchWeatherSync);
        }
        if (!fetchingPicks && (now - lastPicksFetch > 3 * 3600_000L)) {
            fetchingPicks = true;
            executor.execute(this::fetchLivePicksSync);
        }
    }

    private void fetchWeatherSync() {
        try {
            SharedPreferences settings = context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
            String city = settings.getString(KEY_CITY_NAME, DEFAULT_CITY);
            String lat = settings.getString(KEY_CITY_LAT, DEFAULT_LAT);
            String lon = settings.getString(KEY_CITY_LON, DEFAULT_LON);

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
            // 1. Fetch Spain Top Movies from iTunes ES RSS JSON (no API key needed)
            try {
                String itunesJson = httpGet("https://itunes.apple.com/es/rss/topmovies/limit=8/json");
                JSONObject root = new JSONObject(itunesJson);
                JSONArray entries = root.getJSONObject("feed").optJSONArray("entry");
                String[] movieApps = preferredInstalledService("movie");
                for (int i = 0; entries != null && i < entries.length() && i < 6; i++) {
                    JSONObject e = entries.getJSONObject(i);
                    String title = e.getJSONObject("im:name").optString("label", "");
                    String genre = e.has("category") ? e.getJSONObject("category").getJSONObject("attributes").optString("label", "Película") : "Película";
                    JSONArray imgs = e.optJSONArray("im:image");
                    String imgUrl = (imgs != null && imgs.length() > 0) ? imgs.getJSONObject(imgs.length() - 1).optString("label", "") : "";
                    if (!imgUrl.isEmpty()) {
                        // Upgrade iTunes artwork resolution to 800x450 HD
                        imgUrl = imgUrl.replaceAll("/\\d+x\\d+bb\\.", "/800x450bb.");
                    }
                    if (!title.isEmpty()) {
                        merged.add(new Pick(
                                "itunes_m_" + i,
                                "movie",
                                title,
                                "Película · " + genre + " · Tendencias España · " + movieApps[0],
                                movieApps[0],
                                movieApps[1],
                                imgUrl,
                                0xFF1F1B2C, 0xFF0E0C14, 0xFFD0BCFF
                        ));
                    }
                }
            } catch (Throwable ignored) {
            }

            // 2. Append rich curated picks for Spain's top streaming platforms installed on the TV
            merged.addAll(buildCuratedList());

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

    private String[] preferredInstalledService(String kind) {
        PackageManager pm = context.getPackageManager();
        String[][] candidates = "movie".equals(kind) ? new String[][]{
                {"Movistar Plus+", "com.movistarplus.androidtv"},
                {"Netflix", "com.netflix.ninja"},
                {"Max", "com.hbo_android_tv"},
                {"Prime Video", "com.amazon.amazonvideo.livingroom"},
                {"SkyShowtime", "com.skyshowtime.skyshowtime.google"},
                {"Stremio", "com.stremio.one"}
        } : new String[][]{
                {"Movistar Plus+", "com.movistarplus.androidtv"},
                {"Max", "com.hbo_android_tv"},
                {"Netflix", "com.netflix.ninja"},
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
        List<Pick> list = new ArrayList<>();
        String[] sMax = resolveService("Max", "com.hbo_android_tv", "tv");
        String[] sMov = resolveService("Movistar Plus+", "com.movistarplus.androidtv", "tv");
        String[] sSky = resolveService("SkyShowtime", "com.skyshowtime.skyshowtime.google", "tv");
        String[] sNfx = resolveService("Netflix", "com.netflix.ninja", "tv");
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

        list.add(new Pick(
                "pick_tlou", "tv",
                "The Last of Us",
                "Serie · Drama y Ciencia ficción · 2 temporadas · " + sMax[0],
                sMax[0], sMax[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/444/1110802.jpg",
                0xFF2B1C54, 0xFF110B22, 0xFFB69DF8));
        list.add(new Pick(
                "pick_quien", "tv",
                "Querer",
                "Serie Original · Drama · 1 temporada · " + sMov[0],
                sMov[0], sMov[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/540/1351908.jpg",
                0xFF0E294B, 0xFF071324, 0xFF5AB4FF));
        list.add(new Pick(
                "pick_dune2", "movie",
                "Dune: Parte Dos",
                "Película · Ciencia ficción y Aventura · 2 h 46 min · " + sMov[0],
                sMov[0], sMov[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/542/1355422.jpg",
                0xFF4A2816, 0xFF1A0E08, 0xFFFFB4A8));
        list.add(new Pick(
                "pick_severance", "tv",
                "Yellowstone",
                "Serie · Drama y Western · 5 temporadas · " + sSky[0],
                sSky[0], sSky[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/432/1080886.jpg",
                0xFF14352F, 0xFF081714, 0xFF80D5C8));
        list.add(new Pick(
                "pick_stranger", "tv",
                "Stranger Things",
                "Serie · Ciencia ficción y Fantasía · 5 temporadas · " + sNfx[0],
                sNfx[0], sNfx[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/413/1034988.jpg",
                0xFF421216, 0xFF170608, 0xFFFF897D));
        list.add(new Pick(
                "pick_hod", "tv",
                "La Casa del Dragón",
                "Serie · Fantasía y Acción · 2 temporadas · " + sMax[0],
                sMax[0], sMax[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/521/1304459.jpg",
                0xFF3A1E1A, 0xFF160B09, 0xFFFFB4A8));
        list.add(new Pick(
                "pick_dazn", "live",
                "LALIGA EA Sports, Champions y Fórmula 1",
                "Deportes en directo · Alta Definición · " + sDazn[0],
                sDazn[0], sDazn[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/48/122213.jpg",
                0xFF1D2838, 0xFF0C1118, 0xFF9ECAFF));
        list.add(new Pick(
                "pick_rtve", "live",
                "La 1, Teledeporte y Cine en Directo",
                "Emisión en directo y a la carta · Sin anuncios · " + sRtve[0],
                sRtve[0], sRtve[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/501/1253511.jpg",
                0xFF2A2144, 0xFF110D1D, 0xFFD0BCFF));
        list.add(new Pick(
                "pick_tdt_live", "live",
                "Canales TDT y Televisión en Abierto",
                "Todos los canales en directo · " + sTdt[0],
                sTdt[0], sTdt[1],
                "https://static.tvmaze.com/uploads/images/original_untouched/413/1034988.jpg",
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
                        .put("serviceName", p.serviceName)
                        .put("targetPkg", p.targetPkg)
                        .put("imageUrl", p.imageUrl)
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
                        o.optString("serviceName", ""),
                        o.optString("targetPkg", ""),
                        o.optString("imageUrl", ""),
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
        conn.setRequestProperty("User-Agent", "GathinTVHome/2.0 (Android TV; MaterialDesign3)");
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
        conn.setRequestProperty("User-Agent", "GathinTVHome/2.0");
        try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            conn.disconnect();
        }
        if (tmp.length() > 512) {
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
