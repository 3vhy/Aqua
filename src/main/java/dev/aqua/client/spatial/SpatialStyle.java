package dev.aqua.client.spatial;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;

/** Colours of the windows in the air and the VR home. */
public final class SpatialStyle {
    /** The two looks of the VR home. */
    public enum Look implements dev.aqua.client.setting.EnumSetting.Displayable {
        /** Dark slate panels, tiles in rows and a solid bar. */
        PANELS("Panels"),
        /** Clear glass, round floating icons. */
        GLASS("Clear glass");

        private final String label;

        Look(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private SpatialStyle() {}

    /** A clean blue that reads on glass, unless the player picked an accent of their own. */
    public static int accent() {
        int a = Aqua.themes() == null ? 0xFF0A84FF : dev.aqua.client.design.Tokens.accent();
        // The default purple is the old look: the air uses the new blue in its place.
        return a == dev.aqua.client.design.Tokens.DEFAULT_ACCENT ? 0xFF0A84FF : a;
    }

    /** Colour over the blurred world behind a window; alpha is how much of it covers. */
    public static int windowTint() {
        AirWindows m = AirWindows.get();
        float t = m == null ? 0.55f : m.tint.f();
        return Colors.withAlpha(Colors.lerp(0xFF59616C, 0xFF14171C, t), 0.25f + 0.6f * t);
    }
}
