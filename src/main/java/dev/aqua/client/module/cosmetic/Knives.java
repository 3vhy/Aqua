package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.cosmetic.knife.KnifeSkins;
import dev.aqua.client.module.visual.HandAura;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ListSetting;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;

/**
 * Knife and sword skins: draws a knife in place of any item you choose, in your own hands. In first person it
 * comes with the player's own arm and its own animations (see {@link dev.aqua.client.cosmetic.knife.KnifeView}). Only
 * the picture changes - the item, its damage, reach, cooldown and hit detection stay exactly vanilla, and other
 * players still see the real item.
 */
public final class Knives extends Module {
    public enum Type implements EnumSetting.Displayable {
        KARAMBIT("Karambit", false), BUTTERFLY("Butterfly knife", false), BAYONET("M9 Bayonet", false), STILETTO("Stiletto", false),
        FROST("Frostbite", true), SUN("Sunforge", true), VOID("Voidrend", true), THORN("Thornheart", true),
        KATANA("Katana", false), GREATSWORD("Greatsword", false), SCYTHE("Scythe", false),
        KUKRI("Kukri", false), KUNAI("Kunai", false), TANTO("Tanto", false), SWITCH("Switchblade", false), BOWIE("Bowie", false),
        FANG("Dragon Fang", true),
        /** Not a blade: stands upright before you, without a hand, and goes on pickaxes unless you say otherwise. */
        STAR_WAND("Star Wand", true);
        final String l;
        /** Fantasy swords keep their own colours; knives use the chosen finish. */
        public final boolean sword;

        Type(String l, boolean sword) {
            this.l = l;
            this.sword = sword;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Finish implements EnumSetting.Displayable {
        EMERALD("Emerald"), CRIMSON("Crimson"), SILVER("Silver"), URBAN("Urban"), NIGHT("Night"), FADE("Aqua Fade"), GOLD("Gold"),
        THEME("Theme"),
        FOLDED("Folded Steel"), MARBLE("Marble Swirl"), WIDOW("Widow Web"), AURORA("Aurora"), TEMPERED("Heat Tempered"), CARBON("Carbon"),
        PEARL("Pearl"), MAGMA("Magma"), GALAXY("Galaxy"),
        LILAC_PEARL("Lilac Pearl"), VIOLET_FADE("Fade"), DAMASCUS("Damascus"), RUBY("Ruby"), ARCTIC("Arctic"), OBSIDIAN("Obsidian"), STONEWASH("Stonewash");
        final String l;

        Finish(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    /** Old "Replace" option, kept only to read configs saved before the item list existed. */
    public enum Applies implements EnumSetting.Displayable {
        SWORDS("Swords"), SWORDS_AXES("Swords and axes");
        final String l;

        Applies(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    /** Which held items count as knives (get the knife skin and the knife inspect animation). */
    public enum Mode implements EnumSetting.Displayable {
        SLOTS("Slots"), ITEMS("Items"), EITHER("Slots or Items");
        final String l;

        Mode(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    /** Every vanilla sword: the default knife items. */
    public static final List<String> SWORDS = List.of("minecraft:wooden_sword", "minecraft:stone_sword", "minecraft:copper_sword",
            "minecraft:iron_sword", "minecraft:golden_sword", "minecraft:diamond_sword", "minecraft:netherite_sword");
    private static final List<String> AXES = List.of("minecraft:wooden_axe", "minecraft:stone_axe", "minecraft:copper_axe",
            "minecraft:iron_axe", "minecraft:golden_axe", "minecraft:diamond_axe", "minecraft:netherite_axe");

    private final EnumSetting<Type> type = add(new EnumSetting<>("type", "Knife", Type.KARAMBIT));
    private final EnumSetting<Finish> finish = add(new EnumSetting<>("finish", "Finish", Finish.EMERALD));
    private final NumberSetting size = add(new NumberSetting("size", "Size", 1.0, 0.7, 1.3, 0.05).unit("x"));
    private final BoolSetting flourish = add(new BoolSetting("draw_flourish", "Pull-out animation", true)
            .describe("Every knife has its own way of coming out when you switch to it"));
    private final BoolSetting arm = add(new BoolSetting("show_arm", "Show my hand", false).describe("Your own arm, with your skin, holds the knife in first person"));
    private final BoolSetting drawSound = add(new BoolSetting("draw_sound", "Pull-out sound", true).describe("A quiet click of metal as the knife comes out. Only you hear it"));
    private final BoolSetting shine = add(new BoolSetting("shine", "Enchanted shine", false)
            .describe("Show the enchantment shine on the knife when the item is enchanted"));
    private final EnumSetting<Mode> mode = add(new EnumSetting<>("mode", "Knife is", Mode.ITEMS)
            .describe("Slots: whatever you hold in the chosen hotbar slots. Items: the items in the list. Slots or Items: either one."));
    private final BoolSetting general = add(new BoolSetting("general", "Knife on these items", true)
            .describe("The items below get the knife you chose. Off: only items you gave a look of their own"));
    private final BoolSetting[] slots = new BoolSetting[9];

    {
        for (int i = 0; i < 9; i++) {
            slots[i] = add(new BoolSetting("slot_" + (i + 1), "Hotbar slot " + (i + 1), false)
                    .describe("Whatever you hold in hotbar slot " + (i + 1) + " counts as a knife")
                    .visibleWhen(() -> mode.get() != Mode.ITEMS));
        }
    }

    private final ListSetting items = add(new ListSetting("items", "Knife items", SWORDS, 64, 80)
            .normalizer(Knives::normalizeItemId).displayer(Knives::itemName).placeholder("item id, e.g. iron_sword")
            .describe("Items that count as knives. Type an item id (like stick or minecraft:trident) and press Add.")
            .visibleWhen(() -> mode.get() != Mode.SLOTS));
    private final ActionSetting addHeld = add(new ActionSetting("add_held", "Add held item", "Add held item", this::addHeldItem)
            .visibleWhen(() -> mode.get() != Mode.SLOTS));
    /** Items with a knife of their own: {@code minecraft:stick=TANTO/FADE}, or {@code minecraft:iron_sword=NONE} to leave one alone. */
    private final ListSetting looks = add(new ListSetting("looks", "Knives per item", List.of(), 256, 160)
            .normalizer(Knives::normalizeLook).visibleWhen(() -> false));
    private final EnumSetting<Applies> applies = add(new EnumSetting<>("applies", "Replace", Applies.SWORDS)
            .visibleWhen(() -> false).onChange(this::migrateApplies));

    public Knives() {
        super("knives", "CS Knife", "Turn any item in your hotbar into a detailed 3D knife with its own animations (looks only).",
                Category.PLAYER, false, "knife", "karambit", "butterfly", "balisong", "bayonet", "stiletto", "sword skin", "3d swords",
                "cs:go", "csgo", "knife skins", "knife slots", "knife items", "kukri", "kunai",
                "tanto", "switchblade", "bowie", "star wand", "wand");
    }

    /** The knife an item is shown as. */
    public record Held(Type type, Finish finish) {}

    @Nullable
    private static String normalizeLook(String raw) {
        int eq = raw.indexOf('=');
        String id = eq < 0 ? null : normalizeItemId(raw.substring(0, eq));
        if (id == null) {
            return null;
        }
        String v = raw.substring(eq + 1).strip().toUpperCase(Locale.ROOT);
        Held h = parse(v);
        return v.equals("NONE") ? id + "=NONE" : h == null ? null : id + "=" + h.type.name() + "/" + h.finish.name();
    }

    @Nullable
    private static Held parse(String v) {
        int slash = v.indexOf('/');
        try {
            return slash < 0 ? null : new Held(Type.valueOf(v.substring(0, slash)), Finish.valueOf(v.substring(slash + 1)));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private List<String> looksSource;
    private java.util.Map<String, java.util.Optional<Held>> looksMap = java.util.Map.of();

    /** Every item with its own choice; empty means "never a knife". */
    private java.util.Map<String, java.util.Optional<Held>> own() {
        if (looksSource != looks.get()) {
            looksSource = looks.get();
            java.util.Map<String, java.util.Optional<Held>> m = new java.util.HashMap<>();
            for (String s : looksSource) {
                int eq = s.indexOf('=');
                m.put(s.substring(0, eq), java.util.Optional.ofNullable(parse(s.substring(eq + 1))));
            }
            looksMap = m;
        }
        return looksMap;
    }

    /** Gives one item its own knife. */
    public void setLook(String itemId, Type t, Finish f) {
        putLook(itemId, t.name() + "/" + f.name());
    }

    private static final List<String> PICKAXES = List.of("minecraft:wooden_pickaxe", "minecraft:stone_pickaxe", "minecraft:copper_pickaxe",
            "minecraft:iron_pickaxe", "minecraft:golden_pickaxe", "minecraft:diamond_pickaxe", "minecraft:netherite_pickaxe");

    /** Whether the Star Wand is on your pickaxes. */
    public boolean wandOnPickaxes() {
        return PICKAXES.stream().allMatch(id -> lookOf(id) instanceof Held h && h.type == Type.STAR_WAND);
    }

    /** Puts the Star Wand on every pickaxe, or takes it off again. */
    public void wandOnPickaxes(boolean on) {
        if (on && !isEnabled()) {
            // Only the wand was asked for: swords stay swords until you choose a knife.
            general.set(false);
        }
        for (String id : PICKAXES) {
            if (on) {
                setLook(id, Type.STAR_WAND, finish.get());
            } else {
                clearLook(id);
            }
        }
    }

    /** Whether you hold something that is shown as the Star Wand. */
    public boolean holdingWand() {
        return mainHand() instanceof Held h && h.type == Type.STAR_WAND;
    }

    /** This item is never shown as a knife. */
    public void setNoKnife(String itemId) {
        putLook(itemId, "NONE");
    }

    /** Back to the general rule for this item. */
    public void clearLook(String itemId) {
        putLook(itemId, null);
    }

    private void putLook(String itemId, @Nullable String value) {
        List<String> l = new java.util.ArrayList<>(looks.get());
        l.removeIf(s -> s.startsWith(itemId + "="));
        if (value != null) {
            l.add(itemId + "=" + value);
        }
        looks.set(l);
        Aqua.config().markDirty();
    }

    public boolean hasOwnLook(String itemId) {
        return own().containsKey(itemId);
    }

    /** What an item is shown as by its own choice or the item list, not looking at hotbar slots. Null: not a knife. */
    @Nullable
    public Held lookOf(String itemId) {
        java.util.Optional<Held> o = own().get(itemId);
        if (o != null) {
            return o.orElse(null);
        }
        return general.on() && mode.get() != Mode.SLOTS && items.contains(itemId) ? new Held(type.get(), finish.get()) : null;
    }

    @Nullable private String picked;

    /** The item the menu is choosing a knife for, or null for the general one. */
    @Nullable
    public String picked() {
        return picked;
    }

    public void pick(@Nullable String itemId) {
        picked = itemId;
    }

    public boolean pullOut() {
        return flourish.on();
    }

    public boolean drawSound() {
        return drawSound.on();
    }

    public boolean arm() {
        return arm.on();
    }

    public float sizeOf() {
        return size.f();
    }

    /** Whether the enchantment shine shows on the knife. */
    public boolean shines(ItemStack stack, boolean main) {
        dev.aqua.client.module.visual.ItemGlow glow = Aqua.module(dev.aqua.client.module.visual.ItemGlow.class);
        return shine.on() && (stack.hasGlint() || glow != null && glow.isEnabled() && (main || glow.offhand()));
    }

    public static int shownMainSlot() {
        return shownMainSlot;
    }

    public static void countDrawn(boolean main) {
        drawn++;
        if (main) {
            drawnMain++;
        }
    }

    /** Configs from before the item list: "Swords and axes" becomes the axes added to the list. */
    private void migrateApplies(Applies v) {
        if (v == Applies.SWORDS_AXES) {
            for (String axe : AXES) {
                items.add(axe);
            }
            applies.set(Applies.SWORDS);
        }
    }

    public Type type() {
        return type.get();
    }

    public void select(Type t) {
        general.set(true);
        type.set(t);
    }

    public Mode mode() {
        return mode.get();
    }

    public ListSetting items() {
        return items;
    }

    /** Hotbar slot toggle (0-8). */
    public BoolSetting slot(int index) {
        return slots[index];
    }

    /** "diamond_sword" or "minecraft:diamond_sword" -> "minecraft:diamond_sword" if that item exists, else null. */
    @Nullable
    static String normalizeItemId(String raw) {
        String s = raw.strip().toLowerCase(Locale.ROOT).replace(' ', '_');
        Identifier id = Identifier.tryParse(s.contains(":") ? s : "minecraft:" + s);
        if (id == null || !Registries.ITEM.containsId(id)) {
            return null;
        }
        return id.toString();
    }

    public static String itemName(String id) {
        Identifier i = Identifier.tryParse(id);
        if (i == null || !Registries.ITEM.containsId(i)) {
            return id;
        }
        String name = Registries.ITEM.get(i).getName().getString();
        return i.getNamespace().equals("minecraft") ? name : name + " (" + i.getNamespace() + ")";
    }

    private void addHeldItem() {
        if (mc.player == null || mc.player.getMainHandStack().isEmpty()) {
            Aqua.notifications().warn(name(), "Hold the item you want to add in your main hand");
            return;
        }
        String id = Registries.ITEM.getId(mc.player.getMainHandStack().getItem()).toString();
        if (items.contains(id)) {
            Aqua.notifications().info(name(), itemName(id) + " is already a knife");
        } else if (items.add(id)) {
            Aqua.notifications().success(name(), itemName(id) + " now counts as a knife");
        } else {
            Aqua.notifications().warn(name(), "The knife item list is full");
        }
    }

    /**
     * Whether a held item counts as a knife under the module's settings.
     *
     * @param hotbarSlot the hotbar slot (0-8) the item is held from, or -1 for the off hand
     */
    public boolean countsAsKnife(ItemStack stack, int hotbarSlot) {
        return look(stack, hotbarSlot) != null;
    }

    /** The knife a held item is shown as, or null. An item's own choice comes before the general rule. */
    @Nullable
    public Held look(ItemStack stack, int hotbarSlot) {
        if (!isEnabled() || stack.isEmpty()) {
            return null;
        }
        String id = Registries.ITEM.getId(stack.getItem()).toString();
        java.util.Optional<Held> chosen = own().get(id);
        if (chosen != null) {
            return chosen.orElse(null);
        }
        if (!general.on()) {
            return null;
        }
        boolean bySlot = hotbarSlot >= 0 && hotbarSlot < 9 && slots[hotbarSlot].on();
        boolean byItem = items.contains(id);
        boolean knife = switch (mode.get()) {
            case SLOTS -> bySlot;
            case ITEMS -> byItem;
            case EITHER -> bySlot || byItem;
        };
        return knife ? new Held(type.get(), finish.get()) : null;
    }

    private static int shownMainSlot = -1;

    /** Called when the first-person main hand catches up with the selected slot. */
    public static void setShownMainSlot(int slot) {
        shownMainSlot = slot;
    }

    /**
     * The knife a stack your own player is drawn holding in this hand context is shown as, or null. The
     * main hand is judged by its hotbar slot (in first person, the slot the hand is still showing while
     * you switch); the off hand has no hotbar slot.
     */
    @Nullable
    public Held look(ItemStack stack, ItemDisplayContext ctx, net.minecraft.entity.player.PlayerEntity player) {
        boolean right = ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        boolean main = right == (player.getMainArm() == net.minecraft.util.Arm.RIGHT);
        int slot = -1;
        if (main) {
            slot = ctx.isFirstPerson() && shownMainSlot >= 0 ? shownMainSlot : player.getInventory().getSelectedSlot();
        }
        return look(stack, slot);
    }

    /** The knife in your main hand right now, or null. */
    @Nullable
    public Held mainHand() {
        return mc.player == null ? null : look(mc.player.getMainHandStack(), mc.player.getInventory().getSelectedSlot());
    }

    /** Whether the items of the list are shown as the chosen knife. */
    public boolean general() {
        return general.on();
    }

    public Finish finish() {
        return finish.get();
    }

    /** Vanilla "handheld" display transforms (translation in pixels, rotation in degrees). */
    private static float[] transform(ItemDisplayContext ctx) {
        return switch (ctx) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> new float[]{1.13f, 3.2f, 1.13f, 0f, -90f, 25f, 0.68f};
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> new float[]{0f, 4f, 0.5f, 0f, -90f, 55f, 0.85f};
            default -> new float[]{0f, 0f, 0f, 0f, 0f, 0f, 1f};
        };
    }

    /** First person: knives are pulled in towards the screen centre and drawn a little smaller than a sword. */
    private static final float FP_X = -1.5f, FP_Y = 2.5f, FP_SCALE = 0.8f;
    private static final float KARAMBIT_ROT = 150f, KARAMBIT_DX = 1.5f, KARAMBIT_DY = 5.5f;

    private static boolean thirdPersonContext(ItemDisplayContext ctx) {
        return ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    /** How many knives have been submitted for drawing (used by the in-game tests). */
    public static long drawn() {
        return drawn;
    }

    private static long drawn;
    private static long drawnMain;

    /** Knives drawn in your main hand (used by the in-game tests). */
    public static long drawnMain() {
        return drawnMain;
    }

    /**
     * Draws the knife where the vanilla item would be drawn.
     *
     * @param glint whether the item is enchanted
     * @return false while the model is still being built: the normal item is drawn for that moment
     */
    public boolean render(MatrixStack matrices, OrderedRenderCommandQueue queue, ItemDisplayContext ctx, Held held, int light, boolean glint) {
        Type ty = held.type;
        boolean left = ctx.isLeftHand();
        boolean mainSide = mc.player == null || left == (mc.player.getMainArm() == net.minecraft.util.Arm.LEFT);
        boolean thirdPerson = thirdPersonContext(ctx);
        ModelBatch batch = new ModelBatch().light(Mesh.lightFactor(light, 0f)).glint(glint && shine.on() ? 1f : 0f);
        if (!KnifeSkins.add(batch, ty, held.finish.name(), Aqua.theme().accent(), Aqua.theme().accent2(), 1f, new org.joml.Matrix4f(), 0f, 0f)) {
            return false;
        }
        countDrawn(mc.player != null && mainSide);
        float[] t = transform(ctx);
        matrices.push();
        matrices.translate((left ? -t[0] : t[0]) / 16f, t[1] / 16f, t[2] / 16f);
        matrices.multiply(new Quaternionf().rotationXYZ((float) Math.toRadians(t[3]), (float) Math.toRadians(left ? -t[4] : t[4]),
                (float) Math.toRadians(left ? -t[5] : t[5])));
        matrices.scale(t[6], t[6], t[6]);
        matrices.translate(-0.5f, -0.5f, -0.5f);
        // Sword sprites run diagonally from the grip (bottom left) to the tip (top right).
        matrices.translate(6f / 16f, 6f / 16f, 0.5f);
        if (!thirdPerson) {
            // First person: pull the knife in towards the centre of the screen so all of it shows.
            matrices.translate(FP_X / 16f, FP_Y / 16f, 0f);
        }
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-45f));
        float s = size.f() / 16f * (thirdPerson ? 1.3f : FP_SCALE);
        if (ty == Type.KARAMBIT) {
            // Reverse grip: ring on top, claw sweeping down and forward out of the fist.
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(KARAMBIT_ROT));
            matrices.translate(KARAMBIT_DX / 16f, KARAMBIT_DY / 16f, 0f);
        }
        if (ty == Type.SCYTHE) {
            // Carried upright, the blade above the head.
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-65f));
        }
        s *= switch (ty) {
            case KARAMBIT -> 1.12f;
            case BAYONET -> 0.86f;
            case STILETTO, BOWIE, TANTO, KUKRI -> 0.9f;
            case FROST, SUN, VOID, THORN, FANG -> 0.74f;
            case KATANA -> 0.7f;
            case GREATSWORD -> 0.62f;
            case SCYTHE -> 0.46f;
            case STAR_WAND -> 0.62f;
            default -> 1f;
        };
        matrices.scale(s, s, s);
        if (ty == Type.STAR_WAND) {
            // Held a little above its end.
            matrices.translate(0f, -6f, 0f);
        }
        HandAura ha = Aqua.modules().get(HandAura.class);
        int aura = ha != null && !thirdPerson ? ha.outline(!left) : 0;
        if (aura != 0) {
            batch.submitAura(matrices, queue, aura);
        }
        batch.submit(matrices, queue);
        matrices.pop();
        return true;
    }
}
