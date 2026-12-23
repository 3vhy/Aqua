package dev.aqua.client.phone.os;

import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.surface.GuiSurface;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Cards of the apps used last: tap to open, push up to close. */
final class SwitcherView {
    private final PhoneOs os;
    private float pos, from, velocity;
    private float startX, startY, push;
    @Nullable private String pushed;
    private int axis;

    SwitcherView(PhoneOs os) {
        this.os = os;
    }

    void draw(Ui ui, float p) {
        float w = ui.w, h = ui.h;
        os.glass(ui.ctx, 0, 0, w, h, 0, 0, 0, p, 0x000000, 0.35f);
        ui.block("switcher", 0, 0, w, h, () -> os.showPanel(PhoneOs.Panel.NONE));
        List<String> apps = List.copyOf(os.recents);
        if (apps.isEmpty()) {
            ui.center("No apps open", w / 2, h / 2, 18, Ui.S, Colors.withAlpha(0xFFFFFF, p));
            return;
        }
        float k = 0.66f, cw = w * k, ch = h * k, step = cw + 20, top = (h - ch) / 2 + 6;
        if (axis != 1) {
            // Settle on a card.
            float t = Math.max(0, Math.min(apps.size() - 1, Math.round(pos + velocity * 0.12f)));
            pos += (t - pos) * (1 - (float) Math.exp(-ui.dt * 12));
            velocity *= (float) Math.exp(-ui.dt * 10);
        }
        ui.draggable("swdrag", 0, 0, w, h, (x, y, ph) -> move(apps, x, y, ph, w, step, cw, top, ch));
        float corner = PhoneState.cornerPoints() * k;
        for (int i = apps.size() - 1; i >= 0; i--) {
            String id = apps.get(i);
            PhoneApp a = PhoneApps.byId(id);
            float x = w / 2 - cw / 2 - (i - pos) * step;
            if (a == null || x > w + 10 || x + cw < -10) {
                continue;
            }
            float up = id.equals(pushed) ? push : 0, y = top - up + (1 - p) * 60;
            float al = p * Math.max(0, 1 - up / (h * 0.6f));
            R2D.shadow(ui.ctx, x, y + 8, cw, ch, corner, 30, Colors.withAlpha(0, 0.45f * al));
            GuiSurface s = os.snapshot(id);
            if (s != null) {
                float part = Math.min(1, ch / cw / ((float) s.height() / s.width()));
                RoundTex.region(ui.ctx, s.texture(), true, x, y, cw, ch, corner, 0, 1, 1, 1 - part, al, 0xFFFFFF);
            } else {
                R2D.round(ui.ctx, x, y, cw, ch, corner, Colors.withAlpha(os.dark() ? 0x1C1C1F : 0xF2F2F7, al));
                a.drawIcon(ui.ctx, x + cw / 2 - 36, y + ch / 2 - 36, 72, al);
            }
            a.drawIcon(ui.ctx, x + 6, y - 40, 28, al);
            ui.textFit(a.name(), x + 42, y - 26, cw - 50, 15, Ui.S, Colors.withAlpha(0xFFFFFF, al));
        }
        ui.center("Push a card up to close it", w / 2, h - 34, 13, Ui.M, Colors.withAlpha(0xFFFFFF, 0.6f * p));
    }

    private void move(List<String> apps, float x, float y, int ph, float w, float step, float cw, float top, float ch) {
        switch (ph) {
            case Ui.Drag.DOWN -> {
                startX = x;
                startY = y;
                from = pos;
                axis = 0;
                push = 0;
                int i = Math.round(pos + (w / 2 - x) / step);
                pushed = i >= 0 && i < apps.size() && y > top - 44 && y < top + ch && Math.abs(x - (w / 2 - (i - pos) * step)) < cw / 2 ? apps.get(i) : null;
            }
            case Ui.Drag.MOVE -> {
                float dx = x - startX, dy = startY - y;
                if (axis == 0 && Math.max(Math.abs(dx), Math.abs(dy)) > 8) {
                    axis = Math.abs(dx) >= Math.abs(dy) ? 1 : 2;
                }
                if (axis == 1) {
                    float np = Math.max(-0.3f, Math.min(apps.size() - 0.7f, from + dx / step));
                    velocity = velocity * 0.6f + (np - pos) / 0.016f * 0.4f * 0.016f * 60;
                    pos = np;
                } else if (axis == 2) {
                    push = Math.max(0, dy);
                }
            }
            default -> {
                if (axis == 0) {
                    if (pushed != null) {
                        os.open(pushed);
                        os.showPanel(PhoneOs.Panel.NONE);
                    } else {
                        os.showPanel(PhoneOs.Panel.NONE);
                    }
                } else if (axis == 2 && push > ch * 0.22f && pushed != null) {
                    os.close(pushed);
                    if (os.recents.isEmpty()) {
                        os.showPanel(PhoneOs.Panel.NONE);
                    }
                }
                axis = 0;
                push = 0;
                pushed = null;
            }
        }
    }
}
