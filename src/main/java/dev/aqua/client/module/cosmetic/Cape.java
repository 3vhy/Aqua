package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.wear.CapeArt;
import dev.aqua.client.cosmetic.wear.CapeCloth;
import dev.aqua.client.cosmetic.wear.WearCanvas;
import dev.aqua.client.cosmetic.wear.WearMotion;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;

/** A cape of simulated cloth with Aqua's own designs. Only you see it. */
public final class Cape extends Module {
    /** Hem, collar and lining colours, and how shiny the cloth is. */
    public enum Style implements EnumSetting.Displayable {
        AQUA("Aqua", 0xFF0A4E86, 0xFFB9F4FF, 0xFF0C3E66, 0.45f),
        THEME("Theme", 0, 0, 0, 0.35f),
        TOPOGRAPHIC("Topographic", 0xFFD59A3C, 0xFF16343A, 0xFF7A5A2A, 0.18f),
        GALAXY("Galaxy", 0xFF6A5BD8, 0xFF1A1540, 0xFF2B2160, 0.5f),
        FLAME("Flame", 0xFFFFB23A, 0xFF3A0E0A, 0xFF8A1C0C, 0.3f),
        CREST("Crest", 0xFFE8C777, 0xFFE8C777, 0xFF7A1C2E, 0.3f),
        MOON("Moonrise", 0xFF2A2252, 0xFFE9D7B8, 0xFF3A2C62, 0.4f),
        VEIL("Aurora", 0xFF2C8F86, 0xFF12283A, 0xFF1B4A52, 0.45f),
        HEART("Heart", 0xFFE8B96A, 0xFFE8B96A, 0xFFB03A5C, 0.4f),
        WAVES("Rolling sea", 0xFFD9B25F, 0xFF0B2A50, 0xFFC2402C, 0.2f),
        CIRCUIT("Circuit", 0xFF19E0C8, 0xFF1A242E, 0xFF0C2A2C, 0.55f),
        BLOSSOM("Blossom", 0xFFF3B4C2, 0xFF3B2326, 0xFFB9647A, 0.3f),
        ROYAL("Royal", 0xFFF3EEE2, 0xFFF3EEE2, 0xFF7A1530, 0.35f),
        DRAGONSCALE("Dragon scale", 0xFFE0B458, 0xFF0A201E, 0xFF5A1A20, 0.6f);

        final String l;
        final int hem, collar, lining;
        final float gloss;

        Style(String l, int hem, int collar, int lining, float gloss) {
            this.l = l;
            this.hem = hem;
            this.collar = collar;
            this.lining = lining;
            this.gloss = gloss;
        }

        @Override
        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.CREST));
    private final NumberSetting wave = add(new NumberSetting("wave", "Ripple", 1.0, 0.0, 2.0, 0.1).unit("x")
            .describe("How much the wind plays with the cloth"));

    public Cape() {
        super("cape", "Cape", "Fourteen capes of real, moving cloth.", Category.COSMETICS, false, "cape", "cloak");
    }

    public Style style() {
        return style.get();
    }

    /**
     * Draws the cape in body space.
     *
     * @param legs how far a leg swings behind you (0..1)
     */
    public void draw(WearCanvas canvas, Style s, WearMotion motion, float legs) {
        CapeCloth cloth = CapeCloth.me(motion, wave.f(), legs);
        boolean theme = s == Style.THEME;
        int accent = Aqua.theme().accent(), second = Aqua.theme().accent2();
        float t = motion.time();
        canvas.glowMap(CapeArt.valueOf(s.name()).id(), m -> cloth.outside(m, s.gloss, 0.3f, (u, v, glow) -> switch (s) {
            case THEME -> Colors.lerp(accent, Colors.darken(second, 0.45f), v);
            case AQUA -> {
                // Light moving through water.
                float w = (float) (Math.sin(u * 7 + t * 1.3 + 2 * Math.sin(v * 5 - t * 0.7)) * Math.sin(v * 9 - t * 1.1));
                glow[0] = 0.10f + 0.10f * Math.max(0, w);
                yield Colors.lerp(0xFFC4DCE6, 0xFFFFFFFF, 0.6f + 0.4f * w);
            }
            case FLAME -> {
                float f = (float) (Math.sin(v * 13 + t * 9 + u * 5) + Math.sin(v * 7 + t * 6 - u * 11)) * 0.25f + 0.5f;
                glow[0] = 0.25f * v * f;
                yield Colors.lerp(0xFFC9A08C, 0xFFFFFFFF, 0.35f + 0.65f * f);
            }
            case GALAXY -> {
                float f = 0.5f + 0.5f * (float) Math.sin(u * 23 + v * 37 + t * 2.2);
                yield Colors.lerp(0xFFA9A6D0, 0xFFFFFFFF, 0.3f + 0.7f * f);
            }
            case VEIL -> {
                float f = 0.5f + 0.5f * (float) Math.sin(u * 6 + 1.5 * Math.sin(t * 0.6 + v * 3) + t * 0.9);
                yield Colors.lerp(0xFF7FA8C8, 0xFFFFFFFF, f);
            }
            case CIRCUIT -> {
                // A pulse running down the traces.
                float f = (float) Math.exp(-Math.pow(((v - t * 0.45f) % 1 + 1) % 1 - 0.5, 2) * 60);
                yield Colors.lerp(0xFF8FB4B0, 0xFFFFFFFF, 0.25f + 0.75f * f);
            }
            default -> 0xFFFFFFFF;
        }));
        int lining = theme ? Colors.darken(accent, 0.55f) : s.lining;
        canvas.glowMap(CapeArt.LINING.id(), m -> cloth.inside(m, lining));
        canvas.solid(m -> {
            m.mat(s == Style.CIRCUIT ? Material.GLOW : s == Style.ROYAL ? Material.CLOTH : new Material(0.25f, 0.45f, 0, 0.3f));
            cloth.trim(m, theme ? Colors.brighten(accent, 0.2f) : s.hem, theme ? Colors.darken(accent, 0.25f) : s.collar);
        });
    }
}
