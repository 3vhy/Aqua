package dev.aqua.client.donut.money;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.fx.EdgeFx;
import dev.aqua.client.donut.money.fx.MeshView;
import dev.aqua.client.donut.money.fx.Shows;
import dev.aqua.client.donut.money.fx.Tier;
import dev.aqua.client.donut.money.ui.MoneyScreen;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Effects for money that arrives, by size: six tiers with their own look, sound and threshold. */
public final class PayEffects extends MoneyModule {
    public enum Direction implements EnumSetting.Displayable {
        RECEIVED("Received"), SENT("Sent"), BOTH("Both");

        private final String label;

        Direction(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public final EnumSetting<Direction> direction = add(new EnumSetting<>("direction", "Play for", Direction.RECEIVED).describe("Money you receive, money you send, or both"));
    public final BoolSetting useRange = add(new BoolSetting("use_range", "Follow the payment range", true)
            .describe("Only for payments inside the minimum and maximum set in Payments"));
    private final Map<Tier, BoolSetting> on = new EnumMap<>(Tier.class);
    private final Map<Tier, StringSetting> from = new EnumMap<>(Tier.class);
    public final BoolSetting edge = add(new BoolSetting("edge", "Light around the screen", true));
    public final NumberSetting strength = add(new NumberSetting("edge_strength", "Light strength", 1.0, 0.2, 1.0, 0.05)).visibleWhen(edge::on);
    public final BoolSetting world = add(new BoolSetting("world", "Coins in the air", true).describe("Coins, bars, gems and light in the world in front of you"));
    public final NumberSetting amount = add(new NumberSetting("pieces", "How many pieces", 1.0, 0.3, 1.5, 0.1).unit("x")).visibleWhen(world::on);
    public final BoolSetting banner = add(new BoolSetting("banner", "Banner", true).describe("The glass plate with the player and the amount"));
    public final NumberSetting bannerY = add(new NumberSetting("banner_y", "Banner height", 13, 2, 70, 1).unit("%")).visibleWhen(banner::on);
    public final BoolSetting fullAmount = add(new BoolSetting("full_amount", "Write amounts in full", true)).visibleWhen(banner::on).describe("$1,250,000 instead of $1.25M");
    public final BoolSetting sound = add(new BoolSetting("sound", "Sound", true));
    public final NumberSetting volume = add(new NumberSetting("volume", "Volume", 0.6, 0.05, 1.0, 0.05)).visibleWhen(sound::on);

    public PayEffects() {
        super("pay_tiers", "Pay Effects", "Light, coins and sound when you are paid, bigger with the amount: Coin, Silver, Gold, Diamond, Nebula, Mythic.",
                MoneyScreen.Tab.EFFECTS, false, "money", "tier", "donut", "effect", "gold", "coins");
        for (Tier t : Tier.values()) {
            String id = t.name().toLowerCase(java.util.Locale.ROOT);
            BoolSetting b = add(new BoolSetting("tier_" + id, t.title, true).describe(t.about));
            on.put(t, b);
            from.put(t, add(new StringSetting("from_" + id, t.title + " from", Money.brief(t.threshold).substring(1), 16)).visibleWhen(b::on)
                    .describe("The smallest amount for this effect, such as 500K or 2.5M"));
            add(new ActionSetting("preview_" + id, t.title + " preview", "Preview", () -> preview(t))).visibleWhen(b::on);
        }
        EdgeFx.init();
        MeshView.init();
        Shows.init();
        Payments.listen((p, click) -> {
            Tier t = tierFor(p);
            if (t != null) {
                Shows.play(t, p.player(), p.amount(), p.incoming(), false);
            }
        });
    }

    /** The effect a payment gets under the current settings, or null. */
    @Nullable
    private Tier tierFor(Payment p) {
        if (!isEnabled() || direction.get() == Direction.RECEIVED && !p.incoming() || direction.get() == Direction.SENT && p.incoming()) {
            return null;
        }
        PaymentsModule log = Aqua.module(PaymentsModule.class);
        return useRange.on() && log != null && !log.inRange(p.amount()) ? null : tierFor(p.amount());
    }

    /** Whether the banner already tells about a payment, so a notification would only repeat it. */
    static boolean announces(Payment p) {
        PayEffects m = Aqua.module(PayEffects.class);
        return m != null && m.banner.on() && m.tierFor(p) != null;
    }

    public BoolSetting toggle(Tier t) {
        return on.get(t);
    }

    public StringSetting threshold(Tier t) {
        return from.get(t);
    }

    /** The smallest amount for a tier; the usual one while the text is not an amount. */
    public long minimum(Tier t) {
        long v = Money.parse(from.get(t).get());
        return v > 0 ? v : t.threshold;
    }

    /** The biggest tier that is on and reached by an amount, or null. */
    @Nullable
    public Tier tierFor(long amount) {
        Tier best = null;
        for (Tier t : Tier.values()) {
            if (on.get(t).on() && amount >= minimum(t) && (best == null || minimum(t) >= minimum(best))) {
                best = t;
            }
        }
        return best;
    }

    /** Shows a tier with an example amount; the banner says Preview. */
    public void preview(Tier t) {
        MinecraftClient m = MinecraftClient.getInstance();
        if (m.world != null) {
            long min = minimum(t);
            Shows.play(t, m.getSession().getUsername(), min > Money.MAX / 2 ? min : min + min / 4, true, true);
        }
    }

    @Override
    public void onDisable() {
        Shows.clear();
    }
}
