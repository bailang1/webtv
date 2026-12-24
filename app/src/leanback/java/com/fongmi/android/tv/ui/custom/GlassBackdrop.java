package com.fongmi.android.tv.ui.custom;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** 玻璃按钮的采样底图：把窗口内容画进一张缩小的 Bitmap（期间临时隐藏玻璃按钮本身），并缓存光学处理过的 soft/bevel。 */
public final class GlassBackdrop {

    /** 一帧的预处理结果：soft = 磨砂底图（diffuse+soften），bevel = 折射用底图。 */
    static final class Prepared {
        final Bitmap soft;
        final Bitmap bevel;

        Prepared(Bitmap soft, Bitmap bevel) {
            this.soft = soft;
            this.bevel = bevel;
        }
    }

    private static WeakReference<View> rootRef = new WeakReference<>(null);
    private static Bitmap shot;
    private static Prepared prepared;
    private static Bitmap preparedFor;
    private static boolean capturing;
    private static boolean pending;
    private static boolean watching;
    private static int lastSig;
    private static final android.os.Handler TICK = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final Runnable TICK_RUN = new Runnable() {
        @Override
        public void run() {
            if (!watching) return;
            View root = rootRef.get();
            if (root != null) captureIfChanged(root);
            TICK.postDelayed(this, com.fongmi.android.tv.setting.Setting.GLASS_LIQUID.equals(com.fongmi.android.tv.setting.Setting.getGlassStyle()) ? 150 : 350);
        }
    };

    /** 实时跟随背景：每 500ms 重采一次窗口，画面没变（签名相同）就跳过。 */
    static View rootView() { return rootRef.get(); }

    static Bitmap shot() { return shot; }

    public static void watch(View host) {
        View root = host.getRootView();
        if (root == null) return;
        rootRef = new WeakReference<>(root);
        if (!watching) {
            watching = true;
            TICK.post(TICK_RUN);
        }
    }

    public static void unwatch() {
        watching = false;
        TICK.removeCallbacks(TICK_RUN);
    }

    private static int signature(Bitmap b) {
        int h = 7;
        int w = b.getWidth(), hh = b.getHeight();
        for (int y = 4; y < hh; y += 17) {
            for (int x = 4; x < w; x += 17) h = h * 31 + b.getPixel(x, y);
        }
        return h;
    }

    private GlassBackdrop() {
    }

    static boolean capturing() {
        return capturing;
    }

    static Bitmap get(View host) {
        View root = host.getRootView();
        if (root == null) return null;
        if (shot != null && !shot.isRecycled() && rootRef.get() == root) return shot;
        request(root);
        return null;
    }

    /** quiet-tv QuickControlGlass.prepare 同款：4 采样扩散 → QuickGlassContrast.soften → bevel。 */
    static Prepared prepared(View host) {
        Bitmap s = get(host);
        if (s == null || s.isRecycled()) return null;
        if (prepared != null && preparedFor == s) return prepared;
        Bitmap soft = GlassOptics.diffuse(s, 320);
        GlassOptics.soften(soft, false, false);
        Bitmap bevel = GlassOptics.bevel(s, null, false);
        prepared = new Prepared(soft, bevel);
        preparedFor = s;
        return prepared;
    }

    static void request(View host) {
        View root = host.getRootView();
        if (root == null) return;
        if (rootRef.get() == root) shot = null;
        if (pending) return;
        pending = true;
        root.post(() -> {
            pending = false;
            capture(root);
        });
    }

    /** 设置变化后重新采样并刷新所有玻璃。 */
    public static void refresh(View host) {
        View root = host.getRootView();
        if (root == null) return;
        shot = null;
        prepared = null;
        preparedFor = null;
        refreshGlass(root);
        request(root);
    }

    private static void refreshGlass(View v) {
        if (v.getBackground() instanceof GlassButtonDrawable) v.invalidate();
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) refreshGlass(g.getChildAt(i));
        }
    }

    private static void capture(View root) {
        captureIfChanged(root, true);
    }

    private static void captureIfChanged(View root) {
        captureIfChanged(root, false);
    }

    private static void captureIfChanged(View root, boolean force) {
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return;
        ArrayList<View> hidden = new ArrayList<>();
        try {
            int sw = Math.min(w, 960);
            int sh = Math.max(1, Math.round(h * (sw / (float) w)));
            Bitmap bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.scale(sw / (float) w, sh / (float) h);
            // 采样当前画面（实时跟着背景/轮播/滚动变化），期间隐藏玻璃按钮自身
            // 不切 View 的可见性（会闪）：只画 ImageView（海报/封面）作为背景底图，文字/图标不参与采样
            canvas.drawColor(0xFF101216);
            capturing = true;
            try {
                root.draw(canvas);
            } finally {
                capturing = false;
            }
            int sig = signature(bmp);
            if (!force && shot != null && sig == lastSig) {
                bmp.recycle();
                return;
            }
            lastSig = sig; DesktopGlass.invalidate();
            if (shot != null && shot != bmp && !shot.isRecycled()) shot.recycle();
            shot = bmp;
            prepared = null;
            preparedFor = null;
            rootRef = new WeakReference<>(root);
            refreshGlass(root);
        } catch (Throwable ignored) {
        }
    }

    private static void drawImages(View v, Canvas canvas) {
        if (v.getVisibility() != View.VISIBLE || v.getAlpha() <= 0.01f) return;
        if (v.getBackground() instanceof GlassButtonDrawable) return;
        if (v instanceof android.widget.ImageView) {
            if (v.getWidth() > 0 && v.getHeight() > 0) {
                int[] l = new int[2];
                v.getLocationInWindow(l);
                canvas.save();
                canvas.translate(l[0], l[1]);
                canvas.clipRect(0, 0, v.getWidth(), v.getHeight());
                v.draw(canvas);
                canvas.restore();
            }
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) drawImages(g.getChildAt(i), canvas);
        }
    }

    static View wallView(View v) { return findWall(v); }

    private static View findWall(View v) {
        if (v instanceof CustomWallView) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = findWall(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void collect(View v, ArrayList<View> hidden) {
        if (v.getVisibility() == View.VISIBLE &&
                (v.getBackground() instanceof GlassButtonDrawable || v instanceof android.widget.TextView)) {
            hidden.add(v);
            v.setVisibility(View.INVISIBLE);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), hidden);
        }
    }
}
