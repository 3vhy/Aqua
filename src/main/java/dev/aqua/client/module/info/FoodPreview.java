package dev.aqua.client.module.info;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.hotbar.CustomHotbar;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Locale;

/**
 * What the food you hold would give you: the gain pulses on the glass hunger bar (hunger, and
 * saturation as the thin line in it), and food tooltips say it in numbers. The values are the
 * item's own, as Minecraft uses them.
 */
public final class FoodPreview extends Module {
    private final BoolSetting bar = add(new BoolSetting("bar", "On the hunger bar", true).describe("Needs the custom hotbar with glass bars"));
    private final BoolSetting tooltip = add(new BoolSetting("tooltip", "In tooltips", true).describe("Hunger and saturation under the name of any food"));

    public FoodPreview() {
        super("food_preview", "Food Preview", "Shows how much hunger and saturation your food gives.", Category.HUD, true,
                "food", "hunger", "saturation", "appetite", "eat");
        hideFromModuleList();
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (!isEnabled() || !tooltip.on()) {
                return;
            }
            FoodComponent f = stack.get(DataComponentTypes.FOOD);
            if (f != null) {
                lines.add(Math.min(1, lines.size()), Text.literal(line(f)).formatted(Formatting.GOLD));
            }
        });
    }

    /** "+4 hunger, +12.8 saturation", in the drumsticks Minecraft draws. */
    public static String line(FoodComponent f) {
        return "+" + half(f.nutrition()) + " hunger, +" + half(f.saturation()) + " saturation";
    }

    private static String half(float points) {
        float v = points / 2f;
        return v == Math.rint(v) ? String.valueOf((int) v) : String.format(Locale.ROOT, v * 2 == Math.rint(v * 2) ? "%.1f" : "%.2f", v);
    }

    @Override
    public void onTick() {
        CustomHotbar hot = Aqua.modules().get(CustomHotbar.class);
        if (hot == null) {
            return;
        }
        hot.previewFood = 0f;
        hot.previewSaturation = 0f;
        if (mc.player == null || !bar.on()) {
            return;
        }
        FoodComponent f = food(mc.player.getMainHandStack());
        if (f == null) {
            f = food(mc.player.getOffHandStack());
        }
        if (f == null || !(mc.player.getHungerManager().isNotFull() || f.canAlwaysEat())) {
            return;
        }
        int level = mc.player.getHungerManager().getFoodLevel();
        float sat = mc.player.getHungerManager().getSaturationLevel();
        int after = Math.min(20, level + f.nutrition());
        hot.previewFood = after - level;
        hot.previewSaturation = Math.max(0f, Math.min(after, sat + f.saturation()) - sat);
    }

    private static FoodComponent food(ItemStack st) {
        return st.get(DataComponentTypes.FOOD);
    }

    @Override
    protected void onDisable() {
        CustomHotbar hot = Aqua.modules() == null ? null : Aqua.modules().get(CustomHotbar.class);
        if (hot != null) {
            hot.previewFood = 0f;
            hot.previewSaturation = 0f;
        }
    }
}
