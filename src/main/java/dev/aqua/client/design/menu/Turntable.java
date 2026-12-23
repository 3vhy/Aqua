package dev.aqua.client.design.menu;

import dev.aqua.client.cosmetic.Look;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.Anim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Your player on a plate: turns slowly by itself, or by dragging, and keeps some of a flick's speed. */
final class Turntable {
    private final float front;
    private float yaw;
    private float speed;
    private boolean held;
    private float lastX;

    Turntable(float front) {
        this.front = front;
        this.yaw = front;
    }

    /** Turns to face a side at once ({@code 0} = towards you). */
    void face(float degrees) {
        yaw = degrees;
        speed = 0;
    }

    void draw(Gui g, Look look, float x, float y, float w, float h, String hint, float a) {
        DrawContext ctx = g.ctx;
        Looks.studio(ctx, x, y, w, h, 18, Tokens.accent(), a);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            Paint.icon(ctx, Icon.PERSON, x + w / 2f - 22, y + h / 2f - 38, 44, Colors.withAlpha(Tokens.textMuted(), a));
            Type.ROW.drawCentered(ctx, Type.ROW.fit("Join a world to see yourself here", w - 20), x + w / 2f, y + h / 2f + 24,
                    Colors.withAlpha(Tokens.textSecondary(), a));
            return;
        }
        boolean over = g.hover(x, y, w, h);
        float dt = Math.min(0.1f, Anim.delta());
        if (over && g.doubled && g.clicked) {
            yaw = front;
            speed = 0;
        }
        if (g.clicked && over) {
            g.clicked = false;
            held = true;
            lastX = g.mx;
        }
        if (held && !g.down) {
            held = false;
        }
        if (held) {
            float d = -(g.mx - lastX) * 0.8f;
            yaw += d;
            speed = dt > 0 ? speed * 0.6f + d / dt * 0.4f : 0;
            lastX = g.mx;
        } else {
            float idle = Motion.reduced() || over ? 0f : 14f;
            speed += (idle - speed) * Math.min(1f, dt * 2.2f);
            yaw += speed * dt;
        }
        float size = Math.min(h * 0.40f, w * 0.52f);
        float foot = y + h / 2f + size * 1.02f;
        Looks.plate(ctx, x + w / 2f, Math.min(y + h - 24, foot), size * 0.72f, Tokens.accent(), a);
        Stage.player(ctx, look, x, y, w, h - 8, size, yaw, 0f);
        if (!hint.isEmpty()) {
            Type.HINT.drawCentered(ctx, Type.HINT.fit(hint, w - 20), x + w / 2f, y + h - 12, Colors.withAlpha(Tokens.textMuted(), a));
        }
    }
}
