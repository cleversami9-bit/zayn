package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Typeface;

public final class Theme {
    public static final int BG = 0xFF0B0B0F;
    public static final int SURFACE = 0xFF14141B;
    public static final int SURFACE_HI = 0xFF1C1C25;
    public static final int TEXT = 0xFFF2EFE9;
    public static final int TEXT_DIM = 0xFF8A8794;
    public static final int TEXT_FAINT = 0xFF5C5A66;
    public static final int ACCENT = 0xFFE3B04B;
    public static final int ON_ACCENT = 0xFF16110A;
    public static final int HAIR = 0x1FFFFFFF;
    public static final int TRACK = 0x26FFFFFF;

    private Theme() {}

    public static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    public static int dpi(Context c, float v) {
        return Math.round(dp(c, v));
    }

    public static Typeface light() { return Typeface.create("sans-serif-light", Typeface.NORMAL); }
    public static Typeface regular() { return Typeface.create("sans-serif", Typeface.NORMAL); }
    public static Typeface medium() { return Typeface.create("sans-serif-medium", Typeface.NORMAL); }
}
