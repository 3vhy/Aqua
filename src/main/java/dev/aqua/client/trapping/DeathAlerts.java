package dev.aqua.client.trapping;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.notify.Notification;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads death messages the server writes in chat and tells you who died. */
public final class DeathAlerts extends Module {
    /** @param by who did it, or null */
    public record Death(String who, @Nullable String by, String line, long at) {}

    private final BoolSetting popup = add(new BoolSetting("popup", "Notification", true));
    private final BoolSetting sound = add(new BoolSetting("sound", "Sound", true));
    private final BoolSetting own = add(new BoolSetting("own", "Also your own deaths", false));
    private final StringSetting only = add(new StringSetting("only", "Only these players", "", 300));

    private static final Pattern PLAIN = Pattern.compile("^[^A-Za-z0-9_.]*(\\.?[A-Za-z0-9_]{2,16}) (?:was (?:slain|shot|killed|blown|pummeled|fireballed|stung|impaled|burn|squash|skewer|frozen|obliterated|poked|doomed|struck|roast|squished|prick|smash|spear|crushed|knocked)|"
            + "blew|died|fell|hit the ground|burned|drowned|went (?:up|off)|"
            + "walked into|suffocated|starved|froze|experienced|discovered|didn't want|left the confines|withered|tried to swim|went out).*");
    private static final Pattern BY = Pattern.compile("\\b(?:by|escape|to|of|fighting) (\\.?[A-Za-z0-9_]{2,16})\\b");
    private static final List<Death> DEATHS = new ArrayList<>();

    public DeathAlerts() {
        super("death_alerts", "Death Alerts", "Tells you when a player died, from the server's own death messages in chat.", Category.TRAPPING, false,
                "death", "died", "kill", "trap", "chat");
        only.describe("Names with commas; empty means everyone");
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && isEnabled()) {
                try {
                    hear(message);
                } catch (RuntimeException e) {
                    Problems.report("Death Alerts could not read a message", e);
                }
            }
        });
    }

    /** Deaths heard this session, newest first. */
    public static List<Death> deaths() {
        return DEATHS;
    }

    private void hear(Text message) {
        Death d = read(message);
        if (d == null || mc.player == null) {
            return;
        }
        String me = mc.player.getGameProfile().name();
        if (d.who().equalsIgnoreCase(me) && !own.on()) {
            return;
        }
        if (!only.get().isBlank()) {
            boolean listed = false;
            for (String n : only.get().split(",")) {
                listed |= n.strip().equalsIgnoreCase(d.who());
            }
            if (!listed) {
                return;
            }
        }
        DEATHS.add(0, d);
        while (DEATHS.size() > 50) {
            DEATHS.remove(DEATHS.size() - 1);
        }
        if (popup.on()) {
            String by = d.by() == null ? d.line().replace(d.who() + " ", "") : d.by().equalsIgnoreCase(me) ? "You did it" : "By " + d.by();
            Aqua.notifications().push(new Notification(d.who() + " died", by, Icon.SKULL, Notification.Kind.INFO, 5000, null, 1f));
        }
        if (sound.on()) {
            mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 0.8f, 0.8f);
        }
    }

    /** The death a message tells of, or null. */
    @Nullable
    static Death read(Text t) {
        String line = t.getString().replaceAll("§.", "").strip();
        TranslatableTextContent c = death(t);
        long now = System.currentTimeMillis();
        if (c != null && c.getArgs().length > 0) {
            String who = name(c.getArgs()[0]);
            String by = c.getArgs().length > 1 ? name(c.getArgs()[1]) : null;
            return known(who) ? new Death(who, by, line, now) : null;
        }
        // Servers with their own chat send plain text: it must start with a player's name.
        Matcher m = PLAIN.matcher(line);
        if (line.length() > 160 || !m.matches() || !known(m.group(1))) {
            return null;
        }
        Matcher b = BY.matcher(line.substring(m.end(1)));
        String by = null;
        while (b.find()) {
            if (known(b.group(1))) {
                by = b.group(1);
            }
        }
        return new Death(m.group(1), by, line, now);
    }

    @Nullable
    private static TranslatableTextContent death(Text t) {
        if (t.getContent() instanceof TranslatableTextContent c && c.getKey().startsWith("death.")) {
            return c;
        }
        for (Text s : t.getSiblings()) {
            TranslatableTextContent c = death(s);
            if (c != null) {
                return c;
            }
        }
        return null;
    }

    private static String name(Object o) {
        return (o instanceof Text t ? t.getString() : String.valueOf(o)).strip();
    }

    /** Only players on this server count, not pets, mobs or words. */
    private static boolean known(String name) {
        if (mc.getNetworkHandler() == null || name.isEmpty()) {
            return false;
        }
        String n = name.toLowerCase(Locale.ROOT);
        return mc.getNetworkHandler().getPlayerList().stream().anyMatch(p -> p.getProfile().name().toLowerCase(Locale.ROOT).equals(n));
    }
}
