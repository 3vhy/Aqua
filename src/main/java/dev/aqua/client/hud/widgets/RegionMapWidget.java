package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.donut.Regions;
import dev.aqua.client.donut.market.DonutLink;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.qol.DeathWaypoints;
import dev.aqua.client.module.qol.StreamerMode;
import dev.aqua.client.module.qol.Waypoints;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.util.Place;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Donut SMP's region map with your place, your waypoints and your last death on it; elsewhere
 * Minecraft's own regions of 512 blocks. It knows your own position and the places you saved, nothing
 * else: no terrain, players or blocks are shown.
 */
public final class RegionMapWidget extends HudWidget {
    public enum Kind implements EnumSetting.Displayable {
        AUTO("Automatic"), DONUT("Donut SMP"), GRID("512-block regions");
        final String label;

        Kind(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    /** A place on the map: a waypoint or your last death. */
    public record Pin(String name, double x, double z, int color, double away) {}

    private final EnumSetting<Kind> kind = add(new EnumSetting<>("map", "Map", Kind.AUTO));
    private final NumberSetting across = add(new NumberSetting("across", "Donut regions across", 9, 3, 9, 2));
    private final NumberSetting regions = add(new NumberSetting("regions", "Grid regions across", 3, 1, 7, 2));
    private final BoolSetting numbers = add(new BoolSetting("numbers", "Region numbers", true));
    private final BoolSetting waypoints = add(new BoolSetting("waypoints", "Waypoints", true));
    private final BoolSetting names = add(new BoolSetting("names", "Waypoint names", true).visibleWhen(waypoints::on));
    private final NumberSetting nearest = add(new NumberSetting("nearest", "Nearest listed", 3, 0, 6, 1).visibleWhen(waypoints::on));

    private final BoolSetting legend = add(new BoolSetting("legend", "Colour key", true));

    private static final float SIZE = 180f;
    private static final float KEY = 34f;
    private static final float PAD = 8f;
    private static final float ROW = 17f;

    private List<Pin> drawn = List.of();

    public RegionMapWidget() {
        super("region_map", "Region Map", "Donut SMP's regions with you and your waypoints on them; on other servers, Minecraft's 512-block regions.", Icon.GLOBE, false,
                Anchor.BOTTOM_LEFT, 10, -10, "map", "region", "donut", "waypoint", "eu", "na", "asia", "oceania", "minimap");
        hide(align);
    }

    private static boolean hidden() {
        StreamerMode sm = Aqua.modules().get(StreamerMode.class);
        return sm != null && sm.isEnabled() && sm.hideCoordinates();
    }

    private static boolean overworld() {
        return mc.world == null || Place.dimension().equals("minecraft:overworld");
    }

    private boolean donut(boolean preview) {
        return kind.is(Kind.DONUT) || kind.is(Kind.AUTO) && (preview && mc.world == null || overworld() && DonutLink.onDonut());
    }

    /** What you saved in this world and dimension, nearest first. */
    private List<Pin> pins(double px, double pz) {
        if (!waypoints.on() || hidden()) {
            return List.of();
        }
        List<Pin> l = new ArrayList<>();
        if (mc.world == null) {
            l.add(new Pin("Home", px + 1200, pz - 2900, 0xFF52E4F2, 3138));
            l.add(new Pin("Farm", px - 90000, pz + 41000, 0xFF52E4F2, 98899));
            return l;
        }
        Waypoints w = Aqua.modules().get(Waypoints.class);
        for (Waypoints.Point p : w.here()) {
            l.add(new Pin(p.name(), p.x(), p.z(), w.color(), Math.hypot(p.x() - px, p.z() - pz)));
        }
        DeathWaypoints d = Aqua.modules().get(DeathWaypoints.class);
        Vec3d last = d.isEnabled() ? d.last() : null;
        if (last != null) {
            l.add(new Pin("Last death", last.x, last.z, d.color(), Math.hypot(last.x - px, last.z - pz)));
        }
        l.sort(Comparator.comparingDouble(Pin::away));
        return l;
    }

    /** The places on the map in the last frame, nearest first (used by the in-game tests). */
    public List<Pin> drawn() {
        return drawn;
    }

    private double x() {
        return mc.player != null ? mc.player.getX() : 8200;
    }

    private double z() {
        return mc.player != null ? mc.player.getZ() : 61000;
    }

    @Override
    public float width(boolean preview) {
        return SIZE + PAD * 2;
    }

    @Override
    public float height(boolean preview) {
        int n = Math.min(nearest.i(), pins(x(), z()).size());
        return SIZE + PAD * 2 + 22 + (key(preview) ? KEY : 0) + (n == 0 ? 0 : n * ROW + 4);
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        HudKit.surface(ctx, this, 0, 0, width(preview), height(preview), HudKit.CARD_R, alpha);
        boolean donut = donut(preview), secret = hidden(), here = !secret && (!donut || overworld());
        double px = x(), pz = z();
        double cell = donut ? Regions.SIZE : 512;
        int n = donut ? across.i() : regions.i();
        // What is in the middle: you, but Donut's map never shows more than itself.
        double cx = px, cz = pz;
        if (donut) {
            double room = (Regions.ACROSS - n) / 2.0 * cell;
            cx = here ? MathHelper.clamp(px, -room, room) : 0;
            cz = here ? MathHelper.clamp(pz, -room, room) : 0;
        }
        float px1 = (float) (SIZE / (n * cell));
        float mid = PAD + SIZE / 2f;
        HudKit.well(ctx, PAD, PAD, SIZE, SIZE, 9, alpha);
        // The whole map ends exactly at the edge, where a clip would shave off its last pixels.
        boolean whole = donut && n == Regions.ACROSS;
        if (!whole) {
            R2D.pushClip(ctx, PAD, PAD, SIZE + 1, SIZE + 1);
        }
        double edge = donut ? Regions.EDGE : 0;
        int ci = (int) Math.floor((px - edge) / cell), cj = (int) Math.floor((pz - edge) / cell);
        int i0 = (int) Math.floor((cx - n * cell / 2 - edge) / cell), j0 = (int) Math.floor((cz - n * cell / 2 - edge) / cell);
        float side = SIZE / n;
        float number = Math.min(11f, side * 0.44f);
        for (int i = i0; i <= i0 + n; i++) {
            for (int j = j0; j <= j0 + n; j++) {
                float x = mid + (float) (edge + i * cell - cx) * px1, y = mid + (float) (edge + j * cell - cz) * px1;
                boolean mine = here && i == ci && j == cj;
                String label;
                if (donut) {
                    Regions.Region r = Regions.cell(i, j);
                    if (r == null) {
                        continue;
                    }
                    float a = (mine ? 0.80f : 0.42f) * (overworld() ? 1f : 0.5f);
                    Paint.fill(ctx, x + 0.75f, y + 0.75f, side - 1.5f, side - 1.5f, Math.min(5, side * 0.16f), Colors.withAlpha(r.zone().color, a * alpha));
                    label = String.valueOf(r.number());
                } else {
                    if (mine) {
                        Paint.fill(ctx, x + 1, y + 1, side - 2, side - 2, 5, Colors.withAlpha(accentColor(), 0.22f * alpha));
                    }
                    label = secret ? "" : i + " " + j;
                }
                if (!donut || mine) {
                    Paint.border(ctx, x + 0.75f, y + 0.75f, side - 1.5f, side - 1.5f, Math.min(5, side * 0.16f), mine && donut ? 1.4f : 1f,
                            Colors.withAlpha(0xFFFFFFFF, (mine && donut ? 0.9f : 0.12f) * alpha));
                }
                if (numbers.on() && !label.isEmpty() && (donut || side > 30)) {
                    if (donut) {
                        HudKit.textCentered(ctx, this, label, x + side / 2, y + side / 2, number, Weight.SEMIBOLD, Colors.withAlpha(0xFFFFFFFF, (mine ? 1f : 0.78f) * alpha));
                    } else {
                        HudKit.text(ctx, this, label, x + 6, y + 10, 9f, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), 0.8f * alpha));
                    }
                }
            }
        }
        List<Pin> pins = donut && !overworld() ? List.of() : pins(px, pz);
        drawn = pins;
        float ax = clamp(mid + (float) (px - cx) * px1, 7), ay = clamp(mid + (float) (pz - cz) * px1, 7);
        if (here) {
            pins(ctx, pins, cx, cz, px1, mid, ax, ay, alpha);
            arrow(ctx, ax, ay, mc.player != null ? mc.player.getYaw() : 200, 15, alpha);
        }
        if (!whole) {
            R2D.popClip(ctx);
        }
        float cy = PAD + SIZE + 13;
        Regions.Region at = donut && here ? Regions.at(px, pz) : null;
        if (at != null) {
            Paint.circle(ctx, PAD + 7, cy, 3.5f, Colors.withAlpha(at.zone().color, alpha));
        }
        String left = !donut ? "Region" : secret ? "Region" : !overworld() ? "Overworld map" : at == null ? "Past the border" : at.zone().displayName();
        String right = secret ? "Hidden" : !donut ? "r." + ci + "." + cj : at == null ? "" : "Region " + at.number();
        HudKit.text(ctx, this, left, PAD + (at != null ? 16 : 3), cy, HudKit.SMALL, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
        HudKit.textRight(ctx, this, right, PAD + SIZE - 3, cy, HudKit.SMALL, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
        if (key(preview)) {
            Regions.Zone[] z = Regions.Zone.values();
            for (int i = 0; i < z.length; i++) {
                float x = PAD + 7 + i % 3 * 62f, y = cy + 17 + i / 3 * 14f;
                Paint.circle(ctx, x, y, 2.6f, Colors.withAlpha(z[i].color, alpha));
                HudKit.text(ctx, this, z[i].displayName(), x + 7, y, 8.8f, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
            }
            cy += KEY;
        }
        list(ctx, pins(px, pz), px, pz, cy + 13, alpha);
    }

    private boolean key(boolean preview) {
        return legend.on() && donut(preview);
    }

    private static float clamp(float v, float in) {
        return MathHelper.clamp(v, PAD + in, PAD + SIZE - in);
    }

    /** Pins first, then as many names as fit without covering each other or you. */
    private void pins(DrawContext ctx, List<Pin> pins, double cx, double cz, float scale, float mid, float ax, float ay, float alpha) {
        List<float[]> taken = new ArrayList<>();
        taken.add(new float[]{ax - 8, ay - 8, 16, 16});
        float[][] at = new float[pins.size()][];
        for (int i = pins.size() - 1; i >= 0; i--) {
            Pin p = pins.get(i);
            float x = mid + (float) (p.x - cx) * scale, y = mid + (float) (p.z - cz) * scale;
            float bx = clamp(x, 8), by = clamp(y, 8);
            float a = bx == x && by == y ? 1f : 0.65f;
            at[i] = new float[]{bx, by};
            Paint.circle(ctx, bx, by, 5.2f, Colors.withAlpha(0xFF0B0812, 0.55f * a * alpha));
            Paint.circle(ctx, bx, by, 4.4f, Colors.withAlpha(0xFFFFFFFF, a * alpha));
            Paint.circle(ctx, bx, by, 3f, Colors.withAlpha(p.color, a * alpha));
        }
        if (!names.on()) {
            return;
        }
        for (int i = 0; i < pins.size() && i < 12; i++) {
            String s = HudKit.fit(pins.get(i).name, 70, 8.5f, Weight.SEMIBOLD);
            float w = HudKit.width(s, 8.5f, Weight.SEMIBOLD) + 7, h = 12, x = at[i][0], y = at[i][1];
            float[][] tries = {{x + 6, y - h / 2}, {x - 6 - w, y - h / 2}, {x - w / 2, y - 6 - h}, {x - w / 2, y + 6}, {x + 5, y - 5 - h}, {x + 5, y + 5}, {x - 5 - w, y - 5 - h}, {x - 5 - w, y + 5}};
            for (float[] t : tries) {
                if (t[0] < PAD + 1 || t[1] < PAD + 1 || t[0] + w > PAD + SIZE - 1 || t[1] + h > PAD + SIZE - 1
                        || taken.stream().anyMatch(o -> t[0] < o[0] + o[2] && t[0] + w > o[0] && t[1] < o[1] + o[3] && t[1] + h > o[1])) {
                    continue;
                }
                taken.add(new float[]{t[0], t[1], w, h});
                Paint.fill(ctx, t[0], t[1], w, h, 4, Colors.withAlpha(0xFF0B0812, 0.72f * alpha));
                HudKit.textCentered(ctx, this, s, t[0] + w / 2, t[1] + h / 2, 8.5f, Weight.SEMIBOLD, Colors.withAlpha(0xFFFFFFFF, alpha));
                break;
            }
        }
    }

    private void arrow(DrawContext ctx, float x, float y, float yaw, float size, float alpha) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().rotate((float) Math.toRadians(yaw + 180));
        Paint.radial(ctx, 0, 0, size * 0.9f, Colors.withAlpha(0xFF0B0812, 0.75f * alpha));
        R2D.icon(ctx, Icon.HEADING, -size / 2, -size / 2, size, Colors.withAlpha(0xFFFFFFFF, alpha));
        ctx.getMatrices().popMatrix();
    }

    /** The nearest places: name, how far, and which way to turn. */
    private void list(DrawContext ctx, List<Pin> pins, double px, double pz, float y, float alpha) {
        float yaw = mc.player != null ? mc.player.getYaw() : 200;
        for (int i = 0; i < Math.min(nearest.i(), pins.size()); i++) {
            Pin p = pins.get(i);
            float cy = y + 6 + i * ROW;
            Paint.circle(ctx, PAD + 7, cy, 3f, Colors.withAlpha(p.color, alpha));
            HudKit.text(ctx, this, HudKit.fit(p.name, 92, HudKit.SMALL, Weight.MEDIUM), PAD + 16, cy, HudKit.SMALL, Weight.MEDIUM, Colors.withAlpha(Tokens.textPrimary(), 0.92f * alpha));
            HudKit.textRight(ctx, this, far(p.away), PAD + SIZE - 20, cy, HudKit.SMALL, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
            float to = (float) Math.toDegrees(Math.atan2(-(p.x - px), p.z - pz));
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(PAD + SIZE - 9, cy);
            ctx.getMatrices().rotate((float) Math.toRadians(to - yaw));
            R2D.icon(ctx, Icon.HEADING, -6.5f, -6.5f, 13, Colors.withAlpha(0xFFFFFFFF, 0.95f * alpha));
            ctx.getMatrices().popMatrix();
        }
    }

    static String far(double d) {
        return d < 1000 ? Math.round(d) + " m" : String.format(Locale.ROOT, d < 100_000 ? "%.1fk" : "%.0fk", d / 1000);
    }
}
