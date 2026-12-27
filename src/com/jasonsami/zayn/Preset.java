package com.jasonsami.zayn;

/** The looks in the preset strip. Each one is a full set of adjustments. */
public final class Preset {
    public final String name;
    public final float exposure, contrast, saturation, warmth, fade, smooth, glow, sharpen;

    public Preset(String name, float exposure, float contrast, float saturation, float warmth,
                  float fade, float smooth, float glow, float sharpen) {
        this.name = name;
        this.exposure = exposure;
        this.contrast = contrast;
        this.saturation = saturation;
        this.warmth = warmth;
        this.fade = fade;
        this.smooth = smooth;
        this.glow = glow;
        this.sharpen = sharpen;
    }

    public void applyTo(Params p) {
        p.exposure = exposure;
        p.contrast = contrast;
        p.saturation = saturation;
        p.warmth = warmth;
        p.fade = fade;
        p.smooth = smooth;
        p.glow = glow;
        p.sharpen = sharpen;
    }

    public static final Preset[] ALL = new Preset[]{
            new Preset("Original", 0.00f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f),
            new Preset("Sand", 0.04f, 0.12f, 0.04f, 0.40f, 0.04f, 0.00f, 0.00f, 0.00f),
            new Preset("Midnight", -0.10f, 0.28f, -0.18f, -0.34f, 0.06f, 0.00f, 0.00f, 0.00f),
            new Preset("Bloom", 0.12f, -0.06f, 0.18f, 0.18f, 0.02f, 0.34f, 0.44f, 0.00f),
            new Preset("Film", -0.02f, -0.14f, -0.22f, 0.16f, 0.34f, 0.00f, 0.00f, 0.00f),
            new Preset("Mono", 0.02f, 0.24f, -1.00f, 0.00f, 0.06f, 0.00f, 0.00f, 0.00f),
            new Preset("Dusk", -0.06f, 0.16f, 0.10f, 0.54f, 0.02f, 0.00f, 0.26f, 0.00f),
            new Preset("Clean", 0.10f, 0.10f, -0.06f, 0.02f, 0.00f, 0.54f, 0.00f, 0.14f),
            new Preset("Peach", 0.08f, -0.04f, 0.12f, 0.26f, 0.14f, 0.40f, 0.22f, 0.00f),
            new Preset("Sage", 0.00f, 0.06f, -0.10f, -0.14f, 0.10f, 0.00f, 0.00f, 0.06f),
            new Preset("Steel", -0.04f, 0.20f, -0.24f, -0.26f, 0.02f, 0.00f, 0.00f, 0.20f),
            new Preset("Sunset", 0.02f, 0.18f, 0.16f, 0.62f, 0.00f, 0.00f, 0.34f, 0.00f),
            new Preset("Noir", -0.02f, 0.42f, -1.00f, -0.08f, 0.18f, 0.00f, 0.00f, 0.22f),
            new Preset("Amber", 0.06f, 0.08f, 0.02f, 0.48f, 0.20f, 0.18f, 0.12f, 0.00f),
    };

    public static int indexOfName(String name) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].name.equals(name)) return i;
        return 0;
    }
}
