package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Builds the whole editor UI in code so the same tree can be rendered in a
 * test harness as well as on a device.
 */
public class EditorScreen {

    public interface Listener {
        void onRequestPick();

        void onRequestSave();

        void onParamsChanged(boolean commit);
    }

    private static final int F_EXPOSURE = 0, F_CONTRAST = 1, F_SATURATION = 2, F_WARMTH = 3,
            F_FADE = 4, F_SMOOTH = 5, F_GLOW = 6, F_SHARPEN = 7;

    private static final String[] TABS = {"Presets", "Light", "Color", "Retouch"};

    public final Params params = new Params();
    private final Context ctx;
    private final Listener listener;
    public final LinearLayout root;

    private final PhotoView photo;
    private final PresetStrip strip;
    private final TabRow tabs;
    private final FrameLayout panel;
    private final TextView status;
    private final TextView presetChip;
    private final TextView saveBtn;
    private final View[] panels = new View[4];
    private final SliderView[] sliders = new SliderView[8];

    private Bitmap original;
    private Bitmap edited;
    private boolean comparing;

    public EditorScreen(Context ctx, Listener listener) {
        this.ctx = ctx;
        this.listener = listener;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BG);
        root.setPadding(Theme.dpi(ctx, 20), 0, Theme.dpi(ctx, 20), Theme.dpi(ctx, 10));

        // ---- header -------------------------------------------------------
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, Theme.dpi(ctx, 16), 0, Theme.dpi(ctx, 14));

        LinearLayout brand = new LinearLayout(ctx);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView word = Ui.label(ctx, "ZAYN", Theme.TEXT, 20f, false);
        word.setTypeface(Theme.light());
        word.setLetterSpacing(0.38f);
        TextView tag = Ui.label(ctx, "RETOUCH STUDIO", Theme.ACCENT, 8f, true);
        tag.setTypeface(Theme.medium());
        tag.setPadding(Theme.dpi(ctx, 1), Theme.dpi(ctx, 3), 0, 0);
        brand.addView(word);
        brand.addView(tag);
        header.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView reset = Ui.outlinePill(ctx, "Reset", Theme.TEXT_DIM);
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                resetAll();
            }
        });
        saveBtn = Ui.pill(ctx, "Save", Theme.ACCENT, Theme.ON_ACCENT);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                listener.onRequestSave();
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.rightMargin = Theme.dpi(ctx, 8);
        header.addView(reset, rlp);
        header.addView(saveBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- stage --------------------------------------------------------
        FrameLayout stage = new FrameLayout(ctx);
        photo = new PhotoView(ctx);
        stage.addView(photo, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        presetChip = chip("ORIGINAL");
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT);
        clp.leftMargin = Theme.dpi(ctx, 12);
        clp.topMargin = Theme.dpi(ctx, 12);
        stage.addView(presetChip, clp);

        TextView change = chip("CHANGE");
        change.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                listener.onRequestPick();
            }
        });
        FrameLayout.LayoutParams chp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.RIGHT);
        chp.rightMargin = Theme.dpi(ctx, 12);
        chp.topMargin = Theme.dpi(ctx, 12);
        stage.addView(change, chp);

        TextView hint = chip("HOLD TO COMPARE");
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.LEFT);
        hlp.leftMargin = Theme.dpi(ctx, 12);
        hlp.bottomMargin = Theme.dpi(ctx, 12);
        stage.addView(hint, hlp);

        photo.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                if (original == null) {
                    if (e.getActionMasked() == MotionEvent.ACTION_UP) listener.onRequestPick();
                    return true;
                }
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        comparing = true;
                        photo.setBitmap(original);
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        comparing = false;
                        if (edited != null) photo.setBitmap(edited);
                        break;
                    default:
                        break;
                }
                return true;
            }
        });

        LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        stageLp.bottomMargin = Theme.dpi(ctx, 14);
        root.addView(stage, stageLp);

        // ---- tabs ---------------------------------------------------------
        tabs = new TabRow(ctx, TABS);
        tabs.setOnTab(new TabRow.OnTab() {
            public void onTab(int index) {
                showPanel(index);
            }
        });
        root.addView(tabs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- panel --------------------------------------------------------
        panel = new FrameLayout(ctx);

        strip = new PresetStrip(ctx);
        String[] names = new String[Preset.ALL.length];
        for (int i = 0; i < Preset.ALL.length; i++) names[i] = Preset.ALL[i].name;
        strip.setNames(names);
        strip.setSelected(0);
        strip.setOnPick(new PresetStrip.OnPick() {
            public void onPick(int index) {
                applyPreset(index);
            }
        });

        sliders[F_EXPOSURE] = slider("Exposure", true, F_EXPOSURE);
        sliders[F_CONTRAST] = slider("Contrast", true, F_CONTRAST);
        sliders[F_FADE] = slider("Fade", false, F_FADE);
        sliders[F_SATURATION] = slider("Saturation", true, F_SATURATION);
        sliders[F_WARMTH] = slider("Warmth", true, F_WARMTH);
        sliders[F_SMOOTH] = slider("Smooth skin", false, F_SMOOTH);
        sliders[F_GLOW] = slider("Glow", false, F_GLOW);
        sliders[F_SHARPEN] = slider("Sharpen", false, F_SHARPEN);

        panels[0] = wrap(strip);
        panels[1] = column(sliders[F_EXPOSURE], sliders[F_CONTRAST], sliders[F_FADE]);
        panels[2] = column(sliders[F_SATURATION], sliders[F_WARMTH]);
        panels[3] = column(sliders[F_SMOOTH], sliders[F_GLOW], sliders[F_SHARPEN]);
        for (View p : panels) {
            p.setVisibility(View.GONE);
            panel.addView(p, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        panels[0].setVisibility(View.VISIBLE);
        root.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Theme.dpi(ctx, 164)));

        // ---- footer -------------------------------------------------------
        status = Ui.label(ctx, "Choose a photo to start", Theme.TEXT_FAINT, 10f, true);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Theme.dpi(ctx, 10);
        root.addView(status, slp);
    }

    public View getView() {
        return root;
    }

    private TextView chip(String text) {
        TextView t = new TextView(ctx);
        t.setText(text);
        t.setTextColor(Theme.TEXT);
        t.setTextSize(8.5f);
        t.setLetterSpacing(0.16f);
        t.setTypeface(Theme.medium());
        t.setIncludeFontPadding(false);
        t.setPadding(Theme.dpi(ctx, 9), Theme.dpi(ctx, 5), Theme.dpi(ctx, 9), Theme.dpi(ctx, 5));
        t.setBackground(Ui.round(0xB312121A, Theme.dp(ctx, 999)));
        return t;
    }

    private View wrap(View v) {
        FrameLayout f = new FrameLayout(ctx);
        f.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL));
        return f;
    }

    private View column(SliderView... s) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        for (SliderView v : s) {
            l.addView(v, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Theme.dpi(ctx, 48)));
        }
        return l;
    }

    private SliderView slider(String label, boolean bipolar, final int field) {
        SliderView s = new SliderView(ctx, label, bipolar ? -100f : 0f, 100f, bipolar);
        s.setOnChange(new SliderView.OnChange() {
            public void onChange(SliderView v, float value, boolean committed) {
                applyField(field, value / 100f);
                params.preset = -1;
                strip.setSelected(-1);
                presetChip.setText("CUSTOM");
                listener.onParamsChanged(committed);
            }
        });
        return s;
    }

    private void applyField(int field, float v) {
        switch (field) {
            case F_EXPOSURE: params.exposure = v; break;
            case F_CONTRAST: params.contrast = v; break;
            case F_SATURATION: params.saturation = v; break;
            case F_WARMTH: params.warmth = v; break;
            case F_FADE: params.fade = v; break;
            case F_SMOOTH: params.smooth = v; break;
            case F_GLOW: params.glow = v; break;
            case F_SHARPEN: params.sharpen = v; break;
            default: break;
        }
    }

    public void applyPreset(int index) {
        params.preset = index;
        Preset.ALL[index].applyTo(params);
        syncSliders();
        strip.setSelected(index);
        presetChip.setText(Preset.ALL[index].name.toUpperCase());
        listener.onParamsChanged(true);
    }

    public void resetAll() {
        params.reset();
        syncSliders();
        strip.setSelected(0);
        presetChip.setText("ORIGINAL");
        listener.onParamsChanged(true);
    }

    public void showPanel(int index) {
        for (int i = 0; i < panels.length; i++) {
            panels[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        tabs.setSelected(index);
    }

    private void syncSliders() {
        sliders[F_EXPOSURE].setValue(params.exposure * 100f);
        sliders[F_CONTRAST].setValue(params.contrast * 100f);
        sliders[F_FADE].setValue(params.fade * 100f);
        sliders[F_SATURATION].setValue(params.saturation * 100f);
        sliders[F_WARMTH].setValue(params.warmth * 100f);
        sliders[F_SMOOTH].setValue(params.smooth * 100f);
        sliders[F_GLOW].setValue(params.glow * 100f);
        sliders[F_SHARPEN].setValue(params.sharpen * 100f);
    }

    public void setOriginal(Bitmap b) {
        original = b;
    }

    public void setPreview(Bitmap b) {
        edited = b;
        if (!comparing) photo.setBitmap(b);
    }

    public void setThumbs(Bitmap[] thumbs) {
        strip.setThumbs(thumbs);
    }

    public void setStatus(String text) {
        status.setText(text);
    }

    public void setBusy(boolean busy) {
        saveBtn.setAlpha(busy ? 0.45f : 1f);
        saveBtn.setEnabled(!busy);
    }

    public SliderView sliderFor(int field) {
        return sliders[field];
    }

    public static final int FIELD_EXPOSURE = F_EXPOSURE;
    public static final int FIELD_CONTRAST = F_CONTRAST;
    public static final int FIELD_SATURATION = F_SATURATION;
    public static final int FIELD_WARMTH = F_WARMTH;
    public static final int FIELD_FADE = F_FADE;
    public static final int FIELD_SMOOTH = F_SMOOTH;
    public static final int FIELD_GLOW = F_GLOW;
    public static final int FIELD_SHARPEN = F_SHARPEN;
}
