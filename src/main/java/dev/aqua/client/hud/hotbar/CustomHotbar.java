package dev.aqua.client.hud.hotbar;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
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
 * Custom Hotbar: Minecraft's hotbar without its stone frame. Each of the nine slots sits on its own
 * soft frosted tile with the off-hand a little apart, and the row floats a few pixels above the
 * bottom of the screen; the selected slot is an accent tile that slides from slot to slot; damageable
 * items get a thin durability line and stack counts use Aqua's font. The experience bar becomes a
 * thin accent line with the level in a small dark badge, and the held item's name shows above in the
 * accent for a couple of seconds.
 *
 * <p>It is drawn in vanilla's units. Raising the row lifts hearts, armour, hunger, air and the
 * experience bar by the same amount ({@link #lift()}, applied in {@code Hooks}), so they keep their
 * distance from it. Off, the vanilla hotbar is untouched. Spectators always get vanilla's.
 */
public final class CustomHotbar extends Module {
    public enum Highlight implements EnumSetting.Displayable {
        OUTLINE("Outline"), BOX("Box"), UNDERLINE("Underline"), GLOW("Glow");
        final String l;

        Highlight(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Slots implements EnumSetting.Displayable {
        SQUARE("Square"), ROUNDED("Rounded"), CIRCLE("Circle"), NONE("None");
        final String l;

        Slots(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    /** Space between the bottom of the screen and the bottom of the tiles. */
    private static final float BOTTOM = 7.5f;

    public final NumberSetting scale = add(new NumberSetting("scale", "Scale", 1.0, 0.75, 1.5, 0.05).unit("x"));
    public final NumberSetting spacing = add(new NumberSetting("spacing", "Spacing", 20, 16, 26, 1)
            .describe("Distance between slots; vanilla's is 20"));
    public final EnumSetting<Slots> slots = add(new EnumSetting<>("slots", "Slot backgrounds", Slots.SQUARE)
            .describe("Square: dark see-through slots with a thin outline, as in the reference; or a soft frosted tile"));
    public final EnumSetting<Highlight> highlight = add(new EnumSetting<>("highlight", "Selected slot", Highlight.OUTLINE));
    public final NumberSetting slideMs = add(new NumberSetting("slide_ms", "Slide time", 70, 0, 200, 10).unit("ms")
            .describe("How long the highlight takes to reach a new slot; 0 jumps straight there"));
    public final BoolSetting durability = add(new BoolSetting("durability", "Durability bars", true));
    public final BoolSetting xpLine = add(new BoolSetting("xp_line", "Experience line", true)
            .describe("A thin accent line with your level in a badge, instead of the green bar"));
    public final BoolSetting itemName = add(new BoolSetting("item_name", "Held item name", true)
            .describe("The item's name above the hotbar in your accent, for two seconds"));

    /** The highlight's slide: critically damped, so it lands on the slot without bouncing past it. */
    private final Spring slide = new Spring(4f, slideMotion(70));
    private int slideMsUsed = 70;
    private boolean placed;
    private int lastSlot = -1;
    private ItemStack lastStack = ItemStack.EMPTY;
    private long nameShownAt;

    public CustomHotbar() {
        super("hotbar", "Custom Hotbar", "A clean hotbar with a sliding highlight.", Category.HUD, true,
                "hotbar", "custom hotbar", "slots", "experience", "xp");
        hideFromModuleList();
    }

    /**
     * The highlight's motion for a slide of {@code ms} milliseconds: a critically damped spring,
     * which settles in about its period and never overshoots the slot.
     */
    public static Motion slideMotion(int ms) {
        return new Motion(Math.max(0.02f, ms / 1000f), 1f);
    }

    /** Where the highlight is, in slots (0 to 8), as last drawn. */
    public float highlightSlot() {
        return slide.peek();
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

    /** Side of one slot's tile. */
    public float tile() {
        float k = s();
        if (slots.is(Slots.SQUARE)) {
            // Square slots almost touch, like the vanilla row they replace.
            return Math.min(19f * k, step() - 0.8f * k);
        }
        return Math.min(18f * k, step() - 1.2f * k);
    }

    /** Centre line of the row, in GUI units from the top. */
    private float rowY(float sh) {
        return sh - BOTTOM - tile() / 2f;
    }

    /** Top and bottom of the row's tiles (for covers drawn over the hotbar). */
    public float[] rowBounds(float sh) {
        return new float[]{sh - BOTTOM - tile(), sh - BOTTOM};
    }

    /**
     * How far the bars above the hotbar (hearts, armour, hunger, air, experience, the held item's
     * name) move up while the custom hotbar is on, so they keep their distance from the raised row.
     */
    public float lift() {
        return Math.max(0f, BOTTOM + tile() - 19.5f);
    }

    private float radius(float t) {
        if (slots.is(Slots.SQUARE)) {
            return 1.2f * s();
        }
        return slots.is(Slots.CIRCLE) ? t / 2f : Math.min(t / 2f, 4.5f * s());
    }

    // ------------------------------------------------------------------ hotbar

    public void renderHotbar(DrawContext ctx, RenderTickCounter tick, PlayerEntity p) {
        float sw = ctx.getScaledWindowWidth();
        float sh = ctx.getScaledWindowHeight();
        float cx = sw / 2f;
        float k = s();
        float step = step();
        float cy = rowY(sh);
        float t = tile();
        float r = radius(t);
        int sel = p.getInventory().getSelectedSlot();
        boolean left = p.getMainArm() == Arm.RIGHT;
        float ox = left ? cx - 5 * step - 9 * k : cx + 5 * step + 9 * k;
        ItemStack off = p.getOffHandStack();

        // A frosted tile behind every slot (and the off-hand while it holds something).
        if (slots.is(Slots.SQUARE)) {
            // Flat dark slots with a thin light outline (no glass), side by side.
            for (int i = 0; i < 9; i++) {
                squareAt(ctx, cx + (i - 4) * step, cy, t, r, k);
            }
            if (!off.isEmpty()) {
                squareAt(ctx, ox, cy, t, r, k);
            }
        } else if (!slots.is(Slots.NONE)) {
            int bg = Aqua.theme().hudBg(0.38f);
            for (int i = 0; i < 9; i++) {
                tileAt(ctx, cx + (i - 4) * step, cy, t, r, bg);
            }
            if (!off.isEmpty()) {
                tileAt(ctx, ox, cy, t, r, bg);
            }
        }

        // Selected slot: slides between slots.
        int ms = slideMs.i();
        if (!placed || ms <= 0) {
            slide.snap(sel);
            placed = true;
        }
        if (ms != slideMsUsed) {
            slideMsUsed = ms;
            slide.motion(slideMotion(ms));
        }
        float hx = cx + (slide.target(sel).get() - 4) * step;
        int acc = Tokens.accent();
        float hx0 = hx - t / 2f;
        float hy0 = cy - t / 2f;
        switch (highlight.get()) {
            case OUTLINE -> {
                Paint.fill(ctx, hx0, hy0, t, t, r, 0x14FFFFFF);
                Paint.border(ctx, hx0 - 0.4f * k, hy0 - 0.4f * k, t + 0.8f * k, t + 0.8f * k, r + 0.4f * k, 1.1f * k, 0xF2FFFFFF);
            }
            case BOX -> {
                Paint.fill(ctx, hx0, hy0, t, t, r, Colors.withAlpha(acc, 0.38f));
                Paint.border(ctx, hx0, hy0, t, t, r, 0.6f, Colors.withAlpha(Colors.lerp(acc, 0xFFFFFFFF, 0.25f), 0.5f));
            }
            case UNDERLINE -> Paint.fill(ctx, hx - 6 * k, hy0 + t - 1.9f * k, 12 * k, 1.3f * k, 0.65f * k, acc);
            case GLOW -> {
                Paint.glow(ctx, hx0 + 2, hy0 + 2, t - 4, t - 4, r, 6 * k, Colors.withAlpha(acc, 0.45f));
                Paint.fill(ctx, hx0, hy0, t, t, r, Colors.withAlpha(acc, 0.16f));
            }
        }

        float tickDelta = tick.getTickProgress(true);
        for (int i = 0; i < 9; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (!st.isEmpty()) {
                slot(ctx, p, st, cx + (i - 4) * step, cy, k, tickDelta, i + 1);
            }
        }
        if (!off.isEmpty()) {
            slot(ctx, p, off, ox, cy, k, tickDelta, 10);
        }
        trackName(p, sel);
    }

    private static void squareAt(DrawContext ctx, float x, float cy, float t, float r, float k) {
        Paint.fill(ctx, x - t / 2f, cy - t / 2f, t, t, r, 0x6B000000);
        Paint.border(ctx, x - t / 2f, cy - t / 2f, t, t, r, 0.55f * k, 0x47FFFFFF);
    }

    /**
     * Once, on the first start of 1.3.1: switches the custom hotbar on in its new square style, since
     * profiles saved by earlier versions keep it off (the vanilla stone hotbar).
     */
    public void upgradeOnce(java.nio.file.Path configDir) {
        java.nio.file.Path marker = configDir.resolve(".aqua-hotbar-1.3.1");
        if (java.nio.file.Files.exists(marker)) {
            return;
        }
        slots.set(Slots.SQUARE);
        highlight.set(Highlight.OUTLINE);
        setEnabled(true, false);
        try {
            java.nio.file.Files.createFile(marker);
        } catch (java.io.IOException ignored) {
            // It is tried again next start; harmless.
        }
    }

    private static void tileAt(DrawContext ctx, float x, float cy, float t, float r, int bg) {
        Glass.hud(ctx, x - t / 2f, cy - t / 2f, t, t, r, bg);
        Paint.border(ctx, x - t / 2f, cy - t / 2f, t, t, r, 0.5f, 0x0DFFFFFF);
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
            // Pale like the reference: the usual green-to-red, washed towards white.
            int dc = Colors.lerp(HudKit.durabilityColor(frac), 0xFFFFFFFF, 0.4f);
            HudKit.bar(ctx, x - 6 * k, cy + item / 2f - 0.3f * k, 12 * k, 1.2f * k, frac, dc, 1f);
        }
        if (st.getCount() > 1) {
            String n = String.valueOf(st.getCount());
            float size = 6.4f * k;
            float tw = AquaFont.width(n, size, Weight.BOLD);
            float tx = x + item / 2f + 0.6f * k - tw;
            float ty = cy + item / 2f - AquaFont.height(size, Weight.BOLD) + 1.2f * k;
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
        float lh = 2f;
        // In vanilla's place (Hooks lifts it with the bars above).
        float y = sh - 26.5f - lh / 2f;
        float prog = Math.max(0f, Math.min(1f, p.experienceProgress));
        Paint.fill(ctx, cx - w / 2f, y, w, lh, lh / 2f, 0x80000000);
        if (prog > 0.002f) {
            Paint.gradientH(ctx, cx - w / 2f, y, Math.max(lh, w * prog), lh, lh / 2f, Tokens.gradientStart(), Tokens.gradientEnd());
        }
        int level = p.experienceLevel;
        if (level > 0) {
            String t = String.valueOf(level);
            float size = 6f;
            float tw = AquaFont.width(t, size, Weight.BOLD);
            float bw = Math.max(9f, tw + 6f);
            float bh = 9f;
            // Where vanilla prints the level: just above the line, between hearts and hunger.
            float by = y + lh / 2f - 5.4f - bh / 2f;
            Paint.fill(ctx, cx - bw / 2f, by, bw, bh, bh / 2f, 0xEB120E1A);
            Paint.border(ctx, cx - bw / 2f, by, bw, bh, bh / 2f, 0.5f, 0x1FFFFFFF);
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
