package com.gathin.tvhome;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.ChangedPackages;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.animation.AnimationUtils;
import android.view.animation.LayoutAnimationController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * tvOS + Apple TV+ + Material Design 3 Home (Aura TV Home v2.8.0 — Full CleanYourTV v3.5 + Add-ons Fusion).
 */
public class MainActivity extends Activity implements AppAdapter.TileListener, FreeMyTvRepository.DataListener {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    private static final int LAUNCHER_SETTINGS_REQUEST = 42;
    static final String ACTION_LAUNCHER_SETTINGS = "com.gathin.tvhome.action.LAUNCHER_SETTINGS";
    static final String ACTION_APP_LIBRARY = "com.gathin.tvhome.action.APP_LIBRARY";
    static final String ACTION_VIEW_INPUTS = "com.android.tv.action.VIEW_INPUTS";
    static int COLUMNS = 4;
    private boolean rtlAppGrid;
    private static final long MINUTE_MS = 60_000L;
    private static final long STATS_MS = 10_000L;
    private static final long TIME_VALID_AFTER_MS = 1_735_689_600_000L;
    private String liveTvPkg;
    private boolean homeIgnoreChannelKeys;
    private long settingsRevision;
    private long idleClockMs;
    private boolean backOpensClock;
    private final Runnable showIdleClock = () -> startActivity(new Intent(this, ClockActivity.class));
    private String liveTvAction;
    private String liveTvInputId;
    private boolean appLibraryEnabled;
    private boolean tileMenuEnabled;
    private String inputAction;
    private List<String> inputSources;
    private String inputUriScheme;
    private String sourcePanelService;
    private String sourcePanelAction;
    private String sourcePanelExtra;
    private boolean coocaaSources;

    private AppAdapter adapter;
    private RecyclerView grid;
    private FrameLayout root;
    private ImageView wallpaperBack;
    private ImageView wallpaperFront;
    private String currentWallpaperKey;
    private View nightModeOverlay;
    private WallpaperPlayer wallpaperPlayer;
    private boolean hasThemeWallpapers;
    private GlassView glass;
    private View ambient;
    private View heroScrim;
    private int cinematicScrimPercent;
    private TextView heroName;
    private View hero;
    private TextView heroMeta;
    private LinearLayout heroDots;
    private boolean cinematic;
    private boolean ambientGlow;
    private boolean appGlow;
    private String glowStyle;
    private boolean cinematicWhiteFocus;
    private ImageView heroArt;
    private boolean heroDotsShown = true;
    private float heroArtAlpha = 0.5f;
    private final Map<String, Bitmap> heroArtCache = new HashMap<>();
    private String heroArtKey;
    private int glassAccent;
    private int ambientColor = -1;
    private ValueAnimator ambientAnimator;
    private boolean glowSnap;
    private boolean heroShown;
    private boolean animations;
    private boolean advancedEffects;
    private TextView greeting;
    private View clockBlock;
    private View btnInputs;
    private boolean showInputsPill = true;
    private TextView btnWifi;
    private int wifiIcon;
    private boolean pillsShown;
    private TextView shamsiDate;
    private TextView lunarDate;
    private boolean lunar;
    private int lunarOffset;
    private TextView stats;
    private List<RaceWeekend.Race> raceCalendar;
    private View racePanel;
    private TextView raceKicker, raceHeadline, raceSessions;
    private GameDay gameDay;
    private View raceBar;
    private LinearLayout racePager;
    private long rotationStart;
    private long lastEndedRead;
    private final Runnable turnTick = this::updatePanel;
    private boolean showStats;
    private boolean inputsConnectedOnly;
    private boolean inputsCecStateOnly;
    private boolean shamsi;
    private String greetingName = "";
    private SkyView sky;
    private String vpnApp;
    private boolean vpnPill;
    private TextView btnVpn;
    private int vpnPillState = VpnBadge.PILL_HIDDEN;
    private boolean iconOnlyVpn;
    private Drawable.ConstantState vpnPlainBackground;
    private ColorStateList vpnPlainInk;
    private SpringAnimation springX, springY;
    private float glassTargetX, glassTargetY;
    private float glassScrollShift;
    private float glassScrollShiftX;
    private int glassCardW;
    private final Rect glassCardRect = new Rect();
    private boolean glassShown;
    private final Rect tileRect = new Rect();
    private final Rect revealRect = new Rect();
    private static int lastFocused = 0;
    private static String lastFocusedKey;
    private int lastBillboardDockCol = -1;
    private boolean sleepWarningShown = false;
    private boolean btQuietRegistered = false;
    private BroadcastReceiver usbAppsReceiver;
    private final BroadcastReceiver btQuietReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE)
                    .getBoolean(SmartTvFeatures.KEY_BT_QUIET_GUARD, true)) return;
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            boolean nightHours = hour >= 22 || hour < 8 || MaterialThemeHelper.getNightModeLevel(MainActivity.this) > 0;
            if (!nightHours) return;
            try {
                android.media.AudioManager audio = (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE);
                if (audio != null) {
                    audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, 0, android.media.AudioManager.FLAG_SHOW_UI);
                    Toast.makeText(MainActivity.this,
                            "🛡️ Quiet Guard: Altavoz TV silenciado al desconectar auriculares",
                            Toast.LENGTH_LONG).show();
                }
            } catch (Throwable ignored) {
            }
        }
    };
    private float density;
    private boolean moduleCards;
    private int[] settingsKeycodes = new int[0];
    private boolean settingsKeyPanel;
    private boolean settingsKeyClearTask;
    private boolean reducedMotion;
    private boolean dockRow;
    private boolean singleRow;
    private boolean focusOvershoot;
    private Festival festival = Festival.NONE;
    private boolean festive;
    private FestiveLamp lamp;
    private BellDrawable bell;
    private MarigoldDrawable marigold;
    private int greetingColor;
    private static LocalDate lastPetalShower;
    private boolean bootToLiveTv;
    private String bootInputId;
    private boolean openOnStartChoice;
    private long openOnStartWaitMs;
    private boolean openOnStartOnWake;
    private volatile Intent startPending;
    private long startDeadline;
    private final Runnable openWhenOnline = new Runnable() {
        @Override
        public void run() {
            if (startPending == null) return;
            if (!OpenOnStart.opensNow(OpenOnStart.online(MainActivity.this), SystemClock.elapsedRealtime(),
                    startDeadline)) return;
            handler.removeCallbacks(this);
            Intent i = startPending;
            startPending = null;
            open(i);
        }
    };
    private final BroadcastReceiver wakeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            openStartAppOnWake();
        }
    };
    private Set<String> hiddenApps = Collections.emptySet();
    private Set<String> libraryExcludedApps = Collections.emptySet();
    private List<Cards.Card> cards = Collections.emptyList();
    private boolean tilesReady;
    private boolean settingsRecreationPending;
    private Dialog cardPrompt;
    private boolean promptsPaused;
    private boolean stopped;
    private boolean started;
    private boolean resumed;
    private final TileRefresh tileRefresh = new TileRefresh();
    private int packageSequence;
    private PopupWindow openPopup;
    private boolean reordering;
    private boolean singleTileMove;
    private String movingKey;
    private List<String> orderAtStart;
    private Set<String> dockInSession;
    private int dockedAtStart;
    private View btnReorder;
    private DockDecoration dockDecoration;
    private List<String> dockApps;
    private boolean fillDockLeavesSlots;
    private boolean dockEditing;
    private int dockEditSlot = -1;
    private String dockEditAppKey;
    private AppLibraryDialog appLibrary;
    private boolean appLibrarySelection;
    private boolean libraryOkOpens;
    private boolean libraryFocusPending;
    private RecyclerView.OnScrollListener pendingFocusScroll;

    // Free My TV + Material Design 3 Trending Billboard & Drawer Hub
    private View trendingSection;
    private TextView trendingHeaderTitle;
    private TextView tabExplore, tabMovies, tabShows, tabLive, btnRotatePicks, btnDrawerHub;
    private final View[] pickCards = new View[3];
    private final ImageView[] pickImgs = new ImageView[3];
    private final TextView[] pickTitles = new TextView[3];
    private final TextView[] pickMetas = new TextView[3];
    private int activeTrendingTab = FreeMyTvRepository.TAB_EXPLORE;
    private List<FreeMyTvRepository.Pick> currentPicks = Collections.emptyList();
    private Dialog fmtvDrawerDialog;
    private Dialog pickDetailsDialog;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onAvailable(@NonNull Network network) {
            handler.post(MainActivity.this::updateWifiLabel);
        }

        @Override
        public void onLost(@NonNull Network network) {
            handler.post(MainActivity.this::updateWifiLabel);
        }

        private boolean lastValidated;

        @Override
        public void onCapabilitiesChanged(@NonNull Network network, @NonNull NetworkCapabilities caps) {
            boolean validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            if (validated && startPending != null) handler.post(openWhenOnline);
            if (validated == lastValidated) return;
            lastValidated = validated;
            if (wifiNoInternetTint != null) handler.post(MainActivity.this::updateWifiLabel);
        }
    };
    private final TvInputManager.TvInputCallback inputCallback = new TvInputManager.TvInputCallback() {
        @Override
        public void onInputAdded(String inputId) {
            updateInputsButton();
        }

        @Override
        public void onInputRemoved(String inputId) {
            updateInputsButton();
        }
    };
    private final ConnectivityManager.NetworkCallback vpnCallback = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onAvailable(@NonNull Network network) {
            handler.post(MainActivity.this::updateWifiLabel);
        }

        @Override
        public void onLost(@NonNull Network network) {
            handler.post(MainActivity.this::updateWifiLabel);
        }
    };
    private final IntentFilter packageFilter = new IntentFilter();
    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction())
                    && intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return;
            AppAdapter.invalidateCache();
            if (!tileRefresh.onPackagesChanged()) return;
            reloadApps(false);
            if (appLibrary != null) appLibrary.refresh();
        }
    };
    private final IntentFilter timeFilter = new IntentFilter(Intent.ACTION_TIME_CHANGED);
    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateClockVisibility();
            clockRefresh.start();
        }
    };
    private ClockRefresh clockRefresh;
    private final Runnable sleepCheckTick = new Runnable() {
        @Override
        public void run() {
            int rem = MaterialThemeHelper.getSleepRemainingMinutes();
            updateM3StatusLine();
            if (rem == 1 && !sleepWarningShown) {
                sleepWarningShown = true;
                SmartTvFeatures.showSleepWarningDialog(MainActivity.this, () -> {
                    sleepWarningShown = false;
                    MaterialThemeHelper.setSleepTimerMinutes(0);
                    triggerTvSleep();
                });
            } else if (rem > 1) {
                sleepWarningShown = false;
                handler.postDelayed(this, 30_000L);
            } else {
                sleepWarningShown = false;
            }
        }
    };
    private final Runnable minuteTick = new Runnable() {
        @Override
        public void run() {
            updateGreeting();
            updatePanel();
            if (festive) updateWifiLabel();
            updateM3StatusLine();
            updateNightModeFilter();
            if (sky != null && sky.getVisibility() == View.VISIBLE) sky.update();
            if (hasThemeWallpapers) wallpaperPlayer.update();
            handler.postDelayed(this, MINUTE_MS);
        }
    };

    private java.util.Map<Integer, String> homeAppKeys = java.util.Collections.emptyMap();
    private String clockFormat = "system";
    private java.util.Map<Integer, String> homeHoldAppKeys = java.util.Collections.emptyMap();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        density = getResources().getDisplayMetrics().density;
        Config cfg = Config.load(this);
        homeAppKeys = RemoteKeys.parseAppKeys(cfg.appKeys);
        clockFormat = cfg.clockFormat;
        ClockFormat.apply(getWindow().getDecorView(), clockFormat);
        homeHoldAppKeys = RemoteKeys.parseHoldAppKeys(cfg.appKeys);
        appLibrarySelection = cfg.appLibrarySelection;
        libraryOkOpens = cfg.libraryOkOpens;
        if (cfg.restoreKeyServices) ServiceRepair.restore(this);
        settingsRevision = settingsRevision();
        applyViewInputsHandler(cfg.handleViewInputs);
        settingsKeycodes = cfg.settingsKeycodes;
        settingsKeyPanel = cfg.settingsKeyPanel;
        settingsKeyClearTask = cfg.settingsKeyClearTask;
        COLUMNS = cfg.columns;
        animations = cfg.animations;
        advancedEffects = cfg.animations && cfg.advancedEffects;
        reducedMotion = cfg.reducedMotion;
        dockRow = cfg.dockRow;
        singleRow = cfg.singleRow;
        focusOvershoot = cfg.focusOvershoot;
        festival = cfg.festival;
        festive = festival.active(LocalDate.now());
        liveTvPkg = cfg.liveTvPackage;
        homeIgnoreChannelKeys = cfg.homeIgnoreChannelKeys;
        idleClockMs = cfg.homeIdleClockMinutes * MINUTE_MS;
        backOpensClock = cfg.backOpensClock;
        bootToLiveTv = cfg.bootToLiveTv;
        bootInputId = LaunchActions.inputId(cfg.launchActions.get(cfg.liveTvPackage));
        openOnStartChoice = cfg.openOnStartChoice;
        openOnStartWaitMs = cfg.openOnStartNetworkWait * 1000L;
        openOnStartOnWake = OpenOnStart.onWake(cfg.openOnStartChoice, cfg.openOnStartOnWake);
        liveTvAction = cfg.liveTvAction;
        liveTvInputId = cfg.liveTvInputId;
        appLibraryEnabled = cfg.appLibrary;
        tileMenuEnabled = cfg.tileMenu;
        inputAction = cfg.inputAction;
        inputSources = cfg.inputSources;
        inputUriScheme = cfg.inputUriScheme;
        sourcePanelService = cfg.sourcePanelService;
        sourcePanelAction = cfg.sourcePanelAction;
        sourcePanelExtra = cfg.sourcePanelExtra;
        coocaaSources = cfg.coocaaSources;

        ThemeGallery.setActiveActivity(this);
        root = findViewById(R.id.root);
        wallpaperBack = findViewById(R.id.wallpaperBack);
        wallpaperFront = findViewById(R.id.wallpaperFront);
        heroScrim = findViewById(R.id.heroScrim);
        nightModeOverlay = findViewById(R.id.nightModeOverlay);
        root.setBackgroundColor(cfg.backgroundColor);
        getWindow().setBackgroundDrawable(null);
        hasThemeWallpapers = cfg.wallpaperEnabled && !cfg.wallpapers.isEmpty();
        wallpaperPlayer = new WallpaperPlayer(this, root, cfg);
        sky = findViewById(R.id.sky);
        sky.setIntensity(cfg.skyIntensity);
        sky.setVisibility(cfg.skyIntensity > 0 ? View.VISIBLE : View.GONE);
        glass = findViewById(R.id.glass);
        glass.setStyle(cfg.glassStyle);
        if (festive) glass.setAccent(festival.accentColor());
        ambient = findViewById(R.id.ambient);
        ambient.forceHasOverlappingRendering(false);
        ambientGlow = cfg.ambientGlow;
        glowSnap = cfg.glowSnap;
        appGlow = cfg.appGlow;
        if (!ambientGlow) ambient.setVisibility(View.GONE);
        heroName = findViewById(R.id.heroName);
        hero = findViewById(R.id.hero);
        hero.forceHasOverlappingRendering(false);
        heroMeta = findViewById(R.id.heroMeta);
        heroDots = findViewById(R.id.heroDots);
        heroArt = findViewById(R.id.heroArt);
        cinematic = cfg.cinematicHome;
        glowStyle = cfg.glowStyle;
        heroDotsShown = cfg.cinematicDots;
        cinematicWhiteFocus = cfg.cinematicWhiteFocus;
        heroArtAlpha = cfg.cinematicArt / 100f;
        if (cinematic) setUpCinematicShelf(cfg.cinematicScrim);
        if (!cfg.dockTitle) hero.setVisibility(View.GONE);
        greeting = findViewById(R.id.greeting);
        clockBlock = findViewById(R.id.leftBlock);
        clockRefresh = new ClockRefresh(clockBlock);
        greetingColor = greeting.getCurrentTextColor();
        if (!cfg.showGreeting) greeting.setVisibility(View.GONE);
        if (!cfg.showGreeting && !cfg.dateBelowClock && !cfg.shamsiDate && !cfg.lunarDate
                && !cfg.topMenu && !getResources().getBoolean(R.bool.rtl_menu_bar)) {
            centerCompactHeader();
        }
        if (cfg.headerWhite) {
            ((TextView) findViewById(R.id.date)).setTextColor(Color.WHITE);
            findViewById(R.id.clockDivider).setBackgroundColor(Color.WHITE);
        }
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            View clock = findViewById(R.id.clock);
            View clockRow = (View) clock.getParent();
            View.OnLayoutChangeListener centerGreeting = (v, l, t, right, bottom, ol, ot, or, ob) -> {
                ViewGroup.LayoutParams params = greeting.getLayoutParams();
                if (params.width != clock.getWidth()) {
                    params.width = clock.getWidth();
                    greeting.setLayoutParams(params);
                }
                greeting.setTranslationX(clockRow.getLeft() + clock.getLeft());
            };
            clock.addOnLayoutChangeListener(centerGreeting);
            clockRow.addOnLayoutChangeListener(centerGreeting);
        }
        btnWifi = findViewById(R.id.btnWifi);
        shamsiDate = findViewById(R.id.shamsiDate);
        stats = findViewById(R.id.stats);
        raceCalendar = cfg.raceCalendar;
        racePanel = findViewById(R.id.racePanel);
        raceKicker = findViewById(R.id.raceKicker);
        raceHeadline = findViewById(R.id.raceHeadline);
        raceSessions = findViewById(R.id.raceSessions);
        raceBar = findViewById(R.id.raceBar);
        racePager = findViewById(R.id.racePager);
        gameDay = GameDay.create(this, cfg.gameDay, handler, this::updatePanel);
        rotationStart = SystemClock.elapsedRealtime();
        showStats = cfg.showStats;
        inputsConnectedOnly = cfg.inputsConnectedOnly;
        inputsCecStateOnly = cfg.inputsCecStateOnly;
        shamsi = cfg.shamsiDate;
        lunarDate = findViewById(R.id.lunarDate);
        lunar = cfg.lunarDate;
        lunarOffset = Lunar.offsetFor(cfg.lunarUtcOffset, Locale.getDefault());
        if (lunar && lunarDate != null) lunarDate.setVisibility(View.VISIBLE);
        greetingName = cfg.greetingName;
        if (cfg.dateBelowClock) moveDateBelowClock();
        if (cfg.dateBelowClock && cfg.iconOnlyButtons && !cfg.topMenu
                && !getResources().getBoolean(R.bool.rtl_menu_bar)) {
            alignDateBelowIconsWithClock();
        }
        if (shamsi) {
            shamsiDate.setVisibility(View.VISIBLE);
            TextView date = findViewById(R.id.date);
            date.setTextSize(11f);
            if (lunarDate != null) lunarDate.setTextSize(11f);
            date.setPadding(0, (int) (4 * density), 0, 0);
        }
        vpnApp = cfg.vpnApp;
        vpnPill = cfg.vpnPill && !cfg.topMenu;
        btnVpn = findViewById(R.id.btnVpn);
        moduleCards = cfg.moduleCards;
        hiddenApps = new HashSet<>(cfg.hiddenApps);
        libraryExcludedApps = new HashSet<>(cfg.libraryExcludedApps);

        grid = findViewById(R.id.grid);
        rtlAppGrid = getResources().getBoolean(R.bool.rtl_app_grid);
        grid.setLayoutManager(new GridLayoutManager(this, singleRow ? 1 : COLUMNS,
                singleRow ? RecyclerView.HORIZONTAL : RecyclerView.VERTICAL, false) {
            @Override
            protected boolean isLayoutRTL() {
                return rtlAppGrid;
            }

            @Override
            public boolean requestChildRectangleOnScreen(@NonNull RecyclerView parent, @NonNull View child,
                                                         @NonNull Rect rect, boolean immediate,
                                                         boolean focusedChildVisible) {
                if (singleRow) {
                    int left = child.getLeft();
                    int right = child.getRight();
                    int dx;
                    if (left < getPaddingLeft()) dx = left - getPaddingLeft();
                    else if (right > getWidth() - getPaddingRight()) dx = right - (getWidth() - getPaddingRight());
                    else dx = 0;
                    if (dx == 0) return false;
                    if (immediate || reducedMotion || !animations) parent.scrollBy(dx, 0);
                    else parent.smoothScrollBy(dx, 0);
                    return true;
                }
                if (dockRow && getPosition(child) < COLUMNS) return false;
                int top = child.getTop() + rect.top;
                int bottom = top + rect.height();
                int limitBottom = getHeight() - getPaddingBottom();
                int dy;
                if (top < 0) dy = top;
                else if (bottom <= getHeight()) dy = 0;
                else dy = Math.min(top, bottom - limitBottom);
                if (dy == 0) return false;
                if (immediate || reducedMotion || !animations) parent.scrollBy(0, dy);
                else parent.smoothScrollBy(0, dy);
                return true;
            }
        });
        ((GridLayoutManager) grid.getLayoutManager()).setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return !singleRow && adapter != null && adapter.isLibraryAt(position) ? COLUMNS : 1;
            }
        });
        grid.setHasFixedSize(true);
        grid.setItemAnimator(null);
        grid.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(@NonNull View v) {
                v.setAlpha(tileAlpha(grid.getChildAdapterPosition(v)));
            }

            @Override
            public void onChildViewDetachedFromWindow(@NonNull View v) {
            }
        });
        if (dockRow) {
            dockDecoration = new DockDecoration(COLUMNS, density, cinematic, cfg.alwaysShowNames,
                    cfg.dockOpacity, cfg.dockGlass, cfg.dockEvenPadding, cfg.dockBand, singleRow, cfg.dockBandAll);
            grid.addItemDecoration(dockDecoration);
        }
        if (cfg.fadeRows) TopFade.attach(grid, 48 * density);
        applyMaterialTheme();
        if (animations && !reducedMotion) {
            grid.setLayoutAnimation(new LayoutAnimationController(
                    AnimationUtils.loadAnimation(this, R.anim.tile_enter), 0.06f));
        }
        adapter = new AppAdapter(this, this, COLUMNS, cfg);
        dockApps = cfg.dockApps;
        fillDockLeavesSlots = !cfg.fillDock;
        Order savedOrder = Order.load(Order.file(this));
        adapter.setSavedOrder(Order.ranks(savedOrder, dockApps), Order.docked(savedOrder, dockApps));
        grid.setAdapter(adapter);
        setUpTrendingBillboard();

        int rowsBelowDock = cfg.rowsBelowDock;
        grid.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int h = b - t;
            boolean trendingOn = trendingSection != null && trendingSection.getVisibility() == View.VISIBLE;
            boolean useTitleRoom = !trendingOn && cfg.dockTitle;
            int inner = (r - l) - grid.getPaddingLeft() - grid.getPaddingRight();
            int tileW = AppAdapter.tileWidthPx(inner, h, COLUMNS, rowsBelowDock, useTitleRoom, cfg.dockRow, density);
            int itemH = AppAdapter.itemHeightPx(AppAdapter.tileHeightPx(tileW), density);
            int dockRowH = itemH + (int) (AppAdapter.DOCK_EXTRA_DP * density);
            int gridRows = itemH * rowsBelowDock;
            int shelfClearance = (!trendingOn && cfg.appLibrary) ? hero.getMeasuredHeight() + (int) (40 * density) : (int) (8 * density);
            int want = Math.max(shelfClearance, h - dockRowH - gridRows - (int) (AppAdapter.BOTTOM_ROOM_DP * density));
            if (MainActivity.this.dockRow && useTitleRoom && rowsBelowDock > 0) {
                want = Math.max(want, (int) (AppAdapter.TITLE_ROOM_DP * density));
            }
            if (!MainActivity.this.dockRow) want = (int) (AppAdapter.TOP_ROOM_DP * density);
            if (singleRow && !cfg.alwaysShowNames) want += (int) (29 * density);
            if (grid.getPaddingTop() != want) {
                grid.setPadding(grid.getPaddingLeft(), want, grid.getPaddingRight(), grid.getPaddingBottom());
                if (singleRow) grid.post(() -> {
                    grid.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override
                        public void onGlobalLayout() {
                            grid.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                            int pos = Math.max(0, Math.min(lastFocused, adapter.appCount() - 1));
                            RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition(pos);
                            View card = vh == null ? null : vh.itemView.findViewById(R.id.card);
                            if (card != null && card.isFocused()) onTileFocused(pos, card);
                        }
                    });
                    grid.requestLayout();
                });
            }
            grid.post(this::refitGlass);
        });

        grid.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (!glassShown) return;
                glassTargetY -= dy;
                glassScrollShift -= dy;
                glass.setTranslationY(glass.getTranslationY() - dy);
                if (dx != 0) {
                    glassTargetX -= dx;
                    glassScrollShiftX -= dx;
                    glass.setTranslationX(glass.getTranslationX() - dx);
                }
            }
        });

        if (gameDay != null) {
            View cb = findViewById(R.id.leftBlock);
            grid.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                    int shift = rv.canScrollVertically(-1) ? rv.computeVerticalScrollOffset() : 0;
                    racePanel.setTranslationY(-shift);
                    int room = Math.max(1, racePanel.getTop() - cb.getBottom());
                    racePanel.setAlpha(Math.max(0f, 1f - shift / (float) room));
                }
            });
        }

        springX = new SpringAnimation(glass, new FloatPropertyCompat<View>("glassContentX") {
            @Override
            public float getValue(View v) {
                return v.getTranslationX() - glassScrollShiftX;
            }

            @Override
            public void setValue(View v, float value) {
                v.setTranslationX(value + glassScrollShiftX);
            }
        });
        springY = new SpringAnimation(glass, new FloatPropertyCompat<View>("glassContentY") {
            @Override
            public float getValue(View v) {
                return v.getTranslationY() - glassScrollShift;
            }

            @Override
            public void setValue(View v, float value) {
                v.setTranslationY(value + glassScrollShift);
            }
        });
        for (SpringAnimation s : new SpringAnimation[]{springX, springY}) {
            if (reducedMotion) {
                Motion.reduce(s);
            } else if (!focusOvershoot) {
                s.setSpring(new SpringForce().setStiffness(advancedEffects ? 520f : 440f).setDampingRatio(1f));
            } else {
                s.setSpring(new SpringForce().setStiffness(advancedEffects ? 320f : 260f)
                        .setDampingRatio(advancedEffects ? 0.76f : 0.58f));
            }
        }

        btnInputs = findViewById(R.id.btnInputs);
        View btnSettings = findViewById(R.id.btnSettings);
        btnInputs.setOnClickListener(v -> showInputs());
        btnWifi.setOnClickListener(v -> openNetworkPill());
        if (btnVpn != null) btnVpn.setOnClickListener(v -> openVpnPill());
        btnWifi.setOnLongClickListener(v -> {
            open(systemIntent(Settings.ACTION_WIFI_SETTINGS));
            return true;
        });
        launcherSettingsButton = cfg.launcherSettingsButton;
        if (launcherSettingsButton) {
            ((TextView) btnSettings).setText(R.string.settings);
            ((TextView) btnSettings).setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_home_settings_pill, 0, 0, 0);
        }
        btnSettings.setOnClickListener(v -> {
            if (launcherSettingsButton) startActivityForResult(
                    new Intent(this, LauncherSettingsActivity.class), LAUNCHER_SETTINGS_REQUEST);
            else open(systemIntent(Settings.ACTION_SETTINGS));
        });
        btnReorder = findViewById(R.id.btnReorder);
        btnReorder.setOnClickListener(v -> toggleReorder());
        btnReorder.setVisibility(cfg.reorderButton ? View.VISIBLE : View.GONE);
        if (!cfg.showNetworkPill) btnWifi.setVisibility(View.GONE);
        showInputsPill = cfg.showInputsPill;
        showInputsMenuRow = cfg.showInputsPill;
        btnLibraryTop = findViewById(R.id.btnLibraryTop);
        if (btnLibraryTop != null) {
            btnLibraryTop.setOnClickListener(v -> {
                onLibraryRequested();
                libraryFromTopBar = true;
            });
            btnLibraryTop.setVisibility(cfg.libraryButton && cfg.appLibrary ? View.VISIBLE : View.GONE);
        }
        addTopBarApps(cfg.topBarApps, cfg.launchActions);
        iconOnlyButtons = cfg.iconOnlyButtons;
        topMenu = cfg.topMenu;
        wifiIconOnly = iconOnlyButtons && cfg.wifiLabelWidth <= 0;
        if (cfg.wifiStatusColor) {
            wifiPlainTint = btnWifi.getCompoundDrawableTintList();
            wifiOnlineTint = getColorStateList(R.color.pill_icon_online);
            if (cfg.wifiStatusWarnings) {
                wifiNoInternetTint = getColorStateList(R.color.pill_icon_no_internet);
                wifiOfflineTint = getColorStateList(R.color.pill_icon_offline);
            }
        }
        if (cfg.topMenu) {
            showInputsPill = false;
            btnInputs.setVisibility(View.GONE);
            btnWifi.setVisibility(View.GONE);
            ((TextView) btnSettings).setText(R.string.settings);
            ((TextView) btnSettings).setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_settings, 0, 0, 0);
            if (!iconOnlyButtons) makeIconOnly((TextView) btnSettings);
            btnSettings.setOnClickListener(v -> showTopMenu());
            LinearLayout topButtons = findViewById(R.id.topButtons);
            RelativeLayout.LayoutParams tlp = (RelativeLayout.LayoutParams) topButtons.getLayoutParams();
            tlp.addRule(RelativeLayout.ALIGN_TOP, R.id.leftBlock);
            tlp.bottomMargin = 0;
            topButtons.setLayoutParams(tlp);
            topButtons.setGravity(Gravity.CENTER_VERTICAL);
        }
        if (iconOnlyButtons) {
            if (cfg.wifiLabelWidth > 0) btnWifi.setMaxWidth(Math.round(cfg.wifiLabelWidth * density));
            else makeIconOnly(btnWifi);
            makeIconOnly((TextView) btnSettings);
        }
        if (cfg.iconOnlyInputs) makeIconOnly((TextView) btnInputs);
        iconOnlyVpn = vpnPill && cfg.iconOnlyVpn;
        if (iconOnlyVpn && btnVpn != null) {
            vpnPlainBackground = btnVpn.getBackground().getConstantState();
            vpnPlainInk = btnVpn.getCompoundDrawableTintList();
            makeIconOnly(btnVpn);
        }
        btnSettings.setOnLongClickListener(v -> {
            showSettingsMenu();
            return true;
        });

        boolean rtlMenuBar = getResources().getBoolean(R.bool.rtl_menu_bar);
        View.OnKeyListener pillKeys = (v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) return true;
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (trendingSection != null && trendingSection.getVisibility() == View.VISIBLE) {
                    if (v.getId() == R.id.btnSettings && btnDrawerHub != null) {
                        btnDrawerHub.requestFocus();
                    } else {
                        focusActiveTrendingTab();
                    }
                    return true;
                }
                focusTile(singleRow ? lastFocused : lastFocused % COLUMNS);
                return true;
            }
            int firstButton = btnInputs.getVisibility() == View.VISIBLE ? R.id.btnInputs : firstTopButton().getId();
            int leftButton = rtlMenuBar ? R.id.btnSettings : firstButton;
            int rightButton = rtlMenuBar ? firstButton : R.id.btnSettings;
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) return v.getId() == leftButton;
            return keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && v.getId() == rightButton;
        };
        btnInputs.setOnKeyListener(pillKeys);
        btnWifi.setOnKeyListener(pillKeys);
        if (btnVpn != null) btnVpn.setOnKeyListener(pillKeys);
        btnSettings.setOnKeyListener(pillKeys);
        btnReorder.setOnKeyListener(pillKeys);
        if (btnLibraryTop != null) btnLibraryTop.setOnKeyListener(pillKeys);
        for (View button : topAppButtons) button.setOnKeyListener(pillKeys);
        if (advancedEffects) {
            List<View> pills = new ArrayList<>(Arrays.asList(btnInputs, btnWifi, btnReorder, btnSettings));
            if (btnVpn != null) pills.add(btnVpn);
            if (btnLibraryTop != null) pills.add(btnLibraryTop);
            pills.addAll(topAppButtons);
            for (View button : pills) {
                button.setOnFocusChangeListener((view, focused) -> view.animate()
                        .scaleX(focused ? 1.04f : 1f).scaleY(focused ? 1.04f : 1f)
                        .setDuration(reducedMotion ? Motion.REDUCED_MS : 160).start());
            }
        }
        if (festive) applyFestiveSkin((TextView) btnInputs, (TextView) btnSettings);
        applyDynamicTopBarTheme(MaterialThemeHelper.getPalette(this));

        getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener(glassFocusListener);

        packageFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        packageFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packageFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packageFilter.addDataScheme("package");
        timeFilter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageReceiver, packageFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(packageReceiver, packageFilter);
        }
        if (openOnStartOnWake) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(wakeReceiver, new IntentFilter(Intent.ACTION_SCREEN_ON), Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(wakeReceiver, new IntentFilter(Intent.ACTION_SCREEN_ON));
            }
        }
        try {
            IntentFilter btFilter = new IntentFilter();
            btFilter.addAction(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            btFilter.addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(btQuietReceiver, btFilter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(btQuietReceiver, btFilter);
            }
            btQuietRegistered = true;
        } catch (Throwable ignored) {
        }
        usbAppsReceiver = FirmwareHandoverHelper.registerExternalStorageAppsReceiver(this, () -> {
            reloadApps(false);
            if (appLibrary != null) appLibrary.refresh();
        });

        ConnectivityManager cm = getApplicationContext().getSystemService(ConnectivityManager.class);
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim != null) tim.registerCallback(inputCallback, handler);
        if (cm != null) {
            cm.registerDefaultNetworkCallback(networkCallback);
            cm.registerNetworkCallback(new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build(), vpnCallback);
        }
        if (savedInstanceState == null && !openLauncherSettingsIfAsked(getIntent()) && !openLibraryIfAsked(getIntent())) {
            openInputsIfAsked(getIntent());
        }
    }

    private void applyViewInputsHandler(boolean on) {
        ComponentName handlerComp = new ComponentName(this, InputsRequestActivity.class);
        PackageManager pm = getPackageManager();
        int want = on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        if (pm.getComponentEnabledSetting(handlerComp) != want) {
            pm.setComponentEnabledSetting(handlerComp, want, PackageManager.DONT_KILL_APP);
        }
    }

    private boolean openInputsIfAsked(Intent intent) {
        if (intent == null || !ACTION_VIEW_INPUTS.equals(intent.getAction())) return false;
        setIntent(new Intent(Intent.ACTION_MAIN));
        View anchor = topMenu ? findViewById(R.id.btnSettings) : btnInputs;
        if (anchor.getVisibility() != View.VISIBLE) return true;
        if (anchor.isLaidOut()) {
            anchor.post(() -> {
                if (isFinishing() || anchor.getVisibility() != View.VISIBLE) return;
                anchor.requestFocus();
                showInputs();
            });
            return true;
        }
        anchor.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                anchor.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                anchor.post(() -> {
                    if (isFinishing() || anchor.getVisibility() != View.VISIBLE) return;
                    anchor.requestFocus();
                    showInputs();
                });
            }
        });
        return true;
    }

    private boolean openLibraryIfAsked(Intent intent) {
        if (intent == null || !ACTION_APP_LIBRARY.equals(intent.getAction())) return false;
        setIntent(new Intent(Intent.ACTION_MAIN));
        if (!appLibraryEnabled) return true;
        getWindow().getDecorView().post(() -> {
            if (!isFinishing() && !isDestroyed()) onLibraryRequested();
        });
        return true;
    }

    private boolean openLauncherSettingsIfAsked(Intent intent) {
        if (intent == null) return false;
        if ("com.gathin.tvhome.action.OPEN_DRAWER".equals(intent.getAction())) {
            setIntent(new Intent(Intent.ACTION_MAIN));
            handler.post(this::showFmtvDrawerDialog);
            return true;
        }
        if (!ACTION_LAUNCHER_SETTINGS.equals(intent.getAction())) return false;
        setIntent(new Intent(Intent.ACTION_MAIN));
        startActivityForResult(new Intent(this, LauncherSettingsActivity.class), LAUNCHER_SETTINGS_REQUEST);
        return true;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (openLauncherSettingsIfAsked(intent)) return;
        if (openLibraryIfAsked(intent)) return;
        if (openInputsIfAsked(intent)) return;
        if (intent == null || !intent.hasCategory(Intent.CATEGORY_HOME)) return;
        if (gameDay != null && !stopped) gameDay.read();
        grid.scrollToPosition(0);
        lastFocused = 0;
        lastFocusedKey = adapter.getItemCount() > 0 ? adapter.keyAt(0) : null;
        if (stopped) {
            tileRefresh.onHomeAgain();
        } else {
            grid.post(() -> focusTile(0));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        stopped = false;
        started = true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeReceiver, timeFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(timeReceiver, timeFilter);
        }
        updateClockVisibility();
        clockRefresh.start();
        tileRefresh.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        ThemeGallery.setActiveActivity(this);
        if (festive != festival.active(LocalDate.now())) {
            recreate();
            return;
        }
        if (Config.settingsChanged(settingsRevision, settingsRevision())) {
            recreate();
            return;
        }
        restartIdleClock();
        promptsPaused = false;
        if (grid.getAdapter() == null) grid.setAdapter(adapter);
        switch (tileRefresh.onResume(packagesChangedSinceRebuild())) {
            case REBUILD:
                tilesReady = false;
                reloadApps(true);
                break;
            case REFOCUS:
                tilesReady = false;
                reloadApps(true, false, false);
                break;
            default:
                break;
        }
        if (openLiveTvAfterBoot()) return;
        FreeMyTvRepository.get(this).addListener(this);
        FreeMyTvRepository.get(this).refreshIfNeeded();
        updateTrendingVisibility();
        bindTrendingPicks();
        applyMaterialTheme();
        updateNightModeFilter();
        PhoneCompanionServer.attach(this);
        updateGreeting();
        updatePanel();
        if (cinematic && heroMeta != null && lastFocused >= 0 && lastFocused < adapter.appCount()) {
            updateHeroMeta(lastFocused);
        }
        if (pillsShown) {
            refreshPillsAfterNextDraw();
        } else {
            updateWifiLabel();
            updateInputsButton();
            pillsShown = true;
        }
        updateM3StatusLine();
        if (showStats) startStats();
        if (gameDay != null) gameDay.start();
        sky.update();
        if (hasThemeWallpapers) wallpaperPlayer.start();
        handler.postDelayed(minuteTick, MINUTE_MS);
        if (festive && lamp != null) {
            lamp.start();
            LocalDate today = LocalDate.now();
            if (!reducedMotion && !today.equals(lastPetalShower)) {
                lastPetalShower = today;
                handler.postDelayed(this::playPetalShower, 450);
            }
        }
    }

    private long settingsRevision() {
        return getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE).getLong(Config.SETTINGS_REVISION_KEY, 0);
    }

    void syncSettingsRevision() {
        settingsRevision = settingsRevision();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == LAUNCHER_SETTINGS_REQUEST && data != null
                && data.getBooleanExtra("open_theme_gallery", false)) {
            syncSettingsRevision();
            handler.post(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    ThemeGallery.showThemeGalleryDialog(this);
                }
            });
            return;
        }
        if (requestCode == LAUNCHER_SETTINGS_REQUEST && resultCode == RESULT_OK
                && data != null && data.getBooleanExtra(LauncherSettingsActivity.EXTRA_REORDER, false)) {
            getIntent().putExtra(LauncherSettingsActivity.EXTRA_REORDER, true);
            settingsRecreationPending = true;
            settingsRevision = settingsRevision();
            recreate();
        } else if (requestCode == LAUNCHER_SETTINGS_REQUEST && resultCode == RESULT_OK) {
            recreate();
        }
    }

    private void startPendingSettingsReorder() {
        if (settingsRecreationPending || !tilesReady || !hasWindowFocus() || isFinishing()
                || !getIntent().getBooleanExtra(LauncherSettingsActivity.EXTRA_REORDER, false)) return;
        getIntent().removeExtra(LauncherSettingsActivity.EXTRA_REORDER);
        toggleReorder();
    }

    private void reloadApps(boolean animate) {
        reloadApps(animate, true);
    }

    private void reloadApps(boolean animate, boolean rebuild) {
        reloadApps(animate, rebuild, true);
    }

    private void reloadApps(boolean animate, boolean rebuild, boolean entrance) {
        cancelPendingFocusScroll();
        RecyclerView.ViewHolder footer = grid.findViewHolderForAdapterPosition(adapter.appCount());
        final boolean restoreLibrary = adapter.isLibraryAt(adapter.appCount()) && footer != null
                && footer.itemView.findViewById(R.id.btnLibrary) != null
                && footer.itemView.findViewById(R.id.btnLibrary).hasFocus();
        final String returnKey = lastFocusedKey;
        final int returnSlot = lastFocused;
        final boolean restoreFocus = appLibrary == null && (animate || grid.hasFocus());
        if (restoreFocus) {
            glassShown = false;
            glass.setAlpha(0f);
            heroShown = false;
            hero.setAlpha(0f);
            ambient.setAlpha(0f);
            heroArt.animate().cancel();
            heroArt.setAlpha(0f);
        }
        if (rebuild) reloadTiles();
        if (animate && entrance && animations && !reducedMotion) {
            grid.scheduleLayoutAnimation();
            if (!rebuild) grid.invalidate();
        }

        if (restoreFocus) {
            if (restoreLibrary) grid.post(this::focusLibrary);
            else restoreFocus();
        } else {
            int pos = adapter.positionOf(returnKey);
            lastFocused = Math.max(0, Math.min(pos >= 0 ? pos : returnSlot, adapter.appCount() - 1));
            lastFocusedKey = adapter.keyAt(lastFocused);
            if (pos < 0) hideHero();
            tilesReady = true;
            startPendingSettingsReorder();
            showCardPrompt();
        }
    }

    private boolean packagesChangedSinceRebuild() {
        ChangedPackages changed = getPackageManager().getChangedPackages(packageSequence);
        return changed != null && !changed.getPackageNames().isEmpty();
    }

    private int currentPackageSequence(int since) {
        ChangedPackages changed = getPackageManager().getChangedPackages(since);
        return changed != null ? changed.getSequenceNumber() : since;
    }

    private void reloadTiles() {
        if (reordering) endReorder();
        final String returnKey = lastFocusedKey;
        final int returnSlot = lastFocused;
        final List<Cards.Card> none = Collections.emptyList();
        heroArtCache.clear();
        heroArtKey = null;
        final List<ResolveInfo> leanback = getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0);
        cards = moduleCards ? CardFeature.run(() -> Cards.discover(this, hiddenApps,
                () -> Cards.load(Cards.storeFile(this)), leanback), none) : none;
        adapter.reload(cards.isEmpty() ? none : CardFeature.run(() -> Cards.shown(cards), none), leanback);
        lastFocusedKey = returnKey;
        lastFocused = returnSlot;
        packageSequence = currentPackageSequence(packageSequence);
    }

    private void restoreFocus() {
        final boolean returnToLibrary = libraryFocusPending;
        final String returnKey = lastFocusedKey;
        final int returnSlot = lastFocused;
        grid.post(() -> {
            int pos = adapter.positionOf(returnKey);
            if (returnToLibrary || libraryFocusPending) focusLibrary();
            else focusTile(pos >= 0 ? pos : returnSlot);
            tilesReady = true;
            startPendingSettingsReorder();
            showCardPrompt();
        });
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        restartIdleClock();
    }

    private void restartIdleClock() {
        root.removeCallbacks(showIdleClock);
        if (resumed && idleClockMs > 0) root.postDelayed(showIdleClock, idleClockMs);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        RemoteKeys.release(this);
        cancelHoldOk();
        root.removeCallbacks(showIdleClock);
        endReorder();
        wallpaperPlayer.stop();
        stopAmbientAnimation();
        hero.animate().cancel();
        ambient.animate().cancel();
        heroArt.animate().cancel();
        handler.removeCallbacks(minuteTick);
        handler.removeCallbacks(openWhenOnline);
        startPending = null;
        stopStats();
        if (gameDay != null) gameDay.stop();
        handler.removeCallbacks(turnTick);
        if (lamp != null) lamp.stop();
        cancelPendingFocusScroll();
        if (cardPrompt != null) cardPrompt.dismiss();
        if (fmtvDrawerDialog != null && fmtvDrawerDialog.isShowing()) fmtvDrawerDialog.dismiss();
        if (pickDetailsDialog != null && pickDetailsDialog.isShowing()) pickDetailsDialog.dismiss();
        if (appLibrary != null) appLibrary.close();
        if (openPopup != null) openPopup.dismiss();
        FreeMyTvRepository.get(this).removeListener(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        started = false;
        unregisterReceiver(timeReceiver);
        clockRefresh.stop();
        handler.removeCallbacks(clockCheck);
        stopped = true;
        tileRefresh.onStop();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        MaterialThemeHelper.invalidateWallpaperCache();
        if (!MemoryTrimPolicy.shouldRelease(level, started)) return;
        adapter.clear();
        grid.setAdapter(null);
        grid.getRecycledViewPool().clear();
        heroArtCache.clear();
        heroArtKey = null;
        currentWallpaperKey = null;
        if (wallpaperBack != null) wallpaperBack.setImageDrawable(null);
        if (wallpaperFront != null) {
            wallpaperFront.animate().cancel();
            wallpaperFront.setImageDrawable(null);
            wallpaperFront.setVisibility(View.GONE);
        }
        wallpaperPlayer.releaseForMemoryPressure();
        tileRefresh.invalidate();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            startPendingSettingsReorder();
            if (libraryFocusPending && appLibrary == null) focusLibrary();
            showCardPrompt();
        } else {
            cancelHoldOk();
        }
    }

    private final ViewTreeObserver.OnGlobalFocusChangeListener glassFocusListener = (oldF, newF) -> {
        boolean onTile = newF != null && newF.getId() == R.id.card;
        if (!onTile) hideGlass();
    };

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(sleepCheckTick);
        ViewTreeObserver tree = getWindow().getDecorView().getViewTreeObserver();
        if (tree.isAlive()) tree.removeOnGlobalFocusChangeListener(glassFocusListener);
        RemoteKeys.release(this);
        cancelHoldOk();
        if (gameDay != null) gameDay.shutdown();
        unregisterReceiver(packageReceiver);
        if (openOnStartOnWake) unregisterReceiver(wakeReceiver);
        if (btQuietRegistered) {
            try {
                unregisterReceiver(btQuietReceiver);
            } catch (Throwable ignored) {
            }
            btQuietRegistered = false;
        }
        if (usbAppsReceiver != null) {
            try {
                unregisterReceiver(usbAppsReceiver);
            } catch (Throwable ignored) {
            }
            usbAppsReceiver = null;
        }
        wallpaperPlayer.close();
        ConnectivityManager cm = getApplicationContext().getSystemService(ConnectivityManager.class);
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim != null) tim.unregisterCallback(inputCallback);
        if (cm != null) {
            cm.unregisterNetworkCallback(networkCallback);
            cm.unregisterNetworkCallback(vpnCallback);
        }
    }

    private boolean handleSettingsKey(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == 192) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                SmartTvFeatures.handleMultiTapMiKey(this);
            }
            return true;
        }
        String mapped = homeAppKeys.get(code);
        if (mapped != null && code < 1000) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                RemoteKeys.launch(this, mapped);
            }
            return true;
        }
        for (int c : settingsKeycodes) {
            if (code != c) continue;
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                Intent settings = settingsKeyPanel ? new Intent(this, QuickSettingsActivity.class)
                        : systemIntent(Settings.ACTION_SETTINGS);
                if (settingsKeyClearTask && !settingsKeyPanel) settings.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
                open(settings);
            }
            return true;
        }
        return false;
    }

    // ---- reorder ---------------------------------------------------------------------------------

    private static final int REORDER_ACCENT = 0xFF6EC1FF;

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (homeIgnoreChannelKeys && RemoteKeys.isChannelKey(event.getKeyCode())) return true;
        if (resumed && event.getKeyCode() >= 1000 && RemoteKeys.handle(this, event, homeAppKeys.get(event.getKeyCode()),
                homeHoldAppKeys.get(event.getKeyCode()))) return true;
        if (handleSettingsKey(event)) return true;
        if (holdOk(event)) return true;
        if (tileMenuEnabled && !reordering && openPopup == null && cardPrompt == null
                && event.getKeyCode() == KeyEvent.KEYCODE_MENU) {
            int position = focusedTilePosition();
            if (position >= 0 && position < adapter.appCount()
                    && !getPackageName().equals(adapter.packageAt(position))) {
                if (RemoteKeys.menuReleased(event.getAction(), event.getFlags())) {
                    onTileLongPress(position, getCurrentFocus());
                }
                return true;
            }
        }
        if (!reordering) return super.dispatchKeyEvent(event);
        if (dockEditing) return dispatchDockEdit(event);
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        int code = event.getKeyCode();
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean back = code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE;
        if (movingKey != null) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (down) moveBy(code);
                    return true;
                default:
                    if (ok || back) {
                        if (!down) {
                            if (singleTileMove) endReorder();
                            else drop();
                        }
                        return true;
                    }
                    return super.dispatchKeyEvent(event);
            }
        }
        if (back) {
            if (!down) endReorder();
            return true;
        }
        int pos = focusedTilePosition();
        View focus = getCurrentFocus();
        if (ok && focus != null && focus.getId() == R.id.btnLibrary) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                endReorder();
                onLibraryRequested();
            }
            return true;
        }
        if (ok && grid.hasFocus()) {
            if (!down && pos >= 0) pickUp(pos);
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private int focusedTilePosition() {
        View f = getCurrentFocus();
        if (f == null || f.getId() != R.id.card || !(f.getParent() instanceof View)) return -1;
        return grid.getChildAdapterPosition((View) f.getParent());
    }

    private void toggleReorder() {
        if (reordering) {
            endReorder();
            return;
        }
        if (!beginReorder()) return;
        focusTile(Math.max(0, Math.min(lastFocused, adapter.movableCount() - 1)));
        Toast.makeText(this, R.string.reorder_hint, Toast.LENGTH_LONG).show();
    }

    private boolean beginReorder() {
        if (adapter.movableCount() < 2) return false;
        dockInSession = new HashSet<>();
        dockedAtStart = adapter.dockFilled();
        for (int i = 0; i < Math.min(dockedAtStart, adapter.movableCount()); i++) dockInSession.add(adapter.keyAt(i));
        adapter.setReordering(true);
        if (adapter.hasEmptySlots()) reloadTiles();
        reordering = true;
        singleTileMove = false;
        orderAtStart = adapter.movableKeys();
        glass.setAccent(REORDER_ACCENT);
        btnReorder.setActivated(true);
        return true;
    }

    private void startDockEdit() {
        if (reordering) endReorder();
        if (!beginReorder()) return;
        dockEditing = true;
        dockEditSlot = -1;
        focusTile(0);
        Toast.makeText(this, R.string.dock_edit_hint, Toast.LENGTH_LONG).show();
    }

    private boolean dispatchDockEdit(KeyEvent event) {
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        int code = event.getKeyCode();
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean back = code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE;
        if (back) {
            if (!down) {
                if (dockEditAppKey != null) {
                    endReorder();
                } else if (dockEditSlot >= 0) {
                    int slot = dockEditSlot;
                    dockEditSlot = -1;
                    dimOthers();
                    focusTile(slot);
                } else {
                    endReorder();
                }
            }
            return true;
        }
        int pos = focusedTilePosition();
        if (ok && pos >= 0) {
            if (!down) {
                int n = adapter.movableCount();
                if (dockEditAppKey != null) {
                    if (pos < Math.min(COLUMNS, n)) {
                        int from = adapter.positionOf(dockEditAppKey);
                        if (from >= 0) swapIntoDock(pos, from);
                        else endReorder();
                    }
                } else if (dockEditSlot < 0) {
                    if (pos < Math.min(COLUMNS, n)) {
                        dockEditSlot = pos;
                        dimOthers();
                        focusTile(Math.min(COLUMNS, n - 1));
                        Toast.makeText(this, R.string.dock_edit_pick_app, Toast.LENGTH_LONG).show();
                    }
                } else if (pos < n) {
                    swapIntoDock(dockEditSlot, pos);
                }
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void startDockEditFor(String key, boolean inDock) {
        if (reordering) endReorder();
        if (!beginReorder()) return;
        dockEditing = true;
        int pos = adapter.positionOf(key);
        int n = adapter.movableCount();
        if (pos < 0) {
            endReorder();
        } else if (inDock) {
            dockEditSlot = pos;
            dimOthers();
            focusTile(Math.min(COLUMNS, n - 1));
            Toast.makeText(this, R.string.dock_edit_pick_app, Toast.LENGTH_LONG).show();
        } else {
            dockEditAppKey = key;
            focusTile(0);
            Toast.makeText(this, R.string.dock_edit_pick_place, Toast.LENGTH_LONG).show();
        }
    }

    private void swapIntoDock(int slot, int pos) {
        String slotKey = adapter.keyAt(slot);
        if (pos != slot) {
            keepScroll(() -> {
                adapter.move(pos, slot);
                adapter.move(adapter.positionOf(slotKey), pos);
            });
            if (pos >= COLUMNS) dockInSession.remove(slotKey);
        }
        dockInSession.add(adapter.keyAt(slot));
        endReorder();
        refocusAfterLayout(slot);
    }

    private void pickUp(int pos) {
        if (pos >= adapter.movableCount()) return;
        movingKey = adapter.keyAt(pos);
        dimOthers();
    }

    private void drop() {
        movingKey = null;
        dimOthers();
    }

    private void dimOthers() {
        for (int i = 0; i < grid.getChildCount(); i++) {
            View item = grid.getChildAt(i);
            item.setAlpha(tileAlpha(grid.getChildAdapterPosition(item)));
        }
    }

    private float tileAlpha(int pos) {
        if (movingKey != null) {
            return pos != RecyclerView.NO_POSITION && movingKey.equals(adapter.keyAt(pos)) ? 1f : 0.45f;
        }
        if (dockEditSlot >= 0 && pos >= 0 && pos < COLUMNS && pos != dockEditSlot) return 0.45f;
        if (reordering) return 0.45f;
        return 1f;
    }

    private void endReorder() {
        if (!reordering) return;
        dockEditing = false;
        dockEditSlot = -1;
        dockEditAppKey = null;
        singleTileMove = false;
        drop();
        reordering = false;
        dimOthers();
        adapter.setReordering(false);
        glass.setAccent(festive ? festival.accentColor() : 0);
        btnReorder.setActivated(false);
        List<String> keys = adapter.movableKeys();
        List<String> before = orderAtStart;
        orderAtStart = null;
        int docked = -1;
        if (fillDockLeavesSlots) {
            docked = DockSlots.dockCount(keys, COLUMNS, dockInSession);
            keys = DockSlots.dockFirst(keys, COLUMNS, dockInSession);
        }
        dockInSession = null;
        if (!keys.equals(before) || (fillDockLeavesSlots && docked != dockedAtStart)) {
            Order order = new Order(Order.dockKey(dockApps), keys, docked);
            if (Order.save(Order.file(this), order)) {
                adapter.setSavedOrder(Order.ranks(order, dockApps), Order.docked(order, dockApps));
            } else {
                Toast.makeText(this, R.string.reorder_not_saved, Toast.LENGTH_SHORT).show();
            }
        }
        if (fillDockLeavesSlots) reloadTiles();
    }

    private void moveBy(int keyCode) {
        int from = adapter.positionOf(movingKey);
        int n = adapter.movableCount();
        if (from < 0 || from >= n) {
            drop();
            return;
        }
        if (singleRow && (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN)) return;
        int to;
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) to = rtlAppGrid ? from + 1 : from - 1;
        else if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) to = rtlAppGrid ? from - 1 : from + 1;
        else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) to = from - COLUMNS;
        else if (from + COLUMNS < n) to = from + COLUMNS;
        else to = from / COLUMNS < (n - 1) / COLUMNS ? n - 1 : from;
        if (to < 0 || to >= n || to == from) return;
        keepScroll(() -> adapter.move(from, to));
        if (to < COLUMNS) dockInSession.add(movingKey);
        else dockInSession.remove(movingKey);
        refocusAfterLayout(to);
    }

    private void keepScroll(Runnable change) {
        GridLayoutManager lm = (GridLayoutManager) grid.getLayoutManager();
        int first = lm.findFirstVisibleItemPosition();
        View firstView = first != RecyclerView.NO_POSITION ? lm.findViewByPosition(first) : null;
        int offset = firstView == null ? 0
                : singleRow && rtlAppGrid ? grid.getWidth() - grid.getPaddingRight() - lm.getDecoratedRight(firstView)
                : singleRow ? lm.getDecoratedLeft(firstView) - grid.getPaddingLeft()
                : lm.getDecoratedTop(firstView) - grid.getPaddingTop();
        change.run();
        if (firstView != null) lm.scrollToPositionWithOffset(first, offset);
    }

    private void refocusAfterLayout(int pos) {
        grid.postOnAnimation(new Runnable() {
            int frames;

            @Override
            public void run() {
                if ((grid.hasPendingAdapterUpdates() || grid.isLayoutRequested()) && ++frames < 10) {
                    grid.postOnAnimation(this);
                    return;
                }
                focusTile(pos);
                dimOthers();
            }
        });
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (backOpensClock) startActivity(new Intent(this, ClockActivity.class));
    }

    // ---- glass highlight -------------------------------------------------------------------------

    @Override
    public void onLibraryRequested() {
        if (appLibrary != null) appLibrary.close();
        if (openPopup != null) openPopup.dismiss();
        libraryFocusPending = false;
        libraryFromTopBar = false;
        libraryFromVpnPill = false;
        appLibrary = new AppLibraryDialog(this, animations, reducedMotion, appLibrarySelection, libraryOkOpens,
                adapter::containsPackage, () -> reloadApps(false), () -> {
            appLibrary = null;
            openPopup = null;
            if (libraryFromTopBar && btnLibraryTop != null) {
                libraryFromTopBar = false;
                btnLibraryTop.requestFocus();
                return;
            }
            boolean fromVpnPill = libraryFromVpnPill;
            libraryFromVpnPill = false;
            if (fromVpnPill && btnVpn != null && btnVpn.getVisibility() == View.VISIBLE) {
                btnVpn.requestFocus();
                return;
            }
            libraryFocusPending = true;
            grid.post(() -> {
                if (libraryFocusPending && appLibrary == null && hasWindowFocus() && !isFinishing()) focusLibrary();
            });
        }, libraryExcludedApps);
        openPopup = appLibrary.popup;
        appLibrary.show();
    }

    @Override
    public void onTileFocused(int position, View card) {
        lastFocused = position;
        lastFocusedKey = adapter.keyAt(position);
        if (card.getWidth() == 0) {
            card.post(() -> {
                if (card.isFocused() && card.getWidth() > 0) onTileFocused(position, card);
            });
            return;
        }
        Rect r = tileRect;
        r.set(0, 0, card.getWidth(), card.getHeight());
        root.offsetDescendantRectToMyCoords(card, r);
        float pad = 6f * density;
        float scale = adapter.focusScale();
        float w = card.getWidth() * scale + 2 * pad;
        float h = card.getHeight() * scale + 2 * pad;
        float x = r.exactCenterX() - w / 2f;
        boolean lifted = advancedEffects && !DockSlots.inDockRow(dockRow, singleRow, position, COLUMNS);
        float y = r.exactCenterY() - h / 2f - (lifted ? 4f * density : 0f);

        ViewGroup.LayoutParams lp = glass.getLayoutParams();
        if (lp.width != (int) w || lp.height != (int) h || card.getWidth() != glassCardW) {
            lp.width = (int) w;
            lp.height = (int) h;
            glass.setLayoutParams(lp);
            glass.setRadius(AppAdapter.cornerRadius(card.getWidth(), density) * scale);
        }
        glassCardW = card.getWidth();
        glassCardRect.set(r);
        glassTargetX = x;
        glassTargetY = y;
        boolean coloured = (appGlow || cinematic && !cinematicWhiteFocus && (singleRow || position < COLUMNS)) && !festive;
        int accent = coloured ? adapter.ambientColorAt(position) : 0;
        if ((cinematic || appGlow) && !festive && accent != glassAccent) {
            glassAccent = accent;
            glass.setAccent(accent);
        }
        if (!glassShown) {
            springX.cancel();
            springY.cancel();
            glass.setTranslationX(x);
            glass.setTranslationY(y);
            if (animations && !reducedMotion) glass.animate().alpha(1f).setDuration(180).start();
            else glass.setAlpha(1f);
            glassShown = true;
        } else if (!animations) {
            springX.cancel();
            springY.cancel();
            glass.setTranslationX(x);
            glass.setTranslationY(y);
        } else {
            springX.animateToFinalPosition(x - glassScrollShiftX);
            springY.animateToFinalPosition(y - glassScrollShift);
        }
        View item = (View) card.getParent();
        if (dockRow && (singleRow || position < COLUMNS)) {
            int decoratedTop = item.getTop() - (int) (6 * density);
            int dy = decoratedTop - grid.getPaddingTop();
            boolean scroll = !singleRow && Math.abs(dy) > (int) (8 * density);
            if (scroll) {
                if (!animations || reducedMotion) grid.scrollBy(0, dy);
                else grid.smoothScrollBy(0, dy);
            }
            if (trendingSection != null && trendingSection.getVisibility() == View.VISIBLE) {
                showGlowOnly(position);
            } else {
                showHero(position, scroll ? r.top - dy : r.top);
            }
        } else {
            showGlowOnly(position);
            revealRect.set(0, -(int) pad * 2, item.getWidth(), item.getHeight() + (int) pad);
            grid.requestChildRectangleOnScreen(item, revealRect, reducedMotion);
        }
    }

    private void refitGlass() {
        if (isDestroyed() || adapter.appCount() == 0 || libraryFocusPending) return;
        int pos = Math.max(0, Math.min(lastFocused, adapter.appCount() - 1));
        RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition(pos);
        View card = vh == null ? null : vh.itemView.findViewById(R.id.card);
        if (card == null || card.getWidth() <= 0 || !card.isFocused()) return;
        float pad = 6f * density;
        float scale = adapter.focusScale();
        int w = (int) (card.getWidth() * scale + 2 * pad);
        int h = (int) (card.getHeight() * scale + 2 * pad);
        Rect r = tileRect;
        r.set(0, 0, card.getWidth(), card.getHeight());
        root.offsetDescendantRectToMyCoords(card, r);
        if (!glassShown || card.getWidth() != glassCardW || glass.getWidth() != w || glass.getHeight() != h
                || !glassCardRect.equals(r)) {
            onTileFocused(pos, card);
        }
    }

    // ---- top shelf -------------------------------------------------------------------------------

    private void showHero(int position, float dockTopInRoot) {
        String label = adapter.labelAt(position);
        int color = adapter.ambientColorAt(position);
        float y = dockTopInRoot - 14 * density - 26 * density - hero.getHeight();
        boolean changed = !label.contentEquals(heroName.getText());
        if (cinematic && heroArtAlpha > 0f) showHeroArt(position);

        if (!animations || reducedMotion) {
            hero.animate().cancel();
            ambient.animate().cancel();
            fillHero(position, label);
            hero.setY(y);
            hero.setTranslationX(0f);
            hero.setAlpha(1f);
            if (ambientGlow) {
                setAmbient(color);
                ambient.setAlpha(ambientTargetAlpha());
            }
            heroShown = true;
            return;
        }

        float targetAmbient = ambientTargetAlpha();
        if (!heroShown) {
            stopAmbientAnimation();
            hero.animate().cancel();
            ambient.animate().cancel();
            fillHero(position, label);
            hero.setY(y);
            hero.setTranslationX(0f);
            hero.animate().alpha(1f).setDuration(260).start();
            if (ambientGlow) {
                setAmbient(color);
                ambient.animate().alpha(targetAmbient).setDuration(600).start();
            }
            heroShown = true;
        } else if (changed) {
            if (advancedEffects) hero.animate().cancel();
            hero.animate().alpha(0f).translationX(-12 * density).setDuration(120).withEndAction(() -> {
                fillHero(position, label);
                hero.setY(y);
                hero.setTranslationX(12 * density);
                hero.animate().alpha(1f).translationX(0f).setDuration(200).start();
            }).start();
            if (ambientGlow && advancedEffects) {
                transitionAmbient(color);
            } else if (ambientGlow && color != ambientColor && glowSnap) {
                ambient.animate().cancel();
                setAmbient(color);
                ambient.setAlpha(targetAmbient);
            } else if (ambientGlow && color != ambientColor) {
                float dip = Math.min(0.35f, targetAmbient * 0.5f);
                ambient.animate().alpha(dip).setDuration(200).withEndAction(() -> {
                    setAmbient(color);
                    ambient.animate().alpha(ambientTargetAlpha()).setDuration(500).start();
                }).start();
            }
        } else {
            hero.setY(y);
            if (hero.getAlpha() < 1f) hero.animate().alpha(1f).setDuration(260).start();
            if (ambientGlow && color == ambientColor && Math.abs(ambient.getAlpha() - targetAmbient) > 0.02f) {
                ambient.animate().alpha(targetAmbient).setDuration(600).start();
            }
        }
    }

    private void fillHero(int position, String label) {
        heroName.setText(label);
        if (!cinematic) return;
        updateHeroMeta(position);
        updateHeroDots(position);
    }

    private boolean isPhotoWallpaperActive() {
        if (hasThemeWallpapers) return true;
        String cur = MaterialThemeHelper.getCurrentPreset(this);
        return cur != null && (cur.startsWith("asset:") || cur.startsWith("file:"));
    }

    private float ambientTargetAlpha() {
        return isPhotoWallpaperActive() ? 0.28f : 1f;
    }

    private void updateHeroBackdrop() {
        boolean trendingOn = trendingSection != null && trendingSection.getVisibility() == View.VISIBLE;
        boolean photoActive = isPhotoWallpaperActive();
        boolean allowHeroOverlay = cinematic && !trendingOn && !photoActive;
        if (heroArt != null) {
            if (!allowHeroOverlay || heroArtAlpha <= 0f) {
                heroArt.animate().cancel();
                heroArt.setAlpha(0f);
                heroArt.setVisibility(View.GONE);
            } else {
                heroArt.setVisibility(View.VISIBLE);
            }
        }
        if (heroScrim != null) {
            if (!allowHeroOverlay || cinematicScrimPercent <= 0) {
                heroScrim.setVisibility(View.GONE);
            } else {
                Drawable shade = heroScrim.getBackground();
                if (shade == null) {
                    shade = scrimDrawable();
                    heroScrim.setBackground(shade);
                }
                shade.setAlpha(cinematicScrimPercent * 255 / 100);
                heroScrim.setVisibility(View.VISIBLE);
            }
        }
        if (ambient != null && ambientGlow && ambient.getAlpha() > 0f) {
            float cap = ambientTargetAlpha();
            if (ambient.getAlpha() > cap) {
                ambient.setAlpha(cap);
            }
        }
    }

    private void setUpCinematicShelf(int scrimPercent) {
        cinematicScrimPercent = scrimPercent;
        heroName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 68f);
        heroName.setLetterSpacing(-0.025f);
        heroMeta.setVisibility(View.INVISIBLE);
        heroDots.setVisibility(heroDotsShown ? View.VISIBLE : View.GONE);
        heroArt.forceHasOverlappingRendering(false);
        updateHeroBackdrop();
    }

    private Drawable scrimDrawable() {
        int w = 480, h = 270;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        boolean rtl = getResources().getBoolean(R.bool.rtl_menu_bar);
        Paint paint = new Paint();
        paint.setShader(new LinearGradient(rtl ? w : 0, 0, rtl ? 0 : w, 0,
                new int[]{0xD1060406, 0x59060406, 0x00060406}, new float[]{0f, 0.42f, 0.7f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x00060406, 0x00060406, 0xDB060406, 0xFF060406}, new float[]{0f, 0.28f, 0.58f, 0.76f},
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        BitmapDrawable scrim = new BitmapDrawable(getResources(), bmp);
        scrim.setGravity(Gravity.FILL);
        return scrim;
    }

    private void showHeroArt(int position) {
        boolean trendingOn = trendingSection != null && trendingSection.getVisibility() == View.VISIBLE;
        if (trendingOn || isPhotoWallpaperActive()) {
            heroArt.animate().cancel();
            heroArt.setAlpha(0f);
            heroArt.setVisibility(View.GONE);
            return;
        }
        String key = adapter.keyAt(position);
        if (key == null) return;
        heroArt.animate().cancel();
        if (key.equals(heroArtKey)) {
            fadeHeroArt(420);
            return;
        }
        Bitmap art = heroArtCache.get(key);
        if (art == null) {
            art = HeroArt.from(adapter.artworkAt(position));
            if (art != null) heroArtCache.put(key, art);
        }
        heroArtKey = key;
        final Bitmap next = art;
        if (!animations || reducedMotion || heroArt.getAlpha() == 0f) {
            heroArt.setImageBitmap(next);
            fadeHeroArt(600);
            return;
        }
        heroArt.animate().alpha(0f).setDuration(140).withEndAction(() -> {
            heroArt.setImageBitmap(next);
            heroArt.animate().alpha(heroArtAlpha).setDuration(420).start();
        }).start();
    }

    private void fadeHeroArt(int ms) {
        if (!animations) heroArt.setAlpha(heroArtAlpha);
        else heroArt.animate().alpha(heroArtAlpha).setDuration(reducedMotion ? Math.min(ms, Motion.REDUCED_MS) : ms).start();
    }

    private void updateHeroMeta(int position) {
        long when = LastOpened.get(this, adapter.packageAt(position));
        if (when <= 0) {
            heroMeta.setVisibility(View.INVISIBLE);
            return;
        }
        String rel = LastOpened.describe(this, when);
        String text = getString(R.string.last_opened, rel);
        SpannableString line = new SpannableString(text);
        int at = text.indexOf(rel);
        if (at >= 0) line.setSpan(new ForegroundColorSpan(0xFFFFFFFF), at, at + rel.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        heroMeta.setText(line);
        heroMeta.setVisibility(View.VISIBLE);
    }

    private void updateHeroDots(int position) {
        if (!heroDotsShown) return;
        int count = Math.min(adapter.dockFilled(), COLUMNS);
        heroDots.setVisibility(count > 1 ? View.VISIBLE : View.INVISIBLE);
        int activeDotColor = MaterialThemeHelper.getPalette(this).primaryAccent;
        if (heroDots.getChildCount() != count) {
            heroDots.removeAllViews();
            for (int i = 0; i < count; i++) {
                View dot = new View(this);
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(3 * density);
                dot.setBackground(bg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (6 * density), (int) (6 * density));
                if (i > 0) lp.leftMargin = (int) (6 * density);
                heroDots.addView(dot, lp);
            }
        }
        for (int i = 0; i < count; i++) {
            View dot = heroDots.getChildAt(rtlAppGrid ? count - 1 - i : i);
            boolean on = i == position;
            ((GradientDrawable) dot.getBackground()).setColor(on ? activeDotColor : 0x4DFFFFFF);
            ViewGroup.LayoutParams lp = dot.getLayoutParams();
            int w = (int) ((on ? 20 : 6) * density);
            if (lp.width != w) {
                lp.width = w;
                dot.setLayoutParams(lp);
            }
        }
    }

    private void setAmbient(int color) {
        if (color == ambientColor && ambient.getBackground() != null) return;
        ambientColor = color;
        BitmapDrawable glow = (BitmapDrawable) ambient.getBackground();
        if (glow == null) {
            int w = 480;
            int h = 270;
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            if (cinematic) {
                boolean rtl = getResources().getBoolean(R.bool.rtl_menu_bar);
                paint.setShader(new RadialGradient(
                        w * (rtl ? 0.20f : 0.80f), h * 0.06f, w * 0.78f,
                        new int[]{0xA6FFFFFF, 0x47FFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP));
            } else if (Config.GLOW_HORIZON.equals(glowStyle)) {
                paint.setShader(new LinearGradient(0, 0, 0, h * 0.75f,
                        new int[]{0x66FFFFFF, 0x24FFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.4f, 1f},
                        Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(new RadialGradient(
                        w * 0.5f, -h * 0.25f, w * 0.55f,
                        new int[]{0x40FFFFFF, 0x00FFFFFF},
                        null,
                        Shader.TileMode.CLAMP));
            } else {
                paint.setShader(new RadialGradient(
                        w * 0.32f, h * 0.42f, w * 0.62f,
                        new int[]{0x5CFFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.45f, 1f},
                        Shader.TileMode.CLAMP));
            }
            canvas.drawRect(0, 0, w, h, paint);
            glow = new BitmapDrawable(getResources(), bmp);
            glow.setGravity(Gravity.FILL);
            ambient.setBackground(glow);
        }
        glow.setTint(0xFF000000 | color);
    }

    private void transitionAmbient(int color) {
        stopAmbientAnimation();
        ambient.animate().cancel();
        float target = ambientTargetAlpha();
        if (color == ambientColor) {
            ambient.animate().alpha(target).setDuration(180).start();
            return;
        }
        ambient.animate().alpha(target).setDuration(180).start();
        ambientAnimator = ValueAnimator.ofObject(new ArgbEvaluator(), ambientColor, color);
        ambientAnimator.setDuration(360);
        ambientAnimator.addUpdateListener(animation -> setAmbient((int) animation.getAnimatedValue()));
        ambientAnimator.start();
    }

    private void stopAmbientAnimation() {
        if (ambientAnimator != null) {
            ambientAnimator.cancel();
            ambientAnimator = null;
        }
    }

    private void showGlowOnly(int position) {
        int color = adapter.ambientColorAt(position);
        stopAmbientAnimation();
        hero.animate().cancel();
        ambient.animate().cancel();
        hero.setAlpha(0f);
        heroArt.animate().cancel();
        heroArt.setAlpha(0f);
        heroShown = false;
        if (!ambientGlow) return;
        float target = ambientTargetAlpha();
        if (!animations || reducedMotion) {
            setAmbient(color);
            ambient.setAlpha(target);
            return;
        }
        if (color == ambientColor && ambient.getBackground() != null) {
            ambient.animate().alpha(target).setDuration(300).start();
            return;
        }
        if (glowSnap) {
            setAmbient(color);
            ambient.setAlpha(target);
            return;
        }
        float dip = Math.min(0.35f, target * 0.5f);
        ambient.animate().alpha(dip).setDuration(ambient.getAlpha() > dip ? 200 : 0).withEndAction(() -> {
            setAmbient(color);
            ambient.animate().alpha(ambientTargetAlpha()).setDuration(500).start();
        }).start();
    }

    private void hideHero() {
        if (!heroShown) return;
        stopAmbientAnimation();
        hero.animate().cancel();
        ambient.animate().cancel();
        heroArt.animate().cancel();
        heroShown = false;
        if (animations && !reducedMotion) {
            hero.animate().alpha(0f).setDuration(160).start();
            if (ambientGlow) ambient.animate().alpha(0f).setDuration(300).start();
            heroArt.animate().alpha(0f).setDuration(300).start();
        } else {
            hero.setAlpha(0f);
            ambient.setAlpha(0f);
            heroArt.setAlpha(0f);
        }
    }

    private void hideGlass() {
        if (!glassShown) return;
        glassShown = false;
        glass.animate().cancel();
        if (animations && !reducedMotion) glass.animate().alpha(0f).setDuration(160).start();
        else glass.setAlpha(0f);
    }

    // ---- optional system stats (config.xml show_stats) --------------------------------------------

    private HandlerThread statsThread;
    private volatile Handler statsBg;

    private void startStats() {
        if (statsThread != null) return;
        stats.setVisibility(View.VISIBLE);
        cpuTotalPrev = -1;
        idlePrev = -1;
        procStatDead = false;
        statsThread = new HandlerThread("stats");
        statsThread.start();
        Handler bg = new Handler(statsThread.getLooper());
        statsBg = bg;
        bg.post(new Runnable() {
            @Override
            public void run() {
                if (statsBg != bg) return;
                handler.post(() -> {
                    if (showStats && stats != null && statsBg == bg) updateM3StatusLine();
                });
                if (statsBg == bg) bg.postDelayed(this, STATS_MS);
            }
        });
    }

    private void stopStats() {
        if (statsThread == null) return;
        statsBg.removeCallbacksAndMessages(null);
        statsThread.quit();
        statsThread = null;
        statsBg = null;
        if (!showStats && MaterialThemeHelper.getSleepRemainingMinutes() <= 0) stats.setVisibility(View.GONE);
    }

    private static void appendStat(StringBuilder line, String part) {
        if (line.length() > 0) line.append("  ·  ");
        line.append(part);
    }

    private String readStatsLine() {
        int cpu = cpuPercent();
        if (cpu < 0) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "";
            }
            cpu = cpuPercent();
        }
        StringBuilder line = new StringBuilder();
        if (cpu >= 0) line.append(getString(R.string.stats_cpu, cpu));
        long[] mem = memUsedOfTotalMb();
        if (mem != null) appendStat(line, getString(R.string.stats_memory, mem[0], mem[1]));
        String free = formatGb(getResources(), Environment.getDataDirectory().getFreeSpace());
        if (!free.isEmpty()) appendStat(line, getString(R.string.stats_storage, free));
        return StatsText.forLocale(line.toString(), getResources().getConfiguration().getLocales().get(0));
    }

    private static final int CPU_UNREADABLE = -2;
    private long cpuTotalPrev = -1, cpuIdlePrev = -1;
    private boolean procStatDead;
    private long idlePrev = -1, wallPrev = -1;

    private int cpuPercent() {
        if (!procStatDead) {
            int fromStat = cpuFromProcStat();
            if (fromStat != CPU_UNREADABLE) return fromStat;
            procStatDead = true;
            idlePrev = -1;
        }
        return cpuFromIdle();
    }

    private int cpuFromProcStat() {
        String s = readFirstLine("/proc/stat");
        if (s == null || !s.startsWith("cpu")) return CPU_UNREADABLE;
        String[] t = s.trim().split("\\s+");
        if (t.length < 5) return CPU_UNREADABLE;
        try {
            long user = Long.parseLong(t[1]), nice = Long.parseLong(t[2]), sys = Long.parseLong(t[3]);
            long idle = Long.parseLong(t[4]);
            long iowait = t.length > 5 ? Long.parseLong(t[5]) : 0;
            long irq = t.length > 6 ? Long.parseLong(t[6]) : 0;
            long soft = t.length > 7 ? Long.parseLong(t[7]) : 0;
            long total = user + nice + sys + idle + iowait + irq + soft;
            long idleAll = idle + iowait;
            if (cpuTotalPrev < 0) {
                cpuTotalPrev = total;
                cpuIdlePrev = idleAll;
                return -1;
            }
            long dt = total - cpuTotalPrev, di = idleAll - cpuIdlePrev;
            cpuTotalPrev = total;
            cpuIdlePrev = idleAll;
            if (dt <= 0) return -1;
            int busy = (int) Math.round((dt - di) * 100.0 / dt);
            return Math.max(0, Math.min(100, busy));
        } catch (NumberFormatException e) {
            return CPU_UNREADABLE;
        }
    }

    private int cpuFromIdle() {
        long idle = 0;
        int cores = 0;
        for (int i = 0; i < 8; i++) {
            boolean any = false;
            for (int state = 0; state < 8; state++) {
                String t = readFirstLine("/sys/devices/system/cpu/cpu" + i
                        + "/cpuidle/state" + state + "/time");
                if (t == null) break;
                try {
                    idle += Long.parseLong(t.trim());
                    any = true;
                } catch (NumberFormatException e) {
                    break;
                }
            }
            if (!any) break;
            cores++;
        }
        if (cores == 0) return -1;
        long wall = SystemClock.elapsedRealtime() * 1000L;
        if (idlePrev < 0) {
            idlePrev = idle;
            wallPrev = wall;
            return -1;
        }
        long di = idle - idlePrev;
        long dw = (wall - wallPrev) * cores;
        idlePrev = idle;
        wallPrev = wall;
        if (dw <= 0) return -1;
        int busy = (int) Math.round((dw - di) * 100.0 / dw);
        return Math.max(0, Math.min(100, busy));
    }

    private long[] memUsedOfTotalMb() {
        java.util.List<String> lines = new java.util.ArrayList<>();
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader("/proc/meminfo"))) {
            for (String line; (line = r.readLine()) != null;) lines.add(line);
        } catch (IOException ignored) {
            return null;
        }
        return MemInfo.usedOfTotalMb(lines);
    }

    private static String readFirstLine(String path) {
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(path))) {
            return r.readLine();
        } catch (IOException e) {
            return null;
        }
    }

    private static String formatGb(Resources res, long bytes) {
        if (bytes <= 0) return "";
        double gb = bytes / (1024.0 * 1024 * 1024);
        return gb >= 10 ? res.getString(R.string.storage_gb_whole, gb)
                : res.getString(R.string.storage_gb_decimal, gb);
    }

    private static String formatGb(long bytes) {
        if (bytes <= 0) return "";
        double gb = bytes / (1024.0 * 1024 * 1024);
        return gb >= 10 ? String.format(Locale.US, "%.0f GB", gb)
                : String.format(Locale.US, "%.1f GB", gb);
    }

    // ---- navigation ------------------------------------------------------------------------------

    @Override
    public boolean onTileVerticalKey(int position, int keyCode) {
        int count = adapter.appCount();
        int target;
        if (singleRow) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                if (trendingSection != null && trendingSection.getVisibility() == View.VISIBLE) {
                    lastBillboardDockCol = position;
                    int cardIdx = mapDockColToBillboardCard(position);
                    if (pickCards[cardIdx] != null && pickCards[cardIdx].getVisibility() == View.VISIBLE) {
                        pickCards[cardIdx].requestFocus();
                        grid.playSoundEffect(SoundEffectConstants.NAVIGATION_UP);
                        return true;
                    }
                }
                return false;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) return true;
            boolean forward = rtlAppGrid ? keyCode == KeyEvent.KEYCODE_DPAD_LEFT : keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
            int last = adapter.focusablePosition(count - 1);
            if (forward && position >= last) {
                if (adapter.isLibraryAt(count)) focusLibrary();
                return true;
            }
            if (!forward && position == 0) return true;
            int singleTarget = forward ? position + 1 : position - 1;
            if (singleTarget >= 0 && singleTarget <= last) {
                focusTile(singleTarget);
                grid.playSoundEffect(keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                        ? SoundEffectConstants.NAVIGATION_LEFT : SoundEffectConstants.NAVIGATION_RIGHT);
                return true;
            }
            return false;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            boolean forward = rtlAppGrid ? keyCode == KeyEvent.KEYCODE_DPAD_LEFT : keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
            if (forward && position == adapter.focusablePosition(count - 1) && adapter.isLibraryAt(count)) {
                focusLibrary();
                return true;
            }
            int rowCount = position < COLUMNS ? Math.min(count, adapter.dockFilled()) : count;
            if (GridNavigation.atHorizontalEdge(position, rowCount, COLUMNS,
                    rtlAppGrid, keyCode == KeyEvent.KEYCODE_DPAD_LEFT)) {
                return true;
            }
            int horizTarget = forward ? position + 1 : position - 1;
            if (horizTarget >= 0 && horizTarget < rowCount) {
                focusTile(horizTarget);
                grid.playSoundEffect(keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                        ? SoundEffectConstants.NAVIGATION_LEFT : SoundEffectConstants.NAVIGATION_RIGHT);
                return true;
            }
            return false;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (position < COLUMNS) {
                if (trendingSection != null && trendingSection.getVisibility() == View.VISIBLE) {
                    lastBillboardDockCol = position;
                    int cardIdx = mapDockColToBillboardCard(position);
                    if (pickCards[cardIdx] != null && pickCards[cardIdx].getVisibility() == View.VISIBLE) {
                        pickCards[cardIdx].requestFocus();
                        grid.playSoundEffect(SoundEffectConstants.NAVIGATION_UP);
                        return true;
                    }
                }
                return false;
            }
            target = position - COLUMNS;
        } else {
            int lastRowStart = ((count - 1) / COLUMNS) * COLUMNS;
            if (position >= lastRowStart) {
                if (adapter.isLibraryAt(count)) focusLibrary();
                return true;
            }
            target = Math.min(position + COLUMNS, count - 1);
        }
        focusTile(target);
        grid.playSoundEffect(keyCode == KeyEvent.KEYCODE_DPAD_UP
                ? SoundEffectConstants.NAVIGATION_UP : SoundEffectConstants.NAVIGATION_DOWN);
        return true;
    }

    @Override
    public void onLibraryFocused() {
        libraryFocusPending = false;
        hideGlass();
        hideHero();
    }

    private void moveDateBelowClock() {
        View column = (View) findViewById(R.id.date).getParent();
        View clockRow = (View) findViewById(R.id.clock).getParent();
        LinearLayout clockColumn = (LinearLayout) clockRow.getParent();
        ((ViewGroup) column.getParent()).removeView(column);
        findViewById(R.id.clockDivider).setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(4 * density);
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            lp.gravity = Gravity.RIGHT;
            ((LinearLayout.LayoutParams) clockRow.getLayoutParams()).gravity = Gravity.RIGHT;
        }
        clockColumn.addView(column, clockColumn.indexOfChild(clockRow) + 1, lp);
        ViewGroup texts = (ViewGroup) column;
        for (int i = 0; i < texts.getChildCount(); i++) {
            View text = texts.getChildAt(i);
            LinearLayout.LayoutParams textLp = (LinearLayout.LayoutParams) text.getLayoutParams();
            textLp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            textLp.gravity = ((TextView) text).getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK;
            text.setLayoutParams(textLp);
        }
    }

    private void centerCompactHeader() {
        LinearLayout clockRow = (LinearLayout) findViewById(R.id.clock).getParent();
        clockRow.setGravity(Gravity.CENTER_VERTICAL);
        clockRow.setBaselineAligned(false);
        View[] columns = {findViewById(R.id.clockDivider), (View) findViewById(R.id.date).getParent()};
        for (View column : columns) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) column.getLayoutParams();
            lp.gravity = Gravity.CENTER_VERTICAL;
            lp.bottomMargin = 0;
            column.setLayoutParams(lp);
        }
        LinearLayout buttons = findViewById(R.id.topButtons);
        RelativeLayout.LayoutParams lp = (RelativeLayout.LayoutParams) buttons.getLayoutParams();
        lp.addRule(RelativeLayout.ALIGN_TOP, R.id.leftBlock);
        lp.bottomMargin = 0;
        buttons.setLayoutParams(lp);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
    }

    private void alignDateBelowIconsWithClock() {
        View clock = findViewById(R.id.clock);
        View clockRow = (View) clock.getParent();
        LinearLayout buttons = findViewById(R.id.topButtons);
        RelativeLayout.LayoutParams lp = (RelativeLayout.LayoutParams) buttons.getLayoutParams();
        lp.addRule(RelativeLayout.ALIGN_TOP, R.id.leftBlock);
        lp.removeRule(RelativeLayout.ALIGN_BOTTOM);
        lp.topMargin = 0;
        lp.bottomMargin = 0;
        buttons.setLayoutParams(lp);
        Runnable align = () -> buttons.setTranslationY(clockRow.getTop() + clock.getTop()
                + (clock.getHeight() - buttons.getHeight()) / 2f);
        clockRow.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> align.run());
        buttons.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> align.run());
    }

    private View firstTopButton() {
        ViewGroup bar = findViewById(R.id.topButtons);
        boolean rtl = getResources().getBoolean(R.bool.rtl_menu_bar);
        int n = bar.getChildCount();
        for (int k = 0; k < n; k++) {
            View button = bar.getChildAt(rtl ? n - 1 - k : k);
            if (button != btnInputs && button.getVisibility() == View.VISIBLE) return button;
        }
        return findViewById(R.id.btnSettings);
    }

    private final List<View> topAppButtons = new ArrayList<>();

    private void addTopBarApps(List<String> packages, Map<String, String> launchActions) {
        ViewGroup bar = findViewById(R.id.topButtons);
        PackageManager pm = getPackageManager();
        int size = Math.round(22 * density);
        for (String pkg : packages) {
            Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
            if (launch == null) continue;
            launch = LaunchActions.select(pkg, launchActions, launch, (targetPackage, action) -> {
                Intent custom = LaunchActions.intent(targetPackage, action);
                return pm.resolveActivity(custom, 0) != null ? custom : null;
            });
            Drawable logo;
            CharSequence label;
            try {
                ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                logo = info.loadIcon(pm);
                label = info.loadLabel(pm);
            } catch (PackageManager.NameNotFoundException e) {
                continue;
            }
            TextView button = (TextView) getLayoutInflater().inflate(R.layout.top_app_button, bar, false);
            button.setId(View.generateViewId());
            logo.setBounds(0, 0, size, size);
            button.setCompoundDrawablesRelative(logo, null, null, null);
            button.setCompoundDrawableTintList(null);
            button.setContentDescription(label);
            Intent target = launch;
            String inputId = LaunchActions.inputId(launchActions.get(pkg));
            if (inputId != null) button.setOnClickListener(v -> openInput(inputId));
            else button.setOnClickListener(v -> open(new Intent(target)));
            View ref = getResources().getBoolean(R.bool.rtl_menu_bar) && btnVpn != null ? btnVpn : btnWifi;
            int idx = bar.indexOfChild(ref);
            bar.addView(button, idx >= 0 ? idx : 0);
            topAppButtons.add(button);
        }
    }

    @Override
    public void onLibraryUp() {
        if (adapter.appCount() == 0) {
            firstTopButton().requestFocus();
            return;
        }
        int lastRow = ((adapter.appCount() - 1) / COLUMNS) * COLUMNS;
        focusTile(Math.min(lastRow + lastFocused % COLUMNS, adapter.appCount() - 1));
    }

    private void focusLibrary() {
        cancelPendingFocusScroll();
        int position = adapter.appCount();
        if (!adapter.isLibraryAt(position)) return;
        RecyclerView.ViewHolder holder = grid.findViewHolderForAdapterPosition(position);
        if (holder != null) {
            View button = holder.itemView.findViewById(R.id.btnLibrary);
            Rect visible = new Rect();
            if (button.getGlobalVisibleRect(visible) && visible.height() >= button.getHeight()) {
                if (button.requestFocus()) libraryFocusPending = false;
                return;
            }
        }
        if (!animations) {
            grid.scrollToPosition(position);
            grid.post(() -> {
                if (appLibrary != null || !hasWindowFocus()) return;
                RecyclerView.ViewHolder footer = grid.findViewHolderForAdapterPosition(adapter.appCount());
                if (footer != null && adapter.isLibraryAt(adapter.appCount())
                        && footer.itemView.findViewById(R.id.btnLibrary).requestFocus()) libraryFocusPending = false;
            });
            return;
        }
        pendingFocusScroll = new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView rv, int state) {
                if (state != RecyclerView.SCROLL_STATE_IDLE) return;
                rv.removeOnScrollListener(this);
                if (pendingFocusScroll != this) return;
                pendingFocusScroll = null;
                RecyclerView.ViewHolder footer = rv.findViewHolderForAdapterPosition(position);
                if (footer != null && footer.itemView.findViewById(R.id.btnLibrary).requestFocus())
                    libraryFocusPending = false;
            }
        };
        grid.addOnScrollListener(pendingFocusScroll);
        grid.smoothScrollToPosition(position);
    }

    private void cancelPendingFocusScroll() {
        if (pendingFocusScroll != null) {
            grid.removeOnScrollListener(pendingFocusScroll);
            pendingFocusScroll = null;
            grid.stopScroll();
        }
    }

    private void focusTile(int position) {
        libraryFocusPending = false;
        cancelPendingFocusScroll();
        if (adapter.appCount() == 0) {
            if (adapter.isLibraryAt(0)) focusLibrary();
            else firstTopButton().requestFocus();
            return;
        }
        final int pos = adapter.focusablePosition(Math.max(0, Math.min(position, adapter.appCount() - 1)));
        RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition(pos);
        if (vh != null) {
            View card = vh.itemView.findViewById(R.id.card);
            if (card.isFocused()) onTileFocused(pos, card);
            else card.requestFocus();
            return;
        }
        if (!animations) {
            grid.scrollToPosition(pos);
            grid.post(() -> {
                RecyclerView.ViewHolder h = grid.findViewHolderForAdapterPosition(pos);
                if (h != null) h.itemView.findViewById(R.id.card).requestFocus();
            });
            return;
        }
        pendingFocusScroll = new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView rv, int newState) {
                if (newState != RecyclerView.SCROLL_STATE_IDLE) return;
                rv.removeOnScrollListener(this);
                if (pendingFocusScroll != this) return;
                pendingFocusScroll = null;
                RecyclerView.ViewHolder h = rv.findViewHolderForAdapterPosition(pos);
                View target = h != null ? h.itemView.findViewById(R.id.card) : rv.getChildAt(0);
                if (target != null) target.requestFocus();
            }
        };
        grid.addOnScrollListener(pendingFocusScroll);
        grid.smoothScrollToPosition(pos);
    }

    // ---- top bar ---------------------------------------------------------------------------------

    private final Runnable clockCheck = this::updateClockVisibility;

    private void updateClockVisibility() {
        boolean valid = System.currentTimeMillis() >= TIME_VALID_AFTER_MS;
        clockBlock.setVisibility(valid ? View.VISIBLE : View.INVISIBLE);
        handler.removeCallbacks(clockCheck);
        if (valid) {
            updateGreeting();
        } else {
            handler.postDelayed(clockCheck, 1_000L);
        }
    }

    private void updateGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int res;
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        String lang = locale.getLanguage();
        String country = locale.getCountry();
        if ("in".equals(lang) || "id".equals(lang)) {
            if (hour < 10) res = R.string.good_morning;
            else if (hour < 15) res = R.string.good_afternoon;
            else if (hour < 18) res = R.string.good_evening;
            else res = R.string.good_night;
        } else if (("es".equals(lang) && "ES".equals(country)) || "ca".equals(lang)) {
            if (hour < 6) res = R.string.good_night;
            else if (hour < 12) res = R.string.good_morning;
            else if (hour < 21) res = R.string.good_afternoon;
            else res = R.string.good_night;
        } else if ("da".equals(lang)) {
            if (hour < 5) res = R.string.good_night;
            else if (hour < 11) res = R.string.good_morning;
            else if (hour < 12) res = R.string.good_forenoon;
            else if (hour < 18) res = R.string.good_afternoon;
            else if (hour < 22) res = R.string.good_evening;
            else res = R.string.good_night;
        } else {
            if (hour < 5) res = R.string.good_night;
            else if (hour < 12) res = R.string.good_morning;
            else if (hour < 17) res = R.string.good_afternoon;
            else if (hour < 22) res = R.string.good_evening;
            else res = R.string.good_night;
        }
        String festiveGreeting = festive ? festival.greetingText(getResources()) : "";
        if (!festiveGreeting.isEmpty()) {
            greeting.setText(festiveGreeting);
            greeting.setTextColor(liftTowardsWhite(festival.accentColor(), 0.25f));
        } else {
            greeting.setText(greetingName.isEmpty() ? getString(res)
                    : getString(R.string.greeting_with_name, getString(res), greetingName));
            greeting.setTextColor(greetingColor);
        }
        if (shamsi) shamsiDate.setText(Shamsi.today(getResources()));
        if (lunar && lunarDate != null) lunarDate.setText(Lunar.today(getResources(), lunarOffset));
    }

    // ---- race-weekend & game_day panel -----------------------------------------------------------

    private static final int RACE_RED = 0xFFFF3B2F;

    private void updatePanel() {
        if (gameDay == null) {
            updateRace();
            return;
        }
        handler.removeCallbacks(turnTick);
        long now = System.currentTimeMillis();
        List<GameDay.Turn> games = gameDay.turns();
        for (GameDay.Turn g : games) {
            if (g.endMs <= now && now - lastEndedRead > MINUTE_MS) {
                lastEndedRead = now;
                gameDay.read();
                break;
            }
        }
        RaceWeekend.State f1 = raceCalendar.isEmpty() ? null : RaceWeekend.at(raceCalendar, java.time.Instant.ofEpochMilli(now));
        List<GameDay.Turn> turns = GameDay.merge(games, f1, now);
        if (turns.isEmpty()) {
            racePanel.setVisibility(View.GONE);
            return;
        }
        int seconds = gameDay.turnSeconds();
        long since = SystemClock.elapsedRealtime() - rotationStart;
        int on = GameDay.current(turns.size(), since, seconds);
        GameDay.Turn t = turns.get(on);
        if (t.f1) {
            if (raceBar != null) raceBar.setBackgroundResource(R.drawable.race_bar);
            raceSessions.setVisibility(View.VISIBLE);
            updateRace();
        } else {
            if (raceBar != null) {
                GradientDrawable bar = new GradientDrawable();
                bar.setCornerRadius(1.5f * density);
                bar.setColor(t.colour);
                raceBar.setBackground(bar);
            }
            raceKicker.setText(t.topLine);
            if (GameDay.live(t, now)) {
                SpannableString live = new SpannableString("\u25CF  " + getString(R.string.game_live));
                live.setSpan(new ForegroundColorSpan(RACE_RED), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                raceHeadline.setText(live);
            } else {
                String in = RaceWeekend.countdown(getResources(), GameDay.until(t, now));
                raceHeadline.setText(t.word.isEmpty() ? in : getString(R.string.race_next, t.word, in));
            }
            raceSessions.setVisibility(View.GONE);
            racePanel.setVisibility(View.VISIBLE);
        }
        showPager(turns.size(), on);
        if (turns.size() > 1 && !stopped) handler.postDelayed(turnTick, GameDay.delayToNextTurn(since, seconds));
    }

    private void showPager(int count, int on) {
        if (racePager == null) return;
        if (count < 2) {
            racePager.setVisibility(View.GONE);
            return;
        }
        if (racePager.getChildCount() != count) {
            racePager.removeAllViews();
            int size = Math.round(5 * density);
            for (int k = 0; k < count; k++) {
                View dot = new View(this);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL);
                d.setColor(0xFFFFFFFF);
                dot.setBackground(d);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                lp.setMarginEnd(size);
                racePager.addView(dot, lp);
            }
        }
        for (int k = 0; k < count; k++) racePager.getChildAt(k).setAlpha(k == on ? 0.9f : 0.3f);
        racePager.setVisibility(View.VISIBLE);
    }

    private void updateRace() {
        RaceWeekend.State s = raceCalendar.isEmpty() ? null : RaceWeekend.at(raceCalendar, java.time.Instant.now());
        if (s == null) {
            racePanel.setVisibility(View.GONE);
            return;
        }
        RaceWeekend.Race race = s.race;
        raceKicker.setText(race.place.isEmpty()
                ? getString(R.string.race_kicker_no_place, race.round, race.shortName())
                : getString(R.string.race_kicker, race.round, race.shortName(), race.place));

        if (s.live != null) {
            SpannableString live = new SpannableString("\u25CF  " + getString(R.string.race_live, s.live.title(getResources())));
            live.setSpan(new android.text.style.ForegroundColorSpan(RACE_RED), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            raceHeadline.setText(live);
        } else if (s.next != null) {
            String in = RaceWeekend.countdown(getResources(), s.untilNext);
            raceHeadline.setText(s.next.isRace() ? getString(R.string.race_lights_out, in)
                    : getString(R.string.race_next, s.next.title(getResources()), in));
        } else {
            raceHeadline.setText(R.string.race_finished);
        }

        java.time.format.DateTimeFormatter when = java.time.format.DateTimeFormatter.ofPattern(
                ClockFormat.is24(this, clockFormat) ? "EEE HH:mm" : "EEE h:mm a", Locale.getDefault())
                .withZone(java.time.ZoneId.systemDefault());
        android.text.SpannableStringBuilder row = new android.text.SpannableStringBuilder();
        for (int i = 0; i < race.sessions.size(); i++) {
            RaceWeekend.Session session = race.sessions.get(i);
            if (i > 0) row.append("     ");
            int start = row.length();
            row.append(session.shortName(getResources())).append("  ").append(when.format(session.start).toUpperCase(Locale.getDefault()));
            int color;
            switch (s.statuses.get(i)) {
                case DONE: color = 0x47FFFFFF; break;
                case LIVE: color = RACE_RED; break;
                case NEXT: color = 0xFFFFFFFF; break;
                default: color = 0x99FFFFFF;
            }
            row.setSpan(new android.text.style.ForegroundColorSpan(color), start, row.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        raceSessions.setText(row);
        racePanel.setVisibility(View.VISIBLE);
    }

    private void refreshPillsAfterNextDraw() {
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                root.getViewTreeObserver().removeOnPreDrawListener(this);
                handler.post(() -> {
                    if (isDestroyed()) return;
                    updateWifiLabel();
                    updateInputsButton();
                });
                return true;
            }
        });
        root.invalidate();
    }

    @SuppressWarnings("deprecation")
    private void updateWifiLabel() {
        String text = getString(R.string.wifi);
        boolean vpn = false, online = false, validated = false;
        int icon = R.drawable.ic_wifi;
        int flame = 0;
        boolean steady = false;
        try {
            ConnectivityManager cm = getApplicationContext().getSystemService(ConnectivityManager.class);
            boolean wifi = false, ethernet = false;
            for (Network net : cm != null ? cm.getAllNetworks() : new Network[0]) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                if (caps == null) continue;
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    vpn = true;
                    continue;
                }
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue;
                online = true;
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) validated = true;
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) ethernet = true;
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) wifi = true;
            }
            if (!online) {
                text = getString(R.string.offline);
                vpn = false;
            } else if (ethernet) {
                text = getString(R.string.ethernet);
                icon = R.drawable.ic_ethernet;
                flame = 4;
                steady = true;
            } else if (wifi) {
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo info = wm != null ? wm.getConnectionInfo() : null;
                String ssid = info != null ? info.getSSID() : null;
                flame = info != null ? Math.max(1, Math.min(4, WifiManager.calculateSignalLevel(info.getRssi(), 5))) : 3;
                if (ssid != null) {
                    ssid = ssid.replace("\"", "").trim();
                    if (!ssid.isEmpty() && !ssid.contains("unknown") && !ssid.equals("0x")) text = ssid;
                }
            }
        } catch (Exception ignored) {
        }
        boolean vpnDown = !vpn && online && !vpnApp.isEmpty();
        if (vpnPill && btnVpn != null) updateVpnPill(vpn);
        if ((vpn || vpnDown) && !vpnPill) {
            String badge = getString(vpn ? R.string.vpn : R.string.vpn_off);
            VpnBadge span = new VpnBadge(vpn ? getDrawable(R.drawable.ic_lock) : null, density);
            TextPaint paint = btnWifi.getPaint();
            Drawable[] compound = btnWifi.getCompoundDrawablesRelative();
            int iconRoom = compound[0] != null ? compound[0].getIntrinsicWidth() + btnWifi.getCompoundDrawablePadding() : 0;
            float room = btnWifi.getMaxWidth() - btnWifi.getPaddingStart() - btnWifi.getPaddingEnd() - iconRoom
                    - span.getSize(paint, badge, 0, badge.length(), null) - paint.measureText(" ") - 2 * density;
            String name = TextUtils.ellipsize(text, paint, Math.max(0, room), TextUtils.TruncateAt.END).toString();
            boolean stub = name.length() < text.length() && name.length() < 5;
            text = stub || icon == R.drawable.ic_ethernet ? "" : name;
            SpannableString label = new SpannableString(text + " " + badge);
            label.setSpan(span, text.length() + 1, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (!TextUtils.equals(btnWifi.getText(), label)) btnWifi.setText(label);
        } else if (!TextUtils.equals(btnWifi.getText(), text)) {
            btnWifi.setText(text);
        }
        if (wifiIconOnly) {
            btnWifi.setContentDescription(btnWifi.getText());
            btnWifi.setText(null);
        }
        if (festive && lamp != null) {
            if (online && flame == 0) flame = 3;
            lamp.setSteady(steady);
            lamp.setFlame(flame);
        } else {
            if (icon != wifiIcon) {
                wifiIcon = icon;
                btnWifi.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
            }
            ColorStateList tint = online ? wifiOnlineTint : wifiPlainTint;
            if (wifiNoInternetTint != null) tint = !online ? wifiOfflineTint : validated ? wifiOnlineTint : wifiNoInternetTint;
            if (wifiOnlineTint != null && btnWifi.getCompoundDrawableTintList() != tint) {
                btnWifi.setCompoundDrawableTintList(tint);
            }
        }
    }

    private boolean iconOnlyButtons;
    private boolean topMenu;
    private boolean showInputsMenuRow = true;
    private boolean launcherSettingsButton;
    private boolean wifiIconOnly;
    private ColorStateList wifiOnlineTint, wifiPlainTint;
    private ColorStateList wifiNoInternetTint, wifiOfflineTint;
    private View btnLibraryTop;
    private boolean libraryFromTopBar;
    private boolean libraryFromVpnPill;

    private void makeIconOnly(TextView pill) {
        pill.setContentDescription(pill.getText());
        pill.setText(null);
        pill.setMaxWidth(Integer.MAX_VALUE);
        int pad = Math.round(10 * density);
        pill.setPaddingRelative(pad, 0, pad, 0);
        pill.setCompoundDrawablePadding(0);
        pill.getLayoutParams().width = Math.round(42 * density);
    }

    // ---- festive skin ------------------------------------------------------------------------------

    private void applyFestiveSkin(TextView inputs, TextView settings) {
        if (festival.isHalloween()) {
            SpookyIconDrawable bat = new SpookyIconDrawable(getResources(), density, SpookyIconDrawable.BAT);
            SpookyIconDrawable ghost = new SpookyIconDrawable(getResources(), density, SpookyIconDrawable.GHOST);
            JackOLanternDrawable pumpkin = new JackOLanternDrawable(getResources(), density);
            bat.setReducedMotion(reducedMotion);
            ghost.setReducedMotion(reducedMotion);
            pumpkin.setReducedMotion(reducedMotion);
            lamp = pumpkin;
            setFestiveIcon(inputs, bat);
            setFestiveIcon(btnWifi, pumpkin);
            setFestiveIcon(settings, ghost);
            addFocusAction(inputs, bat::nudge);
            addFocusAction(settings, ghost::nudge);
            return;
        }
        bell = new BellDrawable(density);
        marigold = new MarigoldDrawable(density);
        DiyaDrawable diya = new DiyaDrawable(density);
        bell.setReducedMotion(reducedMotion);
        marigold.setReducedMotion(reducedMotion);
        diya.setReducedMotion(reducedMotion);
        lamp = diya;
        setFestiveIcon(inputs, bell);
        setFestiveIcon(btnWifi, diya);
        setFestiveIcon(settings, marigold);
        addFocusAction(inputs, bell::ring);
        addFocusAction(settings, marigold::turn);
    }

    private static void setFestiveIcon(TextView pill, Drawable icon) {
        pill.setCompoundDrawableTintList(null);
        pill.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
    }

    private static void addFocusAction(View view, Runnable action) {
        View.OnFocusChangeListener previous = view.getOnFocusChangeListener();
        view.setOnFocusChangeListener((v, focused) -> {
            if (previous != null) previous.onFocusChange(v, focused);
            if (focused) action.run();
        });
    }

    private void playPetalShower() {
        if (isFinishing() || isDestroyed()) return;
        if (festival.isHalloween()) {
            BatFlightView bats = new BatFlightView(this);
            root.addView(bats, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            bats.play(16, 2800, () -> root.removeView(bats));
            return;
        }
        PetalShowerView shower = new PetalShowerView(this);
        root.addView(shower, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        shower.play(60, 2200, () -> root.removeView(shower));
    }

    private static int liftTowardsWhite(int argb, float amount) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        r += (int) ((255 - r) * amount);
        g += (int) ((255 - g) * amount);
        b += (int) ((255 - b) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void openNetworkPill() {
        Intent i = vpnPill ? null : vpnAppIntent();
        open(i != null ? i : systemIntent(Settings.ACTION_WIFI_SETTINGS));
    }

    private Intent vpnAppIntent() {
        if (vpnApp.isEmpty()) return null;
        Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(vpnApp);
        return i != null ? i : getPackageManager().getLaunchIntentForPackage(vpnApp);
    }

    private void openVpnPill() {
        Intent i = vpnAppIntent();
        if (i != null || !appLibraryEnabled) {
            open(i != null ? i : systemIntent(Settings.ACTION_VPN_SETTINGS));
            return;
        }
        onLibraryRequested();
        libraryFromVpnPill = true;
    }

    private void updateVpnPill(boolean vpn) {
        int state = VpnBadge.pillState(vpn, vpnAppIntent() != null);
        if (state == VpnBadge.PILL_HIDDEN) {
            if (btnVpn.getVisibility() == View.GONE) return;
            boolean focused = btnVpn.hasFocus();
            btnVpn.setVisibility(View.GONE);
            if (focused) (btnWifi.getVisibility() == View.VISIBLE ? btnWifi : firstTopButton()).requestFocus();
            return;
        }
        if (state != vpnPillState) {
            vpnPillState = state;
            boolean up = state == VpnBadge.PILL_UP;
            ColorStateList ink = new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_focused}, new int[0]},
                    new int[]{VpnBadge.pillInkColor(up, true), VpnBadge.pillInkColor(up, false)});
            if (iconOnlyVpn && vpnPlainBackground != null) {
                btnVpn.setContentDescription(getString(up ? R.string.vpn : R.string.vpn_off));
                btnVpn.setBackground(up ? VpnBadge.pillBackground(true, density) : vpnPlainBackground.newDrawable());
                btnVpn.setCompoundDrawablesRelativeWithIntrinsicBounds(VpnBadge.iconOnlyLock(up), 0, 0, 0);
                btnVpn.setCompoundDrawableTintList(up ? ink : vpnPlainInk);
                btnVpn.setVisibility(View.VISIBLE);
                return;
            }
            btnVpn.setText(up ? R.string.vpn : R.string.vpn_off);
            btnVpn.setTextColor(ink);
            btnVpn.setBackground(VpnBadge.pillBackground(up, density));
            btnVpn.setCompoundDrawablesRelativeWithIntrinsicBounds(up ? R.drawable.ic_lock : 0, 0, 0, 0);
            btnVpn.setCompoundDrawableTintList(ink);
        }
        btnVpn.setVisibility(View.VISIBLE);
    }

    private Intent systemIntent(String standardAction) {
        return SystemSettings.intent(this, standardAction);
    }

    private void updateInputsButton() {
        if (!showInputsPill) {
            btnInputs.setVisibility(View.GONE);
            return;
        }
        boolean any = liveTvIntent() != null || !sourcePanelService.isEmpty()
                || (coocaaSources && !CoocaaSources.list(this).isEmpty());
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (!any && tim != null) {
            for (TvInputInfo info : tim.getTvInputList()) {
                if (info.isPassthroughInput() && !info.isHidden(this)) {
                    any = true;
                    break;
                }
            }
        }
        btnInputs.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    private boolean openLiveTvAfterBoot() {
        String app = openOnStartChoice ? getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE)
                .getString(OpenOnStart.KEY, "") : "";
        if (!bootToLiveTv && app.isEmpty()) return false;
        int boot = OpenOnStart.boot(this);
        SharedPreferences prefs = getSharedPreferences(OpenOnStart.BOOT_PREFS, MODE_PRIVATE);
        String target = bootToLiveTv ? liveTvPkg : app;
        if (!OpenOnStart.due(boot, prefs.getInt(OpenOnStart.BOOT_KEY, -1), target, getPackageName())) return false;
        if (!prefs.edit().putInt(OpenOnStart.BOOT_KEY, boot).commit()) return false;
        if (bootToLiveTv && bootInputId != null) {
            openInput(bootInputId);
            return true;
        }
        Intent i = bootToLiveTv ? liveTvIntent() : OpenOnStart.intent(getPackageManager(), app);
        if (i == null) return false;
        return openWhenReady(i);
    }

    private void openStartAppOnWake() {
        String app = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE).getString(OpenOnStart.KEY, "");
        if (app.isEmpty() || app.equals(getPackageName())) return;
        Intent i = OpenOnStart.intent(getPackageManager(), app);
        if (i != null) openWhenReady(i);
    }

    private boolean openWhenReady(Intent i) {
        if (openOnStartWaitMs > 0 && !OpenOnStart.online(this)) {
            startPending = i;
            startDeadline = SystemClock.elapsedRealtime() + openOnStartWaitMs;
            handler.postDelayed(openWhenOnline, openOnStartWaitMs);
            if (OpenOnStart.online(this)) handler.post(openWhenOnline);
            return false;
        }
        open(i);
        return true;
    }

    private Intent liveTvIntent() {
        if (liveTvPkg.isEmpty()) return null;
        Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(liveTvPkg);
        if (i != null || liveTvAction.isEmpty()) return i;
        Intent byAction = new Intent(liveTvAction).setPackage(liveTvPkg);
        return getPackageManager().resolveActivity(byAction, 0) != null ? byAction : null;
    }

    private void openSourcePanel() {
        Intent i = new Intent(sourcePanelAction);
        ComponentName c = ComponentName.unflattenFromString(sourcePanelService);
        if (c != null) i.setComponent(c);
        int eq = sourcePanelExtra.indexOf('=');
        if (eq > 0) {
            try {
                i.putExtra(sourcePanelExtra.substring(0, eq).trim(),
                        Integer.parseInt(sourcePanelExtra.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        try {
            if (getPackageManager().resolveActivity(i, 0) != null) {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
            startService(i);
        } catch (Exception e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
        }
    }

    private void open(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
        }
    }

    private Integer mappedSource(String inputId) {
        return InputSources.mapped(inputSources, inputId);
    }

    private void openInput(String inputId) {
        String sourceId = inputId;
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim != null) {
            try {
                TvInputInfo info = tim.getTvInputInfo(inputId);
                if (info != null && info.getParentId() != null) sourceId = info.getParentId();
            } catch (RuntimeException ignored) {
            }
        }
        Integer source = mappedSource(sourceId);
        if (source != null && source >= 0 && !inputAction.isEmpty()) {
            try {
                startActivity(inputActionIntent().putExtra("input", source.intValue())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (ActivityNotFoundException | SecurityException e) {
            }
        } else if (source == null && InputSources.isComponent(inputAction)) {
            try {
                startActivity(inputActionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (ActivityNotFoundException | SecurityException e) {
            }
        }
        Uri uri = TvContract.buildChannelUriForPassthroughInput(inputId);
        Intent view = (inputUriScheme.isEmpty()
                ? new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "vnd.android.cursor.item/channel")
                : new Intent(Intent.ACTION_VIEW, uri.buildUpon().scheme(inputUriScheme).build()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!liveTvPkg.isEmpty()) {
            try {
                startActivity(new Intent(view).setPackage(liveTvPkg));
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
            }
        }
        try {
            startActivity(view);
            return;
        } catch (ActivityNotFoundException | SecurityException e) {
            if (inputAction.isEmpty()) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        open(inputActionIntent().setDataAndType(uri, "vnd.android.cursor.item/channel"));
    }

    private Intent inputActionIntent() {
        ComponentName component = InputSources.isComponent(inputAction)
                ? ComponentName.unflattenFromString(inputAction) : null;
        return component != null ? new Intent().setComponent(component) : new Intent(inputAction);
    }

    private void showInputs() {
        List<CoocaaSources.Source> coocaa = coocaaSources ? CoocaaSources.list(this) : Collections.emptyList();
        if (coocaa.isEmpty() && !sourcePanelService.isEmpty() && liveTvIntent() == null) {
            openSourcePanel();
            return;
        }
        boolean underGear = topMenu;
        View anchor = findViewById(underGear ? R.id.btnSettings : R.id.btnInputs);
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);

        int width = Math.max(anchor.getWidth(), (int) (150 * density));
        final PopupWindow popup = glassPopup(panel, width);

        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        boolean connectedOnly = inputsConnectedOnly;
        List<View> folded = new ArrayList<>();
        boolean sawNonHdmi = false;
        boolean rootChannel = TvContract.Channels.CONTENT_URI.toString().equals(liveTvInputId);
        String tunerId = null;
        boolean tunerIsHw = false;
        boolean tunerIsAnalog = false;
        if (tim != null) {
            List<TvInputInfo> inputs = new ArrayList<>(tim.getTvInputList());
            Collections.sort(inputs, (a, b) -> {
                boolean ha = a.getType() == TvInputInfo.TYPE_HDMI, hb = b.getType() == TvInputInfo.TYPE_HDMI;
                if (ha != hb) return ha ? -1 : 1;
                return String.valueOf(a.loadLabel(this)).compareToIgnoreCase(String.valueOf(b.loadLabel(this)));
            });
            Set<String> inputIds = new HashSet<>();
            for (TvInputInfo info : inputs) inputIds.add(info.getId());
            Map<String, List<TvInputInfo>> cecDevices = new HashMap<>();
            for (TvInputInfo info : inputs) {
                String parent = info.getParentId();
                if (parent == null || !inputIds.contains(parent)) continue;
                if (!info.isPassthroughInput() || info.isHidden(this)) continue;
                List<TvInputInfo> onPort = cecDevices.get(parent);
                if (onPort == null) cecDevices.put(parent, onPort = new ArrayList<>());
                onPort.add(info);
            }
            int hdmiPorts = 0, hdmiConnected = 0;
            for (TvInputInfo info : inputs) {
                if (!info.isPassthroughInput() || info.getType() != TvInputInfo.TYPE_HDMI) continue;
                if (info.getParentId() != null && inputIds.contains(info.getParentId())) continue;
                hdmiPorts++;
                if (tim.getInputState(info.getId()) == TvInputManager.INPUT_STATE_CONNECTED) hdmiConnected++;
            }
            boolean hdmiStateBogus = inputsCecStateOnly || (hdmiPorts > 1 && hdmiConnected == hdmiPorts);
            for (TvInputInfo info : inputs) {
                if (info.getType() == TvInputInfo.TYPE_TUNER
                        && (info.getServiceInfo().applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                        && (liveTvInputId.isEmpty() || rootChannel || liveTvInputId.equals(info.getId()))) {
                    boolean hw = info.getId().matches(".*/HW\\d+$");
                    boolean analog = info.getId().toLowerCase(Locale.ROOT).contains("analog");
                    boolean better = tunerId == null
                            || (hw && !tunerIsHw)
                            || (hw == tunerIsHw && tunerIsAnalog && !analog)
                            || (hw == tunerIsHw && analog == tunerIsAnalog
                                    && info.getId().compareTo(tunerId) < 0);
                    if (better) {
                        tunerId = info.getId();
                        tunerIsHw = hw;
                        tunerIsAnalog = analog;
                    }
                }
                if (!info.isPassthroughInput() || info.isHidden(this)) continue;
                if (Integer.valueOf(-1).equals(mappedSource(info.getId()))) continue;
                if (info.getParentId() != null && inputIds.contains(info.getParentId())) continue;
                CharSequence l = info.loadLabel(this);
                String label = l == null ? info.getId() : l.toString();
                boolean hdmi = info.getType() == TvInputInfo.TYPE_HDMI;
                if (hdmi && !label.toUpperCase(Locale.ROOT).contains("HDMI")) label = "HDMI " + label;
                CharSequence custom = InputNames.tidy(info.loadCustomLabel(this));
                boolean named = custom != null && custom.length() > 0 && !custom.toString().equals(label);
                if (!hdmi && rows.getChildCount() > 0 && !sawNonHdmi) {
                    View line = addSeparator(rows);
                    if (connectedOnly) fold(line, folded);
                }
                if (!hdmi) sawNonHdmi = true;
                List<TvInputInfo> devices = cecDevices.get(info.getId());
                if (devices != null) {
                    for (TvInputInfo device : devices) {
                        CharSequence name = InputNames.tidy(device.loadCustomLabel(this));
                        if (name == null || name.length() == 0) name = named ? custom : device.loadLabel(this);
                        String deviceLabel = name == null || name.length() == 0 ? label : name + " \u00B7 " + label;
                        final String deviceId = device.getId();
                        int state = hdmiStateBogus && !inputsCecStateOnly ? -1 : tim.getInputState(deviceId);
                        View row = addInputRow(rows, popup, R.drawable.ic_input, deviceLabel, state, () -> openInput(deviceId));
                        if (connectedOnly && InputFold.folds(true, state)) fold(row, folded);
                    }
                    continue;
                }
                if (named) label = custom + " \u00B7 " + label;
                final String id = info.getId();
                int state = !hdmi || hdmiStateBogus ? -1 : tim.getInputState(id);
                View row = addInputRow(rows, popup, hdmi ? R.drawable.ic_input : R.drawable.ic_av, label, state,
                        () -> openInput(id));
                if (connectedOnly && InputFold.folds(hdmi, state)) fold(row, folded);
            }
        }
        if (!folded.isEmpty()) {
            View more = getLayoutInflater().inflate(R.layout.item_input, rows, false);
            ((ImageView) more.findViewById(R.id.icon)).setImageResource(R.drawable.ic_input);
            ((TextView) more.findViewById(R.id.title)).setText(R.string.more_inputs);
            more.findViewById(R.id.status).setVisibility(View.GONE);
            more.findViewById(R.id.dot).setVisibility(View.GONE);
            more.setOnClickListener(v -> {
                for (View f : folded) f.setVisibility(View.VISIBLE);
                rows.removeView(more);
                for (View f : folded) {
                    if (f.isFocusable()) {
                        f.requestFocus();
                        break;
                    }
                }
            });
            rows.addView(more);
        }
        if (rows.getChildCount() == 0) {
            for (CoocaaSources.Source s : coocaa) {
                int icon = "HDMI".equals(s.name) ? R.drawable.ic_input
                        : "VOD".equals(s.name) ? R.drawable.ic_livetv : R.drawable.ic_av;
                addInputRow(rows, popup, icon, s.label, -1, () -> {
                    if (!CoocaaSources.open(this, s)) {
                        Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }
        if (rows.getChildCount() == 0 && !sourcePanelService.isEmpty()) {
            addInputRow(rows, popup, R.drawable.ic_input, getString(R.string.inputs), -1, this::openSourcePanel);
        }
        Intent liveTv = liveTvIntent();
        if (liveTv != null && tunerId != null) {
            boolean configured = !liveTvInputId.isEmpty() && !rootChannel;
            Intent tuned = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(configured ? TvContract.buildChannelsUriForInput(tunerId)
                                    : TvContract.buildChannelUriForPassthroughInput(tunerId),
                            configured ? TvContract.Channels.CONTENT_TYPE : TvContract.Channels.CONTENT_ITEM_TYPE)
                    .setPackage(liveTvPkg);
            ComponentName handlerComp = tuned.resolveActivity(getPackageManager());
            if (handlerComp != null) {
                liveTv = rootChannel
                        ? new Intent(Intent.ACTION_VIEW).setData(TvContract.Channels.CONTENT_URI).setComponent(handlerComp)
                        : tuned;
            }
        }
        if (liveTv != null) {
            if (rows.getChildCount() > 0) addSeparator(rows);
            final Intent liveTvIntent = liveTv;
            addInputRow(rows, popup, R.drawable.ic_livetv, getString(R.string.live_tv), -1, () -> open(liveTvIntent));
        }
        if (rows.getChildCount() == 0) {
            Toast.makeText(this, R.string.no_inputs, Toast.LENGTH_SHORT).show();
            return;
        }

        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        popup.setWidth(Math.max(width, Math.min(panel.getMeasuredWidth(), (int) (360 * density))));

        int alignment = getResources().getBoolean(R.bool.rtl_menu_bar) != underGear ? Gravity.END : Gravity.START;
        dropIn(popup, panel, anchor, alignment);
        for (int i = 0; i < rows.getChildCount(); i++) {
            View child = rows.getChildAt(i);
            if (child.getVisibility() == View.VISIBLE && child.isFocusable()) {
                child.requestFocus();
                break;
            }
        }
    }

    private static void fold(View view, List<View> folded) {
        view.setVisibility(View.GONE);
        folded.add(view);
    }

    private PopupWindow glassPopup(View panel, int width) {
        final PopupWindow popup = new PopupWindow(panel, width, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setAnimationStyle(0);
        popup.setElevation(0f);
        popup.setOnDismissListener(() -> {
            if (openPopup == popup) openPopup = null;
        });
        openPopup = popup;
        return popup;
    }

    private void dropIn(PopupWindow popup, View panel, View anchor, int gravity) {
        int[] at = new int[2];
        anchor.getLocationInWindow(at);
        int gap = (int) (10 * density);
        int margin = (int) (16 * density);
        int room = root.getHeight() - (at[1] + anchor.getHeight() + gap) - margin;
        if (panel.getMeasuredHeight() > 0 && room > (int) (120 * density)) {
            popup.setHeight(Math.min(panel.getMeasuredHeight(), room));
        }
        panel.setAlpha(0f);
        panel.setPivotY(0f);
        panel.setScaleY(0.92f);
        panel.setTranslationY(-8 * density);
        popup.showAsDropDown(anchor, 0, gap, gravity);
        panel.animate().alpha(1f).scaleY(1f).translationY(0f)
                .setDuration(reducedMotion ? Motion.REDUCED_MS : 220)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
    }

    private View addSeparator(LinearLayout rows) {
        View line = new View(this);
        line.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, (int) density));
        int m = (int) (3 * density), h = (int) (12 * density);
        lp.setMargins(h, m, h, m);
        rows.addView(line, lp);
        return line;
    }

    private View addInputRow(LinearLayout rows, PopupWindow popup, int iconRes, String title, int state, Runnable action) {
        View row = getLayoutInflater().inflate(R.layout.item_input, rows, false);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(iconRes);
        ((TextView) row.findViewById(R.id.title)).setText(title);
        TextView status = row.findViewById(R.id.status);
        View dot = row.findViewById(R.id.dot);
        if (state == TvInputManager.INPUT_STATE_CONNECTED) {
            status.setText(R.string.connected);
            dot.setVisibility(View.VISIBLE);
        } else if (state == TvInputManager.INPUT_STATE_DISCONNECTED) {
            status.setText(R.string.not_connected);
            dot.setVisibility(View.GONE);
        } else {
            status.setVisibility(View.GONE);
            dot.setVisibility(View.GONE);
        }
        row.setOnClickListener(v -> {
            popup.dismiss();
            action.run();
        });
        rows.addView(row);
        return row;
    }

    private void showTopMenu() {
        View anchor = findViewById(R.id.btnSettings);
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        PopupWindow popup = glassPopup(panel, (int) (220 * density));
        if (showInputsMenuRow) addInputRow(rows, popup, R.drawable.ic_input, getString(R.string.inputs), -1, () -> root.post(this::showInputs));
        addInputRow(rows, popup, R.drawable.ic_wifi, getString(R.string.quick_network), -1, this::openNetworkPill);
        CharSequence network = wifiIconOnly ? btnWifi.getContentDescription() : btnWifi.getText();
        if (!TextUtils.isEmpty(network)) {
            TextView status = rows.getChildAt(rows.getChildCount() - 1).findViewById(R.id.status);
            status.setText(network);
            status.setVisibility(View.VISIBLE);
        }
        addInputRow(rows, popup, R.drawable.ic_swap_vert, getString(R.string.reorder), -1, this::toggleReorder);
        if (launcherSettingsButton) {
            addInputRow(rows, popup, R.drawable.ic_home_settings_pill, getString(R.string.launcher_settings), -1,
                    () -> startActivityForResult(new Intent(this, LauncherSettingsActivity.class), LAUNCHER_SETTINGS_REQUEST));
        } else {
            addInputRow(rows, popup, R.drawable.ic_settings, getString(R.string.settings), -1,
                    () -> open(systemIntent(Settings.ACTION_SETTINGS)));
        }
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        popup.setWidth(Math.max((int) (220 * density), Math.min(panel.getMeasuredWidth(), (int) (360 * density))));
        dropIn(popup, panel, anchor, getResources().getBoolean(R.bool.rtl_menu_bar) ? Gravity.START : Gravity.END);
        rows.getChildAt(0).requestFocus();
    }

    // ---- Material Design 3 Theme, Wallpaper & Smart Utilities ------------------------------------

    private void applyMaterialTheme() {
        MaterialThemeHelper.Palette palette = MaterialThemeHelper.getPalette(this);
        if (dockDecoration != null) {
            dockDecoration.setPalette(palette);
            if (grid != null) grid.invalidateItemDecorations();
        }
        if (glass != null) {
            glass.setDefaultAccent(palette.primaryAccent);
        }
        if (greeting != null && !festive) {
            greetingColor = palette.primaryAccent;
            greeting.setTextColor(palette.primaryAccent);
        }
        if (stats != null) {
            stats.setTextColor(0xD9F3EDF7);
        }

        SharedPreferences sp = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        String wpChoice = sp.getString(Config.WALLPAPER_CHOICE_KEY, null);
        String curPreset = MaterialThemeHelper.getCurrentPreset(this);
        boolean galleryOrCustomActive = WallpaperRotation.CHOICE_NONE.equals(wpChoice)
                || (wpChoice == null && (sp.contains(ThemeGallery.KEY_ACTIVE_THEME_ID)
                || (curPreset != null && (curPreset.startsWith("asset:") || curPreset.startsWith("file:")))));

        if (galleryOrCustomActive && hasThemeWallpapers) {
            hasThemeWallpapers = false;
            if (wallpaperPlayer != null) {
                wallpaperPlayer.stop();
                wallpaperPlayer.releaseForMemoryPressure();
            }
            if (root != null && root.getChildCount() > 0) {
                View first = root.getChildAt(0);
                if (first != wallpaperBack && first != wallpaperFront && first instanceof ImageView) {
                    first.setVisibility(View.GONE);
                    root.removeView(first);
                }
            }
        }

        if (!hasThemeWallpapers) {
            if (root != null) {
                root.setBackgroundColor(palette.surfaceBase);
            }
            int sw = getResources().getDisplayMetrics().widthPixels;
            int sh = getResources().getDisplayMetrics().heightPixels;
            MaterialThemeHelper.renderWallpaperBitmapAsync(this, sw, sh, (wp, cacheKey) -> {
                if (isFinishing() || isDestroyed() || hasThemeWallpapers) return;
                applyWallpaperWithCrossfade(wp, cacheKey);
            });
        }
        updateHeroBackdrop();
        updateNightModeFilter();
        applyDynamicBillboardTheme(palette);
        applyDynamicTopBarTheme(palette);
        if (adapter != null && lastFocused >= 0 && lastFocused < Math.min(COLUMNS, adapter.appCount())) {
            updateHeroDots(lastFocused);
        }
    }

    private void applyWallpaperWithCrossfade(Bitmap wp, String cacheKey) {
        if (wp == null || wallpaperBack == null || wallpaperFront == null) return;
        boolean sameKey = cacheKey != null && cacheKey.equals(currentWallpaperKey);
        if (sameKey && wallpaperBack.getVisibility() == View.VISIBLE && wallpaperBack.getDrawable() != null) {
            return;
        }
        boolean shouldAnimate = animations && !reducedMotion
                && currentWallpaperKey != null
                && !sameKey
                && wallpaperBack.getVisibility() == View.VISIBLE
                && wallpaperBack.getDrawable() != null;

        currentWallpaperKey = cacheKey;
        if (!shouldAnimate) {
            wallpaperFront.animate().cancel();
            wallpaperBack.animate().cancel();
            wallpaperBack.setImageBitmap(wp);
            wallpaperBack.setAlpha(1f);
            wallpaperBack.setVisibility(View.VISIBLE);
            wallpaperFront.setVisibility(View.GONE);
            wallpaperFront.setImageDrawable(null);
            return;
        }

        wallpaperFront.animate().cancel();
        if (wallpaperFront.getVisibility() == View.VISIBLE && wallpaperFront.getDrawable() != null) {
            wallpaperBack.setImageDrawable(wallpaperFront.getDrawable());
            wallpaperBack.setAlpha(1f);
            wallpaperBack.setVisibility(View.VISIBLE);
        }
        wallpaperFront.setImageBitmap(wp);
        wallpaperFront.setAlpha(0f);
        wallpaperFront.setVisibility(View.VISIBLE);
        wallpaperFront.animate()
                .alpha(1f)
                .setDuration(350)
                .withEndAction(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!cacheKey.equals(currentWallpaperKey)) return;
                    wallpaperBack.setImageBitmap(wp);
                    wallpaperBack.setAlpha(1f);
                    wallpaperBack.setVisibility(View.VISIBLE);
                    wallpaperFront.setVisibility(View.GONE);
                    wallpaperFront.setImageDrawable(null);
                })
                .start();
    }

    private void applyDynamicTopBarTheme(MaterialThemeHelper.Palette palette) {
        if (palette == null) return;
        ColorStateList pillInk = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_focused},
                        new int[]{android.R.attr.state_activated},
                        new int[]{}
                },
                new int[]{
                        palette.onPrimary,
                        0xFFFFFFFF,
                        0xFFF3EDF7
                });

        TextView btnSettings = findViewById(R.id.btnSettings);
        TextView[] standardPills = {
                btnInputs instanceof TextView ? (TextView) btnInputs : null,
                btnWifi,
                btnReorder instanceof TextView ? (TextView) btnReorder : null,
                btnLibraryTop instanceof TextView ? (TextView) btnLibraryTop : null,
                btnSettings
        };
        for (TextView pill : standardPills) {
            if (pill == null) continue;
            pill.setBackground(createDynamicPillDrawable(palette));
            pill.setTextColor(pillInk);
            boolean isWifiWithStatus = (pill == btnWifi && wifiOnlineTint != null);
            boolean isFestiveIconPill = festive && (pill == btnInputs || pill == btnWifi || pill == btnSettings);
            if (!isWifiWithStatus && !isFestiveIconPill) {
                pill.setCompoundDrawableTintList(pillInk);
            }
        }
        for (View appBtn : topAppButtons) {
            if (appBtn != null) {
                appBtn.setBackground(createDynamicPillDrawable(palette));
            }
        }
    }

    private android.graphics.drawable.StateListDrawable createDynamicPillDrawable(MaterialThemeHelper.Palette palette) {
        int accentRgb = palette.primaryAccent & 0x00FFFFFF;
        int surfaceRgb = palette.surfaceContainer & 0x00FFFFFF;
        int secRgb = palette.secondaryContainer & 0x00FFFFFF;
        float r = 22f * density;

        GradientDrawable focused = new GradientDrawable();
        focused.setShape(GradientDrawable.RECTANGLE);
        focused.setCornerRadius(r);
        focused.setColor(0xFF000000 | accentRgb);

        GradientDrawable activated = new GradientDrawable();
        activated.setShape(GradientDrawable.RECTANGLE);
        activated.setCornerRadius(r);
        activated.setColor(0xFF000000 | secRgb);
        activated.setStroke(Math.max(1, (int) (1.5f * density)), 0xFF000000 | accentRgb);

        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.RECTANGLE);
        normal.setCornerRadius(r);
        normal.setColor(0xD9000000 | surfaceRgb);
        normal.setStroke(Math.max(1, (int) (1.2f * density)), 0x55000000 | accentRgb);

        android.graphics.drawable.StateListDrawable sld = new android.graphics.drawable.StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_activated}, activated);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    private void applyDynamicBillboardTheme(MaterialThemeHelper.Palette palette) {
        if (palette == null) return;
        int accent = palette.primaryAccent;
        TextView[] tabs = {tabExplore, tabMovies, tabShows, tabLive, btnRotatePicks, btnDrawerHub};
        for (TextView tv : tabs) {
            if (tv != null) {
                tv.setBackground(createDynamicTabDrawable(accent));
            }
        }
    }

    private android.graphics.drawable.StateListDrawable createDynamicTabDrawable(int accentArgb) {
        int rgb = accentArgb & 0x00FFFFFF;
        float r = 18f * density;

        GradientDrawable focused = new GradientDrawable();
        focused.setShape(GradientDrawable.RECTANGLE);
        focused.setCornerRadius(r);
        focused.setColor(0xFFFFFFFF);
        focused.setStroke(Math.max(1, (int) (1.5f * density)), 0xFF000000 | rgb);

        GradientDrawable selected = new GradientDrawable();
        selected.setShape(GradientDrawable.RECTANGLE);
        selected.setCornerRadius(r);
        selected.setColor(0x3D000000 | rgb);
        selected.setStroke(Math.max(1, (int) (1.2f * density)), 0x99000000 | rgb);

        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.RECTANGLE);
        normal.setCornerRadius(r);
        normal.setColor(0x00000000);

        android.graphics.drawable.StateListDrawable sld = new android.graphics.drawable.StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_selected}, selected);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    private int mapDockColToBillboardCard(int col) {
        // Visual weights are 2.1 : 1.0 : 1.0 (~51% Hero card 0, ~24.5% card 1, ~24.5% card 2)
        int heroMaxCol = Math.max(0, COLUMNS - 3);
        if (col <= heroMaxCol) return 0;
        if (col == COLUMNS - 2) return 1;
        return 2;
    }

    private int mapBillboardCardToDockCol(int cardIdx, int dockFilled) {
        int maxCol = Math.max(0, dockFilled - 1);
        if (lastBillboardDockCol >= 0 && lastBillboardDockCol <= maxCol
                && mapDockColToBillboardCard(lastBillboardDockCol) == cardIdx) {
            return lastBillboardDockCol;
        }
        if (cardIdx == 0) return Math.min(1, maxCol);
        if (cardIdx == 1) return Math.min(Math.max(0, COLUMNS - 2), maxCol);
        return maxCol;
    }

    private void attachInteractiveModalButton(View v) {
        if (v == null) return;
        v.setOnFocusChangeListener((view, hasFocus) -> springScale(view, hasFocus ? 1.045f : 1f));
        v.setOnKeyListener((view, keyCode, event) -> {
            if (isSelectKey(keyCode)) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    springScale(view, 0.97f);
                } else if (event.getAction() == KeyEvent.ACTION_UP) {
                    springScale(view, view.hasFocus() ? 1.045f : 1f);
                }
            }
            return false;
        });
    }

    private void updateNightModeFilter() {
        if (nightModeOverlay == null) return;
        int overlayColor = MaterialThemeHelper.getNightModeOverlayColor(this);
        if (overlayColor != 0) {
            nightModeOverlay.setBackgroundColor(overlayColor);
            nightModeOverlay.setVisibility(View.VISIBLE);
            if (MaterialThemeHelper.getNightModeLevel(this) == 3) {
                MaterialThemeHelper.applyQuietHoursVolumeCap(this);
            }
        } else {
            nightModeOverlay.setVisibility(View.GONE);
        }
    }

    private void updateM3StatusLine() {
        if (btnDrawerHub != null) {
            FreeMyTvRepository.WeatherInfo wx = FreeMyTvRepository.get(this).getWeather();
            if (wx != null) {
                String shortCity = wx.city != null && wx.city.contains(",")
                        ? wx.city.substring(0, wx.city.indexOf(',')).trim()
                        : (wx.city != null ? wx.city : "Adra");
                btnDrawerHub.setText(wx.emoji() + " " + shortCity + " " + wx.tempC + "°C · Centro TV");
            }
        }
        if (stats == null) return;
        if (!showStats && MaterialThemeHelper.getSleepRemainingMinutes() <= 0) {
            stats.setVisibility(View.GONE);
            return;
        }
        String summary = MaterialThemeHelper.buildM3StatusSummary(this);
        if (summary.isEmpty()) {
            stats.setVisibility(View.GONE);
        } else {
            stats.setText(summary);
            stats.setVisibility(View.VISIBLE);
        }
    }

    private void triggerTvSleep() {
        try {
            Runtime.getRuntime().exec(new String[]{"input", "keyevent", "223"});
        } catch (Throwable ignored) {
        }
        FirmwareHandoverHelper.triggerScreensaverWithFallback(this, true);
    }

    private void startScreensaverNow() {
        FirmwareHandoverHelper.triggerScreensaverWithFallback(this, false);
    }

    private void runOptimizeRam() {
        String msg = MaterialThemeHelper.optimizeRam(this);
        updateM3StatusLine();
        if (!msg.isEmpty()) {
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        }
    }

    // ---- Free My TV + Material Design 3 Trending Billboard & Weather/Control Hub -----------------

    private void setUpTrendingBillboard() {
        trendingSection = findViewById(R.id.trendingSection);
        trendingHeaderTitle = findViewById(R.id.trendingHeaderTitle);
        tabExplore = findViewById(R.id.tabExplore);
        tabMovies = findViewById(R.id.tabMovies);
        tabShows = findViewById(R.id.tabShows);
        tabLive = findViewById(R.id.tabLive);
        btnRotatePicks = findViewById(R.id.btnRotatePicks);
        btnDrawerHub = findViewById(R.id.btnDrawerHub);

        pickCards[0] = findViewById(R.id.pickCard0);
        pickCards[1] = findViewById(R.id.pickCard1);
        pickCards[2] = findViewById(R.id.pickCard2);
        pickImgs[0] = findViewById(R.id.pickImg0);
        pickImgs[1] = findViewById(R.id.pickImg1);
        pickImgs[2] = findViewById(R.id.pickImg2);
        pickTitles[0] = findViewById(R.id.pickTitle0);
        pickTitles[1] = findViewById(R.id.pickTitle1);
        pickTitles[2] = findViewById(R.id.pickTitle2);
        pickMetas[0] = findViewById(R.id.pickMeta0);
        pickMetas[1] = findViewById(R.id.pickMeta1);
        pickMetas[2] = findViewById(R.id.pickMeta2);

        for (int i = 0; i < 3; i++) {
            applyRoundedClip(pickImgs[i], 14f);
        }

        if (trendingSection == null || tabExplore == null || pickCards[0] == null) return;

        selectTrendingTab(FreeMyTvRepository.TAB_EXPLORE, false);

        TextView[] tabs = {tabExplore, tabMovies, tabShows, tabLive};
        final Runnable debouncedTabBind = () -> {
            bindTrendingPicks();
            animateCardsStagger();
        };
        for (int i = 0; i < tabs.length; i++) {
            final int tabIdx = i;
            TextView tab = tabs[i];
            if (tab == null) continue;
            tab.setOnClickListener(v -> {
                handler.removeCallbacks(debouncedTabBind);
                selectTrendingTab(tabIdx, true);
            });
            tab.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    hideGlass();
                    if (activeTrendingTab != tabIdx) {
                        selectTrendingTab(tabIdx, false);
                        handler.removeCallbacks(debouncedTabBind);
                        handler.postDelayed(debouncedTabBind, 45L);
                    }
                }
                springScale(v, hasFocus ? 1.05f : 1f);
            });
            tab.setOnKeyListener((v, keyCode, event) -> {
                if (isSelectKey(keyCode)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        springScale(v, 0.97f);
                    } else if (event.getAction() == KeyEvent.ACTION_UP) {
                        springScale(v, v.hasFocus() ? 1.05f : 1f);
                    }
                    return false;
                }
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    View topTarget = (btnInputs != null && btnInputs.getVisibility() == View.VISIBLE) ? btnInputs : firstTopButton();
                    if (topTarget != null) topTarget.requestFocus();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (pickCards[0] != null) pickCards[0].requestFocus();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    if (tabIdx > 0 && tabs[tabIdx - 1] != null) tabs[tabIdx - 1].requestFocus();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (tabIdx < tabs.length - 1 && tabs[tabIdx + 1] != null) {
                        tabs[tabIdx + 1].requestFocus();
                    } else if (btnRotatePicks != null) {
                        btnRotatePicks.requestFocus();
                    } else if (btnDrawerHub != null) {
                        btnDrawerHub.requestFocus();
                    }
                    return true;
                }
                return false;
            });
        }

        if (btnRotatePicks != null) {
            btnRotatePicks.setOnClickListener(v -> {
                FreeMyTvRepository.get(this).rotateNextPicks();
                animateCardsStagger();
            });
            btnRotatePicks.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) hideGlass();
                springScale(v, hasFocus ? 1.05f : 1f);
            });
            btnRotatePicks.setOnKeyListener((v, keyCode, event) -> {
                if (isSelectKey(keyCode)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        springScale(v, 0.97f);
                    } else if (event.getAction() == KeyEvent.ACTION_UP) {
                        springScale(v, v.hasFocus() ? 1.05f : 1f);
                    }
                    return false;
                }
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    View sBtn = findViewById(R.id.btnSettings);
                    if (sBtn != null) sBtn.requestFocus();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (pickCards[1] != null) pickCards[1].requestFocus();
                    else if (pickCards[0] != null) pickCards[0].requestFocus();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    if (tabLive != null) tabLive.requestFocus();
                    else if (tabShows != null) tabShows.requestFocus();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (btnDrawerHub != null) btnDrawerHub.requestFocus();
                    return true;
                }
                return false;
            });
        }

        if (btnDrawerHub != null) {
            btnDrawerHub.setOnClickListener(v -> showFmtvDrawerDialog());
            btnDrawerHub.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) hideGlass();
                springScale(v, hasFocus ? 1.05f : 1f);
            });
            btnDrawerHub.setOnKeyListener((v, keyCode, event) -> {
                if (isSelectKey(keyCode)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        springScale(v, 0.97f);
                    } else if (event.getAction() == KeyEvent.ACTION_UP) {
                        springScale(v, v.hasFocus() ? 1.05f : 1f);
                    }
                    return false;
                }
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    View sBtn = findViewById(R.id.btnSettings);
                    if (sBtn != null) sBtn.requestFocus();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (pickCards[2] != null) pickCards[2].requestFocus();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    if (btnRotatePicks != null) btnRotatePicks.requestFocus();
                    else if (tabLive != null) tabLive.requestFocus();
                    else if (tabShows != null) tabShows.requestFocus();
                    return true;
                }
                return keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
            });
        }

        for (int i = 0; i < 3; i++) {
            final int cardIdx = i;
            View card = pickCards[i];
            if (card == null) continue;
            card.setOnClickListener(v -> showPickDetailsDialog(cardIdx));
            card.setOnLongClickListener(v -> {
                launchTrendingPick(cardIdx);
                return true;
            });
            card.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    hideGlass();
                    if (cardIdx < currentPicks.size() && ambientGlow) {
                        int accent = currentPicks.get(cardIdx).accentColor;
                        if (animations && !reducedMotion && !glowSnap) {
                            transitionAmbient(accent);
                        } else {
                            setAmbient(accent);
                            ambient.setAlpha(ambientTargetAlpha());
                        }
                    }
                }
                springScale(v, hasFocus ? 1.038f : 1f);
            });
            card.setOnKeyListener((v, keyCode, event) -> {
                if (isSelectKey(keyCode)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        springScale(v, 0.97f);
                    } else if (event.getAction() == KeyEvent.ACTION_UP) {
                        springScale(v, v.hasFocus() ? 1.038f : 1f);
                    }
                    return false;
                }
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    if (cardIdx == 2 && btnDrawerHub != null) {
                        btnDrawerHub.requestFocus();
                    } else if (cardIdx == 1 && btnRotatePicks != null) {
                        btnRotatePicks.requestFocus();
                    } else {
                        focusActiveTrendingTab();
                    }
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    int dockFilled = Math.max(1, adapter.dockFilled());
                    int targetCol = mapBillboardCardToDockCol(cardIdx, dockFilled);
                    focusTile(targetCol);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    if (cardIdx > 0 && pickCards[cardIdx - 1] != null && pickCards[cardIdx - 1].getVisibility() == View.VISIBLE) {
                        pickCards[cardIdx - 1].requestFocus();
                    }
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (cardIdx < 2 && pickCards[cardIdx + 1] != null && pickCards[cardIdx + 1].getVisibility() == View.VISIBLE) {
                        pickCards[cardIdx + 1].requestFocus();
                    }
                    return true;
                }
                return false;
            });
        }

        updateTrendingVisibility();
        applyDynamicBillboardTheme(MaterialThemeHelper.getPalette(this));
        bindTrendingPicks();
    }

    private static boolean isSelectKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    private void springScale(View v, float targetScale) {
        if (v == null) return;
        v.animate().cancel();
        if (!animations || reducedMotion) {
            v.setScaleX(targetScale);
            v.setScaleY(targetScale);
            return;
        }
        v.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(135)
                .setInterpolator(EASE_OUT_EMIL)
                .start();
    }

    private void animateCardsStagger() {
        if (!animations || reducedMotion) return;
        for (int i = 0; i < pickCards.length; i++) {
            View card = pickCards[i];
            if (card != null && card.getVisibility() == View.VISIBLE) {
                card.animate().cancel();
                card.setAlpha(0.84f);
                card.setTranslationY(4f * density);
                card.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(i * 42L)
                        .setDuration(165)
                        .setInterpolator(EASE_OUT_EMIL)
                        .start();
            }
        }
    }

    private void focusActiveTrendingTab() {
        if (activeTrendingTab == FreeMyTvRepository.TAB_MOVIES && tabMovies != null) {
            tabMovies.requestFocus();
        } else if (activeTrendingTab == FreeMyTvRepository.TAB_SHOWS && tabShows != null) {
            tabShows.requestFocus();
        } else if (activeTrendingTab == FreeMyTvRepository.TAB_LIVE && tabLive != null) {
            tabLive.requestFocus();
        } else if (tabExplore != null) {
            tabExplore.requestFocus();
        }
    }

    private static final android.view.animation.Interpolator EASE_OUT_EMIL =
            new android.view.animation.PathInterpolator(0.23f, 1f, 0.32f, 1f);
    private static final android.view.animation.Interpolator EASE_DRAWER_EMIL =
            new android.view.animation.PathInterpolator(0.32f, 0.72f, 0f, 1f);

    private void selectTrendingTab(int tab, boolean refresh) {
        activeTrendingTab = tab;
        if (tabExplore != null) tabExplore.setSelected(tab == FreeMyTvRepository.TAB_EXPLORE);
        if (tabMovies != null) tabMovies.setSelected(tab == FreeMyTvRepository.TAB_MOVIES);
        if (tabShows != null) tabShows.setSelected(tab == FreeMyTvRepository.TAB_SHOWS);
        if (tabLive != null) tabLive.setSelected(tab == FreeMyTvRepository.TAB_LIVE);
        if (trendingHeaderTitle != null) {
            if (tab == FreeMyTvRepository.TAB_MOVIES) {
                trendingHeaderTitle.setText("Películas en tendencia");
            } else if (tab == FreeMyTvRepository.TAB_SHOWS) {
                trendingHeaderTitle.setText("Series destacadas");
            } else if (tab == FreeMyTvRepository.TAB_LIVE) {
                trendingHeaderTitle.setText("Deportes y TV en directo");
            } else {
                trendingHeaderTitle.setText(FreeMyTvRepository.periodTitleSpanish());
            }
        }
        if (refresh) {
            bindTrendingPicks();
            animateCardsStagger();
        }
    }

    private void updateTrendingVisibility() {
        if (trendingSection == null) return;
        String activeLayout = AuraLayoutEngine.getActiveLayout(this);
        boolean enabled = AuraLayoutEngine.shouldFetchTrendingFeeds(
                activeLayout, FreeMyTvRepository.isTrendingEnabled(this));
        trendingSection.setVisibility(enabled ? View.VISIBLE : View.GONE);
        LinearLayout dynZone = findViewById(R.id.auraDynamicLayoutZone);
        if (dynZone != null) {
            AuraLayoutEngine.applyToMainActivity(this, dynZone, trendingSection, findViewById(R.id.clock), hero);
        }
        LinearLayout folderBar = findViewById(R.id.auraFolderBar);
        if (folderBar != null) {
            AuraFoldersManager.bindFolderBar(this, folderBar);
        }
        NowPlayingMonitor.AudioVisualizerView vis = findViewById(R.id.audioVisualizer);
        if (vis != null) {
            vis.setBarColor(MaterialThemeHelper.getPalette(this).primaryAccent);
        }
        if (hero != null) {
            if (enabled || AuraLayoutEngine.LAYOUT_BENTO.equals(activeLayout)
                    || AuraLayoutEngine.LAYOUT_BAUHAUS.equals(activeLayout)) {
                hero.setVisibility(View.GONE);
                hero.setAlpha(0f);
                heroShown = false;
            } else if (Config.load(this).dockTitle || AuraLayoutEngine.LAYOUT_CAROUSEL.equals(activeLayout)) {
                hero.setVisibility(View.VISIBLE);
            }
        }
        updateHeroBackdrop();
        if (grid != null) grid.requestLayout();
    }

    private void applyRoundedClip(View v, float radiusDp) {
        if (v == null) return;
        final float radiusPx = radiusDp * density;
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        v.setClipToOutline(true);
    }

    private void bindTrendingPicks() {
        if (trendingSection == null || trendingSection.getVisibility() != View.VISIBLE) return;
        if (trendingHeaderTitle != null && activeTrendingTab == FreeMyTvRepository.TAB_EXPLORE) {
            trendingHeaderTitle.setText(FreeMyTvRepository.periodTitleSpanish());
        }
        FreeMyTvRepository repo = FreeMyTvRepository.get(this);
        currentPicks = repo.getPicksForTab(activeTrendingTab);
        for (int i = 0; i < 3; i++) {
            if (pickCards[i] == null) continue;
            if (i >= currentPicks.size()) {
                pickCards[i].setVisibility(View.INVISIBLE);
                continue;
            }
            pickCards[i].setVisibility(View.VISIBLE);
            FreeMyTvRepository.Pick pick = currentPicks.get(i);
            if (i == 0) {
                // Hero card bitmap already renders the large title; show editorial subtitle + contextual hint below
                String editorial = (pick.subtitle != null && !pick.subtitle.isEmpty())
                        ? pick.subtitle
                        : ((pick.genre != null ? pick.genre : "Destacado") + " · " + pick.serviceName);
                if (pickTitles[0] != null) pickTitles[0].setText(editorial);
                if (pickMetas[0] != null) {
                    String svc = (pick.serviceName != null && !pick.serviceName.isEmpty()) ? pick.serviceName : "app";
                    pickMetas[0].setText("Pulsa OK para ficha y tráiler  ·  Mantén OK para abrir en " + svc);
                }
            } else {
                if (pickTitles[i] != null) pickTitles[i].setText(pick.title);
                if (pickMetas[i] != null) pickMetas[i].setText(pick.subtitle);
            }
            if (pickImgs[i] != null) {
                int measuredW = pickImgs[i].getWidth();
                int measuredH = pickImgs[i].getHeight();
                int targetW = measuredW > 0 ? measuredW : (int) ((i == 0 ? 404 : 190) * density);
                int targetH = measuredH > 0 ? measuredH : (int) (132 * density);
                Bitmap bmp = repo.getCardBitmap(pick, targetW, targetH);
                if (bmp != null) pickImgs[i].setImageBitmap(bmp);
            }
        }
    }

    private void launchTrendingPick(int index) {
        if (index < 0 || index >= currentPicks.size()) return;
        launchPickObject(currentPicks.get(index));
    }

    private void launchPickObject(FreeMyTvRepository.Pick pick) {
        if (pick == null) return;
        if (pick.targetPkg != null && !pick.targetPkg.isEmpty()) {
            Intent launch = getPackageManager().getLeanbackLaunchIntentForPackage(pick.targetPkg);
            if (launch == null) launch = getPackageManager().getLaunchIntentForPackage(pick.targetPkg);
            if (launch != null) {
                LastOpened.record(this, pick.targetPkg);
                open(launch);
                return;
            }
        }
        Toast.makeText(this, "Abriendo " + pick.serviceName + " — " + pick.title, Toast.LENGTH_SHORT).show();
        RemoteKeys.launch(this, MaterialThemeHelper.getMiButtonPackage(this));
    }

    private void launchPickTrailer(FreeMyTvRepository.Pick pick) {
        if (pick == null) return;
        String query = (pick.searchQuery != null && !pick.searchQuery.isEmpty())
                ? pick.searchQuery : (pick.title + " trailer español");
        String encoded = Uri.encode(query);
        Uri ytUri = Uri.parse("https://www.youtube.com/results?search_query=" + encoded);

        String[] videoApps = {
                "com.google.android.youtube.tv",
                "com.teamsmart.videomanager.tv",
                "org.smarttube.stable",
                "com.liskovsoft.smarttubetv.beta",
                "com.google.android.youtube"
        };
        for (String pkg : videoApps) {
            try {
                Intent searchIntent = new Intent(Intent.ACTION_SEARCH);
                searchIntent.setPackage(pkg);
                searchIntent.putExtra("query", query);
                searchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (searchIntent.resolveActivity(getPackageManager()) != null) {
                    startActivity(searchIntent);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Intent viewIntent = new Intent(Intent.ACTION_VIEW, ytUri);
            viewIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(viewIntent);
        } catch (Throwable t) {
            Toast.makeText(this, "Tráiler: " + pick.title, Toast.LENGTH_SHORT).show();
        }
    }

    private void showPickDetailsDialog(int cardIndex) {
        if (cardIndex < 0 || cardIndex >= currentPicks.size()) return;
        if (pickDetailsDialog != null && pickDetailsDialog.isShowing()) {
            pickDetailsDialog.dismiss();
        }
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View view = getLayoutInflater().inflate(R.layout.dialog_pick_details, null);
        dialog.setContentView(view);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.78f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }

        final int[] activeIdx = {cardIndex};
        Runnable bindModal = () -> {
            if (activeIdx[0] >= currentPicks.size()) activeIdx[0] = 0;
            if (currentPicks.isEmpty()) return;
            FreeMyTvRepository.Pick pick = currentPicks.get(activeIdx[0]);

            ImageView posterIv = view.findViewById(R.id.pickDetailPoster);
            TextView badgeTv = view.findViewById(R.id.pickDetailBadge);
            TextView titleTv = view.findViewById(R.id.pickDetailTitle);
            TextView subTv = view.findViewById(R.id.pickDetailSubtitle);
            TextView synTv = view.findViewById(R.id.pickDetailSynopsis);
            TextView btnPlay = view.findViewById(R.id.pickBtnWatch);
            TextView btnTrailer = view.findViewById(R.id.pickBtnTrailer);
            TextView btnClose = view.findViewById(R.id.pickBtnClose);

            if (posterIv != null) {
                applyRoundedClip(posterIv, 14f);
                int pw = (int) (172 * density);
                int ph = (int) (256 * density);
                Bitmap posterBmp = FreeMyTvRepository.get(this).getPosterBitmap(pick, pw, ph);
                if (posterBmp != null) posterIv.setImageBitmap(posterBmp);
            }
            if (badgeTv != null) {
                String badge = (pick.serviceName != null ? pick.serviceName.toUpperCase(Locale.ROOT) : "DESTACADO")
                        + "   ·   " + (pick.rating != null ? pick.rating : "★ 8.5")
                        + (pick.year != null && !pick.year.isEmpty() ? "   ·   " + pick.year : "")
                        + (pick.genre != null && !pick.genre.isEmpty() ? "   ·   " + pick.genre.toUpperCase(Locale.ROOT) : "");
                badgeTv.setText(badge);
            }
            if (titleTv != null) titleTv.setText(pick.title);
            if (subTv != null) subTv.setText(pick.subtitle);
            if (synTv != null) {
                synTv.setText(pick.synopsis != null && !pick.synopsis.isEmpty()
                        ? pick.synopsis
                        : "Contenido recomendado disponible directamente en tu televisor Xiaomi TV.");
            }
            if (btnPlay != null) {
                btnPlay.setText("▶ Ver en " + (pick.serviceName != null ? pick.serviceName : "App"));
                btnPlay.setOnClickListener(v -> {
                    dialog.dismiss();
                    launchPickObject(pick);
                });
            }
            if (btnTrailer != null) {
                btnTrailer.setOnClickListener(v -> {
                    dialog.dismiss();
                    launchPickTrailer(pick);
                });
            }
            if (btnClose != null) {
                btnClose.setOnClickListener(v -> dialog.dismiss());
            }
        };

        bindModal.run();

        TextView btnPlay = view.findViewById(R.id.pickBtnWatch);
        TextView btnTrailer = view.findViewById(R.id.pickBtnTrailer);
        TextView btnNext = view.findViewById(R.id.pickBtnNext);
        TextView btnClose = view.findViewById(R.id.pickBtnClose);
        attachInteractiveModalButton(btnPlay);
        attachInteractiveModalButton(btnTrailer);
        attachInteractiveModalButton(btnNext);
        attachInteractiveModalButton(btnClose);
        if (btnNext != null) {
            btnNext.setOnClickListener(v -> {
                FreeMyTvRepository.get(this).rotateNextPicks();
                bindTrendingPicks();
                bindModal.run();
            });
        }
        if (btnPlay != null) btnPlay.requestFocus();

        pickDetailsDialog = dialog;
        if (animations && !reducedMotion) {
            view.setAlpha(0f);
            view.setScaleX(0.95f);
            view.setScaleY(0.95f);
            dialog.show();
            view.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(200)
                    .setInterpolator(EASE_DRAWER_EMIL)
                    .start();
        } else {
            dialog.show();
        }
    }

    @Override
    public void onWeatherUpdated(FreeMyTvRepository.WeatherInfo weather) {
        updateM3StatusLine();
        if (MaterialThemeHelper.PRESET_SOLAR.equals(MaterialThemeHelper.getCurrentPreset(this))) {
            applyMaterialTheme();
        }
    }

    @Override
    public void onPicksUpdated() {
        bindTrendingPicks();
    }

    private void showFmtvDrawerDialog() {
        if (fmtvDrawerDialog != null && fmtvDrawerDialog.isShowing()) {
            fmtvDrawerDialog.dismiss();
        }
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View view = getLayoutInflater().inflate(R.layout.dialog_fmtv_drawer, null);
        dialog.setContentView(view);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }

        TextView spoken = view.findViewById(R.id.drawerSpokenClock);
        if (spoken != null) spoken.setText(MaterialThemeHelper.getSpanishSpokenTime());

        FreeMyTvRepository.WeatherInfo wx = FreeMyTvRepository.get(this).getWeather();
        if (wx != null) {
            TextView cityTv = view.findViewById(R.id.drawerWeatherCity);
            TextView tempTv = view.findViewById(R.id.drawerWeatherTemp);
            TextView condTv = view.findViewById(R.id.drawerWeatherCond);
            TextView hiLoTv = view.findViewById(R.id.drawerWeatherHiLo);
            TextView sunTv = view.findViewById(R.id.drawerWeatherSun);
            TextView hourlyTv = view.findViewById(R.id.drawerWeatherHourly);

            if (cityTv != null) cityTv.setText("CLIMA EN DIRECTO · " + wx.city.toUpperCase(Locale.ROOT) + " · OK → 5 DÍAS");
            if (tempTv != null) tempTv.setText(wx.emoji() + " " + wx.tempC + "°C");
            if (condTv != null) condTv.setText(wx.conditionSpanish());
            if (hiLoTv != null) hiLoTv.setText("Máx. " + wx.maxC + "°C   ·   Mín. " + wx.minC + "°C");
            if (sunTv != null) sunTv.setText("🌅 Amanecer " + wx.sunrise + "   ·   🌇 Atardecer " + wx.sunset);
            if (hourlyTv != null) {
                if (wx.nextHours.isEmpty()) {
                    hourlyTv.setText("Previsión estable para las próximas horas en " + wx.city);
                } else {
                    StringBuilder sb = new StringBuilder("Próximas horas:  ");
                    for (int i = 0; i < wx.nextHours.size(); i++) {
                        FreeMyTvRepository.HourForecast hf = wx.nextHours.get(i);
                        if (i > 0) sb.append("    ·    ");
                        sb.append(hf.hourLabel).append(" ").append(FreeMyTvRepository.codeToEmoji(hf.weatherCode, hf.isDay))
                                .append(" ").append(hf.tempC).append("°");
                    }
                    hourlyTv.setText(sb.toString());
                }
            }
        }

        populateDrawerSystemStats(view);

        View btnOpt = view.findViewById(R.id.drawerBtnOptimize);
        TextView btnNight = view.findViewById(R.id.drawerBtnNightMode);
        TextView btnBt = view.findViewById(R.id.drawerBtnBluetooth);
        View btnClockSaver = view.findViewById(R.id.drawerBtnClockSaver);
        View btnInp = view.findViewById(R.id.drawerBtnInputs);
        View btnApps = view.findViewById(R.id.drawerBtnAllApps);
        View btnClose = view.findViewById(R.id.drawerBtnClose);

        // New v2.5 Smart TV & CleanYourTV Controls
        View btnRecents = view.findViewById(R.id.drawerBtnRecents);
        View btnContinue = view.findViewById(R.id.drawerBtnContinue);
        View btnBlackout = view.findViewById(R.id.drawerBtnBlackout);
        View btnSearch = view.findViewById(R.id.drawerBtnSearch);
        View btnQr = view.findViewById(R.id.drawerBtnQr);
        TextView btnProfile = view.findViewById(R.id.drawerBtnProfile);
        View btnThemeStudio = view.findViewById(R.id.drawerBtnThemeStudio);
        View btnInspector = view.findViewById(R.id.drawerBtnInspector);
        View btnMiMapper = view.findViewById(R.id.drawerBtnMiMapper);
        View btnWorldClock = view.findViewById(R.id.drawerBtnWorldClock);
        View btnFiles = view.findViewById(R.id.drawerBtnFiles);
        View btnLayoutMode = view.findViewById(R.id.drawerBtnLayoutMode);
        View btnFolders = view.findViewById(R.id.drawerBtnFolders);
        View btnAuraLock = view.findViewById(R.id.drawerBtnAuraLock);
        View btnDebloat = view.findViewById(R.id.drawerBtnDebloat);
        View btnUpdate = view.findViewById(R.id.drawerBtnUpdate);
        View weatherCard = view.findViewById(R.id.drawerWeatherCard);
        View sysDns = view.findViewById(R.id.drawerSysDns);
        View sysMi = view.findViewById(R.id.drawerSysMiBtn);
        View scoreboardTv = view.findViewById(R.id.drawerScoreboardText);

        View[] interactiveViews = {
                btnOpt, btnInp, btnApps, btnClose,
                btnRecents, btnContinue, btnBlackout, btnSearch, btnQr, btnProfile,
                btnNight, btnBt, btnClockSaver, btnThemeStudio, btnInspector, btnMiMapper, btnWorldClock, btnFiles,
                btnLayoutMode, btnFolders, btnAuraLock, btnDebloat, btnUpdate,
                weatherCard, sysDns, sysMi, scoreboardTv
        };
        for (View iv : interactiveViews) attachInteractiveModalButton(iv);

        if (btnOpt != null) {
            btnOpt.setOnClickListener(v -> {
                runOptimizeRam();
                populateDrawerSystemStats(view);
            });
            btnOpt.requestFocus();
        }
        if (btnRecents != null) {
            btnRecents.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showRecentAppsDialog(this);
            });
        }
        if (btnContinue != null) {
            btnContinue.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showContinueWatchingDialog(this);
            });
        }
        if (btnBlackout != null) {
            btnBlackout.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showBlackoutOverlay(this);
            });
        }
        if (btnSearch != null) {
            btnSearch.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showUniversalSearchDialog(this);
            });
        }
        if (btnQr != null) {
            btnQr.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showCompanionQrDialog(this);
            });
        }
        if (btnProfile != null) {
            btnProfile.setText("👤 " + SmartTvFeatures.getActiveProfileLabel(this));
            btnProfile.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showProfileSwitcherDialog(this);
            });
        }
        if (btnNight != null) {
            btnNight.setText("🌙 Filtro Noche: " + MaterialThemeHelper.getNightModeLabel(this));
            btnNight.setOnClickListener(v -> {
                MaterialThemeHelper.cycleNightModeLevel(this);
                updateNightModeFilter();
                updateM3StatusLine();
                String label = MaterialThemeHelper.getNightModeLabel(this);
                btnNight.setText("🌙 Filtro Noche: " + label);
                Toast.makeText(this, "🌙 Modo Noche: " + label, Toast.LENGTH_SHORT).show();
            });
        }
        if (btnBt != null) {
            btnBt.setText(MaterialThemeHelper.getBluetoothAudioStatus(this));
            btnBt.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showBluetoothQuickDialog(this);
            });
        }
        if (btnClockSaver != null) {
            btnClockSaver.setOnClickListener(v -> {
                dialog.dismiss();
                startActivity(new Intent(this, ClockActivity.class));
            });
        }
        if (btnThemeStudio != null) {
            btnThemeStudio.setOnClickListener(v -> {
                dialog.dismiss();
                ThemeGallery.showThemeGalleryDialog(this);
            });
        }
        if (btnInspector != null) {
            btnInspector.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showTvInspectorDialog(this);
            });
        }
        if (btnMiMapper != null) {
            btnMiMapper.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showButtonMapperDialog(this);
            });
        }
        if (btnWorldClock != null) {
            btnWorldClock.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showWorldClockDialog(this);
            });
        }
        if (btnFiles != null) {
            btnFiles.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.openFileManager(this);
            });
        }
        if (btnLayoutMode != null) {
            btnLayoutMode.setOnClickListener(v -> {
                dialog.dismiss();
                AuraLayoutEngine.showLayoutPickerDialog(this);
            });
        }
        if (btnFolders != null) {
            btnFolders.setOnClickListener(v -> {
                dialog.dismiss();
                AuraFoldersManager.showFoldersManagerDialog(this);
            });
        }
        if (btnAuraLock != null) {
            btnAuraLock.setOnClickListener(v -> {
                dialog.dismiss();
                AuraLockManager.showAuraLockDashboardDialog(this);
            });
        }
        if (btnDebloat != null) {
            btnDebloat.setOnClickListener(v -> {
                dialog.dismiss();
                MultiBrandDebloater.showDebloatStudioDialog(this);
            });
        }
        if (btnUpdate != null) {
            btnUpdate.setOnClickListener(v -> {
                dialog.dismiss();
                OtaUpdater.showUpdateDialog(this);
            });
        }
        if (weatherCard != null) {
            weatherCard.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showWeatherForecastDialog(this);
            });
        }
        if (sysDns != null) {
            sysDns.setOnClickListener(v -> {
                String msg = MaterialThemeHelper.toggleAdGuardDns(this);
                populateDrawerSystemStats(view);
                updateM3StatusLine();
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            });
        }
        if (sysMi != null) {
            sysMi.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showButtonMapperDialog(this);
            });
        }
        if (scoreboardTv != null) {
            scoreboardTv.setOnClickListener(v -> {
                dialog.dismiss();
                SmartTvFeatures.showScoreboardDialog(this);
            });
        }
        if (btnInp != null) {
            btnInp.setOnClickListener(v -> {
                dialog.dismiss();
                showInputs();
            });
        }
        if (btnApps != null) {
            btnApps.setOnClickListener(v -> {
                dialog.dismiss();
                onLibraryRequested();
            });
        }
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        fmtvDrawerDialog = dialog;
        if (animations && !reducedMotion) {
            view.setAlpha(0f);
            view.setScaleX(0.96f);
            view.setScaleY(0.96f);
            dialog.show();
            view.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(210)
                    .setInterpolator(EASE_DRAWER_EMIL)
                    .start();
        } else {
            dialog.show();
        }
    }

    private void populateDrawerSystemStats(View view) {
        TextView sysRam = view.findViewById(R.id.drawerSysRam);
        TextView sysCpu = view.findViewById(R.id.drawerSysCpu);
        TextView sysStorage = view.findViewById(R.id.drawerSysStorage);
        TextView sysDns = view.findViewById(R.id.drawerSysDns);
        TextView sysMi = view.findViewById(R.id.drawerSysMiBtn);
        TextView scoreboardTv = view.findViewById(R.id.drawerScoreboardText);

        android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null && sysRam != null) {
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            long freeMb = mi.availMem / (1024L * 1024L);
            long totalMb = Math.max(1L, mi.totalMem / (1024L * 1024L));
            int pct = (int) Math.round((freeMb * 100.0) / totalMb);
            sysRam.setText("⚡ RAM libre: " + freeMb + " MB / " + totalMb + " MB (" + pct + "%)");
        }
        if (sysCpu != null) {
            sysCpu.setText("⚙️ " + MaterialThemeHelper.getCpuAndTempSummary() + "  ·  " + Build.MODEL);
        }
        if (sysStorage != null) {
            String freeGb = formatGb(Environment.getDataDirectory().getFreeSpace());
            String totalGb = formatGb(Environment.getDataDirectory().getTotalSpace());
            sysStorage.setText("💾 Almacenamiento interno: " + freeGb + " libres de " + totalGb);
        }
        if (sysDns != null) {
            boolean adguard = MaterialThemeHelper.isAdGuardDnsActive(this);
            sysDns.setText(adguard
                    ? "🛡️ AdGuard DNS: ACTIVO (Pulsa OK para desactivar)"
                    : "🌐 AdGuard DNS: Inactivo (Pulsa OK para activar)");
        }
        if (sysMi != null) {
            String tap1 = SmartTvFeatures.describeAction(this, SmartTvFeatures.getMiTapAction(this, 1));
            String tap2 = SmartTvFeatures.describeAction(this, SmartTvFeatures.getMiTapAction(this, 2));
            sysMi.setText("🎯 Botón Mi: 1x " + tap1 + " · 2x " + tap2);
        }
        if (scoreboardTv != null) {
            scoreboardTv.setText(MaterialThemeHelper.getStreamingScoreboardSummary(this));
        }
    }

    // ---- launcher settings, hold OK, tile menu and module cards -----------------------------------

    private void showSettingsMenu() {
        View anchor = findViewById(R.id.btnSettings);
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        PopupWindow popup = glassPopup(panel, (int) (340 * density));
        addMenuTextRow(rows, popup, getString(R.string.m3_open_drawer_hub), this::showFmtvDrawerDialog);
        addMenuTextRow(rows, popup, "🗂️ Apps Recientes y Multitarea", () -> SmartTvFeatures.showRecentAppsDialog(this));
        addMenuTextRow(rows, popup, "🎬 Seguir Viendo (Streaming)", () -> SmartTvFeatures.showContinueWatchingDialog(this));
        addMenuTextRow(rows, popup, "🔎 Buscador Universal (Voz / Cine)", () -> SmartTvFeatures.showUniversalSearchDialog(this));
        addMenuTextRow(rows, popup, "🌑 Pantalla Negra (Solo Audio)", () -> SmartTvFeatures.showBlackoutOverlay(this));
        addMenuTextRow(rows, popup, "📲 Conectar Móvil (Código QR)", () -> SmartTvFeatures.showCompanionQrDialog(this));
        addMenuTextRow(rows, popup, "👤 Perfil: " + SmartTvFeatures.getActiveProfileLabel(this), () -> SmartTvFeatures.showProfileSwitcherDialog(this));
        boolean trendingOn = FreeMyTvRepository.isTrendingEnabled(this);
        addMenuTextRow(rows, popup, getString(trendingOn ? R.string.m3_toggle_trending_on : R.string.m3_toggle_trending_off), () -> {
            FreeMyTvRepository.setTrendingEnabled(this, !trendingOn);
            updateTrendingVisibility();
            bindTrendingPicks();
        });
        addSeparator(rows);
        addMenuTextRow(rows, popup, "📐 Diseño de Pantalla (4 Layouts: Hero · Carousel · Bento · Bauhaus)", () -> AuraLayoutEngine.showLayoutPickerDialog(this));
        addMenuTextRow(rows, popup, "📁 Carpetas y Categorías de Apps", () -> AuraFoldersManager.showFoldersManagerDialog(this));
        addMenuTextRow(rows, popup, "🔒 Aura Lock (PIN) y Tiempo de Pantalla", () -> AuraLockManager.showAuraLockDashboardDialog(this));
        addMenuTextRow(rows, popup, "🧹 Asistente Debloat Multi-Marca", () -> MultiBrandDebloater.showDebloatStudioDialog(this));
        addMenuTextRow(rows, popup, "🏠 Verificar Launcher Predeterminado (Home)", () -> FirmwareHandoverHelper.showHomeHandoverDialog(this));
        addMenuTextRow(rows, popup, "🎨 Galería Visual de Temas (37 Temas + Fotos)", () -> ThemeGallery.showThemeGalleryDialog(this));
        addMenuTextRow(rows, popup, getString(R.string.m3_wallpaper_menu), () -> showWallpaperSubmenu(anchor));
        addMenuTextRow(rows, popup, "⚙️ Estilo Fino (Dock, Cristal y Festivales)", () -> SmartTvFeatures.showThemeAndFestivalDialog(this));
        addMenuTextRow(rows, popup, getString(R.string.m3_dim_menu, MaterialThemeHelper.getDimPercent(this)), () -> showDimSubmenu(anchor));
        addMenuTextRow(rows, popup, getString(R.string.m3_night_mode_menu, MaterialThemeHelper.getNightModeLabel(this)), () -> {
            MaterialThemeHelper.cycleNightModeLevel(this);
            updateNightModeFilter();
            updateM3StatusLine();
        });
        addMenuTextRow(rows, popup, getString(R.string.m3_bluetooth_audio_menu), () -> SmartTvFeatures.showBluetoothQuickDialog(this));
        addMenuTextRow(rows, popup, "🎮 Botón Mi del Mando (1x / 2x / 3x)", () -> SmartTvFeatures.showButtonMapperDialog(this));
        addMenuTextRow(rows, popup, "🔍 Inspector Hardware, Códecs y Mando", () -> SmartTvFeatures.showTvInspectorDialog(this));
        addMenuTextRow(rows, popup, "🔄 Buscar Actualización (GitHub OTA)", () -> OtaUpdater.showUpdateDialog(this));
        addMenuTextRow(rows, popup, getString(R.string.m3_optimize_ram), this::runOptimizeRam);
        int sleepRem = MaterialThemeHelper.getSleepRemainingMinutes();
        String sleepState = sleepRem > 0 ? getString(R.string.m3_sleep_minutes, sleepRem) : getString(R.string.m3_sleep_off);
        addMenuTextRow(rows, popup, getString(R.string.m3_sleep_timer_menu, sleepState), () -> showSleepTimerSubmenu(anchor));
        addMenuTextRow(rows, popup, getString(R.string.m3_start_screensaver), () -> startActivity(new Intent(this, ClockActivity.class)));
        addSeparator(rows);
        if (!launcherSettingsButton) {
            addSettingsMenuRow(rows, popup, R.string.launcher_settings, () -> startActivityForResult(
                    new Intent(this, LauncherSettingsActivity.class), LAUNCHER_SETTINGS_REQUEST));
        }
        if (SystemSettings.vendorIntent(this) != null) {
            addSettingsMenuRow(rows, popup, R.string.native_settings, () -> {
                Intent vendor = SystemSettings.vendorIntent(this);
                if (vendor != null) open(vendor);
            });
        }
        if (moduleCards) addSettingsMenuRow(rows, popup, R.string.module_cards, this::showModuleCards);
        if (dockRow) addSettingsMenuRow(rows, popup, R.string.dock_edit, this::startDockEdit);
        addSettingsMenuRow(rows, popup, R.string.reorder, this::toggleReorder);
        if (HomeKeyService.canOpenPowerMenu()) addSettingsMenuRow(rows, popup, R.string.power_menu, HomeKeyService::openPowerMenu);
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        popup.setWidth(Math.max((int) (310 * density), panel.getMeasuredWidth()));
        dropIn(popup, panel, anchor, getResources().getBoolean(R.bool.rtl_menu_bar)
                ? Gravity.START : Gravity.END);
        rows.getChildAt(0).requestFocus();
    }

    @Override
    public void onOpenInput(String inputId) {
        openInput(inputId);
    }

    private static final long HOLD_OK_MS = 550;
    private long holdOkDown = -1;
    private int holdOkPosition = -1;
    private String holdOkKey;
    private boolean holdOkFired;
    private final Runnable holdOkTimer = this::fireHoldOk;

    private static boolean isOkKey(int code) {
        return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A;
    }

    private boolean holdOk(KeyEvent event) {
        if (!tileMenuEnabled || !isOkKey(event.getKeyCode())) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() == 0) {
                holdOkFired = false;
                handler.removeCallbacks(holdOkTimer);
                holdOkPosition = reordering || openPopup != null || cardPrompt != null ? -1 : focusedTilePosition();
                holdOkKey = holdOkPosition < 0 || holdOkPosition >= adapter.appCount() ? null : adapter.keyAt(holdOkPosition);
                if (holdOkKey == null) {
                    holdOkDown = -1;
                    return false;
                }
                holdOkDown = event.getDownTime();
                handler.postDelayed(holdOkTimer, HOLD_OK_MS);
                return false;
            }
            if (holdOkFired) return true;
            if (holdOkDown >= 0 && event.getEventTime() - holdOkDown >= HOLD_OK_MS) {
                fireHoldOk();
                return true;
            }
            return false;
        }
        handler.removeCallbacks(holdOkTimer);
        holdOkDown = -1;
        holdOkKey = null;
        if (holdOkFired) {
            holdOkFired = false;
            View f = getCurrentFocus();
            if (f != null) f.setPressed(false);
            return true;
        }
        return false;
    }

    private void cancelHoldOk() {
        handler.removeCallbacks(holdOkTimer);
        if (holdOkDown >= 0) holdOkFired = true;
        holdOkDown = -1;
        holdOkPosition = -1;
        holdOkKey = null;
    }

    private void fireHoldOk() {
        handler.removeCallbacks(holdOkTimer);
        if (holdOkDown < 0 || holdOkFired) return;
        holdOkFired = true;
        if (openPopup != null || reordering) return;
        int position = holdOkPosition;
        if (position < 0 || position >= adapter.appCount() || position != focusedTilePosition()) return;
        if (!holdOkKey.equals(adapter.keyAt(position))) return;
        View card = getCurrentFocus();
        if (card != null) card.setPressed(false);
        onTileLongPress(position, card);
    }

    @Override
    public void onTileLongPress(int position, View card) {
        if (reordering) {
            if (movingKey == null) pickUp(position);
            else if (singleTileMove) endReorder();
            else drop();
            return;
        }
        if (openPopup != null) return;
        showTileMenu(position, card);
    }

    private void startMoveTile(int position) {
        if (reordering) endReorder();
        if (!beginReorder()) return;
        singleTileMove = true;
        int pos = Math.max(0, Math.min(position, adapter.movableCount() - 1));
        focusTile(pos);
        pickUp(pos);
        Toast.makeText(this, getString(R.string.tile_move_hint, adapter.labelAt(pos)), Toast.LENGTH_LONG).show();
    }

    private void startDockEditAt(int position) {
        if (reordering) endReorder();
        if (!beginReorder()) return;
        dockEditing = true;
        int n = adapter.movableCount();
        if (position >= 0 && position < Math.min(COLUMNS, n)) {
            dockEditSlot = position;
            dimOthers();
            focusTile(Math.min(COLUMNS, n - 1));
            Toast.makeText(this, R.string.dock_edit_pick_app, Toast.LENGTH_LONG).show();
        } else {
            dockEditSlot = -1;
            focusTile(0);
            Toast.makeText(this, R.string.dock_edit_hint, Toast.LENGTH_LONG).show();
        }
    }

    private void showTileMenu(int position, View card) {
        if (openPopup != null) openPopup.dismiss();
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        PopupWindow popup = glassPopup(panel, (int) (330 * density));

        String key = adapter.keyAt(position);
        String pkg = adapter.packageAt(position);
        String appLabel = adapter.labelAt(position);

        if (position < adapter.movableCount()) {
            addMenuTextRow(rows, popup, getString(R.string.tile_move_app), () -> startMoveTile(position));
        }
        if (dockRow && key != null && position < adapter.movableCount()) {
            boolean inDock = position < COLUMNS;
            addMenuTextRow(rows, popup, getString(inDock ? R.string.tile_replace_in_dock : R.string.tile_add_to_dock),
                    () -> startDockEditFor(key, inDock));
        } else if (dockRow) {
            addMenuTextRow(rows, popup, getString(R.string.dock_edit), () -> startDockEditAt(position));
        }
        addSeparator(rows);
        addMenuTextRow(rows, popup, getString(R.string.m3_open_drawer_hub), this::showFmtvDrawerDialog);
        boolean trendingOn = FreeMyTvRepository.isTrendingEnabled(this);
        addMenuTextRow(rows, popup, getString(trendingOn ? R.string.m3_toggle_trending_on : R.string.m3_toggle_trending_off), () -> {
            FreeMyTvRepository.setTrendingEnabled(this, !trendingOn);
            updateTrendingVisibility();
            bindTrendingPicks();
        });
        addSeparator(rows);
        addMenuTextRow(rows, popup, "📐 Diseño de Pantalla (" + AuraLayoutEngine.getLayoutTitle(AuraLayoutEngine.getActiveLayout(this)) + ")", () -> AuraLayoutEngine.showLayoutPickerDialog(this));
        addMenuTextRow(rows, popup, "🎨 Galería Visual de Temas (37 Temas)", () -> ThemeGallery.showThemeGalleryDialog(this));
        addMenuTextRow(rows, popup, getString(R.string.m3_wallpaper_menu), () -> showWallpaperSubmenu(card));
        addMenuTextRow(rows, popup, getString(R.string.m3_dim_menu, MaterialThemeHelper.getDimPercent(this)), () -> showDimSubmenu(card));
        addMenuTextRow(rows, popup, getString(R.string.m3_night_mode_menu, MaterialThemeHelper.getNightModeLabel(this)), () -> {
            MaterialThemeHelper.cycleNightModeLevel(this);
            updateNightModeFilter();
            updateM3StatusLine();
        });
        addMenuTextRow(rows, popup, getString(R.string.tile_columns_menu, COLUMNS), () -> showColumnsSubmenu(card));
        int currentRows = Config.load(this).rowsBelowDock;
        addMenuTextRow(rows, popup, getString(R.string.tile_rows_menu, currentRows), () -> showRowsSubmenu(card));

        addSeparator(rows);
        addMenuTextRow(rows, popup, getString(R.string.m3_optimize_ram), this::runOptimizeRam);
        addMenuTextRow(rows, popup, getString(R.string.m3_bluetooth_audio_menu), () -> MaterialThemeHelper.openBluetoothSettings(this));
        int sleepRem = MaterialThemeHelper.getSleepRemainingMinutes();
        String sleepState = sleepRem > 0 ? getString(R.string.m3_sleep_minutes, sleepRem) : getString(R.string.m3_sleep_off);
        addMenuTextRow(rows, popup, getString(R.string.m3_sleep_timer_menu, sleepState), () -> showSleepTimerSubmenu(card));
        addMenuTextRow(rows, popup, getString(R.string.m3_start_screensaver), () -> startActivity(new Intent(this, ClockActivity.class)));

        if (pkg != null && !pkg.equals(getPackageName())) {
            addSeparator(rows);
            addMenuTextRow(rows, popup, "📁 Añadir '" + appLabel + "' a Carpeta...", () ->
                    AuraFoldersManager.showAddAppToFolderDialog(this, pkg, appLabel));
            boolean isLocked = AuraLockManager.isPackageLocked(this, pkg);
            addMenuTextRow(rows, popup, (isLocked ? "🔓 Quitar Bloqueo PIN de " : "🔒 Proteger con PIN: ") + appLabel, () -> {
                if (!AuraLockManager.isPinConfigured(this)) {
                    AuraLockManager.showSetNewPinDialog(this, () -> {
                        AuraLockManager.setPackageLocked(this, pkg, true);
                        reloadApps(false);
                    });
                } else {
                    AuraLockManager.showPinPromptDialog(this, "Confirma tu PIN para cambiar el bloqueo de " + appLabel, () -> {
                        AuraLockManager.setPackageLocked(this, pkg, !isLocked);
                        reloadApps(false);
                    });
                }
            });
            addMenuTextRow(rows, popup, getString(R.string.m3_kill_app, appLabel), () -> {
                MaterialThemeHelper.killSingleApp(this, pkg);
                updateM3StatusLine();
                Toast.makeText(this, getString(R.string.m3_app_killed_toast, appLabel), Toast.LENGTH_SHORT).show();
            });
            addMenuTextRow(rows, popup, getString(R.string.m3_assign_mi_key, appLabel), () -> {
                SmartTvFeatures.setMiTapAction(this, 1, pkg);
                MaterialThemeHelper.setMiButtonPackage(this, pkg);
                Toast.makeText(this, getString(R.string.m3_mi_key_assigned_toast, appLabel), Toast.LENGTH_LONG).show();
            });
            addMenuTextRow(rows, popup, "🎮 Configurar Botón Mi (1x / 2x / 3x · Cualquier app)", () ->
                    SmartTvFeatures.showButtonMapperDialog(this));
            if (appLibraryEnabled) {
                addMenuTextRow(rows, popup, getString(R.string.library_remove_shortcut), () -> {
                    if (LibraryApps.save(this, pkg, false)) {
                        reloadApps(false);
                    } else {
                        Toast.makeText(this, R.string.library_save_failed, Toast.LENGTH_LONG).show();
                    }
                });
            }
            addMenuTextRow(rows, popup, getString(R.string.app_library), this::onLibraryRequested);
            Intent info = SystemSettings.appInfo(this, pkg);
            if (info != null) {
                addMenuTextRow(rows, popup, getString(R.string.library_app_info), () -> open(info));
            }
        }

        showAnchoredGlassPopup(popup, panel, card);
        if (rows.getChildCount() > 0) rows.getChildAt(0).requestFocus();
    }

    private void showWallpaperSubmenu(View anchor) {
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        PopupWindow popup = glassPopup(panel, (int) (340 * density));
        String current = MaterialThemeHelper.getCurrentPreset(this);
        String[][] presets = {
                {MaterialThemeHelper.PRESET_SOLAR, getString(R.string.m3_preset_solar)},
                {MaterialThemeHelper.PRESET_INDIGO, getString(R.string.m3_preset_indigo)},
                {MaterialThemeHelper.PRESET_AURORA, getString(R.string.m3_preset_aurora)},
                {MaterialThemeHelper.PRESET_OCEAN, getString(R.string.m3_preset_ocean)},
                {MaterialThemeHelper.PRESET_SUNSET, getString(R.string.m3_preset_sunset)},
                {MaterialThemeHelper.PRESET_FOREST, getString(R.string.m3_preset_forest)},
                {MaterialThemeHelper.PRESET_AMOLED, getString(R.string.m3_preset_amoled)}
        };
        int focusIdx = 0;
        for (int i = 0; i < presets.length; i++) {
            final String id = presets[i][0];
            boolean sel = id.equals(current);
            if (sel) focusIdx = i;
            String label = (sel ? "✓  " : "     ") + presets[i][1];
            addMenuTextRow(rows, popup, label, () -> {
                getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE).edit()
                        .putString(Config.WALLPAPER_CHOICE_KEY, WallpaperRotation.CHOICE_NONE)
                        .apply();
                MaterialThemeHelper.setCurrentPreset(this, id);
                MaterialThemeHelper.invalidateWallpaperCache();
                applyMaterialTheme();
                Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
            });
        }
        List<File> customFiles = MaterialThemeHelper.findCustomWallpapers(this);
        if (!customFiles.isEmpty()) {
            addSeparator(rows);
            for (File f : customFiles) {
                final String id = "file:" + f.getAbsolutePath();
                boolean sel = id.equals(current);
                String label = (sel ? "✓  " : "     ") + "📷 " + f.getName();
                addMenuTextRow(rows, popup, label, () -> {
                    getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE).edit()
                            .putString(Config.WALLPAPER_CHOICE_KEY, WallpaperRotation.CHOICE_NONE)
                            .apply();
                    MaterialThemeHelper.setCurrentPreset(this, id);
                    MaterialThemeHelper.invalidateWallpaperCache();
                    applyMaterialTheme();
                    Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
                });
            }
        }
        showAnchoredGlassPopup(popup, panel, anchor);
        if (rows.getChildCount() > focusIdx) rows.getChildAt(focusIdx).requestFocus();
    }

    private void showDimSubmenu(View anchor) {
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        PopupWindow popup = glassPopup(panel, (int) (260 * density));
        int current = MaterialThemeHelper.getDimPercent(this);
        int[] dims = {0, 20, 40, 65};
        int focusIdx = 0;
        for (int i = 0; i < dims.length; i++) {
            final int d = dims[i];
            if (d == current) focusIdx = i;
            String label = (d == current ? "✓  " : "     ") + d + "%";
            addMenuTextRow(rows, popup, label, () -> {
                MaterialThemeHelper.setDimPercent(this, d);
                applyMaterialTheme();
            });
        }
        showAnchoredGlassPopup(popup, panel, anchor);
        if (rows.getChildCount() > focusIdx) rows.getChildAt(focusIdx).requestFocus();
    }

    private void showSleepTimerSubmenu(View anchor) {
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        PopupWindow popup = glassPopup(panel, (int) (270 * density));
        int rem = MaterialThemeHelper.getSleepRemainingMinutes();
        int[] mins = {0, 15, 30, 60, 90, 120};
        for (int m : mins) {
            final int val = m;
            boolean sel = (m == 0 && rem == 0) || (m > 0 && Math.abs(rem - m) <= 5);
            String text = m == 0 ? getString(R.string.m3_sleep_off) : getString(R.string.m3_sleep_minutes, m);
            addMenuTextRow(rows, popup, (sel ? "✓  " : "     ") + text, () -> {
                handler.removeCallbacks(sleepCheckTick);
                MaterialThemeHelper.setSleepTimerMinutes(val);
                updateM3StatusLine();
                if (val > 0) {
                    handler.postDelayed(sleepCheckTick, 30_000L);
                    Toast.makeText(this, getString(R.string.m3_sleep_set_toast, val), Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, R.string.m3_sleep_cancelled_toast, Toast.LENGTH_SHORT).show();
                }
            });
        }
        showAnchoredGlassPopup(popup, panel, anchor);
        if (rows.getChildCount() > 0) rows.getChildAt(0).requestFocus();
    }

    private void showColumnsSubmenu(View card) {
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        PopupWindow popup = glassPopup(panel, (int) (270 * density));
        int focusIdx = 0;
        for (int c = 4; c <= 7; c++) {
            final int val = c;
            String prefix = (c == COLUMNS) ? "✓  " : "     ";
            if (c == COLUMNS) focusIdx = c - 4;
            addMenuTextRow(rows, popup, prefix + getString(R.string.tile_columns_option, c), () -> {
                if (COLUMNS != val) {
                    SharedPreferences sp = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
                    sp.edit()
                            .putInt("columns", val)
                            .putLong(Config.SETTINGS_REVISION_KEY, sp.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1)
                            .apply();
                    recreate();
                }
            });
        }
        showAnchoredGlassPopup(popup, panel, card);
        if (rows.getChildCount() > focusIdx) rows.getChildAt(focusIdx).requestFocus();
    }

    private void showRowsSubmenu(View card) {
        View panel = getLayoutInflater().inflate(R.layout.popup_inputs, root, false);
        LinearLayout rows = panel.findViewById(R.id.rows);
        PopupWindow popup = glassPopup(panel, (int) (290 * density));
        int currentRows = Config.load(this).rowsBelowDock;
        int focusIdx = 0;
        for (int r = 0; r <= 3; r++) {
            final int val = r;
            String prefix = (r == currentRows) ? "✓  " : "     ";
            if (r == currentRows) focusIdx = r;
            String label = r == 0 ? getString(R.string.tile_rows_0) : getString(R.string.tile_rows_n, r);
            addMenuTextRow(rows, popup, prefix + label, () -> {
                if (currentRows != val) {
                    SharedPreferences sp = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
                    sp.edit()
                            .putInt(Config.ROWS_BELOW_DOCK_KEY, val)
                            .putLong(Config.SETTINGS_REVISION_KEY, sp.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1)
                            .apply();
                    recreate();
                }
            });
        }
        showAnchoredGlassPopup(popup, panel, card);
        if (rows.getChildCount() > focusIdx) rows.getChildAt(focusIdx).requestFocus();
    }

    private void showAnchoredGlassPopup(PopupWindow popup, View panel, View anchor) {
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int margin = (int) (16 * density);
        int maxW = Math.min((int) (460 * density), root.getWidth() - 2 * margin);
        int w = Math.max((int) (280 * density), Math.min(panel.getMeasuredWidth() + (int) (12 * density), maxW));
        int maxH = Math.max((int) (160 * density), root.getHeight() - 2 * margin);
        int h = Math.min(panel.getMeasuredHeight(), maxH);
        popup.setWidth(w);
        popup.setHeight(h);
        Rect r = new Rect(0, 0, anchor.getWidth(), anchor.getHeight());
        root.offsetDescendantRectToMyCoords(anchor, r);
        int x = Math.max(margin, Math.min(r.centerX() - w / 2, root.getWidth() - w - margin));
        int gap = (int) (10 * density);
        boolean opensBelow = (r.bottom + gap + h <= root.getHeight() - margin);
        int y;
        if (opensBelow) {
            y = r.bottom + gap;
        } else if (r.top - gap - h >= margin) {
            y = r.top - gap - h;
        } else {
            y = Math.max(margin, Math.min(r.centerY() - h / 2, root.getHeight() - margin - h));
        }

        float pivotX = Math.max(0f, Math.min(w, r.centerX() - x));
        float pivotY = opensBelow ? 0f : Math.max(0f, Math.min(h, r.centerY() - y));
        panel.setPivotX(pivotX);
        panel.setPivotY(pivotY);
        panel.setAlpha(0f);
        panel.setScaleX(0.95f);
        panel.setScaleY(0.95f);
        popup.showAtLocation(root, Gravity.NO_GRAVITY, x, y);
        panel.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .setInterpolator(EASE_OUT_EMIL)
                .start();
    }

    private void addMenuTextRow(LinearLayout rows, PopupWindow popup, String title, Runnable action) {
        View row = getLayoutInflater().inflate(R.layout.item_input, rows, false);
        ViewGroup.LayoutParams lp = row.getLayoutParams();
        if (lp != null) {
            lp.height = (int) (36 * density);
            row.setLayoutParams(lp);
        }
        row.findViewById(R.id.icon).setVisibility(View.GONE);
        row.findViewById(R.id.dot).setVisibility(View.GONE);
        row.findViewById(R.id.status).setVisibility(View.GONE);
        TextView titleView = row.findViewById(R.id.title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        titleView.setText(title);
        row.setOnClickListener(v -> {
            popup.dismiss();
            action.run();
        });
        final boolean[] pressed = {false};
        row.setOnKeyListener((v, code, event) -> {
            if (isSelectKey(code)) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) pressed[0] = true;
                    return true;
                }
                boolean activate = pressed[0];
                pressed[0] = false;
                if (activate) {
                    popup.dismiss();
                    action.run();
                }
                return true;
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            int index = rows.indexOfChild(v);
            return code == KeyEvent.KEYCODE_DPAD_LEFT
                    || code == KeyEvent.KEYCODE_DPAD_RIGHT
                    || (code == KeyEvent.KEYCODE_DPAD_UP && index <= 0)
                    || (code == KeyEvent.KEYCODE_DPAD_DOWN && index >= rows.getChildCount() - 1);
        });
        rows.addView(row);
    }

    private void addSettingsMenuRow(LinearLayout rows, PopupWindow popup, int title, Runnable action) {
        addMenuTextRow(rows, popup, getString(title), action);
    }

    private void showCardPrompt() {
        if (!moduleCards || !tilesReady || promptsPaused || cardPrompt != null || !hasWindowFocus() || isFinishing()
                || reordering) return;
        if (cards.isEmpty() || !CardFeature.working()) return;
        CardFeature.run(() -> {
            showCardPromptNow();
            return null;
        }, null);
    }

    private void showCardPromptNow() {
        final Cards.Card card = Cards.firstPending(cards);
        if (card == null) return;

        View panel = getLayoutInflater().inflate(R.layout.dialog_card_prompt, root, false);
        boolean rtl = getResources().getBoolean(R.bool.rtl_menu_bar);
        if (rtl) panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        ((TextView) panel.findViewById(R.id.title)).setText(getString(R.string.card_prompt_title, card.appLabel));
        ((TextView) panel.findViewById(R.id.body)).setText(card.state == Cards.State.RESIGNED
                ? getString(R.string.card_prompt_resigned, card.appLabel)
                : card.state == Cards.State.RELABELLED
                ? getString(R.string.card_prompt_relabelled, card.appLabel)
                : getString(R.string.card_prompt_body, card.appLabel));
        TextView names = panel.findViewById(R.id.names);
        if (Cards.fold(card.label).equals(Cards.fold(card.appLabel))) names.setVisibility(View.GONE);
        else names.setText(getString(R.string.card_prompt_names, card.label, card.appLabel));
        ((TextView) panel.findViewById(R.id.identity)).setText(
                getString(R.string.card_prompt_identity, card.pkg, Cards.shortDigest(card.digest)));
        TextView keep = panel.findViewById(R.id.btnKeep);
        TextView show = panel.findViewById(R.id.btnShow);
        if (rtl) {
            LinearLayout buttons = (LinearLayout) keep.getParent();
            buttons.removeAllViews();
            buttons.addView(show);
            buttons.addView(keep);
            keep.setNextFocusLeftId(R.id.btnShow);
            keep.setNextFocusRightId(R.id.btnKeep);
            show.setNextFocusLeftId(R.id.btnShow);
            show.setNextFocusRightId(R.id.btnKeep);
        }

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(panel);
        dialog.setCanceledOnTouchOutside(false);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (440 * density), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.6f);
        }
        final boolean[] decided = {false};
        View.OnClickListener choose = v -> {
            if (decided[0]) return;
            decided[0] = true;
            cardPrompt = null;
            dialog.dismiss();
            decideCard(card, v.getId() == R.id.btnShow);
            restoreFocus();
        };
        keep.setOnClickListener(choose);
        show.setOnClickListener(choose);
        dialog.setOnCancelListener(d -> choose.onClick(keep));
        dialog.setOnDismissListener(d -> {
            if (cardPrompt == dialog) cardPrompt = null;
        });
        View.OnKeyListener keys = (v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) return true;
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT)
                return v.getId() == (rtl ? R.id.btnShow : R.id.btnKeep);
            return keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                    && v.getId() == (rtl ? R.id.btnKeep : R.id.btnShow);
        };
        keep.setOnKeyListener(keys);
        show.setOnKeyListener(keys);
        cardPrompt = dialog;
        dialog.show();
        keep.requestFocus();
    }

    private void decideCard(Cards.Card card, boolean show) {
        boolean saved = CardFeature.run(() -> Cards.decide(Cards.storeFile(this), card, show), false);
        if (!saved) {
            Toast.makeText(this, R.string.card_not_saved, Toast.LENGTH_SHORT).show();
            promptsPaused = true;
        }
        reloadTiles();
    }

    private void showModuleCards() {
        if (cards.isEmpty() || !CardFeature.working()) {
            Toast.makeText(this, R.string.no_module_cards, Toast.LENGTH_SHORT).show();
            return;
        }
        CardFeature.run(() -> {
            showModuleCardsNow();
            return null;
        }, null);
    }

    private void showModuleCardsNow() {
        View anchor = findViewById(R.id.btnSettings);
        View panel = getLayoutInflater().inflate(R.layout.popup_cards, root, false);
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout rows = panel.findViewById(R.id.rows);
        final PopupWindow popup = glassPopup(panel, (int) (400 * density));
        List<Cards.Card> listed = new ArrayList<>(cards);
        Collections.sort(listed, Cards::byLabel);
        for (Cards.Card card : listed) {
            View row = getLayoutInflater().inflate(R.layout.item_card_row, rows, false);
            row.setTag(card.pkg);
            ((TextView) row.findViewById(R.id.title)).setText(card.label);
            if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
                LinearLayout heading = (LinearLayout) row.findViewById(R.id.title).getParent();
                View status = row.findViewById(R.id.state);
                heading.removeView(status);
                heading.addView(status, 0);
            }
            TextView app = row.findViewById(R.id.app);
            if (Cards.fold(card.label).equals(Cards.fold(card.appLabel))) app.setVisibility(View.GONE);
            else app.setText(getString(R.string.card_app_name, card.appLabel));
            ((TextView) row.findViewById(R.id.pkg)).setText(card.pkg);
            ((TextView) row.findViewById(R.id.digest)).setText(Cards.longDigest(card.digest));
            final String pkg = card.pkg;
            row.setOnClickListener(v -> CardFeature.run(() -> {
                Cards.Card now = cardFor(pkg);
                if (now == null) return null;
                decideCard(now, now.state != Cards.State.SHOWN);
                updateCardStates(rows);
                return null;
            }, null));
            rows.addView(row);
        }
        updateCardStates(rows);
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int[] at = new int[2];
        anchor.getLocationInWindow(at);
        int room = root.getHeight() - (at[1] + anchor.getHeight()) - (int) (34 * density);
        popup.setHeight(Math.min(panel.getMeasuredHeight(), Math.max(room, (int) (120 * density))));
        dropIn(popup, panel, anchor, getResources().getBoolean(R.bool.rtl_menu_bar)
                ? Gravity.START : Gravity.END);
        rows.getChildAt(0).requestFocus();
    }

    private Cards.Card cardFor(String pkg) {
        for (Cards.Card c : cards) if (c.pkg.equals(pkg)) return c;
        return null;
    }

    private void updateCardStates(LinearLayout rows) {
        List<Cards.Card> drawn = Cards.shown(cards);
        for (int i = 0; i < rows.getChildCount(); i++) {
            View row = rows.getChildAt(i);
            Cards.Card card = row.getTag() instanceof String ? cardFor((String) row.getTag()) : null;
            ((TextView) row.findViewById(R.id.state)).setText(card != null ? stateText(card, drawn.contains(card)) : "");
        }
    }

    private String stateText(Cards.Card card, boolean drawn) {
        switch (card.state) {
            case SHOWN:
                return getString(drawn ? R.string.card_state_shown : R.string.card_state_over_limit);
            case HIDDEN:
                return getString(R.string.card_state_hidden);
            case RESIGNED:
                return getString(R.string.card_state_new_key);
            case RELABELLED:
                return getString(R.string.card_state_new_label);
            default:
                return getString(R.string.card_state_new);
        }
    }

    void refreshCompanionUi() {
        applyMaterialTheme();
        updateTrendingVisibility();
        updateNightModeFilter();
        updateM3StatusLine();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    void openCompanionDrawer() {
        if (fmtvDrawerDialog != null && fmtvDrawerDialog.isShowing()) {
            fmtvDrawerDialog.dismiss();
        } else {
            showFmtvDrawerDialog();
        }
    }

    void openCompanionLibrary() {
        if (appLibrary != null) {
            appLibrary.close();
        } else {
            onLibraryRequested();
        }
    }

    void openCompanionInputs() {
        if (openPopup != null && openPopup.isShowing()) {
            openPopup.dismiss();
        } else {
            showInputs();
        }
    }

    void openCompanionSettings() {
        startActivityForResult(new Intent(this, LauncherSettingsActivity.class), LAUNCHER_SETTINGS_REQUEST);
    }

    void openCompanionRecents() {
        SmartTvFeatures.showRecentAppsDialog(this);
    }

    void openCompanionContinue() {
        SmartTvFeatures.showContinueWatchingDialog(this);
    }

    void openCompanionBlackout() {
        SmartTvFeatures.showBlackoutOverlay(this);
    }

    void openCompanionUniversalSearch() {
        SmartTvFeatures.showUniversalSearchDialog(this);
    }

    void openCompanionQr() {
        SmartTvFeatures.showCompanionQrDialog(this);
    }

    String cycleCompanionProfile() {
        return SmartTvFeatures.cycleProfile(this);
    }

    void openCompanionInspector() {
        SmartTvFeatures.showTvInspectorDialog(this);
    }

    void openCompanionThemeGallery() {
        ThemeGallery.showThemeGalleryDialog(this);
    }

    void openCompanionUpdater() {
        OtaUpdater.showUpdateDialog(this);
    }

    boolean applyCompanionThemeById(String themeId) {
        ThemeGallery.ThemeSpec spec = ThemeGallery.findById(themeId);
        if (spec == null) return false;
        ThemeGallery.applyTheme(this, spec);
        return true;
    }

    String toggleCompanionAdGuard() {
        String msg = MaterialThemeHelper.toggleAdGuardDns(this);
        updateM3StatusLine();
        return msg;
    }

    void selectCompanionBillboardTab(String filter) {
        if ("rotate".equalsIgnoreCase(filter)) {
            FreeMyTvRepository.get(this).rotateNextPicks();
            bindTrendingPicks();
            animateCardsStagger();
            if (pickCards[0] != null && pickCards[0].getVisibility() == View.VISIBLE) {
                pickCards[0].requestFocus();
            }
            return;
        }
        int tab = FreeMyTvRepository.TAB_EXPLORE;
        if ("movies".equalsIgnoreCase(filter)) tab = FreeMyTvRepository.TAB_MOVIES;
        else if ("shows".equalsIgnoreCase(filter) || "series".equalsIgnoreCase(filter)) tab = FreeMyTvRepository.TAB_SHOWS;
        else if ("live".equalsIgnoreCase(filter)) tab = FreeMyTvRepository.TAB_LIVE;
        selectTrendingTab(tab, true);
        if (pickCards[0] != null && pickCards[0].getVisibility() == View.VISIBLE) {
            pickCards[0].requestFocus();
        }
    }

    int cycleCompanionSleepTimer() {
        handler.removeCallbacks(sleepCheckTick);
        int mins = MaterialThemeHelper.cycleSleepTimerMinutes();
        updateM3StatusLine();
        if (mins > 0) {
            handler.postDelayed(sleepCheckTick, 30_000L);
            Toast.makeText(this, getString(R.string.m3_sleep_set_toast, mins), Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, R.string.m3_sleep_cancelled_toast, Toast.LENGTH_SHORT).show();
        }
        return mins;
    }

    void performCompanionSearch(String query) {
        if (query == null || query.trim().isEmpty()) return;
        String q = query.trim();
        try {
            Intent yt = new Intent(Intent.ACTION_SEARCH);
            yt.setPackage("com.google.android.youtube.tv");
            yt.putExtra("query", q);
            yt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (getPackageManager().resolveActivity(yt, 0) != null) {
                startActivity(yt);
                return;
            }
        } catch (Throwable ignored) {}
        try {
            Intent web = new Intent(Intent.ACTION_WEB_SEARCH);
            web.putExtra("query", q);
            web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(web);
        } catch (Throwable ignored) {
            Toast.makeText(this, "🔎 " + q, Toast.LENGTH_SHORT).show();
        }
    }

    void handleCompanionKey(String code) {
        if (code == null || code.isEmpty()) return;
        String upper = code.toUpperCase(Locale.US);
        if ("MENU".equals(upper) || "LONG_OK".equals(upper)) {
            int pos = focusedTilePosition();
            if (pos >= 0 && pos < adapter.appCount()) {
                onTileLongPress(pos, getCurrentFocus());
                return;
            }
            for (int i = 0; i < pickCards.length; i++) {
                if (pickCards[i] != null && pickCards[i].hasFocus()) {
                    launchTrendingPick(i);
                    return;
                }
            }
            openCompanionDrawer();
            return;
        }
        if ("BACK".equals(upper)) {
            if (pickDetailsDialog != null && pickDetailsDialog.isShowing()) {
                pickDetailsDialog.dismiss();
                return;
            }
            if (fmtvDrawerDialog != null && fmtvDrawerDialog.isShowing()) {
                fmtvDrawerDialog.dismiss();
                return;
            }
            if (appLibrary != null) {
                appLibrary.close();
                return;
            }
            if (openPopup != null && openPopup.isShowing()) {
                openPopup.dismiss();
                return;
            }
            if (cardPrompt != null && cardPrompt.isShowing()) {
                cardPrompt.dismiss();
                return;
            }
            if (reordering) {
                endReorder();
                return;
            }
        }

        int keyCode = -1;
        int focusDir = -1;
        switch (upper) {
            case "UP":
                keyCode = KeyEvent.KEYCODE_DPAD_UP;
                focusDir = View.FOCUS_UP;
                break;
            case "DOWN":
                keyCode = KeyEvent.KEYCODE_DPAD_DOWN;
                focusDir = View.FOCUS_DOWN;
                break;
            case "LEFT":
                keyCode = KeyEvent.KEYCODE_DPAD_LEFT;
                focusDir = View.FOCUS_LEFT;
                break;
            case "RIGHT":
                keyCode = KeyEvent.KEYCODE_DPAD_RIGHT;
                focusDir = View.FOCUS_RIGHT;
                break;
            case "CENTER":
            case "OK":
                keyCode = KeyEvent.KEYCODE_DPAD_CENTER;
                break;
            case "BACK":
                keyCode = KeyEvent.KEYCODE_BACK;
                break;
        }
        if (keyCode == -1) return;

        Dialog activeDialog = null;
        if (pickDetailsDialog != null && pickDetailsDialog.isShowing()) activeDialog = pickDetailsDialog;
        else if (fmtvDrawerDialog != null && fmtvDrawerDialog.isShowing()) activeDialog = fmtvDrawerDialog;
        else if (cardPrompt != null && cardPrompt.isShowing()) activeDialog = cardPrompt;

        View activeRoot;
        if (activeDialog != null && activeDialog.getWindow() != null) {
            activeRoot = activeDialog.getWindow().getDecorView();
        } else if (openPopup != null && openPopup.isShowing() && openPopup.getContentView() != null) {
            activeRoot = openPopup.getContentView();
        } else {
            activeRoot = getWindow().getDecorView();
        }

        KeyEvent downEvent = new KeyEvent(KeyEvent.ACTION_DOWN, keyCode);
        KeyEvent upEvent = new KeyEvent(KeyEvent.ACTION_UP, keyCode);
        boolean handledDown;
        if (activeDialog != null) {
            handledDown = activeDialog.dispatchKeyEvent(downEvent);
            activeDialog.dispatchKeyEvent(upEvent);
        } else if (openPopup != null && openPopup.isShowing() && openPopup.getContentView() != null) {
            handledDown = activeRoot.dispatchKeyEvent(downEvent);
            activeRoot.dispatchKeyEvent(upEvent);
        } else {
            handledDown = dispatchKeyEvent(downEvent);
            dispatchKeyEvent(upEvent);
        }

        if (!handledDown && focusDir != -1 && activeRoot != null) {
            View focused = activeRoot.findFocus();
            if (focused != null) {
                View next = focused.focusSearch(focusDir);
                if (next != null && next != focused) {
                    next.requestFocus(focusDir);
                    activeRoot.playSoundEffect(SoundEffectConstants.getContantForFocusDirection(focusDir));
                }
            } else if (activeDialog == null && (openPopup == null || !openPopup.isShowing())) {
                focusTile(Math.max(0, lastFocused));
            }
        }
    }
}
