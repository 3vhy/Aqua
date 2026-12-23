package dev.aqua.client.donut.money.fx;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.PayEffects;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxBuffers;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;

/** Plays the payment effects one after another: the frame of light, the things in the air, the banner and the sound. */
public final class Shows {
    private Shows() {}

    /** Effects waiting their turn; when full, the smallest one waiting makes room. */
    private static final int WAITING = 5;
    private static final ArrayDeque<Show> QUEUE = new ArrayDeque<>();
    @Nullable private static Show current;
    private static long frame = -1;
    private static boolean held;

    public static void init() {
        HudElementRegistry.addFirst(Identifier.of("aqua", "money_effects"), (ctx, tick) -> {
            try {
                step();
                overlay(ctx);
            } catch (RuntimeException e) {
                fail(e);
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(c -> {
            if (current == null || MinecraftClient.getInstance().world == null) {
                return;
            }
            try {
                step();
                Show s = current;
                PayEffects m = Aqua.module(PayEffects.class);
                if (s == null || s.world == null || reduced() || m == null || !m.world.on()) {
                    return;
                }
                MinecraftClient mc = MinecraftClient.getInstance();
                var vcp = FxBuffers.provider();
                Fx fx = new Fx(c.matrices() != null ? c.matrices() : new MatrixStack(), mc.gameRenderer.getCamera(), mc.getRenderTickCounter().getTickProgress(true));
                fx.glow = vcp.getBuffer(FxLayers.GLOW);
                fx.color = vcp.getBuffer(FxLayers.COLOR);
                fx.sparks = vcp.getBuffer(FxLayers.spark());
                s.world.render(fx, vcp, s.t);
                FxBuffers.flush();
            } catch (RuntimeException e) {
                fail(e);
            }
        });
    }

    private static void fail(RuntimeException e) {
        clear();
        Problems.report("A payment effect failed", e);
    }

    static boolean reduced() {
        return Aqua.ui().reducedMotion.on();
    }

    /** Adds an effect. A preview replaces whatever preview is playing. */
    public static void play(Tier tier, String player, long amount, boolean incoming, boolean preview) {
        Show s = new Show(tier, player, amount, incoming, preview);
        MoneySound.of(tier).samples();
        if (preview) {
            QUEUE.removeIf(q -> q.preview);
            if (current == null || current.preview) {
                current = s;
                return;
            }
        }
        if (QUEUE.size() >= WAITING) {
            Show least = s;
            for (Show q : QUEUE) {
                if (q.amount < least.amount) {
                    least = q;
                }
            }
            if (least == s) {
                return;
            }
            QUEUE.remove(least);
        }
        QUEUE.addLast(s);
    }

    @Nullable
    public static Show current() {
        return current;
    }

    public static int waiting() {
        return QUEUE.size();
    }

    public static void clear() {
        QUEUE.clear();
        current = null;
        held = false;
    }

    /** Jumps to a moment and stays there (used to look at an effect closely, and by the tests). */
    public static void hold(float seconds) {
        held = seconds >= 0;
        if (held && current != null) {
            current.t = seconds;
        }
    }

    private static void step() {
        if (frame == Anim.frameId()) {
            return;
        }
        frame = Anim.frameId();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            clear();
            return;
        }
        if (current == null) {
            current = QUEUE.pollFirst();
        }
        Show s = current;
        if (s == null) {
            return;
        }
        if (!s.started) {
            s.started = true;
            PayEffects m = Aqua.module(PayEffects.class);
            if (!reduced()) {
                s.world = new ShowWorld(s, mc, m == null ? 1f : m.amount.f());
            }
            if (m != null && m.sound.on()) {
                MoneySound.of(s.tier).play(m.volume.f(), 1f);
            }
            return;
        }
        if (!held && !mc.isPaused()) {
            // Others waiting make this one hurry a little.
            s.t += Math.min(0.1f, Anim.delta()) * (1f + 0.3f * QUEUE.size());
        }
        if (s.t >= s.tier.seconds) {
            current = null;
        }
    }

    private static void overlay(DrawContext ctx) {
        Show s = current;
        if (s == null || !s.started) {
            return;
        }
        PayEffects m = Aqua.module(PayEffects.class);
        boolean still = reduced();
        if (m == null || m.edge.on()) {
            float grow = still ? 0.55f : Show.smooth(s.t / (s.tier.seconds * 0.34f)) * (0.55f + 0.45f * Show.smooth((s.tier.seconds - s.t) / 1.6f));
            EdgeFx.draw(ctx, 0, 0, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), s.tier, still ? 3f : s.t, grow,
                    s.envelope() * (still ? 0.6f : 1f) * (m == null ? 1f : m.strength.f()), s.seed);
        }
        if (m == null || m.banner.on()) {
            Banner.draw(ctx, s, m == null ? 0.12f : m.bannerY.f() / 100f, m == null || m.fullAmount.on(), still);
        }
    }
}
