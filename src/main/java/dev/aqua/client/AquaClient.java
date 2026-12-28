package dev.aqua.client;

import dev.aqua.client.config.ConfigManager;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.KeybindManager;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.ModuleManager;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.notify.Notifications;
import dev.aqua.client.render.AquaPipelines;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.IconAtlas;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.theme.ThemeManager;
import dev.aqua.client.util.FrameStats;
import dev.aqua.client.util.Session;
import dev.aqua.client.util.TpsTracker;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import dev.aqua.client.module.qol.TpMacro;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AquaClient implements ClientModInitializer {
    public static final String MOD_ID = "aqua";
    public static final Logger LOGGER = LoggerFactory.getLogger("Aqua");

    private static int lastScale = -1;

    @Override
    public void onInitializeClient() {
        AquaPipelines.init();
        Aqua.ui = new UiSettings();
        Aqua.themes = new ThemeManager();
        Aqua.modules = new ModuleManager();
        Aqua.hud = new HudManager();
        Aqua.config = new ConfigManager();
        Aqua.notifications = new Notifications();
        Aqua.keybinds = new KeybindManager();

        for (Module m : Modules.create()) {
            Aqua.modules.register(m);
            if (m instanceof HudWidget w) {
                Aqua.hud.register(w);
            }
        }
        AquaFont.load();
        Aqua.config.load();
        dev.aqua.client.net.Presence.init();
        dev.aqua.client.util.Stats.init();

        // Not next to the subtitles: behind a chest or inventory those are drawn after the screen, with everything
        // attached to them, which would put the HUD on top of the slots.
        HudElementRegistry.attachElementAfter(VanillaHudElements.PLAYER_LIST, Identifier.of(MOD_ID, "hud"), (ctx, tick) -> {
            dev.aqua.client.hud.HudFallback.layerRan();
            long t0 = System.nanoTime();
            Aqua.hud.render(ctx);
            dev.aqua.client.hud.HudCost.add(dev.aqua.client.hud.HudCost.ELEMENTS, System.nanoTime() - t0);
            dev.aqua.client.hud.TpCountdown.render(ctx);
        });
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "notes"), (ctx, tick) -> Aqua.notifications.render(ctx));
        Hooks.registerVanillaHudReplacements();

        ClientTickEvents.END_CLIENT_TICK.register(AquaClient::tick);
        // TP Macro reads the server's replies (request sent, accepted, cooldowns, errors).
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            TpMacro tp = Aqua.modules.get(TpMacro.class);
            if (tp != null && tp.isEnabled()) {
                try {
                    tp.onServerMessage(message.getString());
                } catch (RuntimeException e) {
                    dev.aqua.client.util.Problems.report("TP Macro could not read a server message", e);
                }
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            Session.join();
            TpsTracker.reset();
            Hooks.onJoin();
            TpMacro tp = Aqua.modules.get(TpMacro.class);
            if (tp != null) {
                tp.onJoin();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            Session.leave();
            TpsTracker.reset();
            TpMacro tp = Aqua.modules.get(TpMacro.class);
            if (tp != null) {
                tp.onDisconnect();
            }
        });
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            // World-space text atlases (sky lyrics, waypoint labels) are built once here, not mid-frame.
            AquaFont.worldAtlas(AquaFont.Weight.BOLD, 64);
            AquaFont.worldAtlas(AquaFont.Weight.SEMIBOLD, 64);
            for (String w : Aqua.config.drainWarnings()) {
                Aqua.notifications.warn("Aqua config", w);
            }
            MusicPlayer.get().rescan();
            for (Module m : Aqua.modules.all()) {
                if (m.isEnabled()) {
                    try {
                        m.onClientStarted();
                    } catch (Throwable t) {
                        dev.aqua.client.util.Problems.report("Module " + m.id() + " failed to start", t);
                    }
                }
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            MusicPlayer.get().stop();
            dev.aqua.client.music.external.ExternalMedia.get().stop();
            Aqua.config.save();
        });
        Hooks.registerWorldRendering();
        Hooks.registerDisconnectScreen();
        dev.aqua.client.hud.editor.ChatEditor.register();
        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.resource.ResourceType.CLIENT_RESOURCES).registerReloadListener(
                new net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener() {
                    @Override
                    public net.minecraft.util.Identifier getFabricId() {
                        return net.minecraft.util.Identifier.of("aqua", "forget_pictures");
                    }

                    @Override
                    public void reload(net.minecraft.resource.ResourceManager manager) {
                        Hooks.resourcesReloaded();
                    }
                });
        LOGGER.info("Aqua Client {} initialised with {} modules", Aqua.VERSION, Aqua.modules.all().size());
    }

    /** Per-frame bookkeeping, called at the start of GUI rendering. */
    public static void onFrame() {
        Anim.frame();
        FrameStats.frame();
        MinecraftClient mc = MinecraftClient.getInstance();
        AquaFont.prewarmStep();
        int scale = mc.getWindow().getScaleFactor();
        if (scale != lastScale) {
            lastScale = scale;
            AquaFont.invalidate();
            IconAtlas.invalidate();
            AquaFont.prewarm(4.4f, 4.8f, 5f, 5.2f, 5.4f, 5.6f, 5.8f, 6f, 6.2f, 6.4f, 6.5f, 9.5f, 11f);
            IconAtlas.prewarm(scale, 6f, 6.5f, 7f, 7.5f, 10f, 12f);
        }
    }

    private static final java.util.Set<String> REPORTED_HOOKS = new java.util.HashSet<>();

    private static void tick(MinecraftClient mc) {
        // Hooks are checked as their classes load; report any that another mod blocked (once each).
        for (String hook : dev.aqua.client.compat.AquaMixinPlugin.missingHooks()) {
            if (REPORTED_HOOKS.add(hook)) {
                dev.aqua.client.util.Problems.report("Aqua hook " + hook + " was blocked by another mod; that feature is off");
            }
        }
        Aqua.modules.tick();
        Aqua.modules.get(dev.aqua.client.module.visual.Animations.class).tickInspect();
        Aqua.config.tick();
        MusicPlayer.get().tick();
        Aqua.modules.get(dev.aqua.client.season.ChristmasRadio.class).tickRadio();
        KeybindManager k = Aqua.keybinds;
        while (k.menu.wasPressed()) {
            if (mc.currentScreen == null) {
                KeyBinding.unpressAll();
                // Ctrl + the menu key opens the design system's style guide (milestone 1 review).
                boolean ctrl = net.minecraft.client.util.InputUtil.isKeyPressed(mc.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL)
                        || net.minecraft.client.util.InputUtil.isKeyPressed(mc.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_CONTROL);
                mc.setScreen(ctrl ? new dev.aqua.client.design.StyleGuideScreen(null) : dev.aqua.client.gui.Menus.create(null));
            }
        }
        while (k.hudEditor.wasPressed()) {
            if (mc.currentScreen == null) {
                KeyBinding.unpressAll();
                mc.setScreen(new dev.aqua.client.hud.editor.HudEditorScreen(null));
            }
        }
        while (k.musicToggle.wasPressed()) {
            MusicPlayer.get().togglePause();
        }
        while (k.musicNext.wasPressed()) {
            MusicPlayer.get().next();
        }
        Hooks.tick(mc);
    }
}
