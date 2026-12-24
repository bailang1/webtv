package com.fongmi.android.tv.ui.custom;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.BitmapShader;
import android.graphics.Shader;

/**
 * 从 quiet-tv 搬过来的玻璃光学处理：
 * QuickControlGlass.diffuse（4 采样降采样扩散）+ QuickGlassContrast.soften（局部扩散 + 高光压缩调色）
 * + QuickGlassContrast.bevel（折射用的高光压缩底图）。
 */
final class GlassOptics {

    private GlassOptics() {
    }

    /** 4 次双线性采样形成一个小低通，得到磨砂用的低分辨率底图。 */
    static Bitmap diffuse(Bitmap source, int targetWidth) {
        int w = Math.min(targetWidth, source.getWidth());
        int h = Math.max(1, Math.round(w * (source.getHeight() / (float) source.getWidth())));
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        BitmapShader shader = new BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Paint sampler = new Paint(Paint.FILTER_BITMAP_FLAG);
        sampler.setShader(shader);
        Matrix transform = new Matrix();
        float offset = .60f * w / targetWidth;
        for (int tap = 0; tap < 4; tap++) {
            transform.setScale(w / (float) source.getWidth(), h / (float) source.getHeight());
            transform.postTranslate(tap % 2 == 0 ? -offset : offset, tap < 2 ? -offset : offset);
            shader.setLocalMatrix(transform);
            sampler.setAlpha(Math.round(255f / (tap + 1)));
            canvas.drawRect(0, 0, w, h, sampler);
        }
        return result;
    }

    /** 局部扩散 + 高光压缩：把这帧低分辨率底图处理成磨砂玻璃的颜色。 */
    static void soften(Bitmap material, boolean page, boolean header) {
        int w = material.getWidth(), h = material.getHeight();
        int[] base = new int[w * h];
        material.getPixels(base, 0, w, 0, 0, w, h);
        if (page) blurPixels(base, w, h, Math.max(1, Math.round(w * .025f)));
        int[] diffuse = base.clone();
        blurPixels(diffuse, w, h, page ? Math.max(1, Math.round(w * .057f)) : header ? 2 : 4);
        for (int i = 0; i < base.length; i++) {
            int a = base[i], b = diffuse[i];
            float local = luma(Color.red(b), Color.green(b), Color.blue(b));
            float t = Math.max(0, Math.min(1, (local - 55f) / 90f));
            t = t * t * (3 - 2 * t);
            float r = Color.red(a) + (Color.red(b) - Color.red(a)) * t;
            float g = Color.green(a) + (Color.green(b) - Color.green(a)) * t;
            float blue = Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t;
            base[i] = tone(Color.alpha(a), r, g, blue, header ? 81f : page ? 105f : 135f, t);
        }
        material.setPixels(base, 0, w, 0, 0, w, h);
    }

    /** 折射采样用的底图：保留空间细节但压掉白色高光。 */
    static Bitmap bevel(Bitmap source, Bitmap reuse, boolean header) {
        int w = source.getWidth(), h = source.getHeight();
        if (reuse == null || reuse.getWidth() != w || reuse.getHeight() != h)
            reuse = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        int[] row = new int[w * Math.min(32, h)];
        for (int y = 0; y < h; y += 32) {
            int rows = Math.min(32, h - y);
            source.getPixels(row, 0, w, 0, y, w, rows);
            for (int x = 0; x < w * rows; x++) {
                int c = row[x];
                row[x] = tone(Color.alpha(c), Color.red(c), Color.green(c), Color.blue(c), header ? 120f : 175f, 0);
            }
            reuse.setPixels(row, 0, w, 0, y, w, rows);
        }
        return reuse;
    }

    private static int tone(int alpha, float r, float g, float b, float knee, float tint) {
        float y = luma(r, g, b);
        float excess = Math.max(0, y - 80f);
        float target = y - excess * excess / (excess + knee);
        float chroma = 1f + .10f * tint;
        float low = y - Math.min(r, Math.min(g, b)), high = Math.max(r, Math.max(g, b)) - y;
        if (low > 0) chroma = Math.min(chroma, target / low);
        if (high > 0) chroma = Math.min(chroma, (255 - target) / high);
        return Color.argb(alpha, channel(target + (r - y) * chroma),
                channel(target + (g - y) * chroma), channel(target + (b - y) * chroma));
    }

    private static float luma(float r, float g, float b) {
        return .2126f * r + .7152f * g + .0722f * b;
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value)));
    }

    /** 三次盒式模糊（std::近似高斯），输出 0xff alpha。 */
    private static void blurPixels(int[] pixels, int w, int h, int radius) {
        if (radius <= 0 || w <= 0 || h <= 0 || pixels.length == 0) return;
        int[] tmp = new int[pixels.length];
        for (int pass = 0; pass < 3; pass++) {
            blurH(pixels, tmp, w, h, radius);
            blurV(tmp, pixels, w, h, radius);
        }
    }

    private static void blurH(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int base = y * w;
            long sr = 0, sg = 0, sb = 0;
            for (int x = -r; x <= r; x++) {
                int v = in[base + Math.max(0, Math.min(w - 1, x))];
                sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255;
            }
            for (int x = 0; x < w; x++) {
                out[base + x] = 0xff000000 | ((int) (sr / div) << 16) | ((int) (sg / div) << 8) | (int) (sb / div);
                int add = in[base + Math.min(w - 1, x + r + 1)];
                int sub = in[base + Math.max(0, x - r)];
                sr += ((add >> 16) & 255) - ((sub >> 16) & 255);
                sg += ((add >> 8) & 255) - ((sub >> 8) & 255);
                sb += (add & 255) - (sub & 255);
            }
        }
    }

    private static void blurV(int[] in, int[] out, int w, int h, int r) {
        int div = 2 * r + 1;
        for (int x = 0; x < w; x++) {
            long sr = 0, sg = 0, sb = 0;
            for (int y = -r; y <= r; y++) {
                int v = in[Math.max(0, Math.min(h - 1, y)) * w + x];
                sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255;
            }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = 0xff000000 | ((int) (sr / div) << 16) | ((int) (sg / div) << 8) | (int) (sb / div);
                int add = in[Math.min(h - 1, y + r + 1) * w + x];
                int sub = in[Math.max(0, y - r) * w + x];
                sr += ((add >> 16) & 255) - ((sub >> 16) & 255);
                sg += ((add >> 8) & 255) - ((sub >> 8) & 255);
                sb += (add & 255) - (sub & 255);
            }
        }
    }
}
