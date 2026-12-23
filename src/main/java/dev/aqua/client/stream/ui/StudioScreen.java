package dev.aqua.client.stream.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.chat.ChatHub;
import dev.aqua.client.stream.chat.ChatSource;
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

/** The giveaway window: set-up, people, the draw, history and live chats, with a sidebar. */
public final class StudioScreen extends Screen {
    public enum Page {
        GIVEAWAY("Giveaway", Icon.GIFT), PEOPLE("People", Icon.PERSON), DRAW("Draw", Icon.SPARKLES), HISTORY("History", Icon.CLOCK), CHAT("Live chats", Icon.CHAT);

        final String label;
        final Icon icon;

        Page(String label, Icon icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    /** The window in its own units. */
    static final float W = 980, H = 640, SIDE = 196;
    private static Page last = Page.GIVEAWAY;

    @Nullable private final Screen parent;
    private final Kit kit = new Kit();
    private final Spring open = new Spring(0, Motion.STANDARD);
    private final Spring turn = new Spring(1, Motion.STANDARD);
    private final Map<Page, StudioPage> pages = new EnumMap<>(Page.class);
    private boolean closing;

    public StudioScreen(@Nullable Screen parent) {
        super(Text.literal("Giveaway"));
        this.parent = parent instanceof StudioScreen || parent instanceof DrawScreen ? null : parent;
    }

    public StudioScreen page(Page p) {
        if (last != p) {
            last = p;
            turn.snap(0).target(1);
        }
        return this;
    }

    public Page page() {
        return last;
    }

    public Kit kit() {
        return kit;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private float unit() {
        return Math.min(width / (W + 28), height / (H + 28));
    }

    private float left() {
        return (width / unit() - W) / 2;
    }

    private float top() {
        return (height / unit() - H) / 2;
    }

    /** GUI position of a control (used by the in-game tests to click it like a player). */
    @Nullable
    public double[] where(String id) {
        float[] p = kit.place(id);
        return p == null ? null : new double[]{(p[0] + left()) * unit(), (p[1] + top()) * unit()};
    }

    private StudioPage current() {
        return pages.computeIfAbsent(last, p -> switch (p) {
            case GIVEAWAY -> new SetupPage(this);
            case PEOPLE -> new PeoplePage(this);
            case DRAW -> new DrawPage(this);
            case HISTORY -> new HistoryPage(this);
            case CHAT -> new ChatPage(this);
        });
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            renderPanoramaBackground(ctx, delta);
        }
        Glass.backdrop(ctx, false);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float a = open.target(closing ? 0 : 1).get01();
        if (closing && a < 0.03f) {
            client.setScreen(parent);
            return;
        }
        float u = unit(), x = left(), y = top();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(u, u);
        ctx.getMatrices().translate(x + W / 2, y + H / 2);
        ctx.getMatrices().scale(0.96f + 0.04f * a, 0.96f + 0.04f * a);
        ctx.getMatrices().translate(-W / 2, -H / 2);
        Glass.window(ctx, 0, 0, W, H, 26, a);
        kit.alpha = a;
        kit.begin(ctx, mouseX / u - x, mouseY / u - y);
        side(a);
        float t = turn.get01();
        kit.alpha = a * t;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, 10 * (1 - t));
        current().draw(kit, SIDE + 24, 0, W - SIDE - 48, H);
        ctx.getMatrices().popMatrix();
        kit.alpha = a;
        kit.end();
        ctx.getMatrices().popMatrix();
    }

    private void side(float a) {
        R2D.round(kit.ctx, 10, 10, SIDE - 10, H - 20, 18, Colors.withAlpha(0xFFFFFF, 0.055f * a));
        R2D.outlineGradientV(kit.ctx, 10, 10, SIDE - 10, H - 20, 18, 0.7f, R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.20f * a), Colors.withAlpha(0xFFFFFF, 0.05f * a));
        // The window's close button.
        boolean hv = kit.hover(24, 24, 20, 20);
        R2D.circle(kit.ctx, 34, 34, 7, kit.a(0xFFFF6159));
        if (hv) {
            R2D.icon(kit.ctx, Icon.CLOSE, 30, 30, 8, kit.a(0xCC4A0B06));
        }
        kit.zone(24, 24, 20, 20, this::close);
        float at = kit.glide("side", last.ordinal(), Motion.SNAPPY);
        float y0 = 62, rh = 42;
        R2D.round(kit.ctx, 20, y0 + at * rh, SIDE - 30, rh - 4, 11, Colors.withAlpha(Aqua.theme().accent(), 0.85f * a));
        R2D.outlineGradientV(kit.ctx, 20, y0 + at * rh, SIDE - 30, rh - 4, 11, 0.7f, R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.45f * a), Colors.withAlpha(0xFFFFFF, 0.08f * a));
        for (Page p : Page.values()) {
            float y = y0 + p.ordinal() * rh;
            boolean on = p == last, over = kit.hover(20, y, SIDE - 30, rh - 4);
            if (over && !on) {
                R2D.round(kit.ctx, 20, y, SIDE - 30, rh - 4, 11, Colors.withAlpha(0xFFFFFF, 0.08f * a));
            }
            int c = on ? dev.aqua.client.design.Tokens.onAccent() : Kit.SOFT;
            R2D.icon(kit.ctx, p.icon, 32, y + 10, 18, kit.a(c));
            kit.text(p.label, 60, y + 19, 14.5f, Weight.SEMIBOLD, c);
            kit.button("page." + p.name().toLowerCase(java.util.Locale.ROOT), 20, y, SIDE - 30, rh - 4, "", null, Kit.Look.PLAIN, true, () -> page(p));
        }
        // The chats at a glance.
        float y = H - 34;
        for (ChatSource s : ChatHub.get().sources()) {
            R2D.circle(kit.ctx, 32, y, 4.5f, kit.a(s.platform().color));
            kit.cut(s.platform().label, 44, y, 12.5f, Weight.MEDIUM, Kit.SOFT, 60);
            kit.right(s.status().label, SIDE - 22, y, 11.5f, Weight.MEDIUM, status(s.status()));
            y -= 22;
        }
    }

    static int status(ChatSource.Status s) {
        return switch (s) {
            case LIVE -> Kit.GREEN;
            case CONNECTING, RETRYING -> Kit.AMBER;
            case FAILED -> Kit.RED;
            default -> Kit.DIM;
        };
    }

    // ------------------------------------------------------------------ input

    private float ux(double x) {
        return (float) x / unit() - left();
    }

    private float uy(double y) {
        return (float) y / unit() - top();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            kit.click(ux(click.x()), uy(click.y()));
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        kit.drag(ux(click.x()));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        kit.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        return kit.scroll(ux(x), uy(y), (float) dy);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (kit.key(input)) {
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (!current().back()) {
                close();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(CharInput input) {
        return kit.type(input.asString());
    }

    @Override
    public void close() {
        kit.blur(true);
        closing = true;
    }

    @Override
    public void removed() {
        pages.values().forEach(StudioPage::closed);
    }
}
