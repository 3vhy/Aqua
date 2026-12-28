package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nametags: [player head] [media badge] [rank] [name] [health ♥] on a small dark card with an
 * accent line, in place of the vanilla nametag of players. The tag is still drawn by the game's own
 * nametag code, so it keeps the vanilla rules: hidden for invisible players, hidden with F1, only within
 * the usual distance. It is stricter in one point: it never shows through walls.
 *
 * <p>Health is the player's real health (health + absorption) as the server reports it. When the
 * server shows a health score under names, that score is used instead (some servers send other
 * players a fake health). When the server never sent a player's health, none is shown.
 */
public final class PlayerNametags extends Module {
    public enum HealthUnit implements EnumSetting.Displayable {
        HEARTS("Hearts (e.g. 9)"), HP("HP (e.g. 18)");
        final String l;

        HealthUnit(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    /** A piece of the name in one colour (rank prefixes keep their own colours). */
    public record Run(String text, int rgb) {}

    /**
     * What one player's tag shows. {@code skin} is the skin texture for the head ({@code head} says
     * whether to draw it); {@code health} is the text before the heart, or null when it is not shown.
     */
    public record Tag(boolean head, @Nullable Identifier skin, boolean badge, List<Run> name, @Nullable String health,
                      int healthColor, List<Run> extras, List<net.minecraft.client.render.item.ItemRenderState> items, float[] durability,
                      Look look) {
        Tag(boolean head, @Nullable Identifier skin, boolean badge, List<Run> name, @Nullable String health) {
            this(head, skin, badge, name, health, 0xFFFFFFFF, List.of(), List.of(), new float[0], Look.DEFAULT);
        }

        /** The tag as plain text: [H] for the head, [B] for the badge, [\u2665] for the heart (used by the in-game tests). */
        public String describe() {
            StringBuilder sb = new StringBuilder();
            if (head) {
                sb.append("[H] ");
            }
            if (badge) {
                sb.append("[B] ");
            }
            for (Run r : name) {
                sb.append(r.text());
            }
            if (health != null) {
                sb.append(' ').append(health).append(" [\u2665]");
            }
            return sb.toString();
        }
    }

    private final BoolSetting head = add(new BoolSetting("head", "Player head", true).describe("The player's face (with the hat layer)"));
    private final BoolSetting badge = add(new BoolSetting("media_badge", "Media badge", true)
            .describe("The pink media badge in front of the names listed below"));
    private final ListSetting mediaPlayers = add(new ListSetting("media_players", "Media badge players", List.of("3vhy"), 64, 16)
            .normalizer(PlayerNametags::playerName).placeholder("player name").visibleWhen(badge::on)
            .describe("Players who get the media badge. Type a name and press Add."));
    private final BoolSetting health = add(new BoolSetting("show_health", "Health", false)
            .describe("Real health (with absorption). A health score under names, if the server has one, is used instead."));
    private final EnumSetting<HealthUnit> unit = add(new EnumSetting<>("health_unit", "Health as", HealthUnit.HEARTS).visibleWhen(health::on));
    private final BoolSetting background = add(new BoolSetting("background", "Background", true)
            .describe("A subtle dark see-through box behind the tag"));
    private final NumberSetting scale = add(new NumberSetting("scale", "Size", 1.0, 0.5, 2.0, 0.05).unit("x"));
    private final BoolSetting ping = add(new BoolSetting("show_ping", "Ping", false).describe("The player's ping, coloured by how good it is"));
    private final BoolSetting distance = add(new BoolSetting("show_distance", "Distance", false).describe("How far away the player is"));
    private final BoolSetting equipment = add(new BoolSetting("show_equipment", "Armour and held items", false)
            .describe("Small icons above the tag, with enchantment glint and durability bars"));
    public enum HealthColours implements EnumSetting.Displayable {
        GRADIENT("Full to low"), WHITE("White");
        final String l;

        HealthColours(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<HealthColours> healthColours = add(new EnumSetting<>("health_colours", "Health colours", HealthColours.GRADIENT)
            .visibleWhen(health::on));
    private final dev.aqua.client.setting.ColorSetting fullColour = add(new dev.aqua.client.setting.ColorSetting("full_colour", "Full health",
            0xFF7CF29A, false, false).visibleWhen(() -> health.on() && healthColours.is(HealthColours.GRADIENT)));
    private final dev.aqua.client.setting.ColorSetting lowColour = add(new dev.aqua.client.setting.ColorSetting("low_colour", "Low health",
            0xFFFF5A5A, false, false).visibleWhen(() -> health.on() && healthColours.is(HealthColours.GRADIENT)));
    private final NumberSetting opacity = add(new NumberSetting("card_opacity", "Background opacity", 0.80, 0.0, 1.0, 0.05).visibleWhen(background::on));
    private final BoolSetting outline = add(new BoolSetting("text_outline", "Text outline", false));
    private final BoolSetting line = add(new BoolSetting("line", "Accent line", true).describe("Your colour along the lower edge").visibleWhen(background::on));
    private final NumberSetting spacing = add(new NumberSetting("spacing", "Spacing", 1.0, 0.5, 2.0, 0.05).unit("x"));
    private final BoolSetting keepSize = add(new BoolSetting("keep_size", "Same size at any distance", false)
            .describe("Far tags grow so they stay readable (up to 4 times), corrected for your field of view"));
    private final BoolSetting self = add(new BoolSetting("self", "Show my own nametag", false)
            .describe("See your own nametag in third person. Other mods can show it too (Essential's \"Show my nameplate in third-person\" is on by default)."));

    /** Players whose health the server has sent (entity ids); without it the game only has a made-up default. */
    private static final Set<Integer> HEALTH_KNOWN = ConcurrentHashMap.newKeySet();

    public PlayerNametags() {
        super("nametags", "Nametags", "Small dark cards with face, rank and name over players you can see.", Category.RENDER, true,
                "nametag", "name tag", "health", "hearts", "head", "badge", "media", "rank");
    }

    @Nullable
    private static String playerName(String raw) {
        return raw.matches("[A-Za-z0-9_]{1,16}") ? raw : null;
    }

    public ListSetting mediaPlayers() {
        return mediaPlayers;
    }

    public float scale() {
        return scale.f();
    }

    public boolean background() {
        return background.on();
    }

    public boolean showSelf() {
        return self.on();
    }

    /** Called when the server sends an entity's data; remembers that this player's health is real. */
    public static void healthReceived(int entityId) {
        HEALTH_KNOWN.add(entityId);
    }

    /** A new world or server: no health is known yet. */
    public static void resetHealth() {
        HEALTH_KNOWN.clear();
    }

    /** The objective the server shows under player names when it shows health there, else null. */
    @Nullable
    public static ScoreboardObjective belowNameHealth(Scoreboard sb) {
        ScoreboardObjective o = sb.getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
        if (o == null) {
            return null;
        }
        if (o.getRenderType() == ScoreboardCriterion.RenderType.HEARTS) {
            return o;
        }
        String name = (o.getName() + " " + o.getDisplayName().getString()).toLowerCase(Locale.ROOT);
        return name.contains("health") || name.contains("❤") || name.contains("♥") || name.matches(".*\\bhp\\b.*") ? o : null;
    }

    /**
     * The player's health in HP, or -1 when it is not known: from the server's health score under names
     * if there is one, otherwise health + absorption if the server has sent it.
     */
    public float healthOf(PlayerEntity p) {
        Scoreboard sb = p.getEntityWorld().getScoreboard();
        ScoreboardObjective o = belowNameHealth(sb);
        if (o != null) {
            ReadableScoreboardScore s = sb.getScore(p, o);
            return s == null ? -1 : s.getScore();
        }
        boolean known = p == mc.player || HEALTH_KNOWN.contains(p.getId());
        float hp = p.getHealth() + p.getAbsorptionAmount();
        return known && hp > 0 && Float.isFinite(hp) ? hp : -1;
    }

    /**
     * Builds the tag. {@code name} is the name the game would show (with the team prefix, suffix and
     * colours); when the team adds no prefix but the server gives the player a rank in the tab list,
     * that tab-list name is used.
     */
    /** How a tag is drawn (from the settings). */
    public record Look(float opacity, boolean outline, float spacing, float sizeAt, boolean line) {
        static final Look DEFAULT = new Look(0.70f, false, 1f, 1f, true);
    }

    /** Item pictures per player (head, chest, legs, feet, main hand, off hand), reused every frame. */
    private final java.util.Map<Integer, net.minecraft.client.render.item.ItemRenderState[]> itemStates = new java.util.HashMap<>();
    private final java.util.Map<Integer, Long> itemSeen = new java.util.HashMap<>();
    private static final net.minecraft.entity.EquipmentSlot[] SLOTS = {net.minecraft.entity.EquipmentSlot.HEAD,
            net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET,
            net.minecraft.entity.EquipmentSlot.MAINHAND, net.minecraft.entity.EquipmentSlot.OFFHAND};

    public Tag tagFor(PlayerEntity p, Text name) {
        return tagFor(p, name, true);
    }

    /** The tag; {@code withItems} prepares the item pictures too (render thread, while drawing). */
    public Tag tagFor(PlayerEntity p, Text name, boolean withItems) {
        Identifier skin = null;
        if (p instanceof net.minecraft.client.network.AbstractClientPlayerEntity cp) {
            skin = cp.getSkin().body().texturePath();
        }
        String hp = null;
        if (health.on()) {
            float v = healthOf(p);
            if (v >= 0) {
                hp = formatHealth(v);
            }
        }
        int hpColour = 0xFFFFFFFF;
        if (hp != null && healthColours.is(HealthColours.GRADIENT)) {
            float v = healthOf(p);
            float frac = Math.max(0f, Math.min(1f, v / Math.max(1f, p.getMaxHealth())));
            hpColour = dev.aqua.client.render.Colors.lerp(lowColour.color(), fullColour.color(), frac);
        }
        List<Run> extras = new java.util.ArrayList<>();
        if (ping.on() && mc.getNetworkHandler() != null && p != mc.player) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
            if (e != null && e.getLatency() > 0) {
                int ms = e.getLatency();
                extras.add(new Run(ms + "ms", ms < 80 ? 0x7CF29A : ms < 180 ? 0xFFD166 : 0xFF6B6B));
            }
        }
        if (distance.on() && mc.player != null && p != mc.player) {
            extras.add(new Run(Math.round(mc.player.distanceTo(p)) + "m", 0xB8B8C0));
        }
        List<net.minecraft.client.render.item.ItemRenderState> items = List.of();
        float[] dur = new float[0];
        if (withItems && equipment.on() && mc.world != null) {
            var states = itemStates.computeIfAbsent(p.getId(), id -> {
                var arr = new net.minecraft.client.render.item.ItemRenderState[SLOTS.length];
                for (int i = 0; i < arr.length; i++) {
                    arr[i] = new net.minecraft.client.render.item.ItemRenderState();
                }
                return arr;
            });
            itemSeen.put(p.getId(), System.currentTimeMillis());
            List<net.minecraft.client.render.item.ItemRenderState> list = new java.util.ArrayList<>();
            float[] d = new float[SLOTS.length];
            int n = 0;
            for (int i = 0; i < SLOTS.length; i++) {
                net.minecraft.item.ItemStack st = p.getEquippedStack(SLOTS[i]);
                if (st.isEmpty()) {
                    continue;
                }
                mc.getItemModelManager().clearAndUpdate(states[i], st, net.minecraft.item.ItemDisplayContext.GUI, mc.world, p, p.getId() + i);
                list.add(states[i]);
                d[n++] = st.isDamageable() && st.getDamage() > 0 ? 1f - st.getDamage() / (float) st.getMaxDamage() : -1f;
            }
            items = list;
            dur = java.util.Arrays.copyOf(d, n);
        }
        float sizeAt = 1f;
        if (keepSize.on() && mc.player != null) {
            double fov = Math.toRadians(mc.options.getFov().getValue());
            float fovFix = (float) (Math.tan(fov / 2) / Math.tan(Math.toRadians(70) / 2));
            sizeAt = Math.max(1f, Math.min(4f, mc.player.distanceTo(p) / 8f)) * fovFix;
        }
        Look look = new Look(background.on() ? opacity.f() : 0f, outline.on(), spacing.f(), sizeAt, line.on());
        return new Tag(head.on(), skin, badge.on() && hasBadge(p.getGameProfile().name()), runs(rankedName(p, name)), hp, hpColour,
                extras, items, dur, look);
    }

    /** Forgets the item pictures of players that left (or are out of sight for a while). */
    private void forgetOldItems() {
        long now = System.currentTimeMillis();
        itemSeen.entrySet().removeIf(e -> {
            if (now - e.getValue() > 5000) {
                itemStates.remove(e.getKey());
                return true;
            }
            return false;
        });
    }

    /** The text split into runs of one colour each (colour codes in the text are applied). */
    static List<Run> runs(Text text) {
        List<Run> out = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int[] color = {-1};
        text.asOrderedText().accept((index, style, codePoint) -> {
            int c = style.getColor() != null ? style.getColor().getRgb() : 0xFFFFFF;
            if (c != color[0] && cur.length() > 0) {
                out.add(new Run(cur.toString(), color[0]));
                cur.setLength(0);
            }
            color[0] = c;
            cur.appendCodePoint(codePoint);
            return true;
        });
        if (cur.length() > 0) {
            out.add(new Run(cur.toString(), color[0]));
        }
        return out;
    }

    @Override
    public void onWorldChange() {
        itemStates.clear();
    }

    @Override
    public void onTick() {
        // Letters and head pictures are prepared here, outside world drawing.
        if (mc.world == null || mc.player == null) {
            return;
        }
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p.squaredDistanceTo(mc.player) < 64 * 64) {
                dev.aqua.client.render.world.NametagRenderer.prepare(tagFor(p, p.getDisplayName(), false));
            }
        }
        forgetOldItems();
    }

    private boolean hasBadge(String player) {
        for (String n : mediaPlayers.get()) {
            if (n.equalsIgnoreCase(player)) {
                return true;
            }
        }
        return false;
    }

    private Text rankedName(PlayerEntity p, Text name) {
        boolean teamPrefix = p.getScoreboardTeam() != null && !p.getScoreboardTeam().getPrefix().getString().isEmpty();
        if (!teamPrefix && mc.getNetworkHandler() != null) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
            Text tab = e != null ? e.getDisplayName() : null;
            if (tab != null && tab.getString().contains(p.getGameProfile().name()) && !tab.getString().equals(p.getGameProfile().name())) {
                return tab;
            }
        }
        return name;
    }

    String formatHealth(float hp) {
        int half = (int) Math.ceil(hp);
        if (unit.is(HealthUnit.HP)) {
            return Integer.toString(half);
        }
        return half % 2 == 0 ? Integer.toString(half / 2) : (half / 2) + ".5";
    }
}
