package dev.aqua.client.module.qol;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.Marker;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.util.Place;
import net.minecraft.client.render.VertexConsumerProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * Waypoints (reference video): places you mark yourself, shown with a light beam, their name and
 * distance. They are stored per world/server and dimension on this computer only.
 */
public final class Waypoints extends Module implements WorldEffect {
    public record Point(String name, double x, double y, double z, String dim, String world) {}

    /** Separators that survive the text setting (which drops control characters). */
    private static final String ROW = "¶";
    private static final String FIELD = "§";

    private static String clean(String s) {
        return s.replace(ROW, " ").replace(FIELD, " ");
    }

    private final StringSetting data = add(new StringSetting("data", "Saved waypoints", "", 20000).visibleWhen(() -> false).personal());
    private final StringSetting nextName = add(new StringSetting("name", "Name for new waypoints", "Home", 32));
    private final KeySetting addKey = add(new KeySetting("add_key", "Add waypoint key"));
    private final ActionSetting addNow = add(new ActionSetting("add", "Add waypoint here", "Add", this::addHere));
    private final ActionSetting removeNearest = add(new ActionSetting("remove", "Remove nearest", "Remove", this::removeNearest));
    private final ActionSetting clear = add(new ActionSetting("clear", "Clear this world", "Clear", this::clearWorld));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFF52E4F2, false, true));
    private final BoolSetting beam = add(new BoolSetting("beam", "Light beam", true));
    private final BoolSetting distance = add(new BoolSetting("distance", "Show distance", true));
    private final NumberSetting maxDistance = add(new NumberSetting("max_distance", "Show within", 5000, 50, 100000, 50).unit(" m"));

    public Waypoints() {
        super("waypoints", "Waypoints", "Mark places and see them with a beam, their name and distance.", Category.UTILITY, false,
                "waypoint", "marker", "home", "beacon", "base");
    }

    @Override
    public void onKeySetting(KeySetting k) {
        if (k == addKey) {
            addHere();
        }
    }

    private String parsedFrom;
    private List<Point> parsed = List.of();
    private String hereKey;
    private List<Point> here = List.of();

    private List<Point> all() {
        if (data.get().equals(parsedFrom)) {
            return parsed;
        }
        List<Point> l = new ArrayList<>();
        for (String row : data.get().split(ROW, -1)) {
            String[] f = row.split(FIELD, -1);
            if (f.length != 6) {
                continue;
            }
            try {
                l.add(new Point(f[0], Double.parseDouble(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3]), f[4], f[5]));
            } catch (NumberFormatException ignored) {
                // skip a damaged row
            }
        }
        parsedFrom = data.get();
        parsed = l;
        hereKey = null;
        return l;
    }

    private void save(List<Point> l) {
        StringBuilder b = new StringBuilder();
        for (Point p : l) {
            if (!b.isEmpty()) {
                b.append(ROW);
            }
            b.append(clean(p.name)).append(FIELD).append(p.x).append(FIELD).append(p.y).append(FIELD).append(p.z)
                    .append(FIELD).append(p.dim).append(FIELD).append(clean(p.world));
        }
        data.set(b.toString());
    }

    public int color() {
        return color.color();
    }

    /** Waypoints in the world and dimension you are in. */
    public List<Point> here() {
        List<Point> all = all();
        String w = Place.world(), d = Place.dimension(), key = w + '|' + d;
        if (!key.equals(hereKey)) {
            hereKey = key;
            here = all.stream().filter(p -> p.world.equals(w) && p.dim.equals(d)).toList();
        }
        return here;
    }

    public void addHere() {
        if (mc.player == null) {
            return;
        }
        List<Point> l = new ArrayList<>(all());
        String n = nextName.get().isBlank() ? "Waypoint" : nextName.get().trim();
        // The first free name: Home, Home 2, Home 3 ...
        java.util.Set<String> taken = new java.util.HashSet<>();
        here().forEach(p -> taken.add(p.name));
        String name = n;
        for (int i = 2; taken.contains(name); i++) {
            name = n + " " + i;
        }
        l.add(new Point(name, Math.floor(mc.player.getX()) + 0.5, Math.floor(mc.player.getY()), Math.floor(mc.player.getZ()) + 0.5, Place.dimension(), Place.world()));
        save(l);
        Aqua.notifications().info("Waypoint added", name);
    }

    public void removeNearest() {
        if (mc.player == null) {
            return;
        }
        List<Point> l = new ArrayList<>(all());
        Point best = null;
        double bd = Double.MAX_VALUE;
        for (Point p : here()) {
            double d = mc.player.squaredDistanceTo(p.x, p.y, p.z);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        if (best != null) {
            l.remove(best);
            save(l);
            Aqua.notifications().info("Waypoint removed", best.name);
        }
    }

    public void clearWorld() {
        List<Point> l = new ArrayList<>(all());
        l.removeAll(here());
        save(l);
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (mc.world == null || mc.player == null) {
            return;
        }
        int c = color.color();
        List<Point> points = here();
        for (int i = 0; i < points.size(); i++) {
            Point p = points.get(i);
            if (mc.player.squaredDistanceTo(p.x, p.y, p.z) > maxDistance.d() * maxDistance.d()) {
                continue;
            }
            Marker.draw(fx, vcp, p.name, p.x, p.y, p.z, c, beam.on() ? 180 : 0, distance.on(), 1f);
        }
    }
}
