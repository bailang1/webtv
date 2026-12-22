package com.fongmi.android.tv.ui.custom;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.fongmi.android.tv.utils.ImgUtil;

/** 详情/聚合页的背景：用点击卡片时已有的海报做低分辨率模糊，避免先露星空背景。 */
public class BlurBackdrop {

    public static ImageView attach(Activity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return null;
        ImageView view = new ImageView(activity);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setColorFilter(0x66000000, PorterDuff.Mode.SRC_ATOP);
        content.addView(view, Math.min(1, content.getChildCount()), new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return view;
    }

    public static void update(Activity activity, ImageView view, String pic) {
        update(activity, view, pic, null);
    }

    /** pic 为空或加载失败时，退回 fallback（例如进入聚合页时那本片的海报）。 */
    public static void update(Activity activity, ImageView view, String pic, String fallback) {
        if (view == null) return;
        String first = pic == null || pic.isEmpty() ? fallback : pic;
        if (first == null || first.isEmpty()) return;
        if (first.equals(view.getTag())) return;
        view.setTag(first);
        load(activity, view, first, fallback);
    }

    private static void load(Activity activity, ImageView view, String pic, String fallback) {
        try {
            Glide.with(activity).asBitmap().load(ImgUtil.getUrl(pic)).override(128, 128).centerCrop().into(new CustomTarget<Bitmap>() {
                @Override public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                    if (!pic.equals(view.getTag())) return;
                    view.setImageBitmap(blur(resource, 5, 2));
                }
                @Override public void onLoadFailed(@Nullable Drawable errorDrawable) {
                    if (fallback == null || fallback.isEmpty() || fallback.equals(pic)) return;
                    view.setTag(fallback);
                    load(activity, view, fallback, null);
                }
                @Override public void onLoadCleared(@Nullable Drawable placeholder) { }
            });
        } catch (Throwable ignored) { }
    }

    public static Bitmap blur(Bitmap src, int radius) {
        return blur(src, radius, 3);
    }

    public static Bitmap blur(Bitmap src, int radius, int passes) {
        int w = src.getWidth(), h = src.getHeight();
        if (radius <= 0 || passes <= 0) return src;
        int[] pix = new int[w * h], tmp = new int[w * h];
        src.getPixels(pix, 0, w, 0, 0, w, h);
        int win = radius * 2 + 1;
        for (int pass = 0; pass < passes; pass++) {
            // horizontal: pix -> tmp, sliding window (O(1) per pixel regardless of radius)
            for (int y = 0; y < h; y++) {
                int base = y * w;
                int r = 0, g = 0, b = 0;
                for (int d = -radius; d <= radius; d++) {
                    int p = pix[base + clamp(d, w)];
                    r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255;
                }
                for (int x = 0; x < w; x++) {
                    tmp[base + x] = 0xFF000000 | ((r / win) << 16) | ((g / win) << 8) | (b / win);
                    int pOut = pix[base + clamp(x - radius, w)];
                    int pIn = pix[base + clamp(x + radius + 1, w)];
                    r += ((pIn >> 16) & 255) - ((pOut >> 16) & 255);
                    g += ((pIn >> 8) & 255) - ((pOut >> 8) & 255);
                    b += (pIn & 255) - (pOut & 255);
                }
            }
            // vertical: tmp -> pix, sliding window
            for (int x = 0; x < w; x++) {
                int r = 0, g = 0, b = 0;
                for (int d = -radius; d <= radius; d++) {
                    int p = tmp[clamp(d, h) * w + x];
                    r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255;
                }
                for (int y = 0; y < h; y++) {
                    pix[y * w + x] = 0xFF000000 | ((r / win) << 16) | ((g / win) << 8) | (b / win);
                    int pOut = tmp[clamp(y - radius, h) * w + x];
                    int pIn = tmp[clamp(y + radius + 1, h) * w + x];
                    r += ((pIn >> 16) & 255) - ((pOut >> 16) & 255);
                    g += ((pIn >> 8) & 255) - ((pOut >> 8) & 255);
                    b += (pIn & 255) - (pOut & 255);
                }
            }
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pix, 0, w, 0, 0, w, h);
        return out;
    }

    private static int clamp(int i, int n) {
        return i < 0 ? 0 : (i >= n ? n - 1 : i);
    }
}
