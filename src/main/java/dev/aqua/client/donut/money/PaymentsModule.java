package dev.aqua.client.donut.money;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.ui.MoneyScreen;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.StringSetting;

import java.util.List;

/** Reads the server's payment messages into a searchable log, with a range for what is shown. */
public final class PaymentsModule extends MoneyModule {
    public static final List<String> INCOMING = List.of("{player} paid you {amount}", "{player} has paid you {amount}", "{player} sent you {amount}",
            "{player} has sent you {amount}", "You received {amount} from {player}", "You have received {amount} from {player}",
            "{amount} has been received from {player}", "You were paid {amount} by {player}");
    public static final List<String> OUTGOING = List.of("You paid {player} {amount}", "You have paid {player} {amount}", "You sent {player} {amount}",
            "You sent {amount} to {player}", "You have sent {amount} to {player}", "You paid {amount} to {player}", "{amount} has been sent to {player}");

    public final StringSetting min = add(new StringSetting("min", "Minimum", "0", 16)).describe("Payments under this are not shown or announced. 0 is no minimum");
    public final StringSetting max = add(new StringSetting("max", "Maximum", "0", 16)).describe("Payments over this are not shown or announced. 0 is no maximum");
    public final BoolSetting alerts = add(new BoolSetting("alerts", "Notifications", true).describe("A notification for each payment in the range"));
    public final BoolSetting sent = add(new BoolSetting("alert_sent", "Also for money you send", false)).visibleWhen(alerts::on);
    public final BoolSetting actionBar = add(new BoolSetting("action_bar", "Read the action bar too", false)
            .describe("For servers that show payments above the hotbar instead of in chat"));
    public final BoolSetting knownOnly = add(new BoolSetting("known_only", "Only players in the tab list", false)
            .describe("Extra strict: ignores payments from names that are not online right now"));
    public final ListSetting incoming = add(patterns("in_patterns", "Received messages", INCOMING))
            .describe("How this server says you were paid. The whole message has to match");
    public final ListSetting outgoing = add(patterns("out_patterns", "Sent messages", OUTGOING))
            .describe("How this server says you paid someone. The whole message has to match");

    public PaymentsModule() {
        super("payments", "Payments", "A log of the money you receive and send, read from the server's own messages.", MoneyScreen.Tab.PAYMENTS, false,
                "money", "log", "income", "donut", "minimum", "maximum");
        Payments.init();
        incoming.onChange(l -> recompile());
        outgoing.onChange(l -> recompile());
        recompile();
        Payments.listen((p, click) -> {
            if (isEnabled() && alerts.on() && inRange(p.amount()) && (p.incoming() || sent.on()) && Aqua.notifications() != null && !PayEffects.announces(p)) {
                Aqua.notifications().success(p.incoming() ? "Received " + Money.brief(p.amount()) : "Sent " + Money.brief(p.amount()),
                        (p.incoming() ? "From " : "To ") + p.player());
            }
        });
    }

    private static ListSetting patterns(String id, String name, List<String> def) {
        return new ListSetting(id, name, def, 24, 80).normalizer(s -> PaymentReader.valid(s) ? s : null).placeholder("{player} paid you {amount}");
    }

    private void recompile() {
        Payments.patterns(incoming.get(), outgoing.get());
    }

    /** Whether an amount is inside the player's minimum and maximum. */
    public boolean inRange(long amount) {
        long lo = Money.orZero(min.get()), hi = Money.orZero(max.get());
        return amount >= lo && (hi <= 0 || amount <= hi);
    }

    public boolean limited() {
        return Money.orZero(min.get()) > 0 || Money.orZero(max.get()) > 0;
    }
}
