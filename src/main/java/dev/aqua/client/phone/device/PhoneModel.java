package dev.aqua.client.phone.device;

import dev.aqua.client.setting.EnumSetting;

/** The phone models and their real-world style sizes in millimetres. */
public enum PhoneModel implements EnumSetting.Displayable {
    SIXTEEN("16", 71.6f, 147.6f, 7.8f, 11.5f, 2.1f),
    EIGHTEEN_PRO("18 Pro", 71.9f, 150.0f, 8.6f, 12.5f, 1.55f),
    /** Sizes are of one half; two of them make the open phone. */
    DUO("Duo", 83.8f, 120.6f, 4.5f, 10f, 2.0f);

    /** Phone points per millimetre of screen. */
    public static final float POINTS = 5.85f;

    private final String label;
    public final float width;
    public final float height;
    public final float depth;
    public final float corner;
    public final float bezel;

    PhoneModel(String label, float width, float height, float depth, float corner, float bezel) {
        this.label = label;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.corner = corner;
        this.bezel = bezel;
    }

    @Override
    public String displayName() {
        return label;
    }

    public boolean folds() {
        return this == DUO;
    }

    /** Points per millimetre: the Duo shows everything a little larger. */
    public float pointsPerMm() {
        return folds() ? 5.1f : POINTS;
    }

    /** Width of the device, {@code open} 0..1 for the Duo. */
    public float deviceWidth(boolean open) {
        return folds() && open ? width * 2 : width;
    }

    public float screenW(boolean open) {
        return deviceWidth(open) - 2 * bezel;
    }

    public float screenH() {
        return height - 2 * bezel;
    }

    public float screenCorner() {
        return corner - bezel;
    }
}
