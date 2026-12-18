package com.gathin.tvcompanion;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * TV Aura (v2.8.0)
 * Native Android Phone Companion for Aura TV Home v2.8.0 (Xiaomi TV MiTV-MSSP2 & MiTV-MSSP3).
 * Features: Zero-config mDNS/NSD discovery, Tactile D-Pad + Gesture Trackpad, Real Package Audit,
 * Active DNS/Tracker NetCheck, ADB Security status, Remote Look Sheet + Wallpaper Upload,
 * 90s Watchdog Confirm, 1-Tap Backup/Restore, and Dynamic Installed Apps Launcher.
 */
public class PhoneMainActivity extends Activity {

    private static final String PREFS = "tvaura_companion";
    private static final String KEY_HOST = "tv_host";
    private static final String KEY_TOKEN = "tv_aura_token";
    private static final String KEY_BACKUP_SNAPSHOT = "tv_backup_json";
    private static final int PORT = 8765;
    private static final int REQ_PICK_WALLPAPER = 401;
    private static final int REQ_PICK_APK = 402;
    private static final String NSD_TYPE = "_tvaura._tcp.";

    private static final class ThemeItem {
        final String id;
        final String name;
        final String category;
        final String subtitle;
        final boolean hasHdWallpaper;
        boolean active;
        final int bgTop;
        final int bgBottom;
        final int accent;

        ThemeItem(String id, String name, String category, String subtitle,
                  boolean hasHdWallpaper, boolean active, int bgTop, int bgBottom, int accent) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.subtitle = subtitle;
            this.hasHdWallpaper = hasHdWallpaper;
            this.active = active;
            this.bgTop = bgTop;
            this.bgBottom = bgBottom;
            this.accent = accent;
        }
    }

    private static final String[] KNOWN_TV_IPS = {};

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService netPool = Executors.newCachedThreadPool();

    private float dp;
    private String currentHost;
    private volatile String currentToken = "";
    private EditText ipInput;
    private EditText tokenInput;
    private EditText searchInput;
    private TextView statusBadge;
    private TextView tvHeadline;
    private TextView tvSubline;
    private TextView tvDiagnostics;
    private TextView netCheckResultTv;
    private TextView watchdogConfirmBtn;
    private ProgressBar ramProgressBar;
    private LinearLayout quickRow;
    private LinearLayout planContainer;
    private LinearLayout themeCategoryRow;
    private GridLayout themesGrid;
    private GridLayout dynamicAppsGrid;
    private TextView trackpadLabel;
    private final Map<String, String> discoveredTvs = new LinkedHashMap<>();
    private final List<ThemeItem> catalogThemes = new ArrayList<>();
    private String selectedThemeCategory = "all";
    private String activeThemeId = "";
    private NsdManager nsdManager;
    private NsdManager.DiscoveryListener nsdDiscoveryListener;
    private boolean nsdActive = false;
    private boolean appsLoadedForHost = false;
    private boolean themesLoadedForHost = false;

    private final Runnable autoRefreshTick = new Runnable() {
        @Override
        public void run() {
            fetchStatus(false);
            uiHandler.postDelayed(this, 6000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dp = getResources().getDisplayMetrics().density;

        Window w = getWindow();
        if (w != null) {
            w.setStatusBarColor(0xFF0E131F);
            w.setNavigationBarColor(0xFF0E131F);
        }

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        currentHost = prefs.getString(KEY_HOST, "192.168.1.100");
        currentToken = prefs.getString(KEY_TOKEN, "");

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0E131F);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, dp(20), pad, dp(32));
        scroll.addView(root);

        // Top On-Air SMPTE calibration stripe
        LinearLayout smpteBar = new LinearLayout(this);
        smpteBar.setOrientation(LinearLayout.HORIZONTAL);
        int[] smpteColors = {0xFFE5E5E5, 0xFFFFE64D, 0xFF4DE6FF, 0xFF52E677, 0xFFE652D8, 0xFFFF5252, 0xFF4B6BFF};
        for (int col : smpteColors) {
            View seg = new View(this);
            seg.setBackgroundColor(col);
            smpteBar.addView(seg, new LinearLayout.LayoutParams(0, dp(4), 1f));
        }
        LinearLayout.LayoutParams barTopLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        barTopLp.bottomMargin = dp(12);
        root.addView(smpteBar, barTopLp);

        // Top badge & Hero
        statusBadge = new TextView(this);
        statusBadge.setText("● ON AIR · TV AURA (mDNS + WI-FI)");
        statusBadge.setTextColor(0xFFCFFFCF);
        statusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        statusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        statusBadge.setPadding(dp(12), dp(5), dp(12), dp(5));
        statusBadge.setBackground(roundRect(0xFF12241A, 0xFF2E6B52, 99));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.bottomMargin = dp(10);
        root.addView(statusBadge, badgeLp);

        tvHeadline = new TextView(this);
        tvHeadline.setText("TV Aura v3.1.4");
        tvHeadline.setTextColor(0xFFECF0F8);
        tvHeadline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f);
        tvHeadline.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(tvHeadline);

        tvSubline = new TextView(this);
        tvSubline.setText("Mando táctil, Look Sheet, NetCheck de trackers y auditoría real para tus Xiaomi TV.");
        tvSubline.setTextColor(0xFFA4B0C6);
        tvSubline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(4);
        subLp.bottomMargin = dp(16);
        root.addView(tvSubline, subLp);

        // Card 1: Connect & Multi-TV Auto-Scan
        LinearLayout connectCard = createCard(root, "1 · Conectar a tus Xiaomi TV");

        HorizontalScrollView quickScroll = new HorizontalScrollView(this);
        quickScroll.setHorizontalScrollBarEnabled(false);
        quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        rebuildTvChips();
        quickScroll.addView(quickRow);
        connectCard.addView(quickScroll);

        LinearLayout ipRow = new LinearLayout(this);
        ipRow.setOrientation(LinearLayout.HORIZONTAL);
        ipRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ipRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ipRowLp.topMargin = dp(10);

        ipInput = new EditText(this);
        ipInput.setText(currentHost);
        ipInput.setHint("IP del TV (ej. 192.168.1.100)");
        ipInput.setHintTextColor(0xFF6E7B94);
        ipInput.setTextColor(0xFFECF0F8);
        ipInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        ipInput.setSingleLine(true);
        ipInput.setInputType(InputType.TYPE_CLASS_TEXT);
        ipInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        ipInput.setBackground(roundRect(0xFF101726, 0xFF2D3C59, 12));
        LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        editLp.rightMargin = dp(8);
        ipRow.addView(ipInput, editLp);

        TextView connectBtn = createActionButton("Conectar", 0xFF233858, 0xFFA8C7FA, v -> {
            if (tokenInput != null) {
                currentToken = tokenInput.getText().toString().trim();
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_TOKEN, currentToken).apply();
            }
            String entered = ipInput.getText().toString().trim();
            if (!entered.isEmpty()) {
                selectHost(entered);
            }
        });
        ipRow.addView(connectBtn);
        connectCard.addView(ipRow, ipRowLp);

        LinearLayout tokenRow = new LinearLayout(this);
        tokenRow.setOrientation(LinearLayout.HORIZONTAL);
        tokenRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tokRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tokRowLp.topMargin = dp(8);

        tokenInput = new EditText(this);
        tokenInput.setText(currentToken);
        tokenInput.setHint("🔒 Token QR / PIN (opcional)");
        tokenInput.setHintTextColor(0xFF6E7B94);
        tokenInput.setTextColor(0xFFECF0F8);
        tokenInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tokenInput.setSingleLine(true);
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        tokenInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        tokenInput.setBackground(roundRect(0xFF101726, 0xFF2D3C59, 12));
        tokenInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                currentToken = s != null ? s.toString().trim() : "";
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_TOKEN, currentToken).apply();
            }
        });
        tokenRow.addView(tokenInput, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pairBtn = createActionButton("📲 Emparejar", 0xFF1B4D3E, 0xFFCFFFCF, v -> requestOnTvPairing());
        LinearLayout.LayoutParams pairLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pairLp.leftMargin = dp(8);
        tokenRow.addView(pairBtn, pairLp);
        connectCard.addView(tokenRow, tokRowLp);

        ramProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        ramProgressBar.setMax(100);
        ramProgressBar.setProgress(65);
        ramProgressBar.setProgressDrawable(createProgressDrawable(0xFF6DD58C));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        barLp.topMargin = dp(12);
        connectCard.addView(ramProgressBar, barLp);

        tvDiagnostics = new TextView(this);
        tvDiagnostics.setText("Buscando televisores Xiaomi activos en la red Wi-Fi...");
        tvDiagnostics.setTextColor(0xFFD3E3FD);
        tvDiagnostics.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvDiagnostics.setLineSpacing(dp(2), 1.0f);
        LinearLayout.LayoutParams diagLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        diagLp.topMargin = dp(8);
        connectCard.addView(tvDiagnostics, diagLp);

        // Card 2: Tactile D-Pad Remote Control + Gesture Touchpad + Direct TV Actions
        LinearLayout remoteCard = createCard(root, "2 · Mando Táctil, Gestos y Accesos TV");
        GridLayout dpadGrid = new GridLayout(this);
        dpadGrid.setColumnCount(3);
        String[][] keys = {
                {"⬅ Atrás", "BACK"}, {"▲ Arriba", "UP"}, {"🏠 Home", "HOME"},
                {"◀ Izq", "LEFT"}, {"● OK", "OK"}, {"▶ Der", "RIGHT"},
                {"🔉 Vol -", "VOL_DOWN"}, {"▼ Abajo", "DOWN"}, {"🔊 Vol +", "VOL_UP"}
        };
        for (String[] pair : keys) {
            final String code = pair[1];
            boolean isOk = "OK".equals(code);
            boolean repeatable = "LEFT".equals(code) || "RIGHT".equals(code)
                    || "UP".equals(code) || "DOWN".equals(code)
                    || "VOL_UP".equals(code) || "VOL_DOWN".equals(code);
            TextView keyBtn = createActionButton(pair[0],
                    isOk ? 0xFF2B436B : 0xFF202B42,
                    isOk ? 0xFFFFFFFF : 0xFFECF0F8,
                    v -> sendAction("cmd=key&code=" + code, false));
            if (isOk) {
                keyBtn.setOnLongClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    sendAction("cmd=key&code=LONG_OK", false);
                    Toast.makeText(this, "☰ Menú contextual abierto en TV", Toast.LENGTH_SHORT).show();
                    return true;
                });
            } else if (repeatable) {
                attachHoldRepeat(keyBtn, code);
            }
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(4), dp(4), dp(4), dp(4));
            dpadGrid.addView(keyBtn, glp);
        }
        remoteCard.addView(dpadGrid);

        // Gesture Trackpad Surface
        trackpadLabel = new TextView(this);
        trackpadLabel.setText("👆 Panel Táctil de Gestos\nDesliza ◀ ▶ ▲ ▼ para moverte · Toca = OK · Mantén = Menú");
        trackpadLabel.setTextColor(0xFFA8C7FA);
        trackpadLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        trackpadLabel.setGravity(Gravity.CENTER);
        trackpadLabel.setPadding(dp(12), dp(18), dp(12), dp(18));
        trackpadLabel.setBackground(roundRect(0xFF111A2B, 0xFF354A70, 16));
        LinearLayout.LayoutParams padLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(96));
        padLp.topMargin = dp(10);
        padLp.bottomMargin = dp(8);
        attachGestureTrackpad(trackpadLabel);
        remoteCard.addView(trackpadLabel, padLp);

        // Quick TV Launcher Bar Buttons
        GridLayout quickTvGrid = new GridLayout(this);
        quickTvGrid.setColumnCount(3);
        String[][] tvQuickActions = {
                {"☰ Menú App", "cmd=key&code=MENU"},
                {"✨ Centro TV", "cmd=drawer"},
                {"🗂️ Recientes", "cmd=recents"},
                {"🎬 Seguir", "cmd=continue"},
                {"🌑 Solo Audio", "cmd=blackout"},
                {"⊞ Cajón Apps", "cmd=library"},
                {"🔌 HDMI / TV", "cmd=inputs"},
                {"⏱️ Sleep TV", "cmd=sleep_cycle"},
                {"🔇 Silenciar", "cmd=key&code=MUTE"}
        };
        for (String[] qa : tvQuickActions) {
            final String q = qa[1];
            boolean refresh = q.contains("sleep_cycle");
            TextView qBtn = createActionButton(qa[0], 0xFF1A253A, 0xFFD3E3FD,
                    v -> sendAction(q, refresh));
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(4), dp(4), dp(4), dp(4));
            quickTvGrid.addView(qBtn, glp);
        }
        remoteCard.addView(quickTvGrid);

        // Card 3: Billboard Controller & YouTube/TV Search
        LinearLayout billboardCard = createCard(root, "3 · Cartelera TV y Buscador Rápido");
        GridLayout filterGrid = new GridLayout(this);
        filterGrid.setColumnCount(2);
        String[][] filters = {
                {"🎬 Explorar Todo", "explore"},
                {"🍿 Películas", "movies"},
                {"📺 Series Top", "shows"},
                {"🔴 Deportes / Directo", "live"}
        };
        for (String[] f : filters) {
            final String fVal = f[1];
            TextView fBtn = createActionButton(f[0], 0xFF202B42, 0xFFECF0F8,
                    v -> sendAction("cmd=filter&value=" + fVal, false));
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(4), dp(4), dp(4), dp(4));
            filterGrid.addView(fBtn, glp);
        }
        billboardCard.addView(filterGrid);

        TextView rotateBtn = createActionButton("↻ Cambiar Recomendaciones de la Cartelera",
                0xFF233858, 0xFFA8C7FA, v -> sendAction("cmd=filter&value=rotate", false));
        LinearLayout.LayoutParams rotLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rotLp.topMargin = dp(8);
        billboardCard.addView(rotateBtn, rotLp);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams sRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sRowLp.topMargin = dp(10);

        searchInput = new EditText(this);
        searchInput.setHint("Buscar en YouTube TV...");
        searchInput.setHintTextColor(0xFF6E7B94);
        searchInput.setTextColor(0xFFECF0F8);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        searchInput.setSingleLine(true);
        searchInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        searchInput.setBackground(roundRect(0xFF101726, 0xFF2D3C59, 12));
        LinearLayout.LayoutParams sEditLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sEditLp.rightMargin = dp(8);
        searchRow.addView(searchInput, sEditLp);

        TextView searchBtn = createActionButton("🔎 Buscar", 0xFF233858, 0xFFA8C7FA, v -> {
            String q = searchInput.getText().toString().trim();
            if (!q.isEmpty()) {
                try {
                    sendAction("cmd=search&query=" + URLEncoder.encode(q, "UTF-8"), false);
                    Toast.makeText(this, "Buscando en la TV: " + q, Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) {}
            }
        });
        searchRow.addView(searchBtn);
        billboardCard.addView(searchRow, sRowLp);

        // Card 4: Real Package Audit + Active NetCheck + Backup/Restore
        LinearLayout planCard = createCard(root, "4 · Auditoría Real, NetCheck DNS y Copias");
        planContainer = new LinearLayout(this);
        planContainer.setOrientation(LinearLayout.VERTICAL);
        planCard.addView(planContainer);
        populateDefaultPlan();

        TextView cleanBtn = createActionButton("✨ Liberar RAM y Optimizar TV",
                0xFF1B4D3E, 0xFF85F5A8, v -> sendAction("cmd=boost", true));
        LinearLayout.LayoutParams cleanLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cleanLp.topMargin = dp(10);
        planCard.addView(cleanBtn, cleanLp);

        netCheckResultTv = new TextView(this);
        netCheckResultTv.setText("🛡️ NetCheck: Comprueba en vivo si el DNS de tu TV bloquea trackers (Alphonso, Xiaomi, Google Ads).");
        netCheckResultTv.setTextColor(0xFFA4B0C6);
        netCheckResultTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        LinearLayout.LayoutParams ncTvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ncTvLp.topMargin = dp(10);
        planCard.addView(netCheckResultTv, ncTvLp);

        GridLayout privacyToolsGrid = new GridLayout(this);
        privacyToolsGrid.setColumnCount(2);
        TextView btnNetCheck = createActionButton("🛡️ Ejecutar NetCheck", 0xFF233858, 0xFFA8C7FA, v -> runTvNetCheck());
        TextView btnBackup = createActionButton("💾 Guardar Copia JSON", 0xFF33260F, 0xFFFFDC96, v -> exportTvBackup());
        TextView btnRestore = createActionButton("♻️ Restaurar Copia", 0xFF202B42, 0xFFD3E3FD, v -> restoreTvBackup());
        TextView btnDiag = createActionButton("📋 Compartir Diagnóstico", 0xFF202B42, 0xFFD3E3FD, v -> shareSanitizedDiagnostics());
        TextView[] pBtns = {btnNetCheck, btnBackup, btnRestore, btnDiag};
        for (TextView b : pBtns) {
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(4), dp(6), dp(4), dp(2));
            privacyToolsGrid.addView(b, glp);
        }
        planCard.addView(privacyToolsGrid);

        // Card 5: Remote Look Sheet (Columns, Glass, Dock, Festivals, Wallpaper Upload + 90s Watchdog)
        LinearLayout lookCard = createCard(root, "5 · Look Sheet Remoto, Foto de Fondo y Temas M3");

        watchdogConfirmBtn = createActionButton("⏱️ Prueba 90s activa · PULSA PARA CONFIRMAR CAMBIOS",
                0xFF33260F, 0xFFFFDC96, v -> confirmLookSheetChanges());
        watchdogConfirmBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams wdLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wdLp.bottomMargin = dp(8);
        lookCard.addView(watchdogConfirmBtn, wdLp);

        HorizontalScrollView colScroll = new HorizontalScrollView(this);
        colScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout colRow = new LinearLayout(this);
        colRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int c = 4; c <= 8; c++) {
            final int cols = c;
            colRow.addView(createChipButton("⊞ " + cols + " cols", false,
                    v -> sendConfigUpdate("columns=" + cols + "&trial=1")));
        }
        colRow.addView(createChipButton("✨ Cristal", false, v -> sendConfigUpdate("glass_style=glass&trial=1")));
        colRow.addView(createChipButton("▫️ Rim", false, v -> sendConfigUpdate("glass_style=rim&trial=1")));
        colRow.addView(createChipButton("💫 Halo", false, v -> sendConfigUpdate("glass_style=halo&trial=1")));
        colRow.addView(createChipButton("🍎 1 Fila", false, v -> sendConfigUpdate("single_row=true&dock_glass=true&trial=1")));
        colRow.addView(createChipButton("🎃 Halloween", false, v -> sendConfigUpdate("festival=halloween&trial=1")));
        colRow.addView(createChipButton("🪔 Diwali", false, v -> sendConfigUpdate("festival=diwali&trial=1")));
        colRow.addView(createChipButton("✨ Sin festival", false, v -> sendConfigUpdate("festival=&trial=0")));
        colScroll.addView(colRow);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        csLp.bottomMargin = dp(10);
        lookCard.addView(colScroll, csLp);

        TextView btnUploadWp = createActionButton("🖼️ Subir Foto del Móvil como Fondo de Pantalla en la TV",
                0xFF273A62, 0xFFFFFFFF, v -> openWallpaperPicker());
        LinearLayout.LayoutParams wpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wpLp.bottomMargin = dp(8);
        lookCard.addView(btnUploadWp, wpLp);

        TextView btnSideloadApk = createActionButton("📦 Instalar App (.APK) del Móvil en la TV (Sideload)",
                0xFF1F3B4D, 0xFFCFFFCF, v -> openApkPicker());
        lookCard.addView(btnSideloadApk, wpLp);

        HorizontalScrollView layoutScroll = new HorizontalScrollView(this);
        layoutScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout layoutRow = new LinearLayout(this);
        layoutRow.setOrientation(LinearLayout.HORIZONTAL);
        layoutRow.addView(createChipButton("🎬 Hero", false, v -> sendAction("cmd=set_layout&id=hero", true)));
        layoutRow.addView(createChipButton("🎠 Carousel", false, v -> sendAction("cmd=set_layout&id=carousel", true)));
        layoutRow.addView(createChipButton("🍱 Bento Grid", false, v -> sendAction("cmd=set_layout&id=bento", true)));
        layoutRow.addView(createChipButton("🏛️ Zen Bauhaus", false, v -> sendAction("cmd=set_layout&id=bauhaus", true)));
        layoutRow.addView(createChipButton("🪄 Auto-Carpetas", false, v -> triggerSmartFolders()));
        layoutRow.addView(createChipButton("🔒 PIN & Tiempo", false, v -> sendAction("cmd=auralock_dialog", false)));
        layoutRow.addView(createChipButton("🧹 Debloat TV", false, v -> sendAction("cmd=debloat_dialog", false)));
        layoutScroll.addView(layoutRow);
        lookCard.addView(layoutScroll, wpLp);

        GridLayout galleryActionsGrid = new GridLayout(this);
        galleryActionsGrid.setColumnCount(2);
        TextView btnOpenGalleryTv = createActionButton("🎨 Galería en TV",
                0xFF1B4D3E, 0xFFCFFFCF, v -> sendAction("cmd=theme_gallery", false));
        TextView btnRandomTheme = createActionButton("🎲 Sorpréndeme",
                0xFF3A2810, 0xFFFFDC96, v -> applyRandomTheme());
        TextView[] gBtns = {btnOpenGalleryTv, btnRandomTheme};
        for (TextView gb : gBtns) {
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(4), 0, dp(4), dp(8));
            galleryActionsGrid.addView(gb, glp);
        }
        lookCard.addView(galleryActionsGrid);

        LinearLayout ghPatRow = new LinearLayout(this);
        ghPatRow.setOrientation(LinearLayout.HORIZONTAL);
        ghPatRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText ghPatInput = new EditText(this);
        ghPatInput.setHint("🔐 Token GitHub OTA (Repo Privado)");
        ghPatInput.setHintTextColor(0xFF6E7B94);
        ghPatInput.setTextColor(0xFFECF0F8);
        ghPatInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        ghPatInput.setSingleLine(true);
        ghPatInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ghPatInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        ghPatInput.setBackground(roundRect(0xFF101726, 0xFF2D3C59, 12));
        LinearLayout.LayoutParams ghInpLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ghInpLp.rightMargin = dp(8);
        ghPatRow.addView(ghPatInput, ghInpLp);
        TextView btnSavePat = createActionButton("🔑 Guardar OTA", 0xFF233858, 0xFFA8C7FA, v -> {
            String pat = ghPatInput.getText() != null ? ghPatInput.getText().toString().trim() : "";
            try {
                if (pat.isEmpty()) {
                    sendAction("cmd=clear_github_pat", true);
                } else {
                    sendAction("cmd=set_github_pat&pat=" + URLEncoder.encode(pat, "UTF-8"), true);
                    ghPatInput.setText("");
                }
            } catch (Throwable ignored) {}
        });
        ghPatRow.addView(btnSavePat);
        lookCard.addView(ghPatRow, wpLp);

        TextView btnCheckOta = createActionButton("🔄 Buscar Actualización del Launcher en GitHub (OTA)",
                0xFF33260F, 0xFFFFDC96, v -> sendAction("cmd=check_update", true));
        LinearLayout.LayoutParams otaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        otaLp.bottomMargin = dp(8);
        lookCard.addView(btnCheckOta, otaLp);

        GridLayout lookGrid = new GridLayout(this);
        lookGrid.setColumnCount(2);
        Object[][] lookActions = {
                {"🌙 Filtro Noche (0-65%)", "cmd=night_cycle"},
                {"🎧 Audio Bluetooth", "cmd=bluetooth"},
                {"🕒 Galería Salvapantallas", "cmd=screensaver"},
                {"👤 Cambiar Perfil TV", "cmd=profile_cycle"},
                {"🛡️ Alternar AdGuard DNS", "cmd=adguard_toggle"},
                {"🔍 Inspector Hardware TV", "cmd=inspector"}
        };
        for (Object[] item : lookActions) {
            final String query = (String) item[1];
            TextView btn = createActionButton((String) item[0], 0xFF202B42, 0xFFD3E3FD,
                    v -> sendAction(query, true));
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(4), dp(4), dp(4), dp(4));
            lookGrid.addView(btn, glp);
        }
        lookCard.addView(lookGrid);

        // Categorized 36-Theme Picker (with fallback to 4 basic M3 presets)
        TextView themeSectionLbl = new TextView(this);
        themeSectionLbl.setText("🎨 Selector de Temas (M3 · HD · Festivos)");
        themeSectionLbl.setTextColor(0xFFA8C7FA);
        themeSectionLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        themeSectionLbl.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tslLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tslLp.topMargin = dp(12);
        tslLp.bottomMargin = dp(6);
        lookCard.addView(themeSectionLbl, tslLp);

        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        themeCategoryRow = new LinearLayout(this);
        themeCategoryRow.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(themeCategoryRow);
        LinearLayout.LayoutParams catLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        catLp.bottomMargin = dp(8);
        lookCard.addView(catScroll, catLp);

        themesGrid = new GridLayout(this);
        themesGrid.setColumnCount(2);
        lookCard.addView(themesGrid);
        rebuildThemeCategoryPills();
        renderThemePicker();

        // Card 6: Dynamic Installed TV Apps Launcher (Tap = Open · Long-Press = Assign to Mi Button 1x)
        LinearLayout appsCard = createCard(root, "6 · Apps Instaladas (Tocar = Abrir · Mantener = Botón Mi)");
        dynamicAppsGrid = new GridLayout(this);
        dynamicAppsGrid.setColumnCount(2);
        populateDefaultStreamingApps();
        appsCard.addView(dynamicAppsGrid);

        setContentView(scroll);
        startNsdDiscovery();
        scanNetworkForTvs(false);
    }

    private void populateDefaultStreamingApps() {
        if (dynamicAppsGrid == null) return;
        dynamicAppsGrid.removeAllViews();
        String[][] streamingApps = {
                {"▶ Movistar Plus+", "es.plus.yomvi"},
                {"▶ Netflix", "com.netflix.ninja"},
                {"▶ Max (HBO)", "com.wbd.stream"},
                {"▶ Prime Video", "com.amazon.amazonvideo.livingroom"},
                {"▶ SkyShowtime", "com.skyshowtime.skyshowtime.google"},
                {"▶ Disney+", "com.disney.disneyplus"},
                {"▶ DAZN", "com.dazn"},
                {"▶ RTVE Play", "com.rtve.androidtv"},
                {"▶ YouTube", "com.google.android.youtube.tv"},
                {"▶ TDTChannels", "la.marcet.tdtchannels"},
                {"▶ Pluto TV", "tv.pluto.android"},
                {"▶ Stremio", "com.stremio.one"}
        };
        for (String[] app : streamingApps) {
            addDynamicAppButton(app[0], app[1]);
        }
    }

    private void addDynamicAppButton(final String label, final String pkg) {
        TextView btn = createActionButton(label, 0xFF1D293E, 0xFFECF0F8, v -> {
            try {
                sendAction("cmd=launch&pkg=" + URLEncoder.encode(pkg, "UTF-8"), false);
            } catch (Throwable ignored) {}
        });
        btn.setOnLongClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            try {
                sendAction("cmd=set_mi_key&taps=1&target=" + URLEncoder.encode(pkg, "UTF-8"), true);
            } catch (Throwable ignored) {}
            return true;
        });
        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = 0;
        glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        glp.setMargins(dp(4), dp(4), dp(4), dp(4));
        dynamicAppsGrid.addView(btn, glp);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopNsdDiscovery();
    }

    private void startNsdDiscovery() {
        if (nsdActive) return;
        try {
            nsdManager = (NsdManager) getSystemService(Context.NSD_SERVICE);
            if (nsdManager == null) return;
            nsdDiscoveryListener = new NsdManager.DiscoveryListener() {
                @Override public void onStartDiscoveryFailed(String t, int err) { nsdActive = false; }
                @Override public void onStopDiscoveryFailed(String t, int err) { nsdActive = false; }
                @Override public void onDiscoveryStarted(String t) { nsdActive = true; }
                @Override public void onDiscoveryStopped(String t) { nsdActive = false; }
                @Override public void onServiceLost(NsdServiceInfo info) {}
                @Override
                public void onServiceFound(NsdServiceInfo serviceInfo) {
                    try {
                        nsdManager.resolveService(serviceInfo, new NsdManager.ResolveListener() {
                            @Override public void onResolveFailed(NsdServiceInfo s, int err) {}
                            @Override
                            public void onServiceResolved(NsdServiceInfo s) {
                                InetAddress host = s.getHost();
                                if (host != null && host.getHostAddress() != null) {
                                    final String ip = host.getHostAddress();
                                    final String name = s.getServiceName() != null ? s.getServiceName().replace("TVAura-", "") : "Xiaomi TV";
                                    uiHandler.post(() -> {
                                        String shortIp = ip.contains(".") ? ip.substring(ip.lastIndexOf('.')) : ip;
                                        discoveredTvs.put(ip, name + " (" + shortIp + ")");
                                        rebuildTvChips();
                                    });
                                }
                            }
                        });
                    } catch (Throwable ignored) {}
                }
            };
            nsdManager.discoverServices(NSD_TYPE, NsdManager.PROTOCOL_DNS_SD, nsdDiscoveryListener);
        } catch (Throwable ignored) {
        }
    }

    private void stopNsdDiscovery() {
        if (nsdManager != null && nsdDiscoveryListener != null && nsdActive) {
            try { nsdManager.stopServiceDiscovery(nsdDiscoveryListener); } catch (Throwable ignored) {}
            nsdActive = false;
        }
    }

    private void openWallpaperPicker() {
        try {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("image/*");
            startActivityForResult(pick, REQ_PICK_WALLPAPER);
        } catch (Throwable t) {
            Toast.makeText(this, "No se pudo abrir el selector de fotos", Toast.LENGTH_SHORT).show();
        }
    }

    private void openApkPicker() {
        try {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("application/vnd.android.package-archive");
            startActivityForResult(pick, REQ_PICK_APK);
        } catch (Throwable t) {
            Toast.makeText(this, "No se pudo abrir el selector de archivos APK", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        if (requestCode == REQ_PICK_WALLPAPER) {
            uploadWallpaperUri(data.getData());
        } else if (requestCode == REQ_PICK_APK) {
            uploadApkUri(data.getData());
        }
    }

    private void requestOnTvPairing() {
        Toast.makeText(this, "📺 Mira tu TV y pulsa '✅ Permitir Acceso' con el mando...", Toast.LENGTH_LONG).show();
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                String dev = URLEncoder.encode(android.os.Build.MODEL != null ? android.os.Build.MODEL : "Android", "UTF-8");
                URL url = new URL("http://" + host + ":" + PORT + "/api/pair?device=" + dev);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(3000);
                conn.setReadTimeout(32000);
                conn.setRequestMethod("POST");
                if (conn.getResponseCode() == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String l; while ((l = br.readLine()) != null) sb.append(l);
                    }
                    JSONObject j = new JSONObject(sb.toString());
                    final boolean ok = j.optBoolean("ok", false);
                    final String tok = j.optString("token", "");
                    final String msg = j.optString("msg", "");
                    uiHandler.post(() -> {
                        if (ok && !tok.isEmpty()) {
                            currentToken = tok;
                            if (tokenInput != null) tokenInput.setText(tok);
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_TOKEN, tok).apply();
                            fetchStatus(false);
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Throwable t) {
                uiHandler.post(() -> Toast.makeText(this, "Error al emparejar con " + host, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void triggerSmartFolders() {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/folders?op=auto");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) { showTokenRequiredToast(); return; }
                uiHandler.post(() -> {
                    Toast.makeText(this, "🪄 Carpetas inteligentes actualizadas en la TV", Toast.LENGTH_SHORT).show();
                    fetchStatus(false);
                });
            } catch (Throwable ignored) {}
        });
    }

    private void uploadApkUri(final Uri uri) {
        Toast.makeText(this, "📦 Enviando APK en streaming a la TV...", Toast.LENGTH_LONG).show();
        final String host = currentHost;
        netPool.execute(() -> {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) return;
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) != -1 && bos.size() < 75_000_000) bos.write(buf, 0, n);
                byte[] bytes = bos.toByteArray();
                URL url = new URL("http://" + host + ":" + PORT + "/api/install-apk");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(35000);
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                attachAuthHeader(conn);
                conn.setRequestProperty("Content-Type", "application/vnd.android.package-archive");
                conn.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream os = conn.getOutputStream()) { os.write(bytes); }
                int code = conn.getResponseCode();
                if (code == 403) { showTokenRequiredToast(); return; }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String l; while ((l = br.readLine()) != null) sb.append(l);
                }
                final String msg = new JSONObject(sb.toString()).optString("msg", "APK enviado");
                uiHandler.post(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show());
            } catch (Throwable t) {
                uiHandler.post(() -> Toast.makeText(this, "Error enviando APK: " + t.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void attachAuthHeader(HttpURLConnection conn) {
        String tok = currentToken;
        if (tok != null) {
            tok = tok.trim();
            if (!tok.isEmpty()) {
                conn.setRequestProperty("X-Aura-Token", tok);
            }
        }
    }

    private void showTokenRequiredToast() {
        uiHandler.post(() -> Toast.makeText(this,
                "🔒 Token QR requerido o incorrecto (revisa la TV)",
                Toast.LENGTH_LONG).show());
    }

    private static int parseColorSafe(String hex, int fallback) {
        if (hex == null || hex.trim().isEmpty()) return fallback;
        try {
            return Color.parseColor(hex.trim());
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private void rebuildThemeCategoryPills() {
        if (themeCategoryRow == null) return;
        themeCategoryRow.removeAllViews();
        String[][] cats = {
                {"all", "Todos"},
                {"m3", "M3"},
                {"cleanyourtv", "HD"},
                {"festival", "Festivos"}
        };
        for (String[] c : cats) {
            final String key = c[0];
            boolean sel = key.equals(selectedThemeCategory);
            themeCategoryRow.addView(createChipButton(c[1], sel, v -> {
                selectedThemeCategory = key;
                rebuildThemeCategoryPills();
                renderThemePicker();
            }));
        }
    }

    private void renderThemePicker() {
        if (themesGrid == null) return;
        themesGrid.removeAllViews();

        if (catalogThemes.isEmpty()) {
            // Graceful fallback to the 4 basic M3 presets until /api/themes loads
            Object[][] fallbackPresets = {
                    {"m3_solar", "☀️ Ciclo Solar", "preset%3Asolar", 0xFF15588D, 0xFF0C131B, 0xFF9ECAFF},
                    {"m3_indigo", "💜 Lavanda M3", "preset%3Aindigo", 0xFF3E2970, 0xFF121017, 0xFFD0BCFF},
                    {"m3_aurora", "💚 Aurora Esmeralda", "preset%3Aaurora", 0xFF126E62, 0xFF0C1513, 0xFF80D5C8},
                    {"m3_amoled", "🖤 Negro Puro OLED", "preset%3Aamoled", 0xFF14141A, 0xFF000000, 0xFFD0BCFF}
            };
            for (Object[] fp : fallbackPresets) {
                final String id = (String) fp[0];
                final String label = (String) fp[1];
                final String presetEnc = (String) fp[2];
                int top = (Integer) fp[3];
                int bot = (Integer) fp[4];
                int acc = (Integer) fp[5];
                boolean isAct = id.equals(activeThemeId);
                addThemeChipView(label, false, isAct, top, bot, acc,
                        v -> sendAction("cmd=theme&value=" + presetEnc, true));
            }
            return;
        }

        int shown = 0;
        for (ThemeItem t : catalogThemes) {
            if (!"all".equals(selectedThemeCategory) && !selectedThemeCategory.equals(t.category)) {
                continue;
            }
            final String themeId = t.id;
            boolean isAct = !activeThemeId.isEmpty() ? themeId.equals(activeThemeId) : t.active;
            addThemeChipView(t.name, t.hasHdWallpaper, isAct, t.bgTop, t.bgBottom, t.accent,
                    v -> applyThemeById(themeId));
            shown++;
        }
        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText("Sin temas en esta categoría");
            empty.setTextColor(0xFFA4B0C6);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            empty.setPadding(dp(6), dp(8), dp(6), dp(8));
            themesGrid.addView(empty);
        }
    }

    private void addThemeChipView(String name, boolean hasHd, boolean active,
                                  int bgTop, int bgBottom, int accent,
                                  View.OnClickListener listener) {
        TextView chip = new TextView(this);
        String prefix = active ? "✓ " : "";
        String suffix = hasHd ? " · HD" : "";
        chip.setText(prefix + name + suffix);
        chip.setTextColor(active ? 0xFFCFFFCF : 0xFFECF0F8);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setSingleLine(true);
        chip.setEllipsize(TextUtils.TruncateAt.END);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(dp(10), dp(11), dp(10), dp(11));

        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{bgTop, bgBottom});
        gd.setCornerRadius(dp(12));
        gd.setStroke(dp(active ? 2 : 1), active ? 0xFF4BE08A : Color.argb(140,
                Color.red(accent), Color.green(accent), Color.blue(accent)));
        chip.setBackground(gd);

        chip.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            listener.onClick(v);
        });

        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = 0;
        glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        glp.setMargins(dp(4), dp(4), dp(4), dp(4));
        themesGrid.addView(chip, glp);
    }

    private void applyThemeById(final String themeId) {
        activeThemeId = themeId;
        renderThemePicker();
        try {
            sendAction("cmd=apply_theme&id=" + URLEncoder.encode(themeId, "UTF-8"), true);
        } catch (Throwable ignored) {}
        uiHandler.postDelayed(() -> {
            fetchStatus(false);
            fetchThemes();
        }, 400L);
    }

    private void applyRandomTheme() {
        sendAction("cmd=random_theme", true);
        uiHandler.postDelayed(() -> {
            fetchStatus(false);
            fetchThemes();
        }, 450L);
    }

    private void fetchThemes() {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/themes");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(1800);
                conn.setReadTimeout(2500);
                conn.setRequestMethod("GET");
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String l;
                        while ((l = br.readLine()) != null) sb.append(l);
                    }
                    JSONArray arr = new JSONObject(sb.toString()).optJSONArray("themes");
                    if (arr != null && arr.length() > 0) {
                        final List<ThemeItem> parsed = new ArrayList<>();
                        String foundActive = "";
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o == null) continue;
                            boolean act = o.optBoolean("active", false);
                            String id = o.optString("id", "");
                            if (act && !id.isEmpty()) foundActive = id;
                            parsed.add(new ThemeItem(
                                    id,
                                    o.optString("name", id),
                                    o.optString("category", "cleanyourtv"),
                                    o.optString("subtitle", ""),
                                    o.optBoolean("hasHdWallpaper", false),
                                    act,
                                    parseColorSafe(o.optString("bgTop", ""), 0xFF23253A),
                                    parseColorSafe(o.optString("bgBottom", ""), 0xFF0E0F14),
                                    parseColorSafe(o.optString("accent", ""), 0xFFD0BCFF)
                            ));
                        }
                        final String resolvedActive = foundActive;
                        uiHandler.post(() -> {
                            catalogThemes.clear();
                            catalogThemes.addAll(parsed);
                            if (!resolvedActive.isEmpty()) activeThemeId = resolvedActive;
                            themesLoadedForHost = true;
                            renderThemePicker();
                        });
                    }
                }
            } catch (Throwable ignored) {}
        });
    }

    private void uploadWallpaperUri(final Uri uri) {
        Toast.makeText(this, "⏳ Enviando imagen a la TV...", Toast.LENGTH_SHORT).show();
        final String host = currentHost;
        netPool.execute(() -> {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) return;
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) != -1 && bos.size() < 3_800_000) bos.write(buf, 0, n);
                byte[] bytes = bos.toByteArray();

                URL url = new URL("http://" + host + ":" + PORT + "/api/wallpaper");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(3000);
                conn.setReadTimeout(6000);
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                attachAuthHeader(conn);
                conn.setRequestProperty("Content-Type", "application/octet-stream");
                conn.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                uiHandler.post(() -> {
                    Toast.makeText(this,
                            code == 200 ? "🖼️ Fondo personalizado aplicado en la TV" : "Error al subir fondo (" + code + ")",
                            Toast.LENGTH_LONG).show();
                    if (code == 200) {
                        fetchStatus(false);
                        fetchThemes();
                    }
                });
            } catch (Throwable t) {
                uiHandler.post(() -> Toast.makeText(this, "Error subiendo imagen: " + t.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void sendConfigUpdate(final String query) {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/config?" + query);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(2000);
                conn.setReadTimeout(3000);
                conn.setRequestMethod("POST");
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String l; while ((l = br.readLine()) != null) sb.append(l);
                    }
                    final JSONObject res = new JSONObject(sb.toString());
                    uiHandler.post(() -> {
                        Toast.makeText(this, res.optString("msg", "Aplicado"), Toast.LENGTH_SHORT).show();
                        if (watchdogConfirmBtn != null && query.contains("trial=1")) {
                            watchdogConfirmBtn.setVisibility(View.VISIBLE);
                        }
                        fetchStatus(false);
                    });
                }
            } catch (Throwable ignored) {}
        });
    }

    private void confirmLookSheetChanges() {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/confirm");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                uiHandler.post(() -> {
                    if (watchdogConfirmBtn != null) watchdogConfirmBtn.setVisibility(View.GONE);
                    Toast.makeText(this, "✓ Cambios Look Sheet confirmados", Toast.LENGTH_SHORT).show();
                });
            } catch (Throwable ignored) {}
        });
    }

    private void runTvNetCheck() {
        if (netCheckResultTv != null) netCheckResultTv.setText("⏳ Ejecutando NetCheck en la TV (control + trackers)...");
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/netcheck");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(2500);
                conn.setReadTimeout(12000);
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String l; while ((l = br.readLine()) != null) sb.append(l);
                    }
                    JSONObject j = new JSONObject(sb.toString());
                    StringBuilder out = new StringBuilder(j.optString("summary", "")).append("\n");
                    JSONArray arr = j.optJSONArray("hosts");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject h = arr.optJSONObject(i);
                            if (h == null) continue;
                            String st = h.optString("status", "");
                            String icon = "blocked".equals(st) ? "✅" : ("reachable".equals(st) ? "⚠️" : "⏳");
                            out.append(icon).append(" ").append(h.optString("name", "")).append(" (").append(st).append(")  ");
                        }
                    }
                    final String text = out.toString().trim();
                    uiHandler.post(() -> {
                        if (netCheckResultTv != null) netCheckResultTv.setText(text);
                    });
                }
            } catch (Throwable t) {
                uiHandler.post(() -> {
                    if (netCheckResultTv != null) netCheckResultTv.setText("⚠️ No se pudo ejecutar NetCheck en " + host);
                });
            }
        });
    }

    private void exportTvBackup() {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/backup");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(2000);
                conn.setReadTimeout(3000);
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String l; while ((l = br.readLine()) != null) sb.append(l);
                    }
                    final String json = sb.toString();
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_BACKUP_SNAPSHOT, json).apply();
                    uiHandler.post(() -> {
                        Toast.makeText(this, "💾 Copia guardada en TV Aura y lista para compartir", Toast.LENGTH_SHORT).show();
                        Intent share = new Intent(Intent.ACTION_SEND);
                        share.setType("text/plain");
                        share.putExtra(Intent.EXTRA_SUBJECT, "TV Aura Backup JSON");
                        share.putExtra(Intent.EXTRA_TEXT, json);
                        startActivity(Intent.createChooser(share, "Guardar copia de TV Aura"));
                    });
                }
            } catch (Throwable ignored) {}
        });
    }

    private void restoreTvBackup() {
        final String saved = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_BACKUP_SNAPSHOT, "");
        if (saved == null || saved.isEmpty()) {
            Toast.makeText(this, "Primero pulsa 'Guardar Copia JSON' para crear un punto de restauración", Toast.LENGTH_LONG).show();
            return;
        }
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                byte[] bytes = saved.getBytes(StandardCharsets.UTF_8);
                URL url = new URL("http://" + host + ":" + PORT + "/api/restore");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                attachAuthHeader(conn);
                conn.setRequestProperty("Content-Type", "application/json");
                try (OutputStream os = conn.getOutputStream()) { os.write(bytes); }
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                uiHandler.post(() -> {
                    Toast.makeText(this, code == 200 ? "♻️ Copia restaurada en la TV" : "Error al restaurar", Toast.LENGTH_LONG).show();
                    fetchStatus(false);
                });
            } catch (Throwable ignored) {}
        });
    }

    private void shareSanitizedDiagnostics() {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/diagnostics");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String l; while ((l = br.readLine()) != null) sb.append(l);
                    }
                    final String diagJson = sb.toString();
                    uiHandler.post(() -> {
                        Intent share = new Intent(Intent.ACTION_SEND);
                        share.setType("text/plain");
                        share.putExtra(Intent.EXTRA_SUBJECT, "Diagnóstico sanitizado TV Aura");
                        share.putExtra(Intent.EXTRA_TEXT, diagJson);
                        startActivity(Intent.createChooser(share, "Compartir diagnóstico (sin IPs ni claves)"));
                    });
                }
            } catch (Throwable ignored) {}
        });
    }

    private void fetchDynamicApps() {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/apps");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(1800);
                conn.setReadTimeout(2500);
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String l; while ((l = br.readLine()) != null) sb.append(l);
                    }
                    JSONArray arr = new JSONObject(sb.toString()).optJSONArray("apps");
                    if (arr != null && arr.length() > 0) {
                        uiHandler.post(() -> {
                            dynamicAppsGrid.removeAllViews();
                            int max = Math.min(18, arr.length());
                            for (int i = 0; i < max; i++) {
                                JSONObject a = arr.optJSONObject(i);
                                if (a != null) {
                                    addDynamicAppButton("▶ " + a.optString("label", "App"), a.optString("pkg", ""));
                                }
                            }
                            appsLoadedForHost = true;
                        });
                    }
                }
            } catch (Throwable ignored) {}
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        uiHandler.removeCallbacks(autoRefreshTick);
        uiHandler.post(autoRefreshTick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        uiHandler.removeCallbacks(autoRefreshTick);
    }

    private void rebuildTvChips() {
        if (quickRow == null) return;
        quickRow.removeAllViews();
        if (discoveredTvs.isEmpty()) {
            quickRow.addView(createChipButton("📡 Buscar TVs en Wi-Fi",
                    false, v -> scanNetworkForTvs(true)));
        } else {
            for (Map.Entry<String, String> entry : discoveredTvs.entrySet()) {
                final String ip = entry.getKey();
                final String label = entry.getValue();
                quickRow.addView(createChipButton("🟢 " + label,
                        ip.equals(currentHost), v -> selectHost(ip)));
            }
        }
        quickRow.addView(createChipButton("🔍 Escanear Wi-Fi", false, v -> scanNetworkForTvs(true)));
    }

    @SuppressLint("ClickableViewAccessibility")
    private void attachHoldRepeat(TextView btn, final String keyCode) {
        final Runnable repeatTask = new Runnable() {
            @Override
            public void run() {
                btn.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                sendAction("cmd=key&code=" + keyCode, false);
                uiHandler.postDelayed(this, 165L);
            }
        };
        btn.setOnTouchListener((v, ev) -> {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                uiHandler.removeCallbacks(repeatTask);
                uiHandler.postDelayed(repeatTask, 380L);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                uiHandler.removeCallbacks(repeatTask);
            }
            return false;
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    private void attachGestureTrackpad(final TextView pad) {
        final float[] startXY = new float[2];
        final long[] downTime = new long[1];
        final boolean[] longFired = new boolean[1];
        final Runnable longPressRunnable = () -> {
            longFired[0] = true;
            pad.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            sendAction("cmd=key&code=LONG_OK", false);
            pad.setText("☰ Menú contextual enviado a la TV");
        };

        pad.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (v.getParent() != null) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    startXY[0] = ev.getX();
                    startXY[1] = ev.getY();
                    downTime[0] = System.currentTimeMillis();
                    longFired[0] = false;
                    pad.setBackground(roundRect(0xFF1A2842, 0xFFA8C7FA, 16));
                    uiHandler.removeCallbacks(longPressRunnable);
                    uiHandler.postDelayed(longPressRunnable, 520L);
                    return true;

                case MotionEvent.ACTION_MOVE:
                    if (Math.hypot(ev.getX() - startXY[0], ev.getY() - startXY[1]) > dp(24)) {
                        uiHandler.removeCallbacks(longPressRunnable);
                    }
                    return true;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    uiHandler.removeCallbacks(longPressRunnable);
                    pad.setBackground(roundRect(0xFF111A2B, 0xFF354A70, 16));
                    if (ev.getActionMasked() == MotionEvent.ACTION_CANCEL || longFired[0]) {
                        return true;
                    }
                    float dx = ev.getX() - startXY[0];
                    float dy = ev.getY() - startXY[1];
                    float minSwipe = dp(26);
                    if (Math.abs(dx) < minSwipe && Math.abs(dy) < minSwipe) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        sendAction("cmd=key&code=OK", false);
                        pad.setText("● OK enviado · Desliza ◀ ▶ ▲ ▼ para navegar");
                    } else if (Math.abs(dx) > Math.abs(dy)) {
                        String code = dx > 0 ? "RIGHT" : "LEFT";
                        String arrow = dx > 0 ? "▶ Derecha" : "◀ Izquierda";
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        sendAction("cmd=key&code=" + code, false);
                        pad.setText(arrow + " enviado · Toca = OK · Mantén = Menú");
                    } else {
                        String code = dy > 0 ? "DOWN" : "UP";
                        String arrow = dy > 0 ? "▼ Abajo" : "▲ Arriba";
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        sendAction("cmd=key&code=" + code, false);
                        pad.setText(arrow + " enviado · Toca = OK · Mantén = Menú");
                    }
                    return true;
            }
            return false;
        });
    }

    private void selectHost(String host) {
        currentHost = host.contains(":") ? host.substring(0, host.indexOf(':')) : host;
        appsLoadedForHost = false;
        themesLoadedForHost = false;
        if (ipInput != null) ipInput.setText(currentHost);
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_HOST, currentHost).apply();
        rebuildTvChips();
        fetchStatus(true);
    }

    private void populateDefaultPlan() {
        planContainer.removeAllViews();
        addPlanRow("Anuncios y Banners (Adverts)", "DESACTIVADO", true);
        addPlanRow("Telemetría y Rastreo (Tracking)", "DESACTIVADO", true);
        addPlanRow("Apps Basura Preinstaladas", "DESACTIVADO", true);
        addPlanRow("Extras Xiaomi (PatchWall / Miicks)", "DESACTIVADO", true);
        addPlanRow("Tus Apps (Streaming, HDMI, Mando)", "ACTIVO", false);
    }

    private void addPlanRow(String label, String status, boolean off) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(6), 0, dp(6));

        TextView left = new TextView(this);
        left.setText(label);
        left.setTextColor(0xFFECF0F8);
        left.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(left, lp);

        TextView right = new TextView(this);
        right.setText(status);
        right.setTextColor(off ? 0xFF6DD58C : 0xFFA8C7FA);
        right.setTypeface(Typeface.DEFAULT_BOLD);
        right.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        row.addView(right);

        planContainer.addView(row);
    }

    private void fetchStatus(boolean showToastOnError) {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/status");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(1800);
                conn.setReadTimeout(2200);
                conn.setRequestMethod("GET");
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                    }
                    final JSONObject json = new JSONObject(sb.toString());
                    uiHandler.post(() -> bindStatusJson(host, json));
                } else if (showToastOnError) {
                    uiHandler.post(() -> Toast.makeText(this,
                            "No se pudo conectar a " + host, Toast.LENGTH_SHORT).show());
                }
            } catch (Throwable t) {
                if (showToastOnError) {
                    uiHandler.post(() -> {
                        statusBadge.setText("● SIN CONEXIÓN CON " + host);
                        statusBadge.setTextColor(0xFFFFB4AB);
                        Toast.makeText(this,
                                "TV no encontrada en " + host + ". Escaneando red...",
                                Toast.LENGTH_SHORT).show();
                        scanNetworkForTvs(false);
                    });
                }
            }
        });
    }

    private void bindStatusJson(String host, JSONObject d) {
        String model = d.optString("model", "Xiaomi TV");
        String ver = d.optString("version", "3.1.4");
        int temp = d.optInt("weatherTemp", 21);
        String city = d.optString("weatherCity", "Adra, Almería");
        String desc = d.optString("weatherDesc", "Despejado");
        long freeMb = d.optLong("ramFreeMb", 0);
        long totalMb = d.optLong("ramTotalMb", 1);
        int usedPct = d.optInt("ramUsedPct", 0);
        int freePct = Math.max(0, 100 - usedPct);
        String cpuSummary = d.optString("cpuSummary", "");
        String activeProfile = d.optString("activeProfile", "");
        String freeGb = d.optString("storageFreeGb", "0.0");
        boolean dns = d.optBoolean("dnsActive", true);
        boolean adbPortOpen = d.optBoolean("adbPortOpen", false);
        boolean postOtaAlert = d.optBoolean("postOtaAlert", false);
        int reactivatedCount = d.optInt("reactivatedCount", 0);
        String bt = d.optString("btStatus", "Altavoz TV");
        String nightLabel = d.optString("nightLabel", "Desactivado");
        int sleepMin = d.optInt("sleepRemainingMin", 0);
        String score = d.optString("scoreboard", "");
        String spoken = d.optString("spokenTime", "");

        String shortIp = host.contains(".") ? host.substring(host.lastIndexOf('.')) : host;
        discoveredTvs.put(host, model + " (" + shortIp + ")");
        rebuildTvChips();
        if (!appsLoadedForHost) fetchDynamicApps();
        String srvActiveTheme = d.optString("activeThemeId", "");
        if (!srvActiveTheme.isEmpty() && !srvActiveTheme.equals(activeThemeId)) {
            activeThemeId = srvActiveTheme;
            renderThemePicker();
        }
        if (!themesLoadedForHost) fetchThemes();

        statusBadge.setText("● ON AIR · TV AURA · " + host);
        statusBadge.setTextColor(0xFFCFFFCF);
        tvHeadline.setText(model + " · v" + ver);
        tvSubline.setText("🌤️ " + city + " " + temp + "°C (" + desc + ") · " + spoken);

        if (ramProgressBar != null) {
            ramProgressBar.setProgress(freePct);
            int barColor = freePct >= 30 ? 0xFF6DD58C : (freePct >= 18 ? 0xFFFDD663 : 0xFFFFB4AB);
            ramProgressBar.setProgressDrawable(createProgressDrawable(barColor));
        }

        StringBuilder diag = new StringBuilder();
        diag.append("⚡ RAM libre: ").append(freeMb).append(" MB / ").append(totalMb)
                .append(" MB (").append(freePct).append("% libre)");
        if (!cpuSummary.isEmpty()) diag.append("  ·  ⚙️ ").append(cpuSummary);
        diag.append("\n");
        diag.append("💾 Espacio libre: ").append(freeGb).append(" GB · ")
                .append(dns ? "🛡️ AdGuard DNS" : "⚠️ DNS Estándar")
                .append(" · ").append(adbPortOpen ? "⚠️ ADB :5555 abierto" : "🔐 ADB seguro").append("\n");
        diag.append("🌙 Noche: ").append(nightLabel)
                .append(" · ⏱️ Sleep: ").append(sleepMin > 0 ? (sleepMin + " min") : "Off");
        if (!activeProfile.isEmpty()) diag.append(" · ").append(activeProfile);
        diag.append("\n");
        diag.append("🎧 Audio: ").append(bt);
        if (postOtaAlert) {
            diag.append("\n🟡 Post-OTA: ").append(reactivatedCount).append(" paquete(s) de bloatware activos");
        }
        if (!score.isEmpty()) {
            diag.append("\n📊 Streaming: ").append(score);
        }
        tvDiagnostics.setText(diag.toString());

        JSONArray plan = d.optJSONArray("plan");
        if (plan != null && plan.length() > 0) {
            planContainer.removeAllViews();
            for (int i = 0; i < plan.length(); i++) {
                JSONObject p = plan.optJSONObject(i);
                if (p != null) {
                    String st = p.optString("status", "off");
                    boolean off = "off".equalsIgnoreCase(st);
                    String labelRight = off ? "DESACTIVADO"
                            : ("stay".equalsIgnoreCase(st) ? (p.optInt("count", 0) + " APPS")
                            : (p.optInt("enabled", 0) + " ACTIVOS"));
                    addPlanRow(p.optString("label", ""), labelRight, off);
                }
            }
        }
    }

    private void sendAction(String query, boolean refreshAfter) {
        final String host = currentHost;
        netPool.execute(() -> {
            try {
                URL url = new URL("http://" + host + ":" + PORT + "/api/action?" + query);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(1500);
                conn.setReadTimeout(2200);
                conn.setRequestMethod("POST");
                attachAuthHeader(conn);
                int code = conn.getResponseCode();
                if (code == 403) {
                    showTokenRequiredToast();
                    return;
                }
                if (code == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                    }
                    final JSONObject res = new JSONObject(sb.toString());
                    final String msg = res.optString("msg", "");
                    uiHandler.post(() -> {
                        if (refreshAfter && !msg.isEmpty()) {
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                        }
                        if (refreshAfter) {
                            fetchStatus(false);
                        }
                    });
                }
            } catch (Throwable ignored) {}
        });
    }

    private void scanNetworkForTvs(final boolean userInitiated) {
        if (userInitiated) {
            Toast.makeText(this, "Escaneando red Wi-Fi en busca de todos tus televisores...", Toast.LENGTH_SHORT).show();
        }
        netPool.execute(() -> {
            List<String> candidates = new ArrayList<>();
            for (String k : KNOWN_TV_IPS) candidates.add(k);

            String myIp = getPhoneWifiIp();
            if (myIp != null && myIp.contains(".")) {
                String prefix = myIp.substring(0, myIp.lastIndexOf('.') + 1);
                for (int i = 1; i <= 254; i++) {
                    String ip = prefix + i;
                    if (!candidates.contains(ip)) candidates.add(ip);
                }
            }

            ExecutorService scanExec = Executors.newFixedThreadPool(32);
            List<Future<String[]>> futures = new ArrayList<>();
            for (final String ip : candidates) {
                futures.add(scanExec.submit(() -> {
                    try (Socket s = new Socket()) {
                        s.connect(new InetSocketAddress(ip, PORT), 340);
                    } catch (Throwable ignored) {
                        return null;
                    }
                    try {
                        URL url = new URL("http://" + ip + ":" + PORT + "/api/status");
                        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                        conn.setConnectTimeout(800);
                        conn.setReadTimeout(900);
                        attachAuthHeader(conn);
                        int code = conn.getResponseCode();
                        if (code == 403) {
                            showTokenRequiredToast();
                        } else if (code == 200) {
                            StringBuilder sb = new StringBuilder();
                            try (BufferedReader br = new BufferedReader(
                                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                                String line;
                                while ((line = br.readLine()) != null) sb.append(line);
                            }
                            JSONObject j = new JSONObject(sb.toString());
                            String model = j.optString("model", "Xiaomi TV");
                            return new String[]{ip, model};
                        }
                    } catch (Throwable ignored) {}
                    return new String[]{ip, "Xiaomi TV"};
                }));
            }

            final Map<String, String> foundMap = new LinkedHashMap<>();
            for (Future<String[]> f : futures) {
                try {
                    String[] r = f.get();
                    if (r != null) {
                        String ip = r[0];
                        String shortIp = ip.contains(".") ? ip.substring(ip.lastIndexOf('.')) : ip;
                        foundMap.put(ip, r[1] + " (" + shortIp + ")");
                    }
                } catch (Throwable ignored) {}
            }
            scanExec.shutdownNow();

            uiHandler.post(() -> {
                if (!foundMap.isEmpty()) {
                    discoveredTvs.clear();
                    discoveredTvs.putAll(foundMap);
                    if (!discoveredTvs.containsKey(currentHost)) {
                        currentHost = discoveredTvs.keySet().iterator().next();
                        appsLoadedForHost = false;
                        themesLoadedForHost = false;
                        if (ipInput != null) ipInput.setText(currentHost);
                        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_HOST, currentHost).apply();
                    }
                    rebuildTvChips();
                    fetchStatus(false);
                    if (userInitiated) {
                        Toast.makeText(this, "✅ " + foundMap.size() + " TV(s) encontrados en Wi-Fi", Toast.LENGTH_SHORT).show();
                    }
                } else if (userInitiated) {
                    Toast.makeText(this, "No se detectó ningún TV en el puerto 8765", Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private static String getPhoneWifiIp() {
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
        return null;
    }

    private Drawable createProgressDrawable(int fillColor) {
        GradientDrawable bg = roundRect(0xFF101726, 0xFF283754, 99);
        GradientDrawable fg = roundRect(fillColor, fillColor, 99);
        ClipDrawable clip = new ClipDrawable(fg, Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable layer = new LayerDrawable(new Drawable[]{bg, clip});
        layer.setId(0, android.R.id.background);
        layer.setId(1, android.R.id.progress);
        return layer;
    }

    private LinearLayout createCard(LinearLayout parent, String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(15));
        card.setBackground(roundRect(0xFF182032, 0xFF2B3B59, 18));

        TextView header = new TextView(this);
        header.setText(title);
        header.setTextColor(0xFFA8C7FA);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(10);
        card.addView(header, hlp);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(14);
        parent.addView(card, clp);
        return card;
    }

    private TextView createChipButton(String text, boolean selected, View.OnClickListener listener) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextColor(selected ? 0xFF85F5A8 : 0xFFD3E3FD);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setPadding(dp(12), dp(8), dp(12), dp(8));
        chip.setBackground(roundRect(
                selected ? 0xFF17332A : 0xFF202D46,
                selected ? 0xFF34A853 : 0xFF3A4F78, 99));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            listener.onClick(v);
        });
        return chip;
    }

    private TextView createActionButton(String text, int bgColor, int textColor, View.OnClickListener listener) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(10), dp(12), dp(10), dp(12));
        btn.setBackground(roundRect(bgColor, Color.argb(70, 168, 199, 250), 13));
        btn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            listener.onClick(v);
        });
        return btn;
    }

    private GradientDrawable roundRect(int fillColor, int strokeColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(Math.max(1, dp(1)), strokeColor);
        return gd;
    }

    private int dp(int value) {
        return Math.round(value * dp);
    }
}
