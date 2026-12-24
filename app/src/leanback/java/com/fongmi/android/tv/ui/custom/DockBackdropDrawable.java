package com.fongmi.android.tv.ui.custom;

import android.graphics.Canvas;
import android.graphics.Paint;

final class DockBackdropDrawable {
    interface Background { void draw(Canvas canvas, Paint paint); }

    static void blurPixels(int[] px, int w, int h, int radius) {
        if (radius <= 0 || w <= 0 || h <= 0 || px.length < w * h) return;
        int[] tmp = new int[w * h];
        int r = radius;
        for (int pass = 0; pass < 3; pass++) {
            for (int y = 0; y < h; y++) {
                int base = y * w; long sr = 0, sg = 0, sb = 0; int n = 0;
                for (int x = 0; x < w; x++) {
                    int c = px[base + x]; sr += (c >> 16) & 255; sg += (c >> 8) & 255; sb += c & 255; n++;
                    if (n > 2 * r + 1) { int d = px[base + x - 2 * r - 1]; sr -= (d >> 16) & 255; sg -= (d >> 8) & 255; sb -= d & 255; n--; }
                    tmp[base + x] = 0xff000000 | ((int) (sr / n) << 16) | ((int) (sg / n) << 8) | (int) (sb / n);
                }
            }
            for (int x = 0; x < w; x++) {
                long sr = 0, sg = 0, sb = 0; int n = 0;
                for (int y = 0; y < h; y++) {
                    int c = tmp[y * w + x]; sr += (c >> 16) & 255; sg += (c >> 8) & 255; sb += c & 255; n++;
                    if (n > 2 * r + 1) { int d = tmp[(y - 2 * r - 1) * w + x]; sr -= (d >> 16) & 255; sg -= (d >> 8) & 255; sb -= d & 255; n--; }
                    px[y * w + x] = 0xff000000 | ((int) (sr / n) << 16) | ((int) (sg / n) << 8) | (int) (sb / n);
                }
            }
        }
    }
}