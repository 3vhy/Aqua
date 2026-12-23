package dev.aqua.client.donut.money;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.auction.Auction;
import dev.aqua.client.donut.money.auction.AuctionDisplay;
import dev.aqua.client.donut.money.fx.MeshView;
import dev.aqua.client.donut.money.ui.Heads;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** The auction at the top of the screen: item, countdown, current bid and who leads. */
public final class AuctionHud extends HudWidget {
    private static final float W = 610, H = 92;

    public AuctionHud() {
        super("auction_hud", "Auction Bar", "Your running auction at the top of the screen: item, countdown, bid and leader.", Icon.TIMER, true, Anchor.TOP_CENTER, 0, 64,
                "auction", "countdown", "bid", "donut");
        hide(align, accent);
    }

    @Override
    public Category category() {
        return Category.DONUT;
    }

    static float readable() {
        // HUD pixels shrink with the window; below about 780p this widget keeps its size so it stays readable.
        float px = Math.max(0.5f, mc().getWindow().getFramebufferHeight() / 1080f);
        return Math.max(1f, 0.72f / px);
    }

    private static net.minecraft.client.MinecraftClient mc() {
        return net.minecraft.client.MinecraftClient.getInstance();
    }

    @Override
    public float unitScale() {
        return readable();
    }

    @Override
    public float width(boolean preview) {
        return W;
    }

    @Override
    public float height(boolean preview) {
        return H;
    }

    @Override
    public boolean hasContent() {
        AuctionHost h = Aqua.module(AuctionHost.class);
        return h != null && h.isEnabled() && h.here();
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        AuctionHost h = Aqua.module(AuctionHost.class);
        Auction a = h == null ? null : h.auction();
        ItemStack item = a == null ? new ItemStack(Items.ELYTRA) : h.stack();
        if (a == null) {
            if (!preview) {
                return;
            }
            a = new Auction("Example item", 1_000_000, 10_000_000, 100_000, true, false, 15, 95_000, System.currentTimeMillis());
        }
        long now = System.currentTimeMillis();
        HudKit.surface(ctx, this, 0, 0, W, H, 22, alpha);
        int white = Colors.withAlpha(0xFFFFFFFF, alpha), soft = Colors.withAlpha(0xFFBFC9D6, alpha);
        float t = Aqua.ui().reducedMotion.on() ? 0.4f : (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f;
        if (alpha > 0.5f) {
            MeshView.item(ctx, item, 50, H / 2f, 58, ms -> ms.multiply(new org.joml.Quaternionf().rotateY(0.55f * (float) Math.sin(t * 1.4f))));
        }
        HudKit.text(ctx, this, AquaFont.ellipsize(a.title, 190, 18, Weight.BOLD), 96, 26, 18, Weight.BOLD, white);
        HudKit.text(ctx, this, "From " + Money.brief(a.min) + (a.max > 0 ? " to " + Money.brief(a.max) : ""), 96, 48, 14, Weight.MEDIUM, soft);
        HudKit.text(ctx, this, AquaFont.ellipsize(AuctionDisplay.stage(a, now), 190, 14, Weight.SEMIBOLD), 96, 68, 14, Weight.SEMIBOLD,
                Colors.withAlpha(Colors.lerp(AuctionDisplay.clockColor(a, now), 0xFFFFFFFF, 0.15f), alpha));
        String clock = a.open() ? Auction.clock(a.remaining(now)) : a.state == Auction.State.SOLD ? "Sold" : "Over";
        HudKit.textCentered(ctx, this, clock, 366, H / 2f, clock.length() > 5 ? 38 : 50, Weight.BOLD, Colors.withAlpha(AuctionDisplay.clockColor(a, now), alpha));
        Auction.Bid l = a.leader();
        float right = W - 22;
        if (l == null) {
            HudKit.textRight(ctx, this, "No bids yet", right, H / 2f, 16, Weight.SEMIBOLD, soft);
        } else {
            HudKit.textRight(ctx, this, Money.brief(l.amount), right, 32, 28, Weight.BOLD, Colors.withAlpha(0xFF8FF0BF, alpha));
            String n = AquaFont.ellipsize(l.player, 110, 15, Weight.SEMIBOLD);
            HudKit.textRight(ctx, this, n, right, 63, 15, Weight.SEMIBOLD, white);
            Heads.draw(ctx, l.player, right - HudKit.width(n, 15, Weight.SEMIBOLD) - 18, 63, 24, alpha);
        }
    }
}
