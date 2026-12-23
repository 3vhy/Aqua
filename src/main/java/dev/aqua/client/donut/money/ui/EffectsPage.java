package dev.aqua.client.donut.money.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.donut.money.PayEffects;
import dev.aqua.client.donut.money.fx.Banner;
import dev.aqua.client.donut.money.fx.EdgeFx;
import dev.aqua.client.donut.money.fx.Tier;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;

/** Six cards, one per tier, each showing its look live; below them what the effects are made of. */
final class EffectsPage implements MoneyScreen.Page {
    private static final String[] FOR = {"Received", "Sent", "Both"};
    private final long born = System.nanoTime();

    @Override
    public void draw(Kit k, float x, float y, float w, float h) {
        PayEffects m = Aqua.module(PayEffects.class);
        if (m == null) {
            return;
        }
        float foot = 96, gap = 12, cw = (w - gap * 2) / 3f, ch = (h - foot - gap * 2) / 2f;
        boolean still = Aqua.ui().reducedMotion.on();
        float t = still ? 2.5f : (System.nanoTime() - born) / 1e9f % 300f;
        for (Tier tier : Tier.values()) {
            int i = tier.ordinal();
            card(k, m, tier, x + (i % 3) * (cw + gap), y + (i / 3) * (ch + gap), cw, ch, t);
        }
        float fy = y + h - foot + 4;
        k.group(x, fy, w, foot - 4);
        k.text("Play for", x + 18, fy + 26, 14, Weight.MEDIUM, Kit.SOFT);
        int d = m.direction.get().ordinal(), n = k.segments("fx.dir", FOR, d, x + 88, fy + 9, 250, 34);
        if (n != d) {
            m.direction.set(PayEffects.Direction.values()[n]);
        }
        k.text("Volume", x + 366, fy + 26, 14, Weight.MEDIUM, Kit.SOFT);
        float v = k.slider("fx.volume", m.volume.f(), 0.05f, 1f, 0.05f, x + 430, fy + 26, w - 430 - 28);
        if (Math.abs(v - m.volume.f()) > 0.001f) {
            m.volume.set((double) v);
        }
        BoolSetting[] parts = {m.edge, m.world, m.banner, m.sound};
        String[] names = {"Light", "In the air", "Banner", "Sound"};
        float pw = (w - 36) / 4f;
        for (int i = 0; i < 4; i++) {
            float px = x + 18 + i * pw;
            if (k.toggle("fx.part." + i, px, fy + 54, parts[i].on())) {
                parts[i].set(!parts[i].on());
            }
            k.fit(names[i], px + 56, fy + 67, pw - 60, 14, Weight.MEDIUM, Kit.TEXT);
        }
    }

    private void card(Kit k, PayEffects m, Tier tier, float x, float y, float w, float h, float t) {
        boolean on = m.toggle(tier).on();
        float a = k.spring("fx.on." + tier, on ? 1f : 0.45f);
        Paint.gradientV(k.ctx, x, y, w, h, 16, Colors.withAlpha(0xFF0A0E15, 0.42f), Colors.withAlpha(Colors.darken(tier.color, 0.72f), 0.46f));
        // The real light of the tier, inside the card.
        EdgeFx.draw(k.ctx, x + 3, y + 3, w - 6, h - 6, tier, t + tier.ordinal() * 3, 0.62f, 0.85f * a * a, tier.ordinal() * 0.13f);
        Paint.borderV(k.ctx, x, y, w, h, 16, 1.2f, Colors.withAlpha(tier.light, 0.34f * a), Colors.withAlpha(tier.light, 0.10f * a));
        float ms = Math.min(86, h * 0.42f);
        Banner.model(k.ctx, tier, x + w - 22 - ms / 2f, y + 20 + ms / 2f, ms, t * 0.7f, 1f);
        k.text(tier.title, x + 24, y + 36, 21, Weight.BOLD, Colors.withAlpha(Kit.TEXT, a));
        k.wrap(tier.about, x + 24, y + 54, w - ms - 58, 12.5f, Colors.withAlpha(0xFFDDE4EE, 0.86f * a));
        float by = y + h - 54;
        var from = m.threshold(tier);
        k.text("From", x + 24, by - 14, 12.5f, Weight.MEDIUM, Colors.withAlpha(0xFFDDE4EE, 0.86f * a));
        String now = from.get(), next = k.field("fx.from." + tier.name(), now, "Amount", 16, x + 22, by, w * 0.27f, 36, 14.5f);
        if (!next.equals(now)) {
            from.set(next);
        }
        if (k.toggle("fx.tier." + tier.name(), x + w * 0.27f + 36, by + 5, on)) {
            m.toggle(tier).set(!on);
        }
        float px = x + w * 0.27f + 96;
        if (k.button("fx.preview." + tier.name(), "Preview", w > 280 ? Icon.PLAY : null, px, by, x + w - 22 - px, 36, Kit.Style.PLAIN, MinecraftClient.getInstance().world != null)) {
            m.preview(tier);
        }
    }
}
