package com.gathin.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Local Wi-Fi Companion Server (port 8765) for the Gathin TV Companion Phone App
 * and Mobile Web Controller. Allows connecting, analysing, cleaning RAM, switching
 * M3 themes, toggling Night Mode, and controlling the TV from an Android phone.
 */
public final class PhoneCompanionServer {

    public static final int PORT = 8765;

    private static ServerSocket serverSocket;
    private static volatile boolean running;
    private static volatile MainActivity currentActivity;
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private PhoneCompanionServer() {}

    public static synchronized void attach(MainActivity activity) {
        currentActivity = activity;
        if (running && serverSocket != null && !serverSocket.isClosed()) {
            return;
        }
        running = true;
        Thread serverThread = new Thread(PhoneCompanionServer::runLoop, "GathinPhoneCompanion");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    public static synchronized void detach(MainActivity activity) {
        if (currentActivity == activity) {
            currentActivity = null;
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
        } catch (Throwable ignored) {}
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
                    Thread worker = new Thread(() -> handleClient(client), "CompanionClient");
                    worker.setDaemon(true);
                    worker.start();
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {
            running = false;
        }
    }

    private static void handleClient(Socket client) {
        try (Socket sock = client) {
            sock.setSoTimeout(4000);
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
            String requestLine = reader.readLine();
            if (requestLine == null || requestLine.isEmpty()) return;

            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "GET";
            String fullPath = parts.length > 1 ? parts[1] : "/";

            int contentLength = 0;
            String line;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                if (line.toLowerCase(Locale.US).startsWith("content-length:")) {
                    try {
                        contentLength = Integer.parseInt(line.substring(15).trim());
                    } catch (NumberFormatException ignored) {}
                }
            }

            String body = "";
            if (contentLength > 0 && contentLength < 8192) {
                char[] buf = new char[contentLength];
                int read = reader.read(buf, 0, contentLength);
                if (read > 0) body = new String(buf, 0, read);
            }

            String path = fullPath;
            String query = "";
            int qIdx = fullPath.indexOf('?');
            if (qIdx >= 0) {
                path = fullPath.substring(0, qIdx);
                query = fullPath.substring(qIdx + 1);
            }
            if (!body.isEmpty() && body.contains("=")) {
                query = query.isEmpty() ? body : (query + "&" + body);
            }
            Map<String, String> params = parseQuery(query);

            OutputStream out = sock.getOutputStream();
            if ("OPTIONS".equalsIgnoreCase(method)) {
                sendResponse(out, "200 OK", "text/plain; charset=utf-8", "OK");
                return;
            }

            MainActivity act = currentActivity;
            Context ctx = act != null ? act.getApplicationContext() : null;

            if ("/api/status".equals(path)) {
                String json = buildStatusJson(ctx).toString();
                sendResponse(out, "200 OK", "application/json; charset=utf-8", json);
            } else if ("/api/action".equals(path)) {
                String json = executeAction(act, ctx, params).toString();
                sendResponse(out, "200 OK", "application/json; charset=utf-8", json);
            } else {
                sendResponse(out, "200 OK", "text/html; charset=utf-8", buildWebAppHtml());
            }
        } catch (Throwable ignored) {}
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
                } catch (Throwable ignored) {}
            }
        }
        return map;
    }

    private static JSONObject buildStatusJson(Context ctx) {
        JSONObject obj = new JSONObject();
        try {
            obj.put("ok", true);
            obj.put("app", "Gathin TV Home");
            obj.put("version", "2.5.0");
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

                JSONArray plan = new JSONArray();
                plan.put(new JSONObject().put("label", "Anuncios y Banners (Adverts)").put("status", "off").put("count", 7));
                plan.put(new JSONObject().put("label", "Telemetría y Rastreo (Tracking)").put("status", "off").put("count", 6));
                plan.put(new JSONObject().put("label", "Apps Basura Preinstaladas").put("status", "off").put("count", 5));
                plan.put(new JSONObject().put("label", "Extras Xiaomi (PatchWall / Miicks)").put("status", "off").put("count", 4));
                plan.put(new JSONObject().put("label", "Tus Apps (Streaming, HDMI, Mando)").put("status", "stay").put("count", 12));
                obj.put("plan", plan);
            }
        } catch (Throwable ignored) {}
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
                    if (act != null) {
                        mainHandler.post(act::refreshCompanionUi);
                    }
                    res.put("ok", true);
                    res.put("msg", summary);
                    break;
                }
                case "night_cycle": {
                    int next = MaterialThemeHelper.cycleNightModeLevel(ctx);
                    if (act != null) {
                        mainHandler.post(act::refreshCompanionUi);
                    }
                    res.put("ok", true);
                    res.put("nightLevel", next);
                    res.put("msg", "Filtro Nocturno: " + MaterialThemeHelper.getNightModeLabel(ctx));
                    break;
                }
                case "night": {
                    int lvl = Integer.parseInt(params.getOrDefault("level", "0"));
                    MaterialThemeHelper.setNightModeLevel(ctx, lvl);
                    if (act != null) {
                        mainHandler.post(act::refreshCompanionUi);
                    }
                    res.put("ok", true);
                    res.put("nightLevel", lvl);
                    res.put("msg", "Filtro Nocturno: " + MaterialThemeHelper.getNightModeLabel(ctx));
                    break;
                }
                case "theme": {
                    String theme = params.getOrDefault("value", MaterialThemeHelper.PRESET_SOLAR);
                    MaterialThemeHelper.setCurrentPreset(ctx, theme);
                    if (act != null) {
                        mainHandler.post(act::refreshCompanionUi);
                    }
                    res.put("ok", true);
                    res.put("theme", theme);
                    res.put("msg", "Tema Material 3 aplicado");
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
                    res.put("msg", "Reloj ambiental iniciado en TV");
                    break;
                }
                case "bluetooth": {
                    mainHandler.post(() -> MaterialThemeHelper.openBluetoothSettings(ctx));
                    res.put("ok", true);
                    res.put("msg", "Ajustes Bluetooth abiertos en TV");
                    break;
                }
                case "launch": {
                    String pkg = params.get("pkg");
                    if (pkg != null && !pkg.isEmpty()) {
                        mainHandler.post(() -> {
                            try {
                                Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
                                if (launch != null) {
                                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    LastOpened.record(ctx, pkg);
                                    ctx.startActivity(launch);
                                }
                            } catch (Throwable ignored) {}
                        });
                        res.put("ok", true);
                        res.put("msg", "Abriendo app en la TV");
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
                    res.put("msg", "Centro TV alternado en pantalla");
                    break;
                }
                case "library": {
                    if (act != null) mainHandler.post(act::openCompanionLibrary);
                    res.put("ok", true);
                    res.put("msg", "Cajón de Apps alternado en TV");
                    break;
                }
                case "inputs": {
                    if (act != null) mainHandler.post(act::openCompanionInputs);
                    res.put("ok", true);
                    res.put("msg", "Selector de Entradas HDMI abierto");
                    break;
                }
                case "settings": {
                    if (act != null) mainHandler.post(act::openCompanionSettings);
                    res.put("ok", true);
                    res.put("msg", "Ajustes del Launcher abiertos en TV");
                    break;
                }
                case "sleep_cycle": {
                    int next = MaterialThemeHelper.getSleepRemainingMinutes();
                    if (act != null) {
                        mainHandler.post(act::cycleCompanionSleepTimer);
                    } else {
                        next = MaterialThemeHelper.cycleSleepTimerMinutes();
                    }
                    res.put("ok", true);
                    res.put("msg", "Temporizador de apagado actualizado");
                    break;
                }
                case "filter": {
                    String val = params.getOrDefault("value", "explore");
                    if (act != null) {
                        mainHandler.post(() -> act.selectCompanionBillboardTab(val));
                    }
                    res.put("ok", true);
                    res.put("msg", "Cartelera cambiada: " + val);
                    break;
                }
                case "search": {
                    String q = params.getOrDefault("query", "");
                    if (act != null && !q.isEmpty()) {
                        mainHandler.post(() -> act.performCompanionSearch(q));
                    }
                    res.put("ok", true);
                    res.put("msg", "Buscando en TV: " + q);
                    break;
                }
                case "recents": {
                    if (act != null) mainHandler.post(act::openCompanionRecents);
                    res.put("ok", true);
                    res.put("msg", "Selector de Apps Recientes abierto en TV");
                    break;
                }
                case "continue": {
                    if (act != null) mainHandler.post(act::openCompanionContinue);
                    res.put("ok", true);
                    res.put("msg", "Hub Seguir Viendo abierto en TV");
                    break;
                }
                case "blackout": {
                    if (act != null) mainHandler.post(act::openCompanionBlackout);
                    res.put("ok", true);
                    res.put("msg", "Modo Solo Audio (Pantalla Negra) activado");
                    break;
                }
                case "universal_search": {
                    if (act != null) mainHandler.post(act::openCompanionUniversalSearch);
                    res.put("ok", true);
                    res.put("msg", "Buscador Universal abierto en TV");
                    break;
                }
                case "qr": {
                    if (act != null) mainHandler.post(act::openCompanionQr);
                    res.put("ok", true);
                    res.put("msg", "Código QR de conexión mostrado en TV");
                    break;
                }
                case "profile_cycle": {
                    if (act != null) mainHandler.post(act::cycleCompanionProfile);
                    res.put("ok", true);
                    res.put("msg", "Perfil de usuario cambiado en TV");
                    break;
                }
                case "inspector": {
                    if (act != null) mainHandler.post(act::openCompanionInspector);
                    res.put("ok", true);
                    res.put("msg", "Inspector de Hardware y Códecs abierto");
                    break;
                }
                case "adguard_toggle": {
                    String msg = MaterialThemeHelper.toggleAdGuardDns(ctx);
                    if (act != null) mainHandler.post(act::refreshCompanionUi);
                    res.put("ok", true);
                    res.put("msg", msg);
                    break;
                }
                default:
                    res.put("ok", false);
                    res.put("msg", "Comando desconocido: " + cmd);
                    break;
            }
        } catch (Throwable t) {
            try {
                res.put("ok", false);
                res.put("msg", String.valueOf(t.getMessage()));
            } catch (Throwable ignored) {}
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
                if (act != null) {
                    act.handleCompanionKey("BACK");
                }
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
                + "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.flush();
    }

    private static String buildWebAppHtml() {
        return "<!DOCTYPE html><html lang='es'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'>"
                + "<title>Gathin TV Phone Companion v2.5.0</title>"
                + "<style>"
                + ":root{--bg:#0E131F;--card:#182032;--accent:#A8C7FA;--green:#6DD58C;--text:#ECF0F8;--sub:#A4B0C6;}"
                + "*{box-sizing:border-box;margin:0;padding:0;font-family:system-ui,-apple-system,sans-serif;}"
                + "body{background:var(--bg);color:var(--text);padding:16px;max-width:480px;margin:0 auto;}"
                + ".pill{display:inline-block;background:#1E2B45;color:var(--green);padding:4px 10px;border-radius:99px;font-size:12px;font-weight:700;margin-bottom:8px;}"
                + "h1{font-size:22px;margin-bottom:4px;} .sub{color:var(--sub);font-size:13px;margin-bottom:16px;}"
                + ".card{background:var(--card);border:1px solid rgba(168,199,250,0.16);border-radius:18px;padding:14px;margin-bottom:14px;}"
                + ".card h2{font-size:15px;color:var(--accent);margin-bottom:10px;}"
                + ".row{display:flex;justify-content:space-between;padding:6px 0;border-bottom:1px solid rgba(255,255,255,0.06);font-size:13px;}"
                + ".btn{background:#23324D;color:var(--text);border:1px solid rgba(168,199,250,0.22);border-radius:12px;padding:11px 12px;font-size:13px;font-weight:600;cursor:pointer;text-align:center;}"
                + ".btn:active{transform:scale(0.96);background:#2E4266;}"
                + ".btn-green{background:#1B4D3E;color:#85F5A8;border-color:#34A853;width:100%;margin-top:10px;font-size:14px;}"
                + ".grid3{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;}"
                + ".grid2{display:grid;grid-template-columns:repeat(2,1fr);gap:8px;}"
                + "</style></head><body>"
                + "<span class='pill' id='tvBadge'>● Conectado por Wi-Fi</span>"
                + "<h1 id='tvTitle'>Gathin TV Companion</h1>"
                + "<p class='sub' id='tvSub'>Cargando estado en vivo...</p>"
                + "<div class='card'><h2>1 · Estado y Limpieza (Clean Your TV)</h2>"
                + "<div id='planBox'></div>"
                + "<button class='btn btn-green' onclick=\"act('boost')\">✨ Optimizar y Liberar RAM (Make it clean)</button></div>"
                + "<div class='card'><h2>2 · Mando a Distancia Táctil y Accesos TV</h2>"
                + "<div class='grid3'>"
                + "<button class='btn' onclick=\"key('BACK')\">⬅ Atrás</button>"
                + "<button class='btn' onclick=\"key('UP')\">▲ Arriba</button>"
                + "<button class='btn' onclick=\"key('HOME')\">🏠 Home</button>"
                + "<button class='btn' onclick=\"key('LEFT')\">◀ Izq</button>"
                + "<button class='btn' style='background:#2B436B;color:#fff' onclick=\"key('OK')\">● OK</button>"
                + "<button class='btn' onclick=\"key('RIGHT')\">▶ Der</button>"
                + "<button class='btn' onclick=\"key('VOL_DOWN')\">🔉 Vol -</button>"
                + "<button class='btn' onclick=\"key('DOWN')\">▼ Abajo</button>"
                + "<button class='btn' onclick=\"key('VOL_UP')\">🔊 Vol +</button>"
                + "</div>"
                + "<div class='grid3' style='margin-top:8px'>"
                + "<button class='btn' onclick=\"key('MENU')\">☰ Menú</button>"
                + "<button class='btn' onclick=\"act('drawer')\">✨ Centro TV</button>"
                + "<button class='btn' onclick=\"act('library')\">⊞ Cajón Apps</button>"
                + "<button class='btn' onclick=\"act('inputs')\">🔌 HDMI</button>"
                + "<button class='btn' onclick=\"act('sleep_cycle')\">⏱️ Sleep</button>"
                + "<button class='btn' onclick=\"key('MUTE')\">🔇 Mute</button>"
                + "</div></div>"
                + "<div class='card'><h2>3 · Controlar Cartelera y Buscar en TV</h2>"
                + "<div class='grid2'>"
                + "<button class='btn' onclick=\"flt('explore')\">🎬 Explorar</button>"
                + "<button class='btn' onclick=\"flt('movies')\">🍿 Películas</button>"
                + "<button class='btn' onclick=\"flt('shows')\">📺 Series</button>"
                + "<button class='btn' onclick=\"flt('live')\">🔴 En Directo</button>"
                + "</div>"
                + "<button class='btn' style='width:100%;margin-top:8px' onclick=\"flt('rotate')\">↻ Rotar Recomendaciones Cartelera</button>"
                + "<div style='display:flex;gap:8px;margin-top:10px'>"
                + "<input id='qBox' placeholder='Buscar en YouTube TV...' style='flex:1;background:#101726;color:#fff;border:1px solid #2D3C59;border-radius:10px;padding:10px;font-size:13px'>"
                + "<button class='btn' onclick=\"srch()\">🔎 Buscar</button>"
                + "</div></div>"
                + "<div class='card'><h2>4 · Smart TV, Confort Nocturno y Temas M3</h2>"
                + "<div class='grid2'>"
                + "<button class='btn' onclick=\"act('recents')\">🗂️ Recientes</button>"
                + "<button class='btn' onclick=\"act('continue')\">🎬 Seguir Viendo</button>"
                + "<button class='btn' onclick=\"act('blackout')\">🌑 Solo Audio</button>"
                + "<button class='btn' onclick=\"act('profile_cycle')\">👤 Cambiar Perfil</button>"
                + "<button class='btn' onclick=\"act('adguard_toggle')\">🛡️ AdGuard DNS</button>"
                + "<button class='btn' onclick=\"act('inspector')\">🔍 Inspector TV</button>"
                + "<button class='btn' onclick=\"act('night_cycle')\">🌙 Filtro Noche</button>"
                + "<button class='btn' onclick=\"act('bluetooth')\">🎧 Audio BT</button>"
                + "<button class='btn' onclick=\"act('screensaver')\">🕒 Galería Reloj</button>"
                + "<button class='btn' onclick=\"theme('preset:solar')\">☀️ Ciclo Solar</button>"
                + "<button class='btn' onclick=\"theme('preset:indigo')\">💜 Lavanda M3</button>"
                + "<button class='btn' onclick=\"theme('preset:amoled')\">🖤 Negro OLED</button>"
                + "</div></div>"
                + "<div class='card'><h2>5 · Lanzar Streaming en 1 Toque</h2>"
                + "<div class='grid2'>"
                + "<button class='btn' onclick=\"launch('es.plus.yomvi')\">Movistar Plus+</button>"
                + "<button class='btn' onclick=\"launch('com.netflix.ninja')\">Netflix</button>"
                + "<button class='btn' onclick=\"launch('com.wbd.stream')\">Max</button>"
                + "<button class='btn' onclick=\"launch('com.skyshowtime.skyshowtime.google')\">SkyShowtime</button>"
                + "<button class='btn' onclick=\"launch('com.google.android.youtube.tv')\">YouTube</button>"
                + "<button class='btn' onclick=\"launch('com.rtve.androidtv')\">RTVE Play</button>"
                + "</div></div>"
                + "<script>"
                + "async function load(){try{const r=await fetch('/api/status');const d=await r.json();"
                + "document.getElementById('tvTitle').textContent=d.model+' · v'+d.version;"
                + "document.getElementById('tvSub').textContent='🌤️ '+d.weatherCity+' '+d.weatherTemp+'°C · RAM: '+d.ramFreeMb+' MB ('+(100-d.ramUsedPct)+'%) · '+(d.cpuSummary||'');"
                + "let h='';(d.plan||[]).forEach(p=>{h+=`<div class='row'><span>${p.label}</span><b style='color:${p.status==='off'?'#6DD58C':'#A8C7FA'}'>${p.status==='off'?'DESACTIVADO':'ACTIVO'}</b></div>`;});"
                + "document.getElementById('planBox').innerHTML=h;}catch(e){}}"
                + "async function act(c){await fetch('/api/action?cmd='+c,{method:'POST'});load();}"
                + "async function key(k){await fetch('/api/action?cmd=key&code='+k,{method:'POST'});}"
                + "async function flt(v){await fetch('/api/action?cmd=filter&value='+v,{method:'POST'});}"
                + "async function srch(){const q=document.getElementById('qBox').value;if(q)await fetch('/api/action?cmd=search&query='+encodeURIComponent(q),{method:'POST'});}"
                + "async function theme(t){await fetch('/api/action?cmd=theme&value='+encodeURIComponent(t),{method:'POST'});load();}"
                + "async function launch(p){await fetch('/api/action?cmd=launch&pkg='+encodeURIComponent(p),{method:'POST'});}"
                + "load();setInterval(load,5000);"
                + "</script></body></html>";
    }
}
