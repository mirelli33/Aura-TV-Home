package com.gathin.tvcompanion;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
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
import java.io.InputStreamReader;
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
 * Gathin TV Companion Phone App (v2.4.0)
 * Native Android phone app modelled after CleanYourTV's mobile companion (/app/android)
 * and tailored for Xiaomi TVs (MiTV-MSSP2 & MiTV-MSSP3) running Gathin TV Home v2.4.0.
 */
public class PhoneMainActivity extends Activity {

    private static final String PREFS = "gathin_phone_companion";
    private static final String KEY_HOST = "tv_host";
    private static final int PORT = 8765;

    private static final String[] KNOWN_TV_IPS = {
            "192.168.68.71",
            "192.168.68.56",
            "192.168.68.65",
            "192.168.68.73",
            "192.168.68.79",
            "192.168.68.57"
    };

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService netPool = Executors.newCachedThreadPool();

    private float dp;
    private String currentHost;
    private EditText ipInput;
    private EditText searchInput;
    private TextView statusBadge;
    private TextView tvHeadline;
    private TextView tvSubline;
    private TextView tvDiagnostics;
    private ProgressBar ramProgressBar;
    private LinearLayout quickRow;
    private LinearLayout planContainer;
    private TextView trackpadLabel;
    private final Map<String, String> discoveredTvs = new LinkedHashMap<>();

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
        currentHost = prefs.getString(KEY_HOST, KNOWN_TV_IPS[0]);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0E131F);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, dp(20), pad, dp(32));
        scroll.addView(root);

        // Top badge & Hero
        statusBadge = new TextView(this);
        statusBadge.setText("● PASO 1 · CONECTAR POR WI-FI");
        statusBadge.setTextColor(0xFF6DD58C);
        statusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        statusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        statusBadge.setPadding(dp(12), dp(5), dp(12), dp(5));
        statusBadge.setBackground(roundRect(0xFF17332A, 0xFF2E6B52, 99));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.bottomMargin = dp(10);
        root.addView(statusBadge, badgeLp);

        tvHeadline = new TextView(this);
        tvHeadline.setText("Gathin TV Phone v2.5.0");
        tvHeadline.setTextColor(0xFFECF0F8);
        tvHeadline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f);
        tvHeadline.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(tvHeadline);

        tvSubline = new TextView(this);
        tvSubline.setText("Controla, navega con gestos, analiza y limpia tus televisores Xiaomi por Wi-Fi.");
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
        ipInput.setHint("IP del TV (ej. 192.168.68.71)");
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
            String entered = ipInput.getText().toString().trim();
            if (!entered.isEmpty()) {
                selectHost(entered);
            }
        });
        ipRow.addView(connectBtn);
        connectCard.addView(ipRow, ipRowLp);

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

        // Card 4: Analyse & Make it clean (CleanYourTV /app/android Plan View)
        LinearLayout planCard = createCard(root, "4 · Analizar y Limpiar (Clean Your TV Plan)");
        planContainer = new LinearLayout(this);
        planContainer.setOrientation(LinearLayout.VERTICAL);
        planCard.addView(planContainer);
        populateDefaultPlan();

        TextView cleanBtn = createActionButton("✨ Limpiar y Optimizar TV (Make it clean)",
                0xFF1B4D3E, 0xFF85F5A8, v -> sendAction("cmd=boost", true));
        LinearLayout.LayoutParams cleanLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cleanLp.topMargin = dp(12);
        planCard.addView(cleanBtn, cleanLp);

        // Card 5: Look Sheet, Night Mode & Bluetooth Audio
        LinearLayout lookCard = createCard(root, "5 · Aspecto M3, Filtro Noche y Audio BT");
        GridLayout lookGrid = new GridLayout(this);
        lookGrid.setColumnCount(2);
        Object[][] lookActions = {
                {"🌙 Filtro Noche (0-65%)", "cmd=night_cycle"},
                {"🎧 Audio Bluetooth", "cmd=bluetooth"},
                {"🕒 Galería Salvapantallas", "cmd=screensaver"},
                {"👤 Cambiar Perfil TV", "cmd=profile_cycle"},
                {"🛡️ Alternar AdGuard DNS", "cmd=adguard_toggle"},
                {"🔍 Inspector Hardware TV", "cmd=inspector"},
                {"☀️ Tema Ciclo Solar", "cmd=theme&value=preset%3Asolar"},
                {"💜 Tema Lavanda M3", "cmd=theme&value=preset%3Aindigo"},
                {"💚 Tema Aurora Esmeralda", "cmd=theme&value=preset%3Aaurora"},
                {"🖤 Tema Negro Puro OLED", "cmd=theme&value=preset%3Aamoled"}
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

        // Card 6: 1-Tap Streaming App Launcher
        LinearLayout appsCard = createCard(root, "6 · Abrir Streaming en la TV en 1 Toque");
        GridLayout appsGrid = new GridLayout(this);
        appsGrid.setColumnCount(2);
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
            final String pkg = app[1];
            TextView btn = createActionButton(app[0], 0xFF1D293E, 0xFFECF0F8, v -> {
                try {
                    sendAction("cmd=launch&pkg=" + URLEncoder.encode(pkg, "UTF-8"), false);
                } catch (Throwable ignored) {}
            });
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            glp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            glp.setMargins(dp(4), dp(4), dp(4), dp(4));
            appsGrid.addView(btn, glp);
        }
        appsCard.addView(appsGrid);

        setContentView(scroll);
        scanNetworkForTvs(false);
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
            quickRow.addView(createChipButton("📺 MiTV-MSSP2 (.71)",
                    "192.168.68.71".equals(currentHost), v -> selectHost("192.168.68.71")));
            quickRow.addView(createChipButton("📺 MiTV-MSSP3 (.56)",
                    "192.168.68.56".equals(currentHost), v -> selectHost("192.168.68.56")));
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
                if (conn.getResponseCode() == 200) {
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
        String ver = d.optString("version", "2.5.0");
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
        String bt = d.optString("btStatus", "Altavoz TV");
        String nightLabel = d.optString("nightLabel", "Desactivado");
        int sleepMin = d.optInt("sleepRemainingMin", 0);
        String score = d.optString("scoreboard", "");
        String spoken = d.optString("spokenTime", "");

        String shortIp = host.contains(".") ? host.substring(host.lastIndexOf('.')) : host;
        discoveredTvs.put(host, model + " (" + shortIp + ")");
        rebuildTvChips();

        statusBadge.setText("● CONECTADO EN VIVO · " + host);
        statusBadge.setTextColor(0xFF6DD58C);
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
                .append(dns ? "🛡️ AdGuard DNS Activo" : "⚠️ DNS Estándar").append("\n");
        diag.append("🌙 Noche: ").append(nightLabel)
                .append(" · ⏱️ Sleep: ").append(sleepMin > 0 ? (sleepMin + " min") : "Off");
        if (!activeProfile.isEmpty()) diag.append(" · ").append(activeProfile);
        diag.append("\n");
        diag.append("🎧 Audio: ").append(bt);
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
                    boolean off = "off".equalsIgnoreCase(p.optString("status", "off"));
                    addPlanRow(p.optString("label", ""), off ? "DESACTIVADO" : "ACTIVO", off);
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
                int code = conn.getResponseCode();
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
                        if (conn.getResponseCode() == 200) {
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
