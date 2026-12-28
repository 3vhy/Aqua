package dev.aqua.client.notify;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.hud.widgets.IslandWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.theme.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Toast notifications rendered either in the HUD Island (Fern style) or as stacked cards. */
public final class Notifications {
    private static final int MAX = 5;
    private final List<Notification> active = new ArrayList<>();

    public void push(Notification n) {
        if (Aqua.ui().notificationStyle.get() == UiSettings.NotificationStyle.OFF) {
            return;
        }
        active.add(0, n);
        while (active.size() > MAX) {
            active.remove(active.size() - 1);
        }
    }

    public void info(String title, String message) {
        push(new Notification(title, message, Icon.INFO, Notification.Kind.INFO, 3500, null, 1f));
    }

    public void success(String title, String message) {
        push(new Notification(title, message, Icon.CHECK, Notification.Kind.SUCCESS, 3500, null, 1f));
    }

    public void warn(String title, String message) {
        push(new Notification(title, message, Icon.INFO, Notification.Kind.WARNING, 6000, null, 1f));
    }

    public void image(String title, String message, @Nullable Identifier thumb, float aspect) {
        push(new Notification(title, message, Icon.CAMERA, Notification.Kind.SUCCESS, 5000, thumb, aspect));
    }

    public void moduleToggled(Module m) {
        if (!Aqua.ui().toggleNotifications.on() || !m.toggleMessage()) {
            return;
        }
        // Collapse rapid toggles of the same module into the newest state.
        active.removeIf(n -> (n.kind == Notification.Kind.ENABLED || n.kind == Notification.Kind.DISABLED) && n.title.equals(m.name()));
        boolean on = m.isEnabled();
        push(new Notification(m.name(), on ? "enabled" : "disabled", Icon.POWER,
                on ? Notification.Kind.ENABLED : Notification.Kind.DISABLED, 1800, null, 1f));
    }

    /** Newest live notification (used by the Island). */
    @Nullable
    public Notification current() {
        cleanup();
        for (Notification n : active) {
            if (!n.closing()) {
                return n;
            }
        }
        return null;
    }

    private void cleanup() {
        Iterator<Notification> it = active.iterator();
        while (it.hasNext()) {
            if (it.next().expired()) {
                it.remove();
            }
        }
    }

    public static int dotColor(Notification n, Theme t) {
        return switch (n.kind) {
            case ENABLED, SUCCESS -> 0xFF3DDC84;
            case DISABLED -> 0xFFFF5C5C;
            case WARNING -> 0xFFFFB547;
            case INFO -> t.accent();
        };
    }

    /** True while there is at least one notification on screen. */
    public boolean any() {
        cleanup();
        return !active.isEmpty();
    }

    /** Whether notifications are shown as cards (not off, and not in the Island). */
    public boolean cards() {
        UiSettings.NotificationStyle style = Aqua.ui().notificationStyle.get();
        if (style == UiSettings.NotificationStyle.OFF) {
            return false;
        }
        IslandWidget island = Aqua.modules().get(IslandWidget.class);
        return !(style == UiSettings.NotificationStyle.ISLAND && island != null && island.isEnabled());
    }

    // ------------------------------------------------------------------ cards (HUD pixels)

    public static final float CARD_W = 290f;
    public static final float CARD_H = 58f;
    private static final float GAP = 6f;
    private static final int MAX_SHOWN = 3;

    private static float cardHeight(Notification n) {
        return n.thumbnail != null ? CARD_H + Math.min(120, (CARD_W - 20) / Math.max(0.5f, n.thumbAspect)) + 8 : CARD_H;
    }

    /** Height of the stack of cards right now (for the Notifications element's size). */
    public float stackHeight(boolean preview) {
        cleanup();
        if (active.isEmpty()) {
            return preview ? CARD_H : CARD_H;
        }
        float h = 0;
        int i = 0;
        for (Notification n : active) {
            if (i++ >= MAX_SHOWN) {
                break;
            }
            h += (cardHeight(n) + GAP) * Anim.clamp01(n.appear() * 1.2f);
        }
        return Math.max(CARD_H, h - GAP);
    }

    private static final Notification SAMPLE = new Notification("Ambience", "Enabled", Icon.POWER, Notification.Kind.ENABLED,
            Long.MAX_VALUE / 4, null, 1f);

    /**
     * Draws the stack of cards inside a box {@code w} by {@code h}: the newest at the bottom with
     * older ones above it ({@code up}), or the newest at the top. {@code owner} gives the accent
     * and shadow settings (null on menus). The editor's {@code preview} shows a sample card.
     */
    public void drawStack(DrawContext ctx, @Nullable dev.aqua.client.hud.HudWidget owner, float w, float h, boolean up,
                          boolean preview, float alpha) {
        cleanup();
        if (active.isEmpty()) {
            if (preview) {
                SAMPLE.appear.snap(1f);
                card(ctx, owner, SAMPLE, (w - CARD_W) / 2f, 0, 0.35f, alpha);
            }
            return;
        }
        float cursor = up ? h : 0;
        int i = 0;
        for (Notification n : active) {
            if (i++ >= MAX_SHOWN) {
                break;
            }
            float a = n.appear();
            float ch = cardHeight(n);
            float target = up ? cursor - ch : cursor;
            if (!n.placed) {
                n.slot.snap(target + (up ? 14 : -14));
                n.placed = true;
            }
            n.slot.target(target);
            float y = n.slot.get();
            float step = (ch + GAP) * Anim.clamp01(a * 1.2f);
            cursor += up ? -step : step;
            if (a * alpha < 0.015f) {
                continue;
            }
            card(ctx, owner, n, (w - CARD_W) / 2f, y, n.progress(), a * alpha);
        }
    }

    /** One card: glass, accent icon tile, title, accent sub-line and a thin lifetime bar. */
    private static void card(DrawContext ctx, @Nullable dev.aqua.client.hud.HudWidget owner, Notification n, float x, float y,
                             float progress, float a) {
        Theme t = Aqua.theme();
        float w = CARD_W;
        float h = cardHeight(n);
        boolean bg = owner == null || owner.showBackground();
        if (bg) {
            if (owner != null) {
                dev.aqua.client.hud.HudKit.surface(ctx, owner, x, y, w, h, dev.aqua.client.hud.HudKit.CARD_R, a);
            } else {
                dev.aqua.client.hud.HudKit.glass(ctx, x, y, w, h, dev.aqua.client.hud.HudKit.CARD_R, a, 0.7f, 1f);
            }
        }
        int tone = switch (n.kind) {
            case WARNING -> 0xFFFFB547;
            case DISABLED -> dev.aqua.client.design.Tokens.textSecondary();
            default -> owner != null ? owner.accentColor() : dev.aqua.client.design.Tokens.accent();
        };
        float tile = 36;
        float ty = y + (CARD_H - tile) / 2f;
        dev.aqua.client.hud.HudKit.tile(ctx, n.icon, x + 11, ty, tile, tone, a);
        float tx = x + 11 + tile + 12;
        float maxW = w - (tx - x) - 12;
        dev.aqua.client.hud.HudKit.text(ctx, owner, AquaFont.ellipsize(n.title, maxW, 16f, AquaFont.Weight.SEMIBOLD), tx, y + 20, 16f,
                AquaFont.Weight.SEMIBOLD, Colors.withAlpha(dev.aqua.client.design.Tokens.textPrimary(), a));
        String sub = n.message.isEmpty() ? "" : Character.toUpperCase(n.message.charAt(0)) + n.message.substring(1);
        dev.aqua.client.hud.HudKit.text(ctx, owner, AquaFont.ellipsize(sub, maxW, 13f, AquaFont.Weight.MEDIUM), tx, y + 38, 13f,
                AquaFont.Weight.MEDIUM, Colors.withAlpha(n.kind == Notification.Kind.DISABLED ? dev.aqua.client.hud.HudKit.muted() : tone, a));
        if (n.thumbnail != null) {
            float tw = w - 20;
            float th = h - CARD_H - 8;
            R2D.texture(ctx, n.thumbnail, x + 10, y + CARD_H, tw, th, Colors.withAlpha(0xFFFFFF, Math.round(a * 255)));
        }
        // Time left, as a thin line along the bottom.
        float p = 1f - Math.max(0f, Math.min(1f, progress));
        float lw = (w - 24) * p;
        if (n.kind == Notification.Kind.WARNING || n.kind == Notification.Kind.DISABLED || owner != null && !owner.accented()) {
            dev.aqua.client.design.Paint.fill(ctx, x + 12, y + h - 4.5f, lw, 2f, 1f, Colors.withAlpha(tone, 0.85f * a));
        } else if (lw > 1f) {
            dev.aqua.client.design.Paint.gradientH(ctx, x + 12, y + h - 4.5f, lw, 2f, 1f,
                    Colors.withAlpha(dev.aqua.client.design.Tokens.gradientStart(), a), Colors.withAlpha(dev.aqua.client.design.Tokens.gradientEnd(), a));
        }
    }

    /**
     * Draws notifications where no HUD element does: on menus without a world (title screen). In
     * game the Notifications HUD element shows them.
     */
    public void render(DrawContext ctx) {
        cleanup();
        if (active.isEmpty() || !cards()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) {
            return;
        }
        dev.aqua.client.hud.HudManager.push(ctx);
        float sw = dev.aqua.client.hud.HudManager.screenW();
        float sh = dev.aqua.client.hud.HudManager.screenH();
        float h = stackHeight(false);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(sw - CARD_W - 16, sh - 16 - h);
        drawStack(ctx, null, CARD_W, h, true, false, 1f);
        ctx.getMatrices().popMatrix();
        dev.aqua.client.hud.HudManager.pop(ctx);
    }
}
