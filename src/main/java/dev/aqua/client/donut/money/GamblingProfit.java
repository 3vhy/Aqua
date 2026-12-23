package dev.aqua.client.donut.money;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.donut.money.gamble.Ledger;
import dev.aqua.client.donut.money.gamble.Table;
import dev.aqua.client.donut.money.ui.MoneyScreen;
import dev.aqua.client.donut.money.ui.ProfitChart;
import dev.aqua.client.gui.Menus;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/** What gambling has cost or brought you: a small card on screen and a page with the details. */
public final class GamblingProfit extends HudWidget {
    private static final float W = 250, H = 92;
    public final ListSetting players = add(new ListSetting("players", "Tagged players", List.of(), 60, 17).normalizer(s -> PayCommand.validName(s.strip()) ? s.strip() : null)
            .placeholder("Player name")).describe("Payments to and from these players count as bets and payouts");
    public final StringSetting lossLimit = add(new StringSetting("loss_limit", "Session loss reminder", "0", 16)).describe("Tells you once when this much is lost in a session. 0 is off");
    public final NumberSetting timeLimit = add(new NumberSetting("time_limit", "Time reminder", 60, 0, 240, 15).unit(" min")).describe("Tells you after this long since the first bet. 0 is off");
    public final BoolSetting chart = add(new BoolSetting("chart", "Line chart", true));
    private final KeySetting openKey = add(new KeySetting("open_key", "Open key")).describe("Opens the page in game");
    private long session = System.currentTimeMillis();
    private boolean toldLoss, toldTime;
    private long[] line = {0};
    private Ledger.Stats stats = new Ledger.Stats(0, 0, 0, 0, 0);
    private int seen = -1;

    public GamblingProfit() {
        super("gambling_profit", "Gambling Profit", "Your gambling results: session, day and all-time profit, win rate, biggest win and loss, and a line chart.", Icon.GAUGE, false,
                Anchor.TOP_RIGHT, -10, 150, "gambling", "profit", "loss", "win rate", "donut", "bets");
        add(new ActionSetting("open", "Gambling profit", "Open", () -> MoneyScreen.openSoon(MoneyScreen.Tab.PROFIT))).describe("Opens this page");
        hide(align);
        Table.init();
        Payments.wantedWhile(this::isEnabled);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((h, s, c) -> c.execute(this::newSession));
    }

    @Override
    public Category category() {
        return Category.DONUT;
    }

    @Override
    public void setEnabled(boolean on, boolean notify) {
        boolean before = isEnabled();
        super.setEnabled(on, notify);
        if (on && !before && isEnabled() && mc.world != null && MoneyScreen.byHand(notify, Menus.isMenu(mc.currentScreen))) {
            MoneyScreen.openSoon(MoneyScreen.Tab.PROFIT);
        }
    }

    @Override
    public void onKeySetting(KeySetting key) {
        if (key == openKey) {
            MoneyScreen.openSoon(MoneyScreen.Tab.PROFIT);
        }
    }

    @Override
    public void onTick() {
        if (mc.player != null && mc.player.age % 40 == 0) {
            check();
        }
    }

    public long session() {
        return session;
    }

    public void newSession() {
        session = System.currentTimeMillis();
        toldLoss = toldTime = false;
        seen = -1;
    }

    public boolean tagged(String name) {
        for (String s : players.get()) {
            if (s.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /** The two reminders, once each per session. */
    public void check() {
        if (Aqua.notifications() == null || toldLoss && toldTime) {
            return;
        }
        long limit = Money.orZero(lossLimit.get());
        long lost = -Table.LEDGER.stats(session).profit();
        if (!toldLoss && limit > 0 && lost >= limit) {
            toldLoss = true;
            Aqua.notifications().warn("Loss limit reached", "You are down " + Money.brief(lost) + " this session");
        }
        if (!toldTime && timeLimit.i() > 0) {
            for (Ledger.Entry e : Table.LEDGER.entries()) {
                if (e.time() >= session) {
                    if (System.currentTimeMillis() - e.time() > timeLimit.i() * 60_000L) {
                        toldTime = true;
                        Aqua.notifications().info("Time for a break?", "You started betting " + timeLimit.i() + " minutes ago");
                    }
                    break;
                }
            }
        }
    }

    public boolean toldLoss() {
        return toldLoss;
    }

    @Override
    public float unitScale() {
        return AuctionHud.readable();
    }

    @Override
    public float width(boolean preview) {
        return W;
    }

    @Override
    public float height(boolean preview) {
        return chart.on() ? H : 58;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        if (seen != Table.LEDGER.revision()) {
            seen = Table.LEDGER.revision();
            stats = Table.LEDGER.stats(session);
            line = Table.LEDGER.line(session);
        }
        HudKit.surface(ctx, this, 0, 0, W, height(preview), 16, alpha);
        int soft = Colors.withAlpha(Tokens.textSecondary(), alpha), white = Colors.withAlpha(0xFFFFFFFF, alpha);
        HudKit.text(ctx, this, "Gambling, session", 16, 18, 13, Weight.MEDIUM, soft);
        HudKit.textRight(ctx, this, stats.bets() == 0 ? "No bets" : stats.winRate() + "% won", W - 16, 18, 13, Weight.MEDIUM, soft);
        HudKit.text(ctx, this, Money.signed(stats.profit()), 16, 40, 22, Weight.BOLD, white);
        HudKit.textRight(ctx, this, stats.bets() + (stats.bets() == 1 ? " bet" : " bets"), W - 16, 41, 13, Weight.MEDIUM, soft);
        if (chart.on()) {
            ProfitChart.spark(ctx, line, 16, 56, W - 32, 26, Colors.withAlpha(accentColor(), alpha));
        }
    }
}
