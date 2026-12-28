package dev.aqua.client.spar;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.world.Difficulty;
import org.jetbrains.annotations.Nullable;

/**
 * Sparring: an opponent to practise against in your own world. It fights you with sword, mace, potions or a UHC kit.
 * It lives on the world your own game runs, so there is nothing it could do on a server you join.
 */
public final class Sparring extends Module {
    public enum Bot implements EnumSetting.Displayable {
        SWORD("Sword Bot"), MACE("Mace Bot"), POT("Pot Bot"), UHC("UHC Bot");
        final String label;

        Bot(String l) {
            label = l;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    /** @param reach how far it hits  @param aim how often a swing in reach lands  @param wait extra ticks between swings  @param power share of the real damage */
    public enum Level implements EnumSetting.Displayable {
        EASY("Easy", 2.4, 0.55f, 9, 0.55f), NORMAL("Normal", 2.7, 0.75f, 4, 0.8f), HARD("Hard", 2.9, 0.9f, 1, 1f), EXPERT("Expert", 3.0, 1f, 0, 1f);
        final String label;
        final double reach;
        final float aim, power;
        final int wait;

        Level(String l, double reach, float aim, int wait, float power) {
            label = l;
            this.reach = reach;
            this.aim = aim;
            this.wait = wait;
            this.power = power;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private final EnumSetting<Bot> bot = add(new EnumSetting<>("bot", "Opponent", Bot.SWORD).describe("Sword: spacing and crits. Mace: wind charges and smashes. Pot: heals with splash potions. UHC: bow, axe, shield and golden apples"));
    private final EnumSetting<Level> level = add(new EnumSetting<>("level", "Difficulty", Level.NORMAL));
    private final NumberSetting rounds = add(new NumberSetting("rounds", "First to", 3, 1, 10, 1).unit(" wins"));
    private final NumberSetting potions = add(new NumberSetting("potions", "Its potions", 8, 1, 30, 1).visibleWhen(() -> bot.is(Bot.POT)));
    private final NumberSetting apples = add(new NumberSetting("apples", "Its golden apples", 3, 0, 10, 1).visibleWhen(() -> bot.is(Bot.UHC)));
    private final BoolSetting armour = add(new BoolSetting("armour", "It wears diamond armour", true));
    private final BoolSetting safe = add(new BoolSetting("safe", "You cannot die", true).describe("A round you lose ends with full health instead of a death. Your things stay with you"));
    private final BoolSetting heal = add(new BoolSetting("heal", "Heal me between rounds", true));

    // Everything below belongs to the world's own thread, apart from the volatile fields.
    @Nullable private SparBot now;
    private int countdown, pause;
    private volatile int yours, its;
    private volatile boolean stop;
    @Nullable private volatile String place;
    private volatile int fights;
    private static boolean registered;
    /** Bots that have just appeared; any but the one that fights was left behind by a crash. */
    private final java.util.List<net.minecraft.entity.Entity> loaded = new java.util.ArrayList<>();

    public Sparring() {
        super("sparring", "Sparring", "Practise against a Sword, Mace, Pot or UHC bot in your own world.", Category.PLAYER, false,
                "bot", "bots", "practice", "training", "duel", "sword bot", "mace bot", "pot bot", "uhc bot", "spar", "pvp");
        add(new ActionSetting("kit", "Kit", "Get a kit", this::kit).describe("Puts what this fight needs into your empty slots. In Creative, or in a world with cheats"));
        if (!registered) {
            registered = true;
            ServerTickEvents.END_SERVER_TICK.register(this::tick);
            ServerLifecycleEvents.SERVER_STOPPING.register(s -> gone());
            ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
                if (e.getCommandTags().contains(SparBot.TAG)) {
                    loaded.add(e);
                }
            });
            ServerLivingEntityEvents.ALLOW_DEATH.register((e, source, amount) -> {
                if (now == null) {
                    return true;
                }
                if (e == now.body) {
                    e.setHealth(1f);
                    over((ServerWorld) e.getEntityWorld(), true);
                    return false;
                }
                if (e == now.rival && countdown <= 0 && pause <= 0) {
                    boolean live = safe.on() && source.getAttacker() == now.body;
                    if (live) {
                        e.setHealth(e.getMaxHealth());
                    }
                    over((ServerWorld) e.getEntityWorld(), false);
                    return !live;
                }
                return true;
            });
        }
    }

    Level level() {
        return level.get();
    }

    boolean armour() {
        return armour.on();
    }

    int potions() {
        return potions.get().intValue();
    }

    int apples() {
        return apples.get().intValue();
    }

    @Override
    protected void onEnable() {
        yours = its = 0;
        stop = false;
        if (mc.world == null || mc.player == null) {
            setEnabled(false, false);
            return;
        }
        MinecraftServer server = mc.getServer();
        if (server == null) {
            Aqua.notifications().warn("Sparring", "The bots train with you in your own worlds, not on servers");
            setEnabled(false, false);
            return;
        }
        if (server.getSaveProperties().getDifficulty() == Difficulty.PEACEFUL) {
            Aqua.notifications().warn("Sparring", "In a peaceful world nothing can hurt you. Choose another difficulty");
        } else if (mc.player.getAbilities().invulnerable) {
            Aqua.notifications().info("Sparring", "Switch to Survival, or the bot cannot hit you");
        }
        place = mc.player.getUuidAsString();
    }

    @Override
    protected void onDisable() {
        stop = true;
        place = null;
    }

    @Override
    public void onWorldChange() {
        setEnabled(false, false);
    }

    private void gone() {
        if (now != null) {
            now.body.discard();
            now = null;
        }
    }

    private void tick(MinecraftServer server) {
        if (!loaded.isEmpty()) {
            for (var e : loaded) {
                if (now == null || now.body != e) {
                    e.discard();
                }
            }
            loaded.clear();
        }
        if (stop) {
            stop = false;
            gone();
        }
        String who = place;
        if (who != null) {
            place = null;
            gone();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(java.util.UUID.fromString(who));
            if (p != null) {
                begin(p);
            }
        }
        if (now == null) {
            return;
        }
        if (now.rival.isRemoved() || now.rival.isDead() || now.rival.getEntityWorld() != now.body.getEntityWorld() || now.body.isRemoved()) {
            // Another world, or you came back from the spawn point: fight there.
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(now.rival.getUuid());
            if (p != null && !p.isDead()) {
                gone();
                begin(p);
            }
            return;
        }
        if (pause > 0) {
            if (--pause == 0) {
                if (yours >= rounds.d() || its >= rounds.d()) {
                    title(yours > its ? "Victory" : "Defeat", yours + " : " + its);
                    gone();
                    mc.execute(() -> setEnabled(false, false));
                } else {
                    ServerPlayerEntity p = now.rival;
                    gone();
                    begin(p);
                }
            }
            return;
        }
        if (countdown > 0) {
            now.stand();
            if (countdown % 20 == 0) {
                title(String.valueOf(countdown / 20), yours + its == 0 ? bot.get().label + ", " + level.get().label : yours + " : " + its);
                now.sound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 1f, 1f);
            }
            if (--countdown == 0) {
                title("Fight", "");
                now.sound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1f, 1.6f);
            }
            return;
        }
        now.tick();
    }

    private void begin(ServerPlayerEntity p) {
        now = SparBot.create(this, bot.get(), p);
        if (now == null) {
            mc.execute(() -> {
                Aqua.notifications().warn("Sparring", "There is no room for the bot here. Find some open ground");
                setEnabled(false, false);
            });
            return;
        }
        if (heal.on()) {
            p.setHealth(p.getMaxHealth());
            p.getHungerManager().setFoodLevel(20);
        }
        fights++;
        countdown = 60;
    }

    private void over(ServerWorld w, boolean won) {
        if (pause > 0 || now == null) {
            return;
        }
        if (won) {
            yours++;
        } else {
            its++;
        }
        pause = 50;
        now.end(won);
        title(won ? "Round won" : "Round lost", yours + " : " + its);
        now.sound(won ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.8f, won ? 1.3f : 0.7f);
    }

    private static void title(String big, String small) {
        mc.execute(() -> {
            mc.inGameHud.setTitleTicks(2, 16, 8);
            mc.inGameHud.setSubtitle(Text.literal(small));
            mc.inGameHud.setTitle(Text.literal(big));
        });
    }

    private void kit() {
        MinecraftServer server = mc.getServer();
        if (server == null || mc.player == null) {
            Aqua.notifications().warn("Sparring", "Kits are for your own worlds");
            return;
        }
        if (!mc.player.isCreative() && !server.getSaveProperties().areCommandsAllowed()) {
            Aqua.notifications().warn("Sparring", "This world has no cheats, so bring your own things");
            return;
        }
        Item[] items = switch (bot.get()) {
            case SWORD -> new Item[]{Items.DIAMOND_SWORD};
            case MACE -> new Item[]{Items.MACE, Items.DIAMOND_SWORD, Items.SHIELD, Items.WIND_CHARGE};
            case POT -> new Item[]{Items.DIAMOND_SWORD, Items.GOLDEN_APPLE};
            case UHC -> new Item[]{Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.SHIELD, Items.BOW, Items.ARROW, Items.GOLDEN_APPLE};
        };
        java.util.UUID me = mc.player.getUuid();
        boolean pot = bot.is(Bot.POT);
        server.execute(() -> {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(me);
            if (p == null) {
                return;
            }
            for (Item i : items) {
                give(p, new ItemStack(i, i == Items.WIND_CHARGE || i == Items.ARROW ? 32 : i == Items.GOLDEN_APPLE ? 3 : 1));
            }
            for (Item i : new Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS}) {
                give(p, new ItemStack(i));
            }
            for (int i = 0; pot && i < 8; i++) {
                give(p, SparBot.healing());
            }
        });
    }

    /** Into an empty slot only: nothing you carry is replaced or dropped. */
    private static void give(ServerPlayerEntity p, ItemStack stack) {
        int slot = p.getInventory().getEmptySlot();
        if (slot >= 0) {
            p.getInventory().setStack(slot, stack);
        }
    }

    // ------------------------------------------------------------------ for the in-game tests

    /** Rounds begun, your wins, its wins. */
    public int[] score() {
        return new int[]{fights, yours, its};
    }

    /** Swings, hits, potions or apples used, launches of the bot that fights now; null without one. */
    public int @Nullable [] report() {
        SparBot b = now;
        return b == null ? null : new int[]{b.swings, b.hits, b.healed, b.launches, Math.round(b.body.getHealth()), b.shots};
    }
}
