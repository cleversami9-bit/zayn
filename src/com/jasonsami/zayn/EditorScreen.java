package com.jasonsami.zayn;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the whole editor UI in code so the same tree can be rendered in a
 * test harness as well as on a device.
 */
public class EditorScreen {

    public interface Listener {
        void onRequestPick();

        void onRequestSave();

        void onRequestShare();

        void onParamsChanged(boolean commit);

        void onCropModeChanged(boolean cropping);

        void onBrushModeChanged(int mode);
    }

    private static final int F_EXPOSURE = 0, F_CONTRAST = 1, F_SATURATION = 2, F_WARMTH = 3,
            F_FADE = 4, F_SMOOTH = 5, F_GLOW = 6, F_SHARPEN = 7,
            F_FACE_SLIM = 8, F_EYE_SIZE = 9, F_NOSE = 10, F_CHIN = 11, F_FOREHEAD = 12,
            F_TEETH = 13, F_EYE_BRIGHT = 14, F_BLUSH = 15, F_SHADOW = 16,
            F_WAIST = 17, F_LEGS = 18, F_BG_BLUR = 19, F_BG_CUT = 20;

    private static final int SLIDER_COUNT = 21;

    private static final int TAB_FACE = 3, TAB_BODY = 4, TAB_CROP = 5;

    private static final String[] TABS = {"Presets", "Light", "Color", "Face", "Body", "Crop"};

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
    private final TextView undoBtn;
    private final TextView redoBtn;
    private final CropView cropView;
    private final View[] panels = new View[6];
    private final SliderView[] sliders = new SliderView[SLIDER_COUNT];
    private final TextView[] aspectChips = new TextView[5];
    private final TextView[] irisChips = new TextView[7];
    private final TextView[] lipChips = new TextView[6];
    private final TextView[] fillChips = new TextView[3];
    private TextView healChip;
    private TextView liquifyChip;

    private final List<Params> history = new ArrayList<Params>();
    private int historyAt;

    private Bitmap original;
    private Bitmap edited;
    private boolean comparing;
    private boolean cropping;
    private int brushMode;

    private float lastStrokeX, lastStrokeY;
    private boolean stroking;

    public EditorScreen(Context ctx, Listener listener) {
        this.ctx = ctx;
        this.listener = listener;
        history.add(params.copy());

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BG);
        root.setPadding(Theme.dpi(ctx, 18), 0, Theme.dpi(ctx, 18), Theme.dpi(ctx, 8));

        // ---- header -------------------------------------------------------
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, Theme.dpi(ctx, 14), 0, Theme.dpi(ctx, 12));

        LinearLayout brand = new LinearLayout(ctx);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView word = Ui.label(ctx, "ZAYN", Theme.TEXT, 19f, false);
        word.setTypeface(Theme.light());
        word.setLetterSpacing(0.38f);
        TextView tag = Ui.label(ctx, "RETOUCH STUDIO", Theme.ACCENT, 7.5f, true);
        tag.setTypeface(Theme.medium());
        tag.setPadding(Theme.dpi(ctx, 1), Theme.dpi(ctx, 3), 0, 0);
        brand.addView(word);
        brand.addView(tag);
        header.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        undoBtn = iconButton("\u21B6");
        undoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                undo();
            }
        });
        redoBtn = iconButton("\u21B7");
        redoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                redo();
            }
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                Theme.dpi(ctx, 32), Theme.dpi(ctx, 32));
        ilp.rightMargin = Theme.dpi(ctx, 5);
        header.addView(undoBtn, ilp);
        LinearLayout.LayoutParams ilp2 = new LinearLayout.LayoutParams(
                Theme.dpi(ctx, 32), Theme.dpi(ctx, 32));
        ilp2.rightMargin = Theme.dpi(ctx, 8);
        header.addView(redoBtn, ilp2);

        saveBtn = Ui.pill(ctx, "Save", Theme.ACCENT, Theme.ON_ACCENT);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                listener.onRequestSave();
            }
        });
        header.addView(saveBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- stage --------------------------------------------------------
        FrameLayout stage = new FrameLayout(ctx);
        photo = new PhotoView(ctx);
        stage.addView(photo, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        cropView = new CropView(ctx, photo);
        cropView.setVisibility(View.GONE);
        cropView.setOnCrop(new CropView.OnCrop() {
            public void onCrop(float l, float t, float r, float b, boolean committed) {
                params.cropL = l;
                params.cropT = t;
                params.cropR = r;
                params.cropB = b;
                if (committed) {
                    pushHistory();
                    listener.onParamsChanged(true);
                }
            }
        });
        stage.addView(cropView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        presetChip = chip("ORIGINAL");
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT);
        clp.leftMargin = Theme.dpi(ctx, 10);
        clp.topMargin = Theme.dpi(ctx, 10);
        stage.addView(presetChip, clp);

        LinearLayout overlayRow = new LinearLayout(ctx);
        overlayRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView share = chip("SHARE");
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                listener.onRequestShare();
            }
        });
        TextView change = chip("CHANGE");
        change.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                listener.onRequestPick();
            }
        });
        LinearLayout.LayoutParams rlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp2.rightMargin = Theme.dpi(ctx, 5);
        overlayRow.addView(share, rlp2);
        overlayRow.addView(change);
        FrameLayout.LayoutParams orp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.RIGHT);
        orp.rightMargin = Theme.dpi(ctx, 10);
        orp.topMargin = Theme.dpi(ctx, 10);
        stage.addView(overlayRow, orp);

        TextView hint = chip("HOLD TO COMPARE");
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.LEFT);
        hlp.leftMargin = Theme.dpi(ctx, 10);
        hlp.bottomMargin = Theme.dpi(ctx, 10);
        stage.addView(hint, hlp);

        photo.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                if (cropping) return false;
                if (original == null) {
                    if (e.getActionMasked() == MotionEvent.ACTION_UP) listener.onRequestPick();
                    return true;
                }
                if (brushMode != 0) return brush(e);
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
        stageLp.bottomMargin = Theme.dpi(ctx, 10);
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

        // ---- panels -------------------------------------------------------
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
        sliders[F_FACE_SLIM] = slider("Face slim", false, F_FACE_SLIM);
        sliders[F_EYE_SIZE] = slider("Eyes bigger", false, F_EYE_SIZE);
        sliders[F_NOSE] = slider("Nose width", true, F_NOSE);
        sliders[F_CHIN] = slider("Chin", true, F_CHIN);
        sliders[F_FOREHEAD] = slider("Forehead", true, F_FOREHEAD);
        sliders[F_TEETH] = slider("Teeth white", false, F_TEETH);
        sliders[F_EYE_BRIGHT] = slider("Eye bright", false, F_EYE_BRIGHT);
        sliders[F_BLUSH] = slider("Blush", false, F_BLUSH);
        sliders[F_SHADOW] = slider("Eye shadow", false, F_SHADOW);
        sliders[F_WAIST] = slider("Waist", false, F_WAIST);
        sliders[F_LEGS] = slider("Legs longer", false, F_LEGS);
        sliders[F_BG_BLUR] = slider("Portrait blur", false, F_BG_BLUR);
        sliders[F_BG_CUT] = slider("Cut out background", false, F_BG_CUT);

        panels[0] = wrap(strip);
        panels[1] = column(sliders[F_EXPOSURE], sliders[F_CONTRAST], sliders[F_FADE]);
        panels[2] = column(sliders[F_SATURATION], sliders[F_WARMTH]);
        panels[TAB_FACE] = facePanel();
        panels[TAB_BODY] = bodyPanel();
        panels[TAB_CROP] = cropPanel();
        for (View p : panels) {
            p.setVisibility(View.GONE);
            panel.addView(p, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        panels[0].setVisibility(View.VISIBLE);
        root.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Theme.dpi(ctx, 138)));

        status = Ui.label(ctx, "Choose a photo to start", Theme.TEXT_FAINT, 9.5f, true);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Theme.dpi(ctx, 6);
        root.addView(status, slp);

        refreshHistoryButtons();
    }

    public View getView() {
        return root;
    }

    // ---- builders --------------------------------------------------------

    private TextView iconButton(String glyph) {
        TextView t = new TextView(ctx);
        t.setText(glyph);
        t.setTextColor(Theme.TEXT);
        t.setTextSize(15f);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setBackground(Ui.roundStroke(0x00000000, Theme.dp(ctx, 999), Theme.HAIR,
                Math.max(1, Theme.dpi(ctx, 1))));
        return t;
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

    private TextView optionChip(String text) {
        TextView t = new TextView(ctx);
        t.setText(text);
        t.setTextColor(Theme.TEXT_DIM);
        t.setTextSize(9f);
        t.setLetterSpacing(0.10f);
        t.setTypeface(Theme.medium());
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Theme.dpi(ctx, 7), Theme.dpi(ctx, 6), Theme.dpi(ctx, 7), Theme.dpi(ctx, 6));
        t.setBackground(Ui.roundStroke(0x00000000, Theme.dp(ctx, 999), Theme.HAIR,
                Math.max(1, Theme.dpi(ctx, 1))));
        return t;
    }

    private void select(TextView t, boolean on) {
        t.setTextColor(on ? Theme.ACCENT : Theme.TEXT_DIM);
        t.setBackground(Ui.roundStroke(0x00000000, Theme.dp(ctx, 999),
                on ? Theme.ACCENT : Theme.HAIR, Math.max(1, Theme.dpi(ctx, 1))));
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
                    ViewGroup.LayoutParams.MATCH_PARENT, Theme.dpi(ctx, 44)));
        }
        return l;
    }

    private ScrollView scroll(LinearLayout content) {
        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        sv.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    private LinearLayout rows() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout hrow() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private View swatchRow(String label, String[] names, final int[] target, final TextView[] store) {
        LinearLayout row = hrow();
        TextView lab = Ui.label(ctx, label, Theme.TEXT_DIM, 8.5f, true);
        lab.setTypeface(Theme.medium());
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                Theme.dpi(ctx, 34), ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(lab, llp);
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            final TextView t = optionChip(names[i]);
            t.setTextSize(8f);
                t.setPadding(Theme.dpi(ctx, 6), Theme.dpi(ctx, 5), Theme.dpi(ctx, 6), Theme.dpi(ctx, 5));
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    setSwatch(target, store, idx);
                    if (target == ParamsTarget.IRIS) {
                        params.eyeColour = idx - 1;
                        params.eyeColourAmt = idx == 0 ? 0f : 1f;
                    } else if (target == ParamsTarget.LIPS) {
                        params.lipColour = Math.max(0, idx - 1);
                        params.lips = idx == 0 ? 0f : Math.max(params.lips, 0.75f);
                        syncSliders();
                    }
                    pushHistory();
                    listener.onParamsChanged(true);
                }
            });
            store[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Theme.dpi(ctx, 4);
            row.addView(t, lp);
        }
        setSwatch(target, store, target == ParamsTarget.IRIS ? params.eyeColour + 1
                : (params.lips > 0.01f ? params.lipColour + 1 : 0));
        HorizontalScrollView sc = new HorizontalScrollView(ctx);
        sc.setHorizontalScrollBarEnabled(false);
        sc.addView(row);
        return sc;
    }

    private void setSwatch(int[] target, TextView[] store, int selected) {
        for (int i = 0; i < store.length; i++) {
            if (store[i] != null) select(store[i], i == selected);
        }
    }

    private static final class ParamsTarget {
        static final int[] IRIS = {1};
        static final int[] LIPS = {2};
    }

    private View facePanel() {
        LinearLayout col = rows();
        col.setPadding(0, 0, 0, Theme.dpi(ctx, 10));
        String[] irisNames = new String[FaceFx.EYE_COLOURS.length + 1];
        irisNames[0] = "OFF";
        System.arraycopy(FaceFx.EYE_COLOURS, 0, irisNames, 1, FaceFx.EYE_COLOURS.length);
        String[] lipNames = new String[FaceFx.LIP_COLOURS.length + 1];
        lipNames[0] = "OFF";
        System.arraycopy(FaceFx.LIP_COLOURS, 0, lipNames, 1, FaceFx.LIP_COLOURS.length);

        col.addView(swatchRow("IRIS", irisNames, ParamsTarget.IRIS, irisChips));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.bottomMargin = Theme.dpi(ctx, 4);
        col.addView(swatchRow("LIPS", lipNames, ParamsTarget.LIPS, lipChips), gap);

        SliderView[] list = {sliders[F_FACE_SLIM], sliders[F_EYE_SIZE], sliders[F_NOSE],
                sliders[F_CHIN], sliders[F_FOREHEAD], sliders[F_SMOOTH], sliders[F_TEETH],
                sliders[F_EYE_BRIGHT], sliders[F_BLUSH], sliders[F_SHADOW]};
        for (SliderView s : list) {
            col.addView(s, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Theme.dpi(ctx, 44)));
        }
        return scroll(col);
    }

    private View bodyPanel() {
        LinearLayout col = rows();
        col.setPadding(0, 0, 0, Theme.dpi(ctx, 10));

        LinearLayout tools = hrow();
        healChip = optionChip("Heal brush");
        healChip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setBrushMode(brushMode == 1 ? 0 : 1);
            }
        });
        liquifyChip = optionChip("Liquify");
        liquifyChip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setBrushMode(brushMode == 2 ? 0 : 2);
            }
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tl.rightMargin = Theme.dpi(ctx, 5);
        tools.addView(healChip, tl);
        tools.addView(liquifyChip, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(tools);

        LinearLayout fills = hrow();
        String[] fillNames = {"White", "Black", "Grey"};
        for (int i = 0; i < fillNames.length; i++) {
            final int idx = i;
            final TextView t = optionChip(fillNames[i]);
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    params.bgFill = idx;
                    for (int j = 0; j < fillChips.length; j++) select(fillChips[j], j == idx);
                    listener.onParamsChanged(true);
                }
            });
            fillChips[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Theme.dpi(ctx, 5);
            lp.topMargin = Theme.dpi(ctx, 5);
            fills.addView(t, lp);
            select(t, i == params.bgFill);
        }
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.bottomMargin = Theme.dpi(ctx, 6);
        col.addView(fills, flp);

        SliderView[] list = {sliders[F_WAIST], sliders[F_LEGS], sliders[F_BG_BLUR], sliders[F_BG_CUT]};
        for (SliderView s : list) {
            col.addView(s, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Theme.dpi(ctx, 44)));
        }
        return scroll(col);
    }

    private View cropPanel() {
        LinearLayout col = rows();
        col.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout row1 = hrow();
        String[] labels = {"Free", "1:1", "4:5", "16:9", "9:16"};
        final float[] ratios = {0f, 1f, 0.8f, 16f / 9f, 9f / 16f};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            final TextView c = optionChip(labels[i]);
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    selectAspect(idx, ratios[idx]);
                }
            });
            aspectChips[i] = c;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < labels.length - 1) lp.rightMargin = Theme.dpi(ctx, 5);
            row1.addView(c, lp);
        }

        LinearLayout row2 = hrow();
        TextView rot = optionChip("Rotate 90");
        rot.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                rotate();
            }
        });
        TextView flip = optionChip("Flip");
        flip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                flipImage();
            }
        });
        TextView clear = optionChip("Reset frame");
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                resetCrop();
            }
        });
        LinearLayout.LayoutParams r2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        r2.rightMargin = Theme.dpi(ctx, 5);
        row2.addView(rot, r2);
        LinearLayout.LayoutParams r3 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        r3.rightMargin = Theme.dpi(ctx, 5);
        row2.addView(flip, r3);
        row2.addView(clear, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams top = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        top.bottomMargin = Theme.dpi(ctx, 8);
        col.addView(row1, top);
        col.addView(row2, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        selectAspect(0, 0f);
        return wrap(col);
    }

    // ---- crop actions ----------------------------------------------------

    private void selectAspect(int index, float ratio) {
        for (int i = 0; i < aspectChips.length; i++) {
            if (aspectChips[i] == null) continue;
            select(aspectChips[i], i == index);
        }
        cropView.setAspect(ratio);
        if (ratio <= 0f) return;
        Bitmap b = photo.getBitmap();
        if (b == null) return;
        float k = ratio * b.getHeight() / b.getWidth();
        float w = 1f, h = 1f;
        if (k >= 1f) h = 1f / k; else w = k;
        params.cropL = (1f - w) / 2f;
        params.cropT = (1f - h) / 2f;
        params.cropR = params.cropL + w;
        params.cropB = params.cropT + h;
        cropView.setCrop(params.cropL, params.cropT, params.cropR, params.cropB);
        pushHistory();
        listener.onParamsChanged(true);
    }

    private void rotate() {
        int next = (params.rotation + 90) % 360;
        params.resetGeometry();
        params.rotation = next;
        cropView.setCrop(0f, 0f, 1f, 1f);
        selectAspect(0, 0f);
        pushHistory();
        listener.onParamsChanged(true);
    }

    private void flipImage() {
        params.flip = !params.flip;
        pushHistory();
        listener.onParamsChanged(true);
    }

    private void resetCrop() {
        params.resetGeometry();
        cropView.setCrop(0f, 0f, 1f, 1f);
        cropView.setAspect(0f);
        selectAspect(0, 0f);
        pushHistory();
        listener.onParamsChanged(true);
    }

    // ---- brushes ---------------------------------------------------------

    public void setBrushMode(int mode) {
        brushMode = mode;
        if (healChip != null) select(healChip, mode == 1);
        if (liquifyChip != null) select(liquifyChip, mode == 2);
        setStatus(mode == 1 ? "Drag on a spot to heal it"
                : mode == 2 ? "Drag on the photo to push it" : "Ready");
        listener.onBrushModeChanged(mode);
    }

    public int getBrushMode() {
        return brushMode;
    }

    private boolean brush(MotionEvent e) {
        if (!photo.getImageRect(rect)) return true;
        float nx = (e.getX() - rect.left) / rect.width();
        float ny = (e.getY() - rect.top) / rect.height();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                stroking = true;
                lastStrokeX = nx;
                lastStrokeY = ny;
                addStroke(nx, ny, 0f, 0f);
                listener.onParamsChanged(false);
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (!stroking) return true;
                float dx = nx - lastStrokeX, dy = ny - lastStrokeY;
                if (Math.abs(dx) * photo.getWidth() + Math.abs(dy) * photo.getHeight()
                        < Theme.dp(ctx, 6)) return true;
                addStroke(nx, ny, dx, dy);
                lastStrokeX = nx;
                lastStrokeY = ny;
                listener.onParamsChanged(false);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                stroking = false;
                pushHistory();
                listener.onParamsChanged(true);
                return true;
            default:
                return true;
        }
    }

    private void addStroke(float nx, float ny, float dx, float dy) {
        if (brushMode == 1) {
            params.blemish = 1f;
            params.strokes.add(new float[]{0f, nx, ny, 0.035f, 0f, 0f});
        } else if (brushMode == 2) {
            params.strokes.add(new float[]{1f, nx, ny, 0.07f, dx, dy});
        }
    }

    private final android.graphics.RectF rect = new android.graphics.RectF();

    // ---- sliders ---------------------------------------------------------

    private SliderView slider(String label, boolean bipolar, final int field) {
        SliderView s = new SliderView(ctx, label, bipolar ? -100f : 0f, 100f, bipolar);
        s.setOnChange(new SliderView.OnChange() {
            public void onChange(SliderView v, float value, boolean committed) {
                applyField(field, value / 100f);
                if (field <= F_FADE) {
                    params.preset = -1;
                    strip.setSelected(-1);
                    presetChip.setText("CUSTOM");
                }
                if (committed) pushHistory();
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
            case F_FACE_SLIM: params.faceSlim = v; break;
            case F_EYE_SIZE: params.eyeSize = v; break;
            case F_NOSE: params.noseWidth = v; break;
            case F_CHIN: params.chin = v; break;
            case F_FOREHEAD: params.forehead = v; break;
            case F_TEETH: params.teeth = v; break;
            case F_EYE_BRIGHT: params.eyeBright = v; break;
            case F_BLUSH: params.blush = v; break;
            case F_SHADOW: params.eyeShadow = v; break;
            case F_WAIST: params.waist = v; break;
            case F_LEGS: params.legs = v; break;
            case F_BG_BLUR: params.bgBlur = v; break;
            case F_BG_CUT: params.bgCut = v; break;
            default: break;
        }
    }

    // ---- presets / reset / history ---------------------------------------

    public void applyPreset(int index) {
        params.preset = index;
        Preset.ALL[index].applyTo(params);
        syncSliders();
        strip.setSelected(index);
        presetChip.setText(Preset.ALL[index].name.toUpperCase());
        pushHistory();
        listener.onParamsChanged(true);
    }

    public void resetAll() {
        params.reset();
        syncSliders();
        strip.setSelected(0);
        presetChip.setText("ORIGINAL");
        cropView.setCrop(0f, 0f, 1f, 1f);
        selectAspect(0, 0f);
        pushHistory();
        listener.onParamsChanged(true);
    }

    private void pushHistory() {
        if (params.sameAs(history.get(historyAt))) return;
        while (history.size() > historyAt + 1) history.remove(history.size() - 1);
        history.add(params.copy());
        historyAt = history.size() - 1;
        refreshHistoryButtons();
    }

    public void undo() {
        if (historyAt <= 0) return;
        historyAt--;
        params.copyFrom(history.get(historyAt));
        syncUiFromParams();
        refreshHistoryButtons();
        listener.onParamsChanged(true);
    }

    public void redo() {
        if (historyAt >= history.size() - 1) return;
        historyAt++;
        params.copyFrom(history.get(historyAt));
        syncUiFromParams();
        refreshHistoryButtons();
        listener.onParamsChanged(true);
    }

    public boolean canUndo() { return historyAt > 0; }

    public boolean canRedo() { return historyAt < history.size() - 1; }

    private void refreshHistoryButtons() {
        undoBtn.setAlpha(canUndo() ? 1f : 0.3f);
        redoBtn.setAlpha(canRedo() ? 1f : 0.3f);
    }

    private void syncUiFromParams() {
        syncSliders();
        strip.setSelected(params.preset);
        presetChip.setText(params.preset >= 0 && params.preset < Preset.ALL.length
                ? Preset.ALL[params.preset].name.toUpperCase() : "CUSTOM");
        cropView.setCrop(params.cropL, params.cropT, params.cropR, params.cropB);
        if (irisChips[0] != null) setSwatch(ParamsTarget.IRIS, irisChips, params.eyeColour + 1);
        if (lipChips[0] != null) setSwatch(ParamsTarget.LIPS, lipChips,
                params.lips > 0.01f ? params.lipColour + 1 : 0);
    }

    public void showPanel(int index) {
        for (int i = 0; i < panels.length; i++) {
            panels[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        tabs.setSelected(index);
        boolean wantCrop = index == TAB_CROP;
        if (wantCrop != cropping) {
            cropping = wantCrop;
            cropView.setVisibility(wantCrop ? View.VISIBLE : View.GONE);
            if (wantCrop) cropView.setCrop(params.cropL, params.cropT, params.cropR, params.cropB);
            listener.onCropModeChanged(wantCrop);
        }
        if (wantCrop && brushMode != 0) setBrushMode(0);
    }

    private void syncSliders() {
        sliders[F_EXPOSURE].setValue(params.exposure * 100f);
        sliders[F_CONTRAST].setValue(params.contrast * 100f);
        sliders[F_FADE].setValue(params.fade * 100f);
        sliders[F_SATURATION].setValue(params.saturation * 100f);
        sliders[F_WARMTH].setValue(params.warmth * 100f);
        sliders[F_SMOOTH].setValue(params.smooth * 100f);
        sliders[F_FACE_SLIM].setValue(params.faceSlim * 100f);
        sliders[F_EYE_SIZE].setValue(params.eyeSize * 100f);
        sliders[F_NOSE].setValue(params.noseWidth * 100f);
        sliders[F_CHIN].setValue(params.chin * 100f);
        sliders[F_FOREHEAD].setValue(params.forehead * 100f);
        sliders[F_TEETH].setValue(params.teeth * 100f);
        sliders[F_EYE_BRIGHT].setValue(params.eyeBright * 100f);
        sliders[F_BLUSH].setValue(params.blush * 100f);
        sliders[F_SHADOW].setValue(params.eyeShadow * 100f);
        sliders[F_WAIST].setValue(params.waist * 100f);
        sliders[F_LEGS].setValue(params.legs * 100f);
        sliders[F_BG_BLUR].setValue(params.bgBlur * 100f);
        sliders[F_BG_CUT].setValue(params.bgCut * 100f);
    }

    // ---- external ---------------------------------------------------------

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

    public CropView cropView() {
        return cropView;
    }

    public boolean isCropping() {
        return cropping;
    }

    public static final int FIELD_EXPOSURE = F_EXPOSURE;
    public static final int FIELD_CONTRAST = F_CONTRAST;
    public static final int FIELD_SATURATION = F_SATURATION;
    public static final int FIELD_WARMTH = F_WARMTH;
    public static final int FIELD_FADE = F_FADE;
    public static final int FIELD_SMOOTH = F_SMOOTH;
    public static final int FIELD_GLOW = F_GLOW;
    public static final int FIELD_SHARPEN = F_SHARPEN;
    public static final int FIELD_FACE_SLIM = F_FACE_SLIM;
    public static final int FIELD_EYE_SIZE = F_EYE_SIZE;
    public static final int FIELD_NOSE = F_NOSE;
    public static final int FIELD_CHIN = F_CHIN;
    public static final int FIELD_FOREHEAD = F_FOREHEAD;
    public static final int FIELD_TEETH = F_TEETH;
    public static final int FIELD_EYE_BRIGHT = F_EYE_BRIGHT;
    public static final int FIELD_BLUSH = F_BLUSH;
    public static final int FIELD_SHADOW = F_SHADOW;
    public static final int FIELD_WAIST = F_WAIST;
    public static final int FIELD_LEGS = F_LEGS;
    public static final int FIELD_BG_BLUR = F_BG_BLUR;
    public static final int FIELD_BG_CUT = F_BG_CUT;
    public static final int TAB_FACE_INDEX = TAB_FACE;
    public static final int TAB_BODY_INDEX = TAB_BODY;
    public static final int TAB_CROP_INDEX = TAB_CROP;
}
