package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

/**
 * Multi-Screensaver Gallery Activity (CleanYourTV v3.5):
 * Supports 6 modes switchable live with DPAD_LEFT / DPAD_RIGHT:
 *  0: Reloj Material 3 Clásico (ClockScene)
 *  1: Lluvia Matrix (digital-rain)
 *  2: Synthwave 80s (neon-dream)
 *  3: Estanque de Peces Koi (koi-pond)
 *  4: Noticias y Clima en Vivo (news-screensaver)
 *  5: Marco de Fotos (photo-prints)
 *
 * Also respects the user's Night Mode Warm Dimmer overlay. Any other key returns to Home.
 */
public class ClockActivity extends Activity {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    private ClockScene scene;
    private ScreensaverCanvasView canvasView;
    private TextView modeBadge;
    private View nightOverlay;
    private final Handler badgeHandler = new Handler(Looper.getMainLooper());
    private int currentMode = ScreensaverCanvasView.MODE_CLOCK;

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dream_clock);
        ClockFormat.apply(getWindow().getDecorView(), Config.load(this).clockFormat);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE);
        scene = new ClockScene(getWindow().getDecorView());
        scene.useHomeWallpaper(this);

        canvasView = findViewById(R.id.screensaverCanvas);
        modeBadge = findViewById(R.id.screensaverModeBadge);
        nightOverlay = findViewById(R.id.dreamNightOverlay);

        applyNightOverlay();

        SharedPreferences sp = getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        currentMode = sp.getInt(SmartTvFeatures.KEY_SCREENSAVER_MODE, ScreensaverCanvasView.MODE_CLOCK);
        applyScreensaverMode(currentMode, true);
    }

    private void applyNightOverlay() {
        if (nightOverlay == null) return;
        int color = MaterialThemeHelper.getNightModeOverlayColor(this);
        if (color != 0) {
            nightOverlay.setBackgroundColor(color);
            nightOverlay.setVisibility(View.VISIBLE);
        } else {
            nightOverlay.setVisibility(View.GONE);
        }
    }

    private void applyScreensaverMode(int mode, boolean showHint) {
        currentMode = ((mode % ScreensaverCanvasView.MODE_COUNT) + ScreensaverCanvasView.MODE_COUNT)
                % ScreensaverCanvasView.MODE_COUNT;
        getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit().putInt(SmartTvFeatures.KEY_SCREENSAVER_MODE, currentMode).apply();

        if (canvasView != null) {
            canvasView.setMode(currentMode);
        }
        if (showHint && modeBadge != null) {
            String label = ScreensaverCanvasView.MODE_LABELS[currentMode];
            modeBadge.setText("◀   " + (currentMode + 1) + "/" + ScreensaverCanvasView.MODE_COUNT
                    + " · " + label + "   ▶   ·   OK / Atrás para salir");
            badgeHandler.removeCallbacksAndMessages(null);
            modeBadge.animate().cancel();
            modeBadge.setAlpha(1f);
            modeBadge.setVisibility(View.VISIBLE);
            badgeHandler.postDelayed(() -> modeBadge.animate().alpha(0f).setDuration(650)
                    .withEndAction(() -> modeBadge.setVisibility(View.GONE)).start(), 3200L);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        scene.start();
        if (canvasView != null) canvasView.start();
    }

    @Override
    protected void onPause() {
        badgeHandler.removeCallbacksAndMessages(null);
        if (canvasView != null) canvasView.stop();
        scene.stop();
        super.onPause();
        finish();   // never left behind in the back stack
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                int delta = (code == KeyEvent.KEYCODE_DPAD_RIGHT) ? 1 : -1;
                applyScreensaverMode(currentMode + delta, true);
            }
            return true;
        }
        // Any other key wakes Home and is consumed so it doesn't also trigger an action on Home.
        if (event.getAction() == KeyEvent.ACTION_UP) finish();
        return true;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        finish();
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
