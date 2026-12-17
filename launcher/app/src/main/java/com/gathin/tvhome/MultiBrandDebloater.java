package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Multi-Brand Safe Debloat Catalog, Restore Snapshot Engine & Visual Debloat Studio
 * inspired by CleanMyTV's model-specific package lists (derived from CleanYourTV examples/).
 * Strictly uses reversible `pm disable-user --user 0` semantics (NEVER `pm uninstall`).
 */
public final class MultiBrandDebloater {

    public static final String PROFILE_XIAOMI = "xiaomi";
    public static final String PROFILE_GOOGLE_TV = "googletv";
    public static final String PROFILE_TCL = "tcl";
    public static final String PROFILE_SONY = "sony";
    public static final String PROFILE_PHILIPS_HISENSE = "philips_hisense";
    public static final String PROFILE_UNIVERSAL = "universal";

    public static final class BloatSpec {
        public final String pkg;
        public final String brandProfile;
        public final String category; // "ads" | "telemetry" | "bloat" | "launcher"
        public final String title;
        public final String safetyNote;

        public BloatSpec(String pkg, String brandProfile, String category, String title, String safetyNote) {
            this.pkg = pkg;
            this.brandProfile = brandProfile;
            this.category = category;
            this.title = title;
            this.safetyNote = safetyNote;
        }
    }

    public static final class LiveBloatItem {
        public final BloatSpec spec;
        public final boolean installed;
        public final boolean enabled;

        public LiveBloatItem(BloatSpec spec, boolean installed, boolean enabled) {
            this.spec = spec;
            this.installed = installed;
            this.enabled = enabled;
        }
    }

    private static final List<BloatSpec> CATALOG = buildCatalog();

    private MultiBrandDebloater() {
    }

    private static List<BloatSpec> buildCatalog() {
        List<BloatSpec> c = new ArrayList<>();
        // 1. Universal Android TV / Google TV Ads & ACR Telemetry
        c.add(new BloatSpec("com.google.android.tvrecommendations", PROFILE_UNIVERSAL, "ads",
                "Carrusel de anuncios Android TV", "Seguro desactivar: elimina banners promocionales de fábrica"));
        c.add(new BloatSpec("com.android.tv.settings.overlay.partner", PROFILE_UNIVERSAL, "ads",
                "Overlay promocional Partner", "Seguro desactivar"));
        c.add(new BloatSpec("com.alphonso.pulse", PROFILE_UNIVERSAL, "telemetry",
                "Alphonso ACR Audio/Video Tracking", "Seguro desactivar: bloquea reconocimiento comercial ACR"));
        c.add(new BloatSpec("tv.alphonso.service", PROFILE_UNIVERSAL, "telemetry",
                "Servicio Alphonso ACR", "Seguro desactivar"));
        c.add(new BloatSpec("com.glance.tv", PROFILE_UNIVERSAL, "ads",
                "Glance Lockscreen Ads", "Seguro desactivar"));
        c.add(new BloatSpec("com.sensara.tv", PROFILE_UNIVERSAL, "ads",
                "Sensara TV Recommendations", "Seguro desactivar"));
        c.add(new BloatSpec("com.google.android.feedback", PROFILE_UNIVERSAL, "telemetry",
                "Google Feedback Telemetry", "Seguro desactivar"));
        c.add(new BloatSpec("com.android.settings.intelligence", PROFILE_UNIVERSAL, "bloat",
                "Sugerencias indexadas de Ajustes", "Ahorra ~45 MB de RAM en TVs de 1.5 GB"));
        c.add(new BloatSpec("com.google.android.videos", PROFILE_UNIVERSAL, "bloat",
                "Google Play Películas (Legacy)", "Seguro desactivar si no compras en Google TV Movies"));
        c.add(new BloatSpec("com.google.android.play.games", PROFILE_UNIVERSAL, "bloat",
                "Google Play Juegos", "Seguro si no usas logros Play Games"));

        // 2. Xiaomi Mi TV / PatchWall
        c.add(new BloatSpec("com.mitv.tvhome.atv", PROFILE_XIAOMI, "launcher",
                "Xiaomi PatchWall Home", "Libera >120 MB RAM. Mantener Aura TV Home activo"));
        c.add(new BloatSpec("com.mitv.tvhome.mitvplus", PROFILE_XIAOMI, "bloat",
                "Xiaomi MiTV+ Canales Ads", "Seguro desactivar"));
        c.add(new BloatSpec("mitv.service", PROFILE_XIAOMI, "telemetry",
                "Xiaomi Background Service", "Seguro desactivar; reactivar solo para diagnóstico Xiaomi"));
        c.add(new BloatSpec("com.xiaomi.statistic", PROFILE_XIAOMI, "telemetry",
                "Xiaomi Statistic Telemetry", "Seguro desactivar: corta envío de métricas MIUI TV"));
        c.add(new BloatSpec("com.miui.analytics", PROFILE_XIAOMI, "telemetry",
                "MIUI Analytics", "Seguro desactivar"));
        c.add(new BloatSpec("com.xiaomi.joyose", PROFILE_XIAOMI, "telemetry",
                "Xiaomi Joyose Cloud Control", "Seguro desactivar"));
        c.add(new BloatSpec("com.xiaomi.mitv.advert", PROFILE_XIAOMI, "ads",
                "Motor de anuncios Mi TV", "Seguro desactivar"));
        c.add(new BloatSpec("com.xiaomi.mitv.shop", PROFILE_XIAOMI, "bloat",
                "Tienda Xiaomi Mi Shop", "Seguro desactivar"));
        c.add(new BloatSpec("com.xiaomi.mitv.updateservice", PROFILE_XIAOMI, "bloat",
                "Actualizador OTA Xiaomi", "Reactivar temporalmente si deseas buscar firmware oficial"));

        // 3. Google TV / Chromecast
        c.add(new BloatSpec("com.google.android.apps.tv.launcherx", PROFILE_GOOGLE_TV, "launcher",
                "Google TV Stock Launcher", "NO desactivar en Skyworth/Coocaa con perfiles secundarios"));
        c.add(new BloatSpec("com.google.android.tungsten.setupwraith", PROFILE_GOOGLE_TV, "launcher",
                "Google TV SetupWraith Guard", "Si usas Google Cast en Chromecast, revisa guía CastFix"));

        // 4. TCL
        c.add(new BloatSpec("com.tcl.cyberui", PROFILE_TCL, "launcher",
                "TCL Channel / CyberUI Ads", "Seguro desactivar con Aura TV Home como Inicio"));
        c.add(new BloatSpec("com.tcl.messagebox", PROFILE_TCL, "ads",
                "Notificaciones promocionales TCL", "Seguro desactivar"));
        c.add(new BloatSpec("com.tcl.partnercustomizer", PROFILE_TCL, "bloat",
                "Personalizador comercial TCL", "Seguro desactivar"));

        // 5. Sony BRAVIA
        c.add(new BloatSpec("com.sony.dtv.promotions", PROFILE_SONY, "ads",
                "Promociones Sony BRAVIA", "Seguro desactivar"));
        c.add(new BloatSpec("com.sony.dtv.sonyshelf", PROFILE_SONY, "ads",
                "Estante promocional Sony Featured", "Seguro desactivar"));
        c.add(new BloatSpec("com.sony.dtv.bravialifehack", PROFILE_SONY, "bloat",
                "Sony Living Decor / Tips", "Seguro desactivar"));

        // 6. Philips & Hisense
        c.add(new BloatSpec("org.droidtv.leanbackcustomizer", PROFILE_PHILIPS_HISENSE, "ads",
                "Banners Philips Smart TV", "Seguro desactivar"));
        c.add(new BloatSpec("com.hisense.tv.advertisement", PROFILE_PHILIPS_HISENSE, "ads",
                "Servicio de anuncios Hisense", "Seguro desactivar"));

        return Collections.unmodifiableList(c);
    }

    public static List<BloatSpec> getCatalog() {
        return CATALOG;
    }

    /** Pure-JVM brand profile detector (JUnit testable). */
    public static String detectBrandProfile(String manufacturer, String brand, String model) {
        String combined = ((manufacturer != null ? manufacturer : "") + " "
                + (brand != null ? brand : "") + " "
                + (model != null ? model : "")).toLowerCase(Locale.US);
        if (combined.contains("xiaomi") || combined.contains("mitv") || combined.contains("redmi")) {
            return PROFILE_XIAOMI;
        }
        if (combined.contains("tcl") || combined.contains("iffalcon") || combined.contains("thomson")) {
            return PROFILE_TCL;
        }
        if (combined.contains("sony") || combined.contains("bravia")) {
            return PROFILE_SONY;
        }
        if (combined.contains("philips") || combined.contains("tpvision") || combined.contains("hisense")) {
            return PROFILE_PHILIPS_HISENSE;
        }
        if (combined.contains("chromecast") || combined.contains("google")) {
            return PROFILE_GOOGLE_TV;
        }
        return PROFILE_UNIVERSAL;
    }

    public static String getProfileDisplayName(String profile) {
        if (profile == null) return "Universal Android TV";
        switch (profile) {
            case PROFILE_XIAOMI:
                return "Xiaomi Mi TV / PatchWall";
            case PROFILE_TCL:
                return "TCL / iFFALCON Android & Google TV";
            case PROFILE_SONY:
                return "Sony BRAVIA";
            case PROFILE_PHILIPS_HISENSE:
                return "Philips & Hisense Android TV";
            case PROFILE_GOOGLE_TV:
                return "Google TV / Chromecast";
            default:
                return "Universal Android TV";
        }
    }

    /** Generates a strictly safe, reversible ADB shell script (never uses `pm uninstall`). */
    public static String generateReversibleAdbCommands(List<String> packages, boolean enable) {
        if (packages == null || packages.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        String verb = enable ? "pm enable --user 0 " : "pm disable-user --user 0 ";
        for (String raw : packages) {
            if (raw == null) continue;
            String pkg = raw.trim();
            if (!isSafePackageIdentifier(pkg)) continue;
            if ("com.gathin.tvhome".equals(pkg) || "com.gathin.tvcompanion".equals(pkg)) continue;
            sb.append(verb).append(pkg).append("\n");
        }
        return sb.toString().trim();
    }

    public static boolean isSafePackageIdentifier(String pkg) {
        if (pkg == null || pkg.length() < 3 || pkg.length() > 120 || !pkg.contains(".")) return false;
        for (int i = 0; i < pkg.length(); i++) {
            char c = pkg.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '_';
            if (!ok) return false;
        }
        return true;
    }

    public static List<LiveBloatItem> inspectDevice(Context ctx) {
        List<LiveBloatItem> list = new ArrayList<>();
        if (ctx == null) return list;
        PackageManager pm = ctx.getPackageManager();
        boolean keepStock = FirmwareHandoverHelper.requiresStockLauncherRetention(Build.MANUFACTURER, Build.BRAND);

        for (BloatSpec spec : CATALOG) {
            if (keepStock && "launcher".equals(spec.category)) continue;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(spec.pkg, 0);
                if (ai != null) {
                    list.add(new LiveBloatItem(spec, true, ai.enabled));
                }
            } catch (PackageManager.NameNotFoundException notInstalled) {
                // Only show packages relevant to this TV or universal list if requested
            }
        }
        return list;
    }

    /** Creates a local JSON restore point snapshot of all currently enabled packages before debloating. */
    public static JSONObject createRestoreSnapshot(Context ctx) {
        JSONObject snap = new JSONObject();
        try {
            snap.put("format", "auratv-restore-point-v1");
            snap.put("timestamp", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(new Date()));
            snap.put("model", Build.MODEL);
            snap.put("device", Build.DEVICE);
            snap.put("profile", detectBrandProfile(Build.MANUFACTURER, Build.BRAND, Build.MODEL));

            JSONArray enabledPkgs = new JSONArray();
            if (ctx != null) {
                List<PackageInfo> pkgs = ctx.getPackageManager().getInstalledPackages(0);
                for (PackageInfo pi : pkgs) {
                    if (pi.applicationInfo != null && pi.applicationInfo.enabled) {
                        enabledPkgs.put(pi.packageName);
                    }
                }
                File snapFile = new File(ctx.getFilesDir(), "aura_last_restore_point.json");
                try (FileOutputStream fos = new FileOutputStream(snapFile)) {
                    fos.write(snap.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            snap.put("enabledPackages", enabledPkgs);
            snap.put("ok", true);
        } catch (Throwable ignored) {
        }
        return snap;
    }

    /**
     * Attempts to toggle a bloatware package on the device (succeeds if launcher has shell/device-owner/system
     * privileges; otherwise returns the exact 1-line reversible ADB command for TV Aura / Wi-Fi debugging).
     */
    public static JSONObject toggleBloatPackage(Context ctx, String pkg, boolean enable) {
        JSONObject res = new JSONObject();
        try {
            if (ctx == null || !isSafePackageIdentifier(pkg) || pkg.equals(ctx.getPackageName())) {
                return res.put("ok", false).put("msg", "Paquete no válido o protegido");
            }
            if (!enable && FirmwareHandoverHelper.requiresStockLauncherRetention(Build.MANUFACTURER, Build.BRAND)
                    && FirmwareHandoverHelper.isKnownStockLauncher(pkg)) {
                return res.put("ok", false).put("msg",
                        "🛡️ Bloqueado por seguridad: tu marca requiere mantener este launcher habilitado para perfiles secundarios");
            }
            createRestoreSnapshot(ctx);
            int newState = enable
                    ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    : PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
            try {
                ctx.getPackageManager().setApplicationEnabledSetting(pkg, newState, 0);
                return res.put("ok", true)
                        .put("appliedDirectly", true)
                        .put("msg", (enable ? "♻️ Reactivado: " : "🧹 Desactivado: ") + pkg);
            } catch (SecurityException needAdb) {
                String cmd = generateReversibleAdbCommands(Arrays.asList(pkg), enable);
                return res.put("ok", true)
                        .put("appliedDirectly", false)
                        .put("adbCommand", "adb shell " + cmd)
                        .put("msg", "📋 Punto de restauración creado. Android exige ADB Wi-Fi para cambiar paquetes de sistema: adb shell " + cmd);
            }
        } catch (Throwable t) {
            try { res.put("ok", false).put("msg", String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
        }
        return res;
    }

    public static JSONObject buildDebloatReportJson(Context ctx) {
        JSONObject out = new JSONObject();
        try {
            String profile = detectBrandProfile(Build.MANUFACTURER, Build.BRAND, Build.MODEL);
            List<LiveBloatItem> found = inspectDevice(ctx);
            List<String> activeBloat = new ArrayList<>();
            JSONArray itemsArr = new JSONArray();

            for (LiveBloatItem item : found) {
                if (item.enabled) activeBloat.add(item.spec.pkg);
                itemsArr.put(new JSONObject()
                        .put("pkg", item.spec.pkg)
                        .put("title", item.spec.title)
                        .put("category", item.spec.category)
                        .put("brandProfile", item.spec.brandProfile)
                        .put("safetyNote", item.spec.safetyNote)
                        .put("enabled", item.enabled));
            }

            out.put("ok", true);
            out.put("profile", profile);
            out.put("profileName", getProfileDisplayName(profile));
            out.put("detectedCount", found.size());
            out.put("activeBloatCount", activeBloat.size());
            out.put("disabledCleanCount", Math.max(0, found.size() - activeBloat.size()));
            out.put("items", itemsArr);
            out.put("recommendedScript", generateReversibleAdbCommands(activeBloat, false));
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static void showDebloatStudioDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        AuraLockManager.checkSettingsAndRun(activity, "Asistente Debloat Multi-Marca",
                () -> openDebloatDialogInternal(activity));
    }

    private static void openDebloatDialogInternal(final Activity activity) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.80f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.78f);
        }

        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = Math.round(22 * d);
        root.setPadding(pad, pad, pad, pad);

        String profile = detectBrandProfile(Build.MANUFACTURER, Build.BRAND, Build.MODEL);
        List<LiveBloatItem> items = inspectDevice(activity);
        int activeCount = 0;
        for (LiveBloatItem it : items) if (it.enabled) activeCount++;

        TextView title = new TextView(activity);
        title.setText("🧹 ASISTENTE VISUAL DEBLOAT MULTI-MARCA · " + getProfileDisplayName(profile).toUpperCase(Locale.getDefault()));
        title.setTextColor(0xFFD0BCFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView summary = new TextView(activity);
        summary.setText("Detectados en " + Build.MODEL + ": " + items.size() + " paquetes conocidos  ·  "
                + (items.size() - activeCount) + " ya desactivados (limpios)  ·  " + activeCount + " activos.\n"
                + "💾 Modo seguro: Solo usa 'pm disable-user' reversible y guarda punto de restauración JSON.");
        summary.setTextColor(0xE6FFFFFF);
        summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        summary.setPadding(0, Math.round(8 * d), 0, Math.round(12 * d));
        root.addView(summary);

        LinearLayout topBtns = new LinearLayout(activity);
        topBtns.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnSnap = SmartTvFeatures.createActionPill(activity, "💾 Crear Punto de Restauración Ahora", v -> {
            createRestoreSnapshot(activity);
            Toast.makeText(activity, "✅ Punto de restauración guardado en el televisor (descargable desde TV Aura)", Toast.LENGTH_LONG).show();
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(40 * d));
        sLp.rightMargin = Math.round(10 * d);
        topBtns.addView(btnSnap, sLp);

        TextView btnHomeRole = SmartTvFeatures.createActionPill(activity, "🏠 Verificar Rol Inicio (Home)", v -> {
            dialog.dismiss();
            FirmwareHandoverHelper.showHomeHandoverDialog(activity);
        });
        topBtns.addView(btnHomeRole, sLp);

        TextView btnClose = SmartTvFeatures.createActionPill(activity, "Cerrar", v -> dialog.dismiss());
        topBtns.addView(btnClose, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(40 * d)));
        root.addView(topBtns);

        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, Math.round(12 * d), 0, 0);

        if (items.isEmpty()) {
            TextView clean = new TextView(activity);
            clean.setText("🎉 ¡Enhorabuena! No se detectaron paquetes de bloatware conocidos instalados en este firmware.");
            clean.setTextColor(0xFF80D5C8);
            clean.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            list.addView(clean);
        } else {
            for (final LiveBloatItem item : items) {
                String badge = item.enabled ? "🟡 ACTIVO " : "🟢 DESACTIVADO ";
                String rowLabel = badge + "· " + item.spec.title + " (" + item.spec.pkg + ")\n    ↳ " + item.spec.safetyNote;
                TextView rowBtn = SmartTvFeatures.createActionPill(activity, rowLabel, v -> {
                    JSONObject r = toggleBloatPackage(activity, item.spec.pkg, !item.enabled);
                    Toast.makeText(activity, r.optString("msg", ""), Toast.LENGTH_LONG).show();
                    if (r.optBoolean("appliedDirectly", false)) {
                        dialog.dismiss();
                        openDebloatDialogInternal(activity);
                    }
                });
                rowBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = Math.round(6 * d);
                list.addView(rowBtn, lp);
            }
        }

        root.addView(list);
        ScrollView sv = new ScrollView(activity);
        sv.addView(root);
        dialog.setContentView(sv);
        dialog.show();
        btnSnap.requestFocus();
    }
}
