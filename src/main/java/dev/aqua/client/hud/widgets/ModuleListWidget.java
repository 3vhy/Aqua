package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Your enabled Aqua modules, sorted longest first and lined up with the screen edge. One card: all names on one
 * glass. Pills: each
 * name on its own dark capsule with a short accent bar on the outer edge. Clean: just the names,
 * with a soft shadow. Names slide in and out as modules turn on and off.
 */
public final class ModuleListWidget extends HudWidget {
    public enum Style implements EnumSetting.Displayable {
        PANEL("One card"), PILLS("Pills"), CLEAN("Clean");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Case implements EnumSetting.Displayable {
        NORMAL("Normal"), UPPER("Uppercase"), LOWER("Lowercase");
        final String l;

        Case(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Sort implements EnumSetting.Displayable {
        LENGTH("Longest first"), ALPHABETICAL("Alphabetical");
        final String l;

        Sort(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("look", "Style", Style.PANEL));
    private final EnumSetting<Sort> sort = add(new EnumSetting<>("sort", "Sort", Sort.LENGTH));
    private final EnumSetting<Case> textCase = add(new EnumSetting<>("case", "Text case", Case.NORMAL));
    private final BoolSetting accentBar = add(new BoolSetting("accent_bar", "Accent bar", true).describe("A short accent line on the outer edge")
            .visibleWhen(() -> !style.is(Style.CLEAN)));
    private final BoolSetting accentText = add(new BoolSetting("accent_text", "Accent text", false)
            .describe("Names in the accent colour, fading to white down the list"));
    private final BoolSetting includeQol = add(new BoolSetting("include_qol", "Include Utility modules", true));

    private final Map<Module, Anim> anims = new HashMap<>();
    private static final float ROW = 27f;
    private static final float H = 25f;
    private static final float SIZE = 14.5f;
    private static final float PAD = 10f;

    public ModuleListWidget() {
        super("module_list", "Module List", "Your enabled Aqua cosmetic and visual modules.", Icon.LIST, true, Anchor.TOP_RIGHT, -10, 10,
                "arraylist", "array list", "enabled modules");
        shadow.withDefault(true);
        background.visibleWhen(() -> !style.is(Style.CLEAN));
    }

    private String label(Module m) {
        return switch (textCase.get()) {
            case UPPER -> m.name().toUpperCase(Locale.ROOT);
            case LOWER -> m.name().toLowerCase(Locale.ROOT);
            default -> m.name();
        };
    }

    private boolean eligible(Module m) {
        if (!m.showInModuleList() || m.category() == Category.HUD) {
            return false;
        }
        return includeQol.on() || m.category() != Category.UTILITY;
    }

    private List<Module> visible(boolean preview) {
        List<Module> out = new ArrayList<>();
        for (Module m : Aqua.modules().all()) {
            if (!eligible(m)) {
                continue;
            }
            Anim a = anims.computeIfAbsent(m, k -> new Anim(m.isEnabled() ? 1f : 0f, 220f));
            a.target(m.isEnabled());
            if (a.get() > 0.01f) {
                out.add(m);
            }
        }
        if (preview && out.isEmpty()) {
            // Show a few modules in the editor so the element can be placed.
            for (Module m : Aqua.modules().all()) {
                if (eligible(m) && out.size() < 4) {
                    out.add(m);
                }
            }
        }
        if (sort.is(Sort.LENGTH)) {
            out.sort((a, b) -> Float.compare(rowWidth(b), rowWidth(a)));
        } else {
            out.sort((a, b) -> label(a).compareToIgnoreCase(label(b)));
        }
        return out;
    }

    private float rowWidth(Module m) {
        float tw = HudKit.width(label(m), SIZE, Weight.SEMIBOLD);
        if (style.is(Style.CLEAN)) {
            return tw;
        }
        return tw + PAD * 2 + (accentBar.on() ? 8 : 0);
    }

    private static final float LINE = 22f;

    private boolean panel() {
        return style.is(Style.PANEL);
    }

    private float vis(Module m, boolean preview) {
        Anim a = anims.get(m);
        return preview && !m.isEnabled() ? 1f : (a == null ? 1f : a.get());
    }

    @Override
    public boolean hasContent() {
        return !visible(false).isEmpty();
    }

    @Override
    public float width(boolean preview) {
        float w = 60;
        for (Module m : visible(preview)) {
            w = Math.max(w, rowWidth(m));
        }
        return w;
    }

    @Override
    public float height(boolean preview) {
        float h = 0;
        for (Module m : visible(preview)) {
            h += (panel() ? LINE : ROW) * vis(m, preview);
        }
        return Math.max(H, panel() ? h + 10 : h);
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = width(preview);
        List<Module> list = visible(preview);
        Align al = alignment();
        boolean right = al == Align.RIGHT;
        int acc = accentColor();
        float y = 0;
        if (panel()) {
            HudKit.surface(ctx, this, 0, 0, w, height(preview), HudKit.CARD_R, alpha);
            y = 5;
        }
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            float a = vis(m, preview);
            float rw = rowWidth(m);
            float slide = panel() ? 0f : (1f - Anim.easeOutCubic(a)) * (rw + 12);
            float x = switch (al) {
                case RIGHT -> w - rw + slide;
                case CENTER -> (w - rw) / 2f;
                default -> -slide;
            };
            float ra = alpha * a;
            float cy = y + (panel() ? LINE * a : H) / 2f;
            float t = list.size() > 1 ? i / (float) (list.size() - 1) : 0f;
            int c = accentText.on() && accent.on() ? Colors.lerp(acc, Tokens.textPrimary(), t * 0.75f) : Tokens.textPrimary();
            if (!style.is(Style.CLEAN)) {
                if (!panel()) {
                    HudKit.surface(ctx, this, x, y, rw, H, H / 2f, ra);
                }
                boolean bar = accentBar.on();
                float tx = x + PAD + (bar && !right ? 8 : 0);
                HudKit.text(ctx, this, label(m), tx, cy, SIZE, Weight.SEMIBOLD, Colors.withAlpha(c, ra));
                if (bar) {
                    float bx = right ? x + rw - 7 : x + 4.5f;
                    Paint.gradientV(ctx, bx, cy - 6.5f, 2.5f, 13, 1.25f, Colors.withAlpha(accented() ? Tokens.gradientEnd() : acc, ra),
                            Colors.withAlpha(accented() ? Tokens.gradientStart() : acc, ra));
                }
            } else {
                HudKit.text(ctx, this, label(m), x, cy, SIZE, Weight.SEMIBOLD, Colors.withAlpha(c, ra));
            }
            y += (panel() ? LINE : ROW) * a;
        }
    }
}
