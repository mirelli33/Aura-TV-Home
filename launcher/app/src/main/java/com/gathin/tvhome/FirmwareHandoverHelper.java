package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Multi-brand firmware handover, USB external app mount reactivity, Google TV secondary profile
 * retention detector, and native sleep fallback inspired by CleanMyTV v0.15.3.
 */
public final class FirmwareHandoverHelper {

    /** Known stock TV & box launchers across Android TV, Google TV, Xiaomi, Amlogic, Coocaa & Fire TV. */
    private static final Set<String> KNOWN_STOCK_LAUNCHERS = new HashSet<>(Arrays.asList(
            "com.google.android.tvlauncher",
            "com.google.android.apps.tv.launcherx",
            "com.mitv.tvhome.atv",
            "com.ts.launcher",
            "com.droidlogic.mboxlauncher",
            "com.droidlogic.launcher",
            "com.tianci.movieplatform",
            "com.skyworth.tv.launcher",
            "com.tcl.cyberui",
            "com.hisense.tv.launcher",
            "com.amazon.tv.launcher",
            "com.oneplus.tv.launcher2"
    ));

    /** Brands where disabling Google TV's launcherx breaks secondary profiles or remote shortcut keys. */
    private static final String[] LAUNCHER_RETENTION_BRANDS = {
            "skyworth", "coocaa", "metz", "strong", "thomson"
    };

    private FirmwareHandoverHelper() {
    }

    public static boolean isKnownStockLauncher(String pkg) {
        return pkg != null && KNOWN_STOCK_LAUNCHERS.contains(pkg.trim());
    }

    public static boolean requiresStockLauncherRetention(String manufacturer, String brand) {
        String m = manufacturer != null ? manufacturer.toLowerCase(Locale.US) : "";
        String b = brand != null ? brand.toLowerCase(Locale.US) : "";
        for (String token : LAUNCHER_RETENTION_BRANDS) {
            if (m.contains(token) || b.contains(token)) return true;
        }
        return false;
    }

    public static boolean isAuraDefaultHome(Context ctx) {
        if (ctx == null) return false;
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = ctx.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && ri.activityInfo != null
                    && ctx.getPackageName().equals(ri.activityInfo.packageName);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static List<String> detectCompetingLaunchers(Context ctx) {
        List<String> out = new ArrayList<>();
        if (ctx == null) return out;
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> list = ctx.getPackageManager().queryIntentActivities(home, 0);
            for (ResolveInfo ri : list) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (!ctx.getPackageName().equals(pkg) && !out.contains(pkg)) {
                    out.add(pkg);
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /**
     * Registers a receiver for USB drive / SD card mounted apps so externally stored apps
     * show up on Home immediately without restarting the launcher.
     */
    public static BroadcastReceiver registerExternalStorageAppsReceiver(Context ctx, final Runnable onExternalChanged) {
        if (ctx == null || onExternalChanged == null) return null;
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                AppAdapter.invalidateCache();
                onExternalChanged.run();
            }
        };
        try {
            IntentFilter extApps = new IntentFilter();
            extApps.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE);
            extApps.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ctx.registerReceiver(receiver, extApps, Context.RECEIVER_NOT_EXPORTED);
            } else {
                ctx.registerReceiver(receiver, extApps);
            }
        } catch (Throwable ignored) {
            return null;
        }
        return receiver;
    }

    /**
     * Initiates screensaver with CleanMyTV-inspired multi-stage fallback:
     * 1) Aura 6-mode ClockActivity if user explicitly selected an Aura mode (>0), or
     * 2) Android Dream Somnambulator -> TV Settings Sleep intent -> Aura ClockActivity.
     */
    public static void triggerScreensaverWithFallback(Activity activity, boolean preferNativeSleep) {
        if (activity == null) return;
        if (!preferNativeSleep) {
            try {
                Intent dream = new Intent(Intent.ACTION_MAIN);
                dream.setClassName("com.android.systemui", "com.android.systemui.Somnambulator");
                dream.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (activity.getPackageManager().resolveActivity(dream, 0) != null) {
                    activity.startActivity(dream);
                    return;
                }
            } catch (Throwable ignored) {
            }
        } else {
            try {
                Intent tvSleep = new Intent("com.android.tv.settings.action.SLEEP");
                tvSleep.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (activity.getPackageManager().resolveActivity(tvSleep, 0) != null) {
                    activity.startActivity(tvSleep);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            activity.startActivity(new Intent(activity, ClockActivity.class));
        } catch (Throwable ignored) {
        }
    }

    /** Launches a downloaded or sideloaded APK via UpdateFileProvider with unknown-sources check. */
    public static boolean launchSideloadInstaller(Activity activity, Uri apkUri) {
        if (activity == null || apkUri == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(activity,
                    "🔓 Activa 'Instalar apps desconocidas' para Aura TV Home y vuelve a enviar el APK",
                    Toast.LENGTH_LONG).show();
            try {
                Intent perm = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName()));
                perm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(perm);
            } catch (Throwable ignored) {
            }
            return false;
        }
        try {
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(apkUri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(install);
            return true;
        } catch (Throwable t) {
            Toast.makeText(activity, "Error al abrir instalador APK: " + t.getMessage(), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    /** Guided 10-foot dialog to help users set Aura TV Home as default launcher without conflicts. */
    public static void showHomeHandoverDialog(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.72f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.75f);
        }

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = Math.round(22 * activity.getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        boolean isDef = isAuraDefaultHome(activity);
        List<String> others = detectCompetingLaunchers(activity);
        boolean keepStock = requiresStockLauncherRetention(Build.MANUFACTURER, Build.BRAND);

        TextView title = new TextView(activity);
        title.setText(isDef
                ? "🏠 Aura TV Home es tu Pantalla de Inicio predeterminada"
                : "🏠 Configurar Aura TV Home como Inicio Predeterminado");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        StringBuilder msg = new StringBuilder();
        msg.append("\n• Estado actual: ").append(isDef ? "✅ Predeterminado activo" : "⚠️ Otro launcher tiene el rol de Inicio");
        if (!others.isEmpty()) {
            msg.append("\n• Otros launchers detectados: ").append(String.join(", ", others));
        }
        if (keepStock) {
            msg.append("\n• 🛡️ Protección Google TV / Skyworth-Coocaa: Tu marca utiliza perfiles secundarios o teclas dedicadas que requieren mantener el launcher de fábrica habilitado en segundo plano y redirigir el botón Home vía Accesibilidad.");
        } else {
            msg.append("\n• Consejo: Pulsa 'Elegir App de Inicio', selecciona Aura TV Home y marca 'Siempre'.");
        }

        TextView body = new TextView(activity);
        body.setText(msg.toString());
        body.setTextColor(0xD9F3EDF7);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        body.setPadding(0, pad / 3, 0, pad);
        root.addView(body);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);

        TextView btnOpen = SmartTvFeatures.createActionPill(activity, "🏠 Elegir App de Inicio", v -> {
            dialog.dismiss();
            try {
                Intent chooser = new Intent(Settings.ACTION_HOME_SETTINGS);
                if (activity.getPackageManager().resolveActivity(chooser, 0) != null) {
                    activity.startActivity(chooser);
                } else {
                    Intent mainHome = Intent.createChooser(
                            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                            "Selecciona Aura TV Home");
                    activity.startActivity(mainHome);
                }
            } catch (Throwable ignored) {
                Toast.makeText(activity, "Abre Ajustes → Apps → App predeterminada de Inicio", Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(42 * activity.getResources().getDisplayMetrics().density));
        lp.rightMargin = pad / 2;
        row.addView(btnOpen, lp);

        TextView btnClose = SmartTvFeatures.createActionPill(activity, "Cerrar", v -> dialog.dismiss());
        row.addView(btnClose, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(42 * activity.getResources().getDisplayMetrics().density)));

        root.addView(row);
        dialog.setContentView(root);
        dialog.show();
        btnOpen.requestFocus();
    }
}
