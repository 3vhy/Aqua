package dev.aqua.client.design;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.theme.Theme;

/**
 * Aqua's design tokens: every colour, radius and size the interface uses, in one place. Sizes are
 * logical pixels of a 1920x1080 layout (see {@link Logical}).
 *
 * <p>Surfaces and text come from the chosen theme (the Nebula theme is exactly the values
 * below). Everything accent-coloured, the gradient, glows, active pills, toggles, slider fills and
 * icon tiles, follows the single accent colour the player picks, so changing one colour recolours
 * the menus, the HUD and the world effects together.
 */
public final class Tokens {
    private Tokens() {}

    // ------------------------------------------------------------------ fixed values (Nebula)

    public static final int BG_BASE = 0xFF05040A;
    public static final int BG_PANEL = 0xFF0C0717;
    public static final int CARD_TOP = 0xFF130926;
    public static final int CARD_BOTTOM = 0xFF0C061B;
    /** Card fill opacity over the blurred backdrop. */
    public static final float CARD_OPACITY = 0.85f;
    /** 1 px card border: white at 7%. */
    public static final int CARD_BORDER = 0x12FFFFFF;
    /** 1 px inner highlight along a card's top edge: white at 5%. */
    public static final int CARD_HIGHLIGHT = 0x0DFFFFFF;
    public static final int TEXT_PRIMARY = 0xFFF4F0FA;
    public static final int TEXT_SECONDARY = 0xFFA9A2B8;
    public static final int TEXT_MUTED = 0xFF6E6782;
    public static final int TOGGLE_OFF_TRACK = 0xFF2D2535;
    public static final int KNOB = 0xFFFFFFFF;
    /** Icon tile of a module that is off: white at 6%. */
    public static final int ICON_TILE_OFF = 0x0FFFFFFF;
    public static final int ICON_OFF = 0xFF8F889F;
    public static final int DANGER = 0xFFFF4D6D;
    public static final int SUCCESS = 0xFF3DDC97;
    public static final int DEFAULT_ACCENT = 0xFFA208F8;
    /** The default accent gradient, left to right. */
    public static final int DEFAULT_GRADIENT_START = 0xFF7500E8;
    public static final int DEFAULT_GRADIENT_END = 0xFFCE25F9;

    /** Accent presets offered by the colour picker and the Settings page (default first). */
    public static final int[] ACCENT_PRESETS = {
            0xFF2F8BFF, 0xFFA208F8, 0xFF5B2EFF, 0xFFE040FB, 0xFFFF5FA2, 0xFFFF4D5E, 0xFFFF9F2E, 0xFF34C773, 0xFF35C2FF, 0xFFFFFFFF
    };

    // ------------------------------------------------------------------ shape and spacing (logical px)

    public static final float RADIUS_CARD = 14;
    public static final float RADIUS_MODAL = 20;
    public static final float RADIUS_TILE = 10;
    public static final float RADIUS_TILE_LARGE = 12;
    public static final float TOGGLE_W = 36;
    public static final float TOGGLE_H = 20;
    public static final float GAP = 13;
    /** Module card: smallest width, height, inner padding (measured on the vertical reference shots). */
    public static final float CARD_W = 220;
    public static final float CARD_H = 96;
    public static final float CARD_PAD = 15;
    public static final float TAB_SIZE = 36;
    public static final float ICON_TILE = 34;

    // ------------------------------------------------------------------ theme-driven values

    private static Theme theme() {
        // The chosen palette, without the Glass style's text adjustment used by the older screens.
        return Aqua.themes() != null ? Aqua.themes().chosen() : dev.aqua.client.theme.ThemeManager.DEFAULT;
    }

    private static boolean nebulaSurfaces(Theme t) {
        return t.background() == Theme.NEBULA.background() && t.elevated() == Theme.NEBULA.elevated();
    }

    public static int bgBase() {
        return theme().background();
    }

    public static int bgPanel() {
        return theme().panel();
    }

    public static int cardTop() {
        return theme().elevated();
    }

    public static int cardBottom() {
        Theme t = theme();
        return nebulaSurfaces(t) ? CARD_BOTTOM : Colors.lerp(t.elevated(), t.background(), 0.42f);
    }

    public static int textPrimary() {
        return theme().text();
    }

    public static int textSecondary() {
        return theme().muted();
    }

    public static int textMuted() {
        Theme t = theme();
        return t.muted() == Theme.NEBULA.muted() && nebulaSurfaces(t) ? TEXT_MUTED : Colors.lerp(t.muted(), t.background(), 0.35f);
    }

    /** True while the violet Nebula surfaces are in use (their hand-picked fixed colours apply). */
    public static boolean violet() {
        return nebulaSurfaces(theme());
    }

    /** Track of a switch that is off. */
    public static int toggleOff() {
        Theme t = theme();
        return nebulaSurfaces(t) ? TOGGLE_OFF_TRACK : Colors.lerp(t.elevated(), 0xFFFFFFFF, 0.14f);
    }

    /** An icon that is off or quiet. */
    public static int iconOff() {
        Theme t = theme();
        return nebulaSurfaces(t) ? ICON_OFF : Colors.lerp(t.muted(), t.background(), 0.12f);
    }

    // ------------------------------------------------------------------ accent

    private static int cachedFor = 0;
    private static int cachedStart = DEFAULT_GRADIENT_START;
    private static int cachedEnd = DEFAULT_GRADIENT_END;

    /** The player's accent colour (opaque). */
    public static int accent() {
        return theme().accent() | 0xFF000000;
    }

    /** Left end of the accent gradient. */
    public static int gradientStart() {
        refresh();
        return cachedStart;
    }

    /** Right end of the accent gradient. */
    public static int gradientEnd() {
        refresh();
        return cachedEnd;
    }

    /** A colour along the accent gradient, {@code t} from 0 (left) to 1 (right). */
    public static int gradientAt(float t) {
        return Colors.lerp(gradientStart(), gradientEnd(), t);
    }

    /**
     * The accent at a glow's strength (35%..50% alpha is the usual range). Nebula glows like neon; every
     * other theme keeps to a soft halo.
     */
    public static int glow(float alpha) {
        return Colors.withAlpha(accent(), violet() ? alpha : alpha * 0.45f);
    }

    private static void refresh() {
        int a = accent();
        if (a != cachedFor) {
            cachedFor = a;
            cachedStart = gradientStart(a);
            cachedEnd = gradientEnd(a);
        }
    }

    /*
     * The default gradient is the default accent moved a little in hue, saturation and brightness.
     * Any other accent is moved by the same amounts, so a red or a blue accent gets a gradient
     * that feels the same as the purple one.
     */
    private static final float START_DH = -0.0080f;
    private static final float START_S = 0.9849f;
    private static final float START_V = 0.9718f;
    private static final float END_DH = 0.0250f;
    private static final float END_S = 0.7980f;
    private static final float END_V = 0.9638f;

    public static int gradientStart(int accent) {
        if ((accent | 0xFF000000) == DEFAULT_ACCENT) {
            return DEFAULT_GRADIENT_START;
        }
        return shift(accent, START_DH, START_S, START_V);
    }

    public static int gradientEnd(int accent) {
        if ((accent | 0xFF000000) == DEFAULT_ACCENT) {
            return DEFAULT_GRADIENT_END;
        }
        return shift(accent, END_DH, END_S, END_V);
    }

    private static int shift(int c, float dh, float sMul, float vMul) {
        float[] hsv = Colors.toHsv(c);
        float h = hsv[0] + dh;
        h -= (float) Math.floor(h);
        return Colors.hsv(h, Math.min(1f, hsv[1] * sMul), Math.min(1f, hsv[2] * vMul), 255);
    }

    /** White or near-black, whichever reads better on the accent. */
    public static int onAccent() {
        int a = accent();
        float l = 0.2126f * Colors.r(a) + 0.7152f * Colors.g(a) + 0.0722f * Colors.b(a);
        return l > 0.62f ? 0xFF14101C : 0xFFFFFFFF;
    }
}
