package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;

/** The title screen moves to the frozen lake with its tree while it is Christmas time. */
public final class WinterMenu extends Module {
    private final BoolSetting always = add(new BoolSetting("always", "All year round", false).describe("Otherwise from 1 December to 7 January"));

    public WinterMenu() {
        super("winter_menu", "Winter Menu", "The title screen's world turns to snow, with a frozen lake and a tall lit tree.", Category.CHRISTMAS, true,
                "christmas", "winter", "title", "main menu", "snow", "tree");
    }

    public static boolean on() {
        WinterMenu m = Aqua.modules().get(WinterMenu.class);
        return m != null && m.isEnabled() && (m.always.on() || Seasons.christmasTime());
    }
}
