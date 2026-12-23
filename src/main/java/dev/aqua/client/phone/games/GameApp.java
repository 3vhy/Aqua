package dev.aqua.client.phone.games;

import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.phone.os.PhoneData;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** What the phone's games share: score and best score, pause, the end card, swipes and arrow keys. */
public abstract class GameApp extends UiApp {
    protected enum State { READY, PLAY, PAUSED, OVER }

    /** A direction from a swipe or the arrow keys. */
    protected static final int LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3;

    protected State state = State.READY;
    protected long score;
    private boolean record;
    private boolean started;
    private long overAt;
    private float sx, sy;
    private boolean swiped;

    protected GameApp(String id, String name, Icon icon, int top, int bottom) {
        super(id, name, icon, top, bottom);
    }

    /** Sets up a new round. */
    protected abstract void reset();

    /** Moves the game on by {@code dt} seconds (only while playing). */
    protected abstract void step(float dt);

    /** Draws the game into the area (x, y, w, h). */
    protected abstract void board(Ui u, float x, float y, float w, float h);

    protected void direction(int dir) {}

    /** A tap on the board, relative to the area. */
    protected void tapped(float x, float y) {}

    protected abstract int back(boolean bottom);

    protected String hint() {
        return "Tap to play";
    }

    protected boolean pausable() {
        return true;
    }

    protected String result() {
        return "Game over";
    }

    @Override
    public boolean lightBackground() {
        int c = back(false);
        return (c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255) > 1500;
    }

    protected final int ink() {
        return lightBackground() ? 0xFF22252B : 0xFFFFFFFF;
    }

    public final long score() {
        return score;
    }

    public final boolean running() {
        return state == State.PLAY;
    }

    public final boolean finished() {
        return state == State.OVER;
    }

    public final void restart() {
        score = 0;
        record = false;
        reset();
        state = State.PLAY;
        started = true;
    }

    protected final void over() {
        if (state == State.OVER) {
            return;
        }
        state = State.OVER;
        overAt = System.currentTimeMillis();
        record = PhoneData.score(id(), score) && score > 0;
        UiSounds.click(0.6f);
    }

    protected static void beep(float pitch) {
        UiSounds.click(pitch);
    }

    @Override
    protected void draw(Ui u) {
        if (!started) {
            started = true;
            reset();
        }
        u.palette(!lightBackground());
        R2D.roundGradientV(u.ctx, 0, 0, u.w, u.h, 0, back(false), back(true));
        float dt = Math.min(0.05f, u.dt);
        if (state == State.PLAY) {
            step(dt);
        }
        float top = u.top + 4, cw = Math.min(u.w - 28, 520), x = (u.w - cw) / 2;
        head(u, x, top, cw);
        float by = top + 58, bh = u.h - by - u.bottom - 4;
        u.draggable("gboard", 0, by, u.w, u.h - by, (px, py, ph) -> finger(px, py, ph));
        board(u, 0, by, u.w, bh);
        if (state == State.READY || state == State.PAUSED) {
            card(u, state == State.READY ? name() : "Paused", state == State.READY ? hint() : "Tap to go on", null);
        } else if (state == State.OVER && System.currentTimeMillis() - overAt > 450) {
            card(u, result(), record ? "New best: " + score : "Score " + score + "   Best " + PhoneData.best(id()), "Play again");
        }
    }

    protected void head(Ui u, float x, float y, float w) {
        chip(u, "Score", String.valueOf(score), x, y);
        chip(u, "Best", String.valueOf(Math.max(score, PhoneData.best(id()))), x + 104, y);
        u.disc("gnew", Icon.RESET, x + w - 20, y + 24, 19, Colors.withAlpha(ink(), 0.13f), ink(), this::restart);
        if (pausable()) {
            u.disc("gpause", state == State.PAUSED ? Icon.PLAY : Icon.PAUSE, x + w - 68, y + 24, 19, Colors.withAlpha(ink(), 0.13f), ink(), () -> {
                if (state == State.PLAY) {
                    state = State.PAUSED;
                } else if (state == State.PAUSED) {
                    state = State.PLAY;
                }
            });
        }
    }

    protected final void chip(Ui u, String label, String value, float x, float y) {
        u.round(x, y, 96, 48, 14, Colors.withAlpha(ink(), 0.10f));
        u.center(label, x + 48, y + 14, 11.5f, Ui.M, Colors.withAlpha(ink(), 0.65f));
        u.centerFit(value, x + 48, y + 32, 88, 18, Ui.B, ink());
    }

    private void card(Ui u, String title, String text, String button) {
        float w = Math.min(290, u.w - 50);
        java.util.List<String> lines = u.wrap(text, w - 36, 15, Ui.M);
        float h = button == null ? 94 + lines.size() * 20 : 152 + lines.size() * 20, x = (u.w - w) / 2, y = u.h * 0.46f - h / 2;
        float a = u.anim("gcard" + state, 1, 200);
        R2D.shadow(u.ctx, x, y + 8, w, h, 26, 30, 0x66000000);
        u.round(x, y, w, h, 26, Colors.withAlpha(0x17181D, 0.90f * a));
        R2D.outlineGradientV(u.ctx, x, y, w, h, 26, 1, R2D.ALL, 0x55FFFFFF, 0x14FFFFFF);
        u.centerFit(title, u.w / 2, y + 42, w - 30, 25, Ui.B, 0xFFFFFFFF);
        for (int i = 0; i < lines.size(); i++) {
            u.center(lines.get(i), u.w / 2, y + 76 + i * 20, 15, Ui.M, 0xC8FFFFFF);
        }
        if (button != null) {
            u.button("gagain", button, null, x + 22, y + h - 66, w - 44, 46, 0xFFFFFFFF, 0xFF17181D, this::restart);
        }
    }

    private void finger(float x, float y, int phase) {
        if (phase == Ui.Drag.DOWN) {
            sx = x;
            sy = y;
            swiped = false;
            pressed(x, y);
        } else if (phase == Ui.Drag.MOVE) {
            moved(x, y);
            float dx = x - sx, dy = y - sy;
            if (state == State.PLAY && Math.max(Math.abs(dx), Math.abs(dy)) > 24) {
                direction(Math.abs(dx) > Math.abs(dy) ? dx < 0 ? LEFT : RIGHT : dy < 0 ? UP : DOWN);
                swiped = true;
                sx = x;
                sy = y;
            }
        } else {
            released(x, y);
            if (swiped) {
                return;
            }
            if (state == State.READY) {
                restart();
            } else if (state == State.PAUSED) {
                state = State.PLAY;
            } else if (state == State.PLAY) {
                tapped(x, y);
            }
        }
    }

    protected void pressed(float x, float y) {}

    protected void moved(float x, float y) {}

    protected void released(float x, float y) {}

    @Override
    public boolean key(KeyInput in) {
        int d = switch (in.key()) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> LEFT;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> RIGHT;
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> UP;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> DOWN;
            default -> -1;
        };
        if (in.key() == GLFW.GLFW_KEY_P && pausable()) {
            state = state == State.PLAY ? State.PAUSED : state == State.PAUSED ? State.PLAY : state;
            return true;
        }
        boolean fire = in.key() == GLFW.GLFW_KEY_SPACE || in.key() == GLFW.GLFW_KEY_ENTER;
        if (d < 0 && !fire) {
            return super.key(in);
        }
        if (state == State.READY || state == State.OVER && fire && System.currentTimeMillis() - overAt > 700) {
            restart();
            return true;
        }
        if (state == State.PAUSED) {
            state = State.PLAY;
        }
        if (state == State.PLAY) {
            if (fire) {
                action();
            } else {
                direction(d);
            }
        }
        return true;
    }

    /** -1, 0 or 1 while a left or right key is held in the full view (in the hand those keys walk). */
    protected static int steer() {
        if (!PhoneOs.get().inUse()) {
            return 0;
        }
        var w = MinecraftClient.getInstance().getWindow();
        boolean l = InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT) || InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_A);
        boolean r = InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_RIGHT) || InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_D);
        return l == r ? 0 : l ? -1 : 1;
    }

    /** Space or Enter. */
    protected void action() {}

    /** With the phone in the hand, the next and previous keys play too. */
    @Override
    public boolean page(int dir) {
        if (state == State.READY || state == State.OVER) {
            restart();
        } else if (state == State.PAUSED) {
            state = State.PLAY;
        } else {
            action();
        }
        return true;
    }

    @Override
    public void onPause() {
        if (state == State.PLAY && pausable()) {
            state = State.PAUSED;
        }
    }
}
