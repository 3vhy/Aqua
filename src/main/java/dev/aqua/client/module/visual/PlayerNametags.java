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
 * Nametags: [player head] [media badge] [rank] [name] [health ♥] on a subtle dark box, in place of the
 * vanilla nametag of players. The tag is still drawn by the game's own nametag code, so it keeps the
 * vanilla rules: dimmed and hidden behind walls while the player sneaks, hidden for invisible players,
 * hidden with F1, and only within the usual distance.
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
    public record Tag(boolean head, @Nullable Identifier skin, boolean badge, List<Run> name, @Nullable String health) {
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
    private final BoolSetting health = add(new BoolSetting("health", "Health", true)
            .describe("Real health (with absorption). A health score under names, if the server has one, is used instead."));
    private final EnumSetting<HealthUnit> unit = add(new EnumSetting<>("health_unit", "Health as", HealthUnit.HEARTS).visibleWhen(health::on));
    private final BoolSetting background = add(new BoolSetting("background", "Background", true)
            .describe("A subtle dark see-through box behind the tag"));
    private final NumberSetting scale = add(new NumberSetting("scale", "Size", 1.0, 0.5, 2.0, 0.05).unit("x"));
    private final BoolSetting self = add(new BoolSetting("self", "Show my own nametag", false)
            .describe("See your own nametag in third person. Other mods can show it too (Essential's \"Show my nameplate in third-person\" is on by default)."));

    /** Players whose health the server has sent (entity ids); without it the game only has a made-up default. */
    private static final Set<Integer> HEALTH_KNOWN = ConcurrentHashMap.newKeySet();

    public PlayerNametags() {
        super("nametags", "Nametags", "Player nametags with head, media badge, rank, name and health.", Category.VISUALS, false,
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
    public Tag tagFor(PlayerEntity p, Text name) {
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
        return new Tag(head.on(), skin, badge.on() && hasBadge(p.getGameProfile().name()), runs(rankedName(p, name)), hp);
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
    public void onTick() {
        // Letters and head pictures are prepared here, outside world drawing.
        if (mc.world == null || mc.player == null) {
            return;
        }
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p.squaredDistanceTo(mc.player) < 64 * 64) {
                dev.aqua.client.render.world.NametagRenderer.prepare(tagFor(p, p.getDisplayName()));
            }
        }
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
