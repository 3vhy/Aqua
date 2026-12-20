package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.qol.TpMacro;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The TP Macro sheet's own panel: a status card with the countdown to the next command, and (with
 * Multi-target on) the target list. Each player row has its own switch, a status chip, how many
 * requests went out, and edit and remove buttons; new names go in the field at the bottom. Rows
 * fade in and glide into place when one above them is removed.
 */
final class TpPanel {
    private TpPanel() {}

    static final float ROW_H = 40;
    private static final int WARN = 0xFFFFB547;

    /** The name being renamed, or null. */
    @Nullable
    static String editing;
    private static String editDraft = "";
    private static String addDraft = "";

    static float render(Gui g, String pre, float x, float y, float w, float a) {
        TpMacro m = Aqua.modules().get(TpMacro.class);
        if (m == null) {
            return y;
        }
        y = status(g, m, pre, x, y, w, a);
        y = commandChoice(g, m, pre, x, y, w, a);
        if (m.multi().on()) {
            y = targets(g, m, pre, x, y + 6, w, a);
        }
        return y;
    }

    // ------------------------------------------------------------------ status card

    private static float status(Gui g, TpMacro m, String pre, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        y += 4;
        Paint.sectionLabel(ctx, "Status", x, y + 8, a);
        y += 24;
        float ch = 92;
        boolean stopped = m.isEnabled() && m.stopReason() != null;
        boolean done = m.isEnabled() && m.allDone();
        boolean live = m.isEnabled() && !stopped && !m.paused();
        Paint.fill(ctx, x, y, w, ch, 14, Colors.withAlpha(0xFFFFFFFF, 0.04f * a));
        Paint.border(ctx, x, y, w, ch, 14, 1f, Colors.withAlpha(stopped ? Tokens.DANGER : 0xFFFFFFFF, (stopped ? 0.45f : 0.07f) * a));
        // Icon bubble, pulsing gently while it runs.
        float ic = 42;
        float icx = x + 14 + ic / 2f;
        float icy = y + 14 + ic / 2f;
        float pulse = live ? 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 380.0) : 0f;
        int tone = stopped ? Tokens.DANGER : done ? Tokens.SUCCESS : Tokens.accent();
        Paint.circle(ctx, icx, icy, ic / 2f + 3 * pulse, Colors.withAlpha(tone, (0.10f + 0.08f * pulse) * a));
        Paint.circle(ctx, icx, icy, ic / 2f - 4, Colors.withAlpha(tone, 0.22f * a));
        Paint.icon(ctx, stopped ? Icon.INFO : done ? Icon.CHECK : m.paused() ? Icon.PAUSE : Icon.COMMAND, icx - 9, icy - 9, 18,
                Colors.withAlpha(m.isEnabled() ? tone : Tokens.textMuted(), a));
        float tx = x + 14 + ic + 14;
        float bw = 30;
        float tw = x + w - 14 - bw - 10 - tx;
        String line = m.statusLine();
        Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(line, tw), tx, y + 13,
                Colors.withAlpha(stopped ? Tokens.DANGER : Tokens.textPrimary(), a));
        if (g.hover(tx, y + 10, tw, 24) && Type.CARD_TITLE.width(line) > tw) {
            g.tooltip(line);
        }
        Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(summary(m), tw), tx, y + 35, Colors.withAlpha(Tokens.textMuted(), a));
        if (Controls.iconButton(g, pre + "restart", x + w - 14 - bw, y + 14, bw, Icon.RESET,
                "Start over: forget this run's answers and counts")) {
            m.restart();
            Aqua.notifications().info(m.name(), "Started over");
        }
        // The countdown bar, smoothed so it never jumps.
        float target = dev.aqua.client.hud.TpCountdown.wanted(m) || live && m.msUntilNext() >= 0 && !done && !m.activeNames().isEmpty()
                ? m.progress() : 0f;
        float p = g.spring(pre + "bar", target, Motion.FADE).target(target).get01();
        if (m.msUntilNext() >= 0 && m.progress() < 0.05f) {
            // A new wait began: start the bar from empty instead of sliding back.
            g.spring(pre + "bar", target, Motion.FADE).snap(target);
            p = target;
        }
        float bx = x + 14;
        float by = y + ch - 14;
        float barW = w - 28;
        Paint.fill(ctx, bx, by, barW, 4, 2, Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
        if (p > 0.002f) {
            Paint.gradientH(ctx, bx, by, Math.max(4, barW * p), 4, 2, Colors.withAlpha(Tokens.gradientStart(), a),
                    Colors.withAlpha(Tokens.gradientEnd(), a));
        }
        String cmd = m.command().get().displayName() + "  ·  every " + m.delay().format()
                + (m.spamFactor() > 1f ? " (slowed ×" + (int) m.spamFactor() + ")" : "");
        Type.HINT.draw(ctx, Type.HINT.fit(cmd, x + w - 14 - tx), tx, y + 55, Colors.withAlpha(Tokens.textMuted(), a));
        return y + ch + 10;
    }

    // ------------------------------------------------------------------ command

    /**
     * The command as three buttons side by side (/tp, /tpa, /tpahere), the chosen one lit, so the
     * choice is always in view and one stray click cannot step it to another command.
     */
    private static float commandChoice(Gui g, TpMacro m, String pre, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        float h = 34;
        float cy = y + h / 2f;
        Type.BODY_MEDIUM.drawMid(ctx, "Command", x, cy, Colors.withAlpha(Tokens.textPrimary(), a));
        TpMacro.CommandType[] all = TpMacro.CommandType.values();
        float segW = Math.min(92, (w * 0.62f) / all.length);
        float tw = segW * all.length;
        float sx = x + w - tw;
        Paint.fill(ctx, sx, y, tw, h, h / 2f, Colors.withAlpha(0xFF000000, 0.25f * a));
        Paint.border(ctx, sx, y, tw, h, h / 2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
        int sel = m.command().get().ordinal();
        // The lit pill glides to the chosen command.
        float px = g.spring(pre + "cmd#x", sx + sel * segW, Motion.SNAPPY).target(sx + sel * segW).get();
        Paint.accentPill(ctx, px + 3, y + 3, segW - 6, h - 6, 0.6f, a);
        for (int i = 0; i < all.length; i++) {
            float bx = sx + i * segW;
            boolean over = g.hover(bx, y, segW, h);
            float hov = g.hoverFade(pre + "cmd." + i, over);
            int col = i == sel ? 0xFFFFFFFF : Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), hov);
            Type.BODY_MEDIUM.drawCentered(ctx, all[i].displayName(), bx + segW / 2f, cy, Colors.withAlpha(col, a));
            if (g.click(bx, y, segW, h) && i != sel) {
                m.command().set(all[i]);
                UiSounds.click(1.05f);
            }
        }
        String hint = switch (m.command().get()) {
            case TP -> "Teleports you to them (needs operator rights)";
            case TPA -> "Asks to teleport you to them";
            case TPAHERE -> "Asks them to teleport to you";
        };
        Type.HINT.draw(ctx, Type.HINT.fit(hint, w), x, y + h + 6, Colors.withAlpha(Tokens.textMuted(), a));
        return y + h + 28;
    }

    private static String summary(TpMacro m) {
        Map<TpMacro.Status, Integer> c = m.counts();
        int targets = m.activeNames().size();
        if (targets == 0) {
            return m.multi().on() ? "No players switched on in the list" : "No player yet";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(m.totalSent()).append(" sent");
        int acc = c.getOrDefault(TpMacro.Status.ACCEPTED, 0);
        int dec = c.getOrDefault(TpMacro.Status.DECLINED, 0) + c.getOrDefault(TpMacro.Status.BLOCKED, 0);
        int wait = c.getOrDefault(TpMacro.Status.SENT, 0);
        if (acc > 0) {
            sb.append(" · ").append(acc).append(" accepted");
        }
        if (dec > 0) {
            sb.append(" · ").append(dec).append(" declined");
        }
        if (wait > 0) {
            sb.append(" · ").append(wait).append(" waiting");
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ target list

    private static float targets(Gui g, TpMacro m, String pre, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        List<Map.Entry<String, Boolean>> entries = m.entries();
        int on = 0;
        for (var e : entries) {
            if (e.getValue()) {
                on++;
            }
        }
        Paint.sectionLabel(ctx, "Targets", x, y + 8, a);
        Type.HINT.drawRight(ctx, entries.isEmpty() ? "Empty" : on + " of " + entries.size() + " on", x + w, y + 8,
                Colors.withAlpha(Tokens.textMuted(), a));
        y += 24;
        if (entries.isEmpty()) {
            float eh = 54;
            Paint.fill(ctx, x, y, w, eh, 12, Colors.withAlpha(0xFFFFFFFF, 0.025f * a));
            Paint.border(ctx, x, y, w, eh, 12, 1f, Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
            Paint.icon(ctx, Icon.USER, x + 16, y + eh / 2f - 8, 16, Colors.withAlpha(Tokens.textMuted(), a));
            Type.BODY_MEDIUM.draw(ctx, "No players yet", x + 42, y + 12, Colors.withAlpha(Tokens.textSecondary(), a));
            Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit("Add the people who agreed to get your requests", w - 60), x + 42, y + 29,
                    Colors.withAlpha(Tokens.textMuted(), a));
            y += eh + 10;
        }
        String remove = null;
        String[] toggle = null;
        String[] rename = null;
        boolean editSeen = false;
        for (int i = 0; i < entries.size(); i++) {
            String name = entries.get(i).getKey();
            boolean enabled = entries.get(i).getValue();
            String k = pre + "row." + name.toLowerCase(Locale.ROOT);
            // Glide to the row's place; fade and slide in the first time it is seen.
            float ry = g.spring(k + "#y", y, Motion.SNAPPY).target(y).get();
            float in = g.spring(k + "#in", 0f, Motion.FADE).target(1f).get01();
            float ra = a * in;
            float rx = x + (1f - in) * 14f;
            boolean over = g.hover(rx, ry, w, ROW_H);
            float hov = g.hoverFade(k, over);
            Paint.fill(ctx, rx, ry, w, ROW_H, 11, Colors.withAlpha(0xFFFFFFFF, (0.035f + 0.03f * hov) * ra));
            if (enabled && m.isEnabled() && name.equalsIgnoreCase(m.nextName() == null ? "" : m.nextName()) && m.msUntilNext() >= 0) {
                Paint.border(ctx, rx, ry, w, ROW_H, 11, 1f, Colors.withAlpha(Tokens.accent(), 0.55f * ra));
            }
            float cy = ry + ROW_H / 2f;
            float savedAlpha = g.alpha;
            g.alpha = ra;
            boolean nv = Controls.toggle(g, k + ".on", rx + 10, cy - Tokens.TOGGLE_H / 2f, enabled);
            if (nv != enabled) {
                toggle = new String[]{name, String.valueOf(nv)};
            }
            float nx = rx + 10 + Tokens.TOGGLE_W + 12;
            float btn = 26;
            float rightEdge = rx + w - 8;
            float delX = rightEdge - btn;
            float editX = delX - btn - 6;
            boolean isEditing = name.equals(editing);
            if (isEditing) {
                editSeen = true;
                String fid = pre + "edit";
                float fw = editX - 8 - nx;
                boolean[] submit = {false};
                Controls.textBox(g, fid, nx, cy - 14, fw, 28, editDraft, "Player name", 17, null, v -> editDraft = v, v -> {
                    editDraft = v;
                    submit[0] = true;
                });
                if (Controls.iconButton(g, k + ".save", editX, cy - btn / 2f, btn, Icon.CHECK, "Save")) {
                    submit[0] = true;
                }
                if (submit[0]) {
                    rename = new String[]{name, editDraft};
                }
            } else {
                // Status chip and count, right-aligned before the buttons.
                TpMacro.Target t = m.peekTarget(name);
                TpMacro.Status st = !enabled ? TpMacro.Status.OFF : t == null ? null : t.status;
                String chip = st == null ? (m.isEnabled() ? "Queued" : "Ready")
                        : st == TpMacro.Status.LIMIT && !m.repeat().on() ? "No answer" : st.label;
                int col = chipColor(st);
                float chw = Type.HINT.width(chip) + 18;
                int sent = t == null ? 0 : t.sent;
                String count = m.unlimited() ? sent + " sent" : sent + "/" + m.limit();
                float cw = Type.HINT.width(count);
                float countX = editX - 10 - cw;
                float chx = countX - 10 - chw;
                Type.HINT.drawMid(ctx, count, countX, cy, Colors.withAlpha(Tokens.textMuted(), ra));
                Paint.fill(ctx, chx, cy - 10, chw, 20, 10, Colors.withAlpha(col, 0.16f * ra));
                Paint.circle(ctx, chx + 8, cy, 2.4f, Colors.withAlpha(col, ra));
                Type.HINT.drawMid(ctx, chip, chx + 13, cy, Colors.withAlpha(Colors.lerp(col, 0xFFFFFFFF, 0.35f), ra));
                Type.BODY_MEDIUM.drawMid(ctx, Type.BODY_MEDIUM.fit(name, chx - 10 - nx), nx, cy,
                        Colors.withAlpha(enabled ? Tokens.textPrimary() : Tokens.textMuted(), ra));
                if (Controls.iconButton(g, k + ".edit", editX, cy - btn / 2f, btn, Icon.EDIT, "Rename")) {
                    editing = name;
                    editDraft = name;
                    g.setText(pre + "edit", name);
                    g.focus(pre + "edit");
                }
            }
            if (Controls.iconButton(g, k + ".del", delX, cy - btn / 2f, btn, Icon.TRASH, "Remove")) {
                remove = name;
            }
            g.alpha = savedAlpha;
            y += ROW_H + 6;
        }
        if (!editSeen) {
            editing = null;
        }
        if (toggle != null) {
            m.setTargetEnabled(toggle[0], Boolean.parseBoolean(toggle[1]));
        }
        if (remove != null) {
            m.removeTarget(remove);
            if (remove.equals(editing)) {
                editing = null;
            }
            UiSounds.click(0.85f);
        }
        if (rename != null) {
            String to = rename[1].strip();
            if (!to.equals(rename[0])) {
                String problem = !TpMacro.validName(to) ? "\"" + to + "\" is not a Minecraft name"
                        : m.hasTarget(to) && !to.equalsIgnoreCase(rename[0]) ? to + " is already in the list" : null;
                if (problem != null) {
                    Aqua.notifications().warn("Target list", problem);
                } else if (m.renameTarget(rename[0], to)) {
                    editing = null;
                }
            } else {
                editing = null;
            }
        }
        // Add a name.
        String fid = pre + "add";
        float addW = 74;
        boolean[] submit = {false};
        Controls.textBox(g, fid, x, y + 2, w - addW - 8, 34, addDraft, "Add a player name", 17, Icon.PLUS, v -> addDraft = v, v -> {
            addDraft = v;
            submit[0] = true;
        });
        if (Controls.button(g, fid + ".btn", x + w - addW, y + 2, addW, 34, "Add", null, Controls.Style.ACCENT)) {
            submit[0] = true;
        }
        if (submit[0]) {
            String problem = m.addProblem(addDraft);
            if (problem == null) {
                m.addTarget(addDraft);
                addDraft = "";
                g.setText(fid, "");
                UiSounds.click(1.1f);
            } else {
                Aqua.notifications().warn("Target list", problem);
            }
        }
        y += 44;
        Type.HINT.draw(ctx, Type.HINT.fit("Only add players who agreed. Names are kept between restarts.", w), x, y,
                Colors.withAlpha(Tokens.textMuted(), a));
        return y + 18;
    }

    private static int chipColor(@Nullable TpMacro.Status s) {
        if (s == null) {
            return Tokens.textMuted();
        }
        return switch (s) {
            case ACCEPTED -> Tokens.SUCCESS;
            case DECLINED, BLOCKED -> Tokens.DANGER;
            case SENT -> Tokens.accent();
            case OFFLINE -> WARN;
            default -> Tokens.textMuted();
        };
    }
}
