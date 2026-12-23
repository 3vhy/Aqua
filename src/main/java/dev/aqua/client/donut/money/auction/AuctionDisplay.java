package dev.aqua.client.donut.money.auction;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.design.Paint;
import dev.aqua.client.donut.money.AuctionHost;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.fx.Banner;
import dev.aqua.client.donut.money.fx.MoneyGlass;
import dev.aqua.client.donut.money.fx.MoneyMeshes;
import dev.aqua.client.donut.money.fx.WorldLight;
import dev.aqua.client.donut.money.ui.Heads;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.render.surface.SurfaceLayers;
import dev.aqua.client.render.surface.SurfaceQueue;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxBuffers;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The auction in the world: the real item turning over a pedestal, a large countdown above it and a
 * board on each side. Drawn on this computer only; other players do not see it.
 */
public final class AuctionDisplay {
    /** Seconds after the end at which the gavel lands (its sound starts then). */
    public static final float STRIKE = 0.55f;
    private static final int GREEN = 0xFF8FF0BF, AMBER = 0xFFFFC772, RED = 0xFFFF8A7A;

    private final AuctionHost host;
    private final Board top = new Board("auction_top", 1240, 470), left = new Board("auction_left", 600, 720), right = new Board("auction_right", 600, 720);
    private boolean broken;

    /** A picture of fixed size in real pixels, drawn again only when what it shows changes. */
    private static final class Board {
        private final int w, h;
        private final GuiSurface surface;
        private String shown = "";

        private Board(String name, int w, int h) {
            this.w = w;
            this.h = h;
            surface = new GuiSurface(name, w, h, 1);
        }

        private void draw(String key, Consumer<DrawContext> content) {
            // One unit is one pixel whatever the interface scale, so the text is made at its exact size.
            int f = Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
            String k = f + "|" + key;
            if (k.equals(shown)) {
                return;
            }
            shown = k;
            surface.resize((w + f - 1) / f, (h + f - 1) / f, f);
            surface.draw(ctx -> {
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().scale(1f / f, 1f / f);
                content.accept(ctx);
                ctx.getMatrices().popMatrix();
            });
        }
    }

    private AuctionDisplay(AuctionHost host) {
        this.host = host;
    }

    public static void init(AuctionHost host) {
        AuctionDisplay d = new AuctionDisplay(host);
        SurfaceQueue.beforeWorld("auction_boards", d::boards);
        WorldRenderEvents.BEFORE_ENTITIES.register(c -> d.guard(c, d::item));
        WorldRenderEvents.AFTER_ENTITIES.register(c -> d.guard(c, d::world));
    }

    private void guard(WorldRenderContext c, Consumer<WorldRenderContext> work) {
        if (broken || !visible()) {
            return;
        }
        try {
            work.accept(c);
        } catch (RuntimeException e) {
            broken = true;
            Problems.report("The auction display failed and is hidden until restart", e);
        }
    }

    /** Whether the display is standing in the world you are in, close enough to matter. */
    public boolean visible() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Auction a = host.auction();
        return a != null && host.isEnabled() && host.display.on() && mc.world != null && host.here()
                && mc.world.getRegistryKey().getValue().toString().equals(a.world)
                && mc.gameRenderer.getCamera().getCameraPos().squaredDistanceTo(a.place[0], a.place[1], a.place[2]) < 96 * 96;
    }

    private static float time() {
        return (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f;
    }

    private static boolean still() {
        return Aqua.ui().reducedMotion.on();
    }

    private float bob() {
        return still() ? 0 : 0.06f * (float) Math.sin(time() * 1.5f);
    }

    // ------------------------------------------------------------------ the item

    private void item(WorldRenderContext c) {
        ItemStack stack = host.stack();
        Auction a = host.auction();
        if (stack.isEmpty() || c.commandQueue() == null || c.matrices() == null) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        ItemRenderState st = new ItemRenderState();
        mc.getItemModelManager().clearAndUpdate(st, stack, ItemDisplayContext.NONE, mc.world, null, 0);
        float k = host.size.f(), s = (st.isSideLit() ? 0.92f : 1.25f) * k;
        MatrixStack ms = c.matrices();
        ms.push();
        ms.translate(a.place[0] - cam.x, a.place[1] + (1.5 + bob()) * k - cam.y, a.place[2] - cam.z);
        ms.multiply(new Quaternionf().rotateY(facing(cam) + (still() ? 0.5f : Banner.spin(time() * 1.1f))));
        ms.scale(s, s, s);
        st.render(ms, c.commandQueue(), 0xF000F0, OverlayTexture.DEFAULT_UV, 0);
        ms.pop();
    }

    /** The turn around the vertical axis that faces the camera. */
    private float facing(Vec3d cam) {
        double[] p = host.auction().place;
        return (float) Math.atan2(cam.x - p[0], cam.z - p[2]);
    }

    // ------------------------------------------------------------------ pedestal, light, boards, finale

    private void world(WorldRenderContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Auction a = host.auction();
        var vcp = FxBuffers.provider();
        MatrixStack ms = c.matrices() != null ? c.matrices() : new MatrixStack();
        Fx fx = new Fx(ms, mc.gameRenderer.getCamera(), mc.getRenderTickCounter().getTickProgress(true));
        VertexConsumer solid = vcp.getBuffer(FxLayers.SOLID);
        fx.glow = vcp.getBuffer(FxLayers.GLOW);
        fx.color = vcp.getBuffer(FxLayers.COLOR);
        fx.sparks = vcp.getBuffer(FxLayers.spark());
        float k = host.size.f(), t = still() ? 0 : time(), f = host.finale();
        double x = a.place[0], y = a.place[1], z = a.place[2];
        boolean sold = a.state == Auction.State.SOLD;
        int glow = sold ? 0xFFFFD37A : a.remaining(System.currentTimeMillis()) < 10_000 && a.state == Auction.State.RUNNING ? 0xFFFF9A5C : 0xFFBFE0FF;

        solid(ms, fx.cam, x, y, z, 1.35f * k, new Quaternionf(), solid, m -> MoneyMeshes.PEDESTAL.draw(m));
        double iy = y + (1.5 + bob()) * k;
        solid(ms, fx.cam, x, iy, z, 1.12f * k, new Quaternionf().rotateY(t * 0.5f).rotateX(1.25f), solid, m -> MoneyMeshes.THIN_RING.draw(m));
        solid(ms, fx.cam, x, iy, z, 0.80f * k, new Quaternionf().rotateY(-t * 0.35f).rotateX(1.85f).rotateZ(0.3f), solid, m -> MoneyMeshes.HALO.draw(m));
        WorldLight.shaft(fx, x, y + 0.36 * k, z, 0.78f * k, 3.0f * k, glow, 0.30f);
        WorldLight.shaft(fx, x, y + 0.36 * k, z, 0.30f * k, 2.4f * k, 0xFFFFF2D8, 0.24f);
        fx.spark(x, iy, z, 0.9f * k, Colors.withAlpha(glow, 0.16f));
        for (int i = 0; i < 26; i++) {
            float q = (t * 0.22f + WorldLight.hash(i, 1)) % 1f, ang = WorldLight.hash(i, 2) * 6.28f + t * 0.4f, r = (0.35f + 0.75f * WorldLight.hash(i, 3)) * k;
            fx.spark(x + Math.cos(ang) * r, y + (0.4 + q * 2.4) * k, z + Math.sin(ang) * r, 0.03f * k, Colors.withAlpha(glow, 0.75f * (float) Math.sin(q * Math.PI)));
        }

        // The boards face you: right is your right, whichever side you stand on.
        float yaw = facing(fx.cam);
        Vec3d r = new Vec3d(Math.cos(yaw), 0, -Math.sin(yaw)), fwd = new Vec3d(Math.sin(yaw), 0, Math.cos(yaw));
        quad(fx, vcp.getBuffer(SurfaceLayers.of(top.surface.texture())), top, new Vec3d(x, y + 3.42 * k, z), yaw, 3.9f * k);
        quad(fx, vcp.getBuffer(SurfaceLayers.of(left.surface.texture())), left, new Vec3d(x, y + 1.55 * k, z).add(r.multiply(-2.05 * k)).add(fwd.multiply(0.25 * k)), yaw + 0.32f, 1.78f * k);
        quad(fx, vcp.getBuffer(SurfaceLayers.of(right.surface.texture())), right, new Vec3d(x, y + 1.55 * k, z).add(r.multiply(2.05 * k)).add(fwd.multiply(0.25 * k)), yaw - 0.32f, 1.78f * k);

        if (sold && f >= 0 && f < 9) {
            finale(fx, ms, solid, f, x, y, z, k, r, fwd, yaw);
        }
        FxBuffers.flush();
    }

    private static void solid(MatrixStack ms, Vec3d cam, double x, double y, double z, float scale, Quaternionf turn, VertexConsumer vc, Consumer<Mesh> draw) {
        float s = scale / 16f;
        ms.push();
        ms.translate(x - cam.x, y - cam.y, z - cam.z);
        ms.multiply(turn);
        ms.scale(-s, -s, s);
        draw.accept(new Mesh(ms.peek(), vc, 1f));
        ms.pop();
    }

    private static void quad(Fx fx, VertexConsumer vc, Board b, Vec3d at, float yaw, float width) {
        if (!b.surface.ready()) {
            return;
        }
        float hw = width / 2f, hh = hw * b.h / b.w, rx = (float) Math.cos(yaw) * hw, rz = -(float) Math.sin(yaw) * hw;
        float x = (float) (at.x - fx.cam.x), y = (float) (at.y - fx.cam.y), z = (float) (at.z - fx.cam.z);
        Matrix4f e = fx.matrices.peek().getPositionMatrix();
        vc.vertex(e, x - rx, y + hh, z - rz).texture(0, 1).color(-1);
        vc.vertex(e, x - rx, y - hh, z - rz).texture(0, 0).color(-1);
        vc.vertex(e, x + rx, y - hh, z + rz).texture(1, 0).color(-1);
        vc.vertex(e, x + rx, y + hh, z + rz).texture(1, 1).color(-1);
    }

    /** The gavel falls twice, then confetti. */
    private void finale(Fx fx, MatrixStack ms, VertexConsumer solid, float f, double x, double y, double z, float k, Vec3d r, Vec3d fwd, float yaw) {
        float in = Math.min(1, f / 0.35f) * Math.min(1, Math.max(0, (6.5f - f) / 0.6f));
        // Raised, down at STRIKE, up a little, down again 0.3 s later, then resting.
        float a;
        if (f < STRIKE) {
            float q = f / STRIKE;
            a = 62 * (1 - q * q * q);
        } else if (f < STRIKE + 0.3f) {
            a = 30 * (float) Math.sin((f - STRIKE) / 0.3f * Math.PI);
        } else {
            a = 0;
        }
        Vec3d g = new Vec3d(x, y, z).add(r.multiply(0.55 * k)).add(fwd.multiply(1.25 * k));
        float angle = a;
        solid(ms, fx.cam, g.x, g.y + 0.14 * k, g.z, 0.85f * k * in, new Quaternionf().rotateY(yaw), solid, m -> {
            MoneyMeshes.BLOCK.draw(m);
            // The handle is held at its far end; the head swings.
            MoneyMeshes.GAVEL.draw(m.rotatedZ(angle, 15, -4.4f).moved(0, -4.4f, 0));
        });
        if (still()) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            float w = f - STRIKE - i * 0.3f;
            if (w > 0 && w < 1.2f) {
                float q = w / 1.2f, rad = 0.4f + 5f * (1 - (1 - q) * (1 - q));
                fx.ring(fx.glow, x, y + 0.06, z, rad * k, 0.22f * k, Colors.withAlpha(0xFFFFD37A, 0.55f * (1 - q)), 48);
            }
        }
        float c = f - STRIKE;
        int n = Math.round(190 * Math.min(1f, Aqua.ui().particleBudget()));
        int[] cols = {0xFFFFC94D, 0xFF6FD3FF, 0xFFFF7FA8, 0xFF9CF0B8, 0xFFFFFFFF, 0xFFB79BFF};
        Matrix4f m = ms.peek().getPositionMatrix();
        for (int i = 0; i < n; i++) {
            float q = c - 0.5f * WorldLight.hash(i, 7), life = 5.5f;
            if (q <= 0 || q > life) {
                continue;
            }
            // Thrown up, slowed by the air, then drifting down.
            float ang = WorldLight.hash(i, 1) * 6.283f, v = 1.2f + 2.6f * WorldLight.hash(i, 2), push = (1 - (float) Math.exp(-2.2f * q)) / 2.2f;
            float rise = (7.5f + 4 * WorldLight.hash(i, 3)) * push - 0.75f * q * Math.min(q, 1.6f) - 0.55f * Math.max(0, q - 1.6f);
            double px = x + Math.cos(ang) * v * push * 2.2f * k + 0.12 * Math.sin(q * 3 + i), py = y + (0.8 + rise) * k, pz = z + Math.sin(ang) * v * push * 2.2f * k + 0.12 * Math.cos(q * 2.6 + i);
            if (py < y + 0.03) {
                py = y + 0.03;
            }
            float alpha = Math.min(1, (life - q) / 0.8f), flip = (float) Math.cos(q * (5 + 5 * WorldLight.hash(i, 4)) + i), turn = q * 2 + i;
            float hw = 0.05f * k, hh = 0.085f * k * Math.max(0.15f, Math.abs(flip));
            float cs = (float) Math.cos(turn), sn = (float) Math.sin(turn);
            float ax = (fx.right.x * cs + fx.up.x * sn) * hw, ay = (fx.right.y * cs + fx.up.y * sn) * hw, az = (fx.right.z * cs + fx.up.z * sn) * hw;
            float bx = (fx.up.x * cs - fx.right.x * sn) * hh, by = (fx.up.y * cs - fx.right.y * sn) * hh, bz = (fx.up.z * cs - fx.right.z * sn) * hh;
            float ox = (float) (px - fx.cam.x), oy = (float) (py - fx.cam.y), oz = (float) (pz - fx.cam.z);
            int col = Colors.withAlpha(flip > 0 ? cols[i % cols.length] : Colors.darken(cols[i % cols.length], 0.22f), alpha);
            fx.color.vertex(m, ox - ax - bx, oy - ay - by, oz - az - bz).color(col);
            fx.color.vertex(m, ox - ax + bx, oy - ay + by, oz - az + bz).color(col);
            fx.color.vertex(m, ox + ax + bx, oy + ay + by, oz + az + bz).color(col);
            fx.color.vertex(m, ox + ax - bx, oy + ay - by, oz + az - bz).color(col);
        }
    }

    // ------------------------------------------------------------------ what the boards say

    /** "Going once" and so on, for the last moments with a leading bid. */
    public static String stage(Auction a, long now) {
        if (a.state == Auction.State.PAUSED) {
            return a.away ? "Paused while you were away" : "Paused";
        }
        if (a.state != Auction.State.RUNNING) {
            return a.state == Auction.State.SOLD ? "Sold" : a.state == Auction.State.UNSOLD ? "No bids" : "Cancelled";
        }
        long left = a.remaining(now);
        return a.leader() == null ? left <= 10_000 ? "Last chance to bid" : "Waiting for the first bid"
                : left <= 5_000 ? "Going twice" : left <= 10_000 ? "Going once" : "Next bid from " + Money.brief(a.next());
    }

    public static int clockColor(Auction a, long now) {
        long left = a.remaining(now);
        return a.state != Auction.State.RUNNING ? 0xFFC9D3E0 : left <= 5_000 ? RED : left <= 10_000 ? AMBER : 0xFFFFFFFF;
    }

    private void boards() {
        if (broken || !visible()) {
            return;
        }
        Auction a = host.auction();
        long now = System.currentTimeMillis();
        String clock = Auction.clock(a.remaining(now)), stage = stage(a, now);
        // Heads load a moment later than names, so boards look again every two seconds.
        String rev = a.title + "|" + a.min + "|" + a.revision() + "|" + a.bids.size() + "|" + a.state + "|" + now / 2000;
        top.draw(rev + clock + stage, ctx -> top(ctx, a, clock, stage, clockColor(a, now)));
        left.draw(rev, ctx -> left(ctx, a));
        right.draw(rev, ctx -> right(ctx, a));
    }

    private static void top(DrawContext ctx, Auction a, String clock, String stage, int color) {
        MoneyGlass.panel(ctx, 6, 6, 1228, 458, 64, 1f, 0.5f);
        Auction.Bid l = a.leader();
        if (a.state == Auction.State.SOLD && l != null) {
            Paint.gradientV(ctx, 6, 6, 1228, 458, 64, 0x26FFD37A, 0x00FFD37A);
            R2D.textCentered(ctx, AquaFont.ellipsize(a.title, 1120, 54, Weight.SEMIBOLD), 620, 74, 54, Weight.SEMIBOLD, 0xFFE8EDF5);
            R2D.textCentered(ctx, "Sold", 620, 214, 190, Weight.BOLD, 0xFFFFD98C);
            String s = l.player + "  " + Money.brief(l.amount);
            float tw = AquaFont.width(s, 70, Weight.BOLD);
            Heads.draw(ctx, l.player, 620 - tw / 2f - 12, 382, 84, 1f);
            R2D.textMid(ctx, s, 620 - tw / 2f + 48, 382, 70, Weight.BOLD, 0xFFFFFFFF);
            return;
        }
        R2D.textCentered(ctx, AquaFont.ellipsize(a.title, 1120, 64, Weight.BOLD), 620, 78, 64, Weight.BOLD, 0xFFFFFFFF);
        R2D.textCentered(ctx, clock, 620, 240, clock.length() > 5 ? 200 : 236, Weight.BOLD, color);
        R2D.textCentered(ctx, stage, 620, 402, 46, Weight.SEMIBOLD, color == 0xFFFFFFFF ? 0xFFC9D3E0 : color);
    }

    private static void fact(DrawContext ctx, String label, String value, float y, float size, int color) {
        R2D.textMid(ctx, label, 48, y, 34, Weight.MEDIUM, 0xFFB6C1D0);
        R2D.textRight(ctx, value, 552, y, size, Weight.BOLD, color);
    }

    private static void left(DrawContext ctx, Auction a) {
        MoneyGlass.panel(ctx, 6, 6, 588, 708, 52, 1f, 0.5f);
        fact(ctx, "Minimum", Money.brief(a.min), 76, 50, 0xFFFFFFFF);
        fact(ctx, "Maximum", a.max > 0 ? Money.brief(a.max) : "None", 152, 50, a.max > 0 ? 0xFFFFFFFF : 0xFFB6C1D0);
        fact(ctx, "Bid step", Money.brief(a.step), 226, 40, 0xFFE8EDF5);
        Paint.fill(ctx, 48, 276, 504, 2, 1, 0x2EFFFFFF);
        Auction.Bid l = a.leader();
        R2D.textMid(ctx, a.state == Auction.State.SOLD ? "Winning bid" : "Current bid", 48, 330, 34, Weight.MEDIUM, 0xFFB6C1D0);
        if (l == null) {
            R2D.textMid(ctx, "None yet", 48, 420, 72, Weight.BOLD, 0xFFE8EDF5);
            R2D.textMid(ctx, "Be the first", 48, 500, 36, Weight.MEDIUM, 0xFFB6C1D0);
            return;
        }
        R2D.textMid(ctx, Money.brief(l.amount), 46, 424, 108, Weight.BOLD, GREEN);
        Heads.draw(ctx, l.player, 100, 584, 104, 1f);
        R2D.textMid(ctx, AquaFont.ellipsize(l.player, 380, 46, Weight.BOLD), 172, 564, 46, Weight.BOLD, 0xFFFFFFFF);
        R2D.textMid(ctx, l.source == Auction.Source.PAYMENT ? "Paid" : l.source == Auction.Source.CHAT ? "Chat bid, not paid" : "Added by hand", 172, 618, 32, Weight.MEDIUM,
                l.source == Auction.Source.PAYMENT ? GREEN : AMBER);
    }

    private static void right(DrawContext ctx, Auction a) {
        MoneyGlass.panel(ctx, 6, 6, 588, 708, 52, 1f, 0.5f);
        List<Auction.Bid> good = new ArrayList<>();
        for (int i = a.bids.size() - 1; i >= 0; i--) {
            Auction.Status s = a.bids.get(i).status;
            if (s == Auction.Status.LEADING || s == Auction.Status.OUTBID || s == Auction.Status.RAISED) {
                good.add(a.bids.get(i));
            }
        }
        R2D.textMid(ctx, "Bids", 48, 76, 50, Weight.BOLD, 0xFFFFFFFF);
        R2D.textRight(ctx, Integer.toString(good.size()), 552, 76, 50, Weight.BOLD, 0xFFB6C1D0);
        if (good.isEmpty()) {
            R2D.textMid(ctx, "Bids appear here", 48, 170, 34, Weight.MEDIUM, 0xFFB6C1D0);
        }
        for (int i = 0; i < Math.min(6, good.size()); i++) {
            Auction.Bid b = good.get(i);
            float y = 166 + i * 94, fade = i == 0 ? 1f : 0.82f - i * 0.07f;
            if (i == 0) {
                Paint.fill(ctx, 30, y - 42, 540, 84, 26, 0x1FFFFFFF);
            }
            Heads.draw(ctx, b.player, 80, y, 60, fade);
            R2D.textMid(ctx, AquaFont.ellipsize(b.player, 250, 36, Weight.SEMIBOLD), 126, y, 36, Weight.SEMIBOLD, Colors.withAlpha(0xFFFFFFFF, fade));
            R2D.textRight(ctx, Money.brief(b.amount), 552, y, 42, Weight.BOLD, Colors.withAlpha(i == 0 ? GREEN : 0xFFFFFFFF, fade));
        }
    }
}
