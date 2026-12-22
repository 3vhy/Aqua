package dev.aqua.client.stream.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.StreamHub;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.module.GiveawayModule;
import dev.aqua.client.stream.show.ModeThumbs;
import dev.aqua.client.stream.show.ShowMode;
import dev.aqua.client.stream.show.ShowPlace;
import dev.aqua.client.stream.show.ShowRunner;
import net.minecraft.client.MinecraftClient;

import java.util.Locale;

/** Chooses how the winner is shown. */
final class DrawPage extends StudioPage {
    private final ModeThumbs thumbs = new ModeThumbs();

    DrawPage(StudioScreen s) {
        super(s);
    }

    @Override
    void closed() {
        thumbs.close();
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        GiveawayModule m = StreamHub.giveaway();
        Giveaway g = Giveaway.get();
        title(k, x, "Draw", m.mode.get().about, w - 150);
        float pv = k.buttonWidth("Preview", Icon.PLAY);
        k.button("preview", x + w - pv, 32, pv, 34, "Preview", Icon.PLAY, Kit.Look.NORMAL, true, () -> {
            dev.aqua.client.stream.show.Synth.volume(m.volume.f() / 100f);
            ShowRunner.get().preview(m.mode.get(), m.pace.f());
            MinecraftClient.getInstance().setScreen(new DrawScreen(screen));
        });
        ShowMode[] all = ShowMode.values();
        float gap = 12, cw = (w - gap * 3) / 4, ch = 158, top = 86;
        for (int i = 0; i < all.length; i++) {
            ShowMode s = all[i];
            float cx = x + (i % 4) * (cw + gap), cy = top + (i / 4) * (ch + gap);
            boolean on = m.mode.is(s), hv = k.hover(cx, cy, cw, ch);
            float sel = k.glide("mode." + s, on ? 1 : 0, dev.aqua.client.design.Motion.SNAPPY);
            R2D.roundGradientV(k.ctx, cx, cy, cw, ch, 16, k.a(Colors.withAlpha(0xFFFFFF, hv ? 0.17f : 0.11f)), k.a(Colors.withAlpha(0xFFFFFF, 0.05f)));
            R2D.outlineGradientV(k.ctx, cx, cy, cw, ch, 16, 0.8f, R2D.ALL, k.a(0x40FFFFFF), k.a(0x10FFFFFF));
            k.clip(cx + 1, cy + 1, cw - 2, ch - 32);
            thumbs.draw(k.ctx, s, cx + cw / 2 - 98, cy + 2, 196, 126, hv, k.alpha);
            k.unclip();
            if (sel > 0.01f) {
                R2D.outline(k.ctx, cx, cy, cw, ch, 16, 2f, k.a(Colors.withAlpha(Aqua.theme().accent(), Math.min(1, sel))));
            }
            k.centre(s.displayName(), cx + cw / 2, cy + ch - 17, 13.5f, Weight.SEMIBOLD, on ? Kit.TEXT : Kit.SOFT);
            k.button("mode." + s.name().toLowerCase(Locale.ROOT), cx, cy, cw, ch, "", null, Kit.Look.PLAIN, true, () -> m.mode.set(s));
        }
        float t2 = top + 2 * (ch + gap) + 2;
        card(k, x, t2, w, 132);
        label(k, "Show it", x + 16, t2 + 25);
        String[] places = new String[ShowPlace.values().length];
        for (int i = 0; i < places.length; i++) {
            places[i] = ShowPlace.values()[i].displayName();
        }
        k.segments("place", x + 92, t2 + 10, w / 2 - 20, 30, places, m.place.get().ordinal(), i -> m.place.set(ShowPlace.values()[i]));
        row(k, "auto_draw", x + w / 2 + 96, t2 + 25, w / 2 - 112, "Draw when the time is up", m.autoDraw.on(), () -> m.autoDraw.set(!m.autoDraw.on()));
        label(k, "Pace", x + 16, t2 + 66);
        k.slider("pace", x + 92, t2 + 66, w / 2 - 80, (m.pace.f() - 0.6f) / 1.4f, v -> m.pace.set(0.6 + Math.round(v * 14) / 10.0));
        k.text(String.format(Locale.ROOT, "%.1fx", m.pace.f()), x + w / 2 + 24, t2 + 66, 12.5f, Weight.MEDIUM, Kit.SOFT);
        label(k, "Sound", x + 16, t2 + 104);
        k.slider("volume", x + 92, t2 + 104, w / 2 - 80, m.volume.f() / 100f, v -> m.volume.set((double) Math.round(v * 20) * 5));
        k.text(m.volume.i() + "%", x + w / 2 + 24, t2 + 104, 12.5f, Weight.MEDIUM, Kit.SOFT);
        boolean can = !g.pool().isEmpty();
        float dw = 220;
        k.button("draw", x + w - dw - 16, t2 + 74, dw, 42, g.draws().isEmpty() ? "Draw the winner" : "Draw another winner", Icon.SPARKLES, Kit.Look.PRIMARY, can, () -> m.drawWinner(false, m.place.get()));
    }
}
