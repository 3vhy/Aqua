package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.module.qol.NameProtect;
import dev.aqua.client.render.Icon;

/** Your player name (your alias while Name Protect is on). */
public final class AccountWidget extends RowWidget {
    public AccountWidget() {
        super("account", "Account", "Shows your player name.", Icon.USER, false, Anchor.TOP_LEFT, 10, 280, "username", "name");
    }

    @Override
    protected String caption() {
        return "Playing as";
    }

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        String name = mc.getSession() != null ? mc.getSession().getUsername() : "Player";
        NameProtect np = Aqua.modules().get(NameProtect.class);
        if (np != null && np.isEnabled()) {
            name = np.alias();
        }
        r.icon(Icon.USER).value(name);
    }
}
