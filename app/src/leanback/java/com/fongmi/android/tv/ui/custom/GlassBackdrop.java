package com.fongmi.android.tv.ui.custom;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** 液态玻璃的采样底图：把窗口内容画进一张缩小的 Bitmap（期间临时隐藏玻璃按钮本身）。 */
public final class GlassBackdrop {

    private static WeakReference<View> rootRef = new WeakReference<>(null);
    private static Bitmap shot;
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
}
