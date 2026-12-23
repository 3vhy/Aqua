package dev.aqua.client.phone.games;

import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** Clear the field without touching a mine. The first tap is always safe. */
public final class MinesGame extends GameApp {
    private static final int[][] LEVELS = {{8, 10, 10}, {10, 13, 22}, {12, 16, 38}};
    private static final String[] NAMES = {"Easy", "Medium", "Hard"};
    private static final int[] INK = {0, 0xFF2F7BEA, 0xFF2EA34A, 0xFFE5483C, 0xFF6B45C9, 0xFFB5552B, 0xFF1F9EA8, 0xFF333333, 0xFF777777};

    private int level, w, h, mines, open, flags;
    private boolean[] mine, seen, flag;
    private boolean laid, won, flagging;
    private float time;
    private int hit = -1;
    private long downAt;
    private int downCell = -1;
    private boolean held;
    private float bx, by, cell;

    public MinesGame() {
        super("gmines", "Mines", Icon.FLASK, 0xFFB9C4D2, 0xFF7C8A9C);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0xCFE3C0, a), Colors.withAlpha(0x93BF82, a));
        bomb(c, x + s / 2, y + s / 2, s * 0.21f, a);
    }

    private static void bomb(DrawContext c, float x, float y, float r, float a) {
        int k = Colors.withAlpha(0x2B2F38, a);
        for (int i = 0; i < 4; i++) {
            double d = Math.PI * i / 4;
            float dx = (float) Math.cos(d) * r * 1.4f, dy = (float) Math.sin(d) * r * 1.4f;
            R2D.line(c, x - dx, y - dy, x + dx, y + dy, r * 0.28f, k);
        }
        R2D.circle(c, x, y, r, k);
        R2D.circle(c, x - r * 0.33f, y - r * 0.33f, r * 0.24f, Colors.withAlpha(0xFFFFFF, 0.85f * a));
    }

    private static void banner(DrawContext c, float x, float y, float s) {
        R2D.round(c, x + s * 0.32f, y + s * 0.22f, s * 0.07f, s * 0.56f, s * 0.03f, 0xFF3A3F49);
        for (int i = 0; i < 8; i++) {
            float t = i / 8f;
            R2D.rect(c, x + s * 0.39f + s * 0.37f * t, y + s * (0.22f + 0.17f * t), s * 0.048f, s * 0.34f * (1 - t), 0xFFE5483C);
        }
        R2D.round(c, x + s * 0.22f, y + s * 0.74f, s * 0.28f, s * 0.07f, s * 0.03f, 0xFF3A3F49);
    }

    @Override
    protected int back(boolean bottom) {
        return bottom ? 0xFFD6E6CD : 0xFFF2F8EE;
    }

    @Override
    protected String hint() {
        return "Hold or right-click to put a flag";
    }

    @Override
    protected boolean pausable() {
        return false;
    }

    @Override
    protected void reset() {
        w = LEVELS[level][0];
        h = LEVELS[level][1];
        mines = LEVELS[level][2];
        mine = new boolean[w * h];
        seen = new boolean[w * h];
        flag = new boolean[w * h];
        laid = won = false;
        open = flags = 0;
        time = 0;
        hit = -1;
    }

    private void lay(int safe) {
        laid = true;
        Random r = new Random();
        int left = mines;
        while (left > 0) {
            int i = r.nextInt(w * h);
            if (!mine[i] && Math.max(Math.abs(i % w - safe % w), Math.abs(i / w - safe / w)) > 1) {
                mine[i] = true;
                left--;
            }
        }
    }

    private int around(int i, boolean[] of) {
        int n = 0;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int x = i % w + dx, y = i / w + dy;
                if ((dx != 0 || dy != 0) && x >= 0 && y >= 0 && x < w && y < h && of[y * w + x]) {
                    n++;
                }
            }
        }
        return n;
    }

    private void reveal(int start) {
        if (!laid) {
            lay(start);
        }
        Deque<Integer> todo = new ArrayDeque<>();
        todo.add(start);
        while (!todo.isEmpty()) {
            int i = todo.poll();
            if (seen[i] || flag[i]) {
                continue;
            }
            if (mine[i]) {
                hit = i;
                score = 0;
                over();
                return;
            }
            seen[i] = true;
            open++;
            if (around(i, mine) == 0) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int x = i % w + dx, y = i / w + dy;
                        if (x >= 0 && y >= 0 && x < w && y < h && !seen[y * w + x]) {
                            todo.add(y * w + x);
                        }
                    }
                }
            }
        }
        beep(1.3f);
        if (open == w * h - mines) {
            won = true;
            score = Math.max(1, Math.round((level + 1) * 1000 - time * 4));
            over();
        }
    }

    private int at(float x, float y) {
        int cx = (int) Math.floor((x - bx) / cell), cy = (int) Math.floor((y + offsetY - by) / cell);
        return cx < 0 || cy < 0 || cx >= w || cy >= h ? -1 : cy * w + cx;
    }

    private float offsetY;

    private void toggle(int i) {
        if (!seen[i]) {
            flag[i] = !flag[i];
            flags += flag[i] ? 1 : -1;
            beep(flag[i] ? 1.7f : 1.1f);
        }
    }

    private void use(int i) {
        if (seen[i]) {
            // All mines around it marked: open the rest.
            if (around(i, mine) > 0 && around(i, flag) == around(i, mine)) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int x = i % w + dx, y = i / w + dy;
                        if (x >= 0 && y >= 0 && x < w && y < h && state == State.PLAY && !seen[y * w + x] && !flag[y * w + x]) {
                            reveal(y * w + x);
                        }
                    }
                }
            }
        } else if (flagging) {
            toggle(i);
        } else if (!flag[i]) {
            reveal(i);
        }
    }

    @Override
    protected void pressed(float x, float y) {
        downCell = at(x, y);
        downAt = System.currentTimeMillis();
        held = false;
    }

    @Override
    protected void released(float x, float y) {
        downCell = -1;
    }

    @Override
    protected void tapped(float x, float y) {
        int i = at(x, y);
        if (!held && i >= 0) {
            use(i);
        }
    }

    @Override
    public boolean mouseDown(float x, float y, int button) {
        if (button == 1 && state == State.PLAY) {
            int cx = (int) Math.floor((x - bx) / cell), cy = (int) Math.floor((y - by) / cell);
            if (cx >= 0 && cy >= 0 && cx < w && cy < h) {
                toggle(cy * w + cx);
            }
            return true;
        }
        return super.mouseDown(x, y, button);
    }

    @Override
    protected void step(float dt) {
        if (laid) {
            time = Math.min(5999, time + dt);
        }
        if (downCell >= 0 && !held && System.currentTimeMillis() - downAt > 380) {
            held = true;
            toggle(downCell);
        }
    }

    @Override
    protected void head(Ui u, float x, float y, float cw) {
        chip(u, "Mines", String.valueOf(mines - flags), x, y);
        chip(u, "Time", String.format(java.util.Locale.ROOT, "%d:%02d", (int) time / 60, (int) time % 60), x + 104, y);
        u.disc("gnew", Icon.RESET, x + cw - 20, y + 24, 19, Colors.withAlpha(ink(), 0.13f), ink(), this::restart);
        u.disc("gflag", Icon.PIN, x + cw - 68, y + 24, 19, flagging ? 0xFFE5483C : Colors.withAlpha(ink(), 0.13f), flagging ? 0xFFFFFFFF : ink(), () -> flagging = !flagging);
    }

    @Override
    protected void board(Ui u, float x, float y, float aw, float ah) {
        offsetY = y;
        float sw = Math.min(300, aw - 40);
        cell = Math.min((aw - 24) / w, (ah - 60) / h);
        bx = x + (aw - cell * w) / 2;
        by = y + 50 + (ah - 50 - cell * h) / 2;
        u.segmented("mlevel", NAMES, level, x + (aw - sw) / 2, y + 4, sw, i -> {
            level = i;
            restart();
        });
        R2D.shadow(u.ctx, bx - 6, by, cell * w + 12, cell * h + 10, 14, 18, 0x33284020);
        u.round(bx - 6, by - 6, cell * w + 12, cell * h + 12, 14, 0xFF7FA772);
        for (int i = 0; i < w * h; i++) {
            float cx = bx + (i % w) * cell, cy = by + (i / w) * cell;
            boolean odd = (i % w + i / w) % 2 == 0;
            boolean bomb = state == State.OVER && !won && mine[i];
            if (seen[i] || bomb) {
                R2D.rect(u.ctx, cx, cy, cell, cell, i == hit ? 0xFFE5483C : odd ? 0xFFEFE3CB : 0xFFE6D8BC);
                if (bomb) {
                    bomb(u.ctx, cx + cell / 2, cy + cell / 2, cell * 0.22f, 1);
                } else {
                    int n = around(i, mine);
                    if (n > 0) {
                        u.center(String.valueOf(n), cx + cell / 2, cy + cell / 2, 19, Ui.B, INK[n]);
                    }
                }
            } else {
                boolean down = i == downCell && !held;
                R2D.rect(u.ctx, cx, cy, cell, cell, down ? 0xFF8FC27F : odd ? 0xFFAEDB9C : 0xFFA2D290);
                R2D.rect(u.ctx, cx, cy, cell, 1.4f, 0x40FFFFFF);
                if (flag[i]) {
                    banner(u.ctx, cx, cy, cell);
                }
            }
        }
    }

    @Override
    protected String result() {
        return won ? "Field cleared" : "Boom";
    }

    @Override
    public boolean page(int dir) {
        if (state != State.PLAY) {
            restart();
        }
        return true;
    }
}
