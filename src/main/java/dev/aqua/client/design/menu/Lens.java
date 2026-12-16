package dev.aqua.client.design.menu;

import dev.aqua.client.design.Logical;
import dev.aqua.client.module.Module;
import java.util.List;

public final class Lens {
    static final List<String> order = List.of(
        "hud",
        "custom_sky",
        "ambience",
        "custom_fog",
        "world_tint",
        "kill_effects",
        "item_glow",
        "shockwave",
        "glass",
        "bokeh",
        "chroma",
        "cyberspace",
        "glass_floor",
        "skeleton",
        "place_animation",
        "cute_world",
        "wings",
        "halo",
        "cape",
        "dash_trail",
        "orbit",
        "particles",
        "character_skin",
        "three_d_hand",
        "hand_shader",
        "hand_glow"
    );

    public static float ratio(int var0, int var1, float var2, boolean var3) {
        float var4 = Logical.ratioFor(var0, var1, var2);
        if (var3 && var0 >= 1 && var1 >= 1) {
            float var5 = Math.clamp(((float)var0 / var1 - 1.12F) / 0.43F, 0.0F, 1.0F);
            float var6 = Math.min(var1 / 720.0F * var2, Math.min(var0 / 760.0F, var1 / 620.0F));
            return Math.clamp(var4 + (var6 - var4) * var5 * var5 * (3.0F - 2.0F * var5), 0.5F, 4.0F);
        } else {
            return var4;
        }
    }

    static int rank(Module var0) {
        int var1 = order.indexOf(var0.id());
        return var1 == -1 ? 100 : var1;
    }

    public static int compare(Module var0, Module var1) {
        int var2 = Integer.compare(rank(var0), rank(var1));
        return var2 != 0 ? var2 : var0.name().compareToIgnoreCase(var1.name());
    }

    public static int columns(float var0) {
        return var0 >= 810.0F ? 3 : (var0 >= 460.0F ? 2 : 1);
    }
}
