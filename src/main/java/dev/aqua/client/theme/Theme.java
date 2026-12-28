package dev.aqua.client.theme;

import dev.aqua.client.render.Colors;

/** Aqua colour palette. All colours are opaque ARGB; translucency is applied at use sites. */
public record Theme(String name, int background, int panel, int elevated, int accent, int accent2, int text, int muted) {

    /** Near-black glass with a violet tint and a violet to magenta accent (see {@code design.Tokens}): the default. */
    public static final Theme LILAC = new Theme("Lilac", 0xFF05040A, 0xFF0C0717, 0xFF130926, 0xFFA208F8, 0xFFCE25F9, 0xFFF4F0FA, 0xFFA9A2B8);
    public static final Theme ROSE = tinted("Rose", 0xFFF0268F, 0xFFFF6FB5);
    public static final Theme CRIMSON = tinted("Crimson", 0xFFE3203F, 0xFFFF5C6C);
    public static final Theme SUNSET = tinted("Sunset", 0xFFF5762A, 0xFFFFA45E);
    public static final Theme GOLD = tinted("Gold", 0xFFE2A828, 0xFFFFD36B);
    public static final Theme MINT = tinted("Mint", 0xFF27C97F, 0xFF7BEBB4);
    public static final Theme AQUA = tinted("Aqua", 0xFF14B8C6, 0xFF66E6E8);
    public static final Theme OCEAN = tinted("Ocean", 0xFF2F6BF0, 0xFF6C9BFF);
    public static final Theme ICE = tinted("Ice", 0xFFA9BBE6, 0xFFDDE6FF);
    public static final Theme MONO = tinted("Mono", 0xFFE6E8EE, 0xFFFFFFFF);
    /** The neutral grey glass with a blue accent that Aqua 2.0 came with. */
    public static final Theme CRYSTAL = new Theme("Crystal", 0xFF111215, 0xFF1B1C21, 0xFF292B31, 0xFF2F8BFF, 0xFF6CB8FF, 0xFFF6F7F9, 0xFFB1B5BF);
    public static final Theme SAKURA = new Theme("Sakura", 0xFF160F14, 0xFF21161D, 0xFF2E1F29, 0xFFFF5FAE, 0xFFFFB8DA, 0xFFFDF2F7, 0xFFB79AAA);
    public static final Theme AMETHYST = new Theme("Amethyst", 0xFF120F1A, 0xFF1B1726, 0xFF272135, 0xFFB48CFF, 0xFFDCC9FF, 0xFFF6F2FF, 0xFFA69CBD);
    public static final Theme EMBER = new Theme("Ember", 0xFF17110E, 0xFF221915, 0xFF30231C, 0xFFFF8A4C, 0xFFFFC9A8, 0xFFFCF4EF, 0xFFB8A193);
    /** The accents offered as round swatches, in their order. */
    public static final Theme[] ACCENTS = {LILAC, ROSE, CRIMSON, SUNSET, GOLD, MINT, AQUA, OCEAN, ICE, MONO};
    public static final Theme[] PRESETS = {LILAC, ROSE, CRIMSON, SUNSET, GOLD, MINT, AQUA, OCEAN, ICE, MONO, CRYSTAL, SAKURA, AMETHYST, EMBER};

    /** Near-black glass that takes a breath of its accent, as {@link #LILAC} does of violet. */
    public static Theme tinted(String name, int accent, int accent2) {
        return new Theme(name, Colors.lerp(0xFF060508, accent, 0.025f), Colors.lerp(0xFF0B090F, accent, 0.045f), Colors.lerp(0xFF14111A, accent, 0.075f),
                accent, accent2, Colors.lerp(0xFFFFFFFF, accent, 0.05f), Colors.lerp(0xFFA8A6B2, accent, 0.10f));
    }

    /** Window / large surface colour with the client's standard translucency. */
    public int windowBg(float opacity) {
        return Colors.withAlpha(background, opacity);
    }

    /** Fern-style HUD capsule background. */
    public int hudBg(float opacity) {
        return Colors.withAlpha(Colors.darken(background, 0.25f), opacity);
    }

    public int border() {
        return Colors.withAlpha(Colors.brighten(elevated, 0.25f), 0.55f);
    }

    public int divider() {
        return Colors.withAlpha(Colors.brighten(elevated, 0.15f), 0.6f);
    }

    public int accentDim() {
        return Colors.lerp(elevated, accent, 0.35f);
    }

    public Theme withName(String n) {
        return new Theme(n, background, panel, elevated, accent, accent2, text, muted);
    }

    public Theme with(String field, int color) {
        int c = color | 0xFF000000;
        return switch (field) {
            case "background" -> new Theme(name, c, panel, elevated, accent, accent2, text, muted);
            case "panel" -> new Theme(name, background, c, elevated, accent, accent2, text, muted);
            case "elevated" -> new Theme(name, background, panel, c, accent, accent2, text, muted);
            case "accent" -> new Theme(name, background, panel, elevated, c, accent2, text, muted);
            case "accent2" -> new Theme(name, background, panel, elevated, accent, c, text, muted);
            case "text" -> new Theme(name, background, panel, elevated, accent, accent2, c, muted);
            case "muted" -> new Theme(name, background, panel, elevated, accent, accent2, text, c);
            default -> this;
        };
    }

    public int get(String field) {
        return switch (field) {
            case "background" -> background;
            case "panel" -> panel;
            case "elevated" -> elevated;
            case "accent" -> accent;
            case "accent2" -> accent2;
            case "text" -> text;
            default -> muted;
        };
    }

    public int onAccent() {
        // Dark text on bright accents for contrast.
        float l = 0.2126f * Colors.r(accent) + 0.7152f * Colors.g(accent) + 0.0722f * Colors.b(accent);
        return l > 0.55f ? 0xFF0B1217 : 0xFFFFFFFF;
    }
}
