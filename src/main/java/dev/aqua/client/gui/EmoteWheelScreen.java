package dev.aqua.client.gui;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Emotes;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.theme.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Radial emote picker. Click a segment, press 1-6, or Escape to close. */
public final class EmoteWheelScreen extends Screen {
    private static final float R = 90;
    /** The keys that pick an emote: the number row, left to right. */
    private static final String[] KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "="};

    private final Anim open = new Anim(0f, 160f);

    public EmoteWheelScreen() {
        super(Text.literal("Emotes"));
        open.target(1f);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, Colors.withAlpha(0x000000, Math.round(55 * open.get())));
        Glass.backdrop(ctx, false);
    }

    private int hovered(double mx, double my) {
        float cx = width / 2f, cy = height / 2f;
        double dx = mx - cx, dy = my - cy;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < 24 || d > R + 18) {
            return -1;
        }
        int n = Emotes.Emote.values().length;
        double a = (Math.atan2(dy, dx) + Math.PI / 2 + Math.PI * 2 + Math.PI / n) % (Math.PI * 2);
        return (int) (a / (Math.PI * 2) * n);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Theme t = Aqua.theme();
        float a = Anim.easeOutCubic(open.get());
        float cx = width / 2f, cy = height / 2f;
        float r = R * (0.92f + 0.08f * a);
        Glass.window(ctx, cx - r, cy - r, r * 2, r * 2, r, a);
        Glass.chip(ctx, cx - 17, cy - 17, 34, 34, 17, a, 0f);
        Emotes.Emote[] all = Emotes.Emote.values();
        int hov = hovered(mouseX, mouseY);
        for (int i = 0; i < all.length; i++) {
            double ang = -Math.PI / 2 + i * Math.PI * 2 / all.length;
            float ex = cx + (float) Math.cos(ang) * r * 0.76f;
            float ey = cy + (float) Math.sin(ang) * r * 0.76f;
            boolean h = i == hov;
            if (h) {
                R2D.shadow(ctx, ex - 16, ey - 16, 32, 32, 16, 8, Colors.fade(Colors.withAlpha(t.accent(), 0.3f), a));
                R2D.circle(ctx, ex, ey, 16, Colors.fade(Colors.withAlpha(t.accent(), 0.25f), a));
                R2D.ring(ctx, ex, ey, 16, 0.6f, Colors.fade(Colors.withAlpha(t.accent(), 0.6f), a));
            }
            R2D.textCentered(ctx, all[i].label, ex, ey - 2, 6f, AquaFont.Weight.SEMIBOLD, Colors.fade(h ? t.accent() : t.text(), a));
            R2D.textCentered(ctx, KEYS[i], ex, ey + 6, 4.6f, AquaFont.Weight.MEDIUM, Colors.fade(t.muted(), a));
        }
        R2D.icon(ctx, Icon.SMILE, cx - 6, cy - 6, 12, Colors.fade(t.accent(), a));
        R2D.textCentered(ctx, "Only you can see Aqua emotes", cx, cy + r + 10, 5f, AquaFont.Weight.MEDIUM, Colors.fade(t.muted(), a));
    }

    private void choose(int i) {
        if (i >= 0 && i < Emotes.Emote.values().length) {
            Emotes.play(Emotes.Emote.values()[i]);
            UiSounds.click(1.2f);
        }
        close();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int h = hovered(click.x(), click.y());
        if (h >= 0) {
            choose(h);
        } else {
            close();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int k = input.key();
        int pick = k >= GLFW.GLFW_KEY_1 && k <= GLFW.GLFW_KEY_9 ? k - GLFW.GLFW_KEY_1
                : k == GLFW.GLFW_KEY_0 ? 9 : k == GLFW.GLFW_KEY_MINUS ? 10 : k == GLFW.GLFW_KEY_EQUAL ? 11 : -1;
        if (pick >= 0 && pick < Emotes.Emote.values().length) {
            choose(pick);
            return true;
        }
        if (Aqua.keybinds().emoteWheel.matchesKey(input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
