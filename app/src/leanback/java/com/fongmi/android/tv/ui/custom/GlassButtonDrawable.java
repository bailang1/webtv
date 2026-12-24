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
 * 磨砂玻璃 = 模糊后的背景 + 白色雾面；
 * 液态玻璃 = 模糊背景 + 倒角折射(透镜) + 顶部高光。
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

    /** 磨砂玻璃：模糊的背景（裁剪成圆角）+ 白色雾面 + 顶部微光 + 细边。 */
    private void drawFrosted(Canvas canvas, float r) {
        if (!drawBackdrop(canvas, r, 0x5CFFFFFF)) {
            drawOriginal(canvas);
            return;
        }
        paint.setShader(new LinearGradient(0, rect.top, 0, rect.top + rect.height() * 0.55f, 0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);
        drawRim(canvas, r, 0x99FFFFFF, 1.2f);
    }

    /** 液态玻璃：模糊背景 + 顶光渐变 + 倒角折射透镜 + 亮边。 */
    private void drawLiquid(Canvas canvas, float r) {
        if (!drawBackdrop(canvas, r, 0x1FFFFFFF)) {
            drawOriginal(canvas);
            return;
        }
        paint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0x33FFFFFF, 0x0DFFFFFF, Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);
        View host = getCallback() instanceof View ? (View) getCallback() : null;
        if (host != null) {
            Bitmap shot = GlassBackdrop.get(host);
            if (shot != null) {
                host.getLocationInWindow(loc);
                View root = host.getRootView();
                root.getLocationInWindow(rloc);
                lens.draw(canvas, shot, rect, r, density, loc[0] - rloc[0], loc[1] - rloc[1],
                        root.getWidth(), root.getHeight(), 255);
            }
        }
        drawRim(canvas, r, 0xB3FFFFFF, 1.4f);
    }

    /** 把模糊的窗口截图裁剪到按钮圆角内并铺满；上面再叠一层半透明白（haze）。 */
    private boolean drawBackdrop(Canvas canvas, float r, int haze) {
        View host = getCallback() instanceof View ? (View) getCallback() : null;
        if (host == null) return false;
        Bitmap bmp = GlassBackdrop.getBlurred(host);
        if (bmp == null || bmp.isRecycled()) return false;
        host.getLocationInWindow(loc);
        View root = host.getRootView();
        root.getLocationInWindow(rloc);
        float scale = root.getWidth() / (float) bmp.getWidth();
        Path path = new Path();
        path.addRoundRect(rect, r, r, Path.Direction.CW);
        int save = canvas.save();
        canvas.clipPath(path);
        BitmapShader shader = new BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(-(loc[0] - rloc[0]), -(loc[1] - rloc[1]));
        shader.setLocalMatrix(m);
        paint.setShader(shader);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        canvas.drawRect(rect, paint);
        paint.setShader(null);
        paint.setColor(haze);
        canvas.drawRect(rect, paint);
        paint.setAlpha(255);
        canvas.restoreToCount(save);
        return true;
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
