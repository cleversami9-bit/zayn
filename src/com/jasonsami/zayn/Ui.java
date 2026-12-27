package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

public final class Ui {
    private Ui() {}

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable roundStroke(int color, float radiusPx, int strokeColor, int strokePx) {
        GradientDrawable d = round(color, radiusPx);
        d.setStroke(strokePx, strokeColor);
        return d;
    }

    public static TextView pill(Context c, String text, int bg, int fg) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(fg);
        t.setTextSize(10.5f);
        t.setLetterSpacing(0.16f);
        t.setTypeface(Theme.medium());
        t.setGravity(Gravity.CENTER);
        t.setAllCaps(true);
        t.setIncludeFontPadding(false);
        t.setPadding(Theme.dpi(c, 18), Theme.dpi(c, 10), Theme.dpi(c, 18), Theme.dpi(c, 10));
        t.setBackground(round(bg, Theme.dp(c, 999)));
        return t;
    }

    public static TextView outlinePill(Context c, String text, int fg) {
        TextView t = pill(c, text, 0x00000000, fg);
        t.setBackground(roundStroke(0x00000000, Theme.dp(c, 999), Theme.HAIR, Math.max(1, Theme.dpi(c, 1))));
        return t;
    }

    public static TextView label(Context c, String text, int color, float sp, boolean spaced) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(sp);
        if (spaced) t.setLetterSpacing(0.16f);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static View spacer(Context c, int dpW) {
        View v = new View(c);
        v.setLayoutParams(new android.widget.LinearLayout.LayoutParams(Theme.dpi(c, dpW), 1));
        return v;
    }
}
