package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.gui.AquaPauseScreen;
import dev.aqua.client.gui.AquaTitleScreen;
import dev.aqua.client.gui.home.HomeScale;
import dev.aqua.client.gui.home.LastPlayed;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The seasons and where they show. A screen asks here and never needs to know which season it is; with
 * several switched on, the one whose day is nearest decorates.
 */
public final class Seasons {
    private static Supplier<LocalDateTime> clock = LocalDateTime::now;
    private static final List<SeasonModule> ALL = new ArrayList<>();
    private static long hats;

    private Seasons() {}

    /** Registers the seasons; called while the client starts. */
    public static void init(List<Module> modules) {
        LastPlayed.init();
        ALL.add(new Christmas());
        ALL.add(new Halloween());
        ALL.add(new NewYear());
        modules.addAll(ALL);
        modules.add(new SnowyMenus());
        modules.add(new WinterMenu());
        modules.add(new ChristmasHat());
        modules.add(new ChristmasRadio());
        modules.add(new SeasonCountdownWidget());
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (decorates(screen)) {
                ScreenEvents.afterBackground(screen).register((s, ctx, mx, my, delta) -> background(s, ctx));
            }
        });
    }

    /** Aqua's title and pause screens place the decoration themselves. */
    private static boolean decorates(Screen s) {
        return !(s instanceof AquaTitleScreen) && !(s instanceof AquaPauseScreen) && !(s instanceof HandledScreen<?>) && !(s instanceof ChatScreen);
    }

    private static void background(Screen s, DrawContext ctx) {
        if (active() == null && !SnowyMenus.on() || net.minecraft.client.MinecraftClient.getInstance().currentScreen != s) {
            return;
        }
        HomeScale k = HomeScale.of(s.width, s.height);
        k.push(ctx);
        try {
            drawFront(ctx, k.w(), k.h(), 0.8f);
        } finally {
            HomeScale.pop(ctx);
        }
    }

    public static LocalDateTime now() {
        return clock.get();
    }

    /** Another date and time for the in-game tests; null goes back to the real one. */
    public static void setClock(@Nullable Supplier<LocalDateTime> c) {
        clock = c != null ? c : LocalDateTime::now;
    }

    public static List<SeasonModule> all() {
        return ALL;
    }

    /** The season that decorates right now, or null. */
    @Nullable
    public static SeasonModule active() {
        SeasonModule best = null;
        for (SeasonModule s : ALL) {
            if (s.isEnabled() && (best == null || s.distance() < best.distance() || s.distance() == best.distance() && s.away() < best.away())) {
                best = s;
            }
        }
        return best;
    }

    /** A season whose time it is and that is off, unless its suggestion was turned down this year. */
    @Nullable
    public static SeasonModule suggestion() {
        for (SeasonModule s : ALL) {
            if (s.suggest()) {
                return s;
            }
        }
        return null;
    }

    public static void turnDown(SeasonModule s) {
        s.turnDown();
    }

    static String until(int days, String name) {
        return days == 0 ? "It's " + name + " today" : days == 1 ? "1 day until " + name : days + " days until " + name;
    }

    /** From 1 December to 7 January. */
    public static boolean christmasTime() {
        java.time.LocalDate d = now().toLocalDate();
        return d.getMonthValue() == 12 || d.getMonthValue() == 1 && d.getDayOfMonth() <= 7;
    }

    /** Days left; once it has been, how long it stays. */
    public static String christmasCountdown() {
        java.time.LocalDate d = now().toLocalDate();
        java.time.LocalDate day = java.time.LocalDate.of(d.getYear(), 12, 25);
        if (christmasTime() && (d.isAfter(day) || d.getMonthValue() == 1)) {
            return "Christmas time until 7 January";
        }
        return until((int) java.time.temporal.ChronoUnit.DAYS.between(d, day.isBefore(d) ? day.plusYears(1) : day), "Christmas");
    }

    public static float snowOnGround() {
        Season s = active();
        return s != null ? s.snowOnGround() : 0f;
    }

    @Nullable
    public static String greeting() {
        Season s = active();
        return s != null ? s.greeting() : null;
    }

    @Nullable
    public static String countdown() {
        Season s = active();
        return s != null ? s.countdown() : null;
    }

    // A decoration that fails is switched off rather than taking the screen with it.

    private static void safely(SeasonModule s, Runnable draw) {
        try {
            draw.run();
        } catch (RuntimeException e) {
            Problems.report("The decoration of " + s.name() + " failed; switching it off", e);
            s.setEnabled(false, false);
        }
    }

    /** The title screen is up. */
    public static void greet() {
        SeasonModule s = active();
        if (s != null) {
            safely(s, s::greet);
        }
    }

    public static void drawBehind(DrawContext ctx, float w, float h, float block, float parX, float pixel, float alpha) {
        SeasonModule s = active();
        if (s != null) {
            safely(s, () -> {
                s.greet();
                s.drawBehind(ctx, w, h, block, parX, pixel, alpha);
            });
        }
    }

    public static void drawFront(DrawContext ctx, float w, float h, float alpha) {
        SnowyMenus.fall(ctx, w, h, alpha);
        SeasonModule s = active();
        if (s != null) {
            safely(s, () -> s.drawFront(ctx, w, h, alpha));
        }
    }

    public static void drawTop(DrawContext ctx, float w, float y, float alpha) {
        SeasonModule s = active();
        if (s != null) {
            safely(s, () -> s.drawTop(ctx, w, y, alpha));
        }
    }

    public static void drawEdge(DrawContext ctx, float x, float y, float w, float r, float alpha) {
        SeasonModule s = active();
        if (s != null) {
            safely(s, () -> s.drawEdge(ctx, x, y, w, r, alpha));
        }
    }

    /** How often a season's hat was drawn (used by the in-game tests). */
    public static long hatsDrawn() {
        return hats;
    }

    /** Puts the season's hat on your player. True: another hat should stay off. */
    public static boolean hat(MatrixStack ms, OrderedRenderCommandQueue queue, ModelPart head, dev.aqua.client.cosmetic.wear.HeadFit fit, boolean helmet, float light, float seconds) {
        SeasonModule s = active();
        ChristmasHat own = ChristmasHat.worn() ? dev.aqua.client.Aqua.modules().get(ChristmasHat.class) : null;
        if (own == null && (s == null || !s.wearsHat())) {
            return false;
        }
        hats++;
        ms.push();
        head.applyTransform(ms);
        ms.scale(1f / 16f, 1f / 16f, 1f / 16f);
        fit.hat(ms, helmet);
        queue.submitCustom(ms, FxLayers.solid(), (entry, vc) -> {
            Mesh m = new Mesh(entry, vc, light);
            if (own != null) {
                own.draw(m, seconds);
            } else {
                s.drawHat(m, seconds);
            }
        });
        ms.pop();
        return true;
    }
}
