package dev.aqua.client.module.cosmetic;

import dev.aqua.client.cosmetic.wear.HatModels;
import dev.aqua.client.cosmetic.wear.WearCanvas;
import dev.aqua.client.cosmetic.wear.WearMotion;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;

/** Hats for your own player. The models are in {@link HatModels}. */
public final class Hats extends Module {
    public enum Style implements EnumSetting.Displayable {
        GLOW_CONE("Glow hat"), TOP_HAT("Top hat"), CROWN("Crown"), WITCH("Witch hat"), HORNS("Devil horns"), CAT_EARS("Cat ears"),
        STRAW("Straw hat"), BEANIE("Bobble hat"), TRICORN("Captain's hat"), COWBOY("Cowboy hat"), FLOWERS("Flower crown"), HEADPHONES("Headphones"),
        VIKING("Horned helmet"), BUNNY("Bunny ears"), ANTLERS("Forest antlers"), PROPELLER("Propeller cap"), KABUTO("Warrior's helm");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Hat", Style.GLOW_CONE));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFF52E4F2, false, true));
    private final BoolSetting glow = add(new BoolSetting("glow", "Glowing trim", true)
            .describe("Lit edges, sparks and jewels on the hats that have them"));

    public Hats() {
        super("hats", "Hats", "Seventeen hats, helmets, ears and horns (you only).", Category.COSMETICS, false,
                "hat", "glow hat", "china hat", "crown", "horns", "ears", "helmet", "headphones", "flower crown");
    }

    public Style style() {
        return style.get();
    }

    /** Draws the hat in head space (pixels, top of the head at y = -8). */
    public void draw(WearCanvas canvas, Style s, WearMotion motion) {
        HatModels.draw(canvas, HatModels.Design.valueOf(s.name()), color.color(), glow.on(), motion);
    }
}
