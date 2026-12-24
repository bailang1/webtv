package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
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
 * 由「设置 → 增强功能 → 玻璃效果」切换：
 * 半透明 = 原来的 9-patch 玻璃按钮（兜底）；
 * 磨砂玻璃 = quiet-tv 同款：窗口采样 → 4 采样扩散 → QuickGlassContrast.soften 调色 → 圆角裁剪铺满；
 * 液态玻璃 = 同一底图 + LiquidGlassLens 倒角折射。
 */
public class GlassButtonDrawable extends Drawable {

    private final Context context;
    private final boolean dot;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF tmp = new RectF();
    private final LiquidGlassLens lens = new LiquidGlassLens(LiquidGlassLens.Surface.CONTROL);
    private QuickGlassOptics optics;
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
        else if (Setting.GLASS_FROSTED.equals(style)) drawFrosted(canvas, r);
        else drawOriginal(canvas);
    }

    /** 半透明：原来的 9-patch（磨砂质感 PNG，兜底方案）。 */
    private void drawOriginal(Canvas canvas) {
        int id = dot ? (hasState(android.R.attr.state_selected) ? R.drawable.bg_glass_dot_focused : R.drawable.bg_glass_dot_normal)
                : (hasState(android.R.attr.state_selected) ? R.drawable.bg_glass_pill_focused : R.drawable.bg_glass_pill);
        Drawable d = context.getDrawable(id);
        if (d == null) return;
        d.setBounds(getBounds());
        d.draw(canvas);
    }

    /** 磨砂玻璃：quiet-tv QuickControlGlass.drawBody（非折射）—— 只画 soft 底图。 */
    private void drawFrosted(Canvas canvas, float r) {
        View host = getCallback() instanceof View ? (View) getCallback() : null;
        GlassBackdrop.Prepared p = host == null ? null : GlassBackdrop.prepared(host);
        if (p == null || p.soft == null || p.soft.isRecycled()) {
            drawOriginal(canvas);
            return;
        }
        drawSoft(canvas, host, p.soft, r);
    }

    /** 液态玻璃：soft 底图 + LiquidGlassLens 倒角折射（CONTROL 表面参数）。 */
    private void drawLiquid(Canvas canvas, float r) {
        View host = getCallback() instanceof View ? (View) getCallback() : null;
        if (host != null && host.getRootView() != null) {
            View root = host.getRootView();
            QuickControlGlass glass = DesktopGlass.sample(host);
            if (glass != null) {
                int[] gr = new int[2], gh = new int[2];
                root.getLocationOnScreen(gr); host.getLocationOnScreen(gh);
                float hx = host.getScaleX(), hy = host.getScaleY();
                float sx = root.getScaleX() * hx, sy = root.getScaleY() * hy;
                if (sx > 0 && sy > 0 && glass.alignCrop(Math.round((gr[0] - gh[0]) / sx), Math.round((gr[1] - gh[1]) / sy), Math.round(root.getWidth() / hx), Math.round(root.getHeight() / hy))) {
                    glass.draw(canvas, rect, r, density, lens);
                    return;
                }
            }
        }
        GlassBackdrop.Prepared p = host == null ? null : GlassBackdrop.prepared(host);
        if (p == null || p.soft == null || p.soft.isRecycled()) {
            drawOriginal(canvas);
            return;
        }
        drawSoft(canvas, host, p.soft, r);
        // quiet-tv QuickControlGlass.drawBody: API33+ 走 QuickGlassOptics(AGSL RuntimeShader 折射)；低版本退回 bevel + LiquidGlassLens
        Bitmap lensBmp = p.bevel != null && !p.bevel.isRecycled() ? p.bevel : p.soft;
        host.getLocationInWindow(loc);
        View root = host.getRootView();
        root.getLocationInWindow(rloc);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (optics == null) optics = new QuickGlassOptics();
            BitmapShader shader = new BitmapShader(lensBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float scale = Math.max(root.getWidth() / (float) lensBmp.getWidth(), root.getHeight() / (float) lensBmp.getHeight());
            float left = (loc[0] - rloc[0]) + (root.getWidth() - lensBmp.getWidth() * scale) / 2f;
            float top = (loc[1] - rloc[1]) + (root.getHeight() - lensBmp.getHeight() * scale) / 2f;
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate(left - loc[0], top - loc[1]);
            shader.setLocalMatrix(m);
            QuickGlassOptics.filter(shader);
            optics.draw(canvas, rect, r, density, shader, lens.surface);
            return;
        }
        lens.draw(canvas, lensBmp, rect, r, density, loc[0] - rloc[0], loc[1] - rloc[1],
                root.getWidth(), root.getHeight(), 255);
    }

    private void drawSoft(Canvas canvas, View host, Bitmap soft, float r) {
        host.getLocationInWindow(loc);
        View root = host.getRootView();
        root.getLocationInWindow(rloc);
        float scale = Math.max(root.getWidth() / (float) soft.getWidth(), root.getHeight() / (float) soft.getHeight());
        float left = (loc[0] - rloc[0]) + (root.getWidth() - soft.getWidth() * scale) / 2f;
        float top = (loc[1] - rloc[1]) + (root.getHeight() - soft.getHeight() * scale) / 2f;
        BitmapShader shader = new BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(left - loc[0], top - loc[1]);
        shader.setLocalMatrix(m);
        paint.setShader(shader);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(255);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);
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
