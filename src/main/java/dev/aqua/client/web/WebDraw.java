package dev.aqua.client.web;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.List;

/** Draws web pages with everything around them: rounded corners, loading, errors and messages. Any unit. */
public final class WebDraw {
    private static final int PAPER = 0xFF14171D;

    private WebDraw() {}

    /** A picture (or a part of it, in 0..1 texture coordinates) with rounded corners. */
    public static void picture(DrawContext ctx, Identifier id, float x, float y, float w, float h, float top, float bottom,
                               float u0, float v0, float u1, float v1, float alpha) {
        if (id == null || w <= 0 || h <= 0) {
            return;
        }
        var tex = MinecraftClient.getInstance().getTextureManager().getTexture(id);
        TextureSetup setup = TextureSetup.of(tex.getGlTextureView(), RenderSystem.getSamplerCache()
                .get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        float unit = (float) Math.sqrt(pose.m00 * pose.m00 + pose.m01 * pose.m01) * Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
        float lim = Math.min(w, h) / 2f;
        ctx.state.addSimpleElement(RoundedTexState.of(RenderPipelines.GUI_TEXTURED, setup, pose, x, y, w, h, Math.min(top, lim), Math.min(bottom, lim),
                1f / Math.max(0.1f, unit), u0, v0, u1, v1, Colors.withAlpha(0xFFFFFFFF, alpha), ctx.scissorStack.peekLast()));
    }

    /**
     * The whole page in the given place, whatever state it is in.
     *
     * @param top,bottom corner radii
     * @param text       text size for messages, in the caller's unit (about 13 px on screen reads well)
     */
    public static void page(DrawContext ctx, WebView v, float x, float y, float w, float h, float top, float bottom, float text, float alpha) {
        Identifier id = v.texture();
        String error = v.error();
        if (id == null || error != null) {
            corners(ctx, x, y, w, h, top, bottom, Colors.withAlpha(PAPER, alpha));
        }
        if (error != null) {
            message(ctx, WebEngine.available() ? Icon.INFO : Icon.GLOBE, WebEngine.available() ? "This page did not open" : "No browser found", error,
                    x + w / 2f, y + h / 2f, w - text * 4, text, alpha);
        } else if (id == null) {
            spinner(ctx, x + w / 2f, y + h / 2f - text, text * 1.3f, alpha);
            R2D.textCentered(ctx, "Opening", x + w / 2f, y + h / 2f + text * 1.6f, text, Weight.MEDIUM, Colors.withAlpha(0xFFA7ADB8, alpha));
        } else {
            picture(ctx, id, x, y, w, h, top, bottom, 0, 0, 1, 1, alpha);
        }
        WebRescue.draw(ctx, v, x, y, w, h, alpha);
        String notice = v.notice();
        if (notice != null) {
            notice(ctx, notice, x + w / 2f, y + h - text * 3.2f, w - text * 3, text, alpha);
        }
    }

    private static void corners(DrawContext ctx, float x, float y, float w, float h, float top, float bottom, int color) {
        R2D.roundCorners(ctx, x, y, w, h / 2f, top, R2D.TOP, color);
        R2D.roundCorners(ctx, x, y + h / 2f, w, h / 2f, bottom, R2D.BOTTOM, color);
    }

    public static void message(DrawContext ctx, Icon icon, String title, String body, float cx, float cy, float maxW, float text, float alpha) {
        List<String> lines = wrap(body, Math.min(maxW, text * 28), text, Weight.REGULAR);
        float lh = text * 1.5f;
        float top = cy - (text * 6.2f + lines.size() * lh) / 2f;
        float s = text * 2.6f;
        R2D.icon(ctx, icon, cx - s / 2f, top, s, Colors.withAlpha(0xFF8B93A1, alpha));
        R2D.textCentered(ctx, title, cx, top + s + text * 1.5f, text * 1.3f, Weight.SEMIBOLD, Colors.withAlpha(0xFFF2F4F8, alpha));
        for (int i = 0; i < lines.size(); i++) {
            R2D.textCentered(ctx, lines.get(i), cx, top + s + text * 3.4f + i * lh, text, Weight.REGULAR, Colors.withAlpha(0xFFA7ADB8, alpha));
        }
    }

    public static void notice(DrawContext ctx, String s, float cx, float cy, float maxW, float text, float alpha) {
        String t = dev.aqua.client.render.font.AquaFont.ellipsize(s, maxW - text * 2, text, Weight.MEDIUM);
        float w = R2D.width(t, text, Weight.MEDIUM) + text * 2.2f, h = text * 2.5f;
        R2D.shadow(ctx, cx - w / 2f, cy - h / 2f + 1, w, h, h / 2f, text, Colors.withAlpha(0xFF000000, 0.4f * alpha));
        R2D.round(ctx, cx - w / 2f, cy - h / 2f, w, h, h / 2f, Colors.withAlpha(0xFF262A33, 0.96f * alpha));
        R2D.outline(ctx, cx - w / 2f, cy - h / 2f, w, h, h / 2f, text * 0.07f, Colors.withAlpha(0xFFFFFFFF, 0.14f * alpha));
        R2D.textCentered(ctx, t, cx, cy, text, Weight.MEDIUM, Colors.withAlpha(0xFFF2F4F8, alpha));
    }

    /** Twelve fading spokes. */
    public static void spinner(DrawContext ctx, float cx, float cy, float r, float alpha) {
        int now = (int) (System.nanoTime() / 80_000_000L % 12);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12 - Math.PI / 2;
            float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
            float f = 1f - Math.floorMod(now - i, 12) / 12f;
            R2D.line(ctx, cx + dx * r * 0.5f, cy + dy * r * 0.5f, cx + dx * r, cy + dy * r, r * 0.17f, Colors.withAlpha(0xFFFFFFFF, alpha * (0.15f + 0.75f * f * f)));
        }
    }

    /** Thin progress line under a toolbar while {@code v} loads; {@code state} keeps the motion. */
    public static void progress(DrawContext ctx, Anim state, WebView v, float x, float y, float w, float h, float alpha) {
        float p = state.target(v != null && v.loading() ? 0.85f : 0f).get();
        if (p > 0.01f) {
            R2D.roundGradientH(ctx, x, y, w * p, h, h / 2f, Colors.withAlpha(Tokens.accent(), 0.4f * alpha), Colors.withAlpha(Tokens.accent(), alpha));
        }
    }

    public static List<String> wrap(String s, float maxW, float size, Weight wt) {
        List<String> out = new ArrayList<>();
        for (String para : s.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String next = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && R2D.width(next, size, wt) > maxW) {
                    out.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(next);
                }
            }
            out.add(dev.aqua.client.render.font.AquaFont.ellipsize(line.toString(), maxW, size, wt));
            if (out.size() > 10) {
                break;
            }
        }
        return out;
    }
}
