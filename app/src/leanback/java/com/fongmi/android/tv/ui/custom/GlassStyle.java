package com.fongmi.android.tv.ui.custom;

final class GlassStyle {
    enum Mode { TRANSLUCENT, FROSTED, LIQUID }
    static boolean refracting(Mode mode) { return mode == Mode.LIQUID; }
}