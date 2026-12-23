package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Every key on a drawn keyboard: free, used by the game, used by Aqua, or used twice; and a list to change them in. */
final class KeysPage implements Page {
    /** @param u width in key units; code -1 is a gap */
    private record Key(String label, int code, float u) {}

    private record User(String name, boolean aqua) {}

    private static final int GAME = 0xFF8D93A1;
    private static final int CLASH = 0xFFFFB547;
    private static final int MOUSE = 10_000;
    private static final Key[][] BOARD = {
            {k("Esc", 256, 1), gap(0.5f), k("F1", 290, 1), k("F2", 291, 1), k("F3", 292, 1), k("F4", 293, 1), k("F5", 294, 1), k("F6", 295, 1), k("F7", 296, 1),
                    k("F8", 297, 1), k("F9", 298, 1), k("F10", 299, 1), k("F11", 300, 1), k("F12", 301, 1), k("Del", 261, 1.5f)},
            {k("`", 96, 1), k("1", 49, 1), k("2", 50, 1), k("3", 51, 1), k("4", 52, 1), k("5", 53, 1), k("6", 54, 1), k("7", 55, 1), k("8", 56, 1), k("9", 57, 1),
                    k("0", 48, 1), k("-", 45, 1), k("=", 61, 1), k("Back", 259, 2)},
            {k("Tab", 258, 1.5f), k("Q", 81, 1), k("W", 87, 1), k("E", 69, 1), k("R", 82, 1), k("T", 84, 1), k("Y", 89, 1), k("U", 85, 1), k("I", 73, 1),
                    k("O", 79, 1), k("P", 80, 1), k("[", 91, 1), k("]", 93, 1), k("\\", 92, 1.5f)},
            {k("Caps", 280, 1.75f), k("A", 65, 1), k("S", 83, 1), k("D", 68, 1), k("F", 70, 1), k("G", 71, 1), k("H", 72, 1), k("J", 74, 1), k("K", 75, 1),
                    k("L", 76, 1), k(";", 59, 1), k("'", 39, 1), k("Enter", 257, 2.25f)},
            {k("Shift", 340, 2.25f), k("Z", 90, 1), k("X", 88, 1), k("C", 67, 1), k("V", 86, 1), k("B", 66, 1), k("N", 78, 1), k("M", 77, 1), k(",", 44, 1),
                    k(".", 46, 1), k("/", 47, 1), k("Up", 265, 1), k("Shift", 344, 1.75f)},
            {k("Ctrl", 341, 1.5f), k("Alt", 342, 1.5f), k("Space", 32, 6), k("Alt", 346, 1.25f), k("Ctrl", 345, 1.75f), k("Left", 263, 1), k("Down", 264, 1), k("Right", 262, 1)},
    };
    private static final Key[] BUTTONS = {k("Left click", MOUSE, 1), k("Right click", MOUSE + 1, 1), k("Middle", MOUSE + 2, 1), k("Side back", MOUSE + 3, 1),
            k("Side forward", MOUSE + 4, 1)};

    private static Key k(String label, int code, float u) {
        return new Key(label, code, u);
    }

    private static Key gap(float u) {
        return new Key("", -1, u);
    }

    private final Rows rows = new Rows("keys.");
    private final Groups groups = new Groups();
    private Map<Integer, List<User>> used = Map.of();
    private int age;
    private String filter = "";
    @Nullable private Key picked;
    private boolean all;

    KeysPage(MenuScreen menu) {}

    @Override
    public String title() {
        return "Keyboard";
    }

    @Override
    public boolean back() {
        if (picked != null || !filter.isEmpty()) {
            picked = null;
            filter = "";
            return true;
        }
        return false;
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        float w = 190;
        Controls.textBox(g, "keys.filter", right - w, cy - 16, w, 32, filter, "Find a key", 40, Icon.SEARCH, v -> {
            filter = v;
            picked = null;
        }, null);
        return right - w;
    }

    private static int code(InputUtil.Type type, int code) {
        return type == InputUtil.Type.MOUSE ? MOUSE + code : code;
    }

    private static int code(KeyBinding kb) {
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(kb);
        return key.getCode() < 0 ? -1 : code(key.getCategory(), key.getCode());
    }

    /** The debug keys only work while F3 is held, so they share letters without harm. */
    private static boolean debug(KeyBinding kb) {
        return kb.getCategory() == KeyBinding.Category.DEBUG;
    }

    private void count() {
        Map<Integer, List<User>> out = new HashMap<>();
        Set<KeyBinding> own = new HashSet<>(Aqua.keybinds().aquaVanillaBinds());
        for (KeyBinding kb : MinecraftClient.getInstance().options.allKeys) {
            int c = code(kb);
            if (c >= 0 && !debug(kb)) {
                out.computeIfAbsent(c, i -> new ArrayList<>()).add(new User(Text.translatable(kb.getId()).getString(), own.contains(kb)));
            }
        }
        for (Module m : Aqua.modules().all()) {
            if (m.bind().isBound()) {
                out.computeIfAbsent(code(m.bind().type(), m.bind().code()), i -> new ArrayList<>()).add(new User(m.name(), true));
            }
        }
        used = out;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        if (age++ % 15 == 0) {
            count();
        }
        float a = g.alpha;
        float bw = Math.min(w, 860);
        float bx = x + (w - bw) / 2f;
        y = board(g, bx, y, bw, a) + 14;
        y = legend(g, bx, y, bw, a) + Groups.GAP;
        String q = filter.strip().toLowerCase(Locale.ROOT);
        boolean everything = all || !q.isEmpty() || picked != null;
        List<KeyBinding> aqua = new ArrayList<>();
        List<KeyBinding> game = new ArrayList<>();
        Set<KeyBinding> own = new HashSet<>(Aqua.keybinds().aquaVanillaBinds());
        for (KeyBinding kb : Aqua.keybinds().aquaVanillaBinds()) {
            if (shown(Text.translatable(kb.getId()).getString(), kb.getBoundKeyLocalizedText().getString(), code(kb), q)) {
                aqua.add(kb);
            }
        }
        for (KeyBinding kb : MinecraftClient.getInstance().options.allKeys) {
            if (!own.contains(kb) && !debug(kb) && shown(Text.translatable(kb.getId()).getString(), kb.getBoundKeyLocalizedText().getString(), code(kb), q)) {
                game.add(kb);
            }
        }
        List<Module> mods = new ArrayList<>();
        for (Module m : Aqua.modules().all()) {
            boolean bound = m.bind().isBound();
            if ((bound || everything && picked == null) && shown(m.name(), m.bind().display(), bound ? code(m.bind().type(), m.bind().code()) : -1, q)) {
                mods.add(m);
            }
        }
        if (!aqua.isEmpty()) {
            y = groups.draw(g, "aqua", "Aqua", bx, y, bw, (gg, px, py, pw) -> {
                for (KeyBinding kb : aqua) {
                    py = binding(gg, kb, px, py, pw);
                }
                return py;
            }) + Groups.GAP;
        }
        if (q.isEmpty() && picked == null) {
            String[] labels = {"With a key", "All"};
            float sw = Skin.segmentedWidth(labels);
            int n = Skin.segmented(g, "keys.all", bx + bw - sw, y + 6, sw, labels, all ? 1 : 0);
            all = n == 1;
        }
        if (!mods.isEmpty()) {
            y = groups.draw(g, "modules", "Module switches", bx, y, bw, (gg, px, py, pw) -> {
                for (Module m : mods) {
                    py = module(gg, m, px, py, pw);
                }
                return py;
            }) + Groups.GAP;
        } else if (q.isEmpty() && picked == null) {
            y = groups.draw(g, "nomodules", "Module switches", bx, y, bw, 16, (gg, px, py, pw) -> {
                Type.BODY.draw(gg.ctx, Type.BODY.fit("No module has a key yet. Middle-click a module to give it one.", pw), px, py,
                        Colors.withAlpha(Tokens.textSecondary(), gg.alpha));
                return py + 16;
            }) + Groups.GAP;
        }
        if (!game.isEmpty()) {
            y = groups.draw(g, "game", "Minecraft and other mods", bx, y, bw, (gg, px, py, pw) -> {
                for (KeyBinding kb : game) {
                    py = binding(gg, kb, px, py, pw);
                }
                return py;
            }) + Groups.GAP;
        }
        if (aqua.isEmpty() && mods.isEmpty() && game.isEmpty()) {
            Type.ROW.drawCentered(g.ctx, picked != null ? "Nothing uses " + picked.label : "Nothing matches “" + filter.strip() + "”", bx + bw / 2f, y + 30,
                    Colors.withAlpha(Tokens.textSecondary(), a));
            y += 70;
        }
        return y;
    }

    private boolean shown(String name, String key, int code, String q) {
        if (picked != null) {
            return code == picked.code;
        }
        return q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q) || key.toLowerCase(Locale.ROOT).equals(q);
    }

    // ------------------------------------------------------------------ the keyboard

    private float board(Gui g, float x, float y, float w, float a) {
        float pad = w < 520 ? 8 : 14;
        float gap = w < 520 ? 3 : 5;
        float unit = (w - pad * 2 + gap) / 15f;
        float kh = Math.max(24, Math.min(40, unit * 0.78f));
        float h = pad * 2 + 6 * (kh + gap) - gap + 10 + kh;
        Skin.group(g.ctx, x, y, w, h, a);
        float ky = y + pad;
        for (Key[] row : BOARD) {
            float kx = x + pad;
            for (Key k : row) {
                if (k.code >= 0) {
                    key(g, k, kx, ky, k.u * unit - gap, kh, a);
                }
                kx += k.u * unit;
            }
            ky += kh + gap;
        }
        ky += 10 - gap;
        float mw = (w - pad * 2 - gap * 4) / 5f;
        for (int i = 0; i < BUTTONS.length; i++) {
            key(g, BUTTONS[i], x + pad + i * (mw + gap), ky, mw, kh, a);
        }
        return y + h;
    }

    private void key(Gui g, Key k, float x, float y, float w, float h, float a) {
        DrawContext ctx = g.ctx;
        String id = "keys.board." + k.code;
        List<User> users = used.getOrDefault(k.code, List.of());
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        int tone = 0;
        if (users.size() > 1) {
            tone = CLASH;
        } else if (!users.isEmpty()) {
            tone = users.get(0).aqua ? Tokens.accent() : GAME;
        }
        float r = Math.min(8, h * 0.24f);
        Paint.fill(ctx, x, y + 1.5f, w, h, r, Colors.withAlpha(0xFF000000, 0.22f * a));
        Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(0xFFFFFFFF, (0.07f + 0.07f * hov) * a));
        if (tone != 0) {
            Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(tone, (tone == GAME ? 0.34f : 0.62f) * a), Colors.withAlpha(tone, (tone == GAME ? 0.24f : 0.46f) * a));
        }
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, 0.24f * a), Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
        if (picked != null && picked.code == k.code) {
            Paint.border(ctx, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1.8f, Colors.withAlpha(0xFFFFFFFF, 0.9f * a));
        }
        String label = k.label;
        Icon arrow = switch (k.code) {
            case GLFW.GLFW_KEY_LEFT -> Icon.CHEVRON_LEFT;
            case GLFW.GLFW_KEY_RIGHT -> Icon.CHEVRON_RIGHT;
            case GLFW.GLFW_KEY_DOWN -> Icon.CHEVRON_DOWN;
            default -> null;
        };
        int ink = Colors.withAlpha(users.isEmpty() ? Tokens.textSecondary() : 0xFFFFFFFF, a);
        if (arrow != null) {
            Paint.icon(ctx, arrow, x + w / 2f - 5, y + h / 2f - 5, 10, ink);
        } else {
            Type t = w < 30 ? Type.HINT : Type.BODY_MEDIUM;
            t.drawCentered(ctx, t.fit(label, w - 3), x + w / 2f, y + h / 2f, ink);
        }
        if (over) {
            StringBuilder sb = new StringBuilder(k.label);
            for (User u : users) {
                sb.append('\n').append(u.name);
            }
            if (users.isEmpty()) {
                sb.append("\nFree");
            }
            g.tooltip(sb.toString());
        }
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.05f);
            picked = picked != null && picked.code == k.code ? null : k;
            filter = "";
        }
    }

    private float legend(Gui g, float x, float y, float w, float a) {
        int clashes = 0;
        for (List<User> u : used.values()) {
            clashes += u.size() > 1 ? 1 : 0;
        }
        String[] names = {"Aqua", "Minecraft", clashes == 0 ? "Nothing shared" : clashes + " shared"};
        int[] tones = {Tokens.accent(), GAME, CLASH};
        float cx = x + 4;
        for (int i = 0; i < 3; i++) {
            Paint.circle(g.ctx, cx + 4, y + 8, 4, Colors.withAlpha(tones[i], a));
            cx += 14 + Type.BODY.drawMid(g.ctx, names[i], cx + 14, y + 8, Colors.withAlpha(Tokens.textSecondary(), a)) + 18;
        }
        String hint = picked != null ? "Showing " + picked.label : "Click a key to see what it does";
        if (cx + Type.BODY.width(hint) + 10 < x + w) {
            Type.BODY.drawRight(g.ctx, hint, x + w - 4, y + 8, Colors.withAlpha(Tokens.textMuted(), a));
        }
        return y + 16;
    }

    // ------------------------------------------------------------------ rows

    private float binding(Gui g, KeyBinding kb, float x, float y, float w) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<String> conf = Aqua.keybinds().conflicts(kb);
        conf.removeIf(n -> !clashes(code(kb), n));
        boolean changed = !KeyBindingHelper.getBoundKeyOf(kb).equals(kb.getDefaultKey());
        float b = rows.row(g, x, y, w, Text.translatable(kb.getId()).getString(), conf.isEmpty() ? null : "Also: " + String.join(", ", conf), changed, g.alpha);
        float kw = Controls.keyField(g, "keys.kv." + kb.getId(), x + w, b - Rows.ROW / 2f, kb.getBoundKeyLocalizedText().getString(), !kb.isUnbound(),
                !conf.isEmpty(), c -> {
                    if (!c.cancelled()) {
                        bind(mc, kb, c.cleared() ? InputUtil.UNKNOWN_KEY : c.type().createFromCode(c.code()));
                    }
                }, () -> bind(mc, kb, InputUtil.UNKNOWN_KEY));
        if (changed && Controls.iconButton(g, "keys.kvr." + kb.getId(), x + w - kw - 34, b - Rows.ROW / 2f - 13, 26, Icon.RESET,
                "Back to " + kb.getDefaultKey().getLocalizedText().getString())) {
            bind(mc, kb, kb.getDefaultKey());
        }
        return b;
    }

    /** Leaves out the F3 keys, which the general check also counts. */
    private boolean clashes(int code, String name) {
        for (User u : used.getOrDefault(code, List.of())) {
            if (u.name.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private void bind(MinecraftClient mc, KeyBinding kb, InputUtil.Key key) {
        kb.setBoundKey(key);
        KeyBinding.updateKeysByCode();
        mc.options.write();
        age = 0;
    }

    private float module(Gui g, Module m, float x, float y, float w) {
        List<String> conf = m.bind().isBound() ? Aqua.keybinds().conflicts(m.bind(), m) : List.of();
        if (!conf.isEmpty()) {
            conf.removeIf(n -> !clashes(code(m.bind().type(), m.bind().code()), n));
        }
        Tab t = Tab.of(m.category());
        float b = rows.row(g, x + 38, y, w - 38, m.name(), conf.isEmpty() ? null : "Also: " + String.join(", ", conf), false, g.alpha);
        Skin.moduleTile(g.ctx, Catalog.icon(m), x, b - Rows.ROW / 2f - 13, 26, t != null ? t.top : Tokens.accent(), t != null ? t.bottom : Tokens.accent(),
                m.isEnabled() ? 1 : 0, g.alpha);
        Controls.moduleKey(g, "keys.km." + m.id(), x + w, b - Rows.ROW / 2f, m);
        return b;
    }
}
