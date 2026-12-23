package dev.aqua.client.phone.os;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.device.PhoneModel;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.spatial.Spatial;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** The phone in front of you, for mouse and keyboard. */
public final class PhoneScreen extends Screen {
    private record Tool(String label, Icon icon, Runnable run) {}

    private static final PhoneStage STAGE = new PhoneStage("full");
    @Nullable private static PhoneScreen active;

    @Nullable private final Screen parent;
    private final PhoneOs os = PhoneOs.get();
    private final Spring in = new Spring(new Motion(0.50f, 0.86f));
    private final Spring yaw = new Spring(new Motion(0.55f, 0.62f));
    private final Spring pitch = new Spring(new Motion(0.55f, 0.62f));
    private boolean closing;
    /** The key press that opened the phone still arrives here; it must not count. */
    private boolean seen;
    private boolean turning, touching;
    private double mx = -1, my = -1;
    private float handX, handY;
    /** Middle of the phone and GUI units per millimetre. */
    private float cx, cy, mm;
    private int stageW, stageH;
    private float stageMm;
    private final List<Tool> tools = new ArrayList<>();
    private final Anim[] hover = {new Anim(140), new Anim(140), new Anim(140), new Anim(140), new Anim(140), new Anim(140)};

    public PhoneScreen(@Nullable Screen parent) {
        super(Text.literal("Aqua Phone"));
        this.parent = parent;
        PhoneModule m = PhoneModule.get();
        boolean fromHand = m != null && m.isOut();
        handX = fromHand ? -0.30f : 0;
        handY = fromHand ? 0.28f : 0.9f;
    }

    private static PhoneModel model() {
        return PhoneModule.get().model.get();
    }

    private float px() {
        return (float) client.getWindow().getScaleFactor();
    }

    private void layout() {
        PhoneModel m = model();
        float s = px(), fw = client.getWindow().getFramebufferWidth(), fh = client.getWindow().getFramebufferHeight();
        boolean window = Math.abs(width * s - fw) <= s && Math.abs(height * s - fh) <= s;
        float w = window ? fw : width * s, h = window ? fh : height * s;
        float flat = PhoneOs.fit(m, m.folds(), false, w, h), side = PhoneOs.fit(m, false, true, w, h);
        mm = Anim.lerp(flat, side, m.folds() ? 0 : Math.max(0, Math.min(1, PhoneState.turn()))) / s;
        // The middle lies on a whole pixel so that the picture is shown one to one.
        cx = Math.round(width * s / 2) / s;
        cy = Math.round(height * s / 2) / s;
    }

    /** The picture's rectangle in GUI units: x, y, width, height. */
    private float[] picture() {
        PhoneModel m = model();
        boolean side = os.sideways();
        float w = m.screenW(os.inner()) * mm, h = m.screenH() * mm;
        if (side) {
            float t = w;
            w = h;
            h = t;
        }
        float s = px();
        float x = Math.round((cx - w / 2) * s) / s, y = Math.round((cy - h / 2) * s) / s;
        return new float[]{x, y, w, h};
    }

    private boolean settled() {
        return in.peek() > 0.999f && in.settled() && Math.abs(yaw.peek()) < 0.05f && Math.abs(pitch.peek()) < 0.05f && !turning
                && PhoneState.OPEN.settled() && PhoneState.TURN.settled();
    }

    private float[] point(double x, double y) {
        float[] r = picture();
        return new float[]{(float) (x - r[0]) / r[2] * os.width(), (float) (y - r[1]) / r[3] * os.height()};
    }

    /** Where a point of the phone's screen is in the window (GUI units). */
    public double[] toScreen(float x, float y) {
        float[] r = picture();
        return new double[]{r[0] + x / os.width() * r[2], r[1] + y / os.height() * r[3]};
    }

    public boolean isSettled() {
        return settled();
    }

    private boolean onPicture(double x, double y) {
        float[] r = picture();
        return x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3];
    }

    private boolean onDevice(double x, double y) {
        PhoneModel m = model();
        float w = m.deviceWidth(os.inner()) * mm / 2, h = m.height * mm / 2;
        if (os.sideways()) {
            float t = w;
            w = h;
            h = t;
        }
        return Math.abs(x - cx) < w && Math.abs(y - cy) < h;
    }

    /** Called by the phone before the world is drawn. */
    static void drawStage() {
        PhoneScreen a = active;
        if (a == null || a.stageW <= 0) {
            return;
        }
        a.stage();
    }

    private void stage() {
        PhoneModel m = model();
        float i = in.get(), away = 1 - i;
        Matrix4f pose = new Matrix4f();
        float hm = height / mm;
        pose.translate(handX * width / mm * away, -handY * hm * away, 0);
        pose.scale(Math.max(0.05f, 1 - 0.62f * away));
        float depth = m.depth / 2 + 0.3f;
        pose.translate(0, 0, -depth);
        pose.rotateY((float) Math.toRadians(yaw.get() + away * 38));
        pose.rotateX((float) Math.toRadians(pitch.get() - away * 18));
        pose.rotateZ((float) Math.toRadians(90 * PhoneState.turn() + away * -10));
        float glare = yaw.peek() / 50f - pitch.peek() / 70f + 0.08f;
        STAGE.draw(stageW, stageH, stageMm, pose, PhoneState.device(glare), os.texture());
    }

    @Override
    protected void init() {
        active = this;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float a = Math.max(0, Math.min(1, in.peek()));
        if (client.world == null) {
            renderPanoramaBackground(ctx, delta);
        }
        ctx.fillGradient(0, 0, width, height, Colors.withAlpha(0x05070C, 0.34f * a), Colors.withAlpha(0x05070C, 0.52f * a));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (!PhoneModule.ready() || PhoneModule.get() == null) {
            return;
        }
        active = this;
        if ((int) mx != mouseX || (int) my != mouseY) {
            mx = mouseX;
            my = mouseY;
        }
        seen = true;
        layout();
        in.target(closing ? 0 : 1);
        if (closing && in.peek() < 0.06f) {
            finish();
            return;
        }
        if (!turning) {
            yaw.target(0);
            pitch.target(0);
        }
        float s = px();
        int fw = Math.max(1, Math.round(width * s)), fh = Math.max(1, Math.round(height * s));
        boolean twice = (long) fw * fh <= 2_300_000L;
        stageW = twice ? fw * 2 : fw;
        stageH = twice ? fh * 2 : fh;
        stageMm = mm * s * (twice ? 2 : 1);
        float a = Math.max(0, Math.min(1, in.peek()));
        boolean flat = settled();
        // The pointer is on the phone only when it faces you.
        boolean over = flat && !closing && (touching || onPicture(mx, my));
        float[] p = point(mx, my);
        os.fullView(over ? p[0] : -1, over ? p[1] : -1);
        if (!os.ready()) {
            return;
        }
        PhoneModel m = model();
        if (flat) {
            float dw = m.deviceWidth(os.inner()) * mm, dh = m.height * mm;
            if (os.sideways()) {
                float t = dw;
                dw = dh;
                dh = t;
            }
            R2D.shadow(ctx, cx - dw / 2, cy - dh / 2 + 6, dw, dh, m.corner * mm, 26, Colors.withAlpha(0, 0.55f * a));
        }
        if (STAGE.ready()) {
            RoundTex.region(ctx, STAGE.texture(), true, 0, 0, fw / s, fh / s, 0, 0, 1, 1, 0, 1, 0xFFFFFF);
        }
        if (flat) {
            float[] r = picture();
            float corner = m.screenCorner() * mm;
            RoundTex.surface(ctx, os.texture(), r[0], r[1], r[2], r[3], corner, 1);
        }
        toolbar(ctx, a);
    }

    // ------------------------------------------------------------------ toolbar

    private void collect() {
        tools.clear();
        PhoneModule m = PhoneModule.get();
        tools.add(new Tool("Home", Icon.GRID, () -> {
            os.unlock();
            os.goHome();
        }));
        tools.add(new Tool("Open apps", Icon.LAYERS, os::openSwitcher));
        if (m.model.get().folds()) {
            boolean open = m.duoOpen(true);
            tools.add(new Tool(open ? "Fold" : "Unfold", Icon.LAYOUT, () -> m.fold.set(open ? PhoneModule.Fold.CLOSED : PhoneModule.Fold.AUTO)));
        } else if (os.canTurn()) {
            tools.add(new Tool(os.sideways() ? "Turn upright" : "Turn sideways", Icon.RESET, () -> os.turn(!os.sideways())));
        }
        if (client.player != null) {
            tools.add(new Tool("Hold in hand", Icon.HAND, () -> {
                m.setOut(true);
                close();
            }));
            if (Spatial.available()) {
                tools.add(new Tool("Leave in the air", Icon.PIN, () -> {
                    in.snap(1);
                    active = null;
                    Spatial.openInAir(new PhoneScreen(null));
                }));
            }
        }
        tools.add(new Tool("Close", Icon.CLOSE, this::close));
    }

    private float toolSize() {
        return Math.max(22, Math.min(34, height * 0.075f));
    }

    private float toolX() {
        PhoneModel m = model();
        float half = os.sideways() ? m.height * mm / 2 : m.deviceWidth(os.inner()) * mm / 2;
        float s = toolSize();
        return Math.min(width - s - 5, cx + half + 14);
    }

    private float toolY(int i) {
        float s = toolSize() + 7;
        return cy - tools.size() * s / 2 + i * s;
    }

    private int toolAt(double x, double y) {
        float s = toolSize(), tx = toolX();
        if (x < tx || x >= tx + s) {
            return -1;
        }
        for (int i = 0; i < tools.size(); i++) {
            if (y >= toolY(i) && y < toolY(i) + s) {
                return i;
            }
        }
        return -1;
    }

    private void toolbar(DrawContext ctx, float a) {
        collect();
        float s = toolSize(), x = toolX();
        int at = turning || touching ? -1 : toolAt(mx, my);
        for (int i = 0; i < tools.size() && i < hover.length; i++) {
            Tool t = tools.get(i);
            float y = toolY(i), h = hover[i].target(at == i).get();
            R2D.glass(ctx, x, y, s, s, s / 2, R2D.ALL, 1.2f, Colors.withAlpha(0x9AA4B4, a), Colors.withAlpha(0x2A2F3A, 0.72f * a));
            R2D.round(ctx, x, y, s, s, s / 2, Colors.withAlpha(0xFFFFFF, (0.10f + 0.16f * h) * a));
            R2D.outlineGradientV(ctx, x, y, s, s, s / 2, 0.8f, R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.45f * a), Colors.withAlpha(0xFFFFFF, 0.10f * a));
            R2D.icon(ctx, t.icon(), x + s * 0.27f, y + s * 0.27f, s * 0.46f, Colors.withAlpha(0xFFFFFF, a));
            if (h > 0.02f) {
                float tw = R2D.width(t.label(), 8.5f, Ui.M), lx = x - tw - 20;
                R2D.round(ctx, lx, y + s / 2 - 9, tw + 14, 18, 9, Colors.withAlpha(0x101218, 0.86f * h * a));
                R2D.textMid(ctx, t.label(), lx + 7, y + s / 2, 8.5f, Ui.M, Colors.withAlpha(0xFFFFFF, h * a));
            }
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public void mouseMoved(double x, double y) {
        mx = x;
        my = y;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        mx = click.x();
        my = click.y();
        if (closing) {
            return true;
        }
        int tool = toolAt(mx, my);
        if (tool >= 0 && click.button() == 0) {
            UiSounds.click(1.2f);
            tools.get(tool).run().run();
            return true;
        }
        if (click.button() == 3) {
            os.back();
            return true;
        }
        if (settled() && onPicture(mx, my)) {
            float[] p = point(mx, my);
            os.fullView(p[0], p[1]);
            touching = true;
            os.down(p[0], p[1], click.button());
            return true;
        }
        if (click.button() == 0 || click.button() == 1) {
            turning = true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        mx = click.x();
        my = click.y();
        if (touching) {
            float[] p = point(mx, my);
            os.fullView(p[0], p[1]);
            if (os.isDown()) {
                os.drag(p[0], p[1]);
            }
        } else if (turning) {
            float k = 180f / Math.max(120, height);
            yaw.snap(Math.max(-200, Math.min(200, yaw.peek() + (float) dx * k)));
            pitch.snap(Math.max(-60, Math.min(60, pitch.peek() + (float) dy * k)));
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        mx = click.x();
        my = click.y();
        if (touching) {
            float[] p = point(mx, my);
            os.up(p[0], p[1], click.button());
            touching = false;
        }
        if (turning) {
            turning = false;
            // Come back the short way.
            if (Math.abs(yaw.peek()) > 180) {
                yaw.snap(yaw.peek() - Math.signum(yaw.peek()) * 360);
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (settled() && onPicture(x, y)) {
            float[] p = point(x, y);
            os.scroll(p[0], p[1], (float) -horizontal * 60, (float) -vertical * 60);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput in) {
        if (!seen) {
            return true;
        }
        if (in.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (!os.escape()) {
                close();
            }
            return true;
        }
        if (os.key(in)) {
            return true;
        }
        PhoneModule m = PhoneModule.get();
        boolean typing = os.front() != null && os.front().typing() || os.panel == PhoneOs.Panel.SEARCH || os.front() == null && !os.locked;
        if (!typing && m != null) {
            var key = net.minecraft.client.util.InputUtil.fromKeyCode(in);
            if (matches(m.open, key)) {
                close();
                return true;
            }
            if (matches(m.takeOut, key) && client.player != null) {
                m.setOut(true);
                close();
                return true;
            }
            if (matches(m.next, key)) {
                os.page(1);
                return true;
            }
            if (matches(m.previous, key)) {
                os.page(-1);
                return true;
            }
        }
        return false;
    }

    private static boolean matches(dev.aqua.client.setting.KeySetting s, net.minecraft.client.util.InputUtil.Key k) {
        return s.keybind().isBound() && s.matches(k.getCategory(), k.getCode());
    }

    @Override
    public boolean charTyped(CharInput in) {
        return seen && os.character(in);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        if (closing) {
            finish();
            return;
        }
        PhoneModule m = PhoneModule.get();
        boolean hand = m != null && m.isOut();
        handX = hand ? -0.30f : 0;
        handY = hand ? 0.28f : 0.9f;
        closing = true;
        in.motion(new Motion(0.30f, 1f));
        UiSounds.click(0.9f);
    }

    private void finish() {
        if (client != null) {
            client.setScreen(parent instanceof PhoneScreen ? null : parent);
        }
    }

    @Override
    public void removed() {
        if (active == this) {
            active = null;
            STAGE.close();
        }
    }
}
