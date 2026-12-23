package dev.aqua.client.donut.money;

import dev.aqua.client.donut.money.ui.MoneyScreen;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.StringSetting;

import java.util.List;

/** The Pay window: pick a player, pick an amount, confirm once, one command is sent. */
public final class PayModule extends MoneyModule {
    private static final String DEFAULT = "pay {player} {amount}";
    private final StringSetting command = add(new StringSetting("command", "Pay command", DEFAULT, 60))
            .describe("What one confirm click sends, without the slash. {player} and {amount} are filled in");
    public final ListSetting chips = add(new ListSetting("chips", "Quick amounts", List.of("10K", "100K", "500K", "1M", "5M", "10M", "100M", "1B"), 12, 16)
            .normalizer(s -> Money.parse(s) > 0 ? Money.brief(Money.parse(s)).substring(1) : null).placeholder("250K"))
            .describe("The amount buttons in the Pay window");

    public PayModule() {
        super("pay", "Pay", "Pick a player and an amount, then confirm. One click sends one /pay.", MoneyScreen.Tab.PAY, true,
                "money", "send", "donut", "payment");
    }

    /** The command to send; the usual one while the setting is not usable. */
    String command() {
        String c = command.get().strip();
        while (c.startsWith("/")) {
            c = c.substring(1);
        }
        return c.contains("{player}") && c.contains("{amount}") ? c : DEFAULT;
    }
}
