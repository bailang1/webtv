package com.fongmi.android.tv.ui.custom;

import android.graphics.Bitmap;

/**
 * Port of CatTV's ImagePalette: pick a representative "seed" colour from a poster.
 * The bitmap is downscaled to a tiny sample grid, colours are bucketed and the
 * hue neighbourhood with the best population x chroma fit wins.
 */
public final class ImagePalette {

    private static final int SAMPLE_SIZE = 24;
    private static final int BUCKET_SHIFT = 4;
    private static final int HUE_BUCKETS = 360;
    private static final int HUE_WINDOW_BACK = 14;
    private static final int HUE_WINDOW_FORWARD = 15;
    private static final int SOFT_CHROMA = 30;
    private static final int CUTOFF_CHROMA = 10;
    private static final float CUTOFF_PROPORTION = 0.01f;
    private static final float WEIGHT_PROPORTION = 0.7f;
    private static final float WEIGHT_CHROMA = 0.2f;

    private ImagePalette() {
    }

    public static Integer seedOf(Bitmap source) {
        if (source == null || source.getWidth() <= 0 || source.getHeight() <= 0) return null;
        try {
            Bitmap scaled = Bitmap.createScaledBitmap(source, SAMPLE_SIZE, SAMPLE_SIZE, false);
            int[] pixels = new int[SAMPLE_SIZE * SAMPLE_SIZE];
            scaled.getPixels(pixels, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE);
            if (scaled != source) scaled.recycle();
            return dominantArgb(pixels);
        } catch (Throwable e) {
            return null;
        }
    }

    private static Integer dominantArgb(int[] pixels) {
        final int bucketCount = 1 << (3 * (8 - BUCKET_SHIFT));
        int[] counts = new int[bucketCount];
        int[] sumR = new int[bucketCount];
        int[] sumG = new int[bucketCount];
        int[] sumB = new int[bucketCount];
        for (int pixel : pixels) {
            int r = (pixel >> 16) & 0xFF;
            int g = (pixel >> 8) & 0xFF;
            int b = pixel & 0xFF;
            int index = ((r >> BUCKET_SHIFT) << (2 * (8 - BUCKET_SHIFT)))
                    | ((g >> BUCKET_SHIFT) << (8 - BUCKET_SHIFT))
                    | (b >> BUCKET_SHIFT);
            counts[index]++;
            sumR[index] += r;
            sumG[index] += g;
            sumB[index] += b;
        }

        int[] rr = new int[bucketCount];
        int[] gg = new int[bucketCount];
        int[] bb = new int[bucketCount];
        int[] cc = new int[bucketCount];
        int n = 0;
        for (int i = 0; i < counts.length; i++) {
            int count = counts[i];
            if (count == 0) continue;
            rr[n] = sumR[i] / count;
            gg[n] = sumG[i] / count;
            bb[n] = sumB[i] / count;
            cc[n] = count;
            n++;
        }
        return pickSeedColor(rr, gg, bb, cc, n);
    }

    private static Integer pickSeedColor(int[] rr, int[] gg, int[] bb, int[] cc, int n) {
        if (n <= 0) return null;
        int total = 0;
        for (int i = 0; i < n; i++) total += cc[i];
        if (total <= 0) return null;

        float[] huePopulation = new float[HUE_BUCKETS];
        int[] hues = new int[n];
        for (int i = 0; i < n; i++) {
            int hue = hueOf(rr[i], gg[i], bb[i]);
            hues[i] = hue;
            if (perceivedChromaOf(rr[i], gg[i], bb[i]) >= CUTOFF_CHROMA) {
                huePopulation[hue] += cc[i];
            }
        }

        float[] excited = new float[HUE_BUCKETS];
        for (int hue = 0; hue < HUE_BUCKETS; hue++) {
            float proportion = huePopulation[hue] / (float) total;
            if (proportion == 0f) continue;
            for (int offset = -HUE_WINDOW_BACK; offset <= HUE_WINDOW_FORWARD; offset++) {
                excited[(hue + offset + HUE_BUCKETS) % HUE_BUCKETS] += proportion;
            }
        }

        int best = -1;
        float bestScore = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            int chroma = perceivedChromaOf(rr[i], gg[i], bb[i]);
            float proportion = excited[hues[i]];
            if (chroma < CUTOFF_CHROMA || proportion <= CUTOFF_PROPORTION) continue;
            float proportionScore = proportion * 100f * WEIGHT_PROPORTION;
            float chromaScore = (SOFT_CHROMA - Math.abs(chroma - SOFT_CHROMA)) * WEIGHT_CHROMA;
            float score = proportionScore + chromaScore;
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        if (best < 0) return null;
        return 0xFF000000 | (rr[best] << 16) | (gg[best] << 8) | bb[best];
    }

    private static int perceivedChromaOf(int r, int g, int b) {
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        return (max - min) * (255 - min) / 255;
    }

    private static int hueOf(int r, int g, int b) {
        int max = Math.max(r, Math.max(g, b));
        int delta = max - Math.min(r, Math.min(g, b));
        if (delta == 0) return 0;
        float hue;
        if (max == r) hue = 60f * ((g - b) / (float) delta);
        else if (max == g) hue = 60f * (2f + (b - r) / (float) delta);
        else hue = 60f * (4f + (r - g) / (float) delta);
        return (int) (((hue % 360f) + 360f) % 360f);
    }
}
