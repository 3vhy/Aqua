package dev.aqua.client.phone.games;

import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Slide equal tiles together until one says 2048 (and further). */
public final class Tiles2048 extends GameApp {
    private static final int N = 4;
    private static final int[] COLORS = {0xFFE9F3F8, 0xFFCBE6F2, 0xFF8FD0EC, 0xFF52B4E6, 0xFF2B8FDB, 0xFF2A66C8, 0xFFFFC457, 0xFFFFA63D, 0xFFFF8130, 0xFFF9583D, 0xFFE8336B, 0xFFA93BD6, 0xFF5B2FC9};

    private static final class Tile {
        int v, r, c, fr, fc;
        boolean merged, born;
        boolean gone;

        Tile(int v, int r, int c) {
            this.v = v;
            this.r = fr = r;
            this.c = fc = c;
            born = true;
        }
    }

    private final Tile[][] grid = new Tile[N][N];
    private final List<Tile> leaving = new ArrayList<>();
    private final Random random = new Random();
    private float t = 1;
    private boolean won;

    public Tiles2048() {
        super("g2048", "2048", Icon.GRID, 0xFFFFC457, 0xFFFF8130);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x2C79C9, a), Colors.withAlpha(0x174A8C, a));
        int[] col = {COLORS[2], COLORS[6], COLORS[8], COLORS[1]};
        for (int i = 0; i < 4; i++) {
            R2D.round(c, x + s * (0.17f + (i & 1) * 0.35f), y + s * (0.17f + (i >> 1) * 0.35f), s * 0.31f, s * 0.31f, s * 0.07f, Colors.withAlpha(col[i], a));
        }
    }

    @Override
    protected int back(boolean bottom) {
        return bottom ? 0xFFD3E7F2 : 0xFFF2F9FC;
    }

    @Override
    protected String hint() {
        return "Swipe or use the arrow keys";
    }

    @Override
    protected boolean pausable() {
        return false;
    }

    @Override
    protected void reset() {
        for (Tile[] r : grid) {
            java.util.Arrays.fill(r, null);
        }
        leaving.clear();
        won = false;
        t = 0;
        add();
        add();
    }

    private void add() {
        int free = 0;
        for (Tile[] r : grid) {
            for (Tile q : r) {
                free += q == null ? 1 : 0;
            }
        }
        int at = free == 0 ? -1 : random.nextInt(free);
        for (int r = 0; r < N && at >= 0; r++) {
            for (int c = 0; c < N; c++) {
                if (grid[r][c] == null && at-- == 0) {
                    grid[r][c] = new Tile(random.nextInt(10) == 0 ? 2 : 1, r, c);
                    return;
                }
            }
        }
    }

    @Override
    protected void direction(int d) {
        leaving.clear();
        for (Tile[] r : grid) {
            for (Tile q : r) {
                if (q != null) {
                    q.fr = q.r;
                    q.fc = q.c;
                    q.merged = q.born = false;
                }
            }
        }
        boolean any = false;
        for (int line = 0; line < N; line++) {
            int put = 0;
            Tile last = null;
            for (int k = 0; k < N; k++) {
                int r = d == LEFT || d == RIGHT ? line : d == UP ? k : N - 1 - k, c = d == UP || d == DOWN ? line : d == LEFT ? k : N - 1 - k;
                Tile q = grid[r][c];
                if (q == null) {
                    continue;
                }
                grid[r][c] = null;
                if (last != null && last.v == q.v && !last.merged) {
                    last.v++;
                    last.merged = true;
                    q.r = last.r;
                    q.c = last.c;
                    leaving.add(q);
                    score += 1L << last.v;
                    any = true;
                    beep(1f + last.v * 0.07f);
                    if (last.v == 11 && !won) {
                        won = true;
                        ui.toast("2048! Keep going for more");
                    }
                    continue;
                }
                int p = put++;
                int nr = d == LEFT || d == RIGHT ? line : d == UP ? p : N - 1 - p, nc = d == UP || d == DOWN ? line : d == LEFT ? p : N - 1 - p;
                any |= nr != r || nc != c;
                q.r = nr;
                q.c = nc;
                grid[nr][nc] = q;
                last = q;
            }
        }
        if (any) {
            add();
            t = 0;
            if (stuck()) {
                over();
            }
        }
    }

    private boolean stuck() {
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                if (grid[r][c] == null || c > 0 && grid[r][c - 1] != null && grid[r][c - 1].v == grid[r][c].v || r > 0 && grid[r - 1][c] != null && grid[r - 1][c].v == grid[r][c].v) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    protected void step(float dt) {}

    @Override
    protected void board(Ui u, float x, float y, float w, float h) {
        t = Math.min(1, t + u.dt * 7.5f);
        float s = Math.min(Math.min(w - 28, 470), h - 16), bx = x + (w - s) / 2, by = y + Math.max(8, (h - s) * 0.36f), gap = s * 0.026f, cell = (s - gap * (N + 1)) / N;
        R2D.shadow(u.ctx, bx, by + 6, s, s, 20, 26, 0x30214A66);
        u.round(bx, by, s, s, 20, 0xFFA9CADB);
        for (int i = 0; i < N * N; i++) {
            u.round(bx + gap + (i % N) * (cell + gap), by + gap + (i / N) * (cell + gap), cell, cell, cell * 0.17f, 0xFFBEDAE8);
        }
        float e = 1 - (1 - t) * (1 - t) * (1 - t);
        for (Tile q : leaving) {
            if (t < 1) {
                tile(u, q, bx, by, gap, cell, e, 1);
            }
        }
        for (Tile[] r : grid) {
            for (Tile q : r) {
                if (q != null) {
                    float k = q.born ? Math.max(0, t * 1.6f - 0.6f) : q.merged ? 1 + 0.16f * (float) Math.sin(Math.PI * Math.max(0, Math.min(1, t * 1.4f - 0.4f))) : 1;
                    tile(u, q, bx, by, gap, cell, e, k);
                }
            }
        }
        if (by + s + 40 < y + h) {
            u.center("Join equal tiles", x + w / 2, by + s + 28, 14.5f, Ui.M, 0x9922485E);
        }
    }

    private void tile(Ui u, Tile q, float bx, float by, float gap, float cell, float e, float k) {
        if (k < 0.05f) {
            return;
        }
        float c = q.fc + (q.c - q.fc) * e, r = q.fr + (q.r - q.fr) * e, d = cell * k;
        float x = bx + gap + c * (cell + gap) + (cell - d) / 2, y = by + gap + r * (cell + gap) + (cell - d) / 2;
        int v = q.v, shown = leaving.contains(q) ? q.v : q.merged && t < 0.5f ? q.v - 1 : q.v;
        int col = COLORS[Math.min(COLORS.length, shown) - 1];
        R2D.roundGradientV(u.ctx, x, y, d, d, d * 0.17f, Colors.brighten(col, 0.14f), Colors.darken(col, 0.05f));
        R2D.outlineGradientV(u.ctx, x, y, d, d, d * 0.17f, 1.2f, R2D.ALL, 0x80FFFFFF, 0x10FFFFFF);
        String s = String.valueOf(1L << shown);
        if (k > 0.6f) {
            u.center(s, x + d / 2, y + d / 2, s.length() < 3 ? 34 : s.length() == 3 ? 30 : 23, Ui.B, shown < 3 ? 0xFF2A5068 : 0xFFFFFFFF);
        }
    }

    @Override
    protected String result() {
        return won ? "Well played" : "No moves left";
    }
}
