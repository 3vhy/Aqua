package dev.aqua.client.render.world;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.aqua.client.AquaClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Getting along with Iris, through its public API only. While a shader pack is in use it draws the world with its
 * own shaders, and anything it does not know is lost. Aqua's lit models then go through the game's own entity
 * layers, which every pack draws, and Aqua's flat layers are named to Iris once.
 */
public final class ShaderPacks {
    private static final String API = "net.irisshaders.iris.api.v0.IrisApi";
    private static final Identifier WHITE = Identifier.of("aqua", "dynamic/white");
    private static final Object IRIS = iris();
    /** "Is a shader pack in use?", or null without Iris. */
    private static final MethodHandle IN_USE = inUseQuestion();
    private static boolean inWorld;
    private static boolean whiteReady;

    private ShaderPacks() {}

    /** Told by the game renderer when it begins and ends drawing the world and your hand. */
    public static void world(boolean on) {
        inWorld = on;
    }

    /** Whether the world is being drawn, not a menu. */
    public static boolean inWorld() {
        return inWorld;
    }

    /** Whether what is drawn right now goes through a shader pack. Never in menus. */
    public static boolean active() {
        if (!inWorld || IN_USE == null) {
            return false;
        }
        try {
            return (boolean) IN_USE.invokeExact();
        } catch (Throwable t) {
            return false;
        }
    }

    /** A plain white texture, for models that have their colours in the vertices. */
    static Identifier white() {
        if (!whiteReady) {
            whiteReady = true;
            NativeImage img = new NativeImage(2, 2, false);
            for (int i = 0; i < 4; i++) {
                img.setColorArgb(i & 1, i >> 1, 0xFFFFFFFF);
            }
            MinecraftClient.getInstance().getTextureManager().registerTexture(WHITE, new NativeImageBackedTexture(() -> "aqua_white", img));
        }
        return WHITE;
    }

    /** Which of a pack's programs draws these layers: "BASIC" for colours only, "TEXTURED" for pictures. */
    public static void assign(String program, RenderPipeline... pipelines) {
        if (IRIS == null) {
            return;
        }
        try {
            Class<?> kind = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            Object value = kind.getField(program).get(null);
            var method = Class.forName(API).getMethod("assignPipeline", RenderPipeline.class, kind);
            for (RenderPipeline p : pipelines) {
                method.invoke(IRIS, p, value);
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            AquaClient.LOGGER.warn("Iris did not take Aqua's layers for {}; some effects are missing while a shader pack is on", program, e);
        }
    }

    private static Object iris() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return null;
        }
        try {
            return Class.forName(API).getMethod("getInstance").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static MethodHandle inUseQuestion() {
        if (IRIS == null) {
            return null;
        }
        try {
            return MethodHandles.publicLookup().findVirtual(Class.forName(API), "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(IRIS);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
