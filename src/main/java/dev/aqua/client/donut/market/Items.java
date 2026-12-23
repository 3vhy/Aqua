package dev.aqua.client.donut.market;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Turns the API's items into real stacks, with their enchantments, trims, lore and contents, for icons and tooltips. */
public final class Items {
    private Items() {}

    private static final Map<Market.Goods, ItemStack> CACHE = new IdentityHashMap<>();
    private static Object world;

    /** The stack to draw for some goods (kept until the world changes). Never empty: unknown items show as a barrier. */
    public static ItemStack stack(Market.Goods g) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (world != mc.world || CACHE.size() > 1500) {
            CACHE.clear();
            world = mc.world;
        }
        return CACHE.computeIfAbsent(g, Items::build);
    }

    /** The item's name as the game writes it. */
    public static String name(Market.Goods g) {
        ItemStack st = stack(g);
        return g.name().isBlank() ? st.getName().getString() : g.label();
    }

    public static ItemStack icon(String id) {
        Identifier i = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
        return i != null && Registries.ITEM.containsId(i) ? new ItemStack(Registries.ITEM.get(i)) : new ItemStack(net.minecraft.item.Items.PAPER);
    }

    private static ItemStack build(Market.Goods g) {
        return build(g, 0);
    }

    private static ItemStack build(Market.Goods g, int depth) {
        Identifier id = Identifier.tryParse(g.id());
        if (id == null || !Registries.ITEM.containsId(id)) {
            ItemStack unknown = new ItemStack(net.minecraft.item.Items.BARRIER);
            unknown.set(DataComponentTypes.CUSTOM_NAME, plain(g.label()));
            return unknown;
        }
        Item item = Registries.ITEM.get(id);
        ItemStack st = new ItemStack(item, Math.max(1, Math.min(99, g.count())));
        String name = g.name();
        if (item instanceof net.minecraft.item.PotionItem || item instanceof net.minecraft.item.TippedArrowItem) {
            for (var p : Registries.POTION.streamEntries().toList()) {
                ItemStack probe = PotionContentsComponent.createStack(item, p);
                if (probe.getName().getString().equalsIgnoreCase(g.label())) {
                    st.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(p));
                    name = "";
                    break;
                }
            }
        }
        if (!name.isBlank() && !name.replaceAll("§.", "").equalsIgnoreCase(st.getName().getString())) {
            st.set(DataComponentTypes.CUSTOM_NAME, plain(name));
        }
        if (!g.lore().isEmpty()) {
            List<Text> lines = new ArrayList<>();
            for (String l : g.lore()) {
                lines.add(Text.literal(l).styled(s -> s.withItalic(false).withColor(Formatting.GRAY)));
            }
            st.set(DataComponentTypes.LORE, new LoreComponent(lines));
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) {
            DynamicRegistryManager reg = mc.world.getRegistryManager();
            if (!g.enchants().isEmpty()) {
                var all = reg.getOrThrow(RegistryKeys.ENCHANTMENT);
                ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
                g.enchants().forEach((k, lvl) -> {
                    Identifier e = Identifier.tryParse(k.toLowerCase(java.util.Locale.ROOT));
                    if (e != null) {
                        all.getEntry(e).ifPresent(x -> b.set(x, Math.max(1, Math.min(255, lvl))));
                    }
                });
                st.set(item == net.minecraft.item.Items.ENCHANTED_BOOK ? DataComponentTypes.STORED_ENCHANTMENTS : DataComponentTypes.ENCHANTMENTS, b.build());
            }
            if (g.trimMaterial() != null && g.trimPattern() != null) {
                Identifier m = Identifier.tryParse(g.trimMaterial());
                Identifier p = Identifier.tryParse(g.trimPattern());
                if (m != null && p != null) {
                    var mat = reg.getOrThrow(RegistryKeys.TRIM_MATERIAL).getEntry(m);
                    var pat = reg.getOrThrow(RegistryKeys.TRIM_PATTERN).getEntry(p);
                    if (mat.isPresent() && pat.isPresent()) {
                        st.set(DataComponentTypes.TRIM, new ArmorTrim(mat.get(), pat.get()));
                    }
                }
            }
        }
        if (!g.contents().isEmpty() && depth < 2) {
            List<ItemStack> in = new ArrayList<>();
            for (Market.Goods c : g.contents()) {
                in.add(build(c, depth + 1));
            }
            st.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(in));
        }
        return st;
    }

    private static Text plain(String s) {
        return Text.literal(s).styled(x -> x.withItalic(false));
    }

    /** The goods a real stack stands for (to look up what an item in your inventory sells for). */
    public static Market.Goods goods(ItemStack st) {
        Map<String, Integer> ench = new java.util.TreeMap<>();
        for (var t : List.of(DataComponentTypes.ENCHANTMENTS, DataComponentTypes.STORED_ENCHANTMENTS)) {
            ItemEnchantmentsComponent c = st.get(t);
            if (c != null) {
                for (var e : c.getEnchantmentEntries()) {
                    ench.put(e.getKey().getIdAsString(), e.getIntValue());
                }
            }
        }
        List<Market.Goods> in = new ArrayList<>();
        ContainerComponent c = st.get(DataComponentTypes.CONTAINER);
        if (c != null) {
            c.streamNonEmpty().forEach(x -> in.add(goods(x)));
        }
        return new Market.Goods(Registries.ITEM.getId(st.getItem()).toString(), st.getCount(), st.getName().getString(), List.of(), ench, null, null, in);
    }

    /** Broad groups for the auction filter. */
    public enum Group {
        ALL("All"), ARMOUR("Armour"), WEAPONS("Weapons"), TOOLS("Tools"), BLOCKS("Blocks"), FOOD("Food"), BOOKS("Books"),
        STORAGE("Shulkers"), SPAWNERS("Spawners");

        public final String label;

        Group(String label) {
            this.label = label;
        }

        public boolean has(Market.Goods g) {
            String p = g.id().substring(g.id().indexOf(':') + 1);
            return switch (this) {
                case ALL -> true;
                case ARMOUR -> p.endsWith("_helmet") || p.endsWith("_chestplate") || p.endsWith("_leggings") || p.endsWith("_boots")
                        || p.equals("elytra") || p.endsWith("_horse_armor");
                case WEAPONS -> p.endsWith("_sword") || p.endsWith("_spear") || p.equals("bow") || p.equals("crossbow") || p.equals("trident") || p.equals("mace")
                        || p.equals("shield") || p.endsWith("arrow") || p.equals("end_crystal") || p.equals("tnt_minecart");
                case TOOLS -> p.endsWith("_pickaxe") || p.endsWith("_axe") || p.endsWith("_shovel") || p.endsWith("_hoe") || p.equals("fishing_rod")
                        || p.equals("shears") || p.equals("flint_and_steel") || p.equals("brush");
                case BLOCKS -> icon(g.id()).getItem() instanceof net.minecraft.item.BlockItem && !STORAGE.has(g) && !SPAWNERS.has(g);
                case FOOD -> p.contains("potion") || icon(g.id()).get(DataComponentTypes.FOOD) != null;
                case BOOKS -> p.endsWith("book");
                case STORAGE -> p.endsWith("shulker_box") || p.endsWith("bundle") || p.endsWith("chest");
                case SPAWNERS -> p.endsWith("spawner") || p.endsWith("_spawn_egg");
            };
        }
    }
}
