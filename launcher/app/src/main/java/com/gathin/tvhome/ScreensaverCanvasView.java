package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Multi-Screensaver Gallery Engine for ClockActivity (CleanYourTV v3.5 Add-ons Integration).
 * Modes:
 *  0 = Reloj M3 Clásico (handled by ClockScene)
 *  1 = Lluvia Matrix (digital-rain)
 *  2 = Synthwave 80s (neon-dream)
 *  3 = Estanque de Peces Koi (koi-pond)
 *  4 = Noticias y Clima en Vivo (news-screensaver)
 *  5 = Marco de Fotos (photo-prints)
 *
 * Tuned for 20-24fps Mali GPU efficiency with pre-allocated Paint/geometry buffers.
 */
public class ScreensaverCanvasView extends View {

    public static final int MODE_CLOCK = 0;
    public static final int MODE_MATRIX = 1;
    public static final int MODE_SYNTHWAVE = 2;
    public static final int MODE_KOI = 3;
    public static final int MODE_NEWS = 4;
    public static final int MODE_PHOTOS = 5;
    public static final int MODE_COUNT = 6;

    public static final String[] MODE_LABELS = {
            "🕒 Reloj Material 3 Clásico",
            "💻 Lluvia Matrix (Digital Rain)",
            "🌆 Synthwave 80s (Neon Dream)",
            "🐟 Estanque de Peces Koi",
            "📰 Noticias y Clima en Vivo",
            "🖼️ Marco de Fotos (Photo Prints)"
    };

    private static final long FRAME_MS = 45L; // ~22 fps: silky and Mali-friendly
    private static final String MATRIX_CHARS = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZアイウエオカキクケコサシスセソ";
    private static final int[][] PHOTO_FALLBACK_PALETTES = {
            {0xFF1A2A6C, 0xFFB21F1F},
            {0xFF134E5E, 0xFF71B280},
            {0xFF3A1C71, 0xFFD76D77}
    };

    private static final ExecutorService IO_POOL = Executors.newSingleThreadExecutor();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect = new RectF();
    private final char[] singleChar = new char[1];

    // Pre-allocated shaders (rebuilt only in onSizeChanged)
    private LinearGradient synthSkyGradient;
    private LinearGradient synthSunGradient;
    private LinearGradient koiWaterGradient;
    private LinearGradient newsBgGradient;
    private final LinearGradient[] photoFallbackGradients = new LinearGradient[PHOTO_FALLBACK_PALETTES.length];

    private int mode = MODE_CLOCK;
    private boolean running = false;
    private float phase = 0f;
    private int accentColor = 0xFFD0BCFF;

    // Matrix state
    private float[] rainY;
    private float[] rainSpeed;
    private int[] rainLen;
    private int rainCols;
    private float rainStep;

    // Synthwave stars
    private final float[] starX = new float[48];
    private final float[] starY = new float[48];
    private final float[] starR = new float[48];

    // Koi fish & ripples
    private final float[] koiX = new float[7];
    private final float[] koiY = new float[7];
    private final float[] koiAngle = new float[7];
    private final float[] koiSpeed = new float[7];
    private final float[] koiSize = new float[7];
    private final int[] koiColor = {
            0xFFFF6D3B, 0xFFF5F5F5, 0xFFFFB74D, 0xFFE64A19, 0xFFFFE082, 0xFFFF8A65, 0xFFFFFFFF
    };
    private float rippleX = 0.5f, rippleY = 0.5f, rippleR = 0f;

    // News headlines
    private final List<String> headlines = new ArrayList<>();
    private boolean newsLoaded = false;
    private int newsIndex = 0;
    private long lastNewsSwitch = 0L;

    // Photo prints
    private final List<File> photoFiles = new ArrayList<>();
    private Bitmap currentPhoto;
    private int photoIndex = 0;
    private long lastPhotoSwitch = 0L;
    private boolean photosScanned = false;

    private final Runnable frameLoop = new Runnable() {
        @Override
        public void run() {
            if (!running || mode == MODE_CLOCK) return;
            stepSimulation();
            invalidate();
            handler.postDelayed(this, FRAME_MS);
        }
    };

    public ScreensaverCanvasView(Context context) {
        super(context);
        init(context);
    }

    public ScreensaverCanvasView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context ctx) {
        accentColor = MaterialThemeHelper.getPalette(ctx).primaryAccent;
        for (int i = 0; i < starX.length; i++) {
            starX[i] = rnd.nextFloat();
            starY[i] = rnd.nextFloat() * 0.52f;
            starR[i] = 1f + rnd.nextFloat() * 2.2f;
        }
        for (int i = 0; i < koiX.length; i++) {
            koiX[i] = 0.15f + rnd.nextFloat() * 0.7f;
            koiY[i] = 0.15f + rnd.nextFloat() * 0.7f;
            koiAngle[i] = rnd.nextFloat() * (float) (Math.PI * 2.0);
            koiSpeed[i] = 0.0016f + rnd.nextFloat() * 0.0014f;
            koiSize[i] = 24f + rnd.nextFloat() * 18f;
        }
        seedDefaultHeadlines();
    }

    private void seedDefaultHeadlines() {
        headlines.clear();
        headlines.add("Aura TV Home v" + OtaUpdater.getInstalledVersionName(getContext()) + " · Material Design 3 y TV Aura activos");
        headlines.add("Pulsa ◀ Izquierda o ▶ Derecha para cambiar de salvapantallas en vivo");
        headlines.add("Protección ocular nocturna y optimización de memoria listos en tu Xiaomi TV");
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int newMode) {
        int clamped = ((newMode % MODE_COUNT) + MODE_COUNT) % MODE_COUNT;
        this.mode = clamped;
        this.phase = 0f;
        if (clamped == MODE_CLOCK) {
            setVisibility(GONE);
            handler.removeCallbacks(frameLoop);
        } else {
            setVisibility(VISIBLE);
            if (clamped == MODE_NEWS && !newsLoaded) {
                fetchNewsAsync();
            } else if (clamped == MODE_PHOTOS) {
                if (!photosScanned) {
                    scanPhotosAsync();
                } else if (currentPhoto == null && !photoFiles.isEmpty()) {
                    decodeNextPhotoAsync();
                }
            }
            if (running) {
                handler.removeCallbacks(frameLoop);
                handler.post(frameLoop);
            }
            invalidate();
        }
    }

    public void start() {
        running = true;
        if (mode != MODE_CLOCK) {
            if (mode == MODE_PHOTOS && currentPhoto == null) {
                if (!photosScanned) {
                    scanPhotosAsync();
                } else if (!photoFiles.isEmpty()) {
                    decodeNextPhotoAsync();
                }
            }
            handler.removeCallbacks(frameLoop);
            handler.post(frameLoop);
        }
    }

    public void stop() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        releaseCurrentPhoto();
    }

    private void releaseCurrentPhoto() {
        if (currentPhoto != null) {
            if (!currentPhoto.isRecycled()) {
                currentPhoto.recycle();
            }
            currentPhoto = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        rainStep = Math.max(18f, w / 46f);
        rainCols = Math.max(10, (int) (w / rainStep) + 1);
        rainY = new float[rainCols];
        rainSpeed = new float[rainCols];
        rainLen = new int[rainCols];
        for (int i = 0; i < rainCols; i++) {
            rainY[i] = rnd.nextFloat() * h;
            rainSpeed[i] = rainStep * (0.35f + rnd.nextFloat() * 0.65f);
            rainLen[i] = 6 + rnd.nextInt(10);
        }

        float horizon = h * 0.56f;
        synthSkyGradient = new LinearGradient(0, 0, 0, horizon,
                new int[]{0xFF090518, 0xFF210B3B, 0xFF561354},
                new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP);

        float sunR = h * 0.22f;
        float sunCx = w * 0.5f;
        float sunCy = horizon - sunR * 0.22f;
        synthSunGradient = new LinearGradient(sunCx, sunCy - sunR, sunCx, sunCy + sunR,
                0xFFFFD54F, 0xFFFF2E93, Shader.TileMode.CLAMP);

        koiWaterGradient = new LinearGradient(0, 0, w, h,
                0xFF061B24, 0xFF0A2A2F, Shader.TileMode.CLAMP);

        newsBgGradient = new LinearGradient(0, 0, w, h,
                0xFF0E111A, 0xFF181426, Shader.TileMode.CLAMP);

        for (int i = 0; i < PHOTO_FALLBACK_PALETTES.length; i++) {
            photoFallbackGradients[i] = new LinearGradient(0, 0, w, h,
                    PHOTO_FALLBACK_PALETTES[i][0], PHOTO_FALLBACK_PALETTES[i][1], Shader.TileMode.CLAMP);
        }
    }

    private void stepSimulation() {
        phase += 0.04f;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (mode == MODE_MATRIX && rainY != null) {
            for (int i = 0; i < rainCols; i++) {
                rainY[i] += rainSpeed[i];
                if (rainY[i] - rainLen[i] * rainStep > h) {
                    rainY[i] = -rnd.nextFloat() * h * 0.4f;
                    rainSpeed[i] = rainStep * (0.35f + rnd.nextFloat() * 0.65f);
                }
            }
        } else if (mode == MODE_KOI) {
            for (int i = 0; i < koiX.length; i++) {
                koiAngle[i] += (rnd.nextFloat() - 0.5f) * 0.08f;
                koiX[i] += (float) Math.cos(koiAngle[i]) * koiSpeed[i];
                koiY[i] += (float) Math.sin(koiAngle[i]) * koiSpeed[i] * 1.45f;
                if (koiX[i] < 0.08f || koiX[i] > 0.92f) {
                    koiAngle[i] = (float) Math.PI - koiAngle[i];
                    koiX[i] = Math.max(0.08f, Math.min(0.92f, koiX[i]));
                }
                if (koiY[i] < 0.08f || koiY[i] > 0.92f) {
                    koiAngle[i] = -koiAngle[i];
                    koiY[i] = Math.max(0.08f, Math.min(0.92f, koiY[i]));
                }
            }
            rippleR += 1.6f;
            if (rippleR > Math.min(w, h) * 0.28f) {
                rippleR = 2f;
                rippleX = 0.15f + rnd.nextFloat() * 0.7f;
                rippleY = 0.2f + rnd.nextFloat() * 0.6f;
            }
        } else if (mode == MODE_NEWS) {
            long now = System.currentTimeMillis();
            if (now - lastNewsSwitch > 8000L && !headlines.isEmpty()) {
                newsIndex = (newsIndex + 1) % headlines.size();
                lastNewsSwitch = now;
            }
        } else if (mode == MODE_PHOTOS) {
            long now = System.currentTimeMillis();
            if (now - lastPhotoSwitch > 10_000L && !photoFiles.isEmpty()) {
                photoIndex = (photoIndex + 1) % photoFiles.size();
                lastPhotoSwitch = now;
                decodeNextPhotoAsync();
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        switch (mode) {
            case MODE_MATRIX:
                drawMatrix(canvas, w, h);
                break;
            case MODE_SYNTHWAVE:
                drawSynthwave(canvas, w, h);
                break;
            case MODE_KOI:
                drawKoiPond(canvas, w, h);
                break;
            case MODE_NEWS:
                drawNewsBoard(canvas, w, h);
                break;
            case MODE_PHOTOS:
                drawPhotoFrame(canvas, w, h);
                break;
            default:
                break;
        }
    }

    private void drawMatrix(Canvas c, int w, int h) {
        c.drawColor(0xFF040B06);
        if (rainY == null) return;
        textPaint.setTypeface(Typeface.MONOSPACE);
        textPaint.setTextSize(rainStep * 0.85f);
        for (int col = 0; col < rainCols; col++) {
            float x = col * rainStep;
            float headY = rainY[col];
            int len = rainLen[col];
            for (int k = 0; k < len; k++) {
                float y = headY - k * rainStep;
                if (y < -rainStep || y > h + rainStep) continue;
                int charIdx = Math.abs((col * 31 + (int) (y / rainStep) * 17 + (int) (phase * 3)) % MATRIX_CHARS.length());
                char ch = MATRIX_CHARS.charAt(charIdx);
                if (k == 0) {
                    textPaint.setColor(0xFFD8FFE4);
                } else {
                    int alpha = Math.max(20, 235 - (k * 215 / len));
                    textPaint.setColor((alpha << 24) | 0x002BE66F);
                }
                singleChar[0] = ch;
                c.drawText(singleChar, 0, 1, x, y, textPaint);
            }
        }
    }

    private void drawSynthwave(Canvas c, int w, int h) {
        float horizon = h * 0.56f;
        // Twilight gradient sky
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(synthSkyGradient);
        c.drawRect(0, 0, w, horizon, paint);
        paint.setShader(null);

        // Stars
        for (int i = 0; i < starX.length; i++) {
            int twinkle = 120 + (int) (110 * Math.sin(phase * 1.4f + i));
            paint.setColor((Math.max(40, Math.min(255, twinkle)) << 24) | 0x00FFFFFF);
            c.drawCircle(starX[i] * w, starY[i] * h, starR[i], paint);
        }

        // Retro striped sun
        float sunR = h * 0.22f;
        float sunCx = w * 0.5f;
        float sunCy = horizon - sunR * 0.22f;
        paint.setShader(synthSunGradient);
        c.drawCircle(sunCx, sunCy, sunR, paint);
        paint.setShader(null);

        // Horizontal sun scanlines
        paint.setColor(0xFF3A0F44);
        for (int s = 0; s < 6; s++) {
            float sy = sunCy + sunR * (0.12f + s * 0.14f);
            float sh = Math.max(2f, s * 1.6f + 2f);
            c.drawRect(sunCx - sunR, sy, sunCx + sunR, sy + sh, paint);
        }

        // Ground dark base
        paint.setColor(0xFF0A061A);
        c.drawRect(0, horizon, w, h, paint);

        // Perspective neon grid
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(0xCCFF2E93);
        c.drawLine(0, horizon, w, horizon, paint);

        paint.setColor(0x9900F0FF);
        int vLines = 14;
        for (int i = -vLines; i <= vLines; i++) {
            float topX = w * 0.5f + i * (w * 0.045f);
            float botX = w * 0.5f + i * (w * 0.19f);
            c.drawLine(topX, horizon, botX, h, paint);
        }
        float scroll = (phase * 0.28f) % 1f;
        for (int row = 0; row < 10; row++) {
            float t = (row + scroll) / 10f;
            float y = horizon + (h - horizon) * (t * t);
            paint.setColor(((int) (60 + 180 * t) << 24) | 0x00FF2E93);
            c.drawLine(0, y, w, y, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawKoiPond(Canvas c, int w, int h) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(koiWaterGradient);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Soft water ripple
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        int rAlpha = Math.max(0, 120 - (int) (rippleR * 0.6f));
        paint.setColor((rAlpha << 24) | 0x0080D5C8);
        c.drawCircle(rippleX * w, rippleY * h, rippleR, paint);
        paint.setColor(((rAlpha / 2) << 24) | 0x0080D5C8);
        c.drawCircle(rippleX * w, rippleY * h, rippleR * 0.65f, paint);

        // Swim Koi fish
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < koiX.length; i++) {
            float cx = koiX[i] * w;
            float cy = koiY[i] * h;
            float sz = koiSize[i];
            float deg = (float) Math.toDegrees(koiAngle[i]);
            float wag = (float) Math.sin(phase * 3.2f + i * 1.7f) * 8f;

            c.save();
            c.translate(cx, cy);
            c.rotate(deg);

            // Soft shadow underneath
            paint.setColor(0x44000000);
            tmpRect.set(-sz * 1.2f, -sz * 0.35f + 8f, sz * 1.1f, sz * 0.45f + 8f);
            c.drawOval(tmpRect, paint);

            // Tail fin
            paint.setColor((0xCC << 24) | (koiColor[i] & 0x00FFFFFF));
            tmpRect.set(-sz * 1.85f, -sz * 0.32f + wag * 0.5f, -sz * 0.85f, sz * 0.32f + wag * 0.5f);
            c.drawOval(tmpRect, paint);

            // Body
            paint.setColor(koiColor[i]);
            tmpRect.set(-sz * 1.1f, -sz * 0.42f, sz * 1.1f, sz * 0.42f);
            c.drawOval(tmpRect, paint);

            // Koi dorsal spot
            paint.setColor((i % 2 == 0) ? 0xFFFFFFFF : 0xFFFF5722);
            c.drawCircle(sz * 0.25f, 0f, sz * 0.24f, paint);
            c.restore();
        }
    }

    private void drawNewsBoard(Canvas c, int w, int h) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(newsBgGradient);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Bottom glass news ticker bar
        float pad = w * 0.05f;
        float barH = h * 0.22f;
        float barTop = h - barH - h * 0.06f;
        paint.setColor(0xCC1B1926);
        tmpRect.set(pad, barTop, w - pad, barTop + barH);
        c.drawRoundRect(tmpRect, 24f, 24f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor((0x66 << 24) | (accentColor & 0x00FFFFFF));
        c.drawRoundRect(tmpRect, 24f, 24f, paint);
        paint.setStyle(Paint.Style.FILL);

        // Live badge
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextSize(h * 0.026f);
        textPaint.setColor(0xFF80D5C8);
        c.drawText("📰 TITULARES EN DIRECTO  ·  " + (newsIndex + 1) + "/" + Math.max(1, headlines.size()),
                pad + 28f, barTop + barH * 0.34f, textPaint);

        // Headline text
        String headline = headlines.isEmpty() ? "Cargando noticias en vivo..." : headlines.get(newsIndex % headlines.size());
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextSize(h * 0.038f);
        textPaint.setColor(0xFFFFFFFF);
        float maxW = (w - pad * 2f) - 56f;
        if (textPaint.measureText(headline) > maxW) {
            int cut = textPaint.breakText(headline, true, maxW - 30f, null);
            headline = headline.substring(0, Math.max(1, cut)).trim() + "…";
        }
        c.drawText(headline, pad + 28f, barTop + barH * 0.74f, textPaint);
    }

    private void drawPhotoFrame(Canvas c, int w, int h) {
        c.drawColor(0xFF0A0A0D);
        float kenBurns = 1.0f + 0.05f * (float) Math.sin(phase * 0.35f);
        if (currentPhoto != null && !currentPhoto.isRecycled()) {
            c.save();
            c.scale(kenBurns, kenBurns, w * 0.5f, h * 0.5f);
            float scale = Math.max((float) w / currentPhoto.getWidth(), (float) h / currentPhoto.getHeight());
            float dw = currentPhoto.getWidth() * scale;
            float dh = currentPhoto.getHeight() * scale;
            tmpRect.set((w - dw) * 0.5f, (h - dh) * 0.5f, (w + dw) * 0.5f, (h + dh) * 0.5f);
            paint.setFilterBitmap(true);
            c.drawBitmap(currentPhoto, null, tmpRect, paint);
            c.restore();
            // Subtle gallery vignette
            paint.setColor(0x44000000);
            c.drawRect(0, 0, w, h, paint);
        } else {
            // Curated Polaroid ambient art showcase when no local photos are in Pictures/Wallpapers
            int idx = Math.abs((int) (phase * 0.06f)) % photoFallbackGradients.length;
            paint.setShader(photoFallbackGradients[idx]);
            c.drawRect(0, 0, w, h, paint);
            paint.setShader(null);

            float margin = h * 0.08f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3f);
            paint.setColor(0x44FFFFFF);
            tmpRect.set(margin, margin, w - margin, h - margin);
            c.drawRoundRect(tmpRect, 22f, 22f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void fetchNewsAsync() {
        newsLoaded = true;
        IO_POOL.execute(() -> {
            List<String> fetched = new ArrayList<>();
            String[] feeds = {
                    "https://www.rtve.es/api/noticias.rss",
                    "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada"
            };
            Pattern titlePat = Pattern.compile("<title>(?:<!\\[CDATA\\[)?([^<\\]]+)(?:\\]\\]>)?<\\/title>");
            for (String url : feeds) {
                if (fetched.size() >= 6) break;
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(url).openConnection();
                    conn.setConnectTimeout(4000);
                    conn.setReadTimeout(4000);
                    conn.setRequestProperty("User-Agent", "AuraTVHome/2.8");
                    try (InputStream in = conn.getInputStream()) {
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = in.read(buf)) != -1 && bos.size() < 48_000) bos.write(buf, 0, n);
                        String xml = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                        Matcher m = titlePat.matcher(xml);
                        int skip = 0;
                        while (m.find() && fetched.size() < 8) {
                            if (skip++ < 2) continue;
                            String t = m.group(1).trim()
                                    .replace("&quot;", "\"")
                                    .replace("&amp;", "&")
                                    .replace("&#039;", "'");
                            if (t.length() > 14 && !fetched.contains(t)) fetched.add(t);
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
            if (!fetched.isEmpty()) {
                handler.post(() -> {
                    headlines.clear();
                    headlines.addAll(fetched);
                    newsIndex = 0;
                    lastNewsSwitch = System.currentTimeMillis();
                    invalidate();
                });
            }
        });
    }

    private void scanPhotosAsync() {
        photosScanned = true;
        IO_POOL.execute(() -> {
            List<File> found = MaterialThemeHelper.findCustomWallpapers(getContext());
            handler.post(() -> {
                photoFiles.clear();
                photoFiles.addAll(found);
                lastPhotoSwitch = System.currentTimeMillis();
                if (!photoFiles.isEmpty()) decodeNextPhotoAsync();
            });
        });
    }

    private void decodeNextPhotoAsync() {
        if (photoFiles.isEmpty()) return;
        final File target = photoFiles.get(photoIndex % photoFiles.size());
        final int targetW = Math.max(640, getWidth());
        final int targetH = Math.max(360, getHeight());
        IO_POOL.execute(() -> {
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(target.getAbsolutePath(), opts);
                if (opts.outWidth <= 0 || opts.outHeight <= 0) return;
                int sample = 1;
                while (opts.outWidth / (sample * 2) >= targetW && opts.outHeight / (sample * 2) >= targetH) {
                    sample *= 2;
                }
                opts.inJustDecodeBounds = false;
                opts.inSampleSize = sample;
                opts.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap bmp = BitmapFactory.decodeFile(target.getAbsolutePath(), opts);
                if (bmp != null) {
                    handler.post(() -> {
                        if (!running || mode != MODE_PHOTOS) {
                            if (!bmp.isRecycled()) bmp.recycle();
                            return;
                        }
                        releaseCurrentPhoto();
                        currentPhoto = bmp;
                        invalidate();
                    });
                }
            } catch (Throwable ignored) {
            }
        });
    }
}
