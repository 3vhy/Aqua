package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.module.Module;
import dev.aqua.client.music.MusicModule;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.Setting;

/** The music player as an app: cover, transport, lyrics, library, and its options. */
final class MusicPage implements Page {
    private final MenuScreen menu;
    private final Rows rows = new Rows("musicpage.");
    private final Groups groups = new Groups();

    MusicPage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String title() {
        return "Music";
    }

    @Override
    public boolean back() {
        return rows.back();
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        Module m = Aqua.modules().get(MusicModule.class);
        if (m == null) {
            return right;
        }
        right -= 34;
        if (Skin.toolButton(g, "music.settings", right, cy, Icon.SLIDERS, "Module page", false)) {
            menu.openSettings(m);
        }
        right -= Tokens.TOGGLE_W + 12;
        if (Controls.toggle(g, "music.on", right, cy - Tokens.TOGGLE_H / 2f, m.isEnabled()) != m.isEnabled()) {
            ModulesPage.toggle(m);
        }
        return right;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        MusicModule m = Aqua.modules().get(MusicModule.class);
        if (m == null) {
            Type.ROW.drawCentered(g.ctx, "Music is not part of this build", x + w / 2f, y + 60, Colors.withAlpha(Tokens.textSecondary(), g.alpha));
            return y + 120;
        }
        float cw = Math.min(w, 860);
        x += (w - cw) / 2f;
        y = MusicPanel.render(g, "musicpage.", x, y, cw, g.alpha) + Groups.GAP;
        return groups.draw(g, "options", "Options", x, y, cw, (gg, px, py, pw) -> {
            for (Setting<?> s : m.settings()) {
                if (s.isVisible()) {
                    py = rows.setting(gg, s, px, py, pw, gg.alpha);
                }
            }
            return py;
        });
    }
}
