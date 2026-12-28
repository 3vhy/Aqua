package dev.aqua.client.hud.editor;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.hud.widgets.EffectsWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Icon;

import java.util.List;

/** Ready-made HUDs: which elements are on, their size and where they stand. Colours and glass stay as they are. */
public enum HudPreset {
    CLEAN("Clean", "Everything at a glance, as Aqua comes", Icon.SPARKLE, RowWidget.Size.STANDARD,
            "watermark", "performance", "position", "clock", "memory", "effects", "compass", "module_list", "music_card", "notifications", "scoreboard",
            "target_hud", "held_item"),
    PVP("PvP", "Keys, clicks, ping, armour and your supplies", Icon.SWORD, RowWidget.Size.STANDARD,
            "performance", "network", "cps", "effects", "armor", "keystrokes", "item_counter", "target_hud", "notifications", "scoreboard"),
    STREAMER("Streamer", "Big and tidy; no coordinates or server address", Icon.MONITOR, RowWidget.Size.EXPANDED,
            "watermark", "performance", "session_timer", "clock", "keystrokes", "music_card", "notifications", "scoreboard", "effects"),
    MINIMAL("Minimal", "Only FPS and ping, as small as they get", Icon.MIST, RowWidget.Size.COMPACT,
            "performance", "network", "effects", "notifications", "scoreboard");

    final String title;
    final String line;
    final Icon icon;
    private final RowWidget.Size size;
    private final List<String> on;

    HudPreset(String title, String line, Icon icon, RowWidget.Size size, String... on) {
        this.title = title;
        this.line = line;
        this.icon = icon;
        this.size = size;
        this.on = List.of(on);
    }

    public List<String> elements() {
        return on;
    }

    /** Switches the elements on or off, resets where they stand and arranges them. */
    public void apply() {
        for (HudWidget w : Aqua.hud().widgets()) {
            w.resetLayout();
            boolean want = on.contains(w.id());
            if (w.isEnabled() != want) {
                w.setEnabled(want, false);
            }
            if (w instanceof RowWidget r) {
                r.size.set(size);
            }
        }
        if (Aqua.modules().byId("effects") instanceof EffectsWidget e) {
            e.style.set(this == MINIMAL ? EffectsWidget.Style.COMPACT : EffectsWidget.Style.PANEL);
        }
        Module armor = Aqua.modules().byId("armor");
        if (this == PVP && armor instanceof HudWidget a) {
            // Above the item counter, beside the keys.
            a.setLayout(Anchor.BOTTOM_RIGHT, -12, -12);
        }
        HudEditorScreen.autoArrange();
    }
}
