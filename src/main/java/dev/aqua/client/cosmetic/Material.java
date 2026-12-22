package dev.aqua.client.cosmetic;

/**
 * How a surface of a 3D cosmetic reacts to light in the lit pipeline ({@code core/lit}). All values
 * are 0..1.
 *
 * @param metal    0 = plastic, cloth, skin; 1 = bare metal (reflects its surroundings in its own colour)
 * @param gloss    0 = matte; 1 = mirror-like
 * @param emissive how much of the colour glows by itself, whatever the light
 * @param rim      strength of the light that wraps around the silhouette (soft things: fur, slime, glass)
 * @param pattern  fine detail drawn by the model shader (see {@link Grain}), 0 for none; only used by
 *                 {@link GpuMesh}, the plain layers ignore it
 * @param scale    size of the pattern (1 = as designed, 2 = twice as large)
 */
public record Material(float metal, float gloss, float emissive, float rim, int pattern, float scale) {
    public Material(float metal, float gloss, float emissive, float rim) {
        this(metal, gloss, emissive, rim, Grain.NONE, 1f);
    }

    /** Default for everything that does not choose a material. */
    public static final Material SATIN = new Material(0f, 0.35f, 0f, 0.15f);
    public static final Material MATTE = new Material(0f, 0.08f, 0f, 0.08f);
    public static final Material CLOTH = new Material(0f, 0.12f, 0f, 0.35f);
    public static final Material RUBBER = new Material(0f, 0.28f, 0f, 0.1f);
    public static final Material PLASTIC = new Material(0f, 0.62f, 0f, 0.18f);
    public static final Material LACQUER = new Material(0f, 0.9f, 0f, 0.25f);
    public static final Material SKIN = new Material(0f, 0.3f, 0f, 0.45f);
    public static final Material GEM = new Material(0.35f, 1f, 0.18f, 0.7f);
    public static final Material BRUSHED = new Material(0.85f, 0.45f, 0f, 0.1f);
    public static final Material STEEL = new Material(1f, 0.78f, 0f, 0.1f);
    public static final Material CHROME = new Material(1f, 1f, 0f, 0.15f);
    public static final Material GOLD = new Material(1f, 0.85f, 0.04f, 0.2f);
    /** Fully self-lit. */
    public static final Material GLOW = new Material(0f, 0f, 1f, 0f);
    /** Half self-lit: energy cores, runes, eyes. */
    public static final Material EMBER = new Material(0f, 0.4f, 0.6f, 0.4f);

    public Material withGloss(float g) {
        return new Material(metal, g, emissive, rim, pattern, scale);
    }

    public Material withEmissive(float e) {
        return new Material(metal, gloss, e, rim, pattern, scale);
    }

    public Material withRim(float r) {
        return new Material(metal, gloss, emissive, r, pattern, scale);
    }

    public Material withMetal(float m) {
        return new Material(m, gloss, emissive, rim, pattern, scale);
    }

    /** The same surface with a fine pattern in it (one of {@link Grain}). */
    public Material grain(int id) {
        return grain(id, 1f);
    }

    public Material grain(int id, float size) {
        return new Material(metal, gloss, emissive, rim, id, size);
    }
}
