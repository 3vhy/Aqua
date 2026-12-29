package dev.aqua.client.module.cosmetic;

import dev.aqua.client.cosmetic.model.WeaponModels.Kind;
import dev.aqua.client.cosmetic.model.WeaponModels.Style;
import dev.aqua.client.cosmetic.model.WeaponModels.Tier;
import dev.aqua.client.cosmetic.weapon.WeaponLook;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BannerPatternsComponent;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.HeldItemContext;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * 3D Weapons: swords, axes, tools, maces, spears, tridents, bows, crossbows and shields as detailed
 * models in several styles, coloured by what they are made of. Only the picture changes: they stand in
 * the same place at the same size, bows still show how far they are drawn and shields when they are up.
 */
public final class WeaponSkins extends Module {
    public enum Look implements EnumSetting.Displayable {
        CLASSIC("Classic"), KATANA("Katana"), ROYAL("Royal"), NEON("Neon"), CRYSTAL("Crystal"), RUNIC("Runic");
        final String l;

        Look(String l) {
            this.l = l;
        }

        @Override
        public String displayName() {
            return l;
        }

        Style style() {
            return Style.valueOf(name());
        }
    }

    public enum Pick implements EnumSetting.Displayable {
        STYLE("Same as the style"), STAR_WAND("Star Wand");
        final String l;

        Pick(String l) {
            this.l = l;
        }

        @Override
        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Look> style = add(new EnumSetting<>("style", "Style", Look.CLASSIC).describe("The colours follow the material: wood, iron, diamond..."));
    private final BoolSetting swords = add(new BoolSetting("swords", "Swords", true));
    private final BoolSetting axes = add(new BoolSetting("axes", "Axes", true));
    private final BoolSetting tools = add(new BoolSetting("tools", "Pickaxes, shovels and hoes", true));
    private final EnumSetting<Pick> pickaxe = add(new EnumSetting<>("pickaxe", "Pickaxe", Pick.STYLE).describe("Star Wand: a smiling golden star on a pink staff").visibleWhen(tools::on));
    private final BoolSetting maces = add(new BoolSetting("maces", "Maces", true));
    private final BoolSetting spears = add(new BoolSetting("spears", "Spears and tridents", true));
    private final BoolSetting bows = add(new BoolSetting("bows", "Bows and crossbows", true).describe("The string and the limbs follow the draw"));
    private final BoolSetting shields = add(new BoolSetting("shields", "Shields", true).describe("Shields with a banner keep their own look"));
    private final BoolSetting firstPerson = add(new BoolSetting("first_person", "First person", true));
    private final BoolSetting thirdPerson = add(new BoolSetting("third_person", "Third person", true));
    private final BoolSetting others = add(new BoolSetting("others", "Other players", false).describe("Also on the weapons other players hold"));
    private final BoolSetting dropped = add(new BoolSetting("dropped", "Dropped and in frames", false).describe("Also on items lying on the ground, in frames and on shelves"));
    private final BoolSetting gui = add(new BoolSetting("gui", "Inventory and hotbar", false).describe("Also on the small pictures in slots"));

    private record Known(Kind kind, Tier tier) {}

    private static final Known NONE = new Known(null, null);
    private final Map<Item, Known> known = new IdentityHashMap<>();

    public WeaponSkins() {
        super("weapon_models", "3D Weapons", "Swords, axes, bows, shields and tools as detailed 3D models (looks only).", Category.PLAYER, false,
                "3d swords", "3d items", "sword skin", "weapon skins", "3d tools", "pickaxe", "axe", "mace", "spear", "trident", "bow", "crossbow", "shield", "katana", "star wand");
    }

    public void select(Look l) {
        style.set(l);
    }

    public Look style() {
        return style.get();
    }

    private static Known identify(Item item) {
        if (item == Items.BOW) {
            return new Known(Kind.BOW, Tier.IRON);
        } else if (item == Items.CROSSBOW) {
            return new Known(Kind.CROSSBOW, Tier.IRON);
        } else if (item == Items.SHIELD) {
            return new Known(Kind.SHIELD, Tier.IRON);
        } else if (item == Items.TRIDENT) {
            return new Known(Kind.TRIDENT, Tier.PRISMARINE);
        } else if (item == Items.MACE) {
            return new Known(Kind.MACE, Tier.CORE);
        }
        var id = Registries.ITEM.getId(item);
        int cut = id.getPath().indexOf('_');
        if (!id.getNamespace().equals("minecraft") || cut < 0) {
            return NONE;
        }
        Kind kind = switch (id.getPath().substring(cut + 1)) {
            case "sword" -> Kind.SWORD;
            case "axe" -> Kind.AXE;
            case "pickaxe" -> Kind.PICKAXE;
            case "shovel" -> Kind.SHOVEL;
            case "hoe" -> Kind.HOE;
            case "spear" -> Kind.SPEAR;
            default -> null;
        };
        Tier tier = switch (id.getPath().substring(0, cut)) {
            case "wooden" -> Tier.WOOD;
            case "stone" -> Tier.STONE;
            case "copper" -> Tier.COPPER;
            case "iron" -> Tier.IRON;
            case "golden" -> Tier.GOLD;
            case "diamond" -> Tier.DIAMOND;
            case "netherite" -> Tier.NETHERITE;
            default -> null;
        };
        return kind == null || tier == null ? NONE : new Known(kind, tier);
    }

    private boolean wanted(Kind k) {
        return switch (k) {
            case SWORD -> swords.on();
            case AXE -> axes.on();
            case PICKAXE, SHOVEL, HOE, STAR_WAND -> tools.on();
            case MACE -> maces.on();
            case SPEAR, TRIDENT -> spears.on();
            case BOW, CROSSBOW -> bows.on();
            case SHIELD -> shields.on();
        };
    }

    /** What to draw for this item here, or null for the game's own model. */
    @Nullable
    public WeaponLook look(ItemStack stack, ItemDisplayContext ctx, @Nullable HeldItemContext holder) {
        Known k = known.computeIfAbsent(stack.getItem(), WeaponSkins::identify);
        if (k == NONE || !wanted(k.kind)) {
            return null;
        }
        float detail = 1f;
        switch (ctx) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> {
                if (!firstPerson.on()) {
                    return null;
                }
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> {
                if (holder == mc.player && holder != null) {
                    if (!thirdPerson.on()) {
                        return null;
                    }
                } else if (holder instanceof PlayerEntity p && others.on()) {
                    detail = mc.player != null && p.squaredDistanceTo(mc.player) < 64 ? 0.7f : 0.4f;
                } else {
                    return null;
                }
            }
            case GROUND, FIXED, ON_SHELF -> {
                if (!dropped.on()) {
                    return null;
                }
                detail = 0.4f;
            }
            case GUI -> {
                if (!gui.on()) {
                    return null;
                }
                detail = 0.7f;
            }
            default -> {
                return null;
            }
        }
        // Servers and packs give special items their own model: leave those alone.
        if (!java.util.Objects.equals(stack.get(DataComponentTypes.ITEM_MODEL), stack.getItem().getComponents().get(DataComponentTypes.ITEM_MODEL))
                || stack.get(DataComponentTypes.CUSTOM_MODEL_DATA) != null) {
            return null;
        }
        if (k.kind == Kind.SHIELD && (stack.get(DataComponentTypes.BASE_COLOR) != null
                || !stack.getOrDefault(DataComponentTypes.BANNER_PATTERNS, BannerPatternsComponent.DEFAULT).layers().isEmpty())) {
            return null;
        }
        float pull = 0f;
        WeaponLook.Load load = WeaponLook.Load.NONE;
        if (k.kind == Kind.BOW || k.kind == Kind.CROSSBOW) {
            LivingEntity e = holder instanceof LivingEntity le && le.isUsingItem() && le.getActiveItem() == stack ? le : null;
            float used = e == null ? 0f : e.getItemUseTime() + mc.getRenderTickCounter().getTickProgress(false);
            if (k.kind == Kind.BOW) {
                pull = Math.min(1f, used / 20f);
                load = e == null ? WeaponLook.Load.NONE : WeaponLook.Load.ARROW;
            } else {
                ChargedProjectilesComponent c = stack.getOrDefault(DataComponentTypes.CHARGED_PROJECTILES, ChargedProjectilesComponent.DEFAULT);
                if (!c.isEmpty()) {
                    pull = 1f;
                    load = c.contains(Items.FIREWORK_ROCKET) ? WeaponLook.Load.ROCKET : WeaponLook.Load.ARROW;
                } else if (e != null) {
                    pull = Math.min(1f, used / Math.max(1, CrossbowItem.getPullTime(stack, e)));
                }
            }
        }
        Tier tier = k.tier;
        if (style.get() == Look.NEON || style.get() == Look.CRYSTAL || style.get() == Look.RUNIC) {
            // Things without a material of their own glow in blue-green rather than plain white.
            tier = k.kind == Kind.BOW || k.kind == Kind.CROSSBOW || k.kind == Kind.SHIELD ? Tier.DIAMOND : tier;
        }
        if (k.kind == Kind.PICKAXE && pickaxe.is(Pick.STAR_WAND)) {
            return new WeaponLook(Kind.STAR_WAND, Style.CLASSIC, Tier.GOLD, 0f, load, ctx, detail);
        }
        return new WeaponLook(k.kind, style.get().style(), tier, pull, load, ctx, detail);
    }
}
