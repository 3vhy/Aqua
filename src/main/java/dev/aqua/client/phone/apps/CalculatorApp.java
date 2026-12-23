package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.ui.Digits;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/** A calculator with the usual rules (times before plus), plus stacks for block counts. */
public final class CalculatorApp extends UiApp {
    private static final MathContext MC = new MathContext(16, RoundingMode.HALF_UP);
    private static final String[] KEYS = {"C", "+/-", "%", "÷", "7", "8", "9", "×", "4", "5", "6", "-", "1", "2", "3", "+", "S", "0", ".", "="};

    private String entry = "0";
    private String shownSum = "";
    private BigDecimal add = BigDecimal.ZERO, product;
    private char addOp = '+', mulOp;
    private boolean fresh = true, error, waiting;

    public CalculatorApp() {
        super("calculator", "Calculator", Icon.GRID, 0xFF3A3A40, 0xFF161619);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x4A4A51, a), Colors.withAlpha(0x1D1D20, a));
        R2D.round(c, x + s * 0.20f, y + s * 0.18f, s * 0.60f, s * 0.16f, s * 0.05f, Colors.withAlpha(0xD9F0DC, a));
        for (int i = 0; i < 9; i++) {
            R2D.circle(c, x + s * (0.27f + (i % 3) * 0.23f), y + s * (0.47f + (i / 3) * 0.16f), s * 0.063f, Colors.withAlpha(i % 3 == 2 ? 0xFF9F0A : 0xE6E6EA, a));
        }
    }

    @Override
    public boolean lightBackground() {
        return false;
    }

    private BigDecimal value() {
        try {
            return new BigDecimal(entry.endsWith(".") ? entry.substring(0, entry.length() - 1) : entry);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static String show(BigDecimal v) {
        BigDecimal r = v.round(new MathContext(10, RoundingMode.HALF_UP)).stripTrailingZeros();
        if (r.signum() == 0) {
            return "0";
        }
        if (r.precision() - r.scale() > 12 || r.scale() > 12) {
            return String.format(Locale.ROOT, "%.5e", r).replaceAll("\\.?0+e", "e").replace("e+0", "e").replace("e+", "e").replace("e-0", "e-");
        }
        return r.toPlainString();
    }

    private static String grouped(String s) {
        int dot = s.indexOf('.'), end = dot < 0 ? s.length() : dot, from = s.startsWith("-") ? 1 : 0;
        if (s.indexOf('e') >= 0) {
            return s;
        }
        StringBuilder b = new StringBuilder(s);
        for (int i = end - 3; i > from; i -= 3) {
            b.insert(i, ',');
        }
        return b.toString();
    }

    private void clear() {
        entry = "0";
        shownSum = "";
        add = BigDecimal.ZERO;
        product = null;
        addOp = '+';
        fresh = true;
        error = waiting = false;
    }

    private BigDecimal mul(BigDecimal v) {
        if (product == null) {
            return v;
        }
        if (mulOp == '÷') {
            if (v.signum() == 0) {
                throw new ArithmeticException();
            }
            return product.divide(v, MC);
        }
        return product.multiply(v, MC);
    }

    void press(String k) {
        if (error && !k.equals("C")) {
            clear();
        }
        try {
            switch (k) {
                case "C" -> clear();
                case "+/-" -> {
                    if (!entry.equals("0")) {
                        entry = entry.startsWith("-") ? entry.substring(1) : "-" + entry;
                    }
                }
                case "%" -> {
                    entry = show(value().divide(BigDecimal.valueOf(100), MC));
                    fresh = true;
                }
                case "+", "-", "×", "÷" -> {
                    if (waiting) {
                        shownSum = shownSum.isEmpty() ? "" : shownSum.substring(0, shownSum.length() - 2) + k + " ";
                        // Only the sign changes.
                        if (product != null && (k.equals("+") || k.equals("-"))) {
                            add = addOp == '-' ? add.subtract(product, MC) : add.add(product, MC);
                            product = null;
                        } else if (product == null && (k.equals("×") || k.equals("÷"))) {
                            product = add;
                            add = BigDecimal.ZERO;
                            addOp = '+';
                        }
                        set(k);
                        return;
                    }
                    shownSum += grouped(entry) + " " + k + " ";
                    BigDecimal v = mul(value());
                    if (k.equals("×") || k.equals("÷")) {
                        product = v;
                    } else {
                        add = addOp == '-' ? add.subtract(v, MC) : add.add(v, MC);
                        product = null;
                        entry = show(add);
                    }
                    set(k);
                    fresh = waiting = true;
                }
                case "=" -> {
                    if (shownSum.isEmpty()) {
                        return;
                    }
                    BigDecimal v = mul(value());
                    v = addOp == '-' ? add.subtract(v, MC) : add.add(v, MC);
                    String sum = shownSum + grouped(entry) + " =";
                    clear();
                    entry = show(v);
                    last = sum;
                }
                case "." -> {
                    begin();
                    if (!entry.contains(".")) {
                        entry += ".";
                    }
                }
                default -> {
                    begin();
                    if (entry.replaceAll("[^0-9]", "").length() < 12) {
                        entry = entry.equals("0") ? k : entry + k;
                    }
                }
            }
        } catch (ArithmeticException e) {
            clear();
            error = true;
        }
    }

    private String last = "";

    private void set(String k) {
        if (k.equals("×") || k.equals("÷")) {
            mulOp = k.charAt(0);
        } else {
            addOp = k.charAt(0);
        }
    }

    private void begin() {
        if (fresh) {
            entry = "0";
            fresh = false;
            last = "";
        }
        waiting = false;
    }

    public String shown() {
        return error ? "Not possible" : grouped(entry);
    }

    @Override
    protected void draw(Ui u) {
        u.palette(true);
        u.fill(0xFF000000);
        float cw = Math.min(460, u.w - 28), gap = 11, x = (u.w - cw) / 2, avail = u.h - u.top - u.bottom - 130;
        float bw = (cw - gap * 3) / 4, bh = Math.min(bw, (avail - gap * 4) / 5), y = u.h - u.bottom - 8 - bh * 5 - gap * 4;
        String s = shown();
        float size = 78;
        while (!error && size > 30 && Digits.width(s.replace('÷', ' '), size, false) > cw - 16) {
            size -= 8;
        }
        if (error) {
            u.right(s, x + cw - 8, y - 48, 40, Ui.R, 0xFFFFFFFF);
        } else {
            Digits.draw(u.ctx, s, x + cw - 8 - Digits.width(s, size, false), y - 52, size, false, 0xFFFFFFFF);
        }
        String sum = shownSum.isEmpty() ? last : shownSum;
        u.right(sum.length() > 40 ? "…" + sum.substring(sum.length() - 38) : sum, x + cw - 10, y - 104, 18, Ui.R, 0xFF8E8E93);
        BigDecimal v = value();
        if (!error && v.signum() > 0 && v.stripTrailingZeros().scale() <= 0 && v.compareTo(BigDecimal.valueOf(64)) >= 0 && v.compareTo(BigDecimal.valueOf(100_000_000)) < 0) {
            long n = v.longValue(), box = 27 * 64;
            String st = n >= box ? n / box + " shulker boxes + " + n % box / 64 + " stacks + " + n % 64 : n / 64 + " stacks + " + n % 64;
            u.right(st, x + cw - 10, y - 14, 13.5f, Ui.M, 0xFFFF9F0A);
        }
        for (int i = 0; i < KEYS.length; i++) {
            String k = KEYS[i];
            float bx = x + (i % 4) * (bw + gap), by = y + (i / 4) * (bh + gap);
            boolean op = i % 4 == 3, top = i < 3, stack = k.equals("S");
            int color = op ? 0xFFFF9F0A : top || stack ? 0xFF5C5C62 : 0xFF2C2C30;
            boolean down = u.tap("calc" + k, bx, by, bw, bh, () -> {
                UiSounds.click(1.3f);
                if (stack) {
                    for (String q : new String[]{"×", "6", "4", "="}) {
                        press(q);
                    }
                } else {
                    press(k);
                }
            });
            boolean on = waiting && op && !k.equals("=") && k.charAt(0) == (product != null ? mulOp : addOp);
            float p = u.anim("cd" + i, down);
            R2D.round(u.ctx, bx, by, bw, bh, Math.min(bw, bh) / 2, on ? 0xFFFFFFFF : Colors.lerp(color, 0xFFFFFFFF, 0.3f * p + (u.over(bx, by, bw, bh) ? 0.08f : 0)));
            int ink = on ? 0xFFFF9F0A : 0xFFFFFFFF;
            float cx = bx + bw / 2, cy = by + bh / 2;
            if (stack) {
                u.center("×64", cx, cy, 21, Ui.M, ink);
            } else if (k.length() == 1 && Character.isDigit(k.charAt(0))) {
                u.center(k, cx, cy, 32, Ui.R, ink);
            } else if ("+-×÷=".contains(k)) {
                sign(u, k, cx, cy, Math.min(bw, bh) * 0.15f, ink);
            } else {
                u.center(k, cx, cy, k.equals("+/-") ? 21 : k.equals(".") ? 32 : 26, Ui.M, ink);
            }
        }
    }

    private static void sign(Ui u, String k, float x, float y, float r, int c) {
        float t = 3;
        switch (k) {
            case "+" -> {
                R2D.line(u.ctx, x - r, y, x + r, y, t, c);
                R2D.line(u.ctx, x, y - r, x, y + r, t, c);
            }
            case "-" -> R2D.line(u.ctx, x - r, y, x + r, y, t, c);
            case "×" -> {
                R2D.line(u.ctx, x - r * 0.8f, y - r * 0.8f, x + r * 0.8f, y + r * 0.8f, t, c);
                R2D.line(u.ctx, x + r * 0.8f, y - r * 0.8f, x - r * 0.8f, y + r * 0.8f, t, c);
            }
            case "÷" -> {
                R2D.line(u.ctx, x - r, y, x + r, y, t, c);
                R2D.circle(u.ctx, x, y - r * 0.8f, 2.4f, c);
                R2D.circle(u.ctx, x, y + r * 0.8f, 2.4f, c);
            }
            default -> {
                R2D.line(u.ctx, x - r, y - r * 0.45f, x + r, y - r * 0.45f, t, c);
                R2D.line(u.ctx, x - r, y + r * 0.45f, x + r, y + r * 0.45f, t, c);
            }
        }
    }

    @Override
    public boolean typing() {
        return true;
    }

    @Override
    public boolean key(KeyInput in) {
        switch (in.key()) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> press("=");
            case GLFW.GLFW_KEY_DELETE -> press("C");
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (!fresh && !error) {
                    entry = entry.length() <= 1 || entry.length() == 2 && entry.startsWith("-") ? "0" : entry.substring(0, entry.length() - 1);
                }
            }
            case GLFW.GLFW_KEY_C -> {
                if ((in.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) == 0) {
                    return false;
                }
                MinecraftClient.getInstance().keyboard.setClipboard(entry);
                ui.toast("Copied");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean character(CharInput in) {
        String c = in.asString();
        String k = switch (c) {
            case "*", "x" -> "×";
            case "/", ":" -> "÷";
            case "," -> ".";
            case "c", "C" -> "C";
            default -> c;
        };
        if (k.length() == 1 && ("0123456789.+-×÷=%C".contains(k))) {
            press(k);
            return true;
        }
        return false;
    }
}
