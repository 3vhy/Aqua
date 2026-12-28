package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.hotbar.SweepState;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.util.TextUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;

/**
 * Your own status effects. One card: every effect on one glass, with a thin line of the time under each.
 * Capsules: icon, name with its level and the time left, with a thin line
 * of the time under them. Compact: icon and time. Rings: round glass tiles whose rim runs out.
 */
public final class EffectsWidget extends HudWidget {
    public enum Style implements EnumSetting.Displayable {
        PANEL("One card"), CAPSULES("Capsules"), COMPACT("Compact"), RINGS("Rings");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public final EnumSetting<Style> style = add(new EnumSetting<>("look", "Style", Style.PANEL));
    public final BoolSetting hideVanilla = add(new BoolSetting("hide_vanilla", "Hide vanilla effect icons", true));
    private final BoolSetting blinkEnding = add(new BoolSetting("blink", "Pulse when ending", true));
    private final BoolSetting tint = add(new BoolSetting("effect_colours", "Effect colours", false).describe("The time line and ring in each effect's own colour"));

    private static final float H = 34f;
    private static final float ICON = 22f;
    private static final float RING = 44f;
    private static final float GAP = 6f;
    private static final String[] ROMAN = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};

    private final List<StatusEffectInstance> list = new ArrayList<>();
    /** The longest time seen for each running effect: what its line and ring are measured against. */
    private final Map<RegistryEntry<StatusEffect>, Integer> full = new HashMap<>();

    public EffectsWidget() {
        super("effects", "Potion Effects", "Your status effects and the time left.", Icon.FLASK, true, Anchor.TOP_RIGHT, -10, 84,
                "potions", "potion effects", "status", "effects", "potion timers", "rings");
    }

    private void collect(boolean preview) {
        list.clear();
        if (mc.player != null) {
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                if (e.shouldShowIcon()) {
                    list.add(e);
                }
            }
        }
        if (list.isEmpty() && preview) {
            list.add(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 20 * 89, 1));
            list.add(new StatusEffectInstance(StatusEffects.SPEED, 20 * 45, 0));
        }
        list.sort((a, b) -> Integer.compare(b.isInfinite() ? Integer.MAX_VALUE : b.getDuration(), a.isInfinite() ? Integer.MAX_VALUE : a.getDuration()));
        if (!full.isEmpty() || !list.isEmpty()) {
            full.keySet().removeIf(k -> list.stream().noneMatch(e -> e.getEffectType().equals(k)));
            for (StatusEffectInstance e : list) {
                full.merge(e.getEffectType(), Math.max(1, e.getDuration()), Math::max);
            }
        }
    }

    /** How much of an effect's time is left, 0..1. */
    private float left(StatusEffectInstance e) {
        return e.isInfinite() ? 1f : Math.min(1f, e.getDuration() / (float) full.getOrDefault(e.getEffectType(), Math.max(1, e.getDuration())));
    }

    private static String level(StatusEffectInstance e) {
        int amp = e.getAmplifier();
        return amp > 0 && amp < ROMAN.length ? ROMAN[amp] : amp > 0 ? " " + (amp + 1) : "";
    }

    private static String label(StatusEffectInstance e) {
        return e.getEffectType().value().getName().getString() + level(e);
    }

    private static String time(StatusEffectInstance e) {
        String s = TextUtil.duration(e.isInfinite() ? -1 : e.getDuration());
        return s.startsWith("0") ? s.substring(1) : s;
    }

    private static final float ROW = 32f;

    private boolean panel() {
        return style.is(Style.PANEL);
    }

    private void drawPanel(DrawContext ctx, float w, float alpha) {
        HudKit.surface(ctx, this, 0, 0, w, 10 + ROW * list.size(), HudKit.CARD_R, alpha);
        for (int i = 0; i < list.size(); i++) {
            StatusEffectInstance e = list.get(i);
            float a = alpha * fade(e);
            float cy = 5 + i * ROW + ROW / 2f - 2;
            icon(ctx, e, 12, cy - 9, 18, a);
            HudKit.text(ctx, this, label(e), 40, cy, HudKit.BODY, Weight.MEDIUM, Colors.withAlpha(Tokens.textPrimary(), a));
            HudKit.textRight(ctx, this, time(e), w - 12, cy, HudKit.BODY, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), a));
            if (tint.on()) {
                HudKit.bar(ctx, 40, cy + 12, w - 52, 2f, left(e), tone(e), a);
            } else {
                HudKit.meter(ctx, this, 40, cy + 12, w - 52, 2f, left(e), a);
            }
        }
    }

    private float fade(StatusEffectInstance e) {
        return blinkEnding.on() && !e.isInfinite() && e.getDuration() < 200 ? 0.6f + 0.4f * (float) Math.abs(Math.sin(System.currentTimeMillis() / 250.0)) : 1f;
    }

    private int tone(StatusEffectInstance e) {
        return tint.on() ? Colors.lerp(e.getEffectType().value().getColor() | 0xFF000000, 0xFFFFFFFF, 0.25f) : accentColor();
    }

    private float rowWidth(StatusEffectInstance e) {
        float w = 9 + ICON + 9 + HudKit.width(time(e), HudKit.BODY, Weight.MEDIUM) + 13;
        return style.is(Style.COMPACT) ? w : w + HudKit.width(label(e), HudKit.BODY, Weight.SEMIBOLD) + 16;
    }

    @Override
    protected void prepare(boolean preview) {
        collect(preview);
    }

    @Override
    public boolean hasContent() {
        collect(false);
        return !list.isEmpty();
    }

    @Override
    public float width(boolean preview) {
        if (style.is(Style.RINGS)) {
            int n = Math.max(1, list.size());
            return n * RING + (n - 1) * (GAP + 2);
        }
        float w = panel() ? 176 : 60;
        for (StatusEffectInstance e : list) {
            w = Math.max(w, rowWidth(e));
        }
        return w;
    }

    @Override
    public float height(boolean preview) {
        if (style.is(Style.RINGS)) {
            return RING + 18;
        }
        int n = Math.max(1, list.size());
        if (panel()) {
            return 10 + ROW * n;
        }
        return n * H + (n - 1) * GAP;
    }

    private static void icon(DrawContext ctx, StatusEffectInstance e, float x, float y, float size, float a) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(size / 18f, size / 18f);
        ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(e.getEffectType()), 0, 0, 18, 18,
                Colors.withAlpha(0xFFFFFF, Math.round(a * 255)));
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = width(preview);
        if (panel()) {
            drawPanel(ctx, w, alpha);
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            StatusEffectInstance e = list.get(i);
            float a = alpha * fade(e);
            int tone = tone(e);
            if (style.is(Style.RINGS)) {
                float x = i * (RING + GAP + 2);
                float c = x + RING / 2f;
                HudKit.surface(ctx, this, x, 0, RING, RING, RING / 2f, a);
                SweepState.ring(ctx, c, RING / 2f, RING / 2f - 1.5f, 3f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
                SweepState.ring(ctx, c, RING / 2f, RING / 2f - 1.5f, 3f, left(e), Colors.withAlpha(tone, a));
                icon(ctx, e, c - 11, RING / 2f - 11, 22, a);
                HudKit.textCentered(ctx, this, time(e), c, RING + 9.5f, HudKit.SMALL, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
                continue;
            }
            float rw = rowWidth(e);
            float x = alignment() == Align.CENTER ? (w - rw) / 2f : 0f;
            // One stack, one width: the capsules line up on both sides.
            rw = alignment() == Align.CENTER ? rw : w;
            float y = i * (H + GAP);
            HudKit.surface(ctx, this, x, y, rw, H, HudKit.PILL_R, a);
            icon(ctx, e, x + 9, y + (H - ICON) / 2f - 1, ICON, a);
            float cy = y + H / 2f - 1;
            if (!style.is(Style.COMPACT)) {
                HudKit.text(ctx, this, label(e), x + 9 + ICON + 9, cy, HudKit.BODY, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
            }
            HudKit.textRight(ctx, this, time(e), x + rw - 13, cy, HudKit.BODY, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), a));
            if (!e.isInfinite()) {
                float lx = x + 9 + ICON + 9;
                float lw = x + rw - 13 - lx;
                Paint.fill(ctx, lx, y + H - 5.5f, lw, 2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
                Paint.fill(ctx, lx, y + H - 5.5f, Math.max(2f, lw * left(e)), 2f, 1f, Colors.withAlpha(tone, a));
            }
        }
    }
}
