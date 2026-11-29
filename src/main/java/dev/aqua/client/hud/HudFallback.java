package dev.aqua.client.hud;

import dev.aqua.client.Aqua;
import dev.aqua.client.AquaClient;
import dev.aqua.client.module.cosmetic.WorldJoinEffect;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import org.jetbrains.annotations.Nullable;

/**
 * Aqua draws its HUD as a Fabric HUD layer. Some HUD mods and modded clients replace Minecraft's
 * HUD drawing completely, and then Fabric's layers (Aqua's included) never run. At the end of each
 * frame's HUD pass this checks whether Aqua's layer ran, and if Minecraft has drawn its HUD without
 * it for a while, draws Aqua's HUD directly.
 *
 * <p>Other mods (Exordium, for example) skip the HUD on most frames on purpose and show a saved
 * picture of it instead, redrawing it a few times a second. That saved picture already holds Aqua's
 * HUD, so on those skipped frames nothing must be drawn. They are told apart by time: such a mod
 * still lets the layer run several times a second, while a mod that replaces the HUD never does. The
 * fallback only starts once the layer has not run for {@link #GRACE_MS}.
 */
public final class HudFallback {
    private static boolean layerRan;
    private static boolean reported;
    private static boolean active;
    @Nullable
    private static DrawContext frameContext;
    private static long layerRuns;
    private static long fallbackFrames;
    /** How long the HUD must be drawn without Aqua's layer before Aqua draws it itself. */
    static final long GRACE_MS = 2000;
    /** When the HUD was first drawn without Aqua's layer (since it last ran), or -1. */
    private static long missingSince = -1;
    /** The layer has been missing longer than the grace time: the HUD really is replaced. */
    private static boolean confirmed;

    private HudFallback() {}

    /** Called from Aqua's Fabric HUD layer. */
    public static void layerRan() {
        layerRan = true;
        layerRuns++;
        missingSince = -1;
        confirmed = false;
    }

    /** Whether Aqua drew its HUD itself in the last frame. */
    public static boolean active() {
        return active;
    }

    public static long layerRuns() {
        return layerRuns;
    }

    public static long fallbackFrames() {
        return fallbackFrames;
    }

    /** Before Minecraft's in-game HUD is drawn. */
    public static void beforeVanillaHud() {
        layerRan = false;
        frameContext = null;
    }

    /** After Minecraft's in-game HUD call; remembers the frame's draw context. */
    public static void afterVanillaHud(DrawContext ctx) {
        frameContext = ctx;
    }

    /**
     * End of the frame's HUD pass (after subtitles deferred behind a screen were drawn, which is
     * where Fabric's last HUD layers can run).
     */
    public static void endOfHud() {
        DrawContext ctx = frameContext;
        frameContext = null;
        if (ctx == null) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        // Minecraft itself skips the HUD while it is hidden (F1) and behind the world loading screen.
        if (layerRan) {
            active = false;
            return;
        }
        if (mc.options.hudHidden || mc.world == null || Aqua.hud() == null || mc.currentScreen instanceof LevelLoadingScreen) {
            active = false;
            if (!confirmed) {
                missingSince = -1;
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (missingSince < 0) {
            missingSince = now;
        }
        if (!confirmed && now - missingSince < GRACE_MS) {
            // Probably a mod that only redraws the HUD now and then (its saved picture includes Aqua's HUD).
            active = false;
            return;
        }
        confirmed = true;
        active = true;
        fallbackFrames++;
        if (!reported) {
            reported = true;
            AquaClient.LOGGER.warn("Fabric HUD layers did not run (another mod replaces the vanilla HUD); Aqua is drawing its HUD directly");
        }
        // This runs after any open screen was drawn, so only draw over the world or the chat box.
        if (mc.currentScreen == null || mc.currentScreen instanceof ChatScreen) {
            draw(ctx);
        }
    }

    /** Everything Aqua adds to the HUD, in the same order as the Fabric layers. */
    public static void draw(DrawContext ctx) {
        Aqua.hud().render(ctx);
        Aqua.notifications().render(ctx);
        WorldJoinEffect j = Aqua.modules().get(WorldJoinEffect.class);
        if (j != null) {
            j.render(ctx);
        }
    }
}
