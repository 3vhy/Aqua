package dev.aqua.client.donut.money;

import dev.aqua.client.donut.money.gamble.Table;
import dev.aqua.client.donut.money.ui.MoneyScreen;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;

/** Runs simple games you host yourself, with results anyone can check, or practice with play chips. */
public final class GamblingTable extends MoneyModule {
    public final BoolSetting practice = add(new BoolSetting("practice", "Practice", true)).describe("Play chips, not real money. Off: wagers are payments you receive");
    public final NumberSetting edge = add(new NumberSetting("edge", "House edge", 2.5, 0, 10, 0.5).unit("%"))
            .describe("What the host keeps on average. The payout of every bet follows from it and is shown before you play");
    public final BoolSetting sound = add(new BoolSetting("sound", "Sound", true));

    public GamblingTable() {
        super("gambling", "Gambling Table", "Coin flip, dice and a wheel with results anyone can check. Practise with play chips or host for real; every payout is your own click.",
                MoneyScreen.Tab.GAMES, false, "coinflip", "dice", "roulette", "wheel", "bet", "casino", "donut");
        Table.init();
    }
}
