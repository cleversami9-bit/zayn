package com.jasonsami.zayn;

/** Every edit the app can apply, as normalised values. */
public final class Params {
    public float exposure;   // -1 .. 1
    public float contrast;   // -1 .. 1
    public float saturation; // -1 .. 1
    public float warmth;     // -1 .. 1
    public float fade;       //  0 .. 1
    public float smooth;     //  0 .. 1
    public float glow;       //  0 .. 1
    public float sharpen;    //  0 .. 1
    public int preset;       // index into Preset.ALL

    public Params copy() {
        Params p = new Params();
        p.copyFrom(this);
        return p;
    }

    public void copyFrom(Params o) {
        exposure = o.exposure;
        contrast = o.contrast;
        saturation = o.saturation;
        warmth = o.warmth;
        fade = o.fade;
        smooth = o.smooth;
        glow = o.glow;
        sharpen = o.sharpen;
        preset = o.preset;
    }

    public boolean needsRetouch() {
        return smooth > 0.002f || glow > 0.002f || sharpen > 0.002f;
    }

    public void reset() {
        exposure = contrast = saturation = warmth = 0f;
        fade = smooth = glow = sharpen = 0f;
        preset = 0;
    }

    public boolean isNeutral() {
        return Math.abs(exposure) < 0.002f && Math.abs(contrast) < 0.002f
                && Math.abs(saturation) < 0.002f && Math.abs(warmth) < 0.002f
                && fade < 0.002f && !needsRetouch();
    }
}
