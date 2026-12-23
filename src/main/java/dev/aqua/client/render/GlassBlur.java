package dev.aqua.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.Camera;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalInt;

/**
 * The blur behind Aqua's glass surfaces and menu backgrounds: a dual-filter (Kawase) chain. The
 * frame is halved again and again (one level per halving) and then grown back with a tent filter.
 * More levels make a wider blur at almost no extra cost, because every extra level works on a
 * picture a quarter of the size. It only runs in frames that show glass.
 *
 * <p>There are two captures. {@link Slot#WORLD} is the plain game view, taken when the GUI starts
 * drawing (used by HUD widgets and toasts). {@link Slot#BACKDROP} is taken where a screen asks for
 * it with {@link Glass#backdrop}: everything the screen drew before that point (its background,
 * the HUD under a menu) ends up behind its glass.
 *
 * <p>Strength is asked for per capture in levels relative to a 1080p window; larger windows get
 * extra levels so a blur looks the same at every resolution. A screen whose backdrop is a still
 * picture can let {@link #cacheBackdrop()} reuse the last blur while the camera does not move.
 */
public final class GlassBlur {
    public enum Slot { WORLD, BACKDROP }

    /** Most halvings kept for one capture. */
    private static final int MAX_LEVELS = 7;
    /** While nothing moves, a cached backdrop is still refreshed this often (nanoseconds). */
    private static final long CACHE_REFRESH_NANOS = 120_000_000L;

    private static final class Target {
        final GpuTexture[] tex = new GpuTexture[MAX_LEVELS];
        final GpuTextureView[] view = new GpuTextureView[MAX_LEVELS];
        final int[] w = new int[MAX_LEVELS];
        final int[] h = new int[MAX_LEVELS];
        int built;
        int srcW;
        int srcH;
        /** Half-size copy without blur, for clear glass. */
        @Nullable GpuTexture clear;
        @Nullable GpuTextureView clearView;
        @Nullable TextureSetup setup;
        int setupTop;
        boolean drawn;
        boolean everDrawn;
        // What the last blur was made from (for caching).
        int lastLevels;
        long lastNanos;
        boolean reused;
        double camX = Double.NaN;
        double camY;
        double camZ;
        float camYaw;
        float camPitch;

        void close() {
            for (int i = 0; i < MAX_LEVELS; i++) {
                if (view[i] != null) {
                    view[i].close();
                }
                if (tex[i] != null) {
                    tex[i].close();
                }
                view[i] = null;
                tex[i] = null;
            }
            if (clearView != null) {
                clearView.close();
            }
            if (clear != null) {
                clear.close();
            }
            clearView = null;
            clear = null;
            built = 0;
            srcW = srcH = 0;
            setup = null;
            everDrawn = false;
            lastLevels = 0;
            camX = Double.NaN;
        }
    }

    private static final Target[] TARGETS = {new Target(), new Target()};
    private static final boolean[] REQUESTED = new boolean[2];
    /** Strength (levels at 1080p) asked for this frame per slot; 0 = use the frost setting. */
    private static final int[] STRENGTH = new int[2];
    private static boolean backdropThisFrame;
    private static boolean replaceVanillaBlur;
    private static boolean cacheBackdrop;
    private static int passes = 3;
    private static boolean broken;
    private static long captures;
    private static long cacheHits;
    private static long frame;

    private static boolean lightMode() {
        dev.aqua.client.module.perf.PerformanceMode pm = dev.aqua.client.Aqua.modules() != null
                ? dev.aqua.client.Aqua.modules().get(dev.aqua.client.module.perf.PerformanceMode.class) : null;
        return pm != null && pm.lightBlur();
    }

    private GlassBlur() {}

    // ------------------------------------------------------------------ while the GUI is built

    /** The capture a glass element created right now should use. */
    public static Slot currentSlot() {
        return backdropThisFrame ? Slot.BACKDROP : Slot.WORLD;
    }

    public static void request(Slot slot) {
        REQUESTED[slot.ordinal()] = true;
    }

    /**
     * Asks for at least this blur strength on a capture this frame, in levels at 1080p
     * (3 = light frost, 5 = strong menu background, 6 = very soft).
     */
    public static void requestStrength(Slot slot, int levels) {
        REQUESTED[slot.ordinal()] = true;
        STRENGTH[slot.ordinal()] = Math.max(STRENGTH[slot.ordinal()], Math.max(1, Math.min(MAX_LEVELS, levels)));
    }

    /** A screen drew its background; glass drawn from now on blurs what is behind it. */
    public static void markBackdrop(boolean replaceVanilla) {
        backdropThisFrame = true;
        replaceVanillaBlur = replaceVanilla;
    }

    /**
     * The screen's backdrop only changes when the camera moves, so its blur may be reused for a few
     * frames (the world under a strong blur shows no detail that would give the reuse away).
     */
    public static void cacheBackdrop() {
        cacheBackdrop = true;
    }

    public static boolean backdropMarked() {
        return backdropThisFrame;
    }

    /** Glass frost setting (1 = light, 5 = heavy); used where no explicit strength was asked for. */
    public static void setPasses(int n) {
        passes = Math.max(1, Math.min(5, n));
    }

    public static boolean broken() {
        return broken;
    }

    /** How many blur captures were made (used by the in-game tests). */
    public static long captures() {
        return captures;
    }

    /** How many times a cached backdrop blur was reused instead of blurring again. */
    public static long cacheHits() {
        return cacheHits;
    }

    // ------------------------------------------------------------------ while the GUI is drawn

    /** Called as the GUI starts drawing: sizes the textures and blurs the plain game view. */
    public static void onGuiRenderStart() {
        if (broken) {
            return;
        }
        try {
            Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
            for (Slot s : Slot.values()) {
                Target t = TARGETS[s.ordinal()];
                t.drawn = false;
                if (REQUESTED[s.ordinal()]) {
                    // Textures exist before the GUI is prepared, so glass elements can point at them.
                    ensure(t, fb, levelsFor(s, fb));
                }
            }
            frame++;
            if (REQUESTED[Slot.WORLD.ordinal()]) {
                // Performance mode reuses last frame's blur every other frame.
                Target wt = TARGETS[Slot.WORLD.ordinal()];
                // At very high frame rates the blur behind HUD glass is renewed 120 times a second, not more.
                boolean recent = wt.everDrawn && wt.lastLevels == levelsFor(Slot.WORLD, fb) && System.nanoTime() - wt.lastNanos < 8_000_000L;
                if (!recent && !(lightMode() && (frame & 1) == 1 && wt.everDrawn)) {
                    blur(wt, fb, levelsFor(Slot.WORLD, fb), false);
                }
            }
        } catch (Throwable e) {
            fail(e);
        }
    }

    /**
     * Called where vanilla would blur the screen behind a menu. Returns true if the vanilla blur
     * should be skipped (the screen asked for glass instead of a fully blurred background).
     */
    public static boolean onBlurLayer() {
        if (!backdropThisFrame) {
            return false;
        }
        if (!broken && REQUESTED[Slot.BACKDROP.ordinal()]) {
            try {
                Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
                blur(TARGETS[Slot.BACKDROP.ordinal()], fb, levelsFor(Slot.BACKDROP, fb), cacheBackdrop);
            } catch (Throwable e) {
                fail(e);
            }
        }
        return replaceVanillaBlur;
    }

    public static void onGuiRenderEnd() {
        REQUESTED[0] = false;
        REQUESTED[1] = false;
        STRENGTH[0] = 0;
        STRENGTH[1] = 0;
        backdropThisFrame = false;
        replaceVanillaBlur = false;
        cacheBackdrop = false;
    }

    /** True when glass elements of this slot can show a blur this frame. */
    public static boolean ready(Slot slot) {
        Target t = TARGETS[slot.ordinal()];
        return !broken && t.setup != null;
    }

    @Nullable
    public static TextureSetup setup(Slot slot) {
        return TARGETS[slot.ordinal()].setup;
    }

    // ------------------------------------------------------------------ the chain

    /** Levels to use for a slot this frame, adjusted for the window height (one extra per doubling above 1080p). */
    private static int levelsFor(Slot slot, Framebuffer fb) {
        int base = STRENGTH[slot.ordinal()];
        if (base <= 0) {
            base = passes + 1;
        }
        if (lightMode()) {
            base = Math.min(base, 4);
        }
        double rel = Math.max(1, fb.textureHeight) / 1080.0;
        int adjust = (int) Math.round(Math.log(rel) / Math.log(2));
        int levels = base + adjust;
        // Never shrink below a few pixels.
        int maxBySize = 1;
        int sw = fb.textureWidth;
        int sh = fb.textureHeight;
        while (maxBySize < MAX_LEVELS && (sw >> (maxBySize + 1)) >= 4 && (sh >> (maxBySize + 1)) >= 4) {
            maxBySize++;
        }
        return Math.max(1, Math.min(levels, maxBySize));
    }

    private static void ensure(Target t, Framebuffer fb, int levels) {
        int sw = fb.textureWidth;
        int sh = fb.textureHeight;
        if (t.srcW != sw || t.srcH != sh) {
            t.close();
            t.srcW = sw;
            t.srcH = sh;
        }
        build(t, sw, sh, levels);
        if (t.setup == null || t.setupTop != top(levels)) {
            t.setupTop = top(levels);
            t.setup = TextureSetup.of(t.view[t.setupTop], sampler(), t.clearView, sampler());
        }
    }

    private static void build(Target t, int sw, int sh, int levels) {
        if (t.built >= levels) {
            return;
        }
        GpuDevice device = RenderSystem.getDevice();
        CommandEncoder enc = device.createCommandEncoder();
        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST;
        for (int i = t.built; i < levels; i++) {
            int w = Math.max(1, sw >> (i + 1));
            int h = Math.max(1, sh >> (i + 1));
            final int level = i;
            t.tex[i] = device.createTexture(() -> "Aqua blur level " + level, usage, TextureFormat.RGBA8, w, h, 1, 1);
            t.view[i] = device.createTextureView(t.tex[i]);
            t.w[i] = w;
            t.h[i] = h;
            // Start dark rather than with undefined memory.
            enc.clearColorTexture(t.tex[i], 0xFF0C0717);
        }
        t.built = levels;
        if (t.clear == null) {
            t.clear = device.createTexture(() -> "Aqua glass clear", usage, TextureFormat.RGBA8, Math.max(1, sw / 2), Math.max(1, sh / 2), 1, 1);
            t.clearView = device.createTextureView(t.clear);
            enc.clearColorTexture(t.clear, 0xFF0C0717);
        }
    }

    /** Where the way back up stops: from three levels on, quarter size is already smoother than the eye can tell. */
    private static int top(int levels) {
        return levels >= 3 ? 1 : 0;
    }

    private static GpuSampler sampler() {
        return RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
    }

    private static void blur(Target t, Framebuffer fb, int levels, boolean mayReuse) {
        if (t.drawn) {
            return;
        }
        ensure(t, fb, levels);
        if (mayReuse && canReuse(t, levels)) {
            t.drawn = true;
            t.reused = true;
            cacheHits++;
            return;
        }
        CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
        pass(enc, AquaPipelines.KAWASE_DOWN, fb.getColorAttachmentView(), t.clearView);
        // The clear half-size copy is the first step of the chain too.
        GpuTextureView src = t.clearView;
        if (levels == 1) {
            pass(enc, AquaPipelines.KAWASE_DOWN, fb.getColorAttachmentView(), t.view[0]);
        }
        for (int i = 1; i < levels; i++) {
            pass(enc, AquaPipelines.KAWASE_DOWN, src, t.view[i]);
            src = t.view[i];
        }
        for (int i = levels - 1; i > top(levels); i--) {
            pass(enc, AquaPipelines.KAWASE_UP, t.view[i], t.view[i - 1]);
        }
        t.drawn = true;
        t.everDrawn = true;
        t.lastLevels = levels;
        t.lastNanos = System.nanoTime();
        t.reused = false;
        rememberCamera(t);
        captures++;
    }

    private static boolean canReuse(Target t, int levels) {
        if (!t.everDrawn || t.lastLevels != levels || Double.isNaN(t.camX)) {
            return false;
        }
        // Every capture serves at least two frames, so the saving also holds where frames are slow.
        if (t.reused && System.nanoTime() - t.lastNanos > CACHE_REFRESH_NANOS) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.gameRenderer == null) {
            return false;
        }
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d p = cam.getCameraPos();
        return p.x == t.camX && p.y == t.camY && p.z == t.camZ && cam.getYaw() == t.camYaw && cam.getPitch() == t.camPitch;
    }

    private static void rememberCamera(Target t) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.gameRenderer == null) {
            t.camX = Double.NaN;
            return;
        }
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d p = cam.getCameraPos();
        t.camX = p.x;
        t.camY = p.y;
        t.camZ = p.z;
        t.camYaw = cam.getYaw();
        t.camPitch = cam.getPitch();
    }

    private static void pass(CommandEncoder enc, RenderPipeline pipeline, GpuTextureView in, GpuTextureView out) {
        try (RenderPass p = enc.createRenderPass(() -> "Aqua blur", out, OptionalInt.empty())) {
            p.setPipeline(pipeline);
            p.bindTexture("InSampler", in, sampler());
            p.draw(0, 3);
        }
    }

    private static void fail(Throwable e) {
        // Textures stay alive: elements already prepared for this frame may still sample them.
        broken = true;
        Problems.report("Glass blur is unavailable on this system; using solid panels", e);
    }
}
