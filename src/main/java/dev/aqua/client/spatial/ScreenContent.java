package dev.aqua.client.spatial;

import dev.aqua.client.render.Icon;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.gui.screen.ingame.BookEditScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import org.jetbrains.annotations.Nullable;

/**
 * Any normal Screen, running in a window in the air. The screen believes it is the open screen: while
 * its code runs, the game's current screen and window size are the panel's, and
 * {@code setScreen} calls it makes change this window instead of taking over the monitor.
 */
public final class ScreenContent extends AirContent {
    /** The window whose screen code is running right now. */
    @Nullable private static ScreenContent running;

    private Screen screen;
    @Nullable private final String key;
    private int w = 640, h = 360;
    private boolean started;
    private boolean escaped;
    @Nullable private Screen pending;
    private boolean closeWanted;
    private long lastClick;
    private int lastButton = -1;

    public ScreenContent(Screen screen, @Nullable String key) {
        this.screen = screen;
        this.key = key;
    }

    public Screen screen() {
        return screen;
    }

    /**
     * Screens that belong to the real monitor: containers talk to the server and must be the open
     * screen; death, pause, sign, book and chat screens stop the game or change what keys do.
     */
    public static boolean accepts(@Nullable Screen s) {
        if (s == null || s instanceof HandledScreen<?> || s instanceof DeathScreen || s instanceof GameMenuScreen || s instanceof TitleScreen
                || s instanceof ChatScreen || s instanceof AbstractSignEditScreen || s instanceof BookEditScreen) {
            return false;
        }
        String n = s.getClass().getName();
        return !n.endsWith("HudEditorScreen") && !n.endsWith("AquaPauseScreen") && !n.endsWith("AquaTitleScreen") && !n.endsWith("EmoteWheelScreen");
    }

    // ------------------------------------------------------------------ running the screen's code

    /** Called at the start of {@code MinecraftClient.setScreen}: true if a window in the air took the change. */
    public static boolean redirect(@Nullable Screen next) {
        ScreenContent c = running;
        if (c == null) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            leave();
            return false;
        }
        if (next == null) {
            c.closeWanted = true;
            return true;
        }
        if (next == c.screen) {
            return true;
        }
        if (!accepts(next)) {
            // Belongs on the monitor (the HUD editor, an inventory): open it there, for real.
            leave();
            AirMetrics.real(() -> mc.setScreen(next));
            return true;
        }
        c.pending = next;
        return true;
    }

    /** Stops treating the running code as a window's (the game is disconnecting, or a real screen opens). */
    public static void leave() {
        if (running != null) {
            running.escaped = true;
            running = null;
            MinecraftClient.getInstance().currentScreen = null;
        }
    }

    private void host(Runnable body) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (running != null || !started) {
            return;
        }
        Screen before = mc.currentScreen;
        running = this;
        escaped = false;
        mc.currentScreen = screen;
        try {
            AirMetrics.with(w, h, window != null ? window.surface().scale() : 2, body);
        } finally {
            if (!escaped) {
                mc.currentScreen = before;
            }
            running = null;
        }
        settle();
    }

    /** Applies a screen change or close the screen asked for, once its code has finished. */
    private void settle() {
        if (closeWanted) {
            closeWanted = false;
            pending = null;
            window.close();
        } else if (pending != null) {
            Screen next = pending;
            pending = null;
            host(() -> screen.removed());
            screen = next;
            start();
        }
    }

    private void start() {
        started = true;
        host(() -> {
            screen.onDisplayed();
            screen.init(w, h);
        });
    }

    // ------------------------------------------------------------------ content

    @Override
    public String title() {
        String t = screen.getTitle().getString();
        return t.isBlank() ? "Window" : t;
    }

    @Override
    public Icon icon() {
        return dev.aqua.client.gui.Menus.isMenu(screen) ? Icon.DROP : Icon.LAYOUT;
    }

    @Override
    public int[] size() {
        int[] s = screen instanceof AirScreen a ? a.airSize() : null;
        return s != null ? s : new int[]{640, 360};
    }

    @Override
    public String saveKey() {
        return key;
    }

    @Override
    public void resized(int nw, int nh) {
        w = nw;
        h = nh;
        if (!started) {
            start();
        } else {
            host(() -> screen.resize(w, h));
        }
    }

    @Override
    public void render(DrawContext ctx, int width, int height, float mx, float my, float delta) {
        host(() -> screen.renderWithTooltip(ctx, (int) Math.floor(mx), (int) Math.floor(my), delta));
    }

    @Override
    public void tick() {
        host(screen::tick);
    }

    private static final long DOUBLE_MS = 250;

    @Override
    public void mouseDown(float x, float y, int button, int modifiers, boolean ignored) {
        long now = net.minecraft.util.Util.getMeasuringTimeMs();
        boolean doubled = button == lastButton && now - lastClick < DOUBLE_MS;
        lastClick = now;
        lastButton = button;
        host(() -> {
            screen.applyMousePressScrollNarratorDelay();
            screen.mouseMoved(x, y);
            screen.mouseClicked(new Click(x, y, new MouseInput(button, modifiers)), doubled);
        });
    }

    @Override
    public void mouseUp(float x, float y, int button) {
        host(() -> screen.mouseReleased(new Click(x, y, new MouseInput(button, 0))));
    }

    @Override
    public void mouseDrag(float x, float y, float dx, float dy, int button) {
        host(() -> {
            screen.mouseMoved(x, y);
            screen.mouseDragged(new Click(x, y, new MouseInput(button, 0)), dx, dy);
        });
    }

    @Override
    public void scroll(float x, float y, double horizontal, double vertical) {
        host(() -> screen.mouseScrolled(x, y, horizontal, vertical));
    }

    @Override
    public void key(KeyInput input, boolean repeat) {
        host(() -> screen.keyPressed(input));
    }

    @Override
    public void keyUp(KeyInput input) {
        host(() -> screen.keyReleased(input));
    }

    @Override
    public void character(CharInput input) {
        host(() -> screen.charTyped(input));
    }

    @Override
    public boolean wantsKeyboard() {
        if (screen instanceof AirScreen a) {
            return a.wantsKeyboard();
        }
        if (screen instanceof KeybindsScreen k && k.selectedKeyBinding != null) {
            return true;
        }
        return textField(screen) != null;
    }

    @Override
    public boolean typable() {
        return true;
    }

    /** The active vanilla text field, however deep. */
    @Nullable
    private static Element textField(ParentElement p) {
        Element e = p.getFocused();
        for (int depth = 0; e != null && depth < 12; depth++) {
            if (e instanceof TextFieldWidget t) {
                return t.isActive() ? t : null;
            }
            if (e instanceof EditBoxWidget b) {
                return b.isFocused() ? b : null;
            }
            e = e instanceof ParentElement q ? q.getFocused() : null;
        }
        return null;
    }

    @Override
    public void releaseKeyboard() {
        if (screen instanceof AirScreen a) {
            a.releaseKeyboard();
        } else {
            host(() -> {
                screen.setFocused(null);
            });
        }
    }

    @Override
    public void closed() {
        if (started) {
            try {
                host(() -> screen.removed());
            } catch (RuntimeException e) {
                Problems.report("A window in the air could not close cleanly", e);
            }
        }
    }
}
