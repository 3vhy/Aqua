package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;

/** The address of the server you're playing on (hidden by Streamer Mode). */
public final class ServerAddressWidget extends HudWidget {
    public ServerAddressWidget() {
        super("server_address", "Server Address", "The server you're playing on.", Icon.SERVER, false, Anchor.TOP_LEFT, 10, 214,
                "server", "address", "ip");
        hide(align);
    }

    private HudKit.Row row(boolean preview) {
        return HudKit.row(this).icon(Icon.SERVER).value(HudData.server(preview));
    }

    @Override
    public boolean hasContent() {
        return mc.world != null;
    }

    @Override
    public float width(boolean preview) {
        return row(preview).width();
    }

    @Override
    public float height(boolean preview) {
        return HudKit.PILL_H;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        row(preview).draw(ctx, 0, 0, true, alpha);
    }
}
