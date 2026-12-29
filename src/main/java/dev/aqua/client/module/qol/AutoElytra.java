package dev.aqua.client.module.qol;

import dev.aqua.client.mixin.FireworkRocketAccessor;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.jetbrains.annotations.Nullable;

/**
 * Auto Elytra: while you glide, uses the next firework rocket from your hand as the last one runs out.
 * It is the same right click you would make. Steering, speed and the rockets used are the game's own.
 */
public final class AutoElytra extends Module {
    public enum When implements EnumSetting.Displayable {
        BEFORE("Just before it runs out"), AFTER("Once it has run out");
        final String l;

        When(String l) {
            this.l = l;
        }

        @Override
        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<When> when = add(new EnumSetting<>("when", "Next rocket", When.BEFORE)
            .describe("Just before: no gap in the boost. Once it has run out: saves a few rockets"));
    private final BoolSetting first = add(new BoolSetting("first", "Fire the first one too", false)
            .describe("Off: you fire the first rocket yourself, and Aqua goes on from there"));

    /** Ticks until another rocket may be used: the server needs a moment to answer. */
    private int wait;
    /** Ticks since a boost of yours was last seen in this flight; -1 when there has been none. */
    private int since = -1;
    private int fired;

    public AutoElytra() {
        super("auto_elytra", "Auto Elytra", "Uses the next firework rocket for you while you glide, just before the last one runs out. Some servers may not allow it.",
                Category.UTILITY, false, "elytra", "firework", "rocket", "auto firework", "boost", "glide");
    }

    /** Rockets used so far (for the in-game tests). */
    public int fired() {
        return fired;
    }

    @Override
    protected void onDisable() {
        wait = 0;
        since = -1;
    }

    /** Ticks a rocket boosts for at least; the game adds up to 11 more at random. */
    static int shortest(int flight) {
        return 10 * (1 + flight);
    }

    /** Your newest rocket that is still pushing you, or null. */
    @Nullable
    private FireworkRocketEntity boost() {
        FireworkRocketEntity newest = null;
        for (FireworkRocketEntity e : mc.world.getEntitiesByClass(FireworkRocketEntity.class, mc.player.getBoundingBox().expand(12),
                e -> ((FireworkRocketAccessor) e).aqua$shooter() == mc.player)) {
            if (newest == null || e.age < newest.age) {
                newest = e;
            }
        }
        return newest;
    }

    @Nullable
    private Hand rocketHand() {
        for (Hand h : Hand.values()) {
            ItemStack s = mc.player.getStackInHand(h);
            if (s.isOf(Items.FIREWORK_ROCKET)) {
                // Rockets with stars explode in your face.
                FireworksComponent f = s.get(DataComponentTypes.FIREWORKS);
                return f != null && !f.explosions().isEmpty() ? null : h;
            }
            if (h == Hand.MAIN_HAND && !s.isEmpty() && s.getUseAction() != net.minecraft.item.consume.UseAction.NONE) {
                // A right click would eat or draw what is in the main hand.
                return null;
            }
        }
        return null;
    }

    private int ping() {
        var e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return e == null ? 0 : Math.max(0, Math.min(10, e.getLatency() / 50));
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || !mc.player.isGliding()) {
            wait = 0;
            since = -1;
            return;
        }
        if (wait > 0) {
            wait--;
        }
        FireworkRocketEntity b = boost();
        since = b != null ? 0 : since < 0 ? -1 : since + 1;
        if (wait > 0 || mc.currentScreen != null || mc.player.isUsingItem()) {
            return;
        }
        // No boost for two seconds although a rocket could have been used: you put them away, so this chain is over.
        boolean chain = since >= 0 && since < 40 || first.on();
        boolean due = b == null || when.is(When.BEFORE) && b.age >= shortest(flight(b)) - 1 - ping();
        Hand hand = chain && due ? rocketHand() : null;
        if (hand == null || mc.player.getItemCooldownManager().isCoolingDown(mc.player.getStackInHand(hand))) {
            return;
        }
        ActionResult r = mc.interactionManager.interactItem(mc.player, hand);
        if (r.isAccepted()) {
            mc.player.swingHand(hand);
            fired++;
            wait = 8 + 2 * ping();
        }
    }

    private static int flight(FireworkRocketEntity e) {
        FireworksComponent f = e.getStack().get(DataComponentTypes.FIREWORKS);
        return f == null ? 1 : f.flightDuration();
    }
}
