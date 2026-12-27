package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Presets / Light / Color / Retouch. Gold tick under the active one. */
public class TabRow extends View {

    public interface OnTab {
        void onTab(int index);
    }

    private final String[] items;
    private int selected;
    private OnTab onTab;
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();

    public TabRow(Context c, String[] items) {
        super(c);
        this.items = items;
        textPaint.setTextSize(Theme.dp(c, 10.5f));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setLetterSpacing(0.14f);
        textPaint.setTypeface(Theme.medium());
        barPaint.setColor(Theme.ACCENT);
    }

    public void setOnTab(OnTab t) { onTab = t; }

    public void setSelected(int i) {
        selected = i;
        invalidate();
    }

    public int getSelected() { return selected; }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), Theme.dpi(getContext(), 42));
    }

    @Override
    protected void onDraw(Canvas c) {
        float cell = getWidth() / (float) items.length;
        float baseline = getHeight() / 2f + Theme.dp(getContext(), 4);
        for (int i = 0; i < items.length; i++) {
            textPaint.setColor(i == selected ? Theme.TEXT : Theme.TEXT_DIM);
            c.drawText(items[i].toUpperCase(), cell * i + cell / 2f, baseline, textPaint);
            if (i == selected) {
                float cx = cell * i + cell / 2f;
                bar.set(cx - Theme.dp(getContext(), 9), getHeight() - Theme.dp(getContext(), 7),
                        cx + Theme.dp(getContext(), 9), getHeight() - Theme.dp(getContext(), 5));
                c.drawRoundRect(bar, Theme.dp(getContext(), 1), Theme.dp(getContext(), 1), barPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            int idx = (int) (e.getX() / (getWidth() / (float) items.length));
            idx = Math.max(0, Math.min(items.length - 1, idx));
            if (idx != selected) {
                selected = idx;
                invalidate();
                if (onTab != null) onTab.onTab(idx);
            }
            return true;
        }
        return true;
    }
}
