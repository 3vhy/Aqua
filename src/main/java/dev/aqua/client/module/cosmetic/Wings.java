package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.wear.WearCanvas;
import dev.aqua.client.cosmetic.wear.WearMotion;
import dev.aqua.client.cosmetic.wear.WingModels;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;

/** Animated wings for your own player (R1 "Wings"). */
public final class Wings extends Module {
    public enum Style implements EnumSetting.Displayable {
        ANGEL("Angel"), DEVIL("Devil"), BUTTERFLY("Butterfly"), CRYSTAL("Crystal"), FEATHER("Aqua feather"),
        DRAGON("Dragon"), MECHANICAL("Mechanical"), FAIRY("Fairy"), PHOENIX("Phoenix"), RAVEN("Raven"), STAINED_GLASS("Stained glass"),
        SPIRIT("Light");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.ANGEL));
    private final BoolSetting customColours = add(new BoolSetting("custom_colours", "Custom colours", false));
    private final ColorSetting inner = add(new ColorSetting("inner", "Inner colour", 0xFF52E4F2, false, true).visibleWhen(customColours::on));
    private final ColorSetting outer = add(new ColorSetting("outer", "Tip colour", 0xFFA8F3FF, false, false).visibleWhen(customColours::on));
    private final NumberSetting size = add(new NumberSetting("size", "Size", 1.0, 0.6, 1.5, 0.05).unit("x"));
    private final NumberSetting flap = add(new NumberSetting("flap", "Flap speed", 1.0, 0.0, 3.0, 0.1).unit("x"));
    private final BoolSetting elytra = add(new BoolSetting("elytra", "Replace elytra", true)
            .describe("While you wear an elytra, these wings are shown instead of it (on your screen)"));

    public Wings() {
        super("wings", "Wings", "Twelve pairs of living wings that fold, beat and glide with you (you only).", Category.COSMETICS, false,
                "wings", "angel", "devil", "butterfly", "back", "dragon", "fairy", "phoenix");
    }

    public Style style() {
        return style.get();
    }

    private int[] colours(Style s) {
        if (customColours.on()) {
            return new int[]{inner.color(), outer.color(), Colors.darken(inner.color(), 0.5f)};
        }
        return switch (s) {
            case ANGEL -> new int[]{0xFFEFF4FA, 0xFFFFFFFF, 0xFFB4C4D6};
            case DEVIL -> new int[]{0xFF8A1424, 0xFFB51F33, 0xFF2A0A10};
            case BUTTERFLY -> new int[]{Aqua.theme().accent(), Aqua.theme().accent2(), 0xFF1B2733};
            case CRYSTAL -> new int[]{0xFF52E4F2, 0xFFDDFBFF, 0xFF2A8FC4};
            case FEATHER -> new int[]{Aqua.theme().accent(), Colors.brighten(Aqua.theme().accent2(), 0.35f), Colors.darken(Aqua.theme().accent(), 0.55f)};
            case DRAGON -> new int[]{0xFF1E8A6A, 0xFF6BE0A8, 0xFF0E3B34};
            case MECHANICAL -> new int[]{0xFF8C97A6, 0xFF3FD8FF, 0xFF2A3038};
            case FAIRY -> new int[]{0xFFD8F6FF, 0xFFFFD9F4, 0xFF9FD0E8};
            case PHOENIX -> new int[]{0xFFFF6A10, 0xFFFFD84A, 0xFFB01808};
            case RAVEN -> new int[]{0xFF1B1B2A, 0xFF34325A, 0xFF08080E};
            case STAINED_GLASS -> new int[]{0xFFFFF4E0, 0xFFE4F0FF, 0xFF2A2A30};
            case SPIRIT -> new int[]{0xFF6FD8FF, 0xFFE0F8FF, 0xFF2F6FD0};
        };
    }

    /** Draws both wings in body space (pixels), held as {@link WearMotion} says. */
    public void draw(WearCanvas canvas, Style s, WearMotion motion) {
        WingModels.Design d = switch (s) {
            case ANGEL -> WingModels.Design.ANGEL;
            case DEVIL -> WingModels.Design.DEVIL;
            case BUTTERFLY -> WingModels.Design.BUTTERFLY;
            case CRYSTAL -> WingModels.Design.CRYSTAL;
            case FEATHER -> WingModels.Design.AQUA;
            case DRAGON -> WingModels.Design.DRAGON;
            case MECHANICAL -> WingModels.Design.MECHANICAL;
            case FAIRY -> WingModels.Design.FAIRY;
            case PHOENIX -> WingModels.Design.PHOENIX;
            case RAVEN -> WingModels.Design.RAVEN;
            case STAINED_GLASS -> WingModels.Design.STAINED_GLASS;
            case SPIRIT -> WingModels.Design.SPIRIT;
        };
        WingModels.draw(canvas, d, colours(s), motion.wings(d, flap.f()), size.f());
    }

    /** Whether the wings take the place of a worn elytra. */
    public boolean replacesElytra() {
        return elytra.on();
    }
}
