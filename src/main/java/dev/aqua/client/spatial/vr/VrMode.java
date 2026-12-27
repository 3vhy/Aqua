package dev.aqua.client.spatial.vr;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.spatial.SpatialStyle;

/** The VR home: on while the module is on. */
public final class VrMode extends Module {
    /** What is around you in the home. */
    public enum Place implements EnumSetting.Displayable {
        WORLD("Your world"),
        LAKE("Mountain lake"),
        STARS("Among the stars");

        private final String label;

        Place(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public enum Pointers implements EnumSetting.Displayable {
        OFF("Off"),
        CONTROLLERS("Controllers"),
        HANDS("Hands");

        private final String label;

        Pointers(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public final EnumSetting<SpatialStyle.Look> look = add(new EnumSetting<>("look", "Look", SpatialStyle.Look.PANELS)
            .describe("Panels: dark panels with tiles and a bar. Clear glass: round icons floating in front of you."));
    public final EnumSetting<Place> place = add(new EnumSetting<>("place", "Surroundings", Place.WORLD)
            .describe("Your world keeps the game visible. The other two hide it; taking damage, a monster in view or walking away brings it back."));
    public final EnumSetting<Pointers> pointers = add(new EnumSetting<>("pointers", "In your hands", Pointers.CONTROLLERS)
            .describe("Shows controllers or hands with a beam to what you point at."));
    public final BoolSetting reopen = add(new BoolSetting("keep_windows", "Keep windows open", true)
            .describe("Windows of the home come back where they were when you open it again."));
    public final NumberSetting edge = add(new NumberSetting("edge", "Show world after", 3, 2, 8, 0.5).unit(" blocks")
            .describe("Walking this far from the middle of the home fades the surroundings out."));

    public VrMode() {
        super("vr_mode", "VR Mode", "A home around you with apps on glass windows. Works on a normal monitor and with a headset through Vivecraft",
                Category.PHONE, false, "quest", "oculus", "vision", "headset", "home", "browser", "google", "youtube", "cinema", "3d", "vivecraft");
        defaultKey(dev.aqua.client.module.KeybindManager.vrKey());
    }

    static VrMode get() {
        return Aqua.modules() == null ? null : Aqua.module(VrMode.class);
    }

    @Override
    protected void onEnable() {
        VrHome.enter();
    }

    @Override
    protected void onDisable() {
        VrHome.exit();
    }
}
