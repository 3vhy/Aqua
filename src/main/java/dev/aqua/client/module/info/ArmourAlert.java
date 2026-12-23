package dev.aqua.client.module.info;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.notify.Notification;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;

/**
 * One message when something you wear (or hold) is close to breaking. It comes once for each time a
 * piece falls below the limit, and again only after it has been repaired or swapped.
 */
public final class ArmourAlert extends Module {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    private final NumberSetting limit = add(new NumberSetting("limit", "Warn below", 15, 2, 50, 1).unit("%"));
    private final BoolSetting hands = add(new BoolSetting("hands", "Tools and shields too", true));
    private final BoolSetting sound = add(new BoolSetting("sound", "Sound", true).describe("A quiet chime, only you hear it"));
    private final boolean[] warned = new boolean[SLOTS.length];
    private int count;

    public ArmourAlert() {
        super("armour_alert", "Armour Alert", "Tells you before your armour or tool breaks.", Category.HUD, true,
                "durability", "armor", "armour", "break", "warning", "repair");
        hideFromModuleList();
    }

    /** Messages given since the start (for the tests). */
    public int alerts() {
        return count;
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.player.age % 5 != 0) {
            return;
        }
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack st = mc.player.getEquippedStack(SLOTS[i]);
            boolean low = false;
            int left = 0;
            if (st.isDamageable() && (i < 4 || hands.on())) {
                left = st.getMaxDamage() - st.getDamage();
                low = left * 100f / st.getMaxDamage() < limit.f();
            }
            if (low && !warned[i]) {
                count++;
                Aqua.notifications().push(new Notification(st.getName().getString(), left + " of " + st.getMaxDamage() + " uses left",
                        Icon.SHIELD_SOLID, Notification.Kind.WARNING, 5000, null, 1f));
                if (sound.on()) {
                    mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f));
                }
            }
            warned[i] = low;
        }
    }
}
