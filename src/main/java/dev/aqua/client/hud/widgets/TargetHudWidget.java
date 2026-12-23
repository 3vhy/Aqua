package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.render.world.NametagRenderer;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * A card for whoever you're hitting right now: face, name, health, distance, a tag for what they
 * hold, a segmented health bar and a bottom row with their totem pops, off-hand item and armour.
 * It only ever shows your current target, and hides 3 seconds after your last hit.
 */
public final class TargetHudWidget extends HudWidget {
    private final BoolSetting health = add(new BoolSetting("health", "Health number", true)
            .describe("Their health in hearts, as the server already sends it"));
    private final BoolSetting bottomRow = add(new BoolSetting("details", "Pops, off-hand and armour", true));

    private static final float W = 190f;
    private static final float PAD = 9f;
    private static final float FACE = 30f;
    private static final long SHOW_MS = 3000;

    @Nullable private LivingEntity target;
    private long lastHit;
    private final Anim shown = new Anim(0f, 200f);
    private final Anim bar = new Anim(1f, 260f);
    private final Map<UUID, Integer> pops = new HashMap<>();

    public TargetHudWidget() {
        super("target_hud", "Target HUD", "A card for the one you're hitting.", Icon.CROSSHAIR, true, Anchor.CENTER, 110, -38,
                "target", "opponent", "enemy", "health", "pvp");
        hide(align);
    }

    /** Called when you attack an entity. */
    public void onAttack(Entity e) {
        if (e instanceof LivingEntity l) {
            if (l != target) {
                bar.snap(fraction(l));
            }
            target = l;
            lastHit = System.currentTimeMillis();
        }
    }

    /** Called when a totem of undying is used by any entity you can see. */
    public void onPop(Entity e) {
        pops.merge(e.getUuid(), 1, Integer::sum);
    }

    @Override
    public void onDisable() {
        target = null;
        pops.clear();
    }

    private boolean live() {
        if (target == null || mc.world == null || target.getEntityWorld() != mc.world) {
            return false;
        }
        return System.currentTimeMillis() - lastHit < SHOW_MS && (target.isAlive() || System.currentTimeMillis() - lastHit < 800);
    }

    /** The card is composed in small units and drawn larger, so its captions stay readable. */
    @Override
    public float unitScale() {
        return 1.4f;
    }

    @Override
    public boolean hasContent() {
        shown.target(live());
        if (target != null && !live() && shown.get() < 0.01f) {
            target = null;
        }
        return shown.get() > 0.01f && target != null;
    }

    @Override
    public float width(boolean preview) {
        return W;
    }

    @Override
    public float height(boolean preview) {
        return bottomRow.on() ? 76 : 58;
    }

    private static float fraction(LivingEntity l) {
        return Math.max(0f, Math.min(1f, l.getHealth() / Math.max(1f, l.getMaxHealth())));
    }

    private static String hearts(float hp) {
        float h = Math.round(hp) / 2f;
        return h == Math.floor(h) ? String.valueOf((int) h) : String.valueOf(h);
    }

    /** "SWORD", "CRYSTAL", "TOTEM": what kind of item they hold, or null for an empty hand. */
    @Nullable
    static String itemTag(ItemStack st) {
        if (st.isEmpty()) {
            return null;
        }
        String path = Registries.ITEM.getId(st.getItem()).getPath();
        if (path.contains("totem")) {
            return "TOTEM";
        }
        int i = path.lastIndexOf('_');
        return (i >= 0 ? path.substring(i + 1) : path).toUpperCase(Locale.ROOT);
    }

    private static String shortName(ItemStack st) {
        if (st.isEmpty()) {
            return "Empty";
        }
        if (st.isOf(Items.TOTEM_OF_UNDYING)) {
            return "Totem";
        }
        return st.getName().getString();
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        boolean real = target != null && shown.get() > 0.01f;
        if (!real && !preview) {
            return;
        }
        // In the editor without a target, a sample card (with your own face when in a world).
        boolean sample = !real;
        LivingEntity e = real ? target : mc.player;
        float a = alpha * (real ? shown.get() : 1f);
        if (a <= 0.01f) {
            return;
        }
        float h = height(preview);
        HudKit.surface(ctx, this, 0, 0, W, h, 12, a);
        int text = Colors.withAlpha(Tokens.textPrimary(), a);
        int muted = Colors.withAlpha(Tokens.textSecondary(), a);
        int acc = accentColor();

        // Face
        Identifier face = null;
        if (e instanceof AbstractClientPlayerEntity p && p.getSkin() != null && p.getSkin().body() != null) {
            face = NametagRenderer.HeadIcons.icon(p.getSkin().body().texturePath());
        }
        if (face != null) {
            R2D.texture(ctx, face, PAD, PAD, FACE, FACE, Colors.withAlpha(0xFFFFFF, Math.round(a * 255)));
            Paint.border(ctx, PAD, PAD, FACE, FACE, 7, 1f, Colors.withAlpha(0xFFFFFFFF, 0.1f * a));
        } else {
            Paint.fill(ctx, PAD, PAD, FACE, FACE, 7, Colors.withAlpha(acc, 0.22f * a));
            R2D.icon(ctx, Icon.SKULL, PAD + 7, PAD + 7, 16, Colors.withAlpha(acc, a));
        }

        // Name, held-item tag
        String name = e != null && !sample ? e.getName().getString() : (e != null ? e.getName().getString() : "Opponent");
        ItemStack held = e != null ? e.getMainHandStack() : new ItemStack(Items.END_CRYSTAL);
        if (sample) {
            held = new ItemStack(Items.END_CRYSTAL);
        }
        String tag = itemTag(held);
        float tagW = 0;
        if (tag != null) {
            tagW = HudKit.width(tag, 8f, Weight.BOLD) + 12;
            float tx = W - PAD - tagW;
            Paint.fill(ctx, tx, PAD, tagW, 13, 6.5f, Colors.withAlpha(acc, 0.22f * a));
            Paint.border(ctx, tx, PAD, tagW, 13, 6.5f, 1f, Colors.withAlpha(acc, 0.55f * a));
            HudKit.text(ctx, this, tag, tx + 6, PAD + 6.5f, 8f, Weight.BOLD, Colors.withAlpha(Colors.lerp(acc, 0xFFFFFFFF, 0.45f), a));
        }
        float nx = PAD + FACE + 9;
        HudKit.text(ctx, this, AquaFont.ellipsize(name, W - nx - PAD - tagW - 6, 13f, Weight.SEMIBOLD), nx, PAD + 7, 13f, Weight.SEMIBOLD, text);

        // Health and distance
        float hp = e != null ? e.getHealth() + e.getAbsorptionAmount() : 20f;
        float frac = e != null && !sample ? fraction(e) : 1f;
        float hy = PAD + 23;
        if (health.on()) {
            HudKit.icon(ctx, this, Icon.HEART, nx, hy - 5.5f, 11, Colors.withAlpha(acc, a));
            HudKit.text(ctx, this, sample ? "10" : hearts(hp), nx + 15, hy, 12f, Weight.SEMIBOLD, text);
        }
        String dist = !sample && e != null && mc.player != null
                ? String.format(Locale.ROOT, "%.1f m", mc.player.distanceTo(e)) : "3.1 m";
        HudKit.textRight(ctx, this, dist, W - PAD, hy, 10.5f, Weight.MEDIUM, muted);

        // Segmented health bar
        float by = PAD + FACE + 7;
        float shownFrac = bar.target(frac).get();
        int segs = 4;
        float gap = 3;
        float sw = (W - PAD * 2 - gap * (segs - 1)) / segs;
        for (int i = 0; i < segs; i++) {
            float sx = PAD + i * (sw + gap);
            float f = Math.max(0f, Math.min(1f, shownFrac * segs - i));
            Paint.fill(ctx, sx, by, sw, 3.5f, 1.75f, Colors.withAlpha(0xFFFFFFFF, 0.1f * a));
            if (f > 0.001f) {
                Paint.gradientH(ctx, sx, by, Math.max(3.5f, sw * f), 3.5f, 1.75f, Colors.withAlpha(accent.on() ? Tokens.gradientStart() : Tokens.textSecondary(), a),
                        Colors.withAlpha(accent.on() ? Tokens.gradientEnd() : Tokens.textPrimary(), a));
            }
        }

        if (bottomRow.on()) {
            float ry = by + 17;
            int popCount = e != null && !sample ? pops.getOrDefault(e.getUuid(), 0) : 0;
            float x = PAD;
            HudKit.icon(ctx, this, Icon.SPARKLE, x, ry - 5.5f, 11, muted);
            x += 15;
            x += HudKit.text(ctx, this, String.valueOf(popCount), x, ry, 11f, Weight.SEMIBOLD, text);
            HudKit.text(ctx, this, popCount == 1 ? "pop" : "pops", x + 3, ry + 0.5f, 9.5f, Weight.MEDIUM, muted);
            ItemStack off = e != null && !sample ? e.getOffHandStack() : new ItemStack(Items.TOTEM_OF_UNDYING);
            float mx = W / 2f - 22;
            if (!off.isEmpty()) {
                ArmorWidget.item(ctx, off, mx, ry - 6.5f, 13);
            }
            HudKit.text(ctx, this, AquaFont.ellipsize(shortName(off), 52, 11f, Weight.SEMIBOLD), mx + 16, ry, 11f, Weight.SEMIBOLD, text);
            int armour = e != null && !sample ? Math.round(Math.min(20, e.getArmor()) * 5f) : 100;
            String ar = armour + "%";
            float aw = HudKit.width(ar, 11f, Weight.SEMIBOLD);
            HudKit.icon(ctx, this, Icon.SHIELD, W - PAD - aw - 15, ry - 5.5f, 11, Colors.withAlpha(acc, a));
            HudKit.textRight(ctx, this, ar, W - PAD, ry, 11f, Weight.SEMIBOLD, text);
        }
    }
}
