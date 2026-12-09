package dev.aqua.client.hud.hotbar;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;

/**
 * Custom Hotbar: Minecraft's hotbar without its slot boxes. The nine items sit evenly on a clear
 * row with the off-hand a little apart; the selected slot is a soft accent square that slides
 * from slot to slot; damageable items get a thin durability line and stack counts use Aqua's font.
 * The experience bar becomes a thin accent line with the level in a small round badge, and the
 * held item's name shows above in the accent for a couple of seconds.
 *
 * <p>It is drawn where vanilla's hotbar is, in the same units, so hearts, armour and hunger stay
 * exactly where they are. Off, the vanilla hotbar is untouched. Spectators always get vanilla's.
 */
public final class CustomHotbar extends Module {
    public enum Highlight implements EnumSetting.Displayable {
        BOX("Box"), UNDERLINE("Underline"), GLOW("Glow");
        final String l;

        Highlight(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public final NumberSetting scale = add(new NumberSetting("scale", "Scale", 1.0, 0.75, 1.5, 0.05).unit("x"));
    public final NumberSetting spacing = add(new NumberSetting("spacing", "Spacing", 20, 16, 26, 1)
            .describe("Distance between slots; vanilla's is 20"));
    public final EnumSetting<Highlight> highlight = add(new EnumSetting<>("highlight", "Selected slot", Highlight.BOX));
    public final BoolSetting durability = add(new BoolSetting("durability", "Durability bars", true));
    public final BoolSetting xpLine = add(new BoolSetting("xp_line", "Experience line", true)
            .describe("A thin accent line with your level in a badge, instead of the green bar"));
    public final BoolSetting itemName = add(new BoolSetting("item_name", "Held item name", true)
            .describe("The item's name above the hotbar in your accent, for two seconds"));

    private final Spring slide = new Spring(4f, Motion.SNAPPY);
    private boolean placed;
    private int lastSlot = -1;
    private ItemStack lastStack = ItemStack.EMPTY;
    private long nameShownAt;

    public CustomHotbar() {
        super("hotbar", "Custom Hotbar", "A clean hotbar with a sliding highlight.", Category.HUD, false,
                "hotbar", "custom hotbar", "slots", "experience", "xp");
        hideFromModuleList();
    }

    /** Whether to draw the custom hotbar for this player (spectators keep vanilla's). */
    public boolean active(PlayerEntity p) {
        return isEnabled() && p != null && !p.isSpectator();
    }

    private float s() {
        return scale.f();
    }

    private float step() {
        return spacing.f() * s();
    }

    // ------------------------------------------------------------------ hotbar

    public void renderHotbar(DrawContext ctx, RenderTickCounter tick, PlayerEntity p) {
        float sw = ctx.getScaledWindowWidth();
        float sh = ctx.getScaledWindowHeight();
        float cx = sw / 2f;
        float k = s();
        float step = step();
        float item = 16 * k;
        float cy = sh - 11 * Math.max(1f, k);
        int sel = p.getInventory().getSelectedSlot();

        // Selected slot: slides between slots.
        if (!placed) {
            slide.snap(sel);
            placed = true;
        }
        float hx = cx + (slide.target(sel).get() - 4) * step;
        int acc = Tokens.accent();
        float hw = Math.min(step - 1.5f * k, 20 * k);
        float hh = item + 4 * k;
        switch (highlight.get()) {
            case BOX -> {
                Paint.fill(ctx, hx - hw / 2f, cy - hh / 2f, hw, hh, 3.2f * k, Colors.withAlpha(acc, 0.25f));
                Paint.border(ctx, hx - hw / 2f, cy - hh / 2f, hw, hh, 3.2f * k, 0.7f, Colors.withAlpha(acc, 0.95f));
            }
            case UNDERLINE -> Paint.fill(ctx, hx - 6 * k, cy + item / 2f + 2.2f * k, 12 * k, 1.3f * k, 0.65f * k, acc);
            case GLOW -> {
                Paint.glow(ctx, hx - hw / 2f + 2, cy - hh / 2f + 2, hw - 4, hh - 4, 4 * k, 6 * k, Colors.withAlpha(acc, 0.45f));
                Paint.fill(ctx, hx - hw / 2f, cy - hh / 2f, hw, hh, 3.2f * k, Colors.withAlpha(acc, 0.14f));
            }
        }

        float tickDelta = tick.getTickProgress(true);
        for (int i = 0; i < 9; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (!st.isEmpty()) {
                slot(ctx, p, st, cx + (i - 4) * step, cy, k, tickDelta, i + 1);
            }
        }
        ItemStack off = p.getOffHandStack();
        if (!off.isEmpty()) {
            boolean left = p.getMainArm() == Arm.RIGHT;
            float ox = left ? cx - 4 * step - step - 9 * k : cx + 4 * step + step + 9 * k;
            slot(ctx, p, off, ox, cy, k, tickDelta, 10);
        }
        trackName(p, sel);
    }

    /** One item centred at (x, cy) with its pop-in bounce, count, durability line and cooldown. */
    private void slot(DrawContext ctx, PlayerEntity p, ItemStack st, float x, float cy, float k, float tickDelta, int seed) {
        float item = 16 * k;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x - item / 2f, cy - item / 2f);
        ctx.getMatrices().scale(k, k);
        float bob = st.getBobbingAnimationTime() - tickDelta;
        if (bob > 0f) {
            float g = 1f + bob / 5f;
            ctx.getMatrices().translate(8, 12);
            ctx.getMatrices().scale(1f / g, (g + 1f) / 2f);
            ctx.getMatrices().translate(-8, -12);
        }
        ctx.drawItem(p, st, 0, 0, seed);
        ctx.getMatrices().popMatrix();

        float cd = p.getItemCooldownManager().getCooldownProgress(st, tickDelta);
        if (cd > 0f) {
            float h = item * cd;
            Paint.fill(ctx, x - item / 2f, cy + item / 2f - h, item, h, 1.5f * k, 0x7FFFFFFF);
        }
        if (durability.on() && st.isDamageable()) {
            float frac = 1f - st.getDamage() / (float) st.getMaxDamage();
            HudKit.bar(ctx, x - 6 * k, cy + item / 2f + 1.4f * k, 12 * k, 1.1f * k, frac, HudKit.durabilityColor(frac), 1f);
        }
        if (st.getCount() > 1) {
            String n = String.valueOf(st.getCount());
            float size = 6.4f * k;
            float tw = AquaFont.width(n, size, Weight.BOLD);
            float tx = x + item / 2f + 1 * k - tw;
            float ty = cy + item / 2f - AquaFont.height(size, Weight.BOLD) + 1.6f * k;
            AquaFont.draw(ctx, n, tx + 0.45f, ty + 0.55f, size, Weight.BOLD, 0xAA000000);
            AquaFont.draw(ctx, n, tx, ty, size, Weight.BOLD, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------ experience

    /** The thin experience line with the level badge (instead of vanilla's bar and number). */
    public void renderXp(DrawContext ctx, PlayerEntity p) {
        float sw = ctx.getScaledWindowWidth();
        float sh = ctx.getScaledWindowHeight();
        float cx = sw / 2f;
        float w = 182;
        float y = sh - 26.5f;
        float prog = Math.max(0f, Math.min(1f, p.experienceProgress));
        Paint.fill(ctx, cx - w / 2f, y, w, 1.3f, 0.65f, 0x66000000);
        if (prog > 0.002f) {
            Paint.gradientH(ctx, cx - w / 2f, y, Math.max(1.3f, w * prog), 1.3f, 0.65f, Tokens.gradientStart(), Tokens.gradientEnd());
        }
        int level = p.experienceLevel;
        if (level > 0) {
            String t = String.valueOf(level);
            float size = 6f;
            float tw = AquaFont.width(t, size, Weight.BOLD);
            float bw = Math.max(9f, tw + 6f);
            float bh = 8.5f;
            float by = y + 0.65f - bh / 2f;
            Paint.fill(ctx, cx - bw / 2f, by, bw, bh, bh / 2f, 0xE60E0A16);
            Paint.border(ctx, cx - bw / 2f, by, bw, bh, bh / 2f, 0.5f, Colors.withAlpha(Tokens.accent(), 0.6f));
            AquaFont.draw(ctx, t, cx - tw / 2f, by + bh / 2f - AquaFont.height(size, Weight.BOLD) / 2f, size, Weight.BOLD, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------ held item name

    private void trackName(PlayerEntity p, int sel) {
        ItemStack st = p.getMainHandStack();
        if (sel != lastSlot || !ItemStack.areItemsAndComponentsEqual(st, lastStack)) {
            if (!st.isEmpty()) {
                nameShownAt = System.currentTimeMillis();
            }
            lastSlot = sel;
            lastStack = st.copy();
        }
    }

    /** "• Trident" above the hotbar in the accent, fading out after about two seconds. */
    public void renderItemName(DrawContext ctx, PlayerEntity p, boolean statusBars) {
        ItemStack st = p.getMainHandStack();
        if (st.isEmpty()) {
            return;
        }
        long age = System.currentTimeMillis() - nameShownAt;
        float a = age < 1700 ? 1f : 1f - (age - 1700) / 400f;
        if (a <= 0.01f) {
            return;
        }
        float sw = ctx.getScaledWindowWidth();
        float sh = ctx.getScaledWindowHeight();
        String t = "• " + st.getName().getString();
        float size = 7f;
        float tw = AquaFont.width(t, size, Weight.SEMIBOLD);
        float y = sh - 59 + (statusBars ? 0 : 14) + 1;
        int acc = Colors.lerp(Tokens.accent(), 0xFFFFFFFF, 0.25f);
        AquaFont.draw(ctx, t, sw / 2f - tw / 2f + 0.4f, y + 0.5f, size, Weight.SEMIBOLD, Colors.withAlpha(0xFF000000, 0.55f * a));
        AquaFont.draw(ctx, t, sw / 2f - tw / 2f, y, size, Weight.SEMIBOLD, Colors.withAlpha(acc, a));
    }

    @Override
    protected void onEnable() {
        placed = false;
    }
}
