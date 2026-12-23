package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Icon;

/** The address of the server you're playing on (hidden by Streamer Mode). */
public final class ServerAddressWidget extends RowWidget {
    public ServerAddressWidget() {
        super("server_address", "Server Address", "The server you're playing on.", Icon.SERVER, false, Anchor.TOP_LEFT, 10, 214,
                "server", "address", "ip");
    }

    @Override
    protected String caption() {
        return "Server";
    }

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        r.icon(Icon.SERVER).value(HudData.server(preview));
    }

    @Override
    public boolean hasContent() {
        return mc.world != null;
    }
}
