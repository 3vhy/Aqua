package dev.aqua.client.gui.home;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.TexQuadState;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

/** Popover over the Scene button: backgrounds to choose from, the place, the light, the letters and the character. */
public final class WallpaperCard {
    private static final float W = 520, PAD = 20, GAP = 12, TW = (W - PAD * 2 - GAP * 3) / 4f, TH = TW * 9f / 16f;
    private static final float H = 486;
    private static final Wallpaper.Picture[] ORDER = {Wallpaper.Picture.WORLD, Wallpaper.Picture.FLOW, Wallpaper.Picture.DUNES, Wallpaper.Picture.SILK,
            Wallpaper.Picture.AURORA, Wallpaper.Picture.NIGHT, Wallpaper.Picture.PANORAMA, Wallpaper.Picture.FLAT};
    private static final Identifier PANORAMA = Identifier.ofVanilla("textures/gui/title/background/panorama_0.png");

    /** @param bottom where the card ends */
    public void draw(DrawContext ctx, Zones zones, float w, float bottom, float a, Runnable vanilla) {
        float x = w - W - 20, y = Math.max(8, bottom - H) + (1f - a) * 10f;
        HomeGlass.panel(ctx, x, y, W, H, 24, 0.85f, a);
        zones.add("wallpaper_card", x, y, W, H, () -> { });
        var ui = Aqua.ui();
        label(ctx, "Background", x + PAD, y + 16, a);
        Wallpaper.Picture now = ui.titleWallpaper.get();
        int i = 0;
        for (Wallpaper.Picture p : ORDER) {
            float tx = x + PAD + (i % 4) * (TW + GAP), ty = y + 42 + (i / 4) * (TH + 28);
            float hv = zones.add("wallpaper_" + p.name().toLowerCase(java.util.Locale.ROOT), tx, ty, TW, TH + 20, () -> ui.titleWallpaper.set(p));
            thumb(ctx, p, tx, ty, a);
            boolean on = p == now;
            R2D.outline(ctx, tx - (on ? 2 : 0), ty - (on ? 2 : 0), TW + (on ? 4 : 0), TH + (on ? 4 : 0), 5, on ? 2f : 1f,
                    on ? Colors.withAlpha(Colors.brighten(HomeGlass.accent(), 0.2f), a) : Colors.withAlpha(0xFFFFFF, (0.25f + 0.5f * hv) * a));
            String name = p == Wallpaper.Picture.NIGHT ? "Night" : p == Wallpaper.Picture.PANORAMA ? "Panorama" : p == Wallpaper.Picture.FLAT ? "Plain" : p == Wallpaper.Picture.WORLD ? "World" : p.displayName();
            R2D.textCentered(ctx, name, tx + TW / 2f, ty + TH + 12, 12.5f, on ? Weight.SEMIBOLD : Weight.REGULAR, Colors.withAlpha(on ? HomeGlass.TEXT : HomeGlass.SOFT, a));
            i++;
        }
        float ry = y + 42 + 2 * (TH + 28) + 10;
        TitleWorld.Place[] places = TitleWorld.Place.values();
        String[] short_ = {"Cherry", "Pines", "Meadow", "Winter"};
        label(ctx, "Place", x + PAD, ry + 8, a);
        float cw = (W - 150 - PAD) / places.length;
        HomeGlass.chip(ctx, x + 150, ry, cw * places.length, 32, 16, 0f, 0f, a);
        for (int k = 0; k < places.length; k++) {
            TitleWorld.Place p = places[k];
            segment(ctx, zones, "place_" + p.name().toLowerCase(java.util.Locale.ROOT), short_[k], x + 150 + k * cw, ry, cw,
                    now == Wallpaper.Picture.WORLD && TitleWorld.place() == p, a, () -> {
                        ui.titleWallpaper.set(Wallpaper.Picture.WORLD);
                        TitleWorld.pick(p);
                    });
        }
        ry += 42;
        label(ctx, "Light", x + PAD, ry + 8, a);
        choice(ctx, zones, "light", ui.titleLight, new String[]{"Auto", "Day", "Dusk", "Night"}, x + 150, ry, W - 150 - PAD, a);
        label(ctx, "Under the logo", x + PAD, ry + 50, a);
        choice(ctx, zones, "headline", ui.titleHeadline, new String[]{"Name", "Clock", "Nothing"}, x + 150, ry + 42, W - 150 - PAD, a);
        label(ctx, "Character", x + PAD, ry + 92, a);
        float bw = (W - 150 - PAD) / 2f;
        HomeGlass.chip(ctx, x + 150, ry + 84, bw * 2, 32, 16, 0f, 0f, a);
        segment(ctx, zones, "character_on", "Walks around", x + 150, ry + 84, bw, ui.titleCharacter.on(), a, () -> ui.titleCharacter.set(true));
        segment(ctx, zones, "character_off", "Off", x + 150 + bw, ry + 84, bw, !ui.titleCharacter.on(), a, () -> ui.titleCharacter.set(false));
        label(ctx, "Classic", x + PAD, ry + 134, a);
        HomeGlass.chip(ctx, x + 150, ry + 126, bw * 2, 32, 16, zones.add("vanilla", x + 150, ry + 126, bw * 2, 32, vanilla), 0f, a);
        R2D.textCentered(ctx, "Open Minecraft's own title screen", x + 150 + bw, ry + 142, 13, Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
    }

    private static void label(DrawContext ctx, String s, float x, float y, float a) {
        R2D.text(ctx, s, x, y, 14, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
    }

    private static <E extends Enum<E>> void choice(DrawContext ctx, Zones zones, String id, EnumSetting<E> s, String[] names, float x, float y, float w, float a) {
        HomeGlass.chip(ctx, x, y, w, 32, 16, 0f, 0f, a);
        E[] v = s.values();
        float bw = w / v.length;
        for (int i = 0; i < v.length; i++) {
            E e = v[i];
            segment(ctx, zones, id + "_" + e.name().toLowerCase(java.util.Locale.ROOT), names[i], x + i * bw, y, bw, s.is(e), a, () -> s.set(e));
        }
    }

    private static void segment(DrawContext ctx, Zones zones, String id, String name, float x, float y, float w, boolean on, float a, Runnable run) {
        float hv = zones.add(id, x, y, w, 32, run);
        if (on) {
            HomeGlass.chip(ctx, x + 2, y + 2, w - 4, 28, 14, hv, 1f, a);
        } else if (hv > 0.01f) {
            R2D.round(ctx, x + 2, y + 2, w - 4, 28, 14, Colors.withAlpha(0xFFFFFF, 0.10f * hv * a));
        }
        R2D.textCentered(ctx, name, x + w / 2f, y + 16, 13, on ? Weight.SEMIBOLD : Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
    }

    private static void thumb(DrawContext ctx, Wallpaper.Picture p, float x, float y, float a) {
        int c = Colors.withAlpha(0xFFFFFF, a);
        switch (p) {
            case NIGHT -> {
                R2D.roundGradientV(ctx, x, y, TW, TH, 0, Colors.withAlpha(0xFF08080A, a), Colors.withAlpha(0xFF2C2C33, a));
                R2D.rect(ctx, x + TW * 0.74f, y + TH * 0.2f, TH * 0.16f, TH * 0.16f, Colors.withAlpha(0xFFF4F4F6, a));
                R2D.rect(ctx, x, y + TH * 0.66f, TW, TH * 0.34f, Colors.withAlpha(0xFF101013, a));
            }
            case WORLD -> {
                TextureSetup t = TitleWorld.last();
                R2D.roundGradientV(ctx, x, y, TW, TH, 0, Colors.withAlpha(0xFF15173A, a), Colors.withAlpha(0xFF122218, a));
                if (t != null) {
                    ctx.state.addSimpleElement(TexQuadState.of(RenderPipelines.GUI_TEXTURED, t, new Matrix3x2f(ctx.getMatrices()),
                            x, y, x + TW, y + TH, 0f, 1f, 1f, 0f, c, ctx.scissorStack.peekLast()));
                }
            }
            case PANORAMA -> R2D.textureRegion(ctx, PANORAMA, x, y, TW, TH, 0f, 0.22f, 1f, 0.78f, c);
            case FLAT -> R2D.roundGradientV(ctx, x, y, TW, TH, 0, Colors.withAlpha(0xFF23262E, a), Colors.withAlpha(0xFF0B0C0F, a));
            default -> {
                TextureSetup t = Wallpaper.thumbnail(p);
                if (t != null) {
                    ctx.state.addSimpleElement(TexQuadState.of(RenderPipelines.GUI_TEXTURED, t, new Matrix3x2f(ctx.getMatrices()),
                            x, y, x + TW, y + TH, 0f, 1f, 1f, 0f, c, ctx.scissorStack.peekLast()));
                }
            }
        }
    }
}
