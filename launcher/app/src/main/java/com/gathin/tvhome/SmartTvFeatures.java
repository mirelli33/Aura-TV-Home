package com.gathin.tvhome;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.nayuki.qrcodegen.QrCode;

/**
 * Smart TV Features Suite for Aura TV Home (v2.8.0 CleanYourTV + tvOS-Launcher Edition).
 * Implements:
 * - Visual Recent Apps Switcher & App Killer (DPAD_UP to force-close)
 * - Continue Watching ("Seguir Viendo") Streaming Session Hub
 * - Audio-Only Blackout Screen Mode ("Apagar Pantalla / Solo Audio")
 * - Universal Voice & Text Search + "¿Dónde ver?" Live Catalog Search
 * - Native ISO QR Code Generator for Mobile Companion & Web Remote
 * - Multi-Tap (1x / 2x / 3x) Xiaomi Mi Button Mapper
 * - Instant Household Profiles ("¿Quién está viendo?")
 * - CleanYourTV 29-Theme & Festival Customizer (Dock Glass, Rim/Halo, Sky, Halloween/Diwali)
 * - Hardware, Codec (AV1/HEVC/Dolby), HDR & Remote Key Inspector
 * - World Clock, File/USB Manager, 5-Day Forecast + City Switcher, Bluetooth Quiet Guard, and Sleep Warning
 */
public final class SmartTvFeatures {

    public static final String KEY_MI_TAP_1X = "m3_mi_tap_1x";
    public static final String KEY_MI_TAP_2X = "m3_mi_tap_2x";
    public static final String KEY_MI_TAP_3X = "m3_mi_tap_3x";
    public static final String KEY_ACTIVE_PROFILE = "m3_active_profile";
    public static final String KEY_BT_QUIET_GUARD = "m3_bt_quiet_guard";
    public static final String KEY_SCREENSAVER_MODE = "m3_screensaver_mode";

    public static final String ACTION_RECENTS = "action:recents";
    public static final String ACTION_DRAWER = "action:drawer";
    public static final String ACTION_BLACKOUT = "action:blackout";
    public static final String ACTION_NIGHT_MODE = "action:night_mode";
    public static final String ACTION_CONTINUE = "action:continue_watching";
    public static final String ACTION_SEARCH = "action:search";
    public static final String ACTION_OPTIMIZE_RAM = "action:optimize_ram";
    public static final String ACTION_SCREENSAVER = "action:screensaver";
    public static final String ACTION_THEMES = "action:themes";

    private static final ExecutorService IO_POOL = Executors.newCachedThreadPool();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static int miTapCount = 0;
    private static Runnable miTapDispatchRunnable;

    private SmartTvFeatures() {
    }

    // =============================================================================================
    // 1. MULTI-TAP MI BUTTON (1x / 2x / 3x) HANDLER & MAPPER
    // =============================================================================================

    public static String getMiTapAction(Context ctx, int taps) {
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        if (taps == 1) {
            String saved = sp.getString(KEY_MI_TAP_1X, null);
            return (saved != null && !saved.isEmpty()) ? saved : MaterialThemeHelper.getMiButtonPackage(ctx);
        } else if (taps == 2) {
            String saved = sp.getString(KEY_MI_TAP_2X, null);
            return (saved != null && !saved.isEmpty()) ? saved : ACTION_RECENTS;
        } else {
            String saved = sp.getString(KEY_MI_TAP_3X, null);
            return (saved != null && !saved.isEmpty()) ? saved : ACTION_BLACKOUT;
        }
    }

    public static void setMiTapAction(Context ctx, int taps, String actionOrPkg) {
        SharedPreferences.Editor ed = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).edit();
        if (taps == 1) {
            ed.putString(KEY_MI_TAP_1X, actionOrPkg);
            if (actionOrPkg != null && !actionOrPkg.startsWith("action:")) {
                ed.putString(MaterialThemeHelper.KEY_MI_BUTTON_PKG, actionOrPkg);
            }
        } else if (taps == 2) {
            ed.putString(KEY_MI_TAP_2X, actionOrPkg);
        } else if (taps == 3) {
            ed.putString(KEY_MI_TAP_3X, actionOrPkg);
        }
        ed.apply();
    }

    public static String describeAction(Context ctx, String action) {
        if (action == null || action.isEmpty()) return "Sin asignar";
        switch (action) {
            case ACTION_RECENTS:
                return "🗂️ Selector de Apps Recientes";
            case ACTION_DRAWER:
                return "✨ Centro de Control TV";
            case ACTION_BLACKOUT:
                return "🌑 Pantalla Negra (Solo Audio)";
            case ACTION_NIGHT_MODE:
                return "🌙 Alternar Modo Noche";
            case ACTION_CONTINUE:
                return "🎬 Seguir Viendo";
            case ACTION_SEARCH:
                return "🔎 Buscador Universal";
            case ACTION_OPTIMIZE_RAM:
                return "🚀 Liberar Memoria RAM";
            case ACTION_SCREENSAVER:
                return "🕒 Galería Salvapantallas";
            case ACTION_THEMES:
                return "🎨 Galería de Temas";
            default:
                return "📱 " + MaterialThemeHelper.getAppLabel(ctx, action);
        }
    }

    public static void handleMultiTapMiKey(MainActivity activity) {
        miTapCount++;
        if (miTapDispatchRunnable != null) {
            MAIN_HANDLER.removeCallbacks(miTapDispatchRunnable);
        }
        if (miTapCount >= 3) {
            int finalTaps = 3;
            miTapCount = 0;
            executeMiTapAction(activity, getMiTapAction(activity, finalTaps));
            return;
        }
        miTapDispatchRunnable = () -> {
            int taps = miTapCount;
            miTapCount = 0;
            if (taps > 0) {
                executeMiTapAction(activity, getMiTapAction(activity, taps));
            }
        };
        MAIN_HANDLER.postDelayed(miTapDispatchRunnable, 320L);
    }

    public static void executeMiTapAction(MainActivity activity, String action) {
        if (activity == null || activity.isFinishing()) return;
        if (action == null || action.isEmpty()) return;
        switch (action) {
            case ACTION_RECENTS:
                showRecentAppsDialog(activity);
                break;
            case ACTION_DRAWER:
                activity.openCompanionDrawer();
                break;
            case ACTION_BLACKOUT:
                showBlackoutOverlay(activity);
                break;
            case ACTION_NIGHT_MODE:
                MaterialThemeHelper.cycleNightModeLevel(activity);
                activity.refreshCompanionUi();
                Toast.makeText(activity, "🌙 Modo Noche: " + MaterialThemeHelper.getNightModeLabel(activity), Toast.LENGTH_SHORT).show();
                break;
            case ACTION_CONTINUE:
                showContinueWatchingDialog(activity);
                break;
            case ACTION_SEARCH:
                showUniversalSearchDialog(activity);
                break;
            case ACTION_OPTIMIZE_RAM:
                String msg = MaterialThemeHelper.optimizeRam(activity);
                activity.refreshCompanionUi();
                if (!msg.isEmpty()) Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                break;
            case ACTION_SCREENSAVER:
                activity.startActivity(new Intent(activity, ClockActivity.class));
                break;
            case ACTION_THEMES:
                ThemeGallery.showThemeGalleryDialog(activity);
                break;
            default:
                launchAnyInstalledPackage(activity, action);
                break;
        }
    }

    public static void launchAnyInstalledPackage(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return;
        String resolved = MaterialThemeHelper.resolveInstalledPackage(ctx, pkg);
        try {
            PackageManager pm = ctx.getPackageManager();
            Intent launch = pm.getLeanbackLaunchIntentForPackage(resolved);
            if (launch == null) launch = pm.getLaunchIntentForPackage(resolved);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                LastOpened.record(ctx, resolved);
                ctx.startActivity(launch);
                return;
            }
        } catch (Throwable ignored) {
        }
        RemoteKeys.launch(ctx, resolved);
    }

    public static List<RecentAppItem> getAllInstalledAppsAlphabetical(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        String myPkg = ctx.getPackageName();
        Set<String> candidatePkgs = new HashSet<>();
        Intent leanback = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(leanback, 0)) {
            if (ri.activityInfo != null) candidatePkgs.add(ri.activityInfo.packageName);
        }
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
            if (ri.activityInfo != null) candidatePkgs.add(ri.activityInfo.packageName);
        }
        List<RecentAppItem> out = new ArrayList<>();
        for (String pkg : candidatePkgs) {
            if (pkg == null || pkg.equals(myPkg)) continue;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                if (pm.getLeanbackLaunchIntentForPackage(pkg) == null && pm.getLaunchIntentForPackage(pkg) == null) {
                    continue;
                }
                String label = String.valueOf(pm.getApplicationLabel(ai));
                Drawable icon = ai.loadIcon(pm);
                if (icon == null) icon = ai.loadBanner(pm);
                out.add(new RecentAppItem(pkg, label, icon, LastOpened.get(ctx, pkg)));
            } catch (Throwable ignored) {
            }
        }
        Collections.sort(out, (a, b) -> a.label.compareToIgnoreCase(b.label));
        return out;
    }

    public static void showAnyAppPickerDialog(MainActivity activity, int taps, Runnable onPicked) {
        Dialog picker = createGlassDialog(activity, 0.86f);
        LinearLayout root = createDialogContainer(activity);

        String tapLabel = taps == 1 ? "1 Pulsación (1x)" : (taps == 2 ? "Doble Pulsación (2x)" : "Triple Pulsación (3x)");
        addDialogHeader(activity, root, "📱 ELEGIR CUALQUIER APP PARA BOTÓN MI · " + tapLabel.toUpperCase(Locale.ROOT),
                "Selecciona cualquier aplicación instalada en tu Xiaomi TV (streaming, TV, reproductores, juegos o utilidades)",
                picker::dismiss);

        List<RecentAppItem> allApps = getAllInstalledAppsAlphabetical(activity);
        String currentAssigned = getMiTapAction(activity, taps);

        LinearLayout grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, dp(activity, 12), 0, dp(activity, 8));
        grid.setClipChildren(false);
        grid.setClipToPadding(false);

        LinearLayout row = null;
        for (int i = 0; i < allApps.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = dp(activity, 10);
                grid.addView(row, rlp);
            }
            final RecentAppItem app = allApps.get(i);
            boolean selected = app.pkg.equals(currentAssigned);

            LinearLayout cell = new LinearLayout(activity);
            cell.setOrientation(LinearLayout.HORIZONTAL);
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.setBackgroundResource(R.drawable.fmtv_card_frame);
            cell.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
            cell.setFocusable(true);
            cell.setClickable(true);
            attachMicroSpring(cell);

            ImageView iv = new ImageView(activity);
            iv.setImageDrawable(app.icon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(activity, 34), dp(activity, 34));
            ilp.rightMargin = dp(activity, 10);
            cell.addView(iv, ilp);

            LinearLayout txtCol = new LinearLayout(activity);
            txtCol.setOrientation(LinearLayout.VERTICAL);
            txtCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView nameTv = new TextView(activity);
            nameTv.setText((selected ? "✓ " : "") + app.label);
            nameTv.setTextColor(selected ? 0xFF80D5C8 : 0xFFFFFFFF);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            nameTv.setSingleLine(true);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            txtCol.addView(nameTv);

            TextView pkgTv = new TextView(activity);
            pkgTv.setText(app.pkg);
            pkgTv.setTextColor(0x99F3EDF7);
            pkgTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            pkgTv.setSingleLine(true);
            pkgTv.setEllipsize(TextUtils.TruncateAt.END);
            txtCol.addView(pkgTv);
            cell.addView(txtCol);

            cell.setOnClickListener(v -> {
                setMiTapAction(activity, taps, app.pkg);
                Toast.makeText(activity, "✓ Botón Mi (" + tapLabel + ") → " + app.label, Toast.LENGTH_LONG).show();
                picker.dismiss();
                if (onPicked != null) onPicked.run();
            });

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(activity, 60), 1f);
            if (i % 3 != 2) clp.rightMargin = dp(activity, 10);
            row.addView(cell, clp);
        }
        int rem = allApps.size() % 3;
        if (rem != 0 && row != null) {
            for (int k = rem; k < 3; k++) {
                row.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
            }
        }

        ScrollView sv = wrapInScroll(activity, grid);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.62f)));
        root.addView(sv);

        picker.setContentView(root);
        picker.show();
        if (grid.getChildCount() > 0 && grid.getChildAt(0) instanceof LinearLayout) {
            LinearLayout firstRow = (LinearLayout) grid.getChildAt(0);
            if (firstRow.getChildCount() > 0) firstRow.getChildAt(0).requestFocus();
        }
    }

    public static void showButtonMapperDialog(MainActivity activity) {
        Dialog dialog = createGlassDialog(activity, 0.82f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "🎮 BOTÓN MI DEL MANDO (1x / 2x / 3x) · CUALQUIER APP O FUNCIÓN",
                "Asigna 1, 2 o 3 pulsaciones del botón Mi a CUALQUIER app instalada en tu TV o a una función inteligente",
                dialog::dismiss);

        int[] tapCounts = {1, 2, 3};
        String[] tapTitles = {
                "1 Pulsación (1x · Rápido)",
                "Doble Pulsación (2x · Multifunción)",
                "Triple Pulsación (3x · Atajo Especial)"
        };

        String[][] presetActions = {
                {ACTION_RECENTS, "🗂️ Apps Recientes"},
                {ACTION_BLACKOUT, "🌑 Pantalla Negra (Solo Audio)"},
                {ACTION_THEMES, "🎨 Galería de Temas"},
                {ACTION_CONTINUE, "🎬 Seguir Viendo"},
                {ACTION_SEARCH, "🔎 Buscador Universal"},
                {ACTION_DRAWER, "✨ Centro de Control TV"},
                {ACTION_NIGHT_MODE, "🌙 Alternar Modo Noche"},
                {ACTION_OPTIMIZE_RAM, "🚀 Liberar RAM"},
                {ACTION_SCREENSAVER, "🕒 Galería Salvapantallas"}
        };

        for (int i = 0; i < tapCounts.length; i++) {
            final int taps = tapCounts[i];
            LinearLayout card = createSectionCard(activity);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.topMargin = dp(activity, 10);
            card.setLayoutParams(cardLp);

            TextView title = new TextView(activity);
            title.setText(tapTitles[i]);
            title.setTextColor(0xFFD0BCFF);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(title);

            final TextView currentTv = new TextView(activity);
            currentTv.setText("Asignado a: " + describeAction(activity, getMiTapAction(activity, taps)));
            currentTv.setTextColor(0xFFFFFFFF);
            currentTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            currentTv.setPadding(0, dp(activity, 4), 0, dp(activity, 8));
            card.addView(currentTv);

            HorizontalScrollView hsv = new HorizontalScrollView(activity);
            hsv.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);

            // Prominent button to pick ANY installed app on the TV
            TextView pickAnyAppBtn = createActionPill(activity, "📱 Elegir CUALQUIER App instalada...", v ->
                    showAnyAppPickerDialog(activity, taps, () ->
                            currentTv.setText("Asignado a: " + describeAction(activity, getMiTapAction(activity, taps)))));
            pickAnyAppBtn.setTextColor(new ColorStateList(
                    new int[][]{
                            new int[]{android.R.attr.state_focused},
                            new int[0]
                    },
                    new int[]{0xFF1C1B1F, 0xFF80D5C8}
            ));
            LinearLayout.LayoutParams anyLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38));
            anyLp.rightMargin = dp(activity, 8);
            row.addView(pickAnyAppBtn, anyLp);

            for (String[] opt : presetActions) {
                final String actId = opt[0];
                final String actLabel = opt[1];
                TextView chip = createActionPill(activity, actLabel, v -> {
                    setMiTapAction(activity, taps, actId);
                    currentTv.setText("Asignado a: " + describeAction(activity, actId));
                    Toast.makeText(activity, "✓ " + tapTitles[taps - 1] + " → " + actLabel, Toast.LENGTH_SHORT).show();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38));
                lp.rightMargin = dp(activity, 8);
                row.addView(chip, lp);
            }
            hsv.addView(row);
            card.addView(hsv);
            root.addView(card);
        }

        ScrollView sv = wrapInScroll(activity, root);
        dialog.setContentView(sv);
        dialog.show();
    }

    // =============================================================================================
    // 2. VISUAL RECENT APPS SWITCHER & BACKGROUND KILLER
    // =============================================================================================

    public static final class RecentAppItem {
        public final String pkg;
        public final String label;
        public final Drawable icon;
        public final long lastTimeUsed;

        public RecentAppItem(String pkg, String label, Drawable icon, long lastTimeUsed) {
            this.pkg = pkg;
            this.label = label;
            this.icon = icon;
            this.lastTimeUsed = lastTimeUsed;
        }
    }

    public static List<RecentAppItem> getRecentApps(Context ctx, int maxCount) {
        PackageManager pm = ctx.getPackageManager();
        String myPkg = ctx.getPackageName();
        Map<String, Long> lastUsedMap = new HashMap<>();

        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm != null) {
                long now = System.currentTimeMillis();
                List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 7L * 86400_000L, now);
                if (stats != null) {
                    for (UsageStats u : stats) {
                        if (u != null && u.getLastTimeUsed() > 0) {
                            String p = u.getPackageName();
                            Long prev = lastUsedMap.get(p);
                            if (prev == null || u.getLastTimeUsed() > prev) {
                                lastUsedMap.put(p, u.getLastTimeUsed());
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        Set<String> candidatePkgs = new HashSet<>(lastUsedMap.keySet());
        Intent leanback = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(leanback, 0)) {
            if (ri.activityInfo != null) candidatePkgs.add(ri.activityInfo.packageName);
        }
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
            if (ri.activityInfo != null) candidatePkgs.add(ri.activityInfo.packageName);
        }

        List<RecentAppItem> items = new ArrayList<>();
        for (String pkg : candidatePkgs) {
            if (pkg == null || pkg.equals(myPkg)
                    || pkg.startsWith("com.android.systemui")
                    || pkg.startsWith("com.android.providers")
                    || pkg.startsWith("com.google.android.katniss")
                    || pkg.startsWith("com.google.android.tvrecommendations")) {
                continue;
            }
            long when = Math.max(
                    lastUsedMap.containsKey(pkg) ? lastUsedMap.get(pkg) : 0L,
                    LastOpened.get(ctx, pkg));
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                Intent lb = pm.getLeanbackLaunchIntentForPackage(pkg);
                if (lb == null && pm.getLaunchIntentForPackage(pkg) == null) continue;
                String label = String.valueOf(pm.getApplicationLabel(ai));
                Drawable icon = ai.loadBanner(pm);
                if (icon == null) icon = ai.loadIcon(pm);
                items.add(new RecentAppItem(pkg, label, icon, when));
            } catch (Throwable ignored) {
            }
        }

        Collections.sort(items, (a, b) -> {
            int cmp = Long.compare(b.lastTimeUsed, a.lastTimeUsed);
            return cmp != 0 ? cmp : a.label.compareToIgnoreCase(b.label);
        });
        if (items.size() > maxCount) {
            return new ArrayList<>(items.subList(0, maxCount));
        }
        return items;
    }

    public static void showRecentAppsDialog(MainActivity activity) {
        Dialog dialog = createGlassDialog(activity, 0.88f);
        LinearLayout root = createDialogContainer(activity);

        final TextView ramSubtitle = new TextView(activity);
        ramSubtitle.setTextColor(0xFF80D5C8);
        ramSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        Runnable updateRamHeader = () -> {
            ActivityManager am = (ActivityManager) activity.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                long freeMb = mi.availMem / (1024L * 1024L);
                long totalMb = Math.max(1L, mi.totalMem / (1024L * 1024L));
                int pct = (int) Math.round((freeMb * 100.0) / totalMb);
                ramSubtitle.setText("⚡ RAM libre: " + freeMb + " MB / " + totalMb + " MB (" + pct + "%)  ·  "
                        + MaterialThemeHelper.getCpuAndTempSummary()
                        + "  ·  Pulsa OK para abrir o ▲ ARRIBA para cerrar app");
            }
        };
        updateRamHeader.run();

        addDialogHeader(activity, root, "🗂️ SELECTOR VISUAL DE APPS RECIENTES Y MULTITAREA",
                "Desplázate a izquierda/derecha · OK reanuda la app · ▲ ARRIBA fuerza su cierre y libera memoria",
                dialog::dismiss);
        root.addView(ramSubtitle);

        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipToPadding(false);
        hsv.setClipChildren(false);
        LinearLayout.LayoutParams hsvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hsvLp.topMargin = dp(activity, 14);
        hsvLp.bottomMargin = dp(activity, 14);
        hsv.setLayoutParams(hsvLp);

        final LinearLayout deck = new LinearLayout(activity);
        deck.setOrientation(LinearLayout.HORIZONTAL);
        deck.setClipToPadding(false);
        deck.setClipChildren(false);
        deck.setPadding(dp(activity, 6), dp(activity, 10), dp(activity, 6), dp(activity, 10));

        List<RecentAppItem> recents = getRecentApps(activity, 12);
        for (int i = 0; i < recents.size(); i++) {
            final RecentAppItem item = recents.get(i);
            final LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setPadding(dp(activity, 14), dp(activity, 14), dp(activity, 14), dp(activity, 14));
            card.setBackgroundResource(R.drawable.fmtv_card_frame);
            card.setFocusable(true);
            card.setClickable(true);

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(dp(activity, 195), dp(activity, 178));
            cardLp.rightMargin = dp(activity, 12);
            card.setLayoutParams(cardLp);

            ImageView iv = new ImageView(activity);
            iv.setImageDrawable(item.icon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(activity, 128), dp(activity, 72));
            iv.setLayoutParams(ivLp);
            card.addView(iv);

            TextView nameTv = new TextView(activity);
            nameTv.setText(item.label);
            nameTv.setTextColor(0xFFFFFFFF);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            nameTv.setSingleLine(true);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            nameTv.setGravity(Gravity.CENTER);
            nameTv.setPadding(0, dp(activity, 10), 0, dp(activity, 2));
            card.addView(nameTv);

            String ago = item.lastTimeUsed > 0 ? LastOpened.describe(activity, item.lastTimeUsed) : "Lista para abrir";
            TextView metaTv = new TextView(activity);
            metaTv.setText(ago != null && !ago.isEmpty() ? "Abierta " + ago : "Instalada");
            metaTv.setTextColor(0xB3F3EDF7);
            metaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            metaTv.setSingleLine(true);
            metaTv.setGravity(Gravity.CENTER);
            card.addView(metaTv);

            TextView hintTv = new TextView(activity);
            hintTv.setText("▲ Cerrar proceso");
            hintTv.setTextColor(0xFFFFB4A8);
            hintTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            hintTv.setGravity(Gravity.CENTER);
            hintTv.setPadding(0, dp(activity, 6), 0, 0);
            card.addView(hintTv);

            attachMicroSpring(card);
            card.setOnClickListener(v -> {
                dialog.dismiss();
                LastOpened.record(activity, item.pkg);
                RemoteKeys.launch(activity, item.pkg);
            });
            card.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    MaterialThemeHelper.killSingleApp(activity, item.pkg);
                    v.animate().translationY(-dp(activity, 60)).alpha(0f).setDuration(180).withEndAction(() -> {
                        int idx = deck.indexOfChild(v);
                        deck.removeView(v);
                        updateRamHeader.run();
                        activity.refreshCompanionUi();
                        Toast.makeText(activity, "🧹 Cerrada en segundo plano: " + item.label, Toast.LENGTH_SHORT).show();
                        if (deck.getChildCount() > 0) {
                            deck.getChildAt(Math.min(idx, deck.getChildCount() - 1)).requestFocus();
                        }
                    }).start();
                    return true;
                }
                return false;
            });

            deck.addView(card);
        }
        hsv.addView(deck);
        root.addView(hsv);

        LinearLayout bottomRow = new LinearLayout(activity);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.END);

        TextView btnKillAll = createActionPill(activity, "🚀 Cerrar todas y liberar RAM", v -> {
            String msg = MaterialThemeHelper.optimizeRam(activity);
            updateRamHeader.run();
            activity.refreshCompanionUi();
            if (!msg.isEmpty()) Toast.makeText(activity, msg, Toast.LENGTH_LONG).show();
            dialog.dismiss();
        });
        bottomRow.addView(btnKillAll);
        root.addView(bottomRow);

        dialog.setContentView(root);
        dialog.show();
        if (deck.getChildCount() > 0) {
            deck.getChildAt(0).requestFocus();
        } else {
            btnKillAll.requestFocus();
        }
    }

    // =============================================================================================
    // 3. CONTINUE WATCHING ("SEGUIR VIENDO") STREAMING SESSION HUB
    // =============================================================================================

    private static final String[][] STREAMING_PLATFORMS = {
            {"com.netflix.ninja", "Netflix", "🎬 Reanudar perfil y fila Seguir Viendo", "#E50914"},
            {"es.plus.yomvi", "Movistar Plus+", "📺 Canales en directo y bajo demanda", "#00A9E0"},
            {"com.wbd.stream", "Max", "🍿 Continuar episodio o película en Max", "#4F378B"},
            {"com.amazon.amazonvideo.livingroom", "Prime Video", "🎞️ Continuar reproducción en Prime Video", "#00A8E1"},
            {"com.disney.disneyplus", "Disney+", "✨ Reanudar contenido en Disney+", "#113CCF"},
            {"com.skyshowtime.skyshowtime.google", "SkyShowtime", "🎭 Seguir viendo en SkyShowtime", "#6C3082"},
            {"com.google.android.youtube.tv", "YouTube", "▶️ Historial y vídeos recientes en YouTube", "#FF0000"},
            {"com.dazn", "DAZN", "⚽ Retransmisiones deportivas en vivo", "#242424"},
            {"com.rtve.androidtv", "RTVE Play", "📡 Directos y programas a la carta", "#FF6600"},
            {"com.stremio.one", "Stremio", "🧲 Biblioteca y Cinema Hub en Stremio", "#8A5AAB"},
            {"org.xbmc.kodi", "Kodi", "🎞️ Reproductor multimedia local y addons", "#17B2E7"}
    };

    public static void showContinueWatchingDialog(MainActivity activity) {
        Dialog dialog = createGlassDialog(activity, 0.86f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "🎬 SEGUIR VIENDO · REANUDAR SESIONES DE STREAMING",
                "Salta directamente a tus plataformas activas ordenadas por última reproducción en tu Xiaomi TV",
                dialog::dismiss);

        PackageManager pm = activity.getPackageManager();
        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(activity, 4), dp(activity, 12), dp(activity, 4), dp(activity, 12));

        List<String[]> installed = new ArrayList<>();
        for (String[] p : STREAMING_PLATFORMS) {
            String resolved = MaterialThemeHelper.resolveInstalledPackage(activity, p[0]);
            try {
                pm.getPackageInfo(resolved, 0);
                installed.add(new String[]{resolved, p[1], p[2], p[3]});
            } catch (Throwable ignored) {
            }
        }
        Collections.sort(installed, (a, b) -> Long.compare(LastOpened.get(activity, b[0]), LastOpened.get(activity, a[0])));

        for (String[] plat : installed) {
            final String pkg = plat[0];
            final String name = plat[1];
            final String desc = plat[2];
            final int accent = Color.parseColor(plat[3]);

            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(activity, 16), dp(activity, 16), dp(activity, 16), dp(activity, 16));
            card.setBackgroundResource(R.drawable.fmtv_card_frame);
            card.setFocusable(true);
            card.setClickable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(activity, 240), dp(activity, 168));
            lp.rightMargin = dp(activity, 12);
            card.setLayoutParams(lp);

            TextView badge = new TextView(activity);
            long when = LastOpened.get(activity, pkg);
            String ago = when > 0 ? LastOpened.describe(activity, when) : "Disponible";
            badge.setText("▶ " + name.toUpperCase(Locale.ROOT) + "  ·  " + (ago != null && !ago.isEmpty() ? ago : "Listo"));
            badge.setTextColor(0xFFD0BCFF);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setSingleLine(true);
            card.addView(badge);

            TextView title = new TextView(activity);
            title.setText(name);
            title.setTextColor(0xFFFFFFFF);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setPadding(0, dp(activity, 6), 0, dp(activity, 4));
            card.addView(title);

            TextView sub = new TextView(activity);
            sub.setText(desc);
            sub.setTextColor(0xCCF3EDF7);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            sub.setMaxLines(2);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(sub);

            // Visual session progress bar
            View barBg = new View(activity);
            GradientDrawable bgDraw = new GradientDrawable();
            bgDraw.setCornerRadius(dp(activity, 3));
            bgDraw.setColor(accent);
            barBg.setBackground(bgDraw);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 5));
            barLp.topMargin = dp(activity, 14);
            card.addView(barBg, barLp);

            attachMicroSpring(card);
            card.setOnClickListener(v -> {
                dialog.dismiss();
                LastOpened.record(activity, pkg);
                RemoteKeys.launch(activity, pkg);
            });
            row.addView(card);
        }

        hsv.addView(row);
        root.addView(hsv);
        dialog.setContentView(root);
        dialog.show();
        if (row.getChildCount() > 0) row.getChildAt(0).requestFocus();
    }

    // =============================================================================================
    // 4. AUDIO-ONLY BLACKOUT SCREEN MODE ("APAGAR PANTALLA / SOLO AUDIO")
    // =============================================================================================

    public static void showBlackoutOverlay(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        final Dialog blackout = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout frame = new FrameLayout(activity);
        frame.setBackgroundColor(0xFF000000);
        frame.setClickable(true);
        frame.setFocusable(true);
        frame.setFocusableInTouchMode(true);

        final TextView hint = new TextView(activity);
        hint.setText("🌑 Modo Solo Audio activo · Pulsa cualquier botón para encender la pantalla");
        hint.setTextColor(0x66FFFFFF);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = dp(activity, 36);
        frame.addView(hint, lp);

        hint.postDelayed(() -> hint.animate().alpha(0f).setDuration(800).start(), 2600L);

        frame.setOnClickListener(v -> blackout.dismiss());
        blackout.setOnKeyListener((d, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                d.dismiss();
            }
            return true;
        });

        blackout.setContentView(frame);
        Window w = blackout.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
            w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            WindowManager.LayoutParams wlp = w.getAttributes();
            wlp.screenBrightness = 0.01f;
            w.setAttributes(wlp);
        }
        blackout.show();
        frame.requestFocus();
    }

    // =============================================================================================
    // 5. UNIVERSAL VOICE & TEXT SEARCH + "¿DÓNDE VER?" CATALOG
    // =============================================================================================

    public static void showUniversalSearchDialog(MainActivity activity) {
        Dialog dialog = createGlassDialog(activity, 0.84f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "🔎 BUSCADOR UNIVERSAL · APPS, PELÍCULAS, SERIES Y YOUTUBE",
                "Escribe o dicta por voz para buscar en tus apps instaladas, catálogo de cine/series y YouTube TV",
                dialog::dismiss);

        LinearLayout searchRow = new LinearLayout(activity);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srLp.topMargin = dp(activity, 10);
        searchRow.setLayoutParams(srLp);

        final EditText input = new EditText(activity);
        input.setHint("Escribe película, serie, app o canal (ej. Dune, El Oso, Movistar, Netflix)...");
        input.setHintTextColor(0x80F3EDF7);
        input.setTextColor(0xFFFFFFFF);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        input.setSingleLine(true);
        input.setPadding(dp(activity, 16), dp(activity, 10), dp(activity, 16), dp(activity, 10));
        input.setBackgroundResource(R.drawable.fmtv_card_frame);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(0, dp(activity, 46), 1f);
        inLp.rightMargin = dp(activity, 10);
        input.setLayoutParams(inLp);
        searchRow.addView(input);

        TextView btnVoice = createActionPill(activity, "🎙️ Voz", v -> {
            try {
                Intent speech = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES");
                speech.putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla ahora para buscar en la TV...");
                activity.startActivity(speech);
                dialog.dismiss();
            } catch (Throwable t) {
                Toast.makeText(activity, "Usa el micrófono del teclado en pantalla o el mando por voz", Toast.LENGTH_SHORT).show();
                input.requestFocus();
            }
        });
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 44));
        vLp.rightMargin = dp(activity, 8);
        searchRow.addView(btnVoice, vLp);

        TextView btnYt = createActionPill(activity, "▶️ Buscar en YouTube", v -> {
            String q = input.getText().toString().trim();
            if (!q.isEmpty()) {
                dialog.dismiss();
                activity.performCompanionSearch(q);
            }
        });
        searchRow.addView(btnYt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 44)));
        root.addView(searchRow);

        final LinearLayout resultsBox = new LinearLayout(activity);
        resultsBox.setOrientation(LinearLayout.VERTICAL);
        resultsBox.setPadding(0, dp(activity, 12), 0, 0);
        root.addView(resultsBox);

        final List<RecentAppItem> allApps = getRecentApps(activity, 60);

        final Runnable[] onlineSearchTask = {null};
        final Consumer<String> runFilter = query -> {
            resultsBox.removeAllViews();
            String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

            // 1. Matching Installed Apps
            LinearLayout appsRow = new LinearLayout(activity);
            appsRow.setOrientation(LinearLayout.HORIZONTAL);
            int matchedApps = 0;
            for (RecentAppItem app : allApps) {
                if (q.isEmpty() || app.label.toLowerCase(Locale.ROOT).contains(q) || app.pkg.toLowerCase(Locale.ROOT).contains(q)) {
                    TextView pill = createActionPill(activity, "📱 " + app.label, v -> {
                        dialog.dismiss();
                        LastOpened.record(activity, app.pkg);
                        RemoteKeys.launch(activity, app.pkg);
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38));
                    lp.rightMargin = dp(activity, 8);
                    appsRow.addView(pill, lp);
                    if (++matchedApps >= 6) break;
                }
            }
            if (matchedApps > 0) {
                TextView header = new TextView(activity);
                header.setText("APLICACIONES EN TU TELEVISOR");
                header.setTextColor(0xFFD0BCFF);
                header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                header.setPadding(0, 0, 0, dp(activity, 6));
                resultsBox.addView(header);
                HorizontalScrollView hsv = new HorizontalScrollView(activity);
                hsv.setHorizontalScrollBarEnabled(false);
                hsv.addView(appsRow);
                resultsBox.addView(hsv);
            }

            if (q.length() >= 2) {
                TextView mediaHeader = new TextView(activity);
                mediaHeader.setText("¿DÓNDE VER \"" + query.trim().toUpperCase(Locale.ROOT) + "\"? · BUSCANDO EN CATÁLOGO...");
                mediaHeader.setTextColor(0xFF80D5C8);
                mediaHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                mediaHeader.setPadding(0, dp(activity, 12), 0, dp(activity, 6));
                resultsBox.addView(mediaHeader);

                final LinearLayout mediaList = new LinearLayout(activity);
                mediaList.setOrientation(LinearLayout.VERTICAL);
                resultsBox.addView(mediaList);

                if (onlineSearchTask[0] != null) MAIN_HANDLER.removeCallbacks(onlineSearchTask[0]);
                final String searchQ = query.trim();
                onlineSearchTask[0] = () -> IO_POOL.execute(() -> {
                    List<String[]> found = queryItunesCatalog(searchQ);
                    MAIN_HANDLER.post(() -> {
                        if (!dialog.isShowing()) return;
                        mediaHeader.setText("🎬 RESULTADOS EN CATÁLOGO Y STREAMING PARA \"" + searchQ.toUpperCase(Locale.ROOT) + "\"");
                        mediaList.removeAllViews();
                        for (String[] item : found) {
                            final String title = item[0];
                            final String meta = item[1];
                            TextView rowBtn = createActionPill(activity,
                                    "🎬 " + title + "  ·  " + meta + "   (Pulsa OK para buscar tráiler o abrir Stremio/App)",
                                    v -> {
                                        dialog.dismiss();
                                        activity.performCompanionSearch(title + " trailer español");
                                    });
                            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
                            rlp.bottomMargin = dp(activity, 6);
                            mediaList.addView(rowBtn, rlp);
                        }
                    });
                });
                MAIN_HANDLER.postDelayed(onlineSearchTask[0], 260L);
            }
        };

        runFilter.accept("");
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                runFilter.accept(s != null ? s.toString() : "");
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        ScrollView sv = wrapInScroll(activity, root);
        dialog.setContentView(sv);
        dialog.show();
        input.requestFocus();
    }

    private interface Consumer<T> {
        void accept(T value);
    }

    private static List<String[]> queryItunesCatalog(String query) {
        List<String[]> out = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            String url = "https://itunes.apple.com/search?country=ES&lang=es_es&limit=5&term="
                    + URLEncoder.encode(query, "UTF-8");
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            try (InputStream in = conn.getInputStream()) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
                JSONObject root = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));
                JSONArray arr = root.optJSONArray("results");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        String title = o.optString("trackName", o.optString("collectionName", ""));
                        if (title.isEmpty()) continue;
                        String genre = o.optString("primaryGenreName", "Cine/TV");
                        String date = o.optString("releaseDate", "");
                        String year = date.length() >= 4 ? date.substring(0, 4) : "";
                        String kind = o.optString("kind", "");
                        String typeLabel = kind.contains("tv") ? "Serie TV" : "Película";
                        out.add(new String[]{title, typeLabel + (year.isEmpty() ? "" : " (" + year + ")") + " · " + genre});
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        if (out.isEmpty()) {
            out.add(new String[]{query, "Buscar directamente en YouTube TV / Stremio"});
        }
        return out;
    }

    // =============================================================================================
    // 6. NATIVE QR CODE GENERATOR & MOBILE COMPANION PAIRING MODAL
    // =============================================================================================

    public static Bitmap generateQrBitmap(String text, int sizePx) {
        try {
            QrCode qr = QrCode.encodeText(text, QrCode.Ecc.MEDIUM);
            int border = 3;
            int modules = qr.size + border * 2;
            Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.drawColor(0xFFFFFFFF);
            Paint darkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            darkPaint.setColor(0xFF121017);
            float cell = (float) sizePx / modules;
            for (int y = 0; y < qr.size; y++) {
                for (int x = 0; x < qr.size; x++) {
                    if (qr.getModule(x, y)) {
                        float l = (x + border) * cell;
                        float t = (y + border) * cell;
                        canvas.drawRect(l, t, l + cell + 0.5f, t + cell + 0.5f, darkPaint);
                    }
                }
            }
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    public static String getLocalIpv4Address() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface nif = interfaces.nextElement();
                if (!nif.isUp() || nif.isLoopback()) continue;
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "192.168.68.71";
    }

    public static void showCompanionQrDialog(Activity activity) {
        Dialog dialog = createGlassDialog(activity, 0.76f);
        LinearLayout root = createDialogContainer(activity);

        String ip = getLocalIpv4Address();
        String token = PhoneCompanionServer.getOrCreateToken(activity);
        String url = "http://" + ip + ":" + PhoneCompanionServer.PORT + "/?token=" + token;
        String shortUrl = "http://" + ip + ":" + PhoneCompanionServer.PORT;

        addDialogHeader(activity, root, "📲 CONECTAR TV AURA (APP MÓVIL Y PANEL WEB ON-AIR)",
                "Escanea con la cámara para abrir TV Aura Web al instante o abre la app TV Aura en tu Android (mDNS automático)",
                dialog::dismiss);

        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.setPadding(0, dp(activity, 14), 0, dp(activity, 8));

        ImageView qrView = new ImageView(activity);
        int qrPx = dp(activity, 210);
        Bitmap qrBmp = generateQrBitmap(url, qrPx);
        if (qrBmp != null) qrView.setImageBitmap(qrBmp);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(qrPx, qrPx);
        qrLp.rightMargin = dp(activity, 24);
        body.addView(qrView, qrLp);

        LinearLayout infoCol = new LinearLayout(activity);
        infoCol.setOrientation(LinearLayout.VERTICAL);

        addInfoLine(activity, infoCol, "🌐 Dirección directa TV Aura (puerto 8765):", shortUrl + "  ·  PIN/Token: " + token, 0xFF80D5C8, 16.5f);
        addInfoLine(activity, infoCol, "📺 Modelo y descubrimiento mDNS:", Build.MODEL + " (Android TV " + Build.VERSION.RELEASE + ") · _tvaura._tcp activo", 0xFFFFFFFF, 14f);
        addInfoLine(activity, infoCol, "✨ Funciones incluidas en TV Aura:",
                "• Trackpad táctil, D-Pad y atajos de teclado desde PC/Mac\n"
                        + "• Look Sheet remoto (subir foto fondo, columnas 4-8, estilos y festivales)\n"
                        + "• Auditoría real de paquetes, NetCheck de trackers y Backup/Restore JSON\n"
                        + "• Lanzador dinámico de todas las apps instaladas en tu televisor",
                0xCCF3EDF7, 13f);

        boolean locked = PhoneCompanionServer.isTokenRequired(activity);
        final TextView btnLock = createActionPill(activity,
                "🔒 Acceso exclusivo con Token QR: " + (locked ? "ACTIVADO" : "Desactivado (LAN abierta)"),
                null);
        btnLock.setOnClickListener(v -> {
            boolean next = !PhoneCompanionServer.isTokenRequired(activity);
            PhoneCompanionServer.setTokenRequired(activity, next);
            btnLock.setText("🔒 Acceso exclusivo con Token QR: " + (next ? "ACTIVADO" : "Desactivado (LAN abierta)"));
            Toast.makeText(activity, next ? "🔒 Solo dispositivos con el QR/Token pueden enviar comandos"
                    : "🌐 Modo LAN estándar activo", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams lockLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38));
        lockLp.topMargin = dp(activity, 10);
        infoCol.addView(btnLock, lockLp);

        body.addView(infoCol);
        root.addView(body);
        dialog.setContentView(root);
        dialog.show();
    }

    private static void addInfoLine(Context ctx, LinearLayout parent, String label, String val, int valColor, float valSp) {
        TextView l = new TextView(ctx);
        l.setText(label);
        l.setTextColor(0xFFD0BCFF);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        l.setPadding(0, dp(ctx, 6), 0, dp(ctx, 2));
        parent.addView(l);

        TextView v = new TextView(ctx);
        v.setText(val);
        v.setTextColor(valColor);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, valSp);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(v);
    }

    // =============================================================================================
    // 7. HOUSEHOLD USER PROFILES ("¿QUIÉN ESTÁ VIENDO?")
    // =============================================================================================

    private static final String[][] PROFILES = {
            {"salon", "🏠 Salón Principal", MaterialThemeHelper.PRESET_SOLAR, "0", String.valueOf(FreeMyTvRepository.TAB_EXPLORE)},
            {"cine", "🍿 Cine Noche", MaterialThemeHelper.PRESET_AMOLED, "2", String.valueOf(FreeMyTvRepository.TAB_MOVIES)},
            {"deportes", "⚽ Deportes y Directo", MaterialThemeHelper.PRESET_OCEAN, "0", String.valueOf(FreeMyTvRepository.TAB_LIVE)},
            {"infantil", "🧸 Infantil y Series", MaterialThemeHelper.PRESET_AURORA, "1", String.valueOf(FreeMyTvRepository.TAB_SHOWS)}
    };

    public static String getActiveProfileLabel(Context ctx) {
        String id = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_PROFILE, "salon");
        for (String[] p : PROFILES) {
            if (p[0].equals(id)) return p[1];
        }
        return PROFILES[0][1];
    }

    public static void applyProfile(MainActivity activity, String[] profile) {
        activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_ACTIVE_PROFILE, profile[0]).apply();
        MaterialThemeHelper.setCurrentPreset(activity, profile[2]);
        MaterialThemeHelper.setNightModeLevel(activity, Integer.parseInt(profile[3]));
        activity.refreshCompanionUi();
        int tab = Integer.parseInt(profile[4]);
        String tabFilter = tab == FreeMyTvRepository.TAB_MOVIES ? "movies"
                : tab == FreeMyTvRepository.TAB_SHOWS ? "shows"
                : tab == FreeMyTvRepository.TAB_LIVE ? "live" : "explore";
        activity.selectCompanionBillboardTab(tabFilter);
        Toast.makeText(activity, "👤 Perfil activo: " + profile[1], Toast.LENGTH_SHORT).show();
    }

    public static String cycleProfile(MainActivity activity) {
        String cur = activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_PROFILE, "salon");
        int nextIdx = 0;
        for (int i = 0; i < PROFILES.length; i++) {
            if (PROFILES[i][0].equals(cur)) {
                nextIdx = (i + 1) % PROFILES.length;
                break;
            }
        }
        applyProfile(activity, PROFILES[nextIdx]);
        return PROFILES[nextIdx][1];
    }

    public static void showProfileSwitcherDialog(MainActivity activity) {
        Dialog dialog = createGlassDialog(activity, 0.76f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "👤 ¿QUIÉN ESTÁ VIENDO LA TELEVISIÓN?",
                "Cada perfil adapta automáticamente el tema Material 3, el filtro ocular y la cartelera principal",
                dialog::dismiss);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(activity, 16), 0, dp(activity, 8));

        String currentId = activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_PROFILE, "salon");

        for (String[] prof : PROFILES) {
            boolean active = prof[0].equals(currentId);
            TextView card = createActionPill(activity, (active ? "✓ " : "") + prof[1], v -> {
                dialog.dismiss();
                applyProfile(activity, prof);
            });
            card.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            card.setPadding(dp(activity, 20), dp(activity, 18), dp(activity, 20), dp(activity, 18));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(activity, 74), 1f);
            lp.rightMargin = dp(activity, 10);
            row.addView(card, lp);
        }

        root.addView(row);
        dialog.setContentView(root);
        dialog.show();
    }

    // =============================================================================================
    // 8. CLEANYOURTV 29-THEME & FESTIVAL ENGINE DIALOG (DOCK, GLASS, SKY, FESTIVALS)
    // =============================================================================================

    public static void showThemeAndFestivalDialog(MainActivity activity) {
        Dialog dialog = createGlassDialog(activity, 0.82f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "🎨 ESTILO VISUAL AVANZADO · DOCK, CRISTAL, CIELO SOLAR Y FESTIVALES",
                "Personaliza el motor gráfico nativo de Aura TV Home sin instalar APKs adicionales",
                dialog::dismiss);

        final SharedPreferences sp = activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        Config cfg = Config.load(activity);

        LinearLayout grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, dp(activity, 10), 0, 0);

        // 1. Glass Style (glass / rim / halo)
        addSettingOptionRow(activity, grid, "✨ Estilo del Anillo de Enfoque (GlassView):",
                new String[][]{
                        {"glass", "Cristal M3 (Glass)"},
                        {"rim", "Borde Fino (Rim)"},
                        {"halo", "Halo Luminoso (Halo)"}
                },
                cfg.glassStyle,
                val -> saveConfigAndRecreate(activity, sp.edit().putString("glass_style", val)));

        // 2. Dock Glass & Single Row
        addSettingOptionRow(activity, grid, "💎 Bandeja del Dock Principal:",
                new String[][]{
                        {"dock_glass_on", "Dock Cristal Esmerilado + Rejilla"},
                        {"dock_glass_off", "Dock Sólido Minimalista"},
                        {"single_row_on", "Modo 1 Sola Fila (Estilo Apple TV)"}
                },
                cfg.singleRow ? "single_row_on" : (cfg.dockGlass ? "dock_glass_on" : "dock_glass_off"),
                val -> {
                    SharedPreferences.Editor ed = sp.edit();
                    if ("single_row_on".equals(val)) {
                        ed.putBoolean("single_row", true).putBoolean("dock_glass", true);
                    } else if ("dock_glass_on".equals(val)) {
                        ed.putBoolean("single_row", false).putBoolean("dock_glass", true);
                    } else {
                        ed.putBoolean("single_row", false).putBoolean("dock_glass", false);
                    }
                    saveConfigAndRecreate(activity, ed);
                });

        // 3. Astronomical Sky Intensity (SkyView)
        addSettingOptionRow(activity, grid, "🌌 Cielo Astronómico en Tiempo Real (Sol, Luna y Estrellas):",
                new String[][]{
                        {"0", "Desactivado (0% GPU)"},
                        {"35", "Sutil (35%)"},
                        {"70", "Inmersivo (70%)"}
                },
                String.valueOf(cfg.skyIntensity > 50 ? 70 : (cfg.skyIntensity > 0 ? 35 : 0)),
                val -> saveConfigAndRecreate(activity, sp.edit().putInt("sky_intensity", Integer.parseInt(val))));

        // 4. Festive Effects (Halloween / Diwali / Dussehra)
        addSettingOptionRow(activity, grid, "🎃 Efectos Festivos Animados (Iconos y Partículas):",
                new String[][]{
                        {"", "Estándar (Sin festival)"},
                        {"halloween", "🎃 Halloween (Murciélagos y Calabaza)"},
                        {"diwali", "🪔 Diwali (Lámpara Diya y Pétalos)"},
                        {"dussehra", "🌼 Dussehra (Campana y Caléndula)"}
                },
                sp.getString("festival", ""),
                val -> saveConfigAndRecreate(activity, sp.edit().putString("festival", val)));

        root.addView(grid);
        ScrollView sv = wrapInScroll(activity, root);
        dialog.setContentView(sv);
        dialog.show();
    }

    private static void addSettingOptionRow(Activity activity, LinearLayout parent, String titleText,
                                            String[][] options, String currentVal, Consumer<String> onSelect) {
        TextView label = new TextView(activity);
        label.setText(titleText);
        label.setTextColor(0xFFD0BCFF);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, dp(activity, 10), 0, dp(activity, 6));
        parent.addView(label);

        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);

        for (String[] opt : options) {
            final String key = opt[0];
            boolean sel = key.equals(currentVal);
            TextView btn = createActionPill(activity, (sel ? "✓ " : "") + opt[1], v -> onSelect.accept(key));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38));
            lp.rightMargin = dp(activity, 8);
            row.addView(btn, lp);
        }
        hsv.addView(row);
        parent.addView(hsv);
    }

    private static void saveConfigAndRecreate(MainActivity activity, SharedPreferences.Editor ed) {
        SharedPreferences sp = activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        ed.putLong(Config.SETTINGS_REVISION_KEY, sp.getLong(Config.SETTINGS_REVISION_KEY, 0L) + 1L).apply();
        activity.recreate();
    }

    // =============================================================================================
    // 9. HARDWARE, CODEC (AV1/HEVC/DOLBY), HDR & REMOTE KEY INSPECTOR
    // =============================================================================================

    public static void showTvInspectorDialog(Activity activity) {
        Dialog dialog = createGlassDialog(activity, 0.84f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "🔍 INSPECTOR DE HARDWARE, CÓDECS Y PROBADOR DE MANDO",
                "Diagnóstico técnico en tiempo real de pantalla, decodificadores multimedia y códigos de botones",
                dialog::dismiss);

        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        Display display = activity.getWindowManager().getDefaultDisplay();
        float hz = display != null ? display.getRefreshRate() : 60f;
        String hdrInfo = "SDR Estándar";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && display != null) {
            Display.HdrCapabilities hdr = display.getHdrCapabilities();
            if (hdr != null && hdr.getSupportedHdrTypes() != null && hdr.getSupportedHdrTypes().length > 0) {
                List<String> types = new ArrayList<>();
                for (int t : hdr.getSupportedHdrTypes()) {
                    if (t == Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION) types.add("Dolby Vision");
                    else if (t == Display.HdrCapabilities.HDR_TYPE_HDR10) types.add("HDR10");
                    else if (t == Display.HdrCapabilities.HDR_TYPE_HLG) types.add("HLG");
                    else if (t == Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS) types.add("HDR10+");
                }
                if (!types.isEmpty()) hdrInfo = TextUtils.join(" · ", types);
            }
        }

        boolean hasAv1 = false, hasHevc = false, hasVp9 = false, hasDolby = false;
        try {
            MediaCodecList mcl = new MediaCodecList(MediaCodecList.ALL_CODECS);
            for (MediaCodecInfo info : mcl.getCodecInfos()) {
                if (info.isEncoder()) continue;
                for (String type : info.getSupportedTypes()) {
                    String lower = type.toLowerCase(Locale.ROOT);
                    if (lower.contains("av01")) hasAv1 = true;
                    if (lower.contains("hevc")) hasHevc = true;
                    if (lower.contains("vp9")) hasVp9 = true;
                    if (lower.contains("ac3") || lower.contains("eac3")) hasDolby = true;
                }
            }
        } catch (Throwable ignored) {
        }

        LinearLayout infoCard = createSectionCard(activity);
        addInfoLine(activity, infoCard, "🖥️ Pantalla y Rango Dinámico:",
                dm.widthPixels + "×" + dm.heightPixels + " px @ " + Math.round(hz) + " Hz  ·  " + hdrInfo,
                0xFFFFFFFF, 15f);
        addInfoLine(activity, infoCard, "🎞️ Decodificadores por Hardware:",
                "HEVC 10-bit: " + (hasHevc ? "✓ Sí" : "✗ No")
                        + "   ·   VP9 4K: " + (hasVp9 ? "✓ Sí" : "✗ No")
                        + "   ·   AV1: " + (hasAv1 ? "✓ Sí" : "✗ No")
                        + "   ·   Dolby Audio (AC3/E-AC3): " + (hasDolby ? "✓ Sí" : "✗ No"),
                0xFF80D5C8, 14f);
        addInfoLine(activity, infoCard, "⚙️ Procesador y Temperatura:",
                Build.MODEL + " (" + Build.HARDWARE + ")  ·  " + MaterialThemeHelper.getCpuAndTempSummary()
                        + "  ·  IP: " + getLocalIpv4Address(),
                0xFFE6E0E9, 14f);

        // Privacy, Real Bloat Audit & ADB Security Traffic Light (from cleanyourtv-website audit)
        TvPrivacyAudit.FullAudit audit = TvPrivacyAudit.auditPackages(activity);
        String bloatLine = audit.hasPostOtaAlert()
                ? "🟡 Atención post-OTA: " + audit.reactivatedBloat.size() + " paquete(s) de telemetría/anuncios activos"
                : "🟢 Limpieza verificada: 0 paquetes de anuncios/telemetría activos · " + audit.userAppsCount + " apps de usuario";
        addInfoLine(activity, infoCard, "🧹 Auditoría Real de Paquetes (Plan First):", bloatLine,
                audit.hasPostOtaAlert() ? 0xFFFFD88D : 0xFF80D5C8, 13.5f);

        final TextView adbStatusTv = new TextView(activity);
        adbStatusTv.setText("⏳ Comprobando seguridad ADB (:5555)...");
        adbStatusTv.setTextColor(0xFFE6E0E9);
        adbStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        adbStatusTv.setPadding(0, dp(activity, 6), 0, dp(activity, 4));
        infoCard.addView(adbStatusTv);

        IO_POOL.execute(() -> {
            TvPrivacyAudit.AdbSecurityStatus adb = TvPrivacyAudit.inspectAdbSecurity(activity);
            MAIN_HANDLER.post(() -> {
                if (dialog.isShowing()) adbStatusTv.setText("🔐 Seguridad ADB: " + adb.describeSpanish());
            });
        });

        final TextView netCheckTv = new TextView(activity);
        netCheckTv.setText("🛡️ NetCheck DNS: Pulsa el botón inferior para verificar el bloqueo real de trackers");
        netCheckTv.setTextColor(0xFFD0BCFF);
        netCheckTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        netCheckTv.setPadding(0, dp(activity, 4), 0, dp(activity, 8));
        infoCard.addView(netCheckTv);

        LinearLayout actionsRow = new LinearLayout(activity);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnNetCheck = createActionPill(activity, "🛡️ Probar Bloqueo DNS (NetCheck)", v -> {
            netCheckTv.setText("⏳ Probando servidores de control y trackers (Alphonso, Xiaomi, Google Ads)...");
            IO_POOL.execute(() -> {
                TvPrivacyAudit.NetCheckReport rep = TvPrivacyAudit.runNetCheck();
                StringBuilder sb = new StringBuilder(rep.summarySpanish()).append("\n");
                for (TvPrivacyAudit.NetHostResult h : rep.hosts) {
                    String icon = "blocked".equals(h.status) ? "✅" : ("reachable".equals(h.status) ? "⚠️" : "⏳");
                    sb.append(icon).append(" ").append(h.name).append(" (").append(h.status).append(")   ");
                }
                MAIN_HANDLER.post(() -> {
                    if (dialog.isShowing()) netCheckTv.setText(sb.toString().trim());
                });
            });
        });
        LinearLayout.LayoutParams ncLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38));
        ncLp.rightMargin = dp(activity, 10);
        actionsRow.addView(btnNetCheck, ncLp);

        TextView btnPrivacyAds = createActionPill(activity, "🔒 Ajustes Privacidad / ID Anuncios", v -> {
            try {
                activity.startActivity(new Intent(Settings.ACTION_PRIVACY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable t) {
                try {
                    activity.startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Throwable ignored) {
                }
            }
        });
        actionsRow.addView(btnPrivacyAds, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38)));
        infoCard.addView(actionsRow);

        final TextView keyTesterTv = new TextView(activity);
        keyTesterTv.setText("🎮 PROBADOR DE MANDO: Pulsa cualquier botón de tu mando a distancia para ver su código (BACK para salir)");
        keyTesterTv.setTextColor(0xFFFFB4A8);
        keyTesterTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        keyTesterTv.setTypeface(Typeface.DEFAULT_BOLD);
        keyTesterTv.setPadding(0, dp(activity, 10), 0, dp(activity, 4));
        infoCard.addView(keyTesterTv);

        root.addView(infoCard);

        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                d.dismiss();
                return true;
            }
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                String name = KeyEvent.keyCodeToString(keyCode);
                keyTesterTv.setText("🎮 Botón detectado: " + name + "   ·   keyCode=" + keyCode
                        + "   ·   scanCode=" + event.getScanCode());
            }
            return false;
        });

        ScrollView sv = wrapInScroll(activity, root);
        dialog.setContentView(sv);
        dialog.show();
        btnNetCheck.requestFocus();
    }

    // =============================================================================================
    // 10. WORLD CLOCK & FILE/USB MANAGER
    // =============================================================================================

    public static void showWorldClockDialog(Activity activity) {
        Dialog dialog = createGlassDialog(activity, 0.78f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "🌍 RELOJ MUNDIAL EN TIEMPO REAL",
                "Hora actual sincronizada en las principales capitales del mundo",
                dialog::dismiss);

        String[][] zones = {
                {"Adra / Madrid", "Europe/Madrid", "🇪🇸"},
                {"Londres", "Europe/London", "🇬🇧"},
                {"Nueva York", "America/New_York", "🇺🇸"},
                {"Buenos Aires", "America/Argentina/Buenos_Aires", "🇦🇷"},
                {"Tokio", "Asia/Tokyo", "🇯🇵"}
        };

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(activity, 14), 0, dp(activity, 8));

        Date now = new Date();
        for (String[] z : zones) {
            LinearLayout card = createSectionCard(activity);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = dp(activity, 8);
            card.setLayoutParams(lp);
            card.setGravity(Gravity.CENTER);

            TimeZone tz = TimeZone.getTimeZone(z[1]);
            SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.ROOT);
            sdf.setTimeZone(tz);
            Calendar cal = Calendar.getInstance(tz);
            int hr = cal.get(Calendar.HOUR_OF_DAY);
            boolean isDay = hr >= 7 && hr < 20;

            TextView city = new TextView(activity);
            city.setText(z[2] + " " + z[0]);
            city.setTextColor(0xFFD0BCFF);
            city.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            city.setTypeface(Typeface.DEFAULT_BOLD);
            city.setGravity(Gravity.CENTER);
            card.addView(city);

            TextView time = new TextView(activity);
            time.setText((isDay ? "☀️ " : "🌙 ") + sdf.format(now));
            time.setTextColor(0xFFFFFFFF);
            time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f);
            time.setTypeface(Typeface.DEFAULT_BOLD);
            time.setPadding(0, dp(activity, 8), 0, dp(activity, 4));
            time.setGravity(Gravity.CENTER);
            card.addView(time);

            row.addView(card);
        }

        root.addView(row);
        dialog.setContentView(root);
        dialog.show();
    }

    public static void openFileManager(Activity activity) {
        String[] fileApps = {
                "com.lonelycatgames.Xplore",
                "com.ghisler.android.TotalCommander",
                "me.zhanghai.android.files",
                "com.CxFileExplorer",
                "com.xiaomi.mitv.mediaexplorer",
                "com.android.documentsui"
        };
        PackageManager pm = activity.getPackageManager();
        for (String pkg : fileApps) {
            Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (i == null) i = pm.getLaunchIntentForPackage(pkg);
            if (i != null) {
                try {
                    activity.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                } catch (Throwable ignored) {
                }
            }
        }
        try {
            activity.startActivity(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) {
            Toast.makeText(activity, "Abriendo Almacenamiento del Sistema", Toast.LENGTH_SHORT).show();
        }
    }

    // =============================================================================================
    // 11. 5-DAY WEATHER FORECAST + CITY SWITCHER
    // =============================================================================================

    private static final String[][] SPANISH_CITIES = {
            {"Adra, Almería", "36.7496", "-3.0206"},
            {"Almería", "36.8340", "-2.4637"},
            {"Granada", "37.1773", "-3.5986"},
            {"Málaga", "36.7213", "-4.4214"},
            {"Madrid", "40.4168", "-3.7038"},
            {"Barcelona", "41.3874", "2.1686"},
            {"Sevilla", "37.3891", "-5.9845"},
            {"Valencia", "39.4699", "-0.3763"}
    };

    public static void showWeatherForecastDialog(MainActivity activity) {
        Dialog dialog = createGlassDialog(activity, 0.84f);
        LinearLayout root = createDialogContainer(activity);

        SharedPreferences prefs = activity.getSharedPreferences(FreeMyTvRepository.PREFS_CACHE, Context.MODE_PRIVATE);
        String city = prefs.getString(FreeMyTvRepository.KEY_CITY_NAME, FreeMyTvRepository.DEFAULT_CITY);
        String lat = prefs.getString(FreeMyTvRepository.KEY_CITY_LAT, FreeMyTvRepository.DEFAULT_LAT);
        String lon = prefs.getString(FreeMyTvRepository.KEY_CITY_LON, FreeMyTvRepository.DEFAULT_LON);

        addDialogHeader(activity, root, "🌤️ PREVISIÓN METEOROLÓGICA DE 5 DÍAS · " + city.toUpperCase(Locale.ROOT),
                "Datos en tiempo real de Open-Meteo · Selecciona cualquier ciudad para cambiar la ubicación del Launcher",
                dialog::dismiss);

        final LinearLayout daysRow = new LinearLayout(activity);
        daysRow.setOrientation(LinearLayout.HORIZONTAL);
        daysRow.setPadding(0, dp(activity, 12), 0, dp(activity, 14));
        TextView loading = new TextView(activity);
        loading.setText("⏳ Cargando previsión de 5 días para " + city + "...");
        loading.setTextColor(0xFFFFFFFF);
        daysRow.addView(loading);
        root.addView(daysRow);

        TextView cityHeader = new TextView(activity);
        cityHeader.setText("📍 CAMBIAR CIUDAD DEL CLIMA:");
        cityHeader.setTextColor(0xFFD0BCFF);
        cityHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        cityHeader.setTypeface(Typeface.DEFAULT_BOLD);
        cityHeader.setPadding(0, dp(activity, 4), 0, dp(activity, 6));
        root.addView(cityHeader);

        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout cityRow = new LinearLayout(activity);
        cityRow.setOrientation(LinearLayout.HORIZONTAL);
        for (String[] c : SPANISH_CITIES) {
            final String cName = c[0];
            final String cLat = c[1];
            final String cLon = c[2];
            TextView pill = createActionPill(activity, (cName.equals(city) ? "✓ " : "📍 ") + cName, v -> {
                prefs.edit()
                        .putString(FreeMyTvRepository.KEY_CITY_NAME, cName)
                        .putString(FreeMyTvRepository.KEY_CITY_LAT, cLat)
                        .putString(FreeMyTvRepository.KEY_CITY_LON, cLon)
                        .putLong("wx_ts", 0L)
                        .apply();
                FreeMyTvRepository.get(activity).refreshIfNeeded(true);
                Toast.makeText(activity, "🌤️ Ciudad actualizada a " + cName, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                showWeatherForecastDialog(activity);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38));
            lp.rightMargin = dp(activity, 8);
            cityRow.addView(pill, lp);
        }
        hsv.addView(cityRow);
        root.addView(hsv);

        dialog.setContentView(root);
        dialog.show();

        IO_POOL.execute(() -> {
            HttpURLConnection conn = null;
            try {
                String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=Europe%2FMadrid&forecast_days=5";
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                try (InputStream in = conn.getInputStream()) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
                    JSONObject json = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));
                    JSONObject daily = json.optJSONObject("daily");
                    if (daily != null) {
                        JSONArray times = daily.optJSONArray("time");
                        JSONArray codes = daily.optJSONArray("weather_code");
                        JSONArray maxs = daily.optJSONArray("temperature_2m_max");
                        JSONArray mins = daily.optJSONArray("temperature_2m_min");
                        JSONArray rains = daily.optJSONArray("precipitation_probability_max");

                        MAIN_HANDLER.post(() -> {
                            if (!dialog.isShowing() || times == null) return;
                            daysRow.removeAllViews();
                            for (int i = 0; i < Math.min(5, times.length()); i++) {
                                String dateStr = times.optString(i, "");
                                int code = codes != null ? codes.optInt(i, 0) : 0;
                                int max = maxs != null ? (int) Math.round(maxs.optDouble(i, 22)) : 22;
                                int min = mins != null ? (int) Math.round(mins.optDouble(i, 14)) : 14;
                                int rain = rains != null ? rains.optInt(i, 0) : 0;

                                LinearLayout dCard = createSectionCard(activity);
                                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                                dlp.rightMargin = dp(activity, 8);
                                dCard.setLayoutParams(dlp);
                                dCard.setGravity(Gravity.CENTER);

                                TextView dTitle = new TextView(activity);
                                dTitle.setText(i == 0 ? "HOY" : (i == 1 ? "MAÑANA" : dateStr.substring(Math.max(0, dateStr.length() - 5))));
                                dTitle.setTextColor(0xFFD0BCFF);
                                dTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                                dTitle.setTypeface(Typeface.DEFAULT_BOLD);
                                dCard.addView(dTitle);

                                TextView dEmoji = new TextView(activity);
                                dEmoji.setText(FreeMyTvRepository.codeToEmoji(code, true) + " " + max + "° / " + min + "°");
                                dEmoji.setTextColor(0xFFFFFFFF);
                                dEmoji.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
                                dEmoji.setTypeface(Typeface.DEFAULT_BOLD);
                                dEmoji.setPadding(0, dp(activity, 6), 0, dp(activity, 4));
                                dCard.addView(dEmoji);

                                TextView dCond = new TextView(activity);
                                dCond.setText(FreeMyTvRepository.codeToSpanish(code, true) + (rain > 0 ? " · 💧" + rain + "%" : ""));
                                dCond.setTextColor(0xCCF3EDF7);
                                dCond.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                                dCond.setSingleLine(true);
                                dCard.addView(dCond);

                                daysRow.addView(dCard);
                            }
                        });
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    // =============================================================================================
    // 12. BLUETOOTH HEADPHONES QUICK PICKER & QUIET GUARD + STREAMING SCOREBOARD MODAL
    // =============================================================================================

    public static void showBluetoothQuickDialog(Activity activity) {
        Dialog dialog = createGlassDialog(activity, 0.74f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "🎧 AUDIO BLUETOOTH Y PROTECCIÓN NOCTURNA (QUIET GUARD)",
                "Gestiona tus auriculares emparejados y evita que el altavoz de la TV suene por accidente de noche",
                dialog::dismiss);

        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(activity, 10), 0, dp(activity, 10));

        TextView currentStatus = new TextView(activity);
        currentStatus.setText("Salida actual: " + MaterialThemeHelper.getBluetoothAudioStatus(activity));
        currentStatus.setTextColor(0xFF80D5C8);
        currentStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        currentStatus.setTypeface(Typeface.DEFAULT_BOLD);
        currentStatus.setPadding(0, 0, 0, dp(activity, 10));
        list.addView(currentStatus);

        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter != null && adapter.isEnabled()) {
                Set<BluetoothDevice> bonded = adapter.getBondedDevices();
                if (bonded != null && !bonded.isEmpty()) {
                    for (BluetoothDevice dev : bonded) {
                        String name = dev.getName();
                        if (name == null || name.isEmpty()) name = dev.getAddress();
                        int batt = -1;
                        try {
                            Method m = dev.getClass().getMethod("getBatteryLevel");
                            Object res = m.invoke(dev);
                            if (res instanceof Integer) batt = (Integer) res;
                        } catch (Throwable ignored) {
                        }
                        String label = "🎧 " + name + (batt >= 0 && batt <= 100 ? "  ·  🔋 " + batt + "%" : "  ·  Emparejado");
                        TextView row = createActionPill(activity, label, v -> {
                            dialog.dismiss();
                            MaterialThemeHelper.openBluetoothSettings(activity);
                        });
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 42));
                        lp.bottomMargin = dp(activity, 8);
                        list.addView(row, lp);
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        SharedPreferences sp = activity.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        boolean quietGuard = sp.getBoolean(KEY_BT_QUIET_GUARD, true);
        final TextView btnQuiet = createActionPill(activity,
                "🛡️ Quiet Guard Nocturno: " + (quietGuard ? "Activado (Silencia TV si se desconecta el auricular)" : "Desactivado"),
                null);
        btnQuiet.setOnClickListener(v -> {
            boolean next = !sp.getBoolean(KEY_BT_QUIET_GUARD, true);
            sp.edit().putBoolean(KEY_BT_QUIET_GUARD, next).apply();
            btnQuiet.setText("🛡️ Quiet Guard Nocturno: " + (next ? "Activado (Silencia TV si se desconecta el auricular)" : "Desactivado"));
        });
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 42));
        qlp.bottomMargin = dp(activity, 8);
        list.addView(btnQuiet, qlp);

        TextView btnOpenBt = createActionPill(activity, "⚙️ Abrir Ajustes Bluetooth de Android TV", v -> {
            dialog.dismiss();
            MaterialThemeHelper.openBluetoothSettings(activity);
        });
        list.addView(btnOpenBt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 42)));

        root.addView(list);
        dialog.setContentView(root);
        dialog.show();
    }

    public static void showScoreboardDialog(Activity activity) {
        Dialog dialog = createGlassDialog(activity, 0.76f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "📊 ESTADÍSTICAS DE USO DE PLATAFORMAS DE STREAMING",
                "Pulsa OK sobre cualquier plataforma para abrirla directamente",
                dialog::dismiss);

        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(activity, 12), 0, 0);

        List<RecentAppItem> apps = getRecentApps(activity, 8);
        for (RecentAppItem item : apps) {
            String ago = item.lastTimeUsed > 0 ? LastOpened.describe(activity, item.lastTimeUsed) : "Lista";
            TextView btn = createActionPill(activity,
                    "📺 " + item.label + "   ·   Última sesión: " + (ago != null && !ago.isEmpty() ? ago : "Disponible"),
                    v -> {
                        dialog.dismiss();
                        LastOpened.record(activity, item.pkg);
                        RemoteKeys.launch(activity, item.pkg);
                    });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 42));
            lp.bottomMargin = dp(activity, 6);
            list.addView(btn, lp);
        }

        root.addView(list);
        ScrollView sv = wrapInScroll(activity, root);
        dialog.setContentView(sv);
        dialog.show();
    }

    // =============================================================================================
    // 13. 60-SECOND SLEEP TIMER FLOATING WARNING DIALOG
    // =============================================================================================

    public static void showSleepWarningDialog(MainActivity activity, Runnable onSleepNow) {
        if (activity == null || activity.isFinishing()) return;
        Dialog dialog = createGlassDialog(activity, 0.64f);
        LinearLayout root = createDialogContainer(activity);

        addDialogHeader(activity, root, "⏰ APAGADO AUTOMÁTICO EN 60 SEGUNDOS",
                "El temporizador Sleep está a punto de apagar o suspender la pantalla del televisor",
                dialog::dismiss);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(activity, 14), 0, 0);

        final boolean[] cancelled = {false};

        TextView btnExtend = createActionPill(activity, "➕ Añadir +15 minutos", v -> {
            cancelled[0] = true;
            MaterialThemeHelper.setSleepTimerMinutes(15);
            activity.refreshCompanionUi();
            Toast.makeText(activity, "⏰ Temporizador ampliado +15 min", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(activity, 46), 1f);
        lp1.rightMargin = dp(activity, 10);
        row.addView(btnExtend, lp1);

        TextView btnCancel = createActionPill(activity, "✖ Cancelar apagado", v -> {
            cancelled[0] = true;
            MaterialThemeHelper.setSleepTimerMinutes(0);
            activity.refreshCompanionUi();
            Toast.makeText(activity, "⏰ Temporizador Sleep desactivado", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(activity, 46), 1f);
        row.addView(btnCancel, lp2);

        root.addView(row);
        dialog.setContentView(root);
        dialog.show();
        btnExtend.requestFocus();

        MAIN_HANDLER.postDelayed(() -> {
            if (!cancelled[0] && MaterialThemeHelper.getSleepRemainingMinutes() <= 1) {
                if (dialog.isShowing()) dialog.dismiss();
                if (onSleepNow != null) onSleepNow.run();
            }
        }, 60_000L);
    }

    // =============================================================================================
    // UI HELPERS (MATERIAL DESIGN 3 GLASS DIALOGS & MICRO-INTERACTIONS)
    // =============================================================================================

    private static Dialog createGlassDialog(Activity activity, float widthRatio) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * widthRatio), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.68f);
        }
        return dialog;
    }

    private static LinearLayout createDialogContainer(Context ctx) {
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int p = dp(ctx, 22);
        root.setPadding(p, p, p, p);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        return root;
    }

    private static LinearLayout createSectionCard(Context ctx) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.fmtv_card_frame);
        int p = dp(ctx, 16);
        card.setPadding(p, p, p, p);
        return card;
    }

    private static ScrollView wrapInScroll(Context ctx, View content) {
        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipChildren(false);
        sv.setClipToPadding(false);
        sv.addView(content);
        return sv;
    }

    private static void addDialogHeader(Context ctx, LinearLayout root, String kicker, String subtitle, Runnable onClose) {
        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(ctx);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.rightMargin = dp(ctx, 12);
        titles.setLayoutParams(tLp);

        TextView kTv = new TextView(ctx);
        kTv.setText(kicker);
        kTv.setTextColor(0xFFD0BCFF);
        kTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        kTv.setTypeface(Typeface.DEFAULT_BOLD);
        kTv.setLetterSpacing(0.08f);
        titles.addView(kTv);

        TextView sTv = new TextView(ctx);
        sTv.setText(subtitle);
        sTv.setTextColor(0xE6FFFFFF);
        sTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        sTv.setPadding(0, dp(ctx, 2), 0, 0);
        titles.addView(sTv);

        top.addView(titles);

        TextView closeBtn = createActionPill(ctx, "Cerrar", v -> onClose.run());
        top.addView(closeBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(ctx, 36)));

        root.addView(top);
    }

    public static TextView createActionPill(Context ctx, String text, View.OnClickListener listener) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(ctx.getColorStateList(R.drawable.fmtv_tab_text));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        tv.setPadding(dp(ctx, 14), dp(ctx, 6), dp(ctx, 14), dp(ctx, 6));
        tv.setBackgroundResource(R.drawable.fmtv_tab_bg);
        tv.setFocusable(true);
        tv.setClickable(true);
        if (listener != null) tv.setOnClickListener(listener);
        attachMicroSpring(tv);
        return tv;
    }

    public static void attachMicroSpring(View view) {
        if (view == null) return;
        view.setOnFocusChangeListener((v, hasFocus) -> {
            v.animate().cancel();
            v.animate()
                    .scaleX(hasFocus ? 1.045f : 1f)
                    .scaleY(hasFocus ? 1.045f : 1f)
                    .setDuration(135)
                    .start();
        });
    }

    private static int dp(Context ctx, int val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
