package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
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
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Self-Updating GitHub OTA Engine for Aura TV Home (mirelli33/Aura-TV-Home) — Public & Private Repo Edition (v3.1.1).
 * - Supports both Public repositories and Private repositories via Fine-Grained Read-Only GitHub PAT
 *   ("Contents: Read-only" scope), configurable remotely from TV Aura (:8765) or directly on the TV.
 * - Handles GitHub API binary asset redirects (api.github.com -> objects.githubusercontent.com) manually
 *   so the Authorization Bearer header is never leaked or rejected by presigned blob storage URLs.
 */
public final class OtaUpdater {

    public static final String KEY_GITHUB_PAT = "m3_ota_github_pat";
    private static final String REPO = "mirelli33/Aura-TV-Home";
    private static final String LATEST_RELEASE_API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String TAGS_API = "https://api.github.com/repos/" + REPO + "/tags?per_page=1";
    private static final String CONTENTS_BACKUP_API_FMT = "https://api.github.com/repos/" + REPO + "/contents/backup/AuraTVHome-%s.apk?ref=main";
    private static final String RAW_BACKUP_FMT = "https://raw.githubusercontent.com/" + REPO + "/main/backup/AuraTVHome-%s.apk";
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
        public final boolean isApiBinaryAsset;
        public final boolean isContentsRawApi;
        public final String localVersion;
        public final boolean updateAvailable;

        public ReleaseInfo(String tagName, String title, String notes, String downloadUrl,
                           boolean isApiBinaryAsset, boolean isContentsRawApi,
                           String localVersion, boolean updateAvailable) {
            this.tagName = tagName;
            this.title = title;
            this.notes = notes;
            this.downloadUrl = downloadUrl;
            this.isApiBinaryAsset = isApiBinaryAsset;
            this.isContentsRawApi = isContentsRawApi;
            this.localVersion = localVersion;
            this.updateAvailable = updateAvailable;
        }
    }

    // =============================================================================================
    // 1. PURE-JVM TOKEN, REDIRECT AUTH & SEMVER HELPERS (JUnit-testable)
    // =============================================================================================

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

    public static boolean isValidGitHubTokenFormat(String pat) {
        if (pat == null) return false;
        String clean = pat.trim();
        if (clean.length() < 16 || clean.length() > 260) return false;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (c <= ' ' || c > '~') return false;
        }
        return true;
    }

    /** Never expose the raw token in status/UI; show only prefix + last 4 chars. */
    public static String maskGitHubToken(String pat) {
        if (pat == null || pat.trim().isEmpty()) return "";
        String t = pat.trim();
        if (t.length() <= 8) return "••••••••";
        String prefix = t.startsWith("github_pat_") ? "github_pat_" : (t.startsWith("ghp_") ? "ghp_" : t.substring(0, 4));
        return prefix + "••••" + t.substring(t.length() - 4);
    }

    /**
     * Critical for Private GitHub Releases: attach Authorization ONLY to GitHub API / Raw hosts,
     * NEVER after a 302 redirect to objects.githubusercontent.com (Azure/S3 presigned blob rejects dual auth)
     * or any external domain.
     */
    public static boolean shouldAttachGitHubAuthHeader(String host, String token) {
        if (host == null || token == null || token.trim().isEmpty()) return false;
        String h = host.trim().toLowerCase(Locale.US);
        return "api.github.com".equals(h) || "raw.githubusercontent.com".equals(h);
    }

    /** Prefers GitHub API asset URL (`Accept: application/octet-stream`) when authenticated for private repos. */
    public static String selectReleaseAssetUrl(String apiAssetUrl, String browserDownloadUrl, boolean hasToken) {
        if (hasToken && apiAssetUrl != null && !apiAssetUrl.trim().isEmpty()) {
            return apiAssetUrl.trim();
        }
        if (browserDownloadUrl != null && !browserDownloadUrl.trim().isEmpty()) {
            return browserDownloadUrl.trim();
        }
        return apiAssetUrl != null ? apiAssetUrl.trim() : "";
    }

    // =============================================================================================
    // 2. TOKEN STORAGE ON TV
    // =============================================================================================

    public static String getGitHubToken(Context ctx) {
        if (ctx == null) return "";
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        String tok = sp.getString(KEY_GITHUB_PAT, "");
        return tok != null ? tok.trim() : "";
    }

    public static boolean hasGitHubToken(Context ctx) {
        return !getGitHubToken(ctx).isEmpty();
    }

    public static String getMaskedToken(Context ctx) {
        return maskGitHubToken(getGitHubToken(ctx));
    }

    public static boolean setGitHubToken(Context ctx, String pat) {
        if (ctx == null) return false;
        if (pat == null || pat.trim().isEmpty()) {
            clearGitHubToken(ctx);
            return true;
        }
        if (!isValidGitHubTokenFormat(pat)) return false;
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_GITHUB_PAT, pat.trim())
                .apply();
        return true;
    }

    public static void clearGitHubToken(Context ctx) {
        if (ctx == null) return;
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_GITHUB_PAT)
                .apply();
    }

    // =============================================================================================
    // 3. GITHUB RELEASE / PRIVATE ASSET RESOLUTION & MANUAL REDIRECT HTTP ENGINE
    // =============================================================================================

    public static String getInstalledVersionName(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            if (pi != null && pi.versionName != null) return pi.versionName;
        } catch (Throwable ignored) {
        }
        return "3.1.1";
    }

    public static ReleaseInfo fetchLatestReleaseSync(Context ctx) throws Exception {
        String localVer = getInstalledVersionName(ctx);
        String token = getGitHubToken(ctx);
        boolean hasToken = !token.isEmpty();

        String tag = "";
        String title = "";
        String notes = "";
        String apiAssetUrl = "";
        String browserAssetUrl = "";

        try {
            String body = httpGetText(LATEST_RELEASE_API, token);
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
                        apiAssetUrl = a.optString("url", "");
                        browserAssetUrl = a.optString("browser_download_url", "");
                        break;
                    }
                }
            }
        } catch (Throwable releaseErr) {
            // Fall through to tags check; if 401/404 on private repo, tags check will throw informative error
        }

        if (tag.isEmpty()) {
            String tagsBody = httpGetText(TAGS_API, token);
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

        String tagWithV = tag.startsWith("v") ? tag : ("v" + tag);
        String chosenAsset = selectReleaseAssetUrl(apiAssetUrl, browserAssetUrl, hasToken);
        String downloadUrl;
        boolean isApiAsset = false;
        boolean isContentsRaw = false;

        if (hasToken) {
            // Private/Authenticated mode: prefer official API Release Asset (octet-stream), then Contents API backup APK
            if (!chosenAsset.isEmpty() && chosenAsset.startsWith("https://api.github.com/")) {
                downloadUrl = chosenAsset;
                isApiAsset = true;
            } else {
                String contentsUrl = String.format(CONTENTS_BACKUP_API_FMT, tagWithV);
                if (urlExists(contentsUrl, token, "application/vnd.github.raw")) {
                    downloadUrl = contentsUrl;
                    isContentsRaw = true;
                } else if (!chosenAsset.isEmpty()) {
                    downloadUrl = chosenAsset;
                } else {
                    throw new IllegalStateException("No se encontró el archivo APK en la Release privada " + tagWithV);
                }
            }
        } else {
            // Public/Anonymous mode: prefer backup/AuraTVHome-<tag>.apk or Release browser_download_url
            String backupUrl = String.format(RAW_BACKUP_FMT, tagWithV);
            if (urlExists(backupUrl, "", "*/*")) {
                downloadUrl = backupUrl;
            } else if (!chosenAsset.isEmpty()) {
                downloadUrl = chosenAsset;
            } else {
                downloadUrl = RELEASE_ASSET_FALLBACK;
            }
        }

        if (notes.length() > 460) {
            notes = notes.substring(0, 460).trim() + "…";
        }
        if (notes.isEmpty()) {
            notes = "Incluye las últimas mejoras del launcher y optimizaciones para Android TV / Google TV.";
        }
        boolean newer = isNewerVersion(tag, localVer);
        return new ReleaseInfo(tagWithV, title.isEmpty() ? tagWithV : title, notes,
                downloadUrl, isApiAsset, isContentsRaw, localVer, newer);
    }

    private static HttpURLConnection openGitHubConnection(String initialUrl, String method,
                                                          String initialAccept, String token,
                                                          int connectTimeoutMs, int readTimeoutMs) throws Exception {
        URL current = new URL(initialUrl);
        String currentAccept = initialAccept;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection conn = (HttpURLConnection) current.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod(method);
            conn.setConnectTimeout(connectTimeoutMs);
            conn.setReadTimeout(readTimeoutMs);
            conn.setRequestProperty("User-Agent", "AuraTVHome-OTA/3.1.1");
            conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            if (currentAccept != null && !currentAccept.isEmpty()) {
                conn.setRequestProperty("Accept", currentAccept);
            }
            if (shouldAttachGitHubAuthHeader(current.getHost(), token)) {
                conn.setRequestProperty("Authorization", "Bearer " + token.trim());
            }

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) {
                    throw new IllegalStateException("Redirección HTTP vacía (" + code + ")");
                }
                current = new URL(current, loc);
                // After redirecting to presigned blob storage (objects.githubusercontent.com), use generic Accept
                if (!shouldAttachGitHubAuthHeader(current.getHost(), token)) {
                    currentAccept = "*/*";
                }
                continue;
            }
            return conn;
        }
        throw new IllegalStateException("Demasiadas redirecciones HTTP");
    }

    // =============================================================================================
    // 4. 10-FOOT OTA UPDATE & PRIVATE TOKEN DIALOGS
    // =============================================================================================

    public static void showUpdateDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.76f), ViewGroup.LayoutParams.WRAP_CONTENT);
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

        boolean hasPat = hasGitHubToken(activity);
        TextView kicker = new TextView(activity);
        kicker.setText("🔄 ACTUALIZADOR OTA GITHUB (" + REPO + ") · "
                + (hasPat ? ("🔐 REPO PRIVADO (" + getMaskedToken(activity) + ")") : "🌐 MODO PÚBLICO"));
        kicker.setTextColor(0xFFD0BCFF);
        kicker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        kicker.setTypeface(Typeface.DEFAULT_BOLD);
        kicker.setLetterSpacing(0.06f);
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
        iLp.rightMargin = dp(activity, 8);
        btnRow.addView(btnInstall, iLp);

        TextView btnToken = SmartTvFeatures.createActionPill(activity,
                hasPat ? "🔑 Token Privado" : "🔑 Configurar Repo Privado", v -> {
                    dialog.dismiss();
                    AuraLockManager.checkSettingsAndRun(activity, "Token GitHub OTA Privado",
                            () -> showGitHubTokenDialog(activity));
                });
        btnRow.addView(btnToken, iLp);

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
                final boolean tokenSet = hasGitHubToken(activity);
                main().post(() -> {
                    if (!dialog.isShowing()) return;
                    String err = String.valueOf(t.getMessage());
                    boolean authOrPrivate = err.contains("404") || err.contains("401") || err.contains("403");
                    statusTv.setText(authOrPrivate && !tokenSet
                            ? "🔐 Repositorio Privado detectado — Configura tu Token GitHub de solo lectura"
                            : "⚠️ No se pudo comprobar GitHub");
                    statusTv.setTextColor(0xFFFFB4A8);
                    notesTv.setText(authOrPrivate
                            ? "Si has pasado mirelli33/Aura-TV-Home a modo Privado, pega tu Fine-Grained Token (permiso 'Contents: Read-only') desde la app móvil TV Aura (puerto :8765) o pulsa '🔑 Configurar Repo Privado'.\nDetalle: " + err
                            : "Revisa la conexión Wi-Fi del televisor e inténtalo de nuevo.\nDetalle: " + err);
                });
            }
        });
    }

    public static void showGitHubTokenDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int sw = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (sw * 0.68f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.76f);
        }

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = dp(activity, 20);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(activity);
        title.setText("🔐 TOKEN GITHUB OTA PARA REPOSITORIO PRIVADO");
        title.setTextColor(0xFFD0BCFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        boolean hasPat = hasGitHubToken(activity);
        TextView sub = new TextView(activity);
        sub.setText((hasPat ? "Estado actual: ✅ Configurado (" + getMaskedToken(activity) + ")\n" : "Estado actual: 🌐 Sin token (solo repos públicos)\n")
                + "💡 Consejo: Es mucho más cómodo pegar el token desde tu móvil abriendo TV Aura o http://"
                + PhoneCompanionServer.getLocalIpAddress() + ":8765 → pestaña Estado → Token GitHub OTA.");
        sub.setTextColor(0xCCF3EDF7);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        sub.setPadding(0, dp(activity, 8), 0, dp(activity, 10));
        root.addView(sub);

        final EditText input = new EditText(activity);
        input.setHint("github_pat_... (Fine-Grained Read-Only)");
        input.setTextColor(0xFFFFFFFF);
        input.setHintTextColor(0x88FFFFFF);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(0, dp(activity, 12), 0, 0);

        TextView btnSave = SmartTvFeatures.createActionPill(activity, "💾 Guardar Token", v -> {
            String raw = input.getText() != null ? input.getText().toString().trim() : "";
            if (raw.isEmpty()) {
                Toast.makeText(activity, "Introduce un token válido o usa 'Borrar Token'", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!setGitHubToken(activity, raw)) {
                Toast.makeText(activity, "Formato de token no válido (mín. 16 caracteres)", Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(activity, "🔐 Token GitHub OTA guardado (" + getMaskedToken(activity) + ")", Toast.LENGTH_LONG).show();
            dialog.dismiss();
            showUpdateDialog(activity);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 40));
        lp.rightMargin = dp(activity, 8);
        row.addView(btnSave, lp);

        if (hasPat) {
            TextView btnClear = SmartTvFeatures.createActionPill(activity, "🗑️ Borrar Token", v -> {
                clearGitHubToken(activity);
                Toast.makeText(activity, "🌐 Token GitHub eliminado (modo público)", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                showUpdateDialog(activity);
            });
            row.addView(btnClear, lp);
        }

        TextView btnCancel = SmartTvFeatures.createActionPill(activity, "Cancelar", v -> dialog.dismiss());
        row.addView(btnCancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 40)));

        root.addView(row);
        dialog.setContentView(root);
        dialog.show();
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
        final String token = getGitHubToken(activity);

        IO_POOL.execute(() -> {
            HttpURLConnection conn = null;
            try {
                File dest = UpdateFileProvider.getUpdateApkFile(activity);
                File tmp = new File(dest.getAbsolutePath() + ".tmp");
                String accept = info.isApiBinaryAsset
                        ? "application/octet-stream"
                        : (info.isContentsRawApi ? "application/vnd.github.raw" : "*/*");
                conn = openGitHubConnection(info.downloadUrl, "GET", accept, token, 8000, 25000);
                int code = conn.getResponseCode();
                if (code != 200) throw new IllegalStateException("HTTP " + code);

                long total = conn.getContentLengthLong();
                long downloaded = 0;
                long lastUi = 0;
                boolean magicChecked = false;
                try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        if (!magicChecked) {
                            magicChecked = true;
                            if (!UpdateFileProvider.hasValidApkMagic(buf, n)) {
                                out.close();
                                tmp.delete();
                                throw new IllegalStateException("Respuesta no es un APK válido (verifica permisos del Token GitHub)");
                            }
                        }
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

    private static boolean urlExists(String urlStr, String token, String accept) {
        HttpURLConnection conn = null;
        try {
            conn = openGitHubConnection(urlStr, "HEAD", accept, token, 4500, 4500);
            return conn.getResponseCode() == 200;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String httpGetText(String urlStr, String token) throws Exception {
        HttpURLConnection conn = openGitHubConnection(urlStr, "GET", "application/vnd.github+json", token, 6000, 8000);
        try {
            int code = conn.getResponseCode();
            if (code != 200) throw new IllegalStateException("HTTP " + code);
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
