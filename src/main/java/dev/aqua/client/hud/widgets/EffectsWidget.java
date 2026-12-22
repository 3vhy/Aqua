package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.util.TextUtil;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

import java.util.ArrayList;
import java.util.List;

/**
 * Your own status effects, one capsule each: the effect's icon, its name and level
 * ({@code Night Vision II}), the time left, and an outline tinted in the effect's colour.
 */
public final class EffectsWidget extends HudWidget {
    public final BoolSetting hideVanilla = add(new BoolSetting("hide_vanilla", "Hide vanilla effect icons", true));
    private final BoolSetting blinkEnding = add(new BoolSetting("blink", "Pulse when ending", true));
    private final BoolSetting tint = add(new BoolSetting("tint", "Tinted outline", true).describe("Each capsule outlined in its effect's colour"));

    private static final float H = 26f;
    private static final float GAP = 5f;
    private static final float ICON = 18f;
    private static final String[] ROMAN = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};

    public EffectsWidget() {
        super("effects", "Potion Effects", "Your status effects and the time left.", Icon.FLASK, true, Anchor.TOP_LEFT, 10, 190,
                "potions", "potion effects", "status", "effects");
    }

    private List<StatusEffectInstance> list(boolean preview) {
        List<StatusEffectInstance> out = new ArrayList<>();
        if (mc.player != null) {
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                if (e.shouldShowIcon()) {
                    out.add(e);
                }
            }
        }
        if (out.isEmpty() && preview) {
            out.add(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 20 * 89, 1));
            out.add(new StatusEffectInstance(StatusEffects.SPEED, 20 * 45, 0));
        }
        out.sort((a, b) -> Integer.compare(b.getDuration(), a.getDuration()));
        return out;
    }

    private static String label(StatusEffectInstance e) {
        String n = e.getEffectType().value().getName().getString();
        int amp = e.getAmplifier();
        return n + (amp > 0 && amp < ROMAN.length ? ROMAN[amp] : (amp > 0 ? " " + (amp + 1) : ""));
    }

    private static String time(StatusEffectInstance e) {
        return TextUtil.duration(e.isInfinite() ? -1 : e.getDuration());
    }

    private float pillWidth(StatusEffectInstance e) {
        return 8 + ICON + 8 + HudKit.width(label(e), 13f, Weight.SEMIBOLD) + 10 + HudKit.width(time(e), 12f, Weight.MEDIUM) + 10;
    }

    @Override
    public boolean hasContent() {
        return !list(false).isEmpty();
    }

    @Override
    public float width(boolean preview) {
        float w = 100;
        for (StatusEffectInstance e : list(preview)) {
            w = Math.max(w, pillWidth(e));
        }
        return w;
    }

    @Override
    public float height(boolean preview) {
        int n = Math.max(1, list(preview).size());
        return n * H + (n - 1) * GAP;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        List<StatusEffectInstance> l = list(preview);
        float w = width(preview);
        for (int i = 0; i < l.size(); i++) {
            StatusEffectInstance e = l.get(i);
            float pw = pillWidth(e);
            float x = alignX(pw, w);
            float y = i * (H + GAP);
            float a = alpha;
            if (blinkEnding.on() && !e.isInfinite() && e.getDuration() < 200) {
                a *= 0.55f + 0.45f * (float) Math.abs(Math.sin(System.currentTimeMillis() / 250.0));
            }
            HudKit.surface(ctx, this, x, y, pw, H, 9, a);
            if (tint.on()) {
                int c = e.getEffectType().value().getColor() | 0xFF000000;
                Paint.border(ctx, x, y, pw, H, 9, 1.2f, Colors.withAlpha(c, 0.75f * a));
            }
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x + 8, y + (H - ICON) / 2f);
            ctx.getMatrices().scale(ICON / 18f, ICON / 18f);
            ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(e.getEffectType()), 0, 0, 18, 18,
                    Colors.withAlpha(0xFFFFFF, Math.round(a * 255)));
            ctx.getMatrices().popMatrix();
            float tx = x + 8 + ICON + 8;
            tx += HudKit.text(ctx, this, label(e), tx, y + H / 2f, 13f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
            HudKit.text(ctx, this, time(e), tx + 10, y + H / 2f, 12f, Weight.MEDIUM, Colors.withAlpha(Tokens.textSecondary(), a));
        }
    }
}
