package dev.aqua.client.gui;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.gui.home.HomeScale;
import dev.aqua.client.mixin.HandledScreenAccessor;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.AbstractFurnaceScreen;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.Generic3x3ContainerScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.HopperScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen;
import net.minecraft.item.ItemGroup;
import net.minecraft.screen.slot.CraftingResultSlot;
import net.minecraft.screen.slot.FurnaceOutputSlot;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;

/**
 * The inventory, chests and the other everyday containers as dark glass over the blurred game. Only
 * the picture behind the items changes: slots, items, clicks and tooltips are Minecraft's own. A server
 * that paints its own menu with special characters in the title keeps its picture.
 */
public final class ContainerGlass {
    private static boolean covering;
    private static long drawn;

    private ContainerGlass() {}

    /** Containers drawn as glass (used by the in-game tests). */
    public static long drawn() {
        return drawn;
    }

    public static boolean on(HandledScreen<?> s) {
        return Aqua.ui() != null && Aqua.ui().glassInventory.on() && known(s) && !painted(s.getTitle());
    }

    private static boolean known(HandledScreen<?> s) {
        return s instanceof InventoryScreen || s instanceof GenericContainerScreen || s instanceof CraftingScreen || s instanceof ShulkerBoxScreen
                || s instanceof Generic3x3ContainerScreen || s instanceof HopperScreen || s instanceof AbstractFurnaceScreen<?> || s instanceof CreativeInventoryScreen;
    }

    /** Servers draw their own menus with characters from the private use area. */
    private static boolean painted(Text title) {
        String t = title.getString();
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= 0xE000 && c <= 0xF8FF || Character.isHighSurrogate(c) && Character.codePointAt(t, i) >= 0xF0000) {
                return true;
            }
        }
        return false;
    }

    /** Draws the glass; until {@link #end} the container's own picture is left out. */
    public static void begin(DrawContext ctx, HandledScreen<?> s) {
        drawn++;
        HandledScreenAccessor a = (HandledScreenAccessor) s;
        int x = a.aqua$x(), y = a.aqua$y(), w = a.aqua$width(), h = a.aqua$height();
        Glass.blur(ctx);
        ctx.fill(0, 0, s.width, s.height, Colors.withAlpha(Colors.lerp(Tokens.bgPanel(), Tokens.accent(), 0.10f), 0.34f));
        panel(ctx, x, y, w, h);
        if (s instanceof InventoryScreen) {
            well(ctx, x + 26, y + 8, 49, 70, 5);
            arrow(ctx, x + 134, y + 28, 12);
        } else if (s instanceof CraftingScreen) {
            arrow(ctx, x + 91, y + 36, 20);
        } else if (s instanceof AbstractFurnaceScreen<?>) {
            arrow(ctx, x + 81, y + 36, 19);
        }
        for (Slot slot : s.getScreenHandler().slots) {
            // The Creative inventory puts slots it does not show far off the screen.
            if (slot.isEnabled() && slot.x > -1000) {
                cell(ctx, x + slot.x, y + slot.y, slot instanceof CraftingResultSlot || slot instanceof FurnaceOutputSlot);
            }
        }
        covering = true;
    }

    public static void end() {
        covering = false;
    }

    /** Asked for every picture that is drawn: true when this one is replaced by glass. */
    public static boolean replaces(DrawContext ctx, Identifier texture, int x, int y, int w, int h) {
        if (covering) {
            return texture.getPath().startsWith("textures/gui/container/");
        }
        if (texture.getPath().equals("textures/gui/recipe_book.png") && w == 147 && MinecraftClient.getInstance().currentScreen instanceof HandledScreen<?> s && on(s)) {
            panel(ctx, x, y, w, h);
            return true;
        }
        return false;
    }

    private static void panel(DrawContext ctx, float x, float y, float w, float h) {
        float r = 9;
        R2D.shadow(ctx, x, y + 3, w, h, r, 14, 0x59000000);
        int base = Colors.lerp(Colors.lerp(Tokens.bgBase(), Tokens.bgPanel(), 0.6f), Tokens.accent(), 0.05f);
        R2D.roundGradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(base, 0xFFFFFFFF, 0.09f), 0.72f), Colors.withAlpha(base, 0.80f));
        R2D.outlineGradientV(ctx, x, y, w, h, r, 0.5f, R2D.ALL, 0x5CFFFFFF, 0x1CFFFFFF);
    }

    private static void well(DrawContext ctx, float x, float y, float w, float h, float r) {
        R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(0xFF000000, 0.26f));
        R2D.outline(ctx, x, y, w, h, r, 0.5f, 0x12FFFFFF);
    }

    private static void cell(DrawContext ctx, float x, float y, boolean result) {
        if (result) {
            R2D.round(ctx, x - 4, y - 4, 24, 24, 5, Colors.withAlpha(Tokens.accent(), 0.17f));
            R2D.outline(ctx, x - 4, y - 4, 24, 24, 5, 0.5f, Colors.withAlpha(Tokens.gradientEnd(), 0.32f));
        } else {
            R2D.round(ctx, x - 0.75f, y - 0.75f, 17.5f, 17.5f, 3.8f, 0x15FFFFFF);
        }
    }

    private static void arrow(DrawContext ctx, float x, float y, float w) {
        int c = Colors.withAlpha(0xFFFFFFFF, 0.62f);
        float mid = y + 7;
        R2D.round(ctx, x, mid - 0.5f, w - 0.6f, 1f, 0.5f, c);
        var m = ctx.getMatrices();
        for (int k = -1; k <= 1; k += 2) {
            m.pushMatrix();
            m.translate(x + w, mid);
            m.rotate((float) Math.toRadians(180 + 45 * k));
            R2D.round(ctx, -0.5f, -0.5f, 5f, 1f, 0.5f, c);
            m.popMatrix();
        }
    }

    /** What the Creative inventory's own pictures show besides slots. */
    public static void creative(DrawContext ctx, HandledScreen<?> s, ItemGroup tab) {
        HandledScreenAccessor a = (HandledScreenAccessor) s;
        int x = a.aqua$x(), y = a.aqua$y();
        if (tab.getType() == ItemGroup.Type.INVENTORY) {
            well(ctx, x + 73, y + 6, 32, 43, 5);
            // A cross for the slot that throws things away.
            var m = ctx.getMatrices();
            int c = 0x66FF6B7A;
            R2D.round(ctx, x + 172.25f, y + 111.25f, 17.5f, 17.5f, 3.8f, 0x22FF5566);
            for (int k = -1; k <= 1; k += 2) {
                m.pushMatrix();
                m.translate(x + 181, y + 120);
                m.rotate((float) Math.toRadians(45 * k));
                R2D.round(ctx, -5, -0.7f, 10, 1.4f, 0.7f, c);
                m.popMatrix();
            }
        }
        if (tab.getType() == ItemGroup.Type.SEARCH) {
            well(ctx, x + 79, y + 3.5f, 92, 12.5f, 4);
        }
        if (tab.hasScrollbar()) {
            well(ctx, x + 174, y + 17, 14, 112, 5);
        }
    }

    /** One of the Creative inventory's tabs; its icon is drawn on it afterwards. */
    public static void tab(DrawContext ctx, float x, float y, boolean top, boolean selected, boolean hovered) {
        float w = 24, h = 22, l = x + 1, t = y + (top ? 5.5f : 4.5f), r = 6.5f;
        if (selected) {
            Paint.glow(ctx, l, t, w, h, r, 6, Tokens.glow(0.40f));
            R2D.roundGradientV(ctx, l, t, w, h, r, Colors.withAlpha(Tokens.gradientEnd(), 0.85f), Colors.withAlpha(Tokens.gradientStart(), 0.85f));
            R2D.outlineGradientV(ctx, l, t, w, h, r, 0.5f, R2D.ALL, 0x8CFFFFFF, 0x30FFFFFF);
            return;
        }
        int base = Colors.lerp(Colors.lerp(Tokens.bgBase(), Tokens.bgPanel(), 0.6f), Tokens.accent(), hovered ? 0.35f : 0.05f);
        R2D.roundGradientV(ctx, l, t, w, h, r, Colors.withAlpha(Colors.lerp(base, 0xFFFFFFFF, 0.09f), 0.72f), Colors.withAlpha(base, 0.80f));
        R2D.outlineGradientV(ctx, l, t, w, h, r, 0.5f, R2D.ALL, hovered ? 0x8CFFFFFF : 0x4CFFFFFF, 0x1CFFFFFF);
    }

    public static void scroller(DrawContext ctx, float x, float y, float w, float h, boolean active, boolean held) {
        if (active) {
            R2D.roundGradientV(ctx, x + 1, y, w - 2, h, 4, Colors.withAlpha(Tokens.gradientEnd(), held ? 1f : 0.85f), Colors.withAlpha(Tokens.gradientStart(), held ? 1f : 0.85f));
            R2D.outlineGradientV(ctx, x + 1, y, w - 2, h, 4, 0.5f, R2D.ALL, 0x70FFFFFF, 0x28FFFFFF);
        } else {
            R2D.round(ctx, x + 1, y, w - 2, h, 4, 0x1CFFFFFF);
        }
    }

    /** The slot under the mouse, drawn behind its item. The matrix already starts at the container's corner. */
    public static void highlight(DrawContext ctx, Slot slot) {
        float x = slot.x - 1, y = slot.y - 1;
        Paint.glow(ctx, x, y, 18, 18, 4, 5, Tokens.glow(0.42f));
        R2D.roundGradientV(ctx, x, y, 18, 18, 4, Colors.withAlpha(Tokens.gradientEnd(), 0.62f), Colors.withAlpha(Tokens.gradientStart(), 0.62f));
        R2D.outlineGradientV(ctx, x, y, 18, 18, 4, 0.6f, R2D.ALL, 0x8CFFFFFF, 0x30FFFFFF);
    }

    /** A title in the container's own coordinates. */
    public static void title(DrawContext ctx, HandledScreen<?> s, Text text, int x, int y) {
        if (text.getContent() instanceof TranslatableTextContent && text.getStyle().getColor() == null) {
            float u = HomeScale.of(s.width, s.height).unit();
            var m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(x, y + 4);
            m.scale(u, u);
            R2D.textMid(ctx, text.getString(), 0, 0, 8.6f / u, Weight.SEMIBOLD, 0xF2FFFFFF);
            m.popMatrix();
        } else {
            ctx.drawText(MinecraftClient.getInstance().textRenderer, readable(text), x, y, 0xFFF1EDFA, false);
        }
    }

    /** Titles are written for a light grey window; colours too dark for the glass become light ones of the same hue. */
    private static Text readable(Text text) {
        net.minecraft.text.MutableText out = Text.empty();
        text.visit((style, part) -> {
            var c = style.getColor();
            int rgb = c == null ? 0xF1EDFA : c.getRgb();
            int light = ((rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255)) / 10;
            if (light < 120) {
                rgb = dev.aqua.client.render.Colors.lerp(0xFF000000 | rgb, 0xFFFFFFFF, 0.70f - light / 400f) & 0xFFFFFF;
            }
            out.append(Text.literal(part).setStyle(style.withColor(rgb)));
            return java.util.Optional.empty();
        }, net.minecraft.text.Style.EMPTY);
        return out;
    }

    /** The card behind an effect beside the inventory. */
    public static void effect(DrawContext ctx, int x, int y, int w, int h) {
        panel(ctx, x, y + 1, w, h - 2);
    }
}
