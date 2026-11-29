package com.gathin.tvhome;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Material Design 3 Focus Ring & Tonal Halo indicator, with CleanYourTV v3.5 glass_style support
 * (glass, rim, halo). Uses native RenderNode hardware acceleration (LAYER_TYPE_NONE) to avoid
 * offscreen FBO reallocations on Mali GPUs during smooth focus glides.
 */
public class GlassView extends View {

    private static final long ACCENT_ANIM_MS = 160L;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();
    private final float density;
    private float radius;
    private int defaultAccentRgb = 0xD0BCFF;
    private int glowRgb = 0xD0BCFF;
    private int currentRimColor = 0xFFD0BCFF;
    private int currentHaloColor = 0x44D0BCFF;
    private int targetRimColor = 0xFFD0BCFF;
    private int targetHaloColor = 0x44D0BCFF;
    private ValueAnimator accentAnimator;
    private boolean animations = true;
    private boolean flat;
    private boolean haloOnly;

    public GlassView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        radius = 20f * density;
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(2.8f * density);
        rim.setColor(currentRimColor);
        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeWidth(5.5f * density);
        halo.setColor(currentHaloColor);
        setLayerType(LAYER_TYPE_NONE, null);
    }

    public void setAnimations(boolean enabled) {
        this.animations = enabled;
        if (!enabled && accentAnimator != null) {
            accentAnimator.cancel();
            accentAnimator = null;
            currentRimColor = targetRimColor;
            currentHaloColor = targetHaloColor;
            rim.setColor(currentRimColor);
            halo.setColor(currentHaloColor);
            invalidate();
        }
    }

    public void setDefaultAccent(int argb) {
        defaultAccentRgb = argb & 0xFFFFFF;
        setAccent(0);
    }

    void setAccent(int argb) {
        final int nextRim;
        final int nextHalo;
        if (argb == 0) {
            glowRgb = defaultAccentRgb;
            nextRim = 0xFF000000 | defaultAccentRgb;
            nextHalo = 0x48000000 | defaultAccentRgb;
        } else {
            glowRgb = argb & 0xFFFFFF;
            int r = (((glowRgb >> 16) & 0xFF) + 255) / 2;
            int g = (((glowRgb >> 8) & 0xFF) + 255) / 2;
            int b = ((glowRgb & 0xFF) + 255) / 2;
            int lifted = (r << 16) | (g << 8) | b;
            nextRim = 0xFF000000 | lifted;
            nextHalo = 0x58000000 | glowRgb;
        }

        if (nextRim == targetRimColor && nextHalo == targetHaloColor
                && (accentAnimator == null || !accentAnimator.isRunning())
                && currentRimColor == nextRim && currentHaloColor == nextHalo) {
            return;
        }

        if (accentAnimator != null) {
            accentAnimator.cancel();
            accentAnimator = null;
        }
        targetRimColor = nextRim;
        targetHaloColor = nextHalo;

        if (!animations || !isAttachedToWindow() || !ValueAnimator.areAnimatorsEnabled()
                || (currentRimColor == nextRim && currentHaloColor == nextHalo)) {
            currentRimColor = nextRim;
            currentHaloColor = nextHalo;
            rim.setColor(currentRimColor);
            halo.setColor(currentHaloColor);
            invalidate();
            return;
        }

        final int startRim = currentRimColor;
        final int startHalo = currentHaloColor;
        accentAnimator = ValueAnimator.ofObject(argbEvaluator, startRim, nextRim);
        accentAnimator.setDuration(ACCENT_ANIM_MS);
        accentAnimator.setInterpolator(new DecelerateInterpolator());
        accentAnimator.addUpdateListener(anim -> {
            currentRimColor = (Integer) anim.getAnimatedValue();
            currentHaloColor = (Integer) argbEvaluator.evaluate(anim.getAnimatedFraction(), startHalo, nextHalo);
            rim.setColor(currentRimColor);
            halo.setColor(currentHaloColor);
            invalidate();
        });
        accentAnimator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (accentAnimator != null) {
            accentAnimator.cancel();
            accentAnimator = null;
        }
        super.onDetachedFromWindow();
    }

    /** One of Config's GLASS_* styles ("glass", "rim", "halo"). */
    void setStyle(String style) {
        flat = Config.GLASS_RIM.equals(style) || Config.GLASS_HALO.equals(style);
        haloOnly = Config.GLASS_HALO.equals(style);
        rim.setStrokeWidth((flat ? 2.2f : 2.8f) * density);
        invalidate();
    }

    void setRadius(float px) {
        if (Math.abs(radius - px) < 0.5f) return;
        radius = px;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fill.setShader(new LinearGradient(0, 0, 0, h, 0x28FFFFFF, 0x06FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float inset = 6f * density;
        rect.set(inset, inset, getWidth() - inset, getHeight() - inset);

        if (!flat || haloOnly) {
            float haloOut = 2.2f * density;
            canvas.drawRoundRect(rect.left - haloOut, rect.top - haloOut,
                    rect.right + haloOut, rect.bottom + haloOut,
                    radius + haloOut, radius + haloOut, halo);
        }
        if (!flat) {
            canvas.drawRoundRect(rect, radius, radius, fill);
        }
        canvas.drawRoundRect(rect, radius, radius, rim);
    }
}
