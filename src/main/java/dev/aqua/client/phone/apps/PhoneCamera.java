package dev.aqua.client.phone.apps;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aqua.client.render.Anim;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** The phone camera's picture: a copy of the world as it was drawn, without hand, HUD or phone. */
public final class PhoneCamera {
    public static final Identifier TEXTURE = Identifier.of("aqua", "dynamic/phone/camera");

    private static final class View extends AbstractTexture {
        void show(SimpleFramebuffer fb) {
            glTexture = fb.getColorAttachment();
            glTextureView = fb.getColorAttachmentView();
            sampler = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
        }

        @Override
        public void close() {
            // The framebuffer owns the texture.
        }
    }

    private static final View VIEW = new View();
    @Nullable private static SimpleFramebuffer copy;
    private static long wanted = -10;
    private static boolean ready;
    @Nullable private static Perspective before;

    private PhoneCamera() {}

    /** Called every frame while the viewfinder is shown. */
    static void want() {
        wanted = Anim.frameId();
    }

    public static boolean active() {
        return Anim.frameId() - wanted <= 2;
    }

    static boolean ready() {
        return ready && copy != null;
    }

    static int width() {
        return copy == null ? 16 : copy.textureWidth;
    }

    static int height() {
        return copy == null ? 9 : copy.textureHeight;
    }

    /** Right after the world was drawn, before the hand. */
    public static void capture() {
        if (!active()) {
            if (copy != null) {
                copy.delete();
                copy = null;
                ready = false;
            }
            return;
        }
        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
        if (main.getColorAttachment() == null) {
            return;
        }
        if (copy == null) {
            copy = new SimpleFramebuffer("Aqua phone camera", main.textureWidth, main.textureHeight, false);
            VIEW.show(copy);
            MinecraftClient.getInstance().getTextureManager().registerTexture(TEXTURE, VIEW);
        } else if (copy.textureWidth != main.textureWidth || copy.textureHeight != main.textureHeight) {
            copy.resize(main.textureWidth, main.textureHeight);
            VIEW.show(copy);
        }
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main.getColorAttachment(), copy.getColorAttachment(), 0, 0, 0, 0, 0, main.textureWidth, main.textureHeight);
        ready = true;
    }

    static void take(Consumer<NativeImage> done) {
        if (!ready()) {
            return;
        }
        try {
            ScreenshotRecorder.takeScreenshot(copy, done);
        } catch (Exception e) {
            Problems.report("The phone could not take a photo", e);
        }
    }

    public static boolean selfie() {
        return before != null;
    }

    static void setSelfie(boolean on) {
        var o = MinecraftClient.getInstance().options;
        if (on && before == null) {
            before = o.getPerspective();
            o.setPerspective(Perspective.THIRD_PERSON_FRONT);
        } else if (!on && before != null) {
            o.setPerspective(before);
            before = null;
        }
    }
}
