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
 * Material Design 3 (Material You) Tonal Surface Container shelf platter behind the dock row,
 * combined with CleanYourTV v3.5 dock options (names, opacity, lightGlass, evenPadding, bandVisible,
 * singleRow, bandAll).
 */
public class DockDecoration extends RecyclerView.ItemDecoration {

    private final int dockSize;
    private final float density;
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassBase = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF shadowRect = new RectF();

    private final float namesRoom;
    private final boolean lightGlass;
    private final boolean evenPadding;
    private final boolean bandVisible;
    private final boolean singleRow;
    private final boolean bandAll;

    private float cachedTop = Float.NaN;
    private float cachedBottom = Float.NaN;
    private int surfaceTopColor = 0xEE282433;
    private int surfaceBottomColor = 0xF21B1824;
    private int accentColor = 0xFFD0BCFF;
    private final int opacityPercent;

    DockDecoration(int dockSize, float density, boolean translucent) {
        this(dockSize, density, translucent, false, 92, false, false, true, false, false);
    }

    DockDecoration(int dockSize, float density, boolean translucent, boolean names, int opacity, boolean lightGlass,
                   boolean evenPadding, boolean bandVisible, boolean singleRow, boolean bandAll) {
        this.dockSize = dockSize;
        this.density = density;
        this.namesRoom = names ? 22 * density : 0;
        this.opacityPercent = Math.max(30, Math.min(100, opacity));
        this.lightGlass = lightGlass;
        this.evenPadding = evenPadding;
        this.bandVisible = bandVisible;
        this.singleRow = singleRow;
        this.bandAll = singleRow && bandAll;
        shadow.setColor(0x48000000);
        glassBase.setColor(0x4D0C0E16);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(1.5f * density);
    }

    public void setPalette(MaterialThemeHelper.Palette palette) {
        if (palette == null) return;
        int alphaTop = Math.round(opacityPercent * 2.40f);
        int alphaBot = Math.round(opacityPercent * 2.48f);
        this.surfaceTopColor = (alphaTop << 24) | (palette.surfaceContainerHigh & 0x00FFFFFF);
        this.surfaceBottomColor = (alphaBot << 24) | (palette.surfaceContainer & 0x00FFFFFF);
        this.accentColor = palette.primaryAccent;
        this.cachedTop = Float.NaN;
    }

    /** Concentric corners: the band's radius is the tiles' radius plus the band's padding around them. */
    static float radiusPx(float tileRadiusPx, float paddingPx) {
        return tileRadiusPx + paddingPx;
    }

    /**
     * The band's padding on every side for dock_even_padding: the gap between two dock tiles (a cell minus its tile, as
     * AppAdapter.tileWidthPx lays them out), capped by the room the grid leaves at its edges.
     */
    static float evenPaddingPx(int innerWidthPx, int columns, int tileWidthPx, float roomPx) {
        float gap = columns > 0 ? innerWidthPx / (float) columns - tileWidthPx : 0f;
        return Math.max(0f, Math.min(gap, roomPx));
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int pos = parent.getChildAdapterPosition(view);
        if (pos >= 0 && (singleRow || pos < dockSize)) {
            outRect.top = (int) (8 * density);
            outRect.bottom = (int) (46 * density);
        }
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!bandVisible) return;
        boolean any = false;
        int cardWidth = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0 || (!bandAll && pos >= dockSize)) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : child.findViewById(R.id.card);
            if (card == null) continue;
            float l = child.getLeft() + card.getLeft();
            float t = child.getTop() + card.getTop() + child.getTranslationY();
            float r = l + card.getWidth();
            float b = t + card.getHeight();
            cardWidth = card.getWidth();
            if (!any) {
                rect.set(l, t, r, b);
                any = true;
            } else {
                rect.union(l, t, r, b);
            }
        }
        if (!any) return;
        float radius;
        if (evenPadding && cardWidth > 0) {
            int inner = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            float room = (singleRow ? rect.top : Math.min(rect.top, Math.min(rect.left, parent.getWidth() - rect.right))) - density;
            float even = evenPaddingPx(inner, dockSize, cardWidth, room);
            rect.inset(-even, -even);
            radius = radiusPx(AppAdapter.cornerRadius(cardWidth, density), even);
        } else {
            float padX = 18 * density;
            float padY = 18 * density;
            rect.inset(-padX, -padY);
            radius = 30 * density;
        }
        if (singleRow) {
            rect.left = Math.max(rect.left, density);
            rect.right = Math.min(rect.right, parent.getWidth() - density);
        }
        rect.bottom += namesRoom;

        if (rect.top != cachedTop || rect.bottom != cachedBottom) {
            cachedTop = rect.top;
            cachedBottom = rect.bottom;
            if (lightGlass) {
                surface.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                        0x28FFFFFF, 0x0EFFFFFF, Shader.TileMode.CLAMP));
                int botRim = (0x2E << 24) | (accentColor & 0x00FFFFFF);
                outline.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                        new int[]{0x99FFFFFF, 0x33FFFFFF, botRim},
                        new float[]{0f, 0.28f, 1f}, Shader.TileMode.CLAMP));
            } else {
                surface.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                        surfaceTopColor, surfaceBottomColor, Shader.TileMode.CLAMP));
                int topRim = (0x88 << 24) | (accentColor & 0x00FFFFFF);
                int botRim = (0x2E << 24) | (accentColor & 0x00FFFFFF);
                outline.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                        topRim, botRim, Shader.TileMode.CLAMP));
            }
        }

        float drop = 8 * density;
        shadowRect.set(rect.left - 3 * density, rect.top + drop, rect.right + 3 * density, rect.bottom + drop);
        c.drawRoundRect(shadowRect, radius + 2 * density, radius + 2 * density, shadow);
        if (lightGlass) {
            c.drawRoundRect(rect, radius, radius, glassBase);
        }
        c.drawRoundRect(rect, radius, radius, surface);
        c.drawRoundRect(rect, radius, radius, outline);
    }
}
