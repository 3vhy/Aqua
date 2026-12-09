package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.notify.Notifications;
import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;

/**
 * Where module toggles and Aqua's messages appear: dark glass cards with an accent icon tile, a
 * title, an accent sub-line and a thin line showing the time left. Bottom centre, just above the
 * hotbar, by default; anywhere you drag it.
 */
public final class NotificationsWidget extends HudWidget {
    public NotificationsWidget() {
        super("notifications", "Notifications", "Module toggles and Aqua's messages.", Icon.TOAST, true, Anchor.BOTTOM_CENTER, 0, -6,
                "toasts", "messages", "alerts", "toggle messages");
        hide(align);
    }

    @Override
    public boolean hasContent() {
        return Aqua.notifications().cards() && Aqua.notifications().any();
    }

    @Override
    public float width(boolean preview) {
        return Notifications.CARD_W;
    }

    @Override
    public float height(boolean preview) {
        return Aqua.notifications().stackHeight(preview);
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        // Anchored to the top of the screen the newest card is at the top; elsewhere at the bottom.
        boolean up = anchor().fy > 0.25f;
        Aqua.notifications().drawStack(ctx, this, width(preview), height(preview), up, preview, alpha);
    }
}
