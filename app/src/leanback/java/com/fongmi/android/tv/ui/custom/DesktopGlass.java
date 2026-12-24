package com.fongmi.android.tv.ui.custom;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import java.util.concurrent.Executors;

/** webtv glue for quiet-tv's QuickControlGlass.Capture — full-screen screen-coordinate background. */
final class DesktopGlass {
    private static QuickControlGlass.Capture capture;
    private static final RectF dst = new RectF();

    static QuickControlGlass sample(View host) {
        View root = host.getRootView();
        int w = root.getWidth(), h = root.getHeight();
        if (w < 1 || h < 1) return null;
        if (capture == null) capture = new QuickControlGlass.Capture(false, DesktopGlass::drawBackground,
                Executors.newSingleThreadExecutor(), DesktopGlass::redraw);
        return capture.sample(0, 0, w, h, Math.min(480, w), 320);
    }

    static void invalidate() { if (capture != null) capture.invalidate(); }

    private static void redraw() {
        View root = GlassBackdrop.rootView();
        if (root != null) GlassBackdrop.refresh(root);
    }

    private static void drawBackground(Canvas canvas, Paint paint) {
        // 背景 = 当前窗口画面（GlassBackdrop.shot，按 root 尺寸铺满，屏幕坐标对齐）
        View root = GlassBackdrop.rootView();
        Bitmap shot = GlassBackdrop.shot();
        if (shot == null || shot.isRecycled() || root == null) { canvas.drawColor(0xFF101216); return; }
        dst.set(0, 0, root.getWidth(), root.getHeight());
        canvas.drawBitmap(shot, null, dst, paint);
    }
}