package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;

/**
 * Your Aqua keys: each bound module with its icon, its name, its key and a thin line that lights up
 * while the module is on. With the chat open, the cross beside a key removes it.
 */
public final class KeybindsWidget extends HudWidget {
    private final BoolSetting icons = add(new BoolSetting("icons", "Icons", true));
    private final BoolSetting highlightEnabled = add(new BoolSetting("highlight", "Highlight enabled modules", true));
    private static final float ROW = 32f;
    private static final float PAD = 14f;
    private static final float CROSS = 18f;
    private final List<Module> rows = new ArrayList<>();
    private final Map<Module, Anim> lights = new HashMap<>();

    public KeybindsWidget() {
        super("keybinds", "Keybinds", "Your Aqua modules and their keys.", Icon.COMMAND, false, Anchor.MIDDLE_LEFT, 10, 0,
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

    private float textX() {
        return icons.on() ? PAD + 28 : PAD;
    }

    @Override
    public float width(boolean preview) {
        float w = 146;
        for (Module m : rows) {
            w = Math.max(w, textX() + HudKit.width(m.name(), VALUE, Weight.MEDIUM) + 26 + HudKit.width(m.bind().display(), VALUE, Weight.MEDIUM) + PAD);
        }
        return w;
    }

    private static final float VALUE = 15f;

    @Override
    public float height(boolean preview) {
        return 10 + ROW * Math.max(1, rows.size());
    }

    /** The row under the mouse while the chat is open, or -1. */
    private int rowAt(float x, float y) {
        int i = (int) Math.floor((y - 5) / ROW);
        return x >= 0 && x < boxW(false) && y >= 5 && i < rows.size() ? i : -1;
    }

    private boolean onCross(float x, float y) {
        return rowAt(x, y) >= 0 && x > boxW(false) - PAD - CROSS && x < boxW(false) - PAD + 6;
    }

    @Override
    public String actionAt(float x, float y) {
        return onCross(x, y) ? "The cross removes this key" : null;
    }

    @Override
    public void act(float x, float y) {
        int i = rowAt(x, y);
        if (i >= 0) {
            Module m = rows.get(i);
            m.bind().clear();
            Aqua.config().markDirty();
            Aqua.notifications().info(m.name(), "Its key is removed");
        }
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = boxW(preview);
        HudKit.surface(ctx, this, 0, 0, w, height(preview), HudKit.CARD_R, alpha);
        if (rows.isEmpty()) {
            HudKit.text(ctx, this, "No keys set yet", PAD, 5 + ROW / 2f, HudKit.BODY, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
            return;
        }
        int over = Float.isNaN(overX) ? -1 : rowAt(overX, overY);
        for (int i = 0; i < rows.size(); i++) {
            Module m = rows.get(i);
            float cy = 5 + i * ROW + ROW / 2f - 2;
            float on = lights.computeIfAbsent(m, k -> new Anim(0f, 180f)).target(m.isEnabled()).get();
            int c = highlightEnabled.on() ? Colors.lerp(HudKit.muted(), Tokens.textPrimary(), on) : Tokens.textPrimary();
            float tx = textX();
            if (icons.on()) {
                HudKit.icon(ctx, this, dev.aqua.client.design.menu.Catalog.icon(m), PAD, cy - 8, 16,
                        Colors.withAlpha(Colors.lerp(HudKit.muted(), accentColor(), highlightEnabled.on() ? on : 1f), alpha));
            }
            HudKit.text(ctx, this, m.name(), tx, cy, VALUE, Weight.MEDIUM, Colors.withAlpha(c, alpha));
            float right = w - PAD;
            if (i == over) {
                boolean hot = onCross(overX, overY);
                Paint.circle(ctx, right - 8, cy, 8.5f, hot ? Colors.withAlpha(Tokens.DANGER, 0.7f * alpha) : Colors.withAlpha(0xFFFFFFFF, 0.14f * alpha));
                HudKit.icon(ctx, null, Icon.CLOSE, right - 12, cy - 4, 8, Colors.withAlpha(0xFFFFFFFF, alpha));
                right -= CROSS + 5;
            }
            HudKit.textRight(ctx, this, m.bind().display(), right, cy, VALUE, Weight.MEDIUM, Colors.withAlpha(c, alpha));
            HudKit.meter(ctx, this, tx, cy + 12.5f, w - PAD - tx, 2f, highlightEnabled.on() ? on : 0f, alpha);
        }
    }
}
