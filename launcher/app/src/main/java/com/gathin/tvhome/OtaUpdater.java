package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Self-Updating GitHub OTA Engine for Aura TV Home (mirelli33/Aura-TV-Home).
 * Checks latest GitHub Release/Tag, prefers the consistently-signed APK in main/backup/
 * (AuraTVHome-<tag>.apk, falling back to Release asset AuraTVHome-release.apk), downloads with live progress,
 * and launches Android TV's native PackageInstaller without needing a PC or ADB.
 */
public final class OtaUpdater {

    private static final String REPO = "mirelli33/Aura-TV-Home";
    private static final String LATEST_RELEASE_API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String TAGS_API = "https://api.github.com/repos/" + REPO + "/tags?per_page=1";
    private static final String RAW_BACKUP_FMT = "https://raw.githubusercontent.com/" + REPO + "/main/backup/AuraTVHome-%s.apk";
    private static final String RAW_BACKUP_LEGACY_FMT = "https://raw.githubusercontent.com/" + REPO + "/main/backup/GathinTVHome-%s.apk";
    private static final String RELEASE_ASSET_FALLBACK = "https://github.com/" + REPO + "/releases/latest/download/AuraTVHome-release.apk";

    private static final ExecutorService IO_POOL = Executors.newSingleThreadExecutor();
    private static Handler mainHandler;

    private OtaUpdater() {
    }

    private static Handler main() {
        if (mainHandler == null) mainHandler = new Handler(Looper.getMainLooper());
        return mainHandler;
    }

    public static final class ReleaseInfo {
        public final String tagName;
        public final String title;
        public final String notes;
        public final String downloadUrl;
        public final String localVersion;
        public final boolean updateAvailable;

        public ReleaseInfo(String tagName, String title, String notes, String downloadUrl,
                           String localVersion, boolean updateAvailable) {
            this.tagName = tagName;
            this.title = title;
            this.notes = notes;
            this.downloadUrl = downloadUrl;
            this.localVersion = localVersion;
            this.updateAvailable = updateAvailable;
        }
    }

    /** Pure JVM semver comparison (returns >0 if a > b, 0 if equal, <0 if a < b). */
    public static int compareSemver(String a, String b) {
        int[] pa = parseSemver(a);
        int[] pb = parseSemver(b);
        for (int i = 0; i < 3; i++) {
            if (pa[i] != pb[i]) return Integer.compare(pa[i], pb[i]);
        }
        return 0;
    }

    public static boolean isNewerVersion(String remoteTag, String localVersion) {
        return compareSemver(remoteTag, localVersion) > 0;
    }

    private static int[] parseSemver(String v) {
        int[] out = {0, 0, 0};
        if (v == null) return out;
        String clean = v.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) clean = clean.substring(1);
        int dash = clean.indexOf('-');
        if (dash >= 0) clean = clean.substring(0, dash);
        String[] parts = clean.split("\\.");
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            try {
                out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static String getInstalledVersionName(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            if (pi != null && pi.versionName != null) return pi.versionName;
        } catch (Throwable ignored) {
        }
        return "2.8.0";
    }

    public static ReleaseInfo fetchLatestReleaseSync(Context ctx) throws Exception {
        String localVer = getInstalledVersionName(ctx);
        String tag = "";
        String title = "";
        String notes = "";
        String releaseAssetUrl = "";

        try {
            String body = httpGetText(LATEST_RELEASE_API);
            JSONObject obj = new JSONObject(body);
            tag = obj.optString("tag_name", "").trim();
            title = obj.optString("name", tag).trim();
            notes = obj.optString("body", "").trim();
            JSONArray assets = obj.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String name = a.optString("name", "");
                    if (name.endsWith(".apk") && (name.contains("AuraTVHome") || name.contains("GathinTVHome") || name.contains("launcher"))) {
                        releaseAssetUrl = a.optString("browser_download_url", "");
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // Fallback to latest Git tag if no GitHub Release exists yet
        if (tag.isEmpty()) {
            String tagsBody = httpGetText(TAGS_API);
            JSONArray arr = new JSONArray(tagsBody);
            if (arr.length() > 0) {
                tag = arr.getJSONObject(0).optString("name", "").trim();
                title = "Aura TV Home " + tag;
                notes = "Nueva versión disponible en el repositorio GitHub (" + REPO + ").";
            }
        }
        if (tag.isEmpty()) {
            throw new IllegalStateException("No se encontró ninguna versión publicada en GitHub");
        }

        // Prefer consistently-signed APK committed in main/backup/AuraTVHome-<tag>.apk
        String tagWithV = tag.startsWith("v") ? tag : ("v" + tag);
        String backupUrl = String.format(RAW_BACKUP_FMT, tagWithV);
        String legacyBackupUrl = String.format(RAW_BACKUP_LEGACY_FMT, tagWithV);
        String downloadUrl;
        if (urlExists(backupUrl)) {
            downloadUrl = backupUrl;
        } else if (urlExists(legacyBackupUrl)) {
            downloadUrl = legacyBackupUrl;
        } else if (!releaseAssetUrl.isEmpty()) {
            downloadUrl = releaseAssetUrl;
        } else {
            downloadUrl = RELEASE_ASSET_FALLBACK;
        }

        if (notes.length() > 460) {
            notes = notes.substring(0, 460).trim() + "…";
        }
        if (notes.isEmpty()) {
            notes = "Incluye las últimas mejoras del launcher y optimizaciones para Xiaomi TV.";
        }
        boolean newer = isNewerVersion(tag, localVer);
        return new ReleaseInfo(tagWithV, title.isEmpty() ? tagWithV : title, notes, downloadUrl, localVer, newer);
    }

    public static void showUpdateDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.74f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.72f);
        }

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = dp(activity, 22);
        root.setPadding(pad, pad, pad, pad);
        root.setClipChildren(false);
        root.setClipToPadding(false);

        TextView kicker = new TextView(activity);
        kicker.setText("🔄 ACTUALIZADOR OTA EN DIRECTO · GITHUB (" + REPO + ")");
        kicker.setTextColor(0xFFD0BCFF);
        kicker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        kicker.setTypeface(Typeface.DEFAULT_BOLD);
        kicker.setLetterSpacing(0.08f);
        root.addView(kicker);

        final String installedVer = getInstalledVersionName(activity);
        final TextView statusTv = new TextView(activity);
        statusTv.setText("⏳ Buscando última versión en GitHub... (Instalada: v" + installedVer + ")");
        statusTv.setTextColor(0xFFFFFFFF);
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        statusTv.setTypeface(Typeface.DEFAULT_BOLD);
        statusTv.setPadding(0, dp(activity, 10), 0, dp(activity, 6));
        root.addView(statusTv);

        final TextView notesTv = new TextView(activity);
        notesTv.setText("Comprobando repositorio sin necesidad de PC ni cables...");
        notesTv.setTextColor(0xCCF3EDF7);
        notesTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        notesTv.setPadding(0, 0, 0, dp(activity, 14));
        root.addView(notesTv);

        final LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        final TextView btnInstall = SmartTvFeatures.createActionPill(activity, "⬇️ Descargar e Instalar", null);
        btnInstall.setVisibility(TextView.GONE);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 42));
        iLp.rightMargin = dp(activity, 10);
        btnRow.addView(btnInstall, iLp);

        TextView btnClose = SmartTvFeatures.createActionPill(activity, "Cerrar", v -> dialog.dismiss());
        btnRow.addView(btnClose, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 42)));
        root.addView(btnRow);

        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(root);
        dialog.setContentView(sv);
        dialog.show();
        btnClose.requestFocus();

        IO_POOL.execute(() -> {
            try {
                final ReleaseInfo info = fetchLatestReleaseSync(activity);
                main().post(() -> {
                    if (!dialog.isShowing()) return;
                    if (info.updateAvailable) {
                        statusTv.setText("🎉 ¡Nueva versión disponible: " + info.tagName + "! (Tienes v" + info.localVersion + ")");
                        statusTv.setTextColor(0xFF80D5C8);
                        btnInstall.setText("⬇️ Actualizar a " + info.tagName + " ahora");
                    } else {
                        statusTv.setText("✅ Ya tienes la última versión (" + info.tagName + ")");
                        statusTv.setTextColor(0xFFCFFFCF);
                        btnInstall.setText("🔄 Reinstalar " + info.tagName);
                    }
                    notesTv.setText(info.notes);
                    btnInstall.setVisibility(TextView.VISIBLE);
                    btnInstall.requestFocus();
                    btnInstall.setOnClickListener(v -> startDownloadAndInstall(activity, dialog, info, statusTv, btnInstall));
                });
            } catch (Throwable t) {
                main().post(() -> {
                    if (!dialog.isShowing()) return;
                    statusTv.setText("⚠️ No se pudo comprobar GitHub");
                    statusTv.setTextColor(0xFFFFB4A8);
                    notesTv.setText("Revisa la conexión Wi-Fi del televisor e inténtalo de nuevo.\nDetalle: " + t.getMessage());
                });
            }
        });
    }

    private static void startDownloadAndInstall(final Activity activity, final Dialog dialog,
                                                final ReleaseInfo info, final TextView statusTv,
                                                final TextView btnInstall) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            statusTv.setText("🔓 Permite 'Instalar apps desconocidas' para Aura TV Home y vuelve a pulsar Actualizar");
            statusTv.setTextColor(0xFFFFD88D);
            try {
                Intent perm = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(perm);
            } catch (Throwable ignored) {
                Toast.makeText(activity, "Activa 'Fuentes desconocidas' en Ajustes → Apps → Aura TV Home", Toast.LENGTH_LONG).show();
            }
            return;
        }

        btnInstall.setEnabled(false);
        btnInstall.setText("⏳ Descargando...");
        statusTv.setText("⬇️ Descargando " + info.tagName + " desde GitHub...");

        IO_POOL.execute(() -> {
            HttpURLConnection conn = null;
            try {
                File dest = UpdateFileProvider.getUpdateApkFile(activity);
                File tmp = new File(dest.getAbsolutePath() + ".tmp");
                conn = (HttpURLConnection) new URL(info.downloadUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "AuraTVHome-OTA/2.8");
                int code = conn.getResponseCode();
                if (code != 200) throw new IllegalStateException("HTTP " + code);

                long total = conn.getContentLengthLong();
                long downloaded = 0;
                long lastUi = 0;
                try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        downloaded += n;
                        long now = System.currentTimeMillis();
                        if (now - lastUi > 160L) {
                            lastUi = now;
                            final long dKb = downloaded / 1024L;
                            final long tKb = total > 0 ? total / 1024L : 0L;
                            final int pct = total > 0 ? (int) Math.min(100, (downloaded * 100L) / total) : -1;
                            main().post(() -> {
                                if (dialog.isShowing()) {
                                    statusTv.setText(pct >= 0
                                            ? "⬇️ Descargando " + info.tagName + ": " + pct + "% (" + dKb + " / " + tKb + " KB)"
                                            : "⬇️ Descargando " + info.tagName + ": " + dKb + " KB");
                                }
                            });
                        }
                    }
                }
                if (tmp.length() < 50_000) {
                    tmp.delete();
                    throw new IllegalStateException("APK descargado incompleto");
                }
                if (dest.exists()) dest.delete();
                tmp.renameTo(dest);

                main().post(() -> {
                    if (dialog.isShowing()) dialog.dismiss();
                    launchApkInstaller(activity);
                });
            } catch (Throwable t) {
                main().post(() -> {
                    if (!dialog.isShowing()) return;
                    btnInstall.setEnabled(true);
                    btnInstall.setText("⬇️ Reintentar descarga");
                    statusTv.setText("⚠️ Error descargando actualización: " + t.getMessage());
                    statusTv.setTextColor(0xFFFFB4A8);
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static void launchApkInstaller(Activity activity) {
        try {
            Uri apkUri = UpdateFileProvider.getUpdateApkUri(activity);
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(apkUri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(install);
        } catch (Throwable t) {
            Toast.makeText(activity, "No se pudo abrir el instalador de Android TV: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static boolean urlExists(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setRequestProperty("User-Agent", "AuraTVHome-OTA/2.8");
            return conn.getResponseCode() == 200;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String httpGetText(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("User-Agent", "AuraTVHome-OTA/2.8");
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            if (conn.getResponseCode() != 200) throw new IllegalStateException("HTTP " + conn.getResponseCode());
            try (InputStream in = conn.getInputStream()) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                return bos.toString(StandardCharsets.UTF_8.name());
            }
        } finally {
            conn.disconnect();
        }
    }

    private static int dp(Context ctx, int val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
