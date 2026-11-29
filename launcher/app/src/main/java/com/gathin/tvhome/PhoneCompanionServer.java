package com.gathin.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;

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

/**
 * Local Wi-Fi Companion Server (port 8765) for TV Aura (Android Phone App + On-Air Web PWA).
 * v2.6.0 Features:
 * - Zero-config mDNS/NSD advertisement (_tvaura._tcp.)
 * - Optional QR Pairing Token gate (X-Aura-Token / ?token=)
 * - Real Package Audit (TvPrivacyAudit) + Active NetCheck (/api/netcheck) + ADB Security status
 * - Dynamic Installed Apps (/api/apps), Look Sheet (/api/config + 90s Watchdog + /api/confirm)
 * - Custom Wallpaper Upload (/api/wallpaper) & 1-Tap Backup/Restore (/api/backup, /api/restore)
 */
public final class PhoneCompanionServer {

    public static final int PORT = 8765;
    public static final String NSD_SERVICE_TYPE = "_tvaura._tcp.";
    private static final String KEY_AURA_TOKEN = "m3_aura_token";
    private static final String KEY_TOKEN_REQUIRED = "m3_aura_token_required";
    private static final int MAX_UPLOAD_BYTES = 4 * 1024 * 1024; // 4 MB wallpaper cap

    private static ServerSocket serverSocket;
    private static volatile boolean running;
    private static volatile MainActivity currentActivity;
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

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

    public static boolean isTokenRequired(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_TOKEN_REQUIRED, false);
    }

    public static void setTokenRequired(Context ctx, boolean required) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_TOKEN_REQUIRED, required).apply();
    }

    private static void registerNsd(Context ctx) {
        if (nsdRegistered) return;
        try {
            NsdManager mgr = (NsdManager) ctx.getSystemService(Context.NSD_SERVICE);
            if (mgr == null) return;
            NsdServiceInfo info = new NsdServiceInfo();
            String model = (Build.MODEL != null ? Build.MODEL : "XiaomiTV").replaceAll("[^A-Za-z0-9\\-_]", "");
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
            sock.setSoTimeout(8000);
            BufferedInputStream in = new BufferedInputStream(sock.getInputStream());
            String requestLine = readAsciiLine(in);
            if (requestLine == null || requestLine.isEmpty()) return;

            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "GET";
            String fullPath = parts.length > 1 ? parts[1] : "/";

            int contentLength = 0;
            String headerToken = "";
            String line;
            while ((line = readAsciiLine(in)) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    String k = line.substring(0, colon).trim().toLowerCase(Locale.US);
                    String v = line.substring(colon + 1).trim();
                    if ("content-length".equals(k)) {
                        try { contentLength = Integer.parseInt(v); } catch (NumberFormatException ignored) {}
                    } else if ("x-aura-token".equals(k)) {
                        headerToken = v;
                    }
                }
            }

            byte[] rawBody = new byte[0];
            if (contentLength > 0 && contentLength <= MAX_UPLOAD_BYTES) {
                rawBody = readExactBytes(in, contentLength);
            }

            String path = fullPath;
            String query = "";
            int qIdx = fullPath.indexOf('?');
            if (qIdx >= 0) {
                path = fullPath.substring(0, qIdx);
                query = fullPath.substring(qIdx + 1);
            }
            if (rawBody.length > 0 && !"/api/wallpaper".equals(path) && !"/api/restore".equals(path)) {
                String bodyStr = new String(rawBody, StandardCharsets.UTF_8);
                if (bodyStr.contains("=")) {
                    query = query.isEmpty() ? bodyStr : (query + "&" + bodyStr);
                }
            }
            Map<String, String> params = parseQuery(query);

            OutputStream out = sock.getOutputStream();
            if ("OPTIONS".equalsIgnoreCase(method)) {
                sendResponse(out, "200 OK", "text/plain; charset=utf-8", "OK");
                return;
            }

            MainActivity act = currentActivity;
            Context ctx = act != null ? act.getApplicationContext() : null;

            // Enforce optional QR Token lock on mutating endpoints
            if ("POST".equalsIgnoreCase(method) && ctx != null && isTokenRequired(ctx)) {
                String provided = !headerToken.isEmpty() ? headerToken : params.getOrDefault("token", "");
                if (!getOrCreateToken(ctx).equals(provided)) {
                    sendResponse(out, "403 Forbidden", "application/json; charset=utf-8",
                            "{\"ok\":false,\"msg\":\"🔒 Token QR requerido. Escanea el código QR en tu TV.\"}");
                    return;
                }
            }

            if ("/api/status".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", buildStatusJson(ctx).toString());
            } else if ("/api/action".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", executeAction(act, ctx, params).toString());
            } else if ("/api/netcheck".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", TvPrivacyAudit.runNetCheck().toJson().toString());
            } else if ("/api/apps".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", buildInstalledAppsJson(ctx).toString());
            } else if ("/api/themes".equals(path)) {
                JSONObject th = new JSONObject();
                try {
                    th.put("ok", true);
                    th.put("themes", ctx != null ? ThemeGallery.catalogToJson(ctx) : new JSONArray());
                } catch (Throwable ignored) {}
                sendResponse(out, "200 OK", "application/json; charset=utf-8", th.toString());
            } else if ("/api/config".equals(path)) {
                if ("POST".equalsIgnoreCase(method)) {
                    sendResponse(out, "200 OK", "application/json; charset=utf-8", applyLookSheetConfig(act, ctx, params).toString());
                } else {
                    sendResponse(out, "200 OK", "application/json; charset=utf-8", buildBackupJson(ctx).toString());
                }
            } else if ("/api/confirm".equals(path)) {
                cancelWatchdog();
                sendResponse(out, "200 OK", "application/json; charset=utf-8",
                        "{\"ok\":true,\"msg\":\"✓ Configuración Look Sheet confirmada\"}");
            } else if ("/api/wallpaper".equals(path) && "POST".equalsIgnoreCase(method)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", handleWallpaperUpload(act, ctx, rawBody).toString());
            } else if ("/api/backup".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", buildBackupJson(ctx).toString());
            } else if ("/api/restore".equals(path) && "POST".equalsIgnoreCase(method)) {
                String jsonBody = new String(rawBody, StandardCharsets.UTF_8);
                sendResponse(out, "200 OK", "application/json; charset=utf-8", restoreBackupJson(act, ctx, jsonBody).toString());
            } else if ("/api/diagnostics".equals(path)) {
                sendResponse(out, "200 OK", "application/json; charset=utf-8", buildSanitizedDiagnosticsJson(ctx).toString());
            } else {
                sendResponse(out, "200 OK", "text/html; charset=utf-8", loadWebAppHtml(ctx));
            }
        } catch (Throwable ignored) {
        }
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
            obj.put("version", "2.8.0");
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
                String city = (wx != null && wx.city != null) ? wx.city : "Adra, Almería";
                int temp = wx != null ? wx.tempC : 21;
                String desc = wx != null ? wx.conditionSpanish() : "Despejado";
                int maxT = wx != null ? wx.maxC : 23;
                int minT = wx != null ? wx.minC : 15;

                Config cfg = Config.load(ctx);
                SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
                TvPrivacyAudit.FullAudit audit = TvPrivacyAudit.auditPackages(ctx);
                TvPrivacyAudit.AdbSecurityStatus adb = TvPrivacyAudit.inspectAdbSecurity(ctx);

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

                // Look Sheet current visual config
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
            out.put("format", "tvaura-backup-v1");
            out.put("version", "2.6.0");
            if (ctx != null) {
                SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
                Config cfg = Config.load(ctx);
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
        if (act != null) mainHandler.post(act::recreate);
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

            if (act != null) mainHandler.post(act::recreate);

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
        mainHandler.postDelayed(watchdogRollbackTask, 90_000L);
    }

    private static void cancelWatchdog() {
        if (watchdogRollbackTask != null) {
            mainHandler.removeCallbacks(watchdogRollbackTask);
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
            if (act != null) mainHandler.post(act::refreshCompanionUi);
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
            obj.put("version", "2.8.0");
            obj.put("model", Build.MODEL);
            obj.put("device", Build.DEVICE);
            obj.put("android", Build.VERSION.RELEASE);
            obj.put("sdk", Build.VERSION.SDK_INT);
            if (ctx != null) {
                TvPrivacyAudit.FullAudit audit = TvPrivacyAudit.auditPackages(ctx);
                TvPrivacyAudit.AdbSecurityStatus adb = TvPrivacyAudit.inspectAdbSecurity(ctx);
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
                case "boost": {
                    String summary = MaterialThemeHelper.optimizeRam(ctx);
                    if (act != null) mainHandler.post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("msg", summary);
                    break;
                }
                case "night_cycle": {
                    int next = MaterialThemeHelper.cycleNightModeLevel(ctx);
                    if (act != null) mainHandler.post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("nightLevel", next);
                    res.put("msg", "🌙 Filtro Nocturno: " + MaterialThemeHelper.getNightModeLabel(ctx));
                    break;
                }
                case "night": {
                    int lvl = Integer.parseInt(params.getOrDefault("level", "0"));
                    MaterialThemeHelper.setNightModeLevel(ctx, lvl);
                    if (act != null) mainHandler.post(act::refreshCompanionUi);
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
                    if (act != null) mainHandler.post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("theme", theme);
                    res.put("msg", "🎨 Tema Material 3 aplicado");
                    break;
                }
                case "screensaver": {
                    mainHandler.post(() -> {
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
                    mainHandler.post(() -> MaterialThemeHelper.openBluetoothSettings(ctx));
                    res.put("ok", true);
                    res.put("msg", "🎧 Ajustes Bluetooth abiertos en TV");
                    break;
                }
                case "launch": {
                    String reqPkg = params.get("pkg");
                    String pkg = MaterialThemeHelper.resolveInstalledPackage(ctx, reqPkg);
                    if (pkg != null && !pkg.isEmpty()) {
                        mainHandler.post(() -> {
                            try {
                                Intent launch = ctx.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
                                if (launch == null) launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
                                if (launch != null) {
                                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    LastOpened.record(ctx, pkg);
                                    ctx.startActivity(launch);
                                }
                            } catch (Throwable ignored) {}
                        });
                        res.put("ok", true);
                        res.put("msg", "▶ Abriendo " + MaterialThemeHelper.getAppLabel(ctx, pkg));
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
                    if (act != null) mainHandler.post(act::openCompanionDrawer);
                    res.put("ok", true);
                    res.put("msg", "✨ Centro TV alternado");
                    break;
                }
                case "library": {
                    if (act != null) mainHandler.post(act::openCompanionLibrary);
                    res.put("ok", true);
                    res.put("msg", "⊞ Cajón de Apps alternado");
                    break;
                }
                case "inputs": {
                    if (act != null) mainHandler.post(act::openCompanionInputs);
                    res.put("ok", true);
                    res.put("msg", "🔌 Selector HDMI abierto");
                    break;
                }
                case "settings": {
                    if (act != null) mainHandler.post(act::openCompanionSettings);
                    res.put("ok", true);
                    res.put("msg", "⚙️ Ajustes abiertos en TV");
                    break;
                }
                case "sleep_cycle": {
                    if (act != null) mainHandler.post(act::cycleCompanionSleepTimer);
                    else MaterialThemeHelper.cycleSleepTimerMinutes();
                    res.put("ok", true);
                    res.put("msg", "⏱️ Temporizador Sleep actualizado");
                    break;
                }
                case "filter": {
                    String val = params.getOrDefault("value", "explore");
                    if (act != null) mainHandler.post(() -> act.selectCompanionBillboardTab(val));
                    res.put("ok", true);
                    res.put("msg", "🎬 Cartelera: " + val);
                    break;
                }
                case "search": {
                    String q = params.getOrDefault("query", "");
                    if (act != null && !q.isEmpty()) mainHandler.post(() -> act.performCompanionSearch(q));
                    res.put("ok", true);
                    res.put("msg", "🔎 Buscando en TV: " + q);
                    break;
                }
                case "recents": {
                    if (act != null) mainHandler.post(act::openCompanionRecents);
                    res.put("ok", true);
                    res.put("msg", "🗂️ Selector de Apps Recientes abierto");
                    break;
                }
                case "continue": {
                    if (act != null) mainHandler.post(act::openCompanionContinue);
                    res.put("ok", true);
                    res.put("msg", "🎬 Hub Seguir Viendo abierto");
                    break;
                }
                case "blackout": {
                    if (act != null) mainHandler.post(act::openCompanionBlackout);
                    res.put("ok", true);
                    res.put("msg", "🌑 Modo Solo Audio (Pantalla Negra) activado");
                    break;
                }
                case "universal_search": {
                    if (act != null) mainHandler.post(act::openCompanionUniversalSearch);
                    res.put("ok", true);
                    res.put("msg", "🔎 Buscador Universal abierto");
                    break;
                }
                case "qr": {
                    if (act != null) mainHandler.post(act::openCompanionQr);
                    res.put("ok", true);
                    res.put("msg", "📲 Código QR TV Aura mostrado en pantalla");
                    break;
                }
                case "profile_cycle": {
                    if (act != null) mainHandler.post(act::cycleCompanionProfile);
                    res.put("ok", true);
                    res.put("msg", "👤 Perfil cambiado en la TV");
                    break;
                }
                case "inspector": {
                    if (act != null) mainHandler.post(act::openCompanionInspector);
                    res.put("ok", true);
                    res.put("msg", "🔍 Inspector Hardware y Privacidad abierto");
                    break;
                }
                case "adguard_toggle": {
                    String msg = MaterialThemeHelper.toggleAdGuardDns(ctx);
                    if (act != null) mainHandler.post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("msg", msg);
                    break;
                }
                case "theme_gallery": {
                    if (act != null) mainHandler.post(act::openCompanionThemeGallery);
                    res.put("ok", true);
                    res.put("msg", "🎨 Galería Visual de Temas abierta en la TV");
                    break;
                }
                case "check_update": {
                    if (act != null) mainHandler.post(act::openCompanionUpdater);
                    res.put("ok", true);
                    res.put("msg", "🔄 Comprobando actualizaciones OTA desde GitHub en la TV...");
                    break;
                }
                case "apply_theme": {
                    String id = params.getOrDefault("id", "");
                    ThemeGallery.ThemeSpec spec = ThemeGallery.findById(id);
                    if (act != null && spec != null) {
                        mainHandler.post(() -> act.applyCompanionThemeById(id));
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
                        mainHandler.post(() -> ThemeGallery.applyRandomTheme(act));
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
                    if (act != null) mainHandler.post(act::refreshCompanionUi);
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
            mainHandler.post(() -> {
                if (act != null) act.handleCompanionKey("BACK");
                Intent home = new Intent(ctx, MainActivity.class);
                home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                ctx.startActivity(home);
            });
            return;
        }
        if (act == null) return;
        mainHandler.post(() -> act.handleCompanionKey(code));
    }

    private static void sendResponse(OutputStream out, String status, String contentType, String body) throws Exception {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 " + status + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Access-Control-Allow-Headers: Content-Type, X-Aura-Token\r\n"
                + "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n"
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
        return "<!DOCTYPE html><html><body style='background:#050505;color:#fff;font-family:sans-serif;padding:24px'><h1>Aura TV Home &amp; TV Aura v2.8.0</h1><p>Servidor activo en puerto 8765.</p></body></html>";
    }
}
