package dev.aqua.client.trapping;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.visual.PlayerNametags;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/** The player you look at, as far as you can see them: health if the server sends it, armour, what they hold, how far. */
public final class TargetCard extends HudWidget {
    private final NumberSetting linger = add(new NumberSetting("linger", "Keep for", 1.5, 0, 5, 0.5).unit(" s"));
    private final BoolSetting armour = add(new BoolSetting("armour", "Armour", true));

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    @Nullable private String name;
    @Nullable private Identifier skin;
    private final ItemStack[] gear = new ItemStack[6];
    private float health = -1;
    private float maxHealth = 20;
    private double distance;
    private long seenAt;
    private boolean visible;

    public TargetCard() {
        super("target_card", "Target Card", "The player you look at, while you can see them: health if the server sends it, armour, held item and distance.",
                Icon.PERSON, false, Anchor.CENTER, 170, 60, "target", "enemy", "health", "armour", "trap");
        hide(align);
        java.util.Arrays.fill(gear, ItemStack.EMPTY);
    }

    @Override
    public Category category() {
        return Category.TRAPPING;
    }

    @Override
    protected void onDisable() {
        name = null;
    }

    @Override
    public void onTick() {
        AbstractClientPlayerEntity p = mc.player == null ? null : Sight.aimed(9);
        visible = p != null;
        if (p == null) {
            // What is remembered is what was last seen; it is dimmed and goes away soon.
            if (name != null && System.currentTimeMillis() - seenAt > linger.d() * 1000) {
                name = null;
            }
            return;
        }
        name = p.getGameProfile().name();
        skin = p.getSkin().body().texturePath();
        for (int i = 0; i < SLOTS.length; i++) {
            gear[i] = p.getEquippedStack(SLOTS[i]).copy();
        }
        health = Aqua.modules().get(PlayerNametags.class).healthOf(p);
        maxHealth = Math.max(1, p.getMaxHealth());
        distance = Sight.distance(p);
        seenAt = System.currentTimeMillis();
    }

    /** Who the card shows, or null (for the tests). */
    @Nullable
    public String shown() {
        return name;
    }

    @Override
    public boolean hasContent() {
        return name != null;
    }

    @Override
    public float width(boolean preview) {
        return 214;
    }

    @Override
    public float height(boolean preview) {
        return armour.on() ? 88 : 56;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        boolean sample = name == null;
        float w = width(preview);
        HudKit.surface(ctx, this, 0, 0, w, height(preview), HudKit.CARD_R, alpha);
        float a = sample || visible ? alpha : alpha * 0.6f;
        int text = Colors.withAlpha(Tokens.textPrimary(), a);
        int soft = Colors.withAlpha(Tokens.textSecondary(), a);
        Identifier face = sample && mc.player != null ? mc.player.getSkin().body().texturePath() : skin;
        if (face != null) {
            int c = Colors.withAlpha(0xFFFFFFFF, a);
            R2D.textureRegionNearest(ctx, face, 10, 10, 36, 36, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, c);
            R2D.textureRegionNearest(ctx, face, 10, 10, 36, 36, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, c);
        }
        HudKit.text(ctx, this, AquaFont.ellipsize(sample ? "Preview" : name, w - 56 - 52, 13f, Weight.SEMIBOLD), 56, 19, 13f, Weight.SEMIBOLD, text);
        HudKit.textRight(ctx, this, String.format(java.util.Locale.ROOT, "%.1f m", sample ? 6.5 : distance), w - 12, 19, 11.5f, Weight.MEDIUM, soft);
        float hp = sample ? 15 : health;
        if (hp >= 0) {
            float f = Math.min(1f, hp / (sample ? 20 : maxHealth));
            HudKit.bar(ctx, 56, 34, w - 56 - 46, 6, f, f > 0.5f ? 0xFF46D39A : f > 0.25f ? 0xFFFFC04D : 0xFFFF6B81, a);
            HudKit.textRight(ctx, this, String.format(java.util.Locale.ROOT, "%.1f", hp / 2), w - 12, 37, 11.5f, Weight.SEMIBOLD, text);
        } else {
            HudKit.text(ctx, this, "Health not sent by the server", 56, 37, 10.5f, Weight.MEDIUM, soft);
        }
        if (!armour.on()) {
            return;
        }
        ItemStack[] show = sample ? new ItemStack[]{new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE), new ItemStack(Items.NETHERITE_LEGGINGS),
                new ItemStack(Items.NETHERITE_BOOTS), new ItemStack(Items.NETHERITE_SWORD), new ItemStack(Items.TOTEM_OF_UNDYING)} : gear;
        float step = (w - 20 - 24) / 5f;
        for (int i = 0; i < 6; i++) {
            float x = 10 + i * step;
            R2D.round(ctx, x, 54, 24, 24, 7, Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
            if (!show[i].isEmpty()) {
                TrapHud.item(ctx, show[i], x + 3, 57, 18, true);
            }
        }
    }
}
