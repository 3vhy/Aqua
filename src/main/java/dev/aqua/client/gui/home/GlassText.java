package dev.aqua.client.gui.home;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.aqua.client.render.AquaPipelines;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.GlassBlur;
import dev.aqua.client.render.TexQuadState;
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * One large line of text made of liquid glass (the title screen's wordmark or clock). The letters'
 * shape and thickness are worked out off the render thread whenever the words or the size change;
 * drawing is a single quad. Without glass it is drawn as plain light letters.
 */
public final class GlassText {
    /** Letter shape (red), hill (green) in a texture, with the size of the ink in pixels. */
    private record Mask(NativeImage image, float w, float h) {}

    @Nullable private static volatile Font font;

    @Nullable private NativeImageBackedTexture texture;
    private float inkW = 1, inkH = 1;
    private String shown = "";
    private String wanted = "";
    @Nullable private CompletableFuture<Mask> pending;

    /** Draws {@code text} centred on (cx, cy); {@code size} is the font size. Returns the ink height drawn. */
    public float draw(DrawContext ctx, String text, float cx, float cy, float size, float alpha) {
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        float ps = (float) Math.sqrt(pose.m00 * pose.m00 + pose.m01 * pose.m01);
        int scale = Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
        int px = Math.max(16, Math.min(420, Math.round(size * ps * scale)));
        String key = text + "|" + px;
        if (!key.equals(wanted) && pending == null) {
            wanted = key;
            pending = CompletableFuture.supplyAsync(() -> build(text, px), Util.getMainWorkerExecutor());
        }
        if (pending != null && pending.isDone()) {
            try {
                Mask m = pending.join();
                if (texture != null) {
                    texture.close();
                }
                texture = new NativeImageBackedTexture(() -> "aqua_glass_text", m.image());
                inkW = m.w();
                inkH = m.h();
                shown = wanted;
            } catch (RuntimeException e) {
                Problems.report("The title letters could not be made", e);
            }
            pending = null;
        }
        if (texture == null || alpha <= 0.003f) {
            return size * 0.73f;
        }
        int at = shown.lastIndexOf('|');
        float per = size / Float.parseFloat(shown.substring(at + 1));
        float w = inkW * per, h = inkH * per;
        // A quiet shadow lifts the letters off a bright picture.
        boolean glass = Glass.on() && GuiSurface.current() == null;
        GlassBlur.Slot slot = GlassBlur.currentSlot();
        if (glass) {
            GlassBlur.request(slot);
        }
        GpuSampler s = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
        float x0 = cx - w / 2f, y0 = cy - h / 2f;
        ctx.state.addSimpleElement(new State(pose, x0, y0, x0 + w, y0 + h, Colors.withAlpha(0xFFFFFF, alpha), glass ? slot : null,
                texture.getGlTextureView(), s, ctx.scissorStack.peekLast(),
                TexQuadState.of(RenderPipelines.GUI_TEXTURED, TextureSetup.empty(), pose, x0, y0, x0 + w, y0 + h, 0, 0, 1, 1, 0, ctx.scissorStack.peekLast()).bounds()));
        return size * 0.73f;
    }

    public void close() {
        if (texture != null) {
            texture.close();
            texture = null;
        }
        shown = "";
        wanted = "";
    }

    private record State(Matrix3x2f pose, float x0, float y0, float x1, float y1, int color, @Nullable GlassBlur.Slot slot,
                         GpuTextureView mask, GpuSampler sampler, @Nullable ScreenRect scissorArea, @Nullable ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        private boolean glass() {
            return slot != null && GlassBlur.ready(slot) && GlassBlur.setup(slot) != null;
        }

        @Override
        public void setupVertices(VertexConsumer v) {
            v.vertex(pose, x0, y0).texture(0, 0).color(color);
            v.vertex(pose, x0, y1).texture(0, 1).color(color);
            v.vertex(pose, x1, y1).texture(1, 1).color(color);
            v.vertex(pose, x1, y0).texture(1, 0).color(color);
        }

        @Override
        public RenderPipeline pipeline() {
            return glass() ? AquaPipelines.GLASS_TEXT : AquaPipelines.TEXT_MASK;
        }

        @Override
        public TextureSetup textureSetup() {
            if (glass()) {
                TextureSetup b = GlassBlur.setup(slot);
                return new TextureSetup(b.texure0(), b.texure1(), mask, b.sampler0(), b.sampler1(), sampler);
            }
            return TextureSetup.of(mask, sampler);
        }
    }

    // ------------------------------------------------------------------ the letters

    private static Font font() {
        Font f = font;
        if (f == null) {
            try (InputStream in = GlassText.class.getResourceAsStream("/assets/aqua/fonts/Inter-SemiBold.ttf")) {
                f = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Exception e) {
                f = new Font(Font.SANS_SERIF, Font.BOLD, 12);
            }
            font = f;
        }
        return f;
    }

    private static Mask build(String text, int px) {
        Font f = font().deriveFont(Map.of(TextAttribute.SIZE, (float) px, TextAttribute.TRACKING, -0.035f,
                TextAttribute.KERNING, TextAttribute.KERNING_ON));
        FontRenderContext frc = new FontRenderContext(new AffineTransform(), true, true);
        TextLayout layout = new TextLayout(text, f, frc);
        Rectangle2D ink = layout.getBounds();
        // The box is centred on the capital letters, so words with and without tails sit alike.
        int pad = 4;
        int up = (int) Math.ceil(Math.max(-ink.getMinY(), px * 0.75)) + pad, down = (int) Math.ceil(Math.max(0, ink.getMaxY())) + pad;
        float cap = px * 0.727f;
        int half = (int) Math.ceil(Math.max(up - cap / 2f, down + cap / 2f));
        int w = (int) Math.ceil(ink.getWidth()) + pad * 2, h = half * 2;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        g.fill(layout.getOutline(AffineTransform.getTranslateInstance(pad - ink.getMinX(), half + cap / 2f)));
        g.dispose();
        float[] shape = new float[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                shape[y * w + x] = img.getRaster().getSample(x, y, 0) / 255f;
            }
        }
        float[] dist = distance(shape, w, h);
        float bevel = Math.max(2f, px * 0.055f);
        float[] hill = new float[w * h];
        for (int i = 0; i < hill.length; i++) {
            float d = 1f - Math.min(1f, dist[i] / bevel);
            hill[i] = (float) Math.sqrt(Math.max(0f, 1f - d * d));
        }
        int r = Math.max(1, Math.round(px * 0.007f));
        hill = blur(blur(hill, w, h, r, true), w, h, r, false);
        NativeImage out = new NativeImage(NativeImage.Format.RGBA, w, h, true);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int s = Math.round(shape[y * w + x] * 255), k = Math.round(hill[y * w + x] * 255);
                out.setColorArgb(x, y, 0xFF000000 | s << 16 | k << 8);
            }
        }
        return new Mask(out, w, h);
    }

    /** Distance to the edge inside the letters: two sweeps carrying the nearest outside pixel. */
    private static float[] distance(float[] shape, int w, int h) {
        int[] nx = new int[w * h], ny = new int[w * h];
        for (int i = 0; i < nx.length; i++) {
            nx[i] = shape[i] < 0.5f ? i % w : -10000;
            ny[i] = shape[i] < 0.5f ? i / w : -10000;
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                take(nx, ny, w, h, x, y, -1, 0);
                take(nx, ny, w, h, x, y, 0, -1);
                take(nx, ny, w, h, x, y, -1, -1);
                take(nx, ny, w, h, x, y, 1, -1);
            }
            for (int x = w - 1; x >= 0; x--) {
                take(nx, ny, w, h, x, y, 1, 0);
            }
        }
        for (int y = h - 1; y >= 0; y--) {
            for (int x = w - 1; x >= 0; x--) {
                take(nx, ny, w, h, x, y, 1, 0);
                take(nx, ny, w, h, x, y, 0, 1);
                take(nx, ny, w, h, x, y, 1, 1);
                take(nx, ny, w, h, x, y, -1, 1);
            }
            for (int x = 0; x < w; x++) {
                take(nx, ny, w, h, x, y, -1, 0);
            }
        }
        float[] d = new float[w * h];
        for (int i = 0; i < d.length; i++) {
            d[i] = (float) Math.hypot(nx[i] - i % w, ny[i] - i / w);
        }
        return d;
    }

    private static void take(int[] nx, int[] ny, int w, int h, int x, int y, int dx, int dy) {
        int ox = x + dx, oy = y + dy;
        if (ox < 0 || oy < 0 || ox >= w || oy >= h) {
            return;
        }
        int i = y * w + x, o = oy * w + ox;
        long a = sq(nx[i] - x) + sq(ny[i] - y), b = sq(nx[o] - x) + sq(ny[o] - y);
        if (b < a) {
            nx[i] = nx[o];
            ny[i] = ny[o];
        }
    }

    private static long sq(long v) {
        return v * v;
    }

    private static float[] blur(float[] in, int w, int h, int r, boolean across) {
        float[] out = new float[in.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float sum = 0;
                for (int k = -r; k <= r; k++) {
                    int xx = across ? Math.max(0, Math.min(w - 1, x + k)) : x, yy = across ? y : Math.max(0, Math.min(h - 1, y + k));
                    sum += in[yy * w + xx];
                }
                out[y * w + x] = sum / (2 * r + 1);
            }
        }
        return out;
    }
}
