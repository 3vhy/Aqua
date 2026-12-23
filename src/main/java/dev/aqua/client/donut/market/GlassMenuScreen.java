package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.menu.Gui;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** A server chest menu on glass: the same slots, larger, with search. One press on a slot is one slot click, nothing more. */
public final class GlassMenuScreen extends GenericContainerScreen {
    private static long lastClosed;
    private static final long SETTLE_MS = 120;

    private final Gui gui = new Gui();
    private final Kit kit = new Kit(gui);
    private final ServerMenus module;
    private final Spring open = new Spring(0f, Motion.STANDARD).target(1f);
    private final long openedAt = System.currentTimeMillis();
    private float unit = 1f;
    private float gx;
    private float gy;
    private float cell;
    private float invY;
    private int clicks;

    GlassMenuScreen(GenericContainerScreenHandler handler, PlayerInventory inventory, Text title, ServerMenus module) {
        super(handler, inventory, title);
        this.module = module;
        // The next page of the same menu replaces this one in place.
        if (System.currentTimeMillis() - lastClosed < 1500 || Motion.reduced()) {
            open.snap(1f);
        }
    }

    /** Slot clicks made by this window (for the tests). */
    public int clicks() {
        return clicks;
    }

    /** The middle of a slot in window pixels (for the tests). */
    public double[] slotCenter(int id) {
        float[] p = position(id);
        double s = unit * client.getWindow().getScaleFactor();
        return new double[]{(p[0] + cell / 2f) * s, (p[1] + cell / 2f) * s};
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        R2D.rect(ctx, 0, 0, width, height, Colors.withAlpha(0xFF000000, 0.22f * open.get01()));
        Glass.backdrop(ctx, false);
    }

    private float[] position(int id) {
        int own = handler.getRows() * 9;
        if (id < own) {
            return new float[]{gx + id % 9 * cell, gy + id / 9 * cell};
        }
        int i = id - own;
        return new float[]{gx + i % 9 * cell, invY + i / 9 * cell + (i >= 27 ? 6 : 0)};
    }

    @Nullable
    private Slot slotAt(double mouseX, double mouseY) {
        float x = (float) (mouseX / unit);
        float y = (float) (mouseY / unit);
        for (Slot s : handler.slots) {
            float[] p = position(s.id);
            if (x >= p[0] && y >= p[1] && x < p[0] + cell && y < p[1] + cell) {
                return s;
            }
        }
        return null;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        unit = Math.max(0.05f, Math.min(height / 720f, width / 760f));
        float lw = width / unit;
        float lh = height / unit;
        int rows = handler.getRows();
        cell = Math.min(62, (lh - 36 - 64 - 34 - 18) / (rows + 4));
        float w = cell * 9 + 36;
        float h = 64 + rows * cell + 30 + 4 * cell + 6 + 16;
        float x = (lw - w) / 2f;
        float y = (lh - h) / 2f;
        gx = x + 18;
        gy = y + 64;
        invY = gy + rows * cell + 30;
        gui.begin(ctx, mouseX / unit, mouseY / unit);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(unit, unit);
        kit.begin(ctx, open.get01(), (float) (unit * client.getWindow().getScaleFactor()));
        Glass.window(ctx, x, y, w, h, 24, kit.a);
        R2D.round(ctx, x, y, w, h, 24, Colors.withAlpha(Tokens.bgBase(), 0.22f * kit.a));

        float right = x + w - 18;
        if (kit.round("menu.close", right - 32, y + 17, 32, Icon.CLOSE, "Close")) {
            close();
        }
        if (kit.round("menu.original", right - 72, y + 17, 32, Icon.BOX, "Original look") && handler.getCursorStack().isEmpty()) {
            ServerMenus.original = true;
            client.setScreen(new GenericContainerScreen(handler, client.player.getInventory(), title));
        }
        float sw = Math.min(210, w * 0.36f);
        ServerMenus.query = kit.field("menu.search", right - 82 - sw, y + 16, sw, 34, ServerMenus.query, "Search this menu", 40, Icon.SEARCH, t -> ServerMenus.query = t, null);
        String q = ServerMenus.query.strip().toLowerCase(Locale.ROOT);
        int hits = 0;
        for (int i = 0; i < rows * 9; i++) {
            ItemStack st = handler.slots.get(i).getStack();
            hits += !q.isEmpty() && matches(st, q) ? 1 : 0;
        }
        String name = title.getString().replaceAll("§.", "").strip();
        float tw = right - 82 - sw - x - 34;
        kit.label(name.isEmpty() ? "Menu" : name, x + 20, q.isEmpty() ? y + 33 : y + 26, 18, Weight.BOLD, kit.text(), tw);
        if (!q.isEmpty()) {
            kit.label(hits == 0 ? "Not on this page" : hits == 1 ? "1 match" : hits + " matches", x + 20, y + 46, 11.5f, Weight.MEDIUM, kit.soft(), tw);
        }
        kit.pane(gx - 5, gy - 5, cell * 9 + 10, rows * cell + 10, 15);
        kit.section("Your inventory", gx + 2, invY - 12);

        Slot over = gui.focus != null && gui.hover(right - 82 - sw, y + 16, sw, 34) ? null : slotAt(mouseX, mouseY);
        focusedSlot = over;
        int own = rows * 9;
        for (Slot s : handler.slots) {
            slot(ctx, s, s == over, s.id < own, q);
        }
        String tip = gui.shownTip();
        gui.end();
        ItemStack held = handler.getCursorStack();
        if (!held.isEmpty()) {
            kit.item(held, mouseX / unit - 16, mouseY / unit - 16, 32, true);
        }
        if (tip != null) {
            float w2 = Kit.width(tip, 12, Weight.MEDIUM) + 22;
            float tx = Math.min(lw - w2 - 6, mouseX / unit + 14);
            Glass.popup(ctx, tx, mouseY / unit + 20, w2, 28, 10, kit.a);
            kit.label(tip, tx + 11, mouseY / unit + 34, 12, Weight.MEDIUM, kit.text());
        }
        ctx.getMatrices().popMatrix();
        if (over != null && over.hasStack() && held.isEmpty()) {
            ctx.drawTooltip(textRenderer, getTooltipFromItem(over.getStack()), over.getStack().getTooltipData(), mouseX, mouseY,
                    over.getStack().get(DataComponentTypes.TOOLTIP_STYLE));
        }
    }

    private void slot(DrawContext ctx, Slot s, boolean over, boolean own, String q) {
        float[] p = position(s.id);
        float x = p[0] + 2;
        float y = p[1] + 2;
        float size = cell - 4;
        ItemStack st = s.getStack();
        boolean blank = st.isEmpty() || own && filler(st);
        boolean hit = own && !q.isEmpty() && !blank && matches(st, q);
        boolean dim = own && !q.isEmpty() && !hit;
        float r = size * 0.24f;
        R2D.round(ctx, x, y, size, size, r, kit.white(over && !blank ? 0.17f : blank ? 0.03f : dim ? 0.03f : 0.075f));
        if (hit) {
            R2D.round(ctx, x, y, size, size, r, Colors.withAlpha(Tokens.accent(), 0.22f * kit.a));
            R2D.outline(ctx, x, y, size, size, r, 1.6f, kit.accent());
        } else if (!blank) {
            R2D.outlineGradientV(ctx, x, y, size, size, r, 0.8f, R2D.ALL, kit.white(over ? 0.35f : 0.14f), kit.white(0.03f));
        }
        if (blank) {
            return;
        }
        String price = own && module.prices.on() ? price(st) : null;
        float is = Math.min(size * 0.62f, 34);
        float iy = y + (size - is) / 2f - (price != null ? 6 : 0);
        kit.item(st, x + (size - is) / 2f, iy, is, true);
        if (price != null) {
            kit.middle(AquaFont.ellipsize(price, size - 2, 10.5f, Weight.SEMIBOLD), x + size / 2f, y + size - 8, 10.5f, Weight.SEMIBOLD, module.cheap.on() && cheap(st) ? kit.fade(Kit.GOOD) : kit.text());
        }
        if (dim) {
            R2D.round(ctx, x, y, size, size, r, Colors.withAlpha(Tokens.bgBase(), 0.62f * kit.a));
        }
    }

    private final java.util.Map<ItemStack, Boolean> cheap = new java.util.IdentityHashMap<>();
    private int cheapFor = -1;

    /** An auction clearly under the usual asking price of its item. */
    private boolean cheap(ItemStack st) {
        if (cheapFor != Prices.version() || cheap.size() > 300) {
            cheap.clear();
            cheapFor = Prices.version();
        }
        return cheap.computeIfAbsent(st, x -> {
            Market.Listing l = MenuReader.listing(x, System.currentTimeMillis());
            Prices.Typical t = l == null || l.seller().isEmpty() ? null : Prices.typical(l.goods());
            return t != null && t.sales() >= 5 && l.each() < t.each() * 0.85;
        });
    }

    /** Panes with an empty name only fill the gaps between a menu's buttons. */
    static boolean filler(ItemStack st) {
        return st.getItem().getTranslationKey().endsWith("glass_pane") && st.getName().getString().isBlank();
    }

    /** The price in an item's description ("Price: $1.2M"), or null. */
    @Nullable
    static String price(ItemStack st) {
        LoreComponent lore = st.get(DataComponentTypes.LORE);
        if (lore == null) {
            return null;
        }
        for (Text t : lore.lines()) {
            double v = Amount.findPrice(MoneyTracker.plain(t.getString()));
            if (!Double.isNaN(v)) {
                return Amount.money(v);
            }
        }
        return null;
    }

    static boolean matches(ItemStack st, String q) {
        if (st.isEmpty() || filler(st)) {
            return false;
        }
        StringBuilder b = new StringBuilder(st.getName().getString()).append(' ').append(st.getItem().getName().getString());
        LoreComponent lore = st.get(DataComponentTypes.LORE);
        if (lore != null) {
            lore.lines().forEach(t -> b.append(' ').append(t.getString()));
        }
        String text = MoneyTracker.plain(b.toString());
        for (String word : q.split("\\s+")) {
            if (!text.contains(word)) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        Slot s = slotAt(click.x(), click.y());
        if (s == null) {
            gui.onClick(click.button(), doubled);
            return true;
        }
        gui.focus = null;
        // A menu that has only just replaced another one ignores the tail of a double click.
        if ((click.button() == 0 || click.button() == 1) && System.currentTimeMillis() - openedAt > SETTLE_MS) {
            clicks++;
            onMouseClick(s, s.id, click.button(), click.hasShift() ? SlotActionType.QUICK_MOVE : SlotActionType.PICKUP);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        gui.onRelease(click.button());
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (gui.onKey(input)) {
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_F && input.hasCtrlOrCmd()) {
            gui.focus("menu.search");
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        return gui.onChar(input);
    }

    @Override
    public void removed() {
        lastClosed = System.currentTimeMillis();
        super.removed();
    }
}
