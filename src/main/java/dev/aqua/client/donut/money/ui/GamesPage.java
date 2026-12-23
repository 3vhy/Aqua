package dev.aqua.client.donut.money.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.donut.money.GamblingTable;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.fx.MoneySound;
import dev.aqua.client.donut.money.gamble.Fair;
import dev.aqua.client.donut.money.gamble.Game;
import dev.aqua.client.donut.money.gamble.GameArt;
import dev.aqua.client.donut.money.gamble.Table;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The table: pick a game, see the odds, play, and check afterwards that nothing was changed. */
final class GamesPage implements MoneyScreen.Page {
    private static final String[] MODES = {"Practice", "Real wagers"};
    private static final String[] NAMES = {"Coin flip", "Two dice", "Wheel"};
    private static final long[] STAKES = {100, 500, 1000, 2500};
    private Game game = Game.COIN;
    private int pick;
    private long stake = 100;
    /** The round on the table and when it began. */
    @Nullable private Table.Round round;
    private long began;
    private boolean told = true;
    @Nullable private Table.Bet chosen;
    private String name = "", amount = "";
    private boolean fair;
    @Nullable private Fair checkedFor;
    private int[] checked = {0, 0};

    private static String times(int hundredths) {
        return String.format(Locale.ROOT, "%d.%02dx", hundredths / 100, hundredths % 100);
    }

    private static String chance(double c) {
        return String.format(Locale.ROOT, c == Math.rint(c) ? "%.0f%%" : "%.1f%%", c);
    }

    private float since() {
        return round == null || Aqua.ui().reducedMotion.on() ? 99 : (System.nanoTime() - began) / 1e9f;
    }

    private void start(@Nullable Table.Round r, GamblingTable m) {
        if (r == null) {
            return;
        }
        round = r;
        began = System.nanoTime();
        told = false;
        if (m.sound.on()) {
            (r.game() == Game.COIN ? MoneySound.FLIP : MoneySound.REEL).ui(1f);
        }
    }

    @Override
    public void draw(Kit k, float x, float y, float w, float h) {
        GamblingTable m = Aqua.module(GamblingTable.class);
        if (m == null) {
            return;
        }
        boolean practice = m.practice.on(), rolling = since() < GameArt.SECONDS;
        if (!rolling && !told && round != null) {
            told = true;
            if (m.sound.on()) {
                (round.won() ? MoneySound.WIN : MoneySound.LOSE).ui(1f);
            }
        }
        int mode = k.segments("ga.mode", MODES, practice ? 0 : 1, x, y, 250, 36);
        if (mode != (practice ? 0 : 1) && !rolling) {
            m.practice.set(mode == 0);
            practice = mode == 0;
            round = null;
            chosen = null;
        }
        int g = k.segments("ga.game", NAMES, game.ordinal(), x + w - 330, y, 330, 36);
        if (g != game.ordinal() && !rolling) {
            game = Game.values()[g];
            pick = 0;
            round = null;
        }
        float cy = y + 48, lw = w * 0.52f, foot = 66, stage = h - 48 - foot - 12;

        if (round != null && round.practice() != practice && !rolling) {
            // Switched in the settings: a result never stands under the wrong label.
            round = null;
        }

        // The stage.
        k.group(x, cy, lw, stage);
        float art = Math.min(lw - 40, stage - 112);
        Paint.radial(k.ctx, x + lw / 2f, cy + 24 + art / 2f, art * 0.62f, 0x26BFE0FF);
        int rest = game == Game.COIN ? 0 : game == Game.DICE ? 34 : 0;
        boolean wheel = game == Game.WHEEL;
        // The wheel fills its square, so it is a little smaller and lower, clear of the practice label.
        GameArt.draw(k.ctx, game, round != null ? round.result() : rest, since(), x + lw / 2f, cy + (wheel ? 30 : 24) + art / 2f, wheel ? art * 0.92f : art);
        float ry = cy + stage - 60;
        if (round == null) {
            k.textCentre(practice ? "Practice with play chips" : "Pick a wager to play", x + lw / 2f, ry, 20, Weight.BOLD, Kit.TEXT);
            k.textCentre(practice ? "Not real money. Nothing is sent or paid." : "Results decide who wins. Paying is always your click.", x + lw / 2f, ry + 28, 13.5f, Weight.REGULAR, Kit.SOFT);
        } else if (rolling) {
            k.textCentre(round.player().equals("You") ? "Your pick: " + game.picks[round.pick()] : round.player() + " picked " + game.picks[round.pick()], x + lw / 2f, ry + 12, 16, Weight.SEMIBOLD, Kit.SOFT);
        } else {
            boolean won = round.won();
            k.textCentre(game.describe(round.result()), x + lw / 2f, ry - 2, 26, Weight.BOLD, Kit.TEXT);
            String unit = round.practice() ? " chips" : "", got = round.practice() ? String.format(Locale.ROOT, "%,d", won ? round.payout() : round.stake()) : Money.brief(won ? round.payout() : round.stake());
            k.textCentre((round.player().equals("You") ? "You " : round.player() + " ") + (won ? "won " : "lost ") + got + unit, x + lw / 2f, ry + 29, 16, Weight.SEMIBOLD, won ? 0xFF8FF0BF : Kit.SOFT);
        }
        if (practice) {
            float bw = Kit.width("Practice. Not real money", 12.5f, Weight.SEMIBOLD) + 24;
            Paint.fill(k.ctx, x + 12, cy + 12, bw, 26, 13, 0x33FFC772);
            k.textCentre("Practice. Not real money", x + 12 + bw / 2f, cy + 25, 12.5f, Weight.SEMIBOLD, 0xFFFFDDA6);
        }

        // Picks with their odds, then the wager.
        float rx = x + lw + 14, rw = w - lw - 14, px = rx, pw = (rw - (game.picks.length - 1) * 8) / game.picks.length;
        for (int i = 0; i < game.picks.length; i++) {
            if (k.chip("ga.pick." + i, "", px, cy, pw, 72, pick == i) && !rolling) {
                pick = i;
            }
            k.textCentre(game.picks[i], px + pw / 2f, cy + 18, 14.5f, Weight.BOLD, Kit.TEXT);
            k.textCentre("Pays " + times(game.pays(i, m.edge.d())), px + pw / 2f, cy + 38, 13, Weight.SEMIBOLD, 0xFFE3E9F2);
            k.textCentre(chance(game.chance(i)) + " chance", px + pw / 2f, cy + 56, 12.5f, Weight.REGULAR, 0xFFCBD4E0);
            px += pw + 8;
        }
        float ty = cy + 84, th = stage - 84;
        if (fair) {
            fairness(k, rx, ty, rw, th, rolling);
        } else if (practice) {
            practice(k, m, rx, ty, rw, th, rolling);
        } else {
            wagers(k, m, rx, ty, rw, th, rolling);
        }

        // The fingerprint is always in sight, before any round is played.
        float fy = y + h - foot;
        k.group(x, fy, w, foot - 22);
        Fair f = Table.fair();
        k.text("Fingerprint", x + 16, fy + 22, 13.5f, Weight.SEMIBOLD, Kit.TEXT);
        k.fit(f.fingerprint, x + 100, fy + 22, w - 100 - 216, 13.5f, Weight.REGULAR, Kit.SOFT);
        if (k.button("ga.copy", "Copy", Icon.COPY, x + w - 208, fy + 6, 86, 32, Kit.Style.QUIET, true)) {
            MinecraftClient.getInstance().keyboard.setClipboard("SHA-256 " + f.fingerprint + ", seed " + Table.seed() + ", from round " + (f.rounds + 1));
        }
        if (k.button("ga.fair", fair ? "Close" : "Check", fair ? Icon.CLOSE : Icon.SHIELD, x + w - 114, fy + 6, 100, 32, Kit.Style.PLAIN, true)) {
            fair = !fair;
        }
        k.fit("The host keeps " + m.edge.format() + " on average. Many servers have rules about gambling: check yours first. Paying is always your click.",
                x + 2, y + h - 8, w, 12.5f, Weight.REGULAR, Kit.FAINT);
    }

    private void practice(Kit k, GamblingTable m, float x, float y, float w, float h, boolean rolling) {
        k.group(x, y, w, h);
        // While the coin is in the air the old balance stays, or it would give the result away.
        long chips = Table.chips() - (rolling && round != null ? round.payout() : 0);
        k.text("Play chips", x + 18, y + 26, 13.5f, Weight.MEDIUM, Kit.SOFT);
        k.text(String.format(Locale.ROOT, "%,d", chips), x + 18, y + 54, 28, Weight.BOLD, Kit.TEXT);
        if (k.button("ga.refill", "Refill to 10,000", null, x + w - 158, y + 28, 140, 34, Kit.Style.PLAIN, !rolling && Table.chips() < Table.CHIPS)) {
            Table.refill();
        }
        k.text("Wager", x + 18, y + 94, 13.5f, Weight.MEDIUM, Kit.SOFT);
        float cw = (w - 36 - 24) / 4f;
        for (int i = 0; i < STAKES.length; i++) {
            if (k.chip("ga.stake." + STAKES[i], String.format(Locale.ROOT, "%,d", STAKES[i]), x + 18 + i * (cw + 8), y + 108, cw, 36, stake == STAKES[i]) && !rolling) {
                stake = STAKES[i];
            }
        }
        long win = Table.payout(stake, game.pays(pick, m.edge.d()));
        k.fit(String.format(Locale.ROOT, "A win returns %,d chips", win), x + 18, y + 164, w - 36, 13.5f, Weight.REGULAR, Kit.SOFT);
        if (k.button("ga.play", game == Game.COIN ? "Flip" : game == Game.DICE ? "Roll" : "Spin", Icon.PLAY, x + 18, y + 182, w - 36, 48, Kit.Style.MAIN, !rolling && Table.chips() >= stake)) {
            start(Table.practice(game, pick, stake, m.edge.d()), m);
        }
        last(k, x, y + 242, w, h - 242, rolling);
    }

    /** The last rounds, newest first. */
    private void last(Kit k, float x, float y, float w, float h, boolean rolling) {
        List<Table.Round> all = Table.HISTORY;
        int end = all.size() - (rolling ? 1 : 0), rows = Math.min(end, (int) ((h - 8) / 26));
        for (int i = 0; i < rows; i++) {
            Table.Round r = all.get(end - 1 - i);
            float cy = y + 14 + i * 26;
            k.fit("Round " + r.number() + ": " + r.game().describe(r.result()), x + 18, cy, w - 150, 13, Weight.REGULAR, Kit.SOFT);
            k.textRight((r.won() ? "Won " : "Lost ") + (r.practice() ? String.format(Locale.ROOT, "%,d", r.won() ? r.payout() : r.stake()) : Money.brief(r.won() ? r.payout() : r.stake())),
                    x + w - 18, cy, 13, Weight.SEMIBOLD, r.won() ? 0xFF8FF0BF : Kit.SOFT);
        }
    }

    private void wagers(Kit k, GamblingTable m, float x, float y, float w, float h, boolean rolling) {
        k.group(x, y, w, h);
        List<Object[]> rows = new ArrayList<>();
        for (Table.Bet b : Table.OWED) {
            if (!rolling || b != playing) {
                rows.add(new Object[]{b, true});
            }
        }
        for (Table.Bet b : Table.WAITING) {
            rows.add(new Object[]{b, false});
        }
        if (chosen != null && !Table.WAITING.contains(chosen)) {
            chosen = null;
        }
        float foot = 106, row = 48, list = h - foot;
        if (rows.isEmpty()) {
            k.textCentre(m.isEnabled() ? "Waiting for wagers" : "The table is closed", x + w / 2f, y + list / 2f - 10, 15.5f, Weight.SEMIBOLD, Kit.SOFT);
            k.textCentre(m.isEnabled() ? "Payments you receive appear here" : "Switch it on at the top to take payments", x + w / 2f, y + list / 2f + 14, 13, Weight.REGULAR, Kit.FAINT);
        } else {
            float ry = k.beginScroll("ga.bets", x + 4, y + 4, w - 8, list - 8, rows.size() * row);
            for (Object[] o : rows) {
                Table.Bet b = (Table.Bet) o[0];
                boolean owed = (Boolean) o[1], unsure = b.asked && (b.sent == null || b.sent.unanswered()), wait = b.asked && !unsure;
                if (b == chosen) {
                    Paint.fill(k.ctx, x + 8, ry + 2, w - 20, row - 4, 11, 0x24FFFFFF);
                }
                Heads.draw(k.ctx, b.player, x + 32, ry + row / 2f, 28, 1f);
                float room = w - 54 - 196;
                k.fit(b.player, x + 54, ry + 16, room, 14, Weight.SEMIBOLD, Kit.TEXT);
                k.fit(unsure ? "No answer. Paid already?" : wait ? "Waiting for the server" : owed ? "Won. You owe this" : b.paid ? "Paid " + Money.brief(b.amount) : "Said " + Money.brief(b.amount), x + 54, ry + 33, room, 12,
                        Weight.REGULAR, unsure ? 0xFFFFC58A : Kit.SOFT);
                String id = b.player + "." + b.amount;
                if (owed) {
                    if (k.button("ga.pay." + id, (b.asked ? wait ? "Sent " : "Again " : "Pay ") + Money.brief(b.owed), null, x + w - 184, ry + 8, 132, 32, b.asked ? Kit.Style.PLAIN : Kit.Style.MAIN, !wait)) {
                        Table.pay(b);
                    }
                    if (k.button("ga.settled." + id, "", Icon.CHECK, x + w - 46, ry + 8, 32, 32, Kit.Style.QUIET, !wait)) {
                        Table.settled(b);
                    }
                } else {
                    if (k.button("ga.choose." + id, "Play", null, x + w - 184, ry + 8, 60, 32, b == chosen ? Kit.Style.MAIN : Kit.Style.PLAIN, !b.asked && !rolling)) {
                        chosen = b;
                    }
                    if (b.paid && k.button("ga.back." + id, "Return", null, x + w - 118, ry + 8, 68, 32, Kit.Style.PLAIN, !wait)) {
                        Table.giveBack(b);
                    }
                    if (k.button("ga.drop." + id, "", Icon.CLOSE, x + w - 46, ry + 8, 32, 32, Kit.Style.QUIET, !wait)) {
                        Table.forget(b);
                    }
                }
                ry += row;
            }
            k.endScroll();
        }
        float fy = y + h - foot, f = (w - 28 - 16 - 70) / 2f;
        name = k.field("ga.name", name, "Player", 17, x + 14, fy, f, 36, 14);
        amount = k.field("ga.amount", amount, "Wager", 16, x + 22 + f, fy, f, 36, 14);
        if (k.button("ga.add", "Add", null, x + 30 + f * 2, fy, 70, 36, Kit.Style.PLAIN, PayCommand.validName(name.strip()) && Money.parse(amount) > 0)) {
            chosen = Table.manual(name.strip(), Money.parse(amount));
            amount = "";
        }
        String label = chosen == null ? "Choose a wager" : chosen.player + ", " + Money.brief(chosen.amount) + " on " + game.picks[pick];
        if (k.button("ga.real", label, chosen == null ? null : Icon.PLAY, x + 14, fy + 46, w - 28, 46, Kit.Style.MAIN, chosen != null && !rolling)) {
            playing = chosen;
            start(Table.real(chosen, game, pick, m.edge.d()), m);
            chosen = null;
        }
    }

    @Nullable private Table.Bet playing;

    private void fairness(Kit k, float x, float y, float w, float h, boolean rolling) {
        k.group(x, y, w, h);
        float cy = y + 16, in = w - 36;
        cy += k.wrap("The secret behind the results is fixed before you play. Its fingerprint below shows that without giving it away. Revealing it lets anyone work every round out again.",
                x + 18, cy, in, 13, Kit.SOFT) + 10;
        k.text("Players' seed", x + 18, cy + 18, 13, Weight.MEDIUM, Kit.SOFT);
        String now = Table.seed(), next = k.field("ga.seed", now, "Anything", 32, x + 112, cy, in - 94, 36, 14).replaceAll("[^\\x20-\\x7e]", "");
        if (!next.equals(now) && !rolling) {
            Table.seed(next);
        }
        cy += 46;
        k.text(Table.fair().rounds == 0 ? "No rounds with this secret yet" : Table.fair().rounds + (Table.fair().rounds == 1 ? " round" : " rounds") + " with this secret", x + 18, cy + 18, 13, Weight.MEDIUM, Kit.SOFT);
        if (k.button("ga.reveal", "Reveal, new secret", null, x + w - 178, cy, 160, 36, Kit.Style.MAIN, Table.fair().rounds > 0 && !rolling)) {
            Table.reveal();
        }
        cy += 48;
        Fair old = Table.revealed();
        if (old == null) {
            return;
        }
        k.rule(x + 18, cy, in);
        cy += 10;
        if (checkedFor != old) {
            checkedFor = old;
            checked = Table.recheck(old);
        }
        int[] c = checked;
        boolean good = c[0] == c[1] && Fair.sha256(old.secret).equals(old.fingerprint);
        k.text(good ? "Checked: " + c[1] + " of " + c[0] + " rounds match" : "Does not match: " + c[1] + " of " + c[0], x + 18, cy + 12, 14, Weight.BOLD, good ? 0xFF8FF0BF : 0xFFFFB4A8);
        if (k.button("ga.copysecret", "Copy", Icon.COPY, x + w - 98, cy - 3, 80, 30, Kit.Style.QUIET, true)) {
            MinecraftClient.getInstance().keyboard.setClipboard("Secret " + old.secret + ", SHA-256 " + old.fingerprint);
        }
        cy += 32;
        k.fit("Secret " + old.secret, x + 18, cy + 6, in, 12.5f, Weight.REGULAR, Kit.SOFT);
        k.fit("Fingerprint " + old.fingerprint, x + 18, cy + 26, in, 12.5f, Weight.REGULAR, Kit.SOFT);
        if (y + h - cy > 84) {
            k.wrap("Each number is HMAC-SHA256 of \"seed:round:block\" with the secret as the key.", x + 18, cy + 42, in, 12, Kit.FAINT);
        }
    }
}
