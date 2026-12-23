package dev.aqua.client.phone.ui;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;

import java.util.ArrayList;
import java.util.List;

/** Draws and edits a longer text that wraps, inside a scrolling area. */
public final class TextArea {
    private static final float SIZE = 17, LINE = 25;
    private final List<int[]> rows = new ArrayList<>();
    private String text = "";
    private float width;
    private int caretWas = -1;

    /** Breaks the text into rows of [from, to). */
    private void layout(String s, float w) {
        if (s.equals(text) && w == width && !rows.isEmpty()) {
            return;
        }
        text = s;
        width = w;
        rows.clear();
        int from = 0;
        while (from <= s.length()) {
            int end = s.indexOf('\n', from);
            if (end < 0) {
                end = s.length();
            }
            int a = from;
            while (true) {
                int b = fitting(s, a, end, w);
                rows.add(new int[]{a, b});
                if (b >= end) {
                    break;
                }
                a = b;
            }
            from = end + 1;
        }
    }

    private static int fitting(String s, int a, int end, float w) {
        if (Ui.width(s.substring(a, end), SIZE, Ui.R) <= w) {
            return end;
        }
        int lo = a + 1, hi = end;
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (Ui.width(s.substring(a, mid), SIZE, Ui.R) <= w) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        int space = s.lastIndexOf(' ', lo - 1);
        return space > a ? space + 1 : lo;
    }

    private int row(int at) {
        for (int i = rows.size() - 1; i >= 0; i--) {
            if (at >= rows.get(i)[0]) {
                return i;
            }
        }
        return 0;
    }

    public void draw(Ui u, String id, Field f, float x, float y, float w, float h, String hint) {
        String s = f.get();
        layout(s, w - 8);
        boolean on = u.focused() == f;
        Scroll sc = u.beginScroll(id, x, y, w, h);
        float total = Math.max(h, rows.size() * LINE + 60);
        u.draggable("field" + id, 0, 0, w, total, (px, py, ph) -> {
            if (ph == Ui.Drag.UP) {
                return;
            }
            if (u.focused() != f) {
                u.focus(f);
            }
            int r = Math.max(0, Math.min(rows.size() - 1, (int) (py / LINE)));
            int a = rows.get(r)[0], b = rows.get(r)[1], i = a;
            while (i < b && Ui.width(f.get().substring(a, i + 1), SIZE, Ui.R) - 4 < px) {
                i++;
            }
            f.place(i, ph == Ui.Drag.MOVE);
        });
        if (s.isEmpty()) {
            u.text(hint, 2, LINE / 2, SIZE, Ui.R, u.text3);
        }
        int from = f.from(), to = f.to();
        for (int r = 0; r < rows.size(); r++) {
            float ry = r * LINE;
            if (ry - sc.offset() < -LINE || ry - sc.offset() > h) {
                continue;
            }
            int a = rows.get(r)[0], b = rows.get(r)[1];
            if (on && from != to && from < b && to > a) {
                float x0 = Ui.width(s.substring(a, Math.max(a, from)), SIZE, Ui.R), x1 = Ui.width(s.substring(a, Math.min(b, to)), SIZE, Ui.R);
                R2D.round(u.ctx, 2 + x0, ry + 1, Math.max(4, x1 - x0), LINE - 2, 3, Colors.withAlpha(u.accent, 0.32f));
            }
            u.text(s.substring(a, b), 2, ry + LINE / 2, SIZE, Ui.R, u.text);
        }
        if (on) {
            int r = row(f.caret);
            float cx = Ui.width(s.substring(rows.get(r)[0], Math.min(f.caret, s.length())), SIZE, Ui.R);
            if ((System.currentTimeMillis() - f.blink) % 1060 < 560) {
                R2D.round(u.ctx, 2 + cx, r * LINE + 2, 2, LINE - 4, 1, u.accent);
            }
            if (f.caret != caretWas) {
                caretWas = f.caret;
                float top = r * LINE;
                if (top < sc.offset()) {
                    sc.to(top);
                } else if (top + LINE * 1.5f > sc.offset() + h) {
                    sc.to(top + LINE * 1.5f - h);
                }
            }
        }
        u.endScroll(sc, total);
    }
}
