package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.NonNull;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.setting.Setting;

/**
 * 玻璃按钮背景（顶部来源 pill / ⋮ 圆按钮 / 分类 chip）。
 * 由「设置 → 增强功能 → 玻璃效果」切换：半透明 / 磨砂玻璃 / 液态玻璃。
 */
public class GlassButtonDrawable extends Drawable {

    private final Context context;
    private final boolean dot;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF tmp = new RectF();
    private final LiquidGlassLens lens = new LiquidGlassLens(LiquidGlassLens.Surface.CONTROL);
    private final float density;
    private final int[] loc = new int[2];
    private final int[] rloc = new int[2];

    public GlassButtonDrawable(Context context, boolean dot) {
        this.context = context.getApplicationContext();
        this.dot = dot;
        this.density = context.getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
    }

    @Override
    protected boolean onStateChange(int[] state) {
        invalidateSelf();
        return super.onStateChange(state);
    }

    private boolean hasState(int id) {
        int[] st = getState();
        if (st != null) for (int s : st) if (s == id) return true;
        return false;
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (GlassBackdrop.capturing()) return;
        Rect b = getBounds();
        if (b.isEmpty()) return;
        rect.set(b);
        float r = dot ? b.height() / 2f : Math.min(b.width(), b.height()) / 2f;
        if (hasState(android.R.attr.state_focused)) {
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            canvas.drawRoundRect(rect, r, r, paint);
            return;
        }
        String style = Setting.getGlassStyle();
        if (Setting.GLASS_LIQUID.equals(style)) drawLiquid(canvas, r);
        else if (Setting.GLASS_TRANSLUCENT.equals(style)) drawTranslucent(canvas, r);
        else drawFrosted(canvas);
    }

    private void drawFrosted(Canvas canvas) {
        int id = dot ? (hasState(android.R.attr.state_selected) ? R.drawable.bg_glass_dot_focused : R.drawable.bg_glass_dot_normal)
                : (hasState(android.R.attr.state_selected) ? R.drawable.bg_glass_pill_focused : R.drawable.bg_glass_pill);
        Drawable d = context.getDrawable(id);
        if (d == null) return;
        d.setBounds(getBounds());
        d.draw(canvas);
    }

    private void drawTranslucent(Canvas canvas, float r) {
        paint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0x40FFFFFF, 0x1AFFFFFF, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);
        drawRim(canvas, r, 0x66FFFFFF, 1.2f);
    }

    private void drawLiquid(Canvas canvas, float r) {
        View host = getCallback() instanceof View ? (View) getCallback() : null;
        Bitmap shot = host == null ? null : GlassBackdrop.get(host);
        paint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0x30FFFFFF, 0x14FFFFFF, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);
        if (shot != null) {
            host.getLocationInWindow(loc);
            View root = host.getRootView();
            root.getLocationInWindow(rloc);
            lens.draw(canvas, shot, rect, r, density, loc[0] - rloc[0], loc[1] - rloc[1],
                    root.getWidth(), root.getHeight(), 255);
        }
        drawRim(canvas, r, 0x99FFFFFF, 1.4f);
    }

    private void drawRim(Canvas canvas, float r, int color, float dp) {
        float sw = Math.max(1f, dp * density);
        stroke.setColor(color);
        stroke.setStrokeWidth(sw);
        tmp.set(rect);
        float inset = Math.min(sw / 2f, Math.min(tmp.width(), tmp.height()) / 4f);
        tmp.inset(inset, inset);
        canvas.drawRoundRect(tmp, Math.max(0, r - inset), Math.max(0, r - inset), stroke);
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return android.graphics.PixelFormat.TRANSLUCENT;
    }
}
