package dev.aqua.client.hud.hotbar;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.RangedWeaponItem;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import org.jetbrains.annotations.Nullable;

/**
 * Custom Hotbar: the whole bottom of the screen as one liquid glass composition. The nine slots sit
 * on a glass dock whose selected item grows like an icon in a dock while a lens glides from slot to
 * slot; above it, in the same width, a thin experience line and glass bars for health, armour,
 * hunger, air and your mount; then a chip with the held item's name. The off-hand has its own tile
 * on the side Minecraft puts it, arrows and totems are counted on the other side.
 *
 * <p>Everything is laid out from one set of measures ({@link Look}) in GUI units from the bottom
 * centre of the screen, times the module's scale, so nothing shifts between GUI scales. Spectators
 * keep Minecraft's own hotbar; in Creative only the dock is drawn. While the chat is open the
 * composition rises above its text box.
 */
public final class CustomHotbar extends Module {
    /** Measures of one style, in GUI units at scale 1. */
    private record Look(float pitch, float padX, float padY, float radius, float slotRadius, boolean bar, float tile) {
        float height() {
            return pitch + padY * 2;
        }
    }

    public enum Style implements EnumSetting.Displayable {
        SLOTS("Glass slots", new Look(20.5f, 2f, 2f, 7f, 4.5f, true, 18.2f)),
        DOCK("Glass dock", new Look(20f, 3f, 2.5f, 8.5f, 6f, true, 0f)),
        PILL("Pill", new Look(20f, 5f, 2.5f, 12.5f, 10f, true, 0f)),
        TILES("Tiles", new Look(22f, 0f, 0f, 6f, 6f, false, 20f)),
        COMPACT("Compact", new Look(17.5f, 2f, 1.5f, 6.5f, 5f, true, 0f)),
        MINIMAL("Minimal", new Look(20f, 0f, 1f, 6f, 6f, false, 0f)),
        CLASSIC("Classic", new Look(20f, 0f, 0f, 1.5f, 1.5f, false, 19.4f));
        final String l;
        final Look look;

        Style(String l, Look look) {
            this.l = l;
            this.look = look;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Highlight implements EnumSetting.Displayable {
        OUTLINE("Outline"), BOX("Accent"), UNDERLINE("Underline"), GLOW("Glow"), GLASS("Glass lens");
        final String l;

        Highlight(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Bars implements EnumSetting.Displayable {
        GLASS("Glass bars"), VANILLA("Minecraft's hearts");
        final String l;

        Bars(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Numbers implements EnumSetting.Displayable {
        HEARTS("Hearts (10)"), POINTS("Points (20)"), OFF("Off");
        final String l;

        Numbers(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    /** Space under the dock, between the parts, and between two bars, in GUI units. */
    private static final float MARGIN = 4f;
    private static final float GAP = 3f;
    private static final float ROW_GAP = 2f;
    private static final float ROW_H = 9f;
    private static final float XP_H = 2.2f;
    /** Half the space between the left and right bars: the level number stands in it. */
    private static final float CENTRE = 13f;
    private static final float CHIP_H = 13f;

    public final EnumSetting<Style> style = add(new EnumSetting<>("look", "Style", Style.SLOTS));
    public final NumberSetting scale = add(new NumberSetting("scale", "Scale", 1.0, 0.75, 1.5, 0.05).unit("x"));
    public final NumberSetting spacing = add(new NumberSetting("spacing", "Spacing", 20, 16, 26, 1)
            .describe("Distance between slots; 20 is the style's own"));
    public final NumberSetting glass = add(new NumberSetting("glass", "Glass strength", 0.5, 0.0, 1.0, 0.05)
            .describe("From clear glass to dark glass"));
    public final EnumSetting<Highlight> highlight = add(new EnumSetting<>("selected", "Selected slot", Highlight.BOX));
    public final NumberSetting magnify = add(new NumberSetting("magnify", "Magnify", 0.2, 0.0, 0.5, 0.05)
            .describe("How much the selected item grows, like an icon in a dock").visibleWhen(() -> !style().is(Style.SLOTS)));
    public final NumberSetting slideMs = add(new NumberSetting("slide_ms", "Slide time", 70, 0, 200, 10).unit("ms")
            .describe("How long the highlight takes to reach a new slot; 0 jumps straight there"));
    public final EnumSetting<Bars> bars = add(new EnumSetting<>("bars", "Health and hunger", Bars.GLASS)
            .describe("Smooth glass bars, or Minecraft's own icons above the dock"));
    public final EnumSetting<Numbers> numbers = add(new EnumSetting<>("numbers", "Numbers on the bars", Numbers.HEARTS)
            .visibleWhen(() -> bars.is(Bars.GLASS)));
    public final BoolSetting xpLine = add(new BoolSetting("xp_line", "Experience line", true)
            .describe("A thin line with your level above it, instead of the green bar"));
    public final BoolSetting itemName = add(new BoolSetting("item_name", "Held item name", true)
            .describe("A chip with the item's name for two seconds after you switch"));
    public final BoolSetting durability = add(new BoolSetting("durability", "Durability bars", true));
    public final BoolSetting cooldowns = add(new BoolSetting("cooldowns", "Cooldown sweep", true)
            .describe("Pearls, shields and other items on cooldown unwind like a clock"));
    public final BoolSetting arrows = add(new BoolSetting("arrows", "Arrow count", true).describe("While you hold a bow or crossbow"));
    public final BoolSetting totems = add(new BoolSetting("totems", "Totem count", true).describe("While you carry any"));
    public final BoolSetting food = add(new BoolSetting("food", "Food count", false).describe("Everything edible you carry"));
    public final NumberSetting offsetX = add(new NumberSetting("offset_x", "Move sideways", 0, -400, 400, 1)
            .describe("Or drag the hotbar in the HUD editor"));
    public final NumberSetting offsetY = add(new NumberSetting("offset_y", "Move up", 0, 0, 200, 1));

    private EnumSetting<Style> style() {
        return style;
    }

    /** The highlight's slide: critically damped, so it lands on the slot without bouncing past it. */
    private final Spring slide = new Spring(4f, slideMotion(70));
    private int slideMsUsed = 70;
    private boolean placed;
    private int lastSlot = -1;
    private ItemStack lastStack = ItemStack.EMPTY;
    private long nameShownAt;
    private final Anim nameWidth = new Anim(60f, 160f);
    private final Anim chat = new Anim(0f, 160f);
    private final Anim rowsTop = new Anim(0f, 200f);
    private boolean topPlaced;

    private final GlassBar health = new GlassBar();
    private final GlassBar armour = new GlassBar();
    private final GlassBar hunger = new GlassBar();
    private final GlassBar air = new GlassBar();
    private final GlassBar mount = new GlassBar();

    private final float[] slotX = new float[9];
    private final float[] slotScale = new float[9];
    /** The dock's rectangle and everything drawn, in GUI units, from the last frame. */
    private final float[] dock = new float[4];
    private final float[] all = new float[4];

    /** What eating the held food would add (hunger, saturation, health), set by Food Preview; 0 = nothing. */
    public float previewFood;
    public float previewSaturation;
    public float previewHealth;

    private int suppliesTick = -1;
    private int arrowCount;
    private int totemCount;
    private int foodCount;
    private ItemStack foodIcon = ItemStack.EMPTY;
    private static final ItemStack ARROW = new ItemStack(Items.ARROW);
    private static final ItemStack TOTEM = new ItemStack(Items.TOTEM_OF_UNDYING);

    public CustomHotbar() {
        super("hotbar", "Custom Hotbar", "A liquid glass dock with your health, hunger, armour and experience.", Category.HUD, true,
                "hotbar", "custom hotbar", "slots", "experience", "xp", "health bar", "hunger", "hearts", "dock");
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

    /** Whether health, hunger and the other status icons are drawn here instead of by Minecraft. */
    public boolean drawsBars() {
        return bars.is(Bars.GLASS);
    }

    /** The bar that shows {@code what} ("health", "hunger", ...) as last drawn: fill 0..1 and flash 0..1. */
    public float[] barState(String what) {
        GlassBar b = switch (what) {
            case "health" -> health;
            case "armour" -> armour;
            case "hunger" -> hunger;
            case "air" -> air;
            default -> mount;
        };
        return new float[]{b.fillLevel(), b.flashLevel(), b.shown.get(), b.tone};
    }

    // ------------------------------------------------------------------ measures

    private Look look() {
        return style.get().look;
    }

    private float pitch() {
        return Math.max(16f, look().pitch + spacing.f() - 20f);
    }

    private float height() {
        return pitch() + look().padY * 2;
    }

    private float magnifyBy() {
        // The even slots stay even.
        return style.is(Style.SLOTS) ? 0f : magnify.f();
    }

    /** Extra row width that makes room for the magnified item and its neighbours. */
    private float room() {
        return pitch() * magnifyBy() * (1f + 2f * falloff(1f));
    }

    private float barWidth() {
        return pitch() * 9 + room() + look().padX * 2;
    }

    /** The scale in use: the setting, or less when the window is too narrow for the bar and its sides. */
    private float k(float sw) {
        float sides = 2 * (GAP * 2 + 28f);
        return Math.min(scale.f(), Math.max(0.5f, (sw - 8f) / (barWidth() + sides)));
    }

    private static MinecraftClient client() {
        return MinecraftClient.getInstance();
    }

    private static float guiW() {
        return client().getWindow().getScaledWidth();
    }

    private static float guiH() {
        return client().getWindow().getScaledHeight();
    }

    private static boolean statusBars() {
        return client().interactionManager != null && client().interactionManager.hasStatusBars();
    }

    private static boolean experience() {
        return client().interactionManager != null && client().interactionManager.hasExperienceBar();
    }

    private static boolean jumping() {
        return client().player != null && client().player.getJumpingMount() != null;
    }

    private boolean lineShown() {
        return experience() || jumping();
    }

    private float lineHeight() {
        return !lineShown() ? 0f : xpLine.on() ? XP_H : 5f;
    }

    /** Distance from the bottom of the screen to the dock's bottom edge. */
    private float bottom(float k) {
        float wanted = MARGIN * k + offsetY.f() + 15f * chat.get();
        return Math.min(wanted, Math.max(MARGIN, guiH() - 90f * k));
    }

    private float sideways() {
        float half = barWidth() * k(guiW()) / 2f;
        float limit = Math.max(0f, guiW() / 2f - half - 2f);
        return Math.max(-limit, Math.min(limit, offsetX.f()));
    }

    /** Distance from the bottom of the screen to the bottom of the status rows. */
    private float rowsBase(float k) {
        float line = lineHeight();
        return bottom(k) + height() * k + GAP * k + (line > 0 ? (line + GAP) * k : 0f);
    }

    /** How many rows of glass bars there are now: armour, air and a mount add one. */
    private int rows(PlayerEntity p) {
        if (!statusBars() || p == null) {
            return 0;
        }
        int left = 1 + (p.getArmor() > 0 ? 1 : 0);
        int right = 1 + (ridden(p) != null ? 1 : 0) + (airShown(p) ? 1 : 0);
        return Math.max(left, right);
    }

    /** Distance from the bottom of the screen to the top of the bars (without the name chip). */
    private float top(PlayerEntity p) {
        float k = k(guiW());
        if (!statusBars()) {
            float line = lineHeight();
            return bottom(k) + height() * k + (line > 0 ? (GAP + line) * k : 0f);
        }
        if (drawsBars()) {
            int n = rows(p);
            return rowsBase(k) + (n * ROW_H + (n - 1) * ROW_GAP) * k;
        }
        float maxHealth = Math.max(p.getMaxHealth(), p.getHealth());
        int hearts = (int) Math.ceil((maxHealth + p.getAbsorptionAmount()) / 20f);
        float h = 9 + Math.max(0, hearts - 1) * Math.max(10 - (hearts - 2), 3) + (p.getArmor() > 0 ? 10 : 0);
        return rowsBase(k) + Math.max(h, airShown(p) ? 19 : 9);
    }

    /**
     * How far Minecraft's own bars (hearts, armour, hunger, air and the experience bar) move up while
     * the custom hotbar is on, so they keep their distance from it.
     */
    public float lift() {
        return Math.max(0f, rowsBase(k(guiW())) - 30f);
    }

    /** How far the experience bar moves up when it is Minecraft's own. */
    public float lineLift() {
        float k = k(guiW());
        return Math.max(0f, bottom(k) + height() * k + GAP * k - 24f);
    }

    /** How far the action bar message moves up: it sits above the name chip. */
    public float messageLift(PlayerEntity p) {
        return Math.max(0f, top(p) + 3f + CHIP_H * k(guiW()) + 3f - 62f);
    }

    /** How far chat moves up when its lines are wide enough to run into the bars. */
    public int chatLift(PlayerEntity p, float chatWidth) {
        return all[2] > 0 && chatWidth > all[0] ? (int) Math.ceil(Math.max(0f, top(p) + 2f - 40f)) : 0;
    }

    /** Sideways shift of the composition, for the vanilla parts drawn with it. */
    public float shift() {
        return sideways();
    }

    /** Distance from the bottom of the screen that the composition needs, name chip included (GUI units). */
    public float clearance(PlayerEntity p) {
        return top(p) + 3f + CHIP_H * k(guiW()) + 2f;
    }

    /** Top and bottom of the dock (for covers drawn over the hotbar). */
    public float[] rowBounds(float sh) {
        float k = k(guiW());
        float b = bottom(k);
        return new float[]{sh - b - height() * k, sh - b};
    }

    /** The whole composition's rectangle as last drawn, {x, y, width, height} in GUI units. */
    public float[] bounds() {
        return all;
    }

    /** The dock's rectangle as last drawn, {x, y, width, height} in GUI units. */
    public float[] dockBounds() {
        return dock;
    }

    /** Centre of slot {@code i} (0 to 8) as last drawn, in GUI units. */
    public float slotCentre(int i) {
        return slotX[i];
    }

    // ------------------------------------------------------------------ frame

    /** The dock, its items, the experience line and the status bars. */
    public void renderHotbar(DrawContext ctx, RenderTickCounter tick, PlayerEntity p) {
        float sw = ctx.getScaledWindowWidth();
        float sh = ctx.getScaledWindowHeight();
        chat.target(client().currentScreen instanceof ChatScreen).get();
        float k = k(sw);
        float cx = sw / 2f + sideways();
        float h = height() * k;
        float w = barWidth() * k;
        float y = sh - bottom(k) - h;
        float x = cx - w / 2f;
        dock[0] = x;
        dock[1] = y;
        dock[2] = w;
        dock[3] = h;
        int sel = p.getInventory().getSelectedSlot();
        slide(sel);
        slots(cx, k);
        float tickDelta = tick.getTickProgress(true);

        Look l = look();
        float cy = y + h / 2f;
        float strength = glass.f();
        if (l.bar) {
            HudKit.glass(ctx, x, y, w, h, l.radius * k, 1f, strength, 0.5f * k);
            for (int i = 0; i < 9 && l.tile > 0; i++) {
                float t = tile(l) * k;
                Paint.fill(ctx, slotX[i] - t / 2f, cy - t / 2f, t, t, l.slotRadius * k, 0x21FFFFFF);
            }
        } else if (l.tile > 0) {
            for (int i = 0; i < 9; i++) {
                float t = tile(l) * k * (1f + (slotScale[i] - 1f) * 0.6f);
                tile(ctx, slotX[i], cy, t, k, strength);
            }
        }
        highlight(ctx, cy, k, sel);
        for (int i = 0; i < 9; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (!st.isEmpty()) {
                slot(ctx, p, st, slotX[i], cy, k, slotScale[i], tickDelta, i + 1);
            }
        }
        sides(ctx, p, x, w, cy, h, k, strength, tickDelta);
        line(ctx, tick, p, cx, y, w, k);
        if (statusBars() && drawsBars()) {
            status(ctx, p, x, w, cx, sh, k, strength);
        } else {
            topPlaced = false;
        }
        trackName(p, sel);
        all[0] = x;
        all[2] = w;
        all[3] = top(p) - bottom(k);
        all[1] = sh - bottom(k) - all[3];
    }

    private void slide(int sel) {
        int ms = slideMs.i();
        if (!placed || ms <= 0) {
            slide.snap(sel);
            placed = true;
        }
        if (ms != slideMsUsed) {
            slideMsUsed = ms;
            slide.motion(slideMotion(ms));
        }
        slide.target(sel).get();
    }

    /** How much of the magnification reaches a slot {@code d} slots from the highlight. */
    private static float falloff(float d) {
        if (d >= 1.7f) {
            return 0f;
        }
        float c = (float) Math.cos(Math.PI * d / 3.4);
        return c * c;
    }

    /**
     * Slot centres. Magnified slots take more room and the others share what is left, so the row
     * always fills the dock exactly while the highlight travels.
     */
    private void slots(float cx, float k) {
        float pitch = pitch();
        float mag = magnifyBy();
        float hi = slide.peek();
        float total = 0f;
        for (int i = 0; i < 9; i++) {
            slotScale[i] = 1f + mag * falloff(Math.abs(i - hi));
            total += pitch * slotScale[i];
        }
        float spare = (pitch * 9 + room() - total) / 9f;
        float sf = client().getWindow().getScaleFactor();
        float at = cx - (pitch * 9 + room()) * k / 2f;
        for (int i = 0; i < 9; i++) {
            float w = (pitch * slotScale[i] + spare) * k;
            slotX[i] = Math.round((at + w / 2f) * sf) / sf;
            at += w;
        }
    }

    private float tile(Look l) {
        return Math.min(l.tile + pitch() - l.pitch, pitch() - 0.6f);
    }

    private void tile(DrawContext ctx, float x, float cy, float t, float k, float strength) {
        float r = look().slotRadius * k;
        if (style.is(Style.CLASSIC)) {
            Paint.fill(ctx, x - t / 2f, cy - t / 2f, t, t, r, Colors.withAlpha(0xFF000000, 0.25f + 0.45f * strength));
            Paint.border(ctx, x - t / 2f, cy - t / 2f, t, t, r, 0.5f * k, 0x47FFFFFF);
        } else {
            HudKit.glass(ctx, x - t / 2f, cy - t / 2f, t, t, r, 1f, strength, 0.5f * k);
        }
    }

    /** The highlight's centre between two slots. */
    private float highlightX() {
        float hi = Math.max(0f, Math.min(8f, slide.peek()));
        int i = Math.min(7, (int) hi);
        float t = hi - i;
        return slotX[i] + (slotX[i + 1] - slotX[i]) * t;
    }

    private void highlight(DrawContext ctx, float cy, float k, int sel) {
        Look l = look();
        float hx = highlightX();
        float grow = 1f + magnifyBy() * 0.6f;
        float w = (l.tile > 0 ? tile(l) : pitch()) * k * grow;
        float h = Math.min(w, l.bar && l.tile == 0 ? (height() - 2.2f) * k : w);
        if (l.bar) {
            w = Math.max(w, h);
        }
        float r = Math.min(h / 2f, (l.bar && l.tile == 0 ? l.radius - 1.1f : l.slotRadius * grow) * k);
        float x = hx - w / 2f;
        float y = cy - h / 2f;
        int acc = Tokens.accent();
        switch (highlight.get()) {
            case GLASS -> {
                Paint.gradientV(ctx, x, y, w, h, r, 0x52FFFFFF, 0x24FFFFFF);
                Paint.borderV(ctx, x, y, w, h, r, 0.75f * k, 0xD9FFFFFF, 0x59FFFFFF);
                float in = 1.6f * k;
                Paint.gradientV(ctx, x + r * 0.6f, y + in, w - r * 1.2f, h * 0.28f, h * 0.14f, 0x30FFFFFF, 0x05FFFFFF);
            }
            case OUTLINE -> {
                Paint.fill(ctx, x, y, w, h, r, 0x14FFFFFF);
                Paint.border(ctx, x, y, w, h, r, 1.1f * k, 0xF2FFFFFF);
            }
            case BOX -> {
                Paint.glow(ctx, x + k, y + k, w - 2 * k, h - 2 * k, r, 5 * k, Colors.withAlpha(acc, 0.45f));
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Tokens.gradientEnd(), 0.72f), Colors.withAlpha(Tokens.gradientStart(), 0.62f));
                Paint.borderV(ctx, x, y, w, h, r, 0.6f * k, 0x99FFFFFF, 0x26FFFFFF);
            }
            case UNDERLINE -> {
                Paint.fill(ctx, hx - 5 * k, y + h - 1.6f * k, 10 * k, 1.4f * k, 0.7f * k, Colors.lerp(acc, 0xFFFFFFFF, 0.2f));
            }
            case GLOW -> {
                Paint.glow(ctx, x + 2 * k, y + 2 * k, w - 4 * k, h - 4 * k, r, 6 * k, Colors.withAlpha(acc, 0.5f));
                Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(acc, 0.2f));
            }
        }
    }

    /** One item centred at (x, cy) with its pop-in bounce, count, durability line and cooldown. */
    private void slot(DrawContext ctx, PlayerEntity p, ItemStack st, float x, float cy, float k, float grow, float tickDelta, int seed) {
        float s = k * grow * Math.min(1f, pitch() / 17.5f);
        if (style.is(Style.MINIMAL)) {
            Paint.radial(ctx, x, cy + 1.5f * k, 12f * k, 0x59000000);
        }
        // The magnified item rises a little, as if pulled towards you.
        float iy = cy - (grow - 1f) * 3f * k;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, iy);
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-8, -8);
        float bob = st.getBobbingAnimationTime() - tickDelta;
        if (bob > 0f) {
            float g = 1f + bob / 5f;
            ctx.getMatrices().translate(8, 12);
            ctx.getMatrices().scale(1f / g, (g + 1f) / 2f);
            ctx.getMatrices().translate(-8, -12);
        }
        ctx.drawItem(p, st, 0, 0, seed);
        ctx.getMatrices().popMatrix();

        if (cooldowns.on()) {
            float cd = p.getItemCooldownManager().getCooldownProgress(st, tickDelta);
            if (cd > 0f) {
                float half = (pitch() / 2f - 0.8f) * k;
                SweepState.square(ctx, x, cy, half, Math.min(half, look().slotRadius * k), cd, 0x8C10141C);
                float c = 7f * k;
                float left = cd;
                SweepState.ring(ctx, x, cy, c, 1.1f * k, left, 0xE6FFFFFF);
            }
        }
        boolean bar = durability.on() && st.isItemBarVisible();
        float edge = iy + 8f * s;
        if (bar) {
            float frac = st.getItemBarStep() / 13f;
            int c = st.isDamageable() ? HudKit.durabilityColor(1f - st.getDamage() / (float) st.getMaxDamage()) : st.getItemBarColor() | 0xFF000000;
            float bw = 12.5f * s;
            float bh = 1.5f * k;
            float by = Math.min(edge - 0.4f * k, cy + (pitch() / 2f - 2.1f) * k);
            Paint.fill(ctx, x - bw / 2f - 0.4f * k, by - 0.4f * k, bw + 0.8f * k, bh + 0.8f * k, bh, 0x99000000);
            Paint.fill(ctx, x - bw / 2f, by, Math.max(bh, bw * Math.min(1f, frac)), bh, bh / 2f, c);
        }
        if (st.getCount() > 1) {
            String n = String.valueOf(st.getCount());
            float size = 7.2f * k;
            float right = x + 8.6f * s;
            float ty = edge - 2.3f * k - (bar ? 1.6f * k : 0f);
            HudKit.text(ctx, null, n, right - HudKit.width(n, size, Weight.BOLD) + 0.4f * k, ty + 0.6f * k, size, Weight.BOLD, 0xB3000000);
            HudKit.text(ctx, null, n, right - HudKit.width(n, size, Weight.BOLD), ty, size, Weight.BOLD, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------ off-hand, supplies, attack

    private void sides(DrawContext ctx, PlayerEntity p, float x, float w, float cy, float h, float k, float strength, float tickDelta) {
        // Minecraft puts the off-hand on the side of the hand it is in.
        boolean offLeft = p.getMainArm() == Arm.RIGHT;
        float gap = GAP * 2 * k;
        ItemStack off = p.getOffHandStack();
        if (!off.isEmpty()) {
            float t = Math.max(h, 20f * k);
            float ox = offLeft ? x - gap - t / 2f : x + w + gap + t / 2f;
            if (style.is(Style.CLASSIC)) {
                tile(ctx, ox, cy, tile(look()) * k, k, strength);
            } else if (!style.is(Style.MINIMAL)) {
                float r = style.is(Style.PILL) ? t / 2f : look().radius * k;
                HudKit.glass(ctx, ox - t / 2f, cy - t / 2f, t, t, r, 1f, strength, 0.5f * k);
            }
            slot(ctx, p, off, ox, cy, k, 1f, tickDelta, 10);
        }
        float at = offLeft ? x + w + gap : x - gap;
        float dir = offLeft ? 1f : -1f;
        if (client().options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR && client().player != null) {
            float f = client().player.getAttackCooldownProgress(0f);
            if (f < 1f) {
                // In the gap between the dock and what follows, so nothing moves when it appears.
                float bw = 2.4f * k;
                float bx = at - dir * GAP * k - bw / 2f;
                Paint.fill(ctx, bx, cy - h / 2f + 3 * k, bw, h - 6 * k, bw / 2f, 0x73000000);
                float fh = Math.max(bw, (h - 6 * k) * f);
                Paint.fill(ctx, bx, cy + h / 2f - 3 * k - fh, bw, fh, bw / 2f, 0xF2FFFFFF);
            }
        }
        supplies(ctx, p, at, dir, cy, h, k, strength);
    }

    private void supplies(DrawContext ctx, PlayerEntity p, float at, float dir, float cy, float h, float k, float strength) {
        if (suppliesTick != p.age) {
            suppliesTick = p.age;
            count(p);
        }
        int n = (arrowCount >= 0 ? 1 : 0) + (totemCount > 0 ? 1 : 0) + (foodCount > 0 ? 1 : 0);
        if (n == 0) {
            return;
        }
        float text = (n == 3 ? 6.4f : 7.2f) * k;
        float icon = (n == 1 ? 11f : n == 2 ? 9.5f : 7.6f) * k;
        float tw = 0f;
        if (arrowCount >= 0) {
            tw = Math.max(tw, HudKit.width(String.valueOf(arrowCount), text, Weight.BOLD));
        }
        if (totemCount > 0) {
            tw = Math.max(tw, HudKit.width(String.valueOf(totemCount), text, Weight.BOLD));
        }
        if (foodCount > 0) {
            tw = Math.max(tw, HudKit.width(String.valueOf(foodCount), text, Weight.BOLD));
        }
        float pad = 4f * k;
        float w = pad + icon + 2.2f * k + tw + pad;
        float x = dir > 0 ? at : at - w;
        if (!style.is(Style.MINIMAL)) {
            HudKit.glass(ctx, x, cy - h / 2f, w, h, style.is(Style.CLASSIC) ? 1.5f * k : Math.min(look().radius * k, h / 2f), 1f, strength, 0.5f * k);
        }
        float rh = Math.min(10.5f * k, (h - 3f * k) / n);
        float y = cy - rh * n / 2f + rh / 2f;
        if (arrowCount >= 0) {
            supply(ctx, ARROW, arrowCount, x + pad, y, icon, text, k, arrowCount == 0 ? 0xFFFF7A7A : 0xFFFFFFFF);
            y += rh;
        }
        if (totemCount > 0) {
            supply(ctx, TOTEM, totemCount, x + pad, y, icon, text, k, 0xFFFFFFFF);
            y += rh;
        }
        if (foodCount > 0) {
            supply(ctx, foodIcon, foodCount, x + pad, y, icon, text, k, 0xFFFFFFFF);
        }
    }

    private static void supply(DrawContext ctx, ItemStack st, int n, float x, float cy, float icon, float text, float k, int color) {
        HudKit.item(ctx, st, x, cy - icon / 2f, icon);
        String s = String.valueOf(n);
        HudKit.text(ctx, null, s, x + icon + 2.5f * k, cy + 0.5f * k, text, Weight.BOLD, 0x99000000);
        HudKit.text(ctx, null, s, x + icon + 2.2f * k, cy, text, Weight.BOLD, color);
    }

    private void count(PlayerEntity p) {
        boolean bow = p.getMainHandStack().getItem() instanceof RangedWeaponItem || p.getOffHandStack().getItem() instanceof RangedWeaponItem;
        int a = 0;
        int t = 0;
        int f = 0;
        int best = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            if (st.isEmpty()) {
                continue;
            }
            if (bow && st.isIn(ItemTags.ARROWS)) {
                a += st.getCount();
            } else if (st.isOf(Items.TOTEM_OF_UNDYING)) {
                t += st.getCount();
            } else if (food.on() && st.contains(DataComponentTypes.FOOD)) {
                f += st.getCount();
                if (st.getCount() > best) {
                    best = st.getCount();
                    foodIcon = new ItemStack(st.getItem());
                }
            }
        }
        arrowCount = bow && arrows.on() ? a : -1;
        totemCount = totems.on() ? t : 0;
        foodCount = f;
    }

    /** The counts shown beside the dock: arrows (-1 without a bow), totems, food. */
    public int[] supplies() {
        return new int[]{arrowCount, totemCount, foodCount};
    }

    // ------------------------------------------------------------------ experience line

    /** The thin experience line, or your mount's jump strength; other players' locator marks lie on it. */
    private void line(DrawContext ctx, RenderTickCounter tick, PlayerEntity p, float cx, float dockTop, float w, float k) {
        if (!lineShown() || !xpLine.on()) {
            return;
        }
        float h = XP_H * k;
        float y = dockTop - GAP * k - h;
        float x = cx - w / 2f;
        Paint.fill(ctx, x - 0.4f * k, y - 0.4f * k, w + 0.8f * k, h + 0.8f * k, h, 0x6B000000);
        Paint.fill(ctx, x, y, w, h, h / 2f, 0x2EFFFFFF);
        var me = client().player;
        if (me != null && me.getJumpingMount() != null) {
            boolean cooling = me.getJumpingMount().getJumpCooldown() > 0;
            float f = cooling ? 1f : me.getMountJumpStrength();
            if (f > 0.002f) {
                Paint.gradientH(ctx, x, y, Math.max(h, w * f), h, h / 2f, cooling ? 0x66FFFFFF : 0xFFFFD166, cooling ? 0x66FFFFFF : 0xFFFF8A3D);
            }
        } else {
            float f = Math.max(0f, Math.min(1f, p.experienceProgress));
            if (f > 0.002f) {
                Paint.gradientH(ctx, x, y, Math.max(h, w * f), h, h / 2f, Tokens.gradientStart(), Colors.lerp(Tokens.gradientEnd(), 0xFFFFFFFF, 0.25f));
            }
        }
        if (me != null && me.networkHandler.getWaypointHandler().hasWaypoint()) {
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(cx, y + h / 2f);
            ctx.getMatrices().scale(k, k);
            ctx.getMatrices().translate(-ctx.getScaledWindowWidth() / 2f, -(ctx.getScaledWindowHeight() - 26.5f));
            new net.minecraft.client.gui.hud.bar.LocatorBar(client()).renderAddons(ctx, tick);
            ctx.getMatrices().popMatrix();
        }
        if (p.experienceLevel > 0 && experience()) {
            String t = String.valueOf(p.experienceLevel);
            float size = (statusBars() ? 8.5f : 7.5f) * k;
            float cy = y - GAP * k - ROW_H * k / 2f;
            float tw = HudKit.width(t, size, Weight.BOLD);
            int c = Colors.lerp(Tokens.accent(), 0xFFFFFFFF, 0.62f);
            HudKit.text(ctx, null, t, cx - tw / 2f, cy + 0.7f * k, size, Weight.BOLD, 0xA6000000);
            HudKit.text(ctx, null, t, cx - tw / 2f, cy, size, Weight.BOLD, c);
        }
    }

    // ------------------------------------------------------------------ status bars

    @Nullable
    private static LivingEntity ridden(PlayerEntity p) {
        return p.getVehicle() instanceof LivingEntity l && l.isLiving() && l.getMaxHealth() > 0 ? l : null;
    }

    private static boolean airShown(PlayerEntity p) {
        return p.isSubmergedIn(FluidTags.WATER) || p.getAir() < p.getMaxAir();
    }

    private String amount(float points) {
        if (numbers.is(Numbers.POINTS)) {
            return String.valueOf((int) Math.ceil(points));
        }
        float hearts = (float) Math.ceil(points) / 2f;
        return hearts == Math.floor(hearts) ? String.valueOf((int) hearts) : String.valueOf(hearts);
    }

    private void status(DrawContext ctx, PlayerEntity p, float x, float w, float cx, float sh, float k, float strength) {
        boolean show = !numbers.is(Numbers.OFF);
        float bw = w / 2f - CENTRE * k;
        float h = ROW_H * k;
        float y0 = sh - rowsBase(k) - h;
        float step = (ROW_H + ROW_GAP) * k;
        float right = x + w - bw;

        boolean hardcore = p.getEntityWorld().getLevelProperties().isHardcore();
        health.value = p.getHealth();
        health.max = p.getMaxHealth();
        health.bonus = p.getAbsorptionAmount();
        health.icon = Icon.HEART;
        health.tone = p.hasStatusEffect(StatusEffects.POISON) ? 0xFF8FBF2E : p.hasStatusEffect(StatusEffects.WITHER) ? 0xFF4A4152
                : p.isFrozen() ? 0xFF7CC8F5 : hardcore ? 0xFFD21F3C : 0xFFF2454F;
        health.label = amount(p.getHealth());
        health.bonusLabel = p.getAbsorptionAmount() > 0 ? "+" + amount(p.getAbsorptionAmount()) : "";
        health.preview = previewHealth;
        health.urgent = p.getHealth() + p.getAbsorptionAmount() <= 6f;
        health.numbers = show;
        health.draw(ctx, x, y0, bw, h, k, strength, 1f);

        float ay = y0 - step;
        armour.value = p.getArmor();
        armour.max = 20f;
        armour.tone = 0xFFA9B8CE;
        armour.icon = Icon.SHIELD_SOLID;
        armour.label = numbers.is(Numbers.POINTS) ? String.valueOf(p.getArmor()) : Math.round(Math.min(20, p.getArmor()) * 5f) + "%";
        armour.numbers = show;
        row(ctx, armour, p.getArmor() > 0, x, ay, bw, h, k, strength);

        var hm = p.getHungerManager();
        hunger.value = hm.getFoodLevel();
        hunger.max = 20f;
        hunger.tone = p.hasStatusEffect(StatusEffects.HUNGER) ? 0xFF93A03A : 0xFFF2A33A;
        hunger.icon = Icon.DRUMSTICK;
        hunger.label = amount(hm.getFoodLevel());
        hunger.under = Math.min(20f, hm.getSaturationLevel());
        hunger.preview = previewFood;
        hunger.underPreview = previewSaturation;
        hunger.urgent = hm.getFoodLevel() <= 6;
        hunger.numbers = show;
        hunger.draw(ctx, right, y0, bw, h, k, strength, 1f);

        LivingEntity ride = ridden(p);
        float ry = y0 - step;
        if (ride != null) {
            mount.value = ride.getHealth();
            mount.max = ride.getMaxHealth();
            mount.label = amount(ride.getHealth());
        }
        mount.tone = 0xFFE8793F;
        mount.icon = Icon.HORSESHOE;
        mount.numbers = show;
        row(ctx, mount, ride != null, right, ry, bw, h, k, strength);
        if (ride != null) {
            ry -= step;
        }
        int left = Math.max(0, p.getAir());
        air.value = left;
        air.max = Math.max(1, p.getMaxAir());
        air.tone = 0xFF3FB4F5;
        air.icon = Icon.BUBBLES;
        air.label = left / 20 + "s";
        air.urgent = left < 80;
        air.numbers = show;
        row(ctx, air, airShown(p), right, ry, bw, h, k, strength);
    }

    /** A bar that fades and slides in while it is needed. */
    private static void row(DrawContext ctx, GlassBar b, boolean want, float x, float y, float w, float h, float k, float strength) {
        float a = b.shown.target(want).get();
        if (a <= 0.01f) {
            b.reset();
            return;
        }
        b.draw(ctx, x, y + (1f - a) * 4f * k, w, h, k, strength, a);
    }

    // ------------------------------------------------------------------ held item name

    private void trackName(PlayerEntity p, int sel) {
        ItemStack st = p.getMainHandStack();
        if (sel != lastSlot || !ItemStack.areItemsEqual(st, lastStack) || !st.getName().equals(lastStack.getName())) {
            if (!st.isEmpty()) {
                nameShownAt = System.currentTimeMillis();
            }
            lastSlot = sel;
            lastStack = st.copy();
        }
    }

    /** Whether the name chip is on screen. */
    public boolean nameShown() {
        return !lastStack.isEmpty() && System.currentTimeMillis() - nameShownAt < 2100;
    }

    /** The held item's name on a small glass chip above everything else, gone after two seconds. */
    public void renderItemName(DrawContext ctx, PlayerEntity p) {
        ItemStack st = p.getMainHandStack();
        if (st.isEmpty()) {
            return;
        }
        long age = System.currentTimeMillis() - nameShownAt;
        float a = Math.min(1f, age / 120f) * (age < 1750 ? 1f : 1f - (age - 1750) / 350f);
        if (a <= 0.01f) {
            return;
        }
        float k = k(ctx.getScaledWindowWidth());
        float cx = ctx.getScaledWindowWidth() / 2f + sideways();
        float topNow = top(p) + 3f * k;
        if (!topPlaced) {
            topPlaced = true;
            rowsTop.snap(topNow);
        }
        float y = ctx.getScaledWindowHeight() - rowsTop.target(topNow).get() - CHIP_H * k;
        // With no status bars the level number stands where the chip would be.
        if (!statusBars() && lineShown() && p.experienceLevel > 0) {
            y -= ROW_H * k;
        }
        float size = 7.4f * k;
        String t = HudKit.fit(st.getName().getString(), barWidth() * k * 0.8f, size, Weight.SEMIBOLD);
        String extra = st.isDamageable() ? String.valueOf(st.getMaxDamage() - st.getDamage()) : "";
        float small = 6.4f * k;
        float tw = HudKit.width(t, size, Weight.SEMIBOLD);
        float ew = extra.isEmpty() ? 0f : HudKit.width(extra, small, Weight.MEDIUM) + 4f * k;
        float target = tw + ew + 12f * k;
        float w = a < 0.25f ? nameWidth.snap(target).get() : nameWidth.target(target).get();
        float h = CHIP_H * k;
        HudKit.glass(ctx, cx - w / 2f, y, w, h, h / 2f, a, glass.f(), 0.5f * k);
        Integer rarity = st.getRarity().getFormatting().getColorValue();
        int c = rarity == null ? 0xFFFFFFFF : Colors.lerp(rarity | 0xFF000000, 0xFFFFFFFF, 0.25f);
        float tx = cx - (tw + ew) / 2f;
        HudKit.text(ctx, null, t, tx, y + h / 2f, size, Weight.SEMIBOLD, Colors.withAlpha(c, a));
        if (!extra.isEmpty()) {
            HudKit.text(ctx, null, extra, tx + tw + 4f * k, y + h / 2f + 0.35f * k, small, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), a));
        }
    }

    // ------------------------------------------------------------------ lifecycle

    /**
     * Once, on the first start with the glass dock: switches the custom hotbar on in its new look,
     * since profiles saved by earlier versions keep their old highlight (or have it off).
     */
    public void upgradeOnce(java.nio.file.Path configDir) {
        java.nio.file.Path marker = configDir.resolve(".aqua-hotbar-dock");
        if (java.nio.file.Files.exists(marker)) {
            return;
        }
        style.reset();
        highlight.reset();
        setEnabled(true, false);
        try {
            java.nio.file.Files.createFile(marker);
        } catch (java.io.IOException ignored) {
            // It is tried again next start; harmless.
        }
    }

    @Override
    protected void onEnable() {
        placed = false;
        health.reset();
        armour.reset();
        hunger.reset();
        air.reset();
        mount.reset();
    }
}
