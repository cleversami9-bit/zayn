package com.jasonsami.zayn;

/** Every edit the app can apply, as normalised values. */
public final class Params {
    public float exposure;
    public float contrast;
    public float saturation;
    public float warmth;
    public float fade;
    public float smooth;
    public float glow;
    public float sharpen;
    public int preset;

    // face and body shaping
    public float faceSlim, eyeSize, noseWidth, chin, forehead;
    public float waist, legs;
    // skin and makeup
    public float teeth, eyeBright, lips, blush, eyeShadow, blemish;
    public int eyeColour = -1;
    public float eyeColourAmt;
    public int lipColour = 0, blushColour = 0, shadowColour = 0, bgFill = 0;
    // background
    public float bgBlur, bgCut;
    // freehand strokes: heal {x, y, radius} and liquify {x, y, radius, dx, dy}
    public java.util.List<float[]> strokes = new java.util.ArrayList<float[]>();

    public int rotation;
    public boolean flip;
    public float cropL = 0f, cropT = 0f, cropR = 1f, cropB = 1f;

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
        faceSlim = o.faceSlim;
        eyeSize = o.eyeSize;
        noseWidth = o.noseWidth;
        chin = o.chin;
        forehead = o.forehead;
        waist = o.waist;
        legs = o.legs;
        teeth = o.teeth;
        eyeBright = o.eyeBright;
        lips = o.lips;
        blush = o.blush;
        eyeShadow = o.eyeShadow;
        blemish = o.blemish;
        eyeColour = o.eyeColour;
        eyeColourAmt = o.eyeColourAmt;
        lipColour = o.lipColour;
        blushColour = o.blushColour;
        shadowColour = o.shadowColour;
        bgFill = o.bgFill;
        bgBlur = o.bgBlur;
        bgCut = o.bgCut;
        strokes.clear();
        for (int i = 0; i < o.strokes.size(); i++) strokes.add(o.strokes.get(i).clone());
        rotation = o.rotation;
        flip = o.flip;
        cropL = o.cropL;
        cropT = o.cropT;
        cropR = o.cropR;
        cropB = o.cropB;
    }

    public boolean sameAs(Params o) {
        return Math.abs(exposure - o.exposure) < 0.001f
                && Math.abs(contrast - o.contrast) < 0.001f
                && Math.abs(saturation - o.saturation) < 0.001f
                && Math.abs(warmth - o.warmth) < 0.001f
                && Math.abs(fade - o.fade) < 0.001f
                && Math.abs(smooth - o.smooth) < 0.001f
                && Math.abs(glow - o.glow) < 0.001f
                && Math.abs(sharpen - o.sharpen) < 0.001f
                && preset == o.preset
                && rotation == o.rotation
                && flip == o.flip
                && Math.abs(cropL - o.cropL) < 0.001f
                && Math.abs(cropT - o.cropT) < 0.001f
                && Math.abs(cropR - o.cropR) < 0.001f
                && Math.abs(cropB - o.cropB) < 0.001f;
    }

    public boolean hasWarp() {
        return faceSlim > 0.001f || eyeSize > 0.001f || Math.abs(noseWidth) > 0.001f
                || Math.abs(chin) > 0.001f || Math.abs(forehead) > 0.001f
                || waist > 0.001f || legs > 0.001f || !strokes.isEmpty();
    }

    public boolean hasBeauty() {
        return teeth > 0.001f || eyeBright > 0.001f || lips > 0.001f || blush > 0.001f
                || eyeShadow > 0.001f || blemish > 0.001f || eyeColourAmt > 0.001f
                || bgBlur > 0.001f || bgCut > 0.001f;
    }

    public boolean needsRetouch() {
        return smooth > 0.002f || glow > 0.002f || sharpen > 0.002f;
    }

    public boolean hasCrop() {
        return cropL > 0.002f || cropT > 0.002f || cropR < 0.998f || cropB < 0.998f;
    }

    public boolean hasGeometry() {
        return rotation != 0 || flip || hasCrop();
    }

    public boolean isNeutral() {
        return Math.abs(exposure) < 0.002f && Math.abs(contrast) < 0.002f
                && Math.abs(saturation) < 0.002f && Math.abs(warmth) < 0.002f
                && fade < 0.002f && !needsRetouch();
    }

    public void resetGeometry() {
        rotation = 0;
        flip = false;
        cropL = 0f;
        cropT = 0f;
        cropR = 1f;
        cropB = 1f;
    }

    public void reset() {
        exposure = contrast = saturation = warmth = 0f;
        fade = smooth = glow = sharpen = 0f;
        preset = 0;
        faceSlim = eyeSize = noseWidth = chin = forehead = 0f;
        waist = legs = 0f;
        teeth = eyeBright = lips = blush = eyeShadow = blemish = 0f;
        eyeColour = -1;
        eyeColourAmt = 0f;
        lipColour = blushColour = shadowColour = bgFill = 0;
        bgBlur = bgCut = 0f;
        strokes.clear();
        resetGeometry();
    }
}
