package com.gathin.tvhome;

import android.app.ActivityManager;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioManager;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Local Wi-Fi Companion Server (port 8765) for TV Aura (Android Phone App + On-Air Web PWA).
 * v3.1.0 Features:
 * - Zero-config mDNS/NSD advertisement (_tvaura._tcp.)
 * - Secure-by-default QR Pairing Token gate (X-Aura-Token / ?token=) + 1-Click On-TV Pairing (/api/pair)
 * - Hardened private-LAN CORS policy against drive-by browser CSRF
 * - Streaming APK Sideloader (/api/install-apk, zero-heap streaming up to 80 MB)
 * - Multi-Layout API (/api/layouts), App Folders (/api/folders), Aura Lock & Screen Time (/api/applock),
 *   Multi-Brand Debloater Studio (/api/debloat), Real Package Audit, NetCheck, and 90s Watchdog Look Sheet
 */
public final class PhoneCompanionServer {

    public static final int PORT = 8765;
    public static final String APP_VERSION = "3.1.4";
    public static final String NSD_SERVICE_TYPE = "_tvaura._tcp.";
    private static final String KEY_AURA_TOKEN = "m3_aura_token";
    private static final String KEY_TOKEN_REQUIRED = "m3_aura_token_required";
    private static final int MAX_UPLOAD_BYTES = 4 * 1024 * 1024;       // 4 MB wallpaper cap
    private static final long MAX_APK_UPLOAD_BYTES = 80L * 1024 * 1024; // 80 MB streaming APK cap

    private static ServerSocket serverSocket;
    private static volatile boolean running;
    private static volatile MainActivity currentActivity;
    private static Handler mainHandler;

    private static Handler main() {
        if (mainHandler == null) mainHandler = new Handler(Looper.getMainLooper());
        return mainHandler;
    }

    private static NsdManager nsdManager;
    private static NsdManager.RegistrationListener nsdListener;
    private static volatile boolean nsdRegistered = false;

    private static Runnable watchdogRollbackTask;
    private static JSONObject watchdogSnapshot;

    private PhoneCompanionServer() {
    }

    public static synchronized void attach(MainActivity activity) {
        currentActivity = activity;
        registerNsd(activity.getApplicationContext());
        if (running && serverSocket != null && !serverSocket.isClosed()) {
            return;
        }
        running = true;
        Thread serverThread = new Thread(PhoneCompanionServer::runLoop, "TVAuraServer");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    public static synchronized void detach(MainActivity activity) {
        if (currentActivity == activity) {
            currentActivity = null;
        }
    }

    public static String getOrCreateToken(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        String tok = sp.getString(KEY_AURA_TOKEN, "");
        if (tok == null || tok.length() < 6) {
            String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
            SecureRandom rng = new SecureRandom();
            StringBuilder sb = new StringBuilder(6);
            for (int i = 0; i < 6; i++) sb.append(chars.charAt(rng.nextInt(chars.length())));
            tok = sb.toString();
            sp.edit().putString(KEY_AURA_TOKEN, tok).apply();
        }
        return tok;
    }

    /** Secure by default in v3.0+: mutating endpoints require QR/Pairing token unless explicitly opened on TV. */
    public static boolean isTokenRequired(Context ctx) {
        if (ctx == null) return true;
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_TOKEN_REQUIRED, true);
    }

    public static void setTokenRequired(Context ctx, boolean required) {
        if (ctx == null) return;
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_TOKEN_REQUIRED, required).apply();
    }

    /** Pure-JVM security check: returns true if an HTTP request modifies TV state and must be authenticated. */
    public static boolean isMutatingRequest(String method, String path) {
        if (path == null) return true;
        if ("/api/pair".equals(path)) return false; // Pairing prompts physically on the TV screen
        if ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method) || "DELETE".equalsIgnoreCase(method)) {
            return true;
        }
        return "/api/action".equals(path)
                || "/api/confirm".equals(path)
                || "/api/wallpaper".equals(path)
                || "/api/restore".equals(path)
                || "/api/install-apk".equals(path);
    }

    /** Pure-JVM CORS guard: permits same-LAN RFC-1918 / localhost / file origins, blocks public web CSRF. */
    public static boolean isAllowedCorsOrigin(String origin) {
        if (origin == null || origin.trim().isEmpty() || "null".equalsIgnoreCase(origin.trim())) {
            return true;
        }
        String o = origin.trim().toLowerCase(Locale.US);
        if (o.startsWith("file://")) return true;
        if (!o.startsWith("http://") && !o.startsWith("https://")) return false;
        String host = o.replaceFirst("^https?://", "");
        int slash = host.indexOf('/');
        if (slash >= 0) host = host.substring(0, slash);
        int colon = host.indexOf(':');
        if (colon >= 0) host = host.substring(0, colon);
        if ("localhost".equals(host) || "127.0.0.1".equals(host) || host.endsWith(".local")) return true;
        if (host.startsWith("192.168.") || host.startsWith("10.")) return true;
        if (host.startsWith("172.")) {
            String[] parts = host.split("\\.");
            if (parts.length == 4) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return false;
    }

    private static void registerNsd(Context ctx) {
        if (nsdRegistered) return;
        try {
            NsdManager mgr = (NsdManager) ctx.getSystemService(Context.NSD_SERVICE);
            if (mgr == null) return;
            NsdServiceInfo info = new NsdServiceInfo();
            String model = (Build.MODEL != null ? Build.MODEL : "AndroidTV").replaceAll("[^A-Za-z0-9\\-_]", "");
            info.setServiceName("TVAura-" + model);
            info.setServiceType(NSD_SERVICE_TYPE);
            info.setPort(PORT);
            NsdManager.RegistrationListener listener = new NsdManager.RegistrationListener() {
                @Override public void onServiceRegistered(NsdServiceInfo s) { nsdRegistered = true; }
                @Override public void onRegistrationFailed(NsdServiceInfo s, int err) { nsdRegistered = false; }
                @Override public void onServiceUnregistered(NsdServiceInfo s) { nsdRegistered = false; }
                @Override public void onUnregistrationFailed(NsdServiceInfo s, int err) {}
            };
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener);
            nsdManager = mgr;
            nsdListener = listener;
        } catch (Throwable ignored) {
        }
    }

    public static String getLocalIpAddress() {
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp() || nif.isLoopback()) continue;
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "127.0.0.1";
    }

    private static void runLoop() {
        try {
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(PORT));
            while (running && !serverSocket.isClosed()) {
                try {
                    final Socket client = serverSocket.accept();
                    Thread worker = new Thread(() -> handleClient(client), "TVAuraClient");
                    worker.setDaemon(true);
                    worker.start();
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
            running = false;
        }
    }

    private static void handleClient(Socket client) {
        try (Socket sock = client) {
            sock.setSoTimeout(35000);
            BufferedInputStream in = new BufferedInputStream(sock.getInputStream());
            String requestLine = readAsciiLine(in);
            if (requestLine == null || requestLine.isEmpty()) return;

            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "GET";
            String fullPath = parts.length > 1 ? parts[1] : "/";

            long contentLength = 0L;
            String headerToken = "";
            String originHeader = "";
            String line;
            while ((line = readAsciiLine(in)) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    String k = line.substring(0, colon).trim().toLowerCase(Locale.US);
                    String v = line.substring(colon + 1).trim();
                    if ("content-length".equals(k)) {
                        try { contentLength = Long.parseLong(v); } catch (NumberFormatException ignored) {}
                    } else if ("x-aura-token".equals(k)) {
                        headerToken = v;
                    } else if ("origin".equals(k)) {
                        originHeader = v;
                    }
                }
            }

            OutputStream out = sock.getOutputStream();
            if (!isAllowedCorsOrigin(originHeader)) {
                sendResponse(out, "403 Forbidden", "application/json; charset=utf-8",
                        "{\"ok\":false,\"msg\":\"Origen externo bloqueado por seguridad CORS\"}", null);
                return;
            }
            String allowedOrigin = (originHeader != null && !originHeader.isEmpty()) ? originHeader : null;

            String path = fullPath;
            String query = "";
            int qIdx = fullPath.indexOf('?');
            if (qIdx >= 0) {
                path = fullPath.substring(0, qIdx);
                query = fullPath.substring(qIdx + 1);
            }

            if ("OPTIONS".equalsIgnoreCase(method)) {
                sendResponse(out, "200 OK", "text/plain; charset=utf-8", "OK", allowedOrigin);
                return;
            }

            MainActivity act = currentActivity;
            Context ctx = act != null ? act.getApplicationContext() : null;
            Map<String, String> params = parseQuery(query);

            // Enforce QR/Pairing Token lock on all mutating endpoints BEFORE reading large uploads
            if (ctx != null && isTokenRequired(ctx) && isMutatingRequest(method, path)) {
                String provided = !headerToken.isEmpty() ? headerToken : params.getOrDefault("token", "");
                if (!getOrCreateToken(ctx).equals(provided)) {
                    sendResponse(out, "403 Forbidden", "application/json; charset=utf-8",
                            "{\"ok\":false,\"needToken\":true,\"msg\":\"🔒 Token QR requerido. Pulsa '📲 Emparejar en TV' o escanea el código QR.\"}",
                            allowedOrigin);
                    return;
                }
            }

            // Streaming zero-heap APK Sideloader
            if ("/api/install-apk".equals(path) && "POST".equalsIgnoreCase(method)) {
                JSONObject apkRes = handleStreamingApkUpload(act, ctx, in, contentLength);
                sendResponse(out, "200 OK", "application/json; charset=utf-8", apkRes.toString(), allowedOrigin);
                return;
            }

            byte[] rawBody = new byte[0];
            if (contentLength > 0 && contentLength <= MAX_UPLOAD_BYTES) {
                rawBody = readExactBytes(in, (int) contentLength);
            }
            if (rawBody.length > 0 && !"/api/wallpaper".equals(path) && !"/api/restore".equals(path)) {
                String bodyStr = new String(rawBody, StandardCharsets.UTF_8);
                if (bodyStr.contains("=")) {
                    query = query.isEmpty() ? bodyStr : (query + "&" + bodyStr);
                    params = parseQuery(query);
                }
            }

            if ("/api/pair".equals(path) && "POST".equalsIgnoreCase(method)) {
                String devName = params.getOrDefault("device", "Móvil TV Aura");
                sendResponse(out, "200 OK", "application/json; charset=utf-8",
                        handleOnTvPairingRequest(act, ctx, devName).toString(), allowedOrigin);
            } else if ("/api/status".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", buildStatusJson(ctx).toString(), allowedOrigin);
            } else if ("/api/action".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", executeAction(act, ctx, params).toString(), allowedOrigin);
            } else if ("/api/netcheck".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", TvPrivacyAudit.runNetCheck().toJson().toString(), allowedOrigin);
            } else if ("/api/apps".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", buildInstalledAppsJson(ctx).toString(), allowedOrigin);
            } else if ("/api/themes".equals(path)) {
                JSONObject th = new JSONObject();
                try {
                    th.put("ok", true);
                    th.put("themes", ctx != null ? ThemeGallery.catalogToJson(ctx) : new JSONArray());
                } catch (Throwable ignored) {}
                sendResponse(out, "200 OK", "application/json; charset=utf-8", th.toString(), allowedOrigin);
            } else if ("/api/layouts".equals(path)) {
                JSONObject lay = new JSONObject();
                try {
                    lay.put("ok", true);
                    lay.put("activeLayout", AuraLayoutEngine.getActiveLayout(ctx));
                    lay.put("layouts", AuraLayoutEngine.catalogToJson(ctx));
                } catch (Throwable ignored) {}
                sendResponse(out, "200 OK", "application/json; charset=utf-8", lay.toString(), allowedOrigin);
            } else if ("/api/folders".equals(path)) {
                if ("POST".equalsIgnoreCase(method)) {
                    sendResponse(out, "200 OK", "application/json; charset=utf-8", handleFoldersMutation(act, ctx, params).toString(), allowedOrigin);
                } else {
                    sendResponse(out, "200 OK", "application/json; charset=utf-8", AuraFoldersManager.toApiJson(ctx).toString(), allowedOrigin);
                }
            } else if ("/api/applock".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", AuraLockManager.toStatusJson(ctx).toString(), allowedOrigin);
            } else if ("/api/debloat".equals(path)) {
                if ("POST".equalsIgnoreCase(method)) {
                    sendResponse(out, "200 OK", "application/json; charset=utf-8", handleDebloatMutation(ctx, params).toString(), allowedOrigin);
                } else {
                    sendResponse(out, "200 OK", "application/json; charset=utf-8", MultiBrandDebloater.buildDebloatReportJson(ctx).toString(), allowedOrigin);
                }
            } else if ("/api/config".equals(path)) {
                if ("POST".equalsIgnoreCase(method)) {
                    sendResponse(out, "200 OK", "application/json; charset=utf-8", applyLookSheetConfig(act, ctx, params).toString(), allowedOrigin);
                } else {
                    sendResponse(out, "200 OK", "application/json; charset=utf-8", buildBackupJson(ctx).toString(), allowedOrigin);
                }
            } else if ("/api/confirm".equals(path)) {
                cancelWatchdog();
                sendResponse(out, "200 OK", "application/json; charset=utf-8",
                        "{\"ok\":true,\"msg\":\"✓ Configuración Look Sheet confirmada\"}", allowedOrigin);
            } else if ("/api/wallpaper".equals(path) && "POST".equalsIgnoreCase(method)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", handleWallpaperUpload(act, ctx, rawBody).toString(), allowedOrigin);
            } else if ("/api/backup".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", buildBackupJson(ctx).toString(), allowedOrigin);
            } else if ("/api/restore".equals(path) && "POST".equalsIgnoreCase(method)) {
                String jsonBody = new String(rawBody, StandardCharsets.UTF_8);
                sendResponse(out, "200 OK", "application/json; charset=utf-8", restoreBackupJson(act, ctx, jsonBody).toString(), allowedOrigin);
            } else if ("/api/diagnostics".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", buildSanitizedDiagnosticsJson(ctx).toString(), allowedOrigin);
            } else {
                sendResponse(out, "200 OK", "text/html; charset=utf-8", loadWebAppHtml(ctx), allowedOrigin);
            }
        } catch (Throwable ignored) {
        }
    }

    private static JSONObject handleOnTvPairingRequest(final MainActivity act, final Context ctx, final String deviceName) {
        JSONObject res = new JSONObject();
        try {
            if (act == null || ctx == null || act.isFinishing()) {
                return res.put("ok", false).put("msg", "Abre la pantalla de Inicio en tu TV para aprobar el emparejamiento");
            }
            if (!isTokenRequired(ctx)) {
                return res.put("ok", true).put("token", getOrCreateToken(ctx)).put("msg", "✅ Conectado a la TV");
            }

            final CountDownLatch latch = new CountDownLatch(1);
            final AtomicBoolean approved = new AtomicBoolean(false);
            final Dialog[] holder = new Dialog[1];
            final String cleanDev = deviceName.replaceAll("[^A-Za-z0-9 _\\-\\(\\)]", "").trim();

            main().post(() -> {
                try {
                    final Dialog dialog = new Dialog(act);
                    holder[0] = dialog;
                    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
                    Window w = dialog.getWindow();
                    if (w != null) {
                        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                        int sw = act.getResources().getDisplayMetrics().widthPixels;
                        w.setLayout((int) (sw * 0.62f), ViewGroup.LayoutParams.WRAP_CONTENT);
                        w.setGravity(Gravity.CENTER);
                        w.setDimAmount(0.78f);
                    }
                    float d = act.getResources().getDisplayMetrics().density;
                    LinearLayout root = new LinearLayout(act);
                    root.setOrientation(LinearLayout.VERTICAL);
                    root.setBackgroundResource(R.drawable.glass_panel);
                    int pad = Math.round(22 * d);
                    root.setPadding(pad, pad, pad, pad);

                    TextView title = new TextView(act);
                    title.setText("📲 SOLICITUD DE EMPAREJAMIENTO TV AURA");
                    title.setTextColor(0xFFD0BCFF);
                    title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
                    title.setTypeface(Typeface.DEFAULT_BOLD);
                    root.addView(title);

                    TextView body = new TextView(act);
                    body.setText("\n¿Permitir que '" + (cleanDev.isEmpty() ? "Dispositivo Wi-Fi" : cleanDev)
                            + "' controle este televisor por red local?\n");
                    body.setTextColor(0xFFFFFFFF);
                    body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
                    root.addView(body);

                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.END);

                    TextView btnAllow = SmartTvFeatures.createActionPill(act, "✅ Permitir Acceso", v -> {
                        approved.set(true);
                        dialog.dismiss();
                        latch.countDown();
                    });
                    LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(44 * d));
                    aLp.rightMargin = Math.round(10 * d);
                    row.addView(btnAllow, aLp);

                    TextView btnDeny = SmartTvFeatures.createActionPill(act, "❌ Rechazar", v -> {
                        approved.set(false);
                        dialog.dismiss();
                        latch.countDown();
                    });
                    row.addView(btnDeny, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(44 * d)));

                    root.addView(row);
                    dialog.setOnCancelListener(d1 -> latch.countDown());
                    dialog.setContentView(root);
                    dialog.show();
                    btnAllow.requestFocus();
                } catch (Throwable t) {
                    latch.countDown();
                }
            });

            boolean finished = latch.await(28, TimeUnit.SECONDS);
            if (!finished && holder[0] != null) {
                main().post(() -> {
                    try { if (holder[0].isShowing()) holder[0].dismiss(); } catch (Throwable ignored) {}
                });
            }
            if (approved.get()) {
                return res.put("ok", true)
                        .put("token", getOrCreateToken(ctx))
                        .put("msg", "✅ Emparejamiento aprobado en el televisor");
            }
            return res.put("ok", false).put("msg", "❌ Emparejamiento rechazado o tiempo agotado en la TV");
        } catch (Throwable t) {
            try { res.put("ok", false).put("msg", String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
            return res;
        }
    }

    private static JSONObject handleStreamingApkUpload(final MainActivity act, final Context ctx,
                                                       InputStream in, long contentLength) {
        JSONObject res = new JSONObject();
        try {
            if (act == null || ctx == null) {
                return res.put("ok", false).put("msg", "TV no activa");
            }
            if (contentLength <= 4096 || contentLength > MAX_APK_UPLOAD_BYTES) {
                return res.put("ok", false).put("msg", "Tamaño de APK fuera de rango permitido (4 KB – 80 MB)");
            }
            File dest = UpdateFileProvider.getSideloadApkFile(ctx);
            File tmp = new File(dest.getAbsolutePath() + ".tmp");
            byte[] buf = new byte[8192];
            long remaining = contentLength;
            boolean checkedHeader = false;

            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                while (remaining > 0) {
                    int toRead = (int) Math.min(buf.length, remaining);
                    int n = in.read(buf, 0, toRead);
                    if (n < 0) break;
                    if (!checkedHeader) {
                        checkedHeader = true;
                        if (!UpdateFileProvider.hasValidApkMagic(buf, n)) {
                            fos.close();
                            tmp.delete();
                            return res.put("ok", false).put("msg", "El archivo enviado no es un paquete APK válido");
                        }
                    }
                    fos.write(buf, 0, n);
                    remaining -= n;
                }
            }

            if (remaining != 0 || tmp.length() < 4096) {
                tmp.delete();
                return res.put("ok", false).put("msg", "Subida de APK interrumpida o incompleta");
            }
            if (dest.exists()) dest.delete();
            tmp.renameTo(dest);

            final long kb = dest.length() / 1024L;
            main().post(() -> AuraLockManager.checkSettingsAndRun(act, "Instalador Sideload APK",
                    () -> FirmwareHandoverHelper.launchSideloadInstaller(act, UpdateFileProvider.getSideloadApkUri(ctx))));
            return res.put("ok", true).put("msg", "📦 APK recibido (" + kb + " KB). Confirma la instalación en la pantalla de tu TV.");
        } catch (Throwable t) {
            try { res.put("ok", false).put("msg", "Error recibiendo APK: " + t.getMessage()); } catch (Throwable ignored) {}
            return res;
        }
    }

    private static JSONObject handleFoldersMutation(MainActivity act, Context ctx, Map<String, String> params) {
        JSONObject res = new JSONObject();
        try {
            String op = params.getOrDefault("op", "auto");
            if ("auto".equals(op)) {
                int count = AuraFoldersManager.generateSmartFolders(ctx);
                if (act != null) main().post(act::refreshCompanionUi);
                return res.put("ok", true).put("msg", "🪄 " + count + " carpetas inteligentes creadas en la TV");
            } else if ("create".equals(op)) {
                String name = params.getOrDefault("name", "Favoritos");
                String emoji = params.getOrDefault("emoji", "📁");
                AuraFoldersManager.createOrUpdateFolder(ctx, null, name, emoji);
                if (act != null) main().post(act::refreshCompanionUi);
                return res.put("ok", true).put("msg", "📁 Carpeta creada: " + name);
            } else if ("delete".equals(op)) {
                AuraFoldersManager.deleteFolder(ctx, params.get("id"));
                if (act != null) main().post(act::refreshCompanionUi);
                return res.put("ok", true).put("msg", "🗑️ Carpeta eliminada");
            } else if ("toggle".equals(op)) {
                AuraFoldersManager.togglePackageInFolder(ctx, params.get("id"), params.get("pkg"));
                if (act != null) main().post(act::refreshCompanionUi);
                return res.put("ok", true).put("msg", "📁 Carpeta actualizada");
            } else if ("clear".equals(op)) {
                AuraFoldersManager.saveFolders(ctx, Collections.emptyList());
                if (act != null) main().post(act::refreshCompanionUi);
                return res.put("ok", true).put("msg", "🧹 Carpetas ocultadas de Inicio");
            }
            return res.put("ok", false).put("msg", "Operación desconocida: " + op);
        } catch (Throwable t) {
            try { res.put("ok", false).put("msg", String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
            return res;
        }
    }

    private static JSONObject handleDebloatMutation(Context ctx, Map<String, String> params) {
        String op = params.getOrDefault("op", "snapshot");
        if ("toggle".equals(op)) {
            String pkg = params.getOrDefault("pkg", "");
            boolean enable = Boolean.parseBoolean(params.getOrDefault("enable", "false"));
            return MultiBrandDebloater.toggleBloatPackage(ctx, pkg, enable);
        }
        return MultiBrandDebloater.createRestoreSnapshot(ctx);
    }

    private static String readAsciiLine(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') bos.write(b);
            if (bos.size() > 8192) break;
        }
        if (b == -1 && bos.size() == 0) return null;
        return bos.toString("UTF-8");
    }

    private static byte[] readExactBytes(InputStream in, int length) throws Exception {
        byte[] buf = new byte[length];
        int offset = 0;
        while (offset < length) {
            int n = in.read(buf, offset, length - offset);
            if (n < 0) break;
            offset += n;
        }
        if (offset < length) {
            byte[] trimmed = new byte[offset];
            System.arraycopy(buf, 0, trimmed, 0, offset);
            return trimmed;
        }
        return buf;
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.isEmpty()) return map;
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                try {
                    String k = URLDecoder.decode(pair.substring(0, idx), "UTF-8");
                    String v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8");
                    map.put(k, v);
                } catch (Throwable ignored) {
                }
            }
        }
        return map;
    }

    private static JSONObject buildStatusJson(Context ctx) {
        JSONObject obj = new JSONObject();
        try {
            obj.put("ok", true);
            obj.put("app", "Aura TV Home");
            obj.put("companion", "TV Aura");
            obj.put("version", APP_VERSION);
            obj.put("model", Build.MODEL != null ? Build.MODEL : "Android TV");
            obj.put("device", Build.DEVICE != null ? Build.DEVICE : "tv");
            obj.put("ip", getLocalIpAddress());
            obj.put("port", PORT);

            if (ctx != null) {
                ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                if (am != null) am.getMemoryInfo(mi);
                long freeMb = mi.availMem / (1024L * 1024L);
                long totalMb = Math.max(1L, mi.totalMem / (1024L * 1024L));
                int usedPct = (int) (((totalMb - freeMb) * 100L) / totalMb);

                StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
                double freeGb = (stat.getAvailableBlocksLong() * stat.getBlockSizeLong())
                        / (1024.0 * 1024.0 * 1024.0);

                String dnsHost = Settings.Global.getString(ctx.getContentResolver(), "private_dns_specifier");
                boolean dnsActive = MaterialThemeHelper.isAdGuardDnsActive(ctx);

                FreeMyTvRepository.WeatherInfo wx = FreeMyTvRepository.get(ctx).getWeather();
                String city = (wx != null && wx.city != null) ? wx.city : "Madrid";
                int temp = wx != null ? wx.tempC : 21;
                String desc = wx != null ? wx.conditionSpanish() : "Despejado";
                int maxT = wx != null ? wx.maxC : 23;
                int minT = wx != null ? wx.minC : 15;

                Config cfg = Config.load(ctx);
                SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
                TvPrivacyAudit.FullAudit audit = TvPrivacyAudit.auditPackages(ctx);
                TvPrivacyAudit.AdbSecurityStatus adb = TvPrivacyAudit.inspectAdbSecurity(ctx);
                String activeLayout = AuraLayoutEngine.getActiveLayout(ctx);

                obj.put("ramFreeMb", freeMb);
                obj.put("ramTotalMb", totalMb);
                obj.put("ramUsedPct", usedPct);
                obj.put("cpuPct", MaterialThemeHelper.readCpuPercent());
                obj.put("cpuTempC", MaterialThemeHelper.readCpuTempCelsius());
                obj.put("cpuSummary", MaterialThemeHelper.getCpuAndTempSummary());
                obj.put("activeProfile", SmartTvFeatures.getActiveProfileLabel(ctx));
                obj.put("storageFreeGb", String.format(Locale.US, "%.1f", freeGb));
                obj.put("dnsActive", dnsActive);
                obj.put("dnsHost", dnsHost != null ? dnsHost : "dns.adguard-dns.com");
                obj.put("theme", MaterialThemeHelper.getCurrentPreset(ctx));
                obj.put("activeThemeId", ThemeGallery.getActiveThemeId(ctx));
                obj.put("colorPalette", MaterialThemeHelper.getColorPalettePreset(ctx));
                obj.put("dimPercent", MaterialThemeHelper.getDimPercent(ctx));
                obj.put("nightLevel", MaterialThemeHelper.getNightModeLevel(ctx));
                obj.put("nightLabel", MaterialThemeHelper.getNightModeLabel(ctx));
                obj.put("sleepRemainingMin", MaterialThemeHelper.getSleepRemainingMinutes());
                obj.put("btStatus", MaterialThemeHelper.getBluetoothAudioStatus(ctx));
                obj.put("scoreboard", MaterialThemeHelper.getStreamingScoreboardSummary(ctx));
                obj.put("spokenTime", MaterialThemeHelper.getSpanishSpokenTime());
                obj.put("weatherCity", city);
                obj.put("weatherTemp", temp);
                obj.put("weatherDesc", desc);
                obj.put("weatherMax", maxT);
                obj.put("weatherMin", minT);

                // Look Sheet + Multi-Layout + Folders + Aura Lock + Now Playing
                obj.put("homeLayout", activeLayout);
                obj.put("layoutTitle", AuraLayoutEngine.getLayoutTitle(activeLayout));
                obj.put("foldersCount", AuraFoldersManager.loadFolders(ctx).size());
                obj.put("pinConfigured", AuraLockManager.isPinConfigured(ctx));
                obj.put("screenTimeMin", AuraLockManager.getTotalScreenTimeMinutesToday(ctx));
                obj.put("nowPlaying", NowPlayingMonitor.getCompactSummary(ctx));
                obj.put("defaultHome", FirmwareHandoverHelper.isAuraDefaultHome(ctx));
                obj.put("githubPatConfigured", OtaUpdater.hasGitHubToken(ctx));
                obj.put("githubPatMasked", OtaUpdater.getMaskedToken(ctx));

                obj.put("columns", cfg.columns);
                obj.put("rowsBelowDock", cfg.rowsBelowDock);
                obj.put("glassStyle", cfg.glassStyle);
                obj.put("dockGlass", cfg.dockGlass);
                obj.put("singleRow", cfg.singleRow);
                obj.put("skyIntensity", cfg.skyIntensity);
                obj.put("festival", sp.getString("festival", ""));
                obj.put("tokenRequired", isTokenRequired(ctx));

                // Real package audit + Post-OTA alert + ADB Security
                obj.put("plan", audit.toPlanJson());
                obj.put("postOtaAlert", audit.hasPostOtaAlert());
                obj.put("reactivatedCount", audit.reactivatedBloat.size());
                obj.put("adbEnabled", adb.adbEnabled);
                obj.put("adbPortOpen", adb.tcpPort5555Open);
                obj.put("adbSecure", adb.adbSecure);
                obj.put("adbLevel", adb.level());
                obj.put("adbSummary", adb.describeSpanish());
            }
        } catch (Throwable ignored) {
        }
        return obj;
    }

    private static JSONObject buildInstalledAppsJson(Context ctx) {
        JSONObject out = new JSONObject();
        try {
            JSONArray arr = new JSONArray();
            if (ctx != null) {
                List<SmartTvFeatures.RecentAppItem> apps = SmartTvFeatures.getRecentApps(ctx, 48);
                for (SmartTvFeatures.RecentAppItem item : apps) {
                    arr.put(new JSONObject()
                            .put("pkg", item.pkg)
                            .put("label", item.label)
                            .put("locked", AuraLockManager.isPackageLocked(ctx, item.pkg))
                            .put("lastUsed", item.lastTimeUsed));
                }
            }
            out.put("ok", true);
            out.put("apps", arr);
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static JSONObject buildBackupJson(Context ctx) {
        JSONObject out = new JSONObject();
        try {
            out.put("format", "tvaura-backup-v2");
            out.put("version", APP_VERSION);
            if (ctx != null) {
                SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
                Config cfg = Config.load(ctx);
                out.put("home_layout", AuraLayoutEngine.getActiveLayout(ctx));
                out.put("folders_json", sp.getString(AuraFoldersManager.KEY_FOLDERS_JSON, ""));
                out.put("columns", cfg.columns);
                out.put("rows_below_dock", cfg.rowsBelowDock);
                out.put("glass_style", cfg.glassStyle);
                out.put("dock_glass", cfg.dockGlass);
                out.put("single_row", cfg.singleRow);
                out.put("sky_intensity", cfg.skyIntensity);
                out.put("festival", sp.getString("festival", ""));
                out.put("theme", MaterialThemeHelper.getCurrentPreset(ctx));
                out.put("dim_percent", MaterialThemeHelper.getDimPercent(ctx));
                out.put("night_level", MaterialThemeHelper.getNightModeLevel(ctx));
                out.put("active_profile", sp.getString(SmartTvFeatures.KEY_ACTIVE_PROFILE, "salon"));
                out.put("mi_tap_1x", SmartTvFeatures.getMiTapAction(ctx, 1));
                out.put("mi_tap_2x", SmartTvFeatures.getMiTapAction(ctx, 2));
                out.put("mi_tap_3x", SmartTvFeatures.getMiTapAction(ctx, 3));
                out.put("bt_quiet_guard", sp.getBoolean(SmartTvFeatures.KEY_BT_QUIET_GUARD, true));
                out.put("screensaver_mode", sp.getInt(SmartTvFeatures.KEY_SCREENSAVER_MODE, 0));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static JSONObject restoreBackupJson(MainActivity act, Context ctx, String jsonStr) {
        JSONObject res = new JSONObject();
        try {
            if (ctx == null || jsonStr == null || jsonStr.trim().isEmpty()) {
                return res.put("ok", false).put("msg", "Archivo JSON vacío");
            }
            JSONObject obj = new JSONObject(jsonStr);
            applySnapshotObject(act, ctx, obj);
            res.put("ok", true).put("msg", "♻️ Copia restaurada en el televisor");
        } catch (Throwable t) {
            try { res.put("ok", false).put("msg", "Error al restaurar JSON: " + t.getMessage()); } catch (Throwable ignored) {}
        }
        return res;
    }

    private static void applySnapshotObject(MainActivity act, Context ctx, JSONObject obj) {
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        if (obj.has("home_layout")) ed.putString(AuraLayoutEngine.KEY_HOME_LAYOUT, AuraLayoutEngine.normalizeLayout(obj.optString("home_layout", "hero")));
        if (obj.has("folders_json")) ed.putString(AuraFoldersManager.KEY_FOLDERS_JSON, obj.optString("folders_json", ""));
        if (obj.has("columns")) ed.putInt("columns", Math.max(4, Math.min(8, obj.optInt("columns", 5))));
        if (obj.has("rows_below_dock")) ed.putInt(Config.ROWS_BELOW_DOCK_KEY, Math.max(0, Math.min(3, obj.optInt("rows_below_dock", 0))));
        if (obj.has("glass_style")) ed.putString("glass_style", obj.optString("glass_style", "glass"));
        if (obj.has("dock_glass")) ed.putBoolean("dock_glass", obj.optBoolean("dock_glass", true));
        if (obj.has("single_row")) ed.putBoolean("single_row", obj.optBoolean("single_row", false));
        if (obj.has("sky_intensity")) ed.putInt("sky_intensity", Math.max(0, Math.min(100, obj.optInt("sky_intensity", 0))));
        if (obj.has("festival")) ed.putString("festival", obj.optString("festival", ""));
        if (obj.has("theme")) ed.putString(MaterialThemeHelper.KEY_WALLPAPER_PRESET, obj.optString("theme", MaterialThemeHelper.PRESET_INDIGO));
        if (obj.has("dim_percent")) ed.putInt(MaterialThemeHelper.KEY_WALLPAPER_DIM, Math.max(0, Math.min(80, obj.optInt("dim_percent", 20))));
        if (obj.has("night_level")) ed.putInt(MaterialThemeHelper.KEY_NIGHT_MODE_LEVEL, Math.max(0, Math.min(3, obj.optInt("night_level", 0))));
        if (obj.has("active_profile")) ed.putString(SmartTvFeatures.KEY_ACTIVE_PROFILE, obj.optString("active_profile", "salon"));
        if (obj.has("mi_tap_1x")) ed.putString(SmartTvFeatures.KEY_MI_TAP_1X, obj.optString("mi_tap_1x", ""));
        if (obj.has("mi_tap_2x")) ed.putString(SmartTvFeatures.KEY_MI_TAP_2X, obj.optString("mi_tap_2x", SmartTvFeatures.ACTION_RECENTS));
        if (obj.has("mi_tap_3x")) ed.putString(SmartTvFeatures.KEY_MI_TAP_3X, obj.optString("mi_tap_3x", SmartTvFeatures.ACTION_BLACKOUT));
        if (obj.has("bt_quiet_guard")) ed.putBoolean(SmartTvFeatures.KEY_BT_QUIET_GUARD, obj.optBoolean("bt_quiet_guard", true));
        if (obj.has("screensaver_mode")) ed.putInt(SmartTvFeatures.KEY_SCREENSAVER_MODE, obj.optInt("screensaver_mode", 0));
        ed.putLong(Config.SETTINGS_REVISION_KEY, sp.getLong(Config.SETTINGS_REVISION_KEY, 0L) + 1L).apply();
        MaterialThemeHelper.invalidateWallpaperCache();
        if (act != null) main().post(act::recreate);
    }

    private static JSONObject applyLookSheetConfig(MainActivity act, Context ctx, Map<String, String> params) {
        JSONObject res = new JSONObject();
        try {
            if (ctx == null) return res.put("ok", false).put("msg", "TV no activa");
            boolean trial = "1".equals(params.get("trial")) || "true".equalsIgnoreCase(params.get("trial"));
            if (trial) {
                watchdogSnapshot = buildBackupJson(ctx);
            } else {
                cancelWatchdog();
            }

            SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
            SharedPreferences.Editor ed = sp.edit();
            if (params.containsKey("home_layout")) {
                ed.putString(AuraLayoutEngine.KEY_HOME_LAYOUT, AuraLayoutEngine.normalizeLayout(params.get("home_layout")));
            }
            if (params.containsKey("columns")) {
                ed.putInt("columns", Math.max(4, Math.min(8, Integer.parseInt(params.get("columns")))));
            }
            if (params.containsKey("rows_below_dock")) {
                ed.putInt(Config.ROWS_BELOW_DOCK_KEY, Math.max(0, Math.min(3, Integer.parseInt(params.get("rows_below_dock")))));
            }
            if (params.containsKey("glass_style")) ed.putString("glass_style", params.get("glass_style"));
            if (params.containsKey("dock_glass")) ed.putBoolean("dock_glass", Boolean.parseBoolean(params.get("dock_glass")));
            if (params.containsKey("single_row")) ed.putBoolean("single_row", Boolean.parseBoolean(params.get("single_row")));
            if (params.containsKey("sky_intensity")) {
                ed.putInt("sky_intensity", Math.max(0, Math.min(100, Integer.parseInt(params.get("sky_intensity")))));
            }
            if (params.containsKey("festival")) ed.putString("festival", params.get("festival"));
            if (params.containsKey("theme")) {
                String themeVal = params.get("theme");
                if (themeVal != null) {
                    themeVal = themeVal.trim();
                    if (!themeVal.isEmpty() && !"keep".equalsIgnoreCase(themeVal)) {
                        if (themeVal.startsWith("preset:") || themeVal.startsWith("file:") || themeVal.startsWith("asset:")) {
                            ed.putString(MaterialThemeHelper.KEY_WALLPAPER_PRESET, themeVal);
                            if (themeVal.startsWith("preset:")) {
                                ed.putString(MaterialThemeHelper.KEY_COLOR_PALETTE, themeVal);
                                ed.putString(ThemeGallery.KEY_ACTIVE_THEME_ID, "m3_" + themeVal.substring(7));
                                ed.putString(Config.WALLPAPER_CHOICE_KEY, WallpaperRotation.CHOICE_NONE);
                            }
                        }
                    }
                }
            }
            ed.putLong(Config.SETTINGS_REVISION_KEY, sp.getLong(Config.SETTINGS_REVISION_KEY, 0L) + 1L).apply();
            if (params.containsKey("dim")) {
                try {
                    int dim = Math.max(0, Math.min(80, Integer.parseInt(params.get("dim").trim())));
                    MaterialThemeHelper.setDimPercent(ctx, dim);
                } catch (Throwable ignored) {}
            }
            MaterialThemeHelper.invalidateWallpaperCache();

            if (act != null) main().post(act::recreate);

            if (trial) {
                scheduleWatchdog(ctx);
                res.put("ok", true).put("msg", "✨ Look Sheet aplicado (prueba 90s · pulsa Confirmar para mantener)");
            } else {
                res.put("ok", true).put("msg", "✨ Look Sheet aplicado en la TV");
            }
        } catch (Throwable t) {
            try { res.put("ok", false).put("msg", "Error Look Sheet: " + t.getMessage()); } catch (Throwable ignored) {}
        }
        return res;
    }

    private static void scheduleWatchdog(final Context ctx) {
        cancelWatchdog();
        watchdogRollbackTask = () -> {
            JSONObject snap = watchdogSnapshot;
            watchdogSnapshot = null;
            if (snap != null) {
                applySnapshotObject(currentActivity, ctx, snap);
            }
        };
        main().postDelayed(watchdogRollbackTask, 90_000L);
    }

    private static void cancelWatchdog() {
        if (watchdogRollbackTask != null) {
            main().removeCallbacks(watchdogRollbackTask);
            watchdogRollbackTask = null;
        }
        watchdogSnapshot = null;
    }

    private static JSONObject handleWallpaperUpload(MainActivity act, Context ctx, byte[] data) {
        JSONObject res = new JSONObject();
        try {
            if (ctx == null || data == null || data.length < 128) {
                return res.put("ok", false).put("msg", "Imagen vacía o demasiado pequeña");
            }
            File dest = new File(ctx.getFilesDir(), "aura_custom_wallpaper.jpg");
            try (FileOutputStream fos = new FileOutputStream(dest)) {
                fos.write(data);
            }
            SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
            sp.edit()
                    .putString(MaterialThemeHelper.KEY_WALLPAPER_PRESET, "file:" + dest.getAbsolutePath())
                    .putString(Config.WALLPAPER_CHOICE_KEY, WallpaperRotation.CHOICE_NONE)
                    .putString(ThemeGallery.KEY_ACTIVE_THEME_ID, "photo:" + dest.getAbsolutePath())
                    .apply();
            MaterialThemeHelper.invalidateWallpaperCache();
            if (act != null) main().post(act::refreshCompanionUi);
            res.put("ok", true).put("msg", "🖼️ Fondo personalizado aplicado en la TV");
        } catch (Throwable t) {
            try { res.put("ok", false).put("msg", "Error subiendo imagen: " + t.getMessage()); } catch (Throwable ignored) {}
        }
        return res;
    }

    private static JSONObject buildSanitizedDiagnosticsJson(Context ctx) {
        JSONObject obj = new JSONObject();
        try {
            obj.put("app", "Aura TV Home");
            obj.put("version", APP_VERSION);
            obj.put("model", Build.MODEL);
            obj.put("device", Build.DEVICE);
            obj.put("android", Build.VERSION.RELEASE);
            obj.put("sdk", Build.VERSION.SDK_INT);
            if (ctx != null) {
                TvPrivacyAudit.FullAudit audit = TvPrivacyAudit.auditPackages(ctx);
                TvPrivacyAudit.AdbSecurityStatus adb = TvPrivacyAudit.inspectAdbSecurity(ctx);
                obj.put("homeLayout", AuraLayoutEngine.getActiveLayout(ctx));
                obj.put("foldersCount", AuraFoldersManager.loadFolders(ctx).size());
                obj.put("pinConfigured", AuraLockManager.isPinConfigured(ctx));
                obj.put("defaultHome", FirmwareHandoverHelper.isAuraDefaultHome(ctx));
                obj.put("userAppCount", audit.userAppsCount);
                obj.put("reactivatedBloatCount", audit.reactivatedBloat.size());
                obj.put("adbLevel", adb.level());
                obj.put("adGuardDnsActive", MaterialThemeHelper.isAdGuardDnsActive(ctx));
            }
        } catch (Throwable ignored) {
        }
        return obj;
    }

    private static JSONObject executeAction(MainActivity act, Context ctx, Map<String, String> params) {
        JSONObject res = new JSONObject();
        try {
            String cmd = params.get("cmd");
            if (cmd == null || ctx == null) {
                res.put("ok", false);
                res.put("msg", "Comando vacío");
                return res;
            }
            switch (cmd) {
                case "set_layout": {
                    String id = AuraLayoutEngine.normalizeLayout(params.get("id"));
                    AuraLayoutEngine.setActiveLayout(ctx, id);
                    if (act != null) main().post(act::recreate);
                    res.put("ok", true);
                    res.put("layout", id);
                    res.put("msg", "📐 Diseño aplicado: " + AuraLayoutEngine.getLayoutTitle(id));
                    break;
                }
                case "auralock_dialog": {
                    if (act != null) main().post(() -> AuraLockManager.showAuraLockDashboardDialog(act));
                    res.put("ok", true);
                    res.put("msg", "🔒 Panel Aura Lock y Screen Time abierto en TV");
                    break;
                }
                case "debloat_dialog": {
                    if (act != null) main().post(() -> MultiBrandDebloater.showDebloatStudioDialog(act));
                    res.put("ok", true);
                    res.put("msg", "🧹 Asistente Debloat abierto en TV");
                    break;
                }
                case "folders_dialog": {
                    if (act != null) main().post(() -> AuraFoldersManager.showFoldersManagerDialog(act));
                    res.put("ok", true);
                    res.put("msg", "📁 Gestor de Carpetas abierto en TV");
                    break;
                }
                case "boost": {
                    String summary = MaterialThemeHelper.optimizeRam(ctx);
                    if (act != null) main().post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("msg", summary);
                    break;
                }
                case "night_cycle": {
                    int next = MaterialThemeHelper.cycleNightModeLevel(ctx);
                    if (act != null) main().post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("nightLevel", next);
                    res.put("msg", "🌙 Filtro Nocturno: " + MaterialThemeHelper.getNightModeLabel(ctx));
                    break;
                }
                case "night": {
                    int lvl = Integer.parseInt(params.getOrDefault("level", "0"));
                    MaterialThemeHelper.setNightModeLevel(ctx, lvl);
                    if (act != null) main().post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("nightLevel", lvl);
                    res.put("msg", "🌙 Filtro Nocturno: " + MaterialThemeHelper.getNightModeLabel(ctx));
                    break;
                }
                case "theme": {
                    String theme = params.getOrDefault("value", MaterialThemeHelper.PRESET_SOLAR);
                    if (theme == null || theme.trim().isEmpty()) {
                        theme = MaterialThemeHelper.PRESET_SOLAR;
                    } else {
                        theme = theme.trim();
                    }
                    SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
                    SharedPreferences.Editor ed = sp.edit()
                            .putString(MaterialThemeHelper.KEY_WALLPAPER_PRESET, theme)
                            .putString(Config.WALLPAPER_CHOICE_KEY, WallpaperRotation.CHOICE_NONE);
                    if (theme.startsWith("preset:")) {
                        ed.putString(MaterialThemeHelper.KEY_COLOR_PALETTE, theme);
                        ed.putString(ThemeGallery.KEY_ACTIVE_THEME_ID, "m3_" + theme.substring(7));
                    }
                    ed.apply();
                    MaterialThemeHelper.invalidateWallpaperCache();
                    if (act != null) main().post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("theme", theme);
                    res.put("msg", "🎨 Tema Material 3 aplicado");
                    break;
                }
                case "screensaver": {
                    main().post(() -> {
                        try {
                            Intent i = new Intent(ctx, ClockActivity.class);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            ctx.startActivity(i);
                        } catch (Throwable ignored) {}
                    });
                    res.put("ok", true);
                    res.put("msg", "🕒 Galería de 6 Salvapantallas iniciada en TV");
                    break;
                }
                case "bluetooth": {
                    main().post(() -> MaterialThemeHelper.openBluetoothSettings(ctx));
                    res.put("ok", true);
                    res.put("msg", "🎧 Ajustes Bluetooth abiertos en TV");
                    break;
                }
                case "launch": {
                    String reqPkg = params.get("pkg");
                    String pkg = MaterialThemeHelper.resolveInstalledPackage(ctx, reqPkg);
                    if (pkg != null && !pkg.isEmpty()) {
                        final String label = MaterialThemeHelper.getAppLabel(ctx, pkg);
                        main().post(() -> {
                            Runnable doLaunch = () -> {
                                try {
                                    Intent launch = ctx.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
                                    if (launch == null) launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
                                    if (launch != null) {
                                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                        LastOpened.record(ctx, pkg);
                                        ctx.startActivity(launch);
                                    }
                                } catch (Throwable ignored) {}
                            };
                            if (act != null) {
                                AuraLockManager.checkAndRunProtected(act, pkg, label, doLaunch);
                            } else if (!AuraLockManager.shouldInterceptLaunch(ctx, pkg)) {
                                doLaunch.run();
                            }
                        });
                        res.put("ok", true);
                        res.put("msg", AuraLockManager.shouldInterceptLaunch(ctx, pkg)
                                ? "🔒 Confirma el PIN en la pantalla de tu TV para abrir " + label
                                : "▶ Abriendo " + label);
                    } else {
                        res.put("ok", false);
                        res.put("msg", "App no encontrada");
                    }
                    break;
                }
                case "key": {
                    String code = params.getOrDefault("code", "");
                    handleRemoteKey(act, ctx, code);
                    res.put("ok", true);
                    res.put("msg", "Tecla enviada: " + code);
                    break;
                }
                case "drawer": {
                    if (act != null) main().post(act::openCompanionDrawer);
                    res.put("ok", true);
                    res.put("msg", "✨ Centro TV alternado");
                    break;
                }
                case "library": {
                    if (act != null) main().post(act::openCompanionLibrary);
                    res.put("ok", true);
                    res.put("msg", "⊞ Cajón de Apps alternado");
                    break;
                }
                case "inputs": {
                    if (act != null) main().post(act::openCompanionInputs);
                    res.put("ok", true);
                    res.put("msg", "🔌 Selector HDMI abierto");
                    break;
                }
                case "settings": {
                    if (act != null) main().post(act::openCompanionSettings);
                    res.put("ok", true);
                    res.put("msg", "⚙️ Ajustes abiertos en TV");
                    break;
                }
                case "sleep_cycle": {
                    if (act != null) main().post(act::cycleCompanionSleepTimer);
                    else MaterialThemeHelper.cycleSleepTimerMinutes();
                    res.put("ok", true);
                    res.put("msg", "⏱️ Temporizador Sleep actualizado");
                    break;
                }
                case "filter": {
                    String val = params.getOrDefault("value", "explore");
                    if (act != null) main().post(() -> act.selectCompanionBillboardTab(val));
                    res.put("ok", true);
                    res.put("msg", "🎬 Cartelera: " + val);
                    break;
                }
                case "search": {
                    String q = params.getOrDefault("query", "");
                    if (act != null && !q.isEmpty()) main().post(() -> act.performCompanionSearch(q));
                    res.put("ok", true);
                    res.put("msg", "🔎 Buscando en TV: " + q);
                    break;
                }
                case "recents": {
                    if (act != null) main().post(act::openCompanionRecents);
                    res.put("ok", true);
                    res.put("msg", "🗂️ Selector de Apps Recientes abierto");
                    break;
                }
                case "continue": {
                    if (act != null) main().post(act::openCompanionContinue);
                    res.put("ok", true);
                    res.put("msg", "🎬 Hub Seguir Viendo abierto");
                    break;
                }
                case "blackout": {
                    if (act != null) main().post(act::openCompanionBlackout);
                    res.put("ok", true);
                    res.put("msg", "🌑 Modo Solo Audio (Pantalla Negra) activado");
                    break;
                }
                case "universal_search": {
                    if (act != null) main().post(act::openCompanionUniversalSearch);
                    res.put("ok", true);
                    res.put("msg", "🔎 Buscador Universal abierto");
                    break;
                }
                case "qr": {
                    if (act != null) main().post(act::openCompanionQr);
                    res.put("ok", true);
                    res.put("msg", "📲 Código QR TV Aura mostrado en pantalla");
                    break;
                }
                case "profile_cycle": {
                    if (act != null) main().post(act::cycleCompanionProfile);
                    res.put("ok", true);
                    res.put("msg", "👤 Perfil cambiado en la TV");
                    break;
                }
                case "inspector": {
                    if (act != null) main().post(act::openCompanionInspector);
                    res.put("ok", true);
                    res.put("msg", "🔍 Inspector Hardware y Privacidad abierto");
                    break;
                }
                case "adguard_toggle": {
                    String msg = MaterialThemeHelper.toggleAdGuardDns(ctx);
                    if (act != null) main().post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("msg", msg);
                    break;
                }
                case "theme_gallery": {
                    if (act != null) main().post(act::openCompanionThemeGallery);
                    res.put("ok", true);
                    res.put("msg", "🎨 Galería Visual de Temas abierta en la TV");
                    break;
                }
                case "check_update": {
                    if (act != null) main().post(act::openCompanionUpdater);
                    res.put("ok", true);
                    res.put("msg", "🔄 Comprobando actualizaciones OTA desde GitHub en la TV...");
                    break;
                }
                case "set_github_pat": {
                    String pat = params.getOrDefault("pat", "").trim();
                    if (pat.isEmpty()) {
                        OtaUpdater.clearGitHubToken(ctx);
                        res.put("ok", true).put("msg", "🌐 Token GitHub OTA eliminado (modo público)");
                    } else if (OtaUpdater.setGitHubToken(ctx, pat)) {
                        res.put("ok", true)
                                .put("masked", OtaUpdater.getMaskedToken(ctx))
                                .put("msg", "🔐 Token GitHub OTA guardado en la TV (" + OtaUpdater.getMaskedToken(ctx) + ")");
                    } else {
                        res.put("ok", false).put("msg", "Formato de Token GitHub no válido (mínimo 16 caracteres)");
                    }
                    break;
                }
                case "clear_github_pat": {
                    OtaUpdater.clearGitHubToken(ctx);
                    res.put("ok", true).put("msg", "🌐 Token GitHub OTA eliminado de la TV");
                    break;
                }
                case "apply_theme": {
                    String id = params.getOrDefault("id", "");
                    ThemeGallery.ThemeSpec spec = ThemeGallery.findById(id);
                    if (act != null && spec != null) {
                        main().post(() -> act.applyCompanionThemeById(id));
                        res.put("ok", true);
                        res.put("msg", "🎨 Tema aplicado en TV: " + spec.name);
                    } else {
                        res.put("ok", false);
                        res.put("msg", "Tema no encontrado: " + id);
                    }
                    break;
                }
                case "random_theme": {
                    if (act != null) {
                        main().post(() -> ThemeGallery.applyRandomTheme(act));
                        res.put("ok", true);
                        res.put("msg", "🎲 Tema aleatorio aplicado en la TV");
                    } else {
                        res.put("ok", false);
                        res.put("msg", "TV no activa");
                    }
                    break;
                }
                case "set_dim": {
                    int val = MaterialThemeHelper.getDimPercent(ctx);
                    try {
                        val = Integer.parseInt(params.getOrDefault("value", String.valueOf(val)).trim());
                    } catch (Throwable ignored) {}
                    val = Math.max(0, Math.min(80, val));
                    MaterialThemeHelper.setDimPercent(ctx, val);
                    MaterialThemeHelper.invalidateWallpaperCache();
                    if (act != null) main().post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("dimPercent", val);
                    res.put("msg", "🔅 Atenuación de fondo: " + val + "%");
                    break;
                }
                case "set_mi_key": {
                    int taps = 1;
                    try { taps = Integer.parseInt(params.getOrDefault("taps", "1")); } catch (Throwable ignored) {}
                    String target = params.getOrDefault("target", "");
                    if (!target.isEmpty()) {
                        SmartTvFeatures.setMiTapAction(ctx, taps, target);
                        res.put("ok", true);
                        res.put("msg", "🎮 Botón Mi (" + taps + "x) → " + SmartTvFeatures.describeAction(ctx, target));
                    } else {
                        res.put("ok", false);
                        res.put("msg", "Destino del botón Mi vacío");
                    }
                    break;
                }
                default:
                    res.put("ok", false);
                    res.put("msg", "Comando desconocido: " + cmd);
                    break;
            }
        } catch (Throwable t) {
            try { res.put("ok", false).put("msg", String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
        }
        return res;
    }

    private static void handleRemoteKey(MainActivity act, Context ctx, String code) {
        AudioManager audio = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        if ("VOL_UP".equalsIgnoreCase(code) && audio != null) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
            return;
        }
        if ("VOL_DOWN".equalsIgnoreCase(code) && audio != null) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
            return;
        }
        if ("MUTE".equalsIgnoreCase(code) && audio != null) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI);
            return;
        }
        if ("HOME".equalsIgnoreCase(code)) {
            main().post(() -> {
                if (act != null) act.handleCompanionKey("BACK");
                Intent home = new Intent(ctx, MainActivity.class);
                home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                ctx.startActivity(home);
            });
            return;
        }
        if (act == null) return;
        main().post(() -> act.handleCompanionKey(code));
    }

    private static void sendResponse(OutputStream out, String status, String contentType, String body, String allowedOrigin) throws Exception {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String corsLine = allowedOrigin != null
                ? "Access-Control-Allow-Origin: " + allowedOrigin + "\r\nVary: Origin\r\n"
                : "";
        String headers = "HTTP/1.1 " + status + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + corsLine
                + "Access-Control-Allow-Headers: Content-Type, X-Aura-Token\r\n"
                + "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.flush();
    }

    private static String loadWebAppHtml(Context ctx) {
        if (ctx != null) {
            try (InputStream is = ctx.getAssets().open("companion.html")) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
                return new String(bos.toByteArray(), StandardCharsets.UTF_8);
            } catch (Throwable ignored) {
            }
        }
        return "<!DOCTYPE html><html><body style='background:#050505;color:#fff;font-family:sans-serif;padding:24px'><h1>Aura TV Home &amp; TV Aura v" + APP_VERSION + "</h1><p>Servidor activo en puerto 8765.</p></body></html>";
    }
}
