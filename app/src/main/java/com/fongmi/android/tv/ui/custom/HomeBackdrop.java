package com.fongmi.android.tv.ui.custom;

import android.graphics.Color;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Port of CatTV's HomeBackdrop: a per-poster "seed" colour (taken from the poster
 * artwork) is clamped to a very low saturation and used as the page surface colour.
 */
public final class HomeBackdrop {

    private static final float MAX_SATURATION = 0.14f;
    private static final float LIGHT_VALUE = 0.96f;
    private static final float DARK_VALUE = 0.24f;
    private static final int CAPACITY = 32;

    private static final LinkedHashMap<String, Integer> seeds = new LinkedHashMap<String, Integer>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
            return size() > CAPACITY;
        }
    };

    private HomeBackdrop() {
    }

    public static synchronized boolean has(String pic) {
        return pic != null && !pic.isEmpty() && seeds.containsKey(pic);
    }

    public static synchronized Integer seedOf(String pic) {
        return pic == null || pic.isEmpty() ? null : seeds.get(pic);
    }

    public static synchronized void put(String pic, Integer seed) {
        if (pic == null || pic.isEmpty()) return;
        seeds.put(pic, seed);
    }

    public static int surfaceOf(int seedArgb, boolean isDark) {
        float[] hsv = new float[3];
        Color.colorToHSV(seedArgb, hsv);
        hsv[1] = Math.min(hsv[1], MAX_SATURATION);
        hsv[2] = isDark ? DARK_VALUE : LIGHT_VALUE;
        return Color.HSVToColor(hsv);
    }

    public static int surfaceOf(int seedArgb) {
        return surfaceOf(seedArgb, true);
    }
}
