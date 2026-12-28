package dev.aqua.client;

import dev.aqua.client.cosmetic.CosmeticFeature;
import dev.aqua.client.hud.widgets.EffectsWidget;
import dev.aqua.client.hud.widgets.ScoreboardWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.cosmetic.HitParticles;
import dev.aqua.client.module.cosmetic.PopEffect;
import dev.aqua.client.module.cosmetic.WorldJoinEffect;
import dev.aqua.client.module.perf.EffectBudget;
import dev.aqua.client.module.visual.BlockOutline;
import dev.aqua.client.module.visual.CustomCrosshair;
import dev.aqua.client.module.visual.CustomFog;
import dev.aqua.client.module.visual.CustomSky;
import dev.aqua.client.module.visual.TimeChanger;
import dev.aqua.client.module.visual.WeatherChanger;
import dev.aqua.client.module.visual.WorldTint;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxBuffers;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.Particles;
import dev.aqua.client.render.world.WorldEffect;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;

/** Glue between Fabric events / mixins and Aqua features. */
public final class Hooks {
    /** True while ClientWorld advances its stored time (see ClientWorldMixin). */
    public static volatile boolean inTimeTick;

    private Hooks() {}

    /** The custom hotbar while it is drawn for this player, or null. */
    /** How far chat moves up to stay clear of the custom hotbar. */
    public static int chatLift(float chatWidth) {
        dev.aqua.client.hud.hotbar.CustomHotbar h = hotbar();
        return h == null ? 0 : h.chatLift(MinecraftClient.getInstance().player, chatWidth);
    }

    private static dev.aqua.client.hud.hotbar.CustomHotbar hotbar() {
        dev.aqua.client.hud.hotbar.CustomHotbar h = Aqua.modules() == null ? null
                : Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class);
        return h != null && h.active(MinecraftClient.getInstance().player) ? h : null;
    }

    /** How far the bars above the hotbar are raised: the custom hotbar's lift while it is drawn. */
    public static float hotbarLift() {
        dev.aqua.client.hud.hotbar.CustomHotbar h = hotbar();
        return h != null ? h.lift() : 0f;
    }

    /** Runs a HUD draw raised by {@code lift} and moved with the custom hotbar. */
    private static void lifted(net.minecraft.client.gui.DrawContext ctx, float lift, Runnable draw) {
        dev.aqua.client.hud.hotbar.CustomHotbar h = hotbar();
        if (h == null) {
            draw.run();
            return;
        }
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(h.shift(), -lift);
        try {
            draw.run();
        } finally {
            ctx.getMatrices().popMatrix();
        }
    }

    private static <M extends Module> M on(Class<M> type) {
        if (Aqua.modules() == null) {
            return null;
        }
        M m = Aqua.modules().get(type);
        return m != null && m.isEnabled() ? m : null;
    }

    // ------------------------------------------------------------------ HUD

    @SuppressWarnings("UnstableApiUsage")
    static void registerVanillaHudReplacements() {
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (ctx, tick) -> {
            if (dev.aqua.client.spatial.Windows.pointing()) {
                return; // the window in the air shows its own pointer
            }
            CustomCrosshair c = on(CustomCrosshair.class);
            if (c != null) {
                c.draw(ctx);
            } else {
                vanilla.render(ctx, tick);
            }
            drawCrosshairExtras(ctx);
        });
        // Custom Hotbar: the dock, the experience line and the glass status bars in one go.
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, vanilla -> (ctx, tick) -> {
            dev.aqua.client.hud.hotbar.CustomHotbar h = hotbar();
            if (h != null) {
                long t0 = System.nanoTime();
                h.renderHotbar(ctx, tick, MinecraftClient.getInstance().player);
                dev.aqua.client.hud.HudCost.add(dev.aqua.client.hud.HudCost.HOTBAR, System.nanoTime() - t0);
            } else {
                vanilla.render(ctx, tick);
            }
        });
        for (Identifier id : new Identifier[]{VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL}) {
            HudElementRegistry.replaceElement(id, vanilla -> (ctx, tick) -> {
                dev.aqua.client.hud.hotbar.CustomHotbar h = hotbar();
                if (h == null || !h.xpLine.on()) {
                    lifted(ctx, h == null ? 0f : h.lineLift(), () -> vanilla.render(ctx, tick));
                }
            });
        }
        HudElementRegistry.replaceElement(VanillaHudElements.HELD_ITEM_TOOLTIP, vanilla -> (ctx, tick) -> {
            dev.aqua.client.hud.hotbar.CustomHotbar h = hotbar();
            if (h != null && h.itemName.on()) {
                h.renderItemName(ctx, MinecraftClient.getInstance().player);
            } else {
                lifted(ctx, hotbarLift(), () -> vanilla.render(ctx, tick));
            }
        });
        // Minecraft's own icons: replaced by the glass bars, or raised to sit above the dock.
        for (Identifier id : new Identifier[]{VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR,
                VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH}) {
            HudElementRegistry.replaceElement(id, vanilla -> (ctx, tick) -> {
                dev.aqua.client.hud.hotbar.CustomHotbar h = hotbar();
                boolean survival = MinecraftClient.getInstance().interactionManager != null && MinecraftClient.getInstance().interactionManager.hasStatusBars();
                if (h == null || !h.drawsBars() || !survival) {
                    lifted(ctx, hotbarLift(), () -> vanilla.render(ctx, tick));
                }
            });
        }
        HudElementRegistry.replaceElement(VanillaHudElements.OVERLAY_MESSAGE, vanilla -> (ctx, tick) -> {
            dev.aqua.client.hud.hotbar.CustomHotbar h = hotbar();
            lifted(ctx, h == null ? 0f : h.messageLift(MinecraftClient.getInstance().player), () -> vanilla.render(ctx, tick));
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of(AquaClient.MOD_ID, "media_hider"), (ctx, tick) -> {
            dev.aqua.client.module.qol.MediaHider mh = Aqua.modules().get(dev.aqua.client.module.qol.MediaHider.class);
            if (mh != null) {
                mh.drawHotbarCover(ctx);
            }
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.of(AquaClient.MOD_ID, "damage_fx"), (ctx, tick) -> {
            dev.aqua.client.module.cosmetic.DamageFx d = Aqua.modules().get(dev.aqua.client.module.cosmetic.DamageFx.class);
            if (d != null) {
                d.draw(ctx);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, vanilla -> (ctx, tick) -> {
            if (on(ScoreboardWidget.class) == null) {
                vanilla.render(ctx, tick);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, vanilla -> (ctx, tick) -> {
            EffectsWidget e = on(EffectsWidget.class);
            if (e == null || !e.hideVanilla.on()) {
                vanilla.render(ctx, tick);
            }
        });
        dev.aqua.client.module.qol.HudHider.register();
        HudElementRegistry.addFirst(Identifier.of(AquaClient.MOD_ID, "overlays"), (ctx, tick) -> {
            for (Module m : Aqua.modules().all()) {
                if (m.isEnabled() && m instanceof dev.aqua.client.render.ScreenOverlay o) {
                    try {
                        o.renderOverlay(ctx, tick.getTickProgress(true));
                    } catch (Throwable t) {
                        dev.aqua.client.util.Problems.report("Overlay of " + m.id() + " failed", t);
                        m.setEnabled(false, false);
                    }
                }
            }
        });
        HudElementRegistry.addLast(Identifier.of(AquaClient.MOD_ID, "join_effect"), (ctx, tick) -> {
            WorldJoinEffect j = Aqua.modules().get(WorldJoinEffect.class);
            if (j != null) {
                j.render(ctx);
            }
        });
    }

    /** Hit marker and attack indicator, drawn with the crosshair. */
    public static void drawCrosshairExtras(net.minecraft.client.gui.DrawContext ctx) {
        dev.aqua.client.module.cosmetic.HitFx hf = Aqua.modules().get(dev.aqua.client.module.cosmetic.HitFx.class);
        if (hf != null) {
            hf.drawMarker(ctx);
        }
        dev.aqua.client.module.visual.AttackIndicator ai = Aqua.modules().get(dev.aqua.client.module.visual.AttackIndicator.class);
        if (ai != null) {
            ai.draw(ctx);
        }
    }

    // ------------------------------------------------------------------ world rendering

    static void registerWorldRendering() {
        WorldRenderEvents.BEFORE_ENTITIES.register(ctx -> renderPhase(ctx, WorldEffect.Phase.SKY));
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> renderPhase(ctx, WorldEffect.Phase.WORLD));
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, outline) -> {
            BlockOutline b = on(BlockOutline.class);
            if (b == null || outline == null) {
                return true;
            }
            try {
                Fx fx = fx(ctx);
                VertexConsumerProvider vcp = FxBuffers.provider();
                b.draw(fx, vcp, outline.pos(), outline.shape());
                FxBuffers.flush();
            } catch (Throwable t) {
                dev.aqua.client.util.Problems.report("Block outline failed; disabling it", t);
                b.setEnabled(false, false);
                return true;
            }
            return false;
        });
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
            helper.register(new dev.aqua.client.cosmetic.CuteFaceFeature(renderer));
            if (renderer instanceof PlayerEntityRenderer<?> p) {
                helper.register(new CosmeticFeature(p));
                helper.register(new dev.aqua.client.cosmetic.SkeletonFeature(p));
            }
        });
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient() && player == MinecraftClient.getInstance().player) {
                dev.aqua.client.module.visual.PlaceAnimation pa = on(dev.aqua.client.module.visual.PlaceAnimation.class);
                if (pa != null) {
                    pa.onUse(hand, hit);
                }
            }
            return ActionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && player == MinecraftClient.getInstance().player) {
                HitParticles h = on(HitParticles.class);
                if (h != null) {
                    h.onHit(entity);
                }
                dev.aqua.client.module.cosmetic.HitFx hf = on(dev.aqua.client.module.cosmetic.HitFx.class);
                if (hf != null) {
                    hf.onHit(entity);
                }
                dev.aqua.client.module.cosmetic.KillEffects k = on(dev.aqua.client.module.cosmetic.KillEffects.class);
                if (k != null) {
                    k.onAttack(entity);
                }
                dev.aqua.client.hud.widgets.TargetHudWidget th = on(dev.aqua.client.hud.widgets.TargetHudWidget.class);
                if (th != null) {
                    th.onAttack(entity);
                }
            }
            return ActionResult.PASS;
        });
    }

    private static Fx fx(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        // A copy: an effect that stops half way must not leave the game's own stack unbalanced.
        MatrixStack ms = new MatrixStack();
        if (ctx != null && ctx.matrices() != null) {
            ms.peek().getPositionMatrix().set(ctx.matrices().peek().getPositionMatrix());
            ms.peek().getNormalMatrix().set(ctx.matrices().peek().getNormalMatrix());
        }
        if (ctx == null) {
            ms.multiply(new org.joml.Quaternionf(mc.gameRenderer.getCamera().getRotation()).conjugate());
        }
        return new Fx(ms, mc.gameRenderer.getCamera(), mc.getRenderTickCounter().getTickProgress(true));
    }

    private static final java.util.Set<Module> SUSPENDED = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /** After the depth-aware pass: the world's own matrices are gone by now, so they are set up again. */
    public static void renderAfter() {
        boolean any = false;
        if (Aqua.modules() == null) {
            return;
        }
        for (Module m : Aqua.modules().all()) {
            any |= m.isEnabled() && m instanceof WorldEffect e && e.phase() == WorldEffect.Phase.AFTER;
        }
        if (any) {
            renderPhase(null, WorldEffect.Phase.AFTER);
        }
    }

    private static void renderPhase(WorldRenderContext ctx, WorldEffect.Phase phase) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || Aqua.modules() == null) {
            return;
        }
        EffectBudget budget = Aqua.modules().get(EffectBudget.class);
        if (phase != WorldEffect.Phase.SKY && budget != null && budget.pauseInMenus() && dev.aqua.client.gui.Menus.isMenu(mc.currentScreen)) {
            return;
        }
        VertexConsumerProvider vcp = FxBuffers.provider();
        Fx fx = fx(ctx);
        fx.glow = vcp.getBuffer(FxLayers.GLOW);
        fx.color = vcp.getBuffer(FxLayers.COLOR);
        for (Module m : Aqua.modules().all()) {
            if (m.isEnabled() && m instanceof WorldEffect e && e.phase() == phase) {
                if (SUSPENDED.contains(m)) {
                    continue;
                }
                try {
                    fx.glow = vcp.getBuffer(FxLayers.GLOW);
                    fx.sparks = null;
                    e.renderWorld(fx, vcp);
                } catch (Throwable t) {
                    // Paused for this session only: the saved on/off state is left alone.
                    SUSPENDED.add(m);
                    dev.aqua.client.util.Problems.report("World effect " + m.id() + " failed; pausing it", t);
                    Aqua.notifications().warn(m.name(), "Hit an error and is paused. Switch it off and on to try again");
                }
            }
        }
        if (phase == WorldEffect.Phase.WORLD) {
            fx.sparks = vcp.getBuffer(FxLayers.spark());
            Particles.renderAll(fx);
        }
        FxBuffers.flush();
    }

    /** Auto Reconnect: a Reconnect button (with countdown) on the disconnect screen. */
    static void registerDisconnectScreen() {
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof net.minecraft.client.gui.screen.DisconnectedScreen)) {
                return;
            }
            dev.aqua.client.module.qol.AutoReconnect ar = on(dev.aqua.client.module.qol.AutoReconnect.class);
            if (ar == null || ar.lastServer() == null) {
                return;
            }
            ar.onDisconnectedScreen((net.minecraft.client.gui.screen.DisconnectedScreen) screen);
            int maxY = h / 2;
            for (net.minecraft.client.gui.widget.ClickableWidget b : net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen)) {
                maxY = Math.max(maxY, b.getY() + b.getHeight());
            }
            net.minecraft.client.gui.widget.ButtonWidget button = net.minecraft.client.gui.widget.ButtonWidget.builder(
                    net.minecraft.text.Text.literal("Reconnect"), btn -> ar.reconnect()).dimensions(w / 2 - 100, maxY + 4, 200, 20).build();
            net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(button);
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterTick(screen).register(sc -> {
                int left = ar.secondsLeft();
                button.setMessage(net.minecraft.text.Text.literal(left >= 0 ? "Reconnect (" + left + "s)" : "Reconnect"));
            });
        });
    }

    // ------------------------------------------------------------------ events

    static void onJoin() {
        dev.aqua.client.module.visual.PlayerNametags.resetHealth();
        dev.aqua.client.module.qol.AutoReconnect ar = Aqua.modules().get(dev.aqua.client.module.qol.AutoReconnect.class);
        if (ar != null) {
            MinecraftClient.getInstance().execute(ar::onJoin);
        }
        WorldJoinEffect j = Aqua.modules().get(WorldJoinEffect.class);
        if (j != null) {
            MinecraftClient.getInstance().execute(j::trigger);
        }
    }

    private static net.minecraft.client.world.ClientWorld lastWorld;

    /** After resource packs were (re)loaded, on the client thread. */
    static void resourcesReloaded() {
        dev.aqua.client.gui.home.TitleWorld.rebuild();
        dev.aqua.client.render.HandAuraRenderer.forget();
        dev.aqua.client.module.visual.CuteWorld.forgetFaces();
        for (Module m : Aqua.modules().all()) {
            m.onResourceReload();
        }
    }

    static void tick(MinecraftClient mc) {
        dev.aqua.client.render.world.Ground.tick();
        if (!SUSPENDED.isEmpty()) {
            SUSPENDED.removeIf(m -> !m.isEnabled());
        }
        if (mc.world != lastWorld) {
            lastWorld = mc.world;
            for (Module m : Aqua.modules().all()) {
                try {
                    m.onWorldChange();
                } catch (Throwable t) {
                    dev.aqua.client.util.Problems.report("Module " + m.id() + " could not follow the world change", t);
                }
            }
        }
    }

    /** Adds the Aqua badge (and Nametags' ping and distance) to player nametags. */
    public static void decoratePlayerState(net.minecraft.entity.PlayerLikeEntity entity, net.minecraft.client.render.entity.state.PlayerEntityRenderState state) {
        if (state.displayName == null || Aqua.modules() == null) {
            return;
        }
        dev.aqua.client.module.visual.PlayerNametags tags = on(dev.aqua.client.module.visual.PlayerNametags.class);
        if (tags != null && entity instanceof net.minecraft.entity.player.PlayerEntity pe) {
            // Nametags replaces the whole tag (and takes over from Nametag Style). The health score
            // under the name, if the server shows one, is part of the new tag, so that line goes.
            if (state instanceof net.minecraft.client.render.entity.state.PlayerEntityRenderState ps) {
                dev.aqua.client.render.world.NametagRenderer.attach(ps, tags.tagFor(pe, state.displayName));
            }
            if (dev.aqua.client.module.visual.PlayerNametags.belowNameHealth(pe.getEntityWorld().getScoreboard()) != null) {
                state.playerName = null;
            }
        } else {
            dev.aqua.client.module.qol.Nametags nt = on(dev.aqua.client.module.qol.Nametags.class);
            if (nt != null && entity instanceof net.minecraft.entity.player.PlayerEntity pe) {
                state.displayName = nt.decorate(state.displayName, pe);
            }
        }
        dev.aqua.client.module.qol.AquaBadge b = Aqua.modules().get(dev.aqua.client.module.qol.AquaBadge.class);
        if (b != null && b.onNametags()) {
            state.displayName = dev.aqua.client.module.qol.AquaBadge.decorate(state.displayName, entity.getUuid());
        }
    }

    public static void onEntityStatus(EntityStatusS2CPacket packet) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (packet.getStatus() == 3 && mc.world != null) {
            dev.aqua.client.module.cosmetic.KillEffects k = on(dev.aqua.client.module.cosmetic.KillEffects.class);
            Entity dead = packet.getEntity(mc.world);
            if (k != null && dead != null) {
                k.onDeath(dead);
            }
        }
        if (packet.getStatus() == 35 && mc.world != null) {
            PopEffect p = on(PopEffect.class);
            Entity e = packet.getEntity(mc.world);
            if (p != null && e != null) {
                p.onPop(e);
            }
            dev.aqua.client.module.cosmetic.TotemSpirit ts = on(dev.aqua.client.module.cosmetic.TotemSpirit.class);
            if (ts != null && e != null) {
                ts.onPop(e);
            }
            dev.aqua.client.hud.widgets.TargetHudWidget th = on(dev.aqua.client.hud.widgets.TargetHudWidget.class);
            if (th != null && e != null) {
                th.onPop(e);
            }
        }
    }

    // ------------------------------------------------------------------ time / weather / fog

    public static long visualTimeOfDay(long real) {
        if (inTimeTick) {
            return real;
        }
        TimeChanger t = on(TimeChanger.class);
        if (t == null) {
            return real;
        }
        long day = Math.floorDiv(real, 24000L);
        return day * 24000L + t.timeOfDay();
    }

    private static boolean realWeather;

    /** How hard it rains on the server, whatever Weather Changer shows (client thread). */
    public static float serverRain(net.minecraft.client.world.ClientWorld world) {
        realWeather = true;
        try {
            return world.getRainGradient(1f);
        } finally {
            realWeather = false;
        }
    }

    public static float serverThunder(net.minecraft.client.world.ClientWorld world) {
        realWeather = true;
        try {
            return world.getThunderGradient(1f);
        } finally {
            realWeather = false;
        }
    }

    public static Float rainOverride() {
        WeatherChanger w = on(WeatherChanger.class);
        return w != null && !realWeather ? w.rain() : null;
    }

    public static Float thunderOverride() {
        WeatherChanger w = on(WeatherChanger.class);
        return w != null && !realWeather ? w.thunder() : null;
    }

    private static boolean atmospheric() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.gameRenderer.getCamera().getSubmersionType() == CameraSubmersionType.NONE;
    }

    public static Vector4f fogColor(Vector4f color) {
        if (!atmospheric()) {
            return color;
        }
        int argb = Colors.argb(Math.round(color.w * 255), Math.round(color.x * 255), Math.round(color.y * 255), Math.round(color.z * 255));
        boolean changed = false;
        CustomSky sky = on(CustomSky.class);
        if (sky != null && sky.matchFog()) {
            argb = Colors.withAlpha(sky.fogColor(), Colors.alpha(argb));
            changed = true;
        }
        CustomFog fog = on(CustomFog.class);
        if (fog != null) {
            argb = fog.apply(argb);
            changed = true;
        }
        if (!changed) {
            return color;
        }
        return new Vector4f(Colors.r(argb), Colors.g(argb), Colors.b(argb), color.w);
    }

    public static float fogEnd(float end) {
        CustomFog fog = on(CustomFog.class);
        return fog != null && atmospheric() ? fog.end(end) : end;
    }

    public static float fogStart(float start) {
        CustomFog fog = on(CustomFog.class);
        return fog != null && atmospheric() ? fog.start(start) : start;
    }
}
