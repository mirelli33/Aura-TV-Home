package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Real TV Privacy, Package Audit ("Plan First" + Post-OTA detector), Active DNS/Tracker NetCheck,
 * and ADB Security Inspector inspired by cleanyourtv-website (NetCheck.tsx + privacy.ts + readme-faq.md).
 */
public final class TvPrivacyAudit {

    private static final String[] ADVERTS_PKGS = {
            "com.google.android.tvrecommendations",
            "com.google.android.tungsten.setupwraith",
            "com.android.tv.settings.overlay.partner",
            "com.xiaomi.mitv.advert",
            "com.mitv.tvhome.ad",
            "com.glance.tv",
            "com.sensara.tv"
    };

    private static final String[] TRACKING_PKGS = {
            "com.xiaomi.statistic",
            "com.miui.analytics",
            "com.xiaomi.joyose",
            "com.alphonso.pulse",
            "tv.alphonso.service",
            "com.google.android.feedback",
            "com.android.settings.intelligence"
    };

    private static final String[] BLOAT_PKGS = {
            "com.google.android.videos",
            "com.google.android.play.games",
            "com.google.android.music",
            "com.google.android.tvlauncher",
            "com.android.dreams.phototable",
            "com.netflix.partner.activation",
            "com.amazon.avod.thirdpartyclient"
    };

    private static final String[] XIAOMI_EXTRAS_PKGS = {
            "com.mitv.tvhome.atv",
            "com.mitv.tvhome.mitvplus",
            "com.xiaomi.mitv.updateservice",
            "mitv.service",
            "com.xiaomi.mitv.shop",
            "com.xiaomi.mitv.tvmanager",
            "com.xiaomi.mitv.milinkservice"
    };

    private static final String[] CONTROL_URLS = {
            "https://www.cloudflare.com/cdn-cgi/trace",
            "https://www.wikipedia.org/"
    };

    private static final String[][] TRACKER_HOSTS = {
            {"Alphonso ACR", "https://alphonso.tv/"},
            {"Xiaomi Telemetry", "https://data.mistat.xiaomi.com/"},
            {"MIUI Tracking", "https://tracking.miui.com/"},
            {"Google TV Ads", "https://googleads.g.doubleclick.net/"},
            {"Samsung ACR/Ads", "https://samsungads.com/"}
    };

    private TvPrivacyAudit() {
    }

    public static final class CategoryAudit {
        public final String label;
        public final int disabledCount;
        public final int enabledCount;
        public final List<String> activePackages;
        public final boolean isUserCategory;

        public CategoryAudit(String label, int disabledCount, int enabledCount,
                             List<String> activePackages, boolean isUserCategory) {
            this.label = label;
            this.disabledCount = disabledCount;
            this.enabledCount = enabledCount;
            this.activePackages = activePackages;
            this.isUserCategory = isUserCategory;
        }

        public String statusCode() {
            if (isUserCategory) return "stay";
            if (enabledCount == 0) return "off";
            if (disabledCount == 0) return "on";
            return "partial";
        }
    }

    public static final class FullAudit {
        public final List<CategoryAudit> categories;
        public final List<String> reactivatedBloat;
        public final int userAppsCount;

        public FullAudit(List<CategoryAudit> categories, List<String> reactivatedBloat, int userAppsCount) {
            this.categories = categories;
            this.reactivatedBloat = reactivatedBloat;
            this.userAppsCount = userAppsCount;
        }

        public boolean hasPostOtaAlert() {
            return !reactivatedBloat.isEmpty();
        }

        public JSONArray toPlanJson() {
            JSONArray arr = new JSONArray();
            for (CategoryAudit c : categories) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("label", c.label);
                    o.put("status", c.statusCode());
                    o.put("disabled", c.disabledCount);
                    o.put("enabled", c.enabledCount);
                    o.put("count", c.isUserCategory ? c.enabledCount : (c.disabledCount + c.enabledCount));
                    JSONArray act = new JSONArray();
                    for (String p : c.activePackages) act.put(p);
                    o.put("activePackages", act);
                    arr.put(o);
                } catch (Throwable ignored) {
                }
            }
            return arr;
        }
    }

    public static FullAudit auditPackages(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        List<CategoryAudit> cats = new ArrayList<>();
        List<String> reactivated = new ArrayList<>();

        cats.add(auditGroup(pm, "Anuncios y Banners (Adverts)", ADVERTS_PKGS, reactivated));
        cats.add(auditGroup(pm, "Telemetría y Rastreo (Tracking)", TRACKING_PKGS, reactivated));
        cats.add(auditGroup(pm, "Apps Basura Preinstaladas", BLOAT_PKGS, reactivated));
        cats.add(auditGroup(pm, "Extras Xiaomi (PatchWall / MiTV+)", XIAOMI_EXTRAS_PKGS, reactivated));

        int userCount = countUserLaunchableApps(ctx, pm);
        cats.add(new CategoryAudit("Tus Apps (Streaming, HDMI, Mando)", 0, userCount, new ArrayList<>(), true));
        return new FullAudit(cats, reactivated, userCount);
    }

    private static CategoryAudit auditGroup(PackageManager pm, String label, String[] pkgs, List<String> reactivated) {
        int disabled = 0;
        int enabled = 0;
        List<String> active = new ArrayList<>();
        for (String pkg : pkgs) {
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS);
                int state = pm.getApplicationEnabledSetting(pkg);
                boolean isDisabled = !ai.enabled
                        || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                        || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                        || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED;
                if (isDisabled) {
                    disabled++;
                } else {
                    enabled++;
                    active.add(pkg);
                    reactivated.add(pkg);
                }
            } catch (PackageManager.NameNotFoundException ignored) {
                // Package not present on this TV model — treated as clean
            } catch (Throwable ignored) {
            }
        }
        return new CategoryAudit(label, disabled, enabled, active, false);
    }

    private static int countUserLaunchableApps(Context ctx, PackageManager pm) {
        Set<String> pkgs = new HashSet<>();
        try {
            Intent lb = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(lb, 0)) {
                if (ri.activityInfo != null) pkgs.add(ri.activityInfo.packageName);
            }
            Intent la = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(la, 0)) {
                if (ri.activityInfo != null) pkgs.add(ri.activityInfo.packageName);
            }
            pkgs.remove(ctx.getPackageName());
        } catch (Throwable ignored) {
        }
        return pkgs.size();
    }

    // ---- Active NetCheck (Control Hosts + Real TV Telemetry Trackers) ----------------------------

    public static final class NetHostResult {
        public final String name;
        public final String url;
        public final String status; // "blocked" | "reachable" | "unclear" | "nocontrol"
        public final int latencyMs;

        public NetHostResult(String name, String url, String status, int latencyMs) {
            this.name = name;
            this.url = url;
            this.status = status;
            this.latencyMs = latencyMs;
        }
    }

    public static final class NetCheckReport {
        public final boolean controlOnline;
        public final int blockedCount;
        public final int reachableCount;
        public final int unclearCount;
        public final List<NetHostResult> hosts;

        public NetCheckReport(boolean controlOnline, List<NetHostResult> hosts) {
            this.controlOnline = controlOnline;
            this.hosts = hosts;
            int b = 0, r = 0, u = 0;
            for (NetHostResult h : hosts) {
                if ("blocked".equals(h.status)) b++;
                else if ("reachable".equals(h.status)) r++;
                else u++;
            }
            this.blockedCount = b;
            this.reachableCount = r;
            this.unclearCount = u;
        }

        public String summarySpanish() {
            if (!controlOnline) {
                return "⚠️ Sin conexión a internet (servidores de control inaccesibles)";
            }
            if (blockedCount == hosts.size() && hosts.size() > 0) {
                return "🛡️ Protección máxima: " + blockedCount + "/" + hosts.size() + " trackers TV bloqueados";
            }
            if (blockedCount > 0) {
                return "🟡 Protección parcial: " + blockedCount + " bloqueados · " + reachableCount + " accesibles";
            }
            return "🔴 Sin bloqueo DNS activo: " + reachableCount + "/" + hosts.size() + " trackers accesibles";
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("ok", true);
                obj.put("controlOnline", controlOnline);
                obj.put("blocked", blockedCount);
                obj.put("reachable", reachableCount);
                obj.put("unclear", unclearCount);
                obj.put("summary", summarySpanish());
                JSONArray arr = new JSONArray();
                for (NetHostResult h : hosts) {
                    arr.put(new JSONObject()
                            .put("name", h.name)
                            .put("url", h.url)
                            .put("status", h.status)
                            .put("latencyMs", h.latencyMs));
                }
                obj.put("hosts", arr);
            } catch (Throwable ignored) {
            }
            return obj;
        }
    }

    /** Pure logic helper for unit tests and NetCheck classification. */
    public static String classifyNetCheckResult(boolean controlOnline, boolean reached, boolean timedOut) {
        if (!controlOnline) return "nocontrol";
        if (reached) return "reachable";
        if (timedOut) return "unclear";
        return "blocked";
    }

    public static NetCheckReport runNetCheck() {
        boolean online = false;
        for (String ctrl : CONTROL_URLS) {
            int[] probe = probeUrl(ctrl, 4200);
            if (probe[0] == 1) {
                online = true;
                break;
            }
        }
        List<NetHostResult> results = new ArrayList<>();
        for (String[] h : TRACKER_HOSTS) {
            if (!online) {
                results.add(new NetHostResult(h[0], h[1], "nocontrol", 0));
                continue;
            }
            int[] probe = probeUrl(h[1], 4200);
            String st = classifyNetCheckResult(true, probe[0] == 1, probe[0] == 2);
            results.add(new NetHostResult(h[0], h[1], st, probe[1]));
        }
        return new NetCheckReport(online, results);
    }

    /** Returns {state (1=reachable, 0=blocked/refused/nxdomain, 2=timeout), latencyMs}. */
    private static int[] probeUrl(String urlStr, int timeoutMs) {
        long start = System.currentTimeMillis();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("HEAD");
            conn.setRequestProperty("User-Agent", "GathinTVHome/2.6");
            int code = conn.getResponseCode();
            int ms = (int) (System.currentTimeMillis() - start);
            return new int[]{code > 0 ? 1 : 0, ms};
        } catch (java.net.SocketTimeoutException ste) {
            return new int[]{2, (int) (System.currentTimeMillis() - start)};
        } catch (Throwable t) {
            // UnknownHostException (NXDOMAIN / 0.0.0.0 sinkhole) or ConnectException (refused) => blocked
            return new int[]{0, (int) (System.currentTimeMillis() - start)};
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    // ---- ADB Security Traffic Light (:5555 & ro.adb.secure) --------------------------------------

    public static final class AdbSecurityStatus {
        public final boolean adbEnabled;
        public final boolean tcpPort5555Open;
        public final boolean adbSecure;

        public AdbSecurityStatus(boolean adbEnabled, boolean tcpPort5555Open, boolean adbSecure) {
            this.adbEnabled = adbEnabled;
            this.tcpPort5555Open = tcpPort5555Open;
            this.adbSecure = adbSecure;
        }

        public String level() {
            if (tcpPort5555Open && !adbSecure) return "high_risk";
            if (tcpPort5555Open) return "open";
            if (adbEnabled) return "usb_only";
            return "safe";
        }

        public String describeSpanish() {
            switch (level()) {
                case "high_risk":
                    return "🔴 ADB Wi-Fi (:5555) ABIERTO sin clave (ro.adb.secure=0) · Recomendado cerrar depuración";
                case "open":
                    return "🟡 ADB Wi-Fi (:5555) abierto en LAN (con clave RSA) · Ciérralo cuando termines de actualizar";
                case "usb_only":
                    return "🟢 Depuración USB activa (puerto LAN 5555 cerrado)";
                default:
                    return "🟢 Seguro: Depuración ADB desactivada y puerto 5555 cerrado";
            }
        }
    }

    public static AdbSecurityStatus inspectAdbSecurity(Context ctx) {
        boolean adbEnabled = false;
        try {
            adbEnabled = Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1;
        } catch (Throwable ignored) {
        }
        boolean portOpen = false;
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", 5555), 140);
            portOpen = true;
        } catch (Throwable ignored) {
        }
        boolean adbSecure = !"0".equals(getSystemProperty("ro.adb.secure", "1"));
        return new AdbSecurityStatus(adbEnabled, portOpen, adbSecure);
    }

    public static String getSystemProperty(String key, String fallback) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class, String.class);
            Object val = get.invoke(null, key, fallback);
            return val != null ? val.toString() : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }
}
