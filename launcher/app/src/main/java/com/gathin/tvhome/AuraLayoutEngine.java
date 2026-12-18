package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Multi-Layout Home Engine inspired by CleanMyTV Home's layout switcher.
 * Supports 4 distinct architectural layouts on the same lightweight Java RecyclerView core:
 * - "hero"     : Cinema Hero (Apple TV+ double-layer billboard + M3 Dock/Grid)
 * - "carousel" : Carousel Showcase (Large top focus title + Now Playing + Single-row horizontal shelf)
 * - "bento"    : Modular Bento Grid (12-col inspired 4-card interactive widget dashboard + App Grid)
 * - "bauhaus"  : Zen Bauhaus Minimal (Oversized clock + geometric Bauhaus shapes + zero network feeds)
 */
public final class AuraLayoutEngine {

    public static final String KEY_HOME_LAYOUT = "m3_aura_home_layout";
    public static final String KEY_BENTO_MODULES = "m3_aura_bento_modules"; // comma-separated: weather,media,screentime,system

    public static final String LAYOUT_HERO = "hero";
    public static final String LAYOUT_CAROUSEL = "carousel";
    public static final String LAYOUT_BENTO = "bento";
    public static final String LAYOUT_BAUHAUS = "bauhaus";

    private static final List<String> ALL_LAYOUTS = Collections.unmodifiableList(
            Arrays.asList(LAYOUT_HERO, LAYOUT_CAROUSEL, LAYOUT_BENTO, LAYOUT_BAUHAUS));

    private AuraLayoutEngine() {
    }

    public static List<String> getAllLayouts() {
        return ALL_LAYOUTS;
    }

    public static String normalizeLayout(String raw) {
        if (raw == null) return LAYOUT_HERO;
        String clean = raw.trim().toLowerCase(Locale.US);
        switch (clean) {
            case LAYOUT_CAROUSEL:
            case "fan":
                return LAYOUT_CAROUSEL;
            case LAYOUT_BENTO:
            case "grid":
                return LAYOUT_BENTO;
            case LAYOUT_BAUHAUS:
            case "zen":
            case "glass":
                return LAYOUT_BAUHAUS;
            case LAYOUT_HERO:
            case "shelf":
            default:
                return LAYOUT_HERO;
        }
    }

    public static String getActiveLayout(Context ctx) {
        if (ctx == null) return LAYOUT_HERO;
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        return normalizeLayout(sp.getString(KEY_HOME_LAYOUT, LAYOUT_HERO));
    }

    public static void setActiveLayout(Context ctx, String layoutId) {
        if (ctx == null) return;
        String norm = normalizeLayout(layoutId);
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit().putString(KEY_HOME_LAYOUT, norm);
        if (LAYOUT_CAROUSEL.equals(norm)) {
            ed.putBoolean("single_row", true);
        } else if (LAYOUT_BENTO.equals(norm)) {
            ed.putBoolean("single_row", false);
        }
        ed.putLong(Config.SETTINGS_REVISION_KEY, sp.getLong(Config.SETTINGS_REVISION_KEY, 0L) + 1L).apply();
    }

    public static boolean shouldFetchTrendingFeeds(String layoutId, boolean userTrendingPref) {
        String norm = normalizeLayout(layoutId);
        if (LAYOUT_HERO.equals(norm)) return userTrendingPref;
        return false; // Carousel, Bento, and Zen Bauhaus save RAM & skip billboard poster downloads
    }

    public static String getLayoutTitle(String layoutId) {
        switch (normalizeLayout(layoutId)) {
            case LAYOUT_CAROUSEL:
                return "🎠 Carousel Showcase";
            case LAYOUT_BENTO:
                return "🍱 Modular Bento Grid";
            case LAYOUT_BAUHAUS:
                return "🏛️ Zen Bauhaus Minimal";
            case LAYOUT_HERO:
            default:
                return "🎬 Cinema Hero (Apple TV+)";
        }
    }

    public static String getLayoutDescription(String layoutId) {
        switch (normalizeLayout(layoutId)) {
            case LAYOUT_CAROUSEL:
                return "Estante horizontal en fila única con tipografía gigante de foco y estado Now Playing.";
            case LAYOUT_BENTO:
                return "Panel modular de 4 bloques interactivos (Clima, Audio, Tiempo de Uso y Sistema) sobre tus apps.";
            case LAYOUT_BAUHAUS:
                return "Diseño arquitectónico minimalista con reloj grande, geometría Bauhaus y 0 peticiones de cartelera.";
            case LAYOUT_HERO:
            default:
                return "Cartelera doble capa estilo Apple TV+, selector Explorar/Cine/Series y estante Material You.";
        }
    }

    public static JSONArray catalogToJson(Context ctx) {
        String current = getActiveLayout(ctx);
        JSONArray arr = new JSONArray();
        for (String id : ALL_LAYOUTS) {
            try {
                arr.put(new JSONObject()
                        .put("id", id)
                        .put("title", getLayoutTitle(id))
                        .put("description", getLayoutDescription(id))
                        .put("active", id.equals(current)));
            } catch (Throwable ignored) {
            }
        }
        return arr;
    }

    /** Zero-allocation geometric Bauhaus accent badge (Circle ●, Square ■, Triangle ▲). */
    public static final class BauhausShapesView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path triangle = new Path();
        private int c1 = 0xFFE53935;
        private int c2 = 0xFFFFB300;
        private int c3 = 0xFF2979FF;

        public BauhausShapesView(Context context) {
            this(context, null);
        }

        public BauhausShapesView(Context context, AttributeSet attrs) {
            this(context, attrs, 0);
        }

        public BauhausShapesView(Context context, AttributeSet attrs, int defStyleAttr) {
            super(context, attrs, defStyleAttr);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        public void setPaletteAccent(int accent) {
            c1 = accent;
            c2 = 0xFFFFCA28;
            c3 = 0xFF00E5FF;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int h = getHeight();
            if (h <= 0) return;
            float r = h * 0.34f;
            float cy = h * 0.5f;

            // 1. Circle
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(c1);
            canvas.drawCircle(r + 4f, cy, r, paint);

            // 2. Square
            float sqX = r * 2.8f + 8f;
            paint.setColor(c2);
            canvas.drawRect(sqX, cy - r, sqX + r * 1.9f, cy + r, paint);

            // 3. Triangle
            float triX = sqX + r * 2.6f;
            triangle.reset();
            triangle.moveTo(triX + r, cy - r);
            triangle.lineTo(triX + r * 2f, cy + r);
            triangle.lineTo(triX, cy + r);
            triangle.close();
            paint.setColor(c3);
            canvas.drawPath(triangle, paint);
        }
    }

    /** Applies the active layout visual structure dynamically to MainActivity without extra XML bloat. */
    public static void applyToMainActivity(final MainActivity activity,
                                           final LinearLayout dynamicZone,
                                           final View trendingSection,
                                           final TextView clockView,
                                           final View heroTitleBlock) {
        if (activity == null || dynamicZone == null) return;
        String layout = getActiveLayout(activity);
        dynamicZone.removeAllViews();

        int accent = MaterialThemeHelper.getPalette(activity).primaryAccent;
        float density = activity.getResources().getDisplayMetrics().density;

        if (clockView != null) {
            clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, LAYOUT_BAUHAUS.equals(layout) ? 74f : 52f);
        }

        if (LAYOUT_HERO.equals(layout)) {
            dynamicZone.setVisibility(View.GONE);
            if (trendingSection != null) {
                trendingSection.setVisibility(FreeMyTvRepository.isTrendingEnabled(activity) ? View.VISIBLE : View.GONE);
            }
            return;
        }

        // Non-hero layouts hide the Apple TV+ poster billboard
        if (trendingSection != null) {
            trendingSection.setVisibility(View.GONE);
        }
        dynamicZone.setVisibility(View.VISIBLE);

        if (LAYOUT_BAUHAUS.equals(layout)) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Math.round(6 * density), Math.round(8 * density), Math.round(6 * density), Math.round(14 * density));

            BauhausShapesView shapes = new BauhausShapesView(activity);
            shapes.setPaletteAccent(accent);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(Math.round(126 * density), Math.round(34 * density));
            sLp.rightMargin = Math.round(16 * density);
            row.addView(shapes, sLp);

            TextView tagline = new TextView(activity);
            String np = NowPlayingMonitor.getCompactSummary(activity);
            tagline.setText(!np.isEmpty() ? np : "BAUHAUS ZEN · CERO DISTRACCIONES · MODO ULTRALIGERO");
            tagline.setTextColor(0xCCFFFFFF);
            tagline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tagline.setLetterSpacing(0.14f);
            tagline.setSingleLine(true);
            row.addView(tagline);

            dynamicZone.addView(row);
        } else if (LAYOUT_CAROUSEL.equals(layout)) {
            LinearLayout shelf = new LinearLayout(activity);
            shelf.setOrientation(LinearLayout.HORIZONTAL);
            shelf.setGravity(Gravity.CENTER_VERTICAL);
            shelf.setPadding(Math.round(8 * density), Math.round(16 * density), Math.round(8 * density), Math.round(18 * density));

            String np = NowPlayingMonitor.getCompactSummary(activity);
            FreeMyTvRepository.WeatherInfo wx = FreeMyTvRepository.get(activity).getWeather();
            String wxText = wx != null ? (wx.city + " · " + wx.tempC + "°C " + wx.conditionSpanish()) : "Estante Carrusel";

            TextView badge = createBentoCard(activity, "🎠 ESTANTE CARRUSEL",
                    !np.isEmpty() ? np : ("🌤️ " + wxText + "  ·  Navega tus apps favoritas en fila única"),
                    accent, () -> showLayoutPickerDialog(activity));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            shelf.addView(badge, lp);
            dynamicZone.addView(shelf);
        } else if (LAYOUT_BENTO.equals(layout)) {
            LinearLayout bentoRow = new LinearLayout(activity);
            bentoRow.setOrientation(LinearLayout.HORIZONTAL);
            bentoRow.setClipChildren(false);
            bentoRow.setClipToPadding(false);
            bentoRow.setPadding(Math.round(4 * density), Math.round(6 * density), Math.round(4 * density), Math.round(8 * density));

            String mods = activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_BENTO_MODULES, "weather,media,screentime,system");

            int margin = Math.round(10 * density);
            if (mods.contains("weather")) {
                FreeMyTvRepository.WeatherInfo wx = FreeMyTvRepository.get(activity).getWeather();
                String title = "🌤️ CLIMA";
                String val = wx != null ? (wx.tempC + "°C · " + wx.conditionSpanish() + "\n" + wx.city) : "Ver pronóstico 5 días";
                TextView c = createBentoCard(activity, title, val, accent,
                        () -> SmartTvFeatures.showWeatherForecastDialog(activity));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(92 * density), 1.1f);
                lp.rightMargin = margin;
                bentoRow.addView(c, lp);
            }
            if (mods.contains("media")) {
                String np = NowPlayingMonitor.getCompactSummary(activity);
                TextView c = createBentoCard(activity, "🎵 AHORA SONANDO",
                        !np.isEmpty() ? np : "Pulsa para Modo Solo Audio\n(Pantalla Negra)",
                        accent, () -> SmartTvFeatures.showBlackoutOverlay(activity));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(92 * density), 1.1f);
                lp.rightMargin = margin;
                bentoRow.addView(c, lp);
            }
            if (mods.contains("screentime")) {
                int mins = AuraLockManager.getTotalScreenTimeMinutesToday(activity);
                boolean locked = AuraLockManager.isPinConfigured(activity);
                TextView c = createBentoCard(activity, "⏳ TIEMPO & PIN",
                        "Hoy: " + mins + " min\nAura Lock: " + (locked ? "🔒 Activo" : "🔓 Libre"),
                        accent, () -> AuraLockManager.showAuraLockDashboardDialog(activity));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(92 * density), 1f);
                lp.rightMargin = margin;
                bentoRow.addView(c, lp);
            }
            if (mods.contains("system")) {
                boolean dns = MaterialThemeHelper.isAdGuardDnsActive(activity);
                TextView c = createBentoCard(activity, "🛡️ SISTEMA & DNS",
                        MaterialThemeHelper.getCpuAndTempSummary() + "\nAdGuard: " + (dns ? "ACTIVO" : "Off"),
                        accent, activity::openCompanionDrawer);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(92 * density), 1f);
                bentoRow.addView(c, lp);
            }
            dynamicZone.addView(bentoRow);
        }
    }

    private static TextView createBentoCard(Context ctx, String kicker, String body, int accent, final Runnable onClick) {
        float d = ctx.getResources().getDisplayMetrics().density;
        final TextView tv = new TextView(ctx);
        tv.setText(kicker + "\n" + body);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setLineSpacing(2f * d, 1.05f);
        int pad = Math.round(12 * d);
        tv.setPadding(pad, Math.round(10 * d), pad, Math.round(10 * d));
        tv.setMaxLines(3);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setCornerRadius(14f * d);
        normalBg.setColor(0x66141822);
        normalBg.setStroke(Math.round(1.2f * d), 0x33FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setCornerRadius(14f * d);
        focusBg.setColor(0xAA1E2433);
        focusBg.setStroke(Math.round(2.2f * d), accent);

        tv.setBackground(normalBg);
        tv.setFocusable(true);
        tv.setClickable(true);
        tv.setOnFocusChangeListener((v, hasFocus) -> {
            v.setBackground(hasFocus ? focusBg : normalBg);
            v.animate().scaleX(hasFocus ? 1.03f : 1f).scaleY(hasFocus ? 1.03f : 1f).setDuration(140).start();
        });
        if (onClick != null) tv.setOnClickListener(v -> onClick.run());
        return tv;
    }

    public static void showLayoutPickerDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.72f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.76f);
        }

        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = Math.round(22 * d);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(activity);
        title.setText("📐 DISEÑO DE PANTALLA DE INICIO (AURA MULTI-LAYOUT)");
        title.setTextColor(0xFFD0BCFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(activity);
        sub.setText("Elige la disposición estructural de tu televisor (también configurable desde TV Aura):");
        sub.setTextColor(0xCCFFFFFF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        sub.setPadding(0, Math.round(6 * d), 0, Math.round(14 * d));
        root.addView(sub);

        String active = getActiveLayout(activity);
        View focusTarget = null;
        for (final String id : ALL_LAYOUTS) {
            boolean isSel = id.equals(active);
            String label = (isSel ? "✅ " : "▫️ ") + getLayoutTitle(id) + "  —  " + getLayoutDescription(id);
            TextView btn = SmartTvFeatures.createActionPill(activity, label, v -> {
                setActiveLayout(activity, id);
                dialog.dismiss();
                Toast.makeText(activity, "📐 Diseño aplicado: " + getLayoutTitle(id), Toast.LENGTH_SHORT).show();
                activity.recreate();
            });
            btn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.round(46 * d));
            lp.bottomMargin = Math.round(8 * d);
            root.addView(btn, lp);
            if (isSel) focusTarget = btn;
        }

        TextView btnClose = SmartTvFeatures.createActionPill(activity, "Cerrar", v -> dialog.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(40 * d));
        cLp.gravity = Gravity.END;
        cLp.topMargin = Math.round(6 * d);
        root.addView(btnClose, cLp);

        dialog.setContentView(root);
        dialog.show();
        if (focusTarget != null) focusTarget.requestFocus();
    }
}
