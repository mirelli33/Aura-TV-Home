package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Material Design 3 (Material You) Tonal Surface Container shelf platter behind the dock row.
 * Optimized to render in 3 ultra-fast GPU draw calls (1 elevation shadow + 1 M3 tonal surface container
 * + 1 M3 dynamic outline), eliminating multi-pass overdraw on 1 GB RAM TVs.
 */
public class DockDecoration extends RecyclerView.ItemDecoration {

    private final int dockSize;
    private final float density;
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF shadowRect = new RectF();
    private float cachedTop = Float.NaN;
    private float cachedBottom = Float.NaN;
    private int surfaceTopColor = 0xEE282433;
    private int surfaceBottomColor = 0xF21B1824;
    private int accentColor = 0xFFD0BCFF;

    DockDecoration(int dockSize, float density, boolean translucent) {
        this.dockSize = dockSize;
        this.density = density;
        shadow.setColor(0x48000000);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(1.5f * density);
    }

    public void setPalette(MaterialThemeHelper.Palette palette) {
        if (palette == null) return;
        this.surfaceTopColor = palette.surfaceContainerHigh;
        this.surfaceBottomColor = palette.surfaceContainer;
        this.accentColor = palette.primaryAccent;
        this.cachedTop = Float.NaN;
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int pos = parent.getChildAdapterPosition(view);
        if (pos >= 0 && pos < dockSize) {
            outRect.top = (int) (8 * density);
            outRect.bottom = (int) (46 * density);
        }
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        boolean any = false;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0 || pos >= dockSize) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : child.findViewById(R.id.card);
            if (card == null) continue;
            float l = child.getLeft() + card.getLeft();
            float t = child.getTop() + card.getTop() + child.getTranslationY();
            float r = l + card.getWidth();
            float b = t + card.getHeight();
            if (!any) {
                rect.set(l, t, r, b);
                any = true;
            } else {
                rect.union(l, t, r, b);
            }
        }
        if (!any) return;
        float padX = 18 * density;
        float padY = 18 * density;
        rect.inset(-padX, -padY);
        float radius = 30 * density;

        if (rect.top != cachedTop || rect.bottom != cachedBottom) {
            cachedTop = rect.top;
            cachedBottom = rect.bottom;
            surface.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                    surfaceTopColor, surfaceBottomColor, Shader.TileMode.CLAMP));
            int topRim = (0x88 << 24) | (accentColor & 0x00FFFFFF);
            int botRim = (0x2E << 24) | (accentColor & 0x00FFFFFF);
            outline.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                    topRim, botRim, Shader.TileMode.CLAMP));
        }

        float drop = 8 * density;
        shadowRect.set(rect.left - 3 * density, rect.top + drop, rect.right + 3 * density, rect.bottom + drop);
        c.drawRoundRect(shadowRect, radius + 2 * density, radius + 2 * density, shadow);
        c.drawRoundRect(rect, radius, radius, surface);
        c.drawRoundRect(rect, radius, radius, outline);
    }
}
