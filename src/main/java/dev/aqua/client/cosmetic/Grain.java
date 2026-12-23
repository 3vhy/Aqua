package dev.aqua.client.cosmetic;

/**
 * Procedural surface patterns of the model shader ({@code core/model}). They are worked out per pixel in
 * model space, so they stay sharp however close the model is. Numbers match the shader.
 */
public final class Grain {
    public static final int NONE = 0;
    /** Fine scratches along the blade (Y). */
    public static final int BRUSHED = 1;
    /** Folded steel: flowing dark and light layers. */
    public static final int DAMASCUS = 2;
    /** Wood grain along Y. */
    public static final int WOOD = 3;
    /** Pebbled leather. */
    public static final int LEATHER = 4;
    /** Woven cloth. */
    public static final int CLOTH = 5;
    /** 2x2 twill carbon fibre. */
    public static final int CARBON = 6;
    /** Marble: bright veins. */
    public static final int MARBLE = 7;
    /** Spider webs in black over the colour. */
    public static final int WEB = 8;
    /** Hammered metal. */
    public static final int HAMMERED = 9;
    /** Snow with tiny sparkles. */
    public static final int SNOW = 10;
    /** Overlapping scales. */
    public static final int SCALES = 11;
    /** Short fur. */
    public static final int FUR = 12;
    /** Facets and light inside a crystal. */
    public static final int CRYSTAL = 13;
    /** Worn camouflage paint. */
    public static final int CAMO = 14;
    /** Smoke curling through dark lacquer. */
    public static final int SMOKE = 15;
    /** Speckled stone. */
    public static final int STONE = 16;
    /** Diamond-cut grip. */
    public static final int KNURL = 17;
    /** Heat-tempered steel: patches of blue, violet and straw. */
    public static final int TEMPERED = 18;
    /** Colours that turn with the viewing angle. */
    public static final int IRIDESCENT = 19;
    /** Ray skin: tiny raised beads. */
    public static final int RAYSKIN = 20;
    /** Stars and dust. */
    public static final int NEBULA = 21;
    /** Glowing cracks in dark rock. */
    public static final int MAGMA = 22;
    /** Light pulses running along Y. */
    public static final int FLOW = 23;
    /** Wood grain running along X. */
    public static final int WOOD_X = 24;
    /** Soft glow shell: additive, brightest facing the viewer, fading out at its rim. */
    public static final int HALO = 31;

    private Grain() {}
}
