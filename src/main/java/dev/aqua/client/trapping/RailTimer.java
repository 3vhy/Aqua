package dev.aqua.client.trapping;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A countdown you start yourself, for a rail cannon or any trap that needs a steady rhythm, with a
 * checklist you tick yourself. It is a clock: it fires nothing.
 */
public final class RailTimer extends HudWidget {
    private final KeySetting startKey = add(new KeySetting("start", "Start or stop key"));
    public final NumberSetting seconds = add(new NumberSetting("seconds", "Count down from", 5, 1, 120, 0.5).unit(" s"));
    public final BoolSetting repeat = add(new BoolSetting("repeat", "Start again by itself", false));
    private final BoolSetting ticks = add(new BoolSetting("ticks", "Tick for the last three seconds", true));
    private final StringSetting steps = add(new StringSetting("steps", "Checklist", "Rails placed, Carts stacked, Bow drawn, Way out clear", 400));

    private long startedAt;
    private int spoken = 99;
    private long goAt;
    private final Set<String> done = new HashSet<>();

    public RailTimer() {
        super("rail_timer", "Rail Timer", "A countdown and checklist for a rail cannon or trap. You start it and you act; it presses nothing.",
                Icon.TIMER, false, Anchor.CENTER, 0, 110, "rail", "cannon", "countdown", "timer", "checklist", "minecart");
        add(new ActionSetting("go", "Countdown", "Start or stop", this::press));
        steps.describe("Steps with commas; tick them in the Trap Planner");
        hide(align);
    }

    public static RailTimer get() {
        return Aqua.modules().get(RailTimer.class);
    }

    @Override
    public Category category() {
        return Category.TRAPPING;
    }

    @Override
    public void onKeySetting(KeySetting k) {
        if (k == startKey) {
            press();
        }
    }

    public void press() {
        if (running()) {
            startedAt = 0;
        } else {
            startedAt = System.currentTimeMillis();
            spoken = 99;
        }
        goAt = 0;
    }

    @Override
    protected void onDisable() {
        startedAt = goAt = 0;
    }

    public boolean running() {
        return startedAt != 0;
    }

    /** Seconds left, or 0. */
    public double left() {
        return running() ? Math.max(0, seconds.d() - (System.currentTimeMillis() - startedAt) / 1000.0) : 0;
    }

    /** True for a moment after the countdown reached zero. */
    public boolean now() {
        return goAt != 0 && System.currentTimeMillis() - goAt < 1500;
    }

    public List<String> steps() {
        return java.util.Arrays.stream(steps.get().split(",")).map(String::strip).filter(s -> !s.isEmpty()).limit(8).toList();
    }

    public boolean done(String step) {
        return done.contains(step);
    }

    public void tick(String step, boolean on) {
        if (on) {
            done.add(step);
        } else {
            done.remove(step);
        }
    }

    public void clearSteps() {
        done.clear();
    }

    @Override
    public void onTick() {
        if (!running() || mc.player == null) {
            return;
        }
        double l = left();
        if (l <= 0) {
            goAt = System.currentTimeMillis();
            startedAt = repeat.on() ? goAt : 0;
            spoken = 99;
            mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.9f, 2f);
            return;
        }
        int s = (int) Math.ceil(l);
        if (ticks.on() && s <= 3 && s < spoken) {
            spoken = s;
            mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 0.9f, 1.2f);
        }
    }

    @Override
    public boolean hasContent() {
        return running() || now();
    }

    @Override
    public float width(boolean preview) {
        return 132;
    }

    @Override
    public float height(boolean preview) {
        return 58;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        boolean sample = !hasContent();
        HudKit.surface(ctx, this, 0, 0, 132, 58, HudKit.CARD_R, alpha);
        boolean go = now() && (!running() || seconds.d() - left() < 0.7);
        double l = sample ? 3.2 : left();
        float f = go ? 1f : (float) Math.max(0, Math.min(1, 1 - l / Math.max(0.1, seconds.d())));
        int c = go ? TrapHud.GOOD : l < 1 ? TrapHud.BAD : l < 3 ? TrapHud.WARN : accentColor();
        float cx = 30;
        float cy = 29;
        R2D.ring(ctx, cx, cy, 16, 3.4f, Colors.withAlpha(0xFFFFFFFF, 0.16f * alpha));
        int n = 40;
        for (int i = 0; i < n * f; i++) {
            double a = -Math.PI / 2 + Math.PI * 2 * i / n;
            double b = -Math.PI / 2 + Math.PI * 2 * Math.min(n * f, i + 1.15f) / n;
            R2D.line(ctx, cx + (float) Math.cos(a) * 16, cy + (float) Math.sin(a) * 16, cx + (float) Math.cos(b) * 16, cy + (float) Math.sin(b) * 16, 3.4f, Colors.withAlpha(c, alpha));
        }
        HudKit.text(ctx, this, go ? "Now" : String.format(Locale.ROOT, "%.1f", l), 58, 25, 22, Weight.BOLD, Colors.withAlpha(go ? TrapHud.GOOD : Tokens.textPrimary(), alpha));
        HudKit.text(ctx, this, sample ? "Preview" : go ? "Your move" : "seconds", 58, 43, 10.5f, Weight.MEDIUM, Colors.withAlpha(Tokens.textSecondary(), alpha));
    }
}
