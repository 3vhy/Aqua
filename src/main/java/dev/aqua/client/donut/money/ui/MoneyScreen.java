package dev.aqua.client.donut.money.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.donut.money.fx.MoneyGlass;
import dev.aqua.client.donut.money.fx.Shows;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.render.surface.GuiSurface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/** The money window: a sidebar and one page per tool, on clear glass. */
public final class MoneyScreen extends Screen {
    /** A page draws itself into a rectangle and handles its own clicks through the kit. */
    public interface Page {
        void draw(Kit k, float x, float y, float w, float h);
    }

    public enum Tab {
        PAY("Pay", Icon.EXPORT, null, PayPage::new),
        PAYMENTS("Payments", Icon.LIST, "payments", PaymentsPage::new),
        EFFECTS("Pay effects", Icon.SPARKLES, "pay_tiers", EffectsPage::new),
        AUCTION("Auction", Icon.TIMER, "auction_host", AuctionPage::new),
        GAMES("Games", Icon.ORBIT, "gambling", GamesPage::new),
        PROFIT("Gambling profit", Icon.GAUGE, "gambling_profit", ProfitPage::new);

        public final String title;
        final Icon icon;
        /** The module this page switches on and off, if it has a switch. */
        @Nullable final String module;
        final Supplier<Page> page;

        Tab(String title, Icon icon, @Nullable String module, Supplier<Page> page) {
            this.title = title;
            this.icon = icon;
            this.module = module;
            this.page = page;
        }
    }

    private static final Map<Tab, Page> PAGES = new EnumMap<>(Tab.class);
    @Nullable private final Screen parent;
    private Tab tab;
    private final Kit kit = new Kit();

    public MoneyScreen(@Nullable Screen parent, Tab tab) {
        super(Text.literal("Money"));
        this.parent = parent;
        this.tab = tab;
    }

    /** Whether a module being switched on came from the player (a key, or the menu's switch) and not from a loaded config. */
    public static boolean byHand(boolean notify, boolean inMenu) {
        return notify || inMenu;
    }

    /** Opens a page in a moment: the click that asked for it may still belong to another screen. */
    public static void openSoon(Tab tab) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.send(() -> {
            if (mc.world != null && !(mc.currentScreen instanceof MoneyScreen)) {
                mc.setScreen(new MoneyScreen(mc.currentScreen, tab));
            }
        });
    }

    public Tab tab() {
        return tab;
    }

    public Kit kit() {
        return kit;
    }

    public void show(Tab t) {
        tab = t;
        kit.stopTyping();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client != null && client.world == null) {
            super.renderBackground(ctx, mouseX, mouseY, delta);
            return;
        }
        Glass.backdrop(ctx, false);
    }

    /** Units of a 1080p layout per interface unit, larger on small windows so text stays readable. */
    private float unit() {
        GuiSurface s = GuiSurface.current();
        double f = s != null ? s.scale() : MinecraftClient.getInstance().getWindow().getScaleFactor();
        double w = width * f, h = height * f;
        double ratio = Math.max(h / 1080.0, Math.min(Math.min(h / 624.0, w / 1110.0), 0.8));
        return (float) (Math.min(ratio, Math.min(h / 624.0, w / 760.0)) / f);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        float u = unit(), sw = width / u, sh = height / u;
        // Use the exact pointer position: whole interface units are coarse at large GUI scales.
        float px = mouseX, py = mouseY;
        if (GuiSurface.current() == null && client != null && client.currentScreen == this) {
            px = (float) client.mouse.getScaledX(client.getWindow());
            py = (float) client.mouse.getScaledY(client.getWindow());
        }
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(u, u);
        boolean watching = Shows.current() != null && Shows.current().preview;
        kit.begin(ctx, px / u, py / u);
        float away = kit.spring("away", watching ? 1 : 0), open = Motion.reduced() ? 1 : kit.spring("open", 1);
        float w = Math.min(1100, sw - 20), h = Math.min(664, sh - 16), x = Math.round((sw - w) / 2f), y = Math.round((sh - h) / 2f);
        if (watching) {
            // The window steps aside, so the effect can be seen; any click brings it back.
            if (kit.take("back", 0, 0, sw, sh)) {
                Shows.clear();
            }
            float pw = 320, ph = 40, ox = sw / 2f - pw / 2f, oy = sh - 74 + 40 * (1 - away);
            MoneyGlass.panel(ctx, ox, oy, pw, ph, ph / 2f, away, 0.5f);
            kit.textCentre("Preview. Click to stop", sw / 2f, oy + ph / 2f, 15, Weight.SEMIBOLD, Colors.withAlpha(Kit.TEXT, away));
        } else {
            m.pushMatrix();
            m.translate(0, (1 - Math.min(1, open)) * 14 + away * 40);
            window(ctx, x, y, w, h);
            m.popMatrix();
        }
        kit.end();
        m.popMatrix();
    }

    private void window(DrawContext ctx, float x, float y, float w, float h) {
        MoneyGlass.panel(ctx, x, y, w, h, 24, 1f, 0.66f);
        boolean slim = w < 940;
        float side = slim ? 66 : 196;
        Paint.fill(ctx, x + side, y + 14, 1, h - 28, 0, 0x1AFFFFFF);
        if (!slim) {
            kit.text("Money", x + 24, y + 36, 22, Weight.BOLD, Kit.TEXT);
        }
        float ty = y + (slim ? 20 : 66);
        for (Tab t : Tab.values()) {
            float on = kit.spring("tab" + t, t == tab ? 1 : 0), hov = kit.spring("tabh" + t, kit.over(x + 12, ty, side - 24, 42) ? 1 : 0);
            if (on > 0.01f || hov > 0.01f) {
                Paint.fill(ctx, x + 12, ty, side - 24, 42, 12, Colors.withAlpha(0xFFFFFFFF, Math.min(1, 0.13f * on + 0.05f * hov)));
                Paint.borderV(ctx, x + 12, ty, side - 24, 42, 12, 1f, Colors.withAlpha(0xFFFFFFFF, Math.max(0, 0.26f * on)), Colors.withAlpha(0xFFFFFFFF, Math.max(0, 0.05f * on)));
            }
            int ink = Colors.lerp(Kit.SOFT, Kit.TEXT, Math.max(on, hov));
            Paint.icon(ctx, t.icon, slim ? x + side / 2f - 10 : x + 25, ty + 11, 20, t == tab ? Colors.lerp(Tokens.accent(), 0xFFFFFFFF, 0.35f) : ink);
            if (!slim) {
                kit.text(t.title, x + 56, ty + 21, 15, Weight.SEMIBOLD, ink);
            }
            if (kit.take("tab." + t.name(), x + 12, ty, side - 24, 42)) {
                dev.aqua.client.gui.UiSounds.click(1.05f);
                show(t);
            }
            ty += 47;
        }
        float cx = x + side + 24, cw = w - side - 48;
        kit.text(tab.title, cx, y + 36, 23, Weight.BOLD, Kit.TEXT);
        float right = x + w - 24;
        if (kit.button("close", "", Icon.CLOSE, right - 34, y + 19, 34, 34, Kit.Style.QUIET, true)) {
            close();
        }
        if (tab.module != null) {
            Module mod = Aqua.modules().byId(tab.module);
            if (mod != null) {
                kit.textRight(mod.isEnabled() ? "On" : "Off", right - 108, y + 36, 14, Weight.MEDIUM, Kit.SOFT);
                if (kit.toggle("module", right - 98, y + 23, mod.isEnabled())) {
                    mod.setEnabled(!mod.isEnabled(), false);
                }
            }
        }
        PAGES.computeIfAbsent(tab, t -> t.page.get()).draw(kit, cx, y + 70, cw, h - 70 - 22);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            kit.press();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            kit.release();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        kit.scroll((float) vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (Shows.current() != null && Shows.current().preview) {
                Shows.clear();
            } else if (kit.typing()) {
                kit.stopTyping();
            } else {
                close();
            }
            return true;
        }
        if (kit.typing()) {
            kit.key(input);
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (kit.typing()) {
            kit.type(input);
            return true;
        }
        return super.charTyped(input);
    }
}
