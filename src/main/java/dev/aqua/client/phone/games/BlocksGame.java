package dev.aqua.client.phone.games;

import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Falling pieces: fill whole rows to clear them. */
public final class BlocksGame extends GameApp {
    private static final int W = 10, H = 20;
    private static final int[][] SHAPES = {
            {0, 1, 1, 1, 2, 1, 3, 1}, {0, 0, 0, 1, 1, 1, 2, 1}, {2, 0, 0, 1, 1, 1, 2, 1}, {1, 0, 2, 0, 1, 1, 2, 1}, {1, 0, 2, 0, 0, 1, 1, 1}, {1, 0, 0, 1, 1, 1, 2, 1}, {0, 0, 1, 0, 1, 1, 2, 1}};
    private static final int[] SIZE = {4, 3, 3, 0, 3, 3, 3};
    private static final int[] COLORS = {0xFF3FC8E8, 0xFF3F7DF0, 0xFFFF9A3C, 0xFFFFD23C, 0xFF52C86A, 0xFFB05CE8, 0xFFF0506A};

    private final int[][] cells = new int[H][W];
    private final List<Integer> bag = new ArrayList<>();
    private int[] piece = new int[8];
    private int kind, px, py, next, lines, flashRows;
    private float fall, lock, flash;
    private final float[] shake = {0};

    public BlocksGame() {
        super("gblocks", "Blocks", Icon.LAYERS, 0xFF6A5AF0, 0xFF3A2BB0);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x3A3560, a), Colors.withAlpha(0x15132B, a));
        int[][] p = {{0, 3, 1}, {1, 3, 1}, {2, 3, 6}, {3, 3, 6}, {0, 2, 1}, {2, 2, 6}, {3, 2, 3}, {1, 0, 2}, {1, 1, 2}, {2, 1, 2}};
        for (int[] q : p) {
            cell(c, x + s * (0.16f + q[0] * 0.17f), y + s * (0.17f + q[1] * 0.17f), s * 0.17f, COLORS[q[2]], a);
        }
    }

    private static void cell(DrawContext c, float x, float y, float s, int color, float a) {
        float g = s * 0.045f;
        R2D.roundGradientV(c, x + g, y + g, s - 2 * g, s - 2 * g, s * 0.2f, Colors.fade(Colors.brighten(color, 0.22f), a), Colors.fade(Colors.darken(color, 0.12f), a));
        R2D.round(c, x + s * 0.2f, y + s * 0.15f, s * 0.6f, s * 0.11f, s * 0.05f, Colors.withAlpha(0xFFFFFF, 0.42f * a));
    }

    @Override
    protected int back(boolean bottom) {
        return bottom ? 0xFF100E22 : 0xFF2A2550;
    }

    @Override
    protected String hint() {
        return "Tap turns, swipe moves, swipe up drops";
    }

    @Override
    protected void reset() {
        for (int[] r : cells) {
            java.util.Arrays.fill(r, 0);
        }
        bag.clear();
        lines = 0;
        flash = 0;
        next = draw();
        spawn();
    }

    private int draw() {
        if (bag.isEmpty()) {
            for (int i = 0; i < 7; i++) {
                bag.add(i);
            }
            Collections.shuffle(bag);
        }
        return bag.remove(0);
    }

    private void spawn() {
        kind = next;
        next = draw();
        piece = SHAPES[kind].clone();
        px = 3;
        py = 0;
        fall = lock = 0;
        if (!fits(piece, px, py)) {
            over();
        }
    }

    private boolean fits(int[] p, int x, int y) {
        for (int i = 0; i < 8; i += 2) {
            int cx = x + p[i], cy = y + p[i + 1];
            if (cx < 0 || cx >= W || cy >= H || cy >= 0 && cells[cy][cx] != 0) {
                return false;
            }
        }
        return true;
    }

    private void turn() {
        int n = SIZE[kind];
        if (n == 0) {
            return;
        }
        int[] r = new int[8];
        for (int i = 0; i < 8; i += 2) {
            r[i] = n - 1 - piece[i + 1];
            r[i + 1] = piece[i];
        }
        for (int[] k : new int[][]{{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {-2, 0}, {2, 0}, {-1, -1}, {1, -1}}) {
            if (fits(r, px + k[0], py + k[1])) {
                piece = r;
                px += k[0];
                py += k[1];
                lock = 0;
                beep(1.5f);
                return;
            }
        }
    }

    @Override
    protected void tapped(float x, float y) {
        turn();
    }

    @Override
    protected void action() {
        drop();
    }

    @Override
    public boolean page(int dir) {
        if (state == State.PLAY) {
            turn();
            return true;
        }
        return super.page(dir);
    }

    private void drop() {
        while (fits(piece, px, py + 1)) {
            py++;
            score += 2;
        }
        shake[0] = 1;
        settle();
    }

    @Override
    protected void direction(int d) {
        switch (d) {
            case LEFT, RIGHT -> {
                int nx = px + (d == LEFT ? -1 : 1);
                if (fits(piece, nx, py)) {
                    px = nx;
                    lock = 0;
                }
            }
            case DOWN -> {
                if (fits(piece, px, py + 1)) {
                    py++;
                    score++;
                    fall = 0;
                }
            }
            default -> {
                if (byKey) {
                    turn();
                } else {
                    drop();
                }
            }
        }
    }

    private boolean byKey;

    @Override
    public boolean key(net.minecraft.client.input.KeyInput in) {
        byKey = true;
        boolean r = super.key(in);
        byKey = false;
        return r;
    }

    private void settle() {
        for (int i = 0; i < 8; i += 2) {
            int y = py + piece[i + 1];
            if (y >= 0) {
                cells[y][px + piece[i]] = kind + 1;
            }
        }
        beep(0.8f);
        int full = 0;
        flashRows = 0;
        for (int y = 0; y < H; y++) {
            boolean f = true;
            for (int v : cells[y]) {
                f &= v != 0;
            }
            if (f) {
                full++;
                flashRows |= 1 << y;
                for (int k = y; k > 0; k--) {
                    cells[k] = cells[k - 1];
                }
                cells[0] = new int[W];
            }
        }
        if (full > 0) {
            lines += full;
            score += new int[]{0, 100, 300, 500, 800}[full] * (long) (1 + lines / 10);
            flash = 1;
            beep(1.3f + full * 0.15f);
        }
        spawn();
    }

    @Override
    protected void step(float dt) {
        flash = Math.max(0, flash - dt * 3.5f);
        shake[0] = Math.max(0, shake[0] - dt * 8);
        if (fits(piece, px, py + 1)) {
            fall += dt / Math.max(0.07f, 0.8f - lines / 10 * 0.075f);
            if (fall >= 1) {
                fall = 0;
                py++;
            }
        } else if ((lock += dt) > 0.45f) {
            settle();
        }
    }

    @Override
    protected void board(Ui u, float x, float y, float w, float h) {
        float c = Math.min((w - 110) / W, (h - 6) / H), bx = x + (w - c * W - 78) / 2, by = y + (h - c * H) / 2 + shake[0] * 3;
        u.round(bx - 5, by - 5, c * W + 10, c * H + 10, 12, 0xFF0B0A18);
        for (int i = 1; i < W; i++) {
            R2D.rect(u.ctx, bx + i * c, by, 0.6f, c * H, 0x14FFFFFF);
        }
        for (int i = 1; i < H; i++) {
            R2D.rect(u.ctx, bx, by + i * c, c * W, 0.6f, 0x14FFFFFF);
        }
        for (int r = 0; r < H; r++) {
            for (int k = 0; k < W; k++) {
                if (cells[r][k] != 0) {
                    cell(u.ctx, bx + k * c, by + r * c, c, state == State.OVER ? Colors.lerp(COLORS[cells[r][k] - 1], 0xFF55555F, 0.6f) : COLORS[cells[r][k] - 1], 1);
                }
            }
        }
        if (state != State.OVER) {
            int gy = py;
            while (fits(piece, px, gy + 1)) {
                gy++;
            }
            for (int i = 0; i < 8; i += 2) {
                float cx = bx + (px + piece[i]) * c, cy = by + (gy + piece[i + 1]) * c;
                R2D.outline(u.ctx, cx + 1.5f, cy + 1.5f, c - 3, c - 3, c * 0.2f, 1.4f, Colors.withAlpha(COLORS[kind], 0.65f));
            }
            for (int i = 0; i < 8; i += 2) {
                cell(u.ctx, bx + (px + piece[i]) * c, by + (py + piece[i + 1]) * c, c, COLORS[kind], 1);
            }
        }
        if (flash > 0) {
            for (int r = 0; r < H; r++) {
                if ((flashRows >> r & 1) != 0) {
                    u.round(bx, by + r * c, c * W, c, 4, Colors.withAlpha(0xFFFFFF, 0.85f * flash));
                }
            }
        }
        float sx = bx + c * W + 14;
        u.round(sx, by - 5, 68, 74, 14, 0x1FFFFFFF);
        u.center("Next", sx + 34, by + 9, 12, Ui.M, 0xA6FFFFFF);
        int[] n = SHAPES[next];
        float m = 13, off = next == 0 ? 2 : next == 3 ? 2 : 1.5f;
        for (int i = 0; i < 8; i += 2) {
            cell(u.ctx, sx + 34 + (n[i] - off) * m, by + 26 + n[i + 1] * m, m, COLORS[next], 1);
        }
        u.round(sx, by + 77, 68, 56, 14, 0x1FFFFFFF);
        u.center("Level", sx + 34, by + 91, 12, Ui.M, 0xA6FFFFFF);
        u.center(String.valueOf(1 + lines / 10), sx + 34, by + 113, 20, Ui.B, 0xFFFFFFFF);
        u.round(sx, by + 141, 68, 56, 14, 0x1FFFFFFF);
        u.center("Lines", sx + 34, by + 155, 12, Ui.M, 0xA6FFFFFF);
        u.center(String.valueOf(lines), sx + 34, by + 177, 20, Ui.B, 0xFFFFFFFF);
    }
}
