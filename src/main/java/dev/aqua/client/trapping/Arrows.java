package dev.aqua.client.trapping;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ArrowItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The arrows you carry by kind, and how far your bow is drawn with the damage that shot would do. */
public final class Arrows extends TrapHud {
    private final BoolSetting always = add(new BoolSetting("always", "Also without a bow in hand", true));

    public Arrows() {
        super("arrow_panel", "Arrow Panel", "Arrows", "Counts your arrows by kind and shows how far your bow or crossbow is drawn, with the damage it would do before armour.",
                Icon.EXPORT, Anchor.TOP_LEFT, 10, 290, 196, "arrow", "bow", "crossbow", "tipped", "spectral", "damage", "power");
    }

    private static int level(RegistryKey<Enchantment> e, ItemStack st) {
        return mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(e).map(x -> EnchantmentHelper.getLevel(x, st)).orElse(0);
    }

    /** Damage in half hearts of a plain arrow at this speed, before armour: least, and most for a critical hit. */
    public static int[] damage(float speed, int power, boolean critical) {
        double base = 2.0 + (power > 0 ? 0.5 * power + 0.5 : 0);
        int d = (int) Math.ceil(speed * base);
        return new int[]{d, critical ? d + d / 2 + 1 : d};
    }

    private static String hearts(int[] d) {
        String a = half(d[0]);
        return d[0] == d[1] ? a + " hearts" : a + " to " + half(d[1]) + " hearts";
    }

    private static String half(int v) {
        return v % 2 == 0 ? String.valueOf(v / 2) : String.format(Locale.ROOT, "%.1f", v / 2.0);
    }

    /** "Slowness 5 s": what a tipped arrow does; arrows carry an eighth of the potion's time. */
    private static String effect(ItemStack st) {
        PotionContentsComponent c = st.get(DataComponentTypes.POTION_CONTENTS);
        if (c == null) {
            return "Tipped";
        }
        for (StatusEffectInstance e : c.getEffects()) {
            String n = net.minecraft.text.Text.translatable(e.getTranslationKey()).getString();
            String level = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
            return n + level + (e.getEffectType().value().isInstant() ? "" : ", " + Math.max(1, e.getDuration() / 8 / 20) + " s");
        }
        return st.getName().getString();
    }

    @Override
    List<Row> rows(boolean sample) {
        if (sample) {
            return List.of(new Row(new ItemStack(Items.BOW), null, "4.5 to 7 hearts", "100%", GOOD, 1f), Row.of(new ItemStack(Items.ARROW), "Arrow", "128"),
                    Row.of(new ItemStack(Items.SPECTRAL_ARROW), "Spectral, glows 10 s", "32"));
        }
        ItemStack hand = mc.player.getMainHandStack();
        ItemStack bow = shoots(hand) ? hand : shoots(mc.player.getOffHandStack()) ? mc.player.getOffHandStack() : ItemStack.EMPTY;
        if (bow.isEmpty() && !always.on()) {
            return List.of();
        }
        Map<String, Integer> count = new LinkedHashMap<>();
        Map<String, ItemStack> kind = new LinkedHashMap<>();
        for (int i = 0; i < 41; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.getItem() instanceof ArrowItem) {
                String label = st.isOf(Items.SPECTRAL_ARROW) ? "Spectral, glows 10 s" : st.isOf(Items.TIPPED_ARROW) ? effect(st) : "Arrow";
                count.merge(label, st.getCount(), Integer::sum);
                kind.putIfAbsent(label, st);
            }
        }
        List<Row> out = new ArrayList<>();
        if (!bow.isEmpty()) {
            out.add(charge(bow));
        }
        kind.forEach((label, st) -> out.add(new Row(st, null, label, String.valueOf(count.get(label)), count.get(label) <= 8 ? WARN : 0, -1)));
        if (kind.isEmpty() && !bow.isEmpty()) {
            out.add(new Row(new ItemStack(Items.ARROW), null, "No arrows", "0", BAD, -1));
        }
        return out;
    }

    private static boolean shoots(ItemStack st) {
        return st.getItem() instanceof BowItem || st.getItem() instanceof CrossbowItem;
    }

    private static Row charge(ItemStack bow) {
        boolean using = mc.player.isUsingItem() && mc.player.getActiveItem().getItem() == bow.getItem();
        if (bow.getItem() instanceof CrossbowItem) {
            var loaded = bow.get(DataComponentTypes.CHARGED_PROJECTILES);
            boolean ready = CrossbowItem.isCharged(bow);
            float f = ready ? 1 : using ? Math.min(1f, mc.player.getItemUseTime() / (float) CrossbowItem.getPullTime(bow, mc.player)) : 0;
            boolean rocket = loaded != null && loaded.contains(Items.FIREWORK_ROCKET);
            String s = rocket ? "Rocket loaded" : ready ? "Up to " + half(damage(3.15f, 0, true)[1]) + " hearts" : using ? "Loading" : "Not loaded";
            return new Row(bow, null, s, ready ? "Ready" : Math.round(f * 100) + "%", ready ? GOOD : 0, f);
        }
        float f = using ? BowItem.getPullProgress(mc.player.getItemUseTime()) : 0;
        if (f < 0.1f) {
            int[] full = damage(3f, level(Enchantments.POWER, bow), true);
            return new Row(bow, null, using ? "Drawing" : "Full: " + hearts(full), Math.round(f * 100) + "%", 0, using ? f : -1);
        }
        return new Row(bow, null, hearts(damage(f * 3f, level(Enchantments.POWER, bow), f >= 1f)), Math.round(f * 100) + "%", f >= 1f ? GOOD : 0, f);
    }
}
