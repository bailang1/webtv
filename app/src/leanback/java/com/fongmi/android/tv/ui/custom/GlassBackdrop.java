package com.fongmi.android.tv.ui.custom;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** 玻璃按钮的采样底图：把窗口内容画进一张缩小的 Bitmap（期间临时隐藏玻璃按钮本身），并缓存一份模糊版。 */
public final class GlassBackdrop {

    private static WeakReference<View> rootRef = new WeakReference<>(null);
    private static Bitmap shot;
    private static Bitmap blurred;
    private static Bitmap blurredFor;
    private static boolean capturing;
    private static boolean pending;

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

    /** 模糊版底图（磨砂 / 液态玻璃用）。首次调用时对缩小的 shot 做三次盒式模糊，之后复用。 */
    static Bitmap getBlurred(View host) {
        Bitmap s = get(host);
        if (s == null || s.isRecycled()) return null;
        if (blurred != null && !blurred.isRecycled() && blurredFor == s) return blurred;
        blurred = boxBlur(s, 14);
        blurredFor = s;
        return blurred;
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
        blurred = null;
        blurredFor = null;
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
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return;
        ArrayList<View> hidden = new ArrayList<>();
        try {
            int sw = Math.min(w, 960);
            int sh = Math.max(1, Math.round(h * (sw / (float) w)));
            Bitmap bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.scale(sw / (float) w, sh / (float) h);
            capturing = true;
            try {
                collect(root, hidden);
                root.draw(canvas);
            } finally {
                capturing = false;
                for (View v : hidden) v.setVisibility(View.VISIBLE);
            }
            shot = bmp;
            blurred = null;
            blurredFor = null;
            rootRef = new WeakReference<>(root);
            root.invalidate();
        } catch (Throwable ignored) {
        }
    }

    private static void collect(View v, ArrayList<View> hidden) {
        if (v.getVisibility() == View.VISIBLE && v.getBackground() instanceof GlassButtonDrawable) {
            hidden.add(v);
            v.setVisibility(View.INVISIBLE);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), hidden);
        }
    }

    /** 三次盒式模糊（近似高斯），只处理 ARGB int 数组，速度快。 */
    private static Bitmap boxBlur(Bitmap src, int radius) {
        int w = src.getWidth(), h = src.getHeight();
        int[] pix = new int[w * h];
        src.getPixels(pix, 0, w, 0, 0, w, h);
        int[] tmp = new int[w * h];
        for (int i = 0; i < 3; i++) {
            blurH(pix, tmp, w, h, radius);
            blurV(tmp, pix, w, h, radius);
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pix, 0, w, 0, 0, w, h);
        return out;
    }

    private static void blurH(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int base = y * w;
            long sa = 0, sr = 0, sg = 0, sb = 0;
            for (int x = -r; x <= r; x++) {
                int v = in[base + Math.max(0, Math.min(w - 1, x))];
                sa += (v >>> 24) & 0xff;
                sr += (v >>> 16) & 0xff;
                sg += (v >>> 8) & 0xff;
                sb += v & 0xff;
            }
            for (int x = 0; x < w; x++) {
                out[base + x] = ((int) (sa / div) << 24) | ((int) (sr / div) << 16) | ((int) (sg / div) << 8) | (int) (sb / div);
                int add = in[base + Math.min(w - 1, x + r + 1)];
                int sub = in[base + Math.max(0, x - r)];
                sa += ((add >>> 24) & 0xff) - ((sub >>> 24) & 0xff);
                sr += ((add >>> 16) & 0xff) - ((sub >>> 16) & 0xff);
                sg += ((add >>> 8) & 0xff) - ((sub >>> 8) & 0xff);
                sb += (add & 0xff) - (sub & 0xff);
            }
        }
    }

    private static void blurV(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int x = 0; x < w; x++) {
            long sa = 0, sr = 0, sg = 0, sb = 0;
            for (int y = -r; y <= r; y++) {
                int v = in[Math.max(0, Math.min(h - 1, y)) * w + x];
                sa += (v >>> 24) & 0xff;
                sr += (v >>> 16) & 0xff;
                sg += (v >>> 8) & 0xff;
                sb += v & 0xff;
            }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = ((int) (sa / div) << 24) | ((int) (sr / div) << 16) | ((int) (sg / div) << 8) | (int) (sb / div);
                int add = in[Math.min(h - 1, y + r + 1) * w + x];
                int sub = in[Math.max(0, y - r) * w + x];
                sa += ((add >>> 24) & 0xff) - ((sub >>> 24) & 0xff);
                sr += ((add >>> 16) & 0xff) - ((sub >>> 16) & 0xff);
                sg += ((add >>> 8) & 0xff) - ((sub >>> 8) & 0xff);
                sb += (add & 0xff) - (sub & 0xff);
            }
        }
    }
}
