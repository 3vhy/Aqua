package dev.aqua.client.spatial.vr.app;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.social.Friends;
import dev.aqua.client.social.Social;
import dev.aqua.client.spatial.vr.UiContent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Friends: who is online, with join, message and call; and the names you marked on this computer. */
public final class FriendsContent extends UiContent {
    private record Row(String name, String text, boolean online, @Nullable Social.Friend friend) {}

    /** The friend whose join button was pressed once; the second press joins. */
    @Nullable private String sure;
    private long sureAt;

    @Override
    public String title() {
        return "Friends";
    }

    @Override
    public Icon icon() {
        return Icon.USER;
    }

    @Override
    public int[] size() {
        return new int[]{460, 420};
    }

    @Override
    public float metres() {
        return 1.6f;
    }

    @Override
    public String saveKey() {
        return "friends";
    }

    @Override
    public float idleRate() {
        return 2;
    }

    private static List<Row> rows() {
        List<Row> out = new ArrayList<>();
        for (Social.Friend f : Social.friends()) {
            out.add(new Row(f.name(), f.online() ? f.server() != null ? "Playing on " + f.server() : f.status().isBlank() ? "Online" : f.status() : "Offline", f.online(), f));
        }
        out.sort((a, b) -> Boolean.compare(b.online, a.online));
        var net = MinecraftClient.getInstance().getNetworkHandler();
        for (String name : Friends.all()) {
            if (out.stream().noneMatch(r -> r.name.equalsIgnoreCase(name))) {
                boolean here = net != null && net.getPlayerListEntry(name) != null;
                out.add(new Row(name, here ? "On this server" : "Not on this server", here, null));
            }
        }
        return out;
    }

    @Override
    protected void draw(DrawContext ctx, float w, float h, float delta) {
        header(ctx, "Friends", 28, 36);
        boolean on = Social.state() == Social.State.ONLINE;
        String state = switch (Social.state()) {
            case ONLINE -> "Online";
            case CONNECTING -> "Connecting";
            case ERROR -> Social.stateText();
            case OFF -> "Aqua network is off";
        };
        float sw = Math.min(210, R2D.width(state, 11, MEDIUM));
        R2D.textRight(ctx, AquaFont.ellipsize(state, 210, 11, MEDIUM), w - 28, 36, 11, MEDIUM, SOFT);
        R2D.circle(ctx, w - 28 - sw - 9, 36, 3.5f, on ? 0xFF43D17A : Social.state() == Social.State.ERROR ? 0xFFFF6A5E : 0xFF8C95A1);
        List<Row> rows = rows();
        if (rows.isEmpty()) {
            empty(ctx, Icon.USER, "No friends yet", "Add friends in the Aqua menu under Profile. They are shown here with what they are playing.", w / 2, h / 2);
            return;
        }
        float row = 54, top = 64, vh = h - top - 20, off = scrolled(rows.size() * row - vh);
        R2D.pushClip(ctx, 20, top, w - 40, vh);
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            float y = top + i * row - off;
            if (y < top - row || y > top + vh) {
                continue;
            }
            boolean seen = y > top - 12 && y + row < top + vh + 14;
            R2D.round(ctx, 24, y, w - 48, row - 7, 14, Colors.withAlpha(0xFFFFFF, 0.07f));
            int hue = 0xFF000000 | java.awt.Color.HSBtoRGB((r.name.toLowerCase(java.util.Locale.ROOT).hashCode() & 255) / 255f, 0.45f, 0.78f);
            R2D.roundGradientV(ctx, 33, y + 8, 31, 31, 15.5f, Colors.lerp(hue, 0xFFFFFFFF, 0.2f), hue);
            R2D.textCentered(ctx, r.name.isEmpty() ? "?" : r.name.substring(0, 1).toUpperCase(java.util.Locale.ROOT), 48.5f, y + 23.5f, 14, SEMI, 0xFFFFFFFF);
            if (r.online) {
                R2D.circle(ctx, 60, y + 35, 5.5f, 0xFF22272E);
                R2D.circle(ctx, 60, y + 35, 4, 0xFF43D17A);
            }
            Social.Friend f = r.friend;
            float room = w - 48 - 60 - (f != null && f.online() ? 150 : 10);
            R2D.textMid(ctx, AquaFont.ellipsize(r.name, room, 13, MEDIUM), 76, y + 16, 13, MEDIUM, INK);
            R2D.textMid(ctx, AquaFont.ellipsize(r.text, room, 10, REGULAR), 76, y + 32, 10, REGULAR, SOFT);
            if (f != null && seen) {
                float bx = w - 44;
                round(ctx, "m" + f.id(), Icon.EDIT, bx, y + 23, 14, false, () -> Social.message(f));
                if (f.online()) {
                    round(ctx, "c" + f.id(), Icon.BELL, bx - 36, y + 23, 14, false, () -> Social.call(f, false));
                    if (f.canJoin()) {
                        boolean ask = f.id().equals(sure) && System.nanoTime() - sureAt < 4_000_000_000L;
                        button(ctx, "j" + f.id(), null, ask ? "Sure?" : "Join", bx - 112, y + 11, 54, 25, ask, () -> {
                            if (ask) {
                                Social.join(f);
                            } else {
                                sure = f.id();
                                sureAt = System.nanoTime();
                            }
                        });
                    }
                }
            }
        }
        R2D.popClip(ctx);
    }
}
