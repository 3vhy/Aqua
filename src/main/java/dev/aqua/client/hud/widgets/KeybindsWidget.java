package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/** Your Aqua hotkeys: each bound module with its key on a small cap. */
public final class KeybindsWidget extends HudWidget {
    private final BoolSetting highlightEnabled = add(new BoolSetting("highlight", "Highlight enabled modules", true));
    private static final float ROW = 25f;
    private final List<Module> rows = new ArrayList<>();

    public KeybindsWidget() {
        super("keybinds", "Hotkeys", "Lists your bound Aqua modules and their keys.", Icon.COMMAND, false, Anchor.TOP_LEFT, 10, 312,
                "binds", "hotkeys", "key binds");
        hide(align);
        stretches = true;
    }

    private void collect() {
        rows.clear();
        for (Module m : Aqua.modules().all()) {
            if (m.bind().isBound()) {
                rows.add(m);
            }
        }
        rows.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
    }

    @Override
    protected void prepare(boolean preview) {
        collect();
    }

    @Override
    public boolean hasContent() {
        collect();
        return !rows.isEmpty();
    }

    private static float cap(Module m) {
        return Math.max(20f, HudKit.width(m.bind().display(), HudKit.SMALL, Weight.SEMIBOLD) + 12);
    }

    @Override
    public float width(boolean preview) {
        float w = Math.max(150, HudKit.headerWidth("Hotkeys", ""));
        for (Module m : rows) {
            w = Math.max(w, HudKit.CARD_PAD * 2 + HudKit.width(m.name(), HudKit.BODY, Weight.MEDIUM) + 18 + cap(m));
        }
        return w;
    }

    @Override
    public float height(boolean preview) {
        return HudKit.HEAD + 5 + ROW * Math.max(1, rows.size()) + 6;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = boxW(preview);
        HudKit.surface(ctx, this, 0, 0, w, height(preview), HudKit.CARD_R, alpha);
        HudKit.header(ctx, this, Icon.COMMAND, "Hotkeys", "", w, alpha);
        float y = HudKit.HEAD + 5 + ROW / 2f;
        if (rows.isEmpty()) {
            HudKit.text(ctx, this, "No keys set yet", HudKit.CARD_PAD, y, HudKit.BODY, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
            return;
        }
        for (Module m : rows) {
            boolean lit = !highlightEnabled.on() || m.isEnabled();
            int c = Colors.withAlpha(lit ? Tokens.textPrimary() : HudKit.muted(), alpha);
            HudKit.text(ctx, this, m.name(), HudKit.CARD_PAD, y, HudKit.BODY, Weight.MEDIUM, c);
            float cw = cap(m);
            float x = w - HudKit.CARD_PAD - cw;
            boolean on = highlightEnabled.on() && m.isEnabled();
            Paint.fill(ctx, x, y - 9, cw, 18, 5, on ? Colors.withAlpha(accentColor(), 0.32f * alpha) : Colors.withAlpha(0xFFFFFFFF, 0.10f * alpha));
            Paint.border(ctx, x, y - 9, cw, 18, 5, 1f, Colors.withAlpha(0xFFFFFFFF, 0.16f * alpha));
            HudKit.textCentered(ctx, this, m.bind().display(), x + cw / 2f, y, HudKit.SMALL, Weight.SEMIBOLD, c);
            y += ROW;
        }
    }
}
