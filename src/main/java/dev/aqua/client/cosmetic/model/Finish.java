package dev.aqua.client.cosmetic.model;

import dev.aqua.client.cosmetic.Grain;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

/**
 * Colours and materials of a knife: the painted blade, its sharpened edge, the grip, trims and metal
 * parts. Immutable, so models can be built off the render thread.
 */
public final class Finish {
    /** Painted blade colour: u across, v along (0 at the guard). */
    public final Mesh.Paint blade;
    public final Material bladeMat;
    public final int edge;
    public final Material edgeMat;
    public final int grip;
    public final Material gripMat;
    public final int accent;
    public final Material accentMat;
    public final int metal;
    public final Material metalMat;

    public Finish(Mesh.Paint blade, Material bladeMat, int edge, int grip, Material gripMat, int accent, Material accentMat, int metal, Material metalMat) {
        this.blade = blade;
        this.bladeMat = bladeMat;
        this.edge = edge;
        this.edgeMat = Material.CHROME;
        this.grip = grip;
        this.gripMat = gripMat;
        this.accent = accent;
        this.accentMat = accentMat;
        this.metal = metal;
        this.metalMat = metalMat;
    }

    /** The blade colour in the middle of the blade. */
    public int bladeAt(float along) {
        return blade.at(0.5f, along);
    }

    public Finish withGrip(int color, Material mat) {
        return new Finish(blade, bladeMat, edge, color, mat, accent, accentMat, metal, metalMat);
    }

    private static Mesh.Paint ramp(int... stops) {
        return (u, v) -> {
            float f = Math.max(0f, Math.min(1f, v)) * (stops.length - 1);
            int i = Math.min(stops.length - 2, (int) f);
            return Colors.lerp(stops[i], stops[i + 1], f - i);
        };
    }

    private static final int STEEL = 0xFFC3CAD3;
    private static final int DARK_STEEL = 0xFF5B626E;
    private static final Material PAINTED = new Material(0.72f, 0.80f, 0f, 0.15f);
    private static final Material POLISHED = Material.STEEL.withGloss(0.86f);
    private static final Material RUBBER = Material.RUBBER.grain(Grain.KNURL);
    private static final Material G10 = new Material(0f, 0.34f, 0f, 0.15f, Grain.CLOTH, 0.55f);
    private static final Material CARBON = new Material(0.15f, 0.82f, 0f, 0.15f, Grain.CARBON, 0.5f);
    private static final Material WOOD = new Material(0f, 0.55f, 0f, 0.12f, Grain.WOOD, 1f);
    private static final Material LEATHER = new Material(0f, 0.38f, 0f, 0.15f, Grain.LEATHER, 1f);
    private static final Material BRUSHED = Material.STEEL.withGloss(0.66f).grain(Grain.BRUSHED);

    /** Every finish by its saved name; theme colours are only used by THEME. */
    public static Finish of(String id, int theme1, int theme2) {
        return switch (id) {
            case "EMERALD" -> new Finish(ramp(0xFF0E7A45, 0xFF16B565, 0xFF4BEB9A), PAINTED.grain(Grain.SMOKE), 0xFFE9FFF4,
                    0xFF1B2024, G10, 0xFF23C777, PAINTED, 0xFF59626B, POLISHED);
            case "CRIMSON" -> new Finish(ramp(0xFF8E0D1C, 0xFFC71A30, 0xFFEB3C4E), PAINTED.withMetal(0.8f).grain(Grain.BRUSHED), 0xFFFFF0F0,
                    0xFF241416, CARBON, 0xFFD5203A, Material.LACQUER, 0xFFB9BFC8, POLISHED);
            case "SILVER" -> new Finish(ramp(0xFFCBD2DA, 0xFFE4E9EE), BRUSHED, 0xFFFFFFFF,
                    0xFF8E5B36, WOOD, 0xFFD9B26A, Material.GOLD.withGloss(0.7f), 0xFFD5DBE2, Material.CHROME);
            case "URBAN" -> new Finish(ramp(0xFF7C828A, 0xFF7C828A), new Material(0.2f, 0.4f, 0f, 0.1f, Grain.CAMO, 1f), 0xFFD9DEE4,
                    0xFF4A4C44, RUBBER, 0xFF8D8468, Material.CLOTH, 0xFF777D86, BRUSHED);
            case "NIGHT" -> new Finish(ramp(0xFF20242E, 0xFF2D3342), new Material(0.75f, 0.60f, 0f, 0.35f, Grain.BRUSHED, 1f), 0xFF9FB0CC,
                    0xFF14161B, RUBBER, 0xFF4F6EA8, PAINTED, 0xFF3A404C, POLISHED.withGloss(0.7f));
            case "FADE" -> new Finish((u, v) -> {
                float t = Math.max(0f, Math.min(1f, v * 0.92f + (u - 0.5f) * 0.22f));
                return t < 0.36f ? Colors.lerp(0xFFFFC04A, 0xFFFF5C93, t / 0.36f) : t < 0.68f ? Colors.lerp(0xFFFF5C93, 0xFF8C5CFF, (t - 0.36f) / 0.32f)
                        : Colors.lerp(0xFF8C5CFF, 0xFF35D6FF, (t - 0.68f) / 0.32f);
            }, new Material(0.88f, 0.92f, 0f, 0.2f), 0xFFFFFFFF, 0xFF1D2127, CARBON, 0xFF55DDF5, PAINTED, 0xFFC9D0DA, Material.CHROME);
            case "GOLD" -> new Finish(ramp(0xFFE2A32B, 0xFFFFCB55, 0xFFFFE08A), Material.GOLD.withGloss(0.80f).grain(Grain.BRUSHED), 0xFFFFF3CF,
                    0xFF2B1A12, LEATHER, 0xFFFFCB55, Material.GOLD, 0xFFF0B63E, Material.GOLD);
            case "THEME" -> new Finish((u, v) -> Colors.lerp(theme1, theme2, v), new Material(0.80f, 0.86f, 0f, 0.2f), 0xFFFFFFFF,
                    Colors.lerp(0xFF15181E, theme1, 0.18f), G10, theme1, PAINTED, 0xFFC4CBD6, POLISHED);
            case "FOLDED" -> new Finish(ramp(0xFFC9CDD3, 0xFFDDE1E6), Material.STEEL.withGloss(0.80f).grain(Grain.DAMASCUS), 0xFFFFFFFF,
                    0xFF5A3420, WOOD, 0xFFC99A5B, Material.GOLD.withGloss(0.6f), 0xFFB08A55, Material.GOLD.withGloss(0.65f));
            case "MARBLE" -> new Finish((u, v) -> {
                // Red, yellow and blue running into each other in long swirls.
                float t = 0.5f + 0.5f * (float) Math.sin(v * 8.5f + 2.1f * Math.sin(v * 5.3f + u * 1.9f) + u * 1.6f);
                return t < 0.38f ? Colors.lerp(0xFFFFC23A, 0xFFF0463A, t / 0.38f) : t < 0.60f ? Colors.lerp(0xFFF0463A, 0xFFB5205E, (t - 0.38f) / 0.22f)
                        : Colors.lerp(0xFFB5205E, 0xFF2360F0, Math.min(1f, (t - 0.60f) / 0.22f));
            }, new Material(0.62f, 0.92f, 0f, 0.2f, Grain.SMOKE, 1.4f), 0xFFFFFFFF, 0xFF23262C, G10, 0xFF2F74FF, PAINTED, 0xFFCDD3DB, Material.CHROME);
            case "WIDOW" -> new Finish(ramp(0xFFA5122A, 0xFFC41834, 0xFFD62A44), new Material(0.45f, 0.80f, 0f, 0.15f, Grain.WEB, 0.62f), 0xFFE9EDF2,
                    0xFF1A1214, LEATHER, 0xFFB01A30, Material.LACQUER, 0xFF8D939C, POLISHED);
            case "AURORA" -> new Finish((u, v) -> v < 0.5f ? Colors.lerp(0xFF2D55FF, 0xFFB02BFF, v * 2f) : Colors.lerp(0xFFB02BFF, 0xFFFF3E9A, v * 2f - 1f),
                    new Material(0.78f, 0.95f, 0f, 0.2f, Grain.SMOKE, 0.8f), 0xFFFFFFFF, 0xFF1C1F27, CARBON, 0xFF9C5BFF, PAINTED, 0xFF9BA4B4, Material.CHROME);
            case "TEMPERED" -> new Finish(ramp(0xFFB9BEC6, 0xFFB9BEC6), new Material(0.90f, 0.84f, 0f, 0.15f, Grain.TEMPERED, 0.8f), 0xFFF2F4F7,
                    0xFF6B3F24, WOOD, 0xFFD6A24E, Material.GOLD.withGloss(0.7f), 0xFFAEB6C1, POLISHED);
            case "CARBON" -> new Finish(ramp(0xFF50555E, 0xFF50555E), CARBON.withGloss(0.9f), 0xFFDDE4EC,
                    0xFF22252B, RUBBER, 0xFFE8413A, Material.LACQUER, 0xFF454B55, POLISHED);
            case "PEARL" -> new Finish(ramp(0xFFEDEFF4, 0xFFFFFFFF), new Material(0.55f, 0.95f, 0f, 0.4f, Grain.IRIDESCENT, 1f), 0xFFFFFFFF,
                    0xFFF1ECE4, new Material(0f, 0.85f, 0f, 0.4f, Grain.MARBLE, 0.8f), 0xFFE9C987, Material.GOLD, 0xFFE4E8EE, Material.CHROME);
            case "MAGMA" -> new Finish(ramp(0xFFFF7A1C, 0xFFFF5210), new Material(0.25f, 0.45f, 0f, 0.1f, Grain.MAGMA, 0.75f), 0xFFFFD9A6,
                    0xFF1B1513, LEATHER, 0xFFFF6A1A, Material.EMBER, 0xFF4B4340, POLISHED.withGloss(0.65f));
            case "GALAXY" -> new Finish(ramp(0xFF3A3F9A, 0xFF5A3AA8), new Material(0.3f, 0.95f, 0f, 0.3f, Grain.NEBULA, 0.8f), 0xFFE6E9FF,
                    0xFF171A2A, G10, 0xFF7B6CFF, PAINTED, 0xFFA9B0D0, Material.CHROME);
            default -> throw new IllegalArgumentException(id);
        };
    }
}
