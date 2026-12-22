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
            Glide.with(activity).asBitmap().load(ImgUtil.getUrl(pic)).override(480, 480).centerCrop().into(new CustomTarget<Bitmap>() {
                @Override public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                    if (!pic.equals(view.getTag())) return;
                    view.setImageBitmap(blur(resource, 12, 2));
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
        int[] pix = new int[w * h], tmp = new int[w * h];
        src.getPixels(pix, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < passes; pass++) {
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int r = 0, g = 0, b = 0, c = 0;
                for (int dx = -radius; dx <= radius; dx++) {
                    int p = pix[y * w + Math.min(w - 1, Math.max(0, x + dx))];
                    r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255; c++;
                }
                tmp[y * w + x] = 0xFF000000 | ((r / c) << 16) | ((g / c) << 8) | (b / c);
            }
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) {
                int r = 0, g = 0, b = 0, c = 0;
                for (int dy = -radius; dy <= radius; dy++) {
                    int p = tmp[Math.min(h - 1, Math.max(0, y + dy)) * w + x];
                    r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255; c++;
                }
                pix[y * w + x] = 0xFF000000 | ((r / c) << 16) | ((g / c) << 8) | (b / c);
            }
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pix, 0, w, 0, 0, w, h);
        return out;
    }
}
