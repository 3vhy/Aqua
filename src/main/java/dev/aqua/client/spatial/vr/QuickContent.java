package dev.aqua.client.spatial.vr;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.spatial.AirWindows;
import dev.aqua.client.spatial.Headset;
import dev.aqua.client.spatial.SpatialStyle;
import dev.aqua.client.spatial.Windows;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundCategory;

/** Quick settings: volume, look, hands, glass and the way out. */
final class QuickContent extends UiContent {
    private final boolean clear = glassLook();

    @Override
    public String title() {
        return "Quick settings";
    }

    @Override
    public int[] size() {
        return new int[]{320, 392};
    }

    @Override
    public float metres() {
        return 0.72f;
    }

    @Override
    public float radius() {
        return 24;
    }

    @Override
    public int tint() {
        return clear ? 0x80434B57 : 0xEB1B2027;
    }

    @Override
    public float idleRate() {
        return 2;
    }

    @Override
    protected void draw(DrawContext ctx, float w, float h, float delta) {
        VrMode m = VrMode.get();
        AirWindows air = Aqua.module(AirWindows.class);
        MinecraftClient mc = MinecraftClient.getInstance();
        float x = 20, iw = w - 40;
        R2D.textMid(ctx, "Quick settings", x, 28, 15, SEMI, INK);
        round(ctx, "close", Icon.CLOSE, w - 32, 28, 12, false, () -> VrHome.showQuick(false));

        var volume = mc.options.getSoundVolumeOption(SoundCategory.MASTER);
        slider(ctx, "volume", Icon.VOLUME, x, 52, iw, 34, volume.getValue().floatValue(), v -> volume.setValue((double) Math.round(v * 100) / 100));

        String[] looks = {"Panels", "Clear glass"};
        choice(ctx, "look", "Look", looks, m.look.get().ordinal(), x, 102, iw, i -> {
            if (m.look.get().ordinal() != i) {
                m.look.set(SpatialStyle.Look.values()[i]);
                VrHome.restyle();
            }
        });
        choice(ctx, "hands", "In your hands", new String[]{"Off", "Controllers", "Hands"}, m.pointers.get().ordinal(), x, 158, iw, i -> m.pointers.set(VrMode.Pointers.values()[i]));

        R2D.textMid(ctx, "Curve", x, 222, 10.5f, MEDIUM, SOFT);
        slider(ctx, "curve", null, x + 78, 211, iw - 78, 22, air.curve.f(), v -> air.curve.set((double) Math.round(v * 20) / 20));
        R2D.textMid(ctx, "Darkness", x, 250, 10.5f, MEDIUM, SOFT);
        slider(ctx, "tint", null, x + 78, 239, iw - 78, 22, air.tint.f(), v -> air.tint.set((double) Math.round(v * 20) / 20));

        toggle(ctx, "top", "On top", Icon.LAYERS, air.onTop.on(), x, 274, (iw - 8) / 2, () -> air.onTop.toggle());
        toggle(ctx, "frost", "Frosted", Icon.DROP, air.frosted.on(), x + (iw + 8) / 2, 274, (iw - 8) / 2, () -> air.frosted.toggle());
        button(ctx, "centre", Icon.CROSSHAIR, "Bring here", x, 318, (iw - 8) / 2, 32, false, () -> Windows.later(Windows::recentre));
        button(ctx, "leave", Icon.POWER, "Leave", x + (iw + 8) / 2, 318, (iw - 8) / 2, 32, false, VrHome::off);
        R2D.textCentered(ctx, dev.aqua.client.render.font.AquaFont.ellipsize(Headset.status(), iw, 9.5f, REGULAR), w / 2, 370, 9.5f, REGULAR, FAINT);
    }

    private interface Pick {
        void at(int i);
    }

    private void choice(DrawContext ctx, String id, String label, String[] names, int on, float x, float y, float w, Pick pick) {
        R2D.textMid(ctx, label, x, y + 6, 10.5f, MEDIUM, SOFT);
        float ty = y + 17, th = 28, cw = w / names.length, r = clear ? 14 : 9;
        R2D.round(ctx, x, ty, w, th, r, Colors.withAlpha(0x000000, 0.24f));
        float at = ease("c." + id, on);
        R2D.round(ctx, x + at * cw + 2, ty + 2, cw - 4, th - 4, r - 2, Colors.withAlpha(0xFFFFFF, 0.24f));
        for (int i = 0; i < names.length; i++) {
            int t = i;
            float v = zone(id + i, x + i * cw, ty, cw, th, () -> pick.at(t));
            R2D.textCentered(ctx, names[i], x + (i + 0.5f) * cw, ty + th / 2, 11, MEDIUM, i == on ? INK : Colors.lerp(SOFT, INK, v));
        }
    }

    private void toggle(DrawContext ctx, String id, String label, Icon icon, boolean on, float x, float y, float w, Runnable click) {
        float v = zone(id, x, y, w, 34, click), o = ease("t." + id, on ? 1 : 0);
        R2D.round(ctx, x, y, w, 34, clear ? 17 : 10, Colors.lerp(Colors.withAlpha(0xFFFFFF, 0.10f + 0.1f * v), SpatialStyle.accent(), o));
        R2D.icon(ctx, icon, x + 12, y + 10, 14, INK);
        R2D.textMid(ctx, label, x + 34, y + 17, 11, MEDIUM, INK);
    }
}
