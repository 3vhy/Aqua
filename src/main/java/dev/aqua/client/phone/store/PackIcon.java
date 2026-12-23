package dev.aqua.client.phone.store;

import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/** Icons of web apps, by app id. */
final class PackIcon {
    private static final Map<String, Identifier> ICONS = new HashMap<>();
    private static int serial;

    private PackIcon() {}

    /** Decodes off the client thread; false for anything but a PNG of at most 1024 x 1024. */
    static void load(String id, byte @Nullable [] png) {
        if (png == null || png.length < 32 || png.length > 1 << 20) {
            return;
        }
        ByteBuffer b = ByteBuffer.wrap(png);
        if (b.getLong(0) != 0x89504E470D0A1A0AL || b.getInt(16) < 1 || b.getInt(20) < 1 || b.getInt(16) > 1024 || b.getInt(20) > 1024) {
            return;
        }
        NativeImage img;
        try {
            img = NativeImage.read(png);
        } catch (java.io.IOException e) {
            return; // no picture: the plain tile is shown
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            Identifier tex = Identifier.of("aqua", "dynamic/phone/pack_icon_" + serial++);
            mc.getTextureManager().registerTexture(tex, new NativeImageBackedTexture(() -> "aqua app icon " + id, img));
            Identifier old = ICONS.put(id, tex);
            if (old != null) {
                mc.getTextureManager().destroyTexture(old);
            }
        });
    }

    static boolean has(String id) {
        return ICONS.containsKey(id);
    }

    static void draw(DrawContext c, String id, int top, int bottom, float x, float y, float s, float a) {
        Identifier t = ICONS.get(id);
        if (t != null) {
            RoundTex.draw(c, t, x, y, s, s, s * 0.23f, a);
        } else {
            R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.fade(top, a), Colors.fade(bottom, a));
            R2D.icon(c, Icon.BOX, x + s * 0.25f, y + s * 0.25f, s * 0.5f, Colors.withAlpha(0xFFFFFF, a));
        }
    }
}
