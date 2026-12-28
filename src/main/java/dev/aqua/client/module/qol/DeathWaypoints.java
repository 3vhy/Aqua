package dev.aqua.client.module.qol;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.Marker;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.util.Place;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Markers at your own recent death positions ("Latest Death", R1 0:13-0:17), adapted: only your own
 * deaths, recorded locally for the current session. Markers are depth tested.
 */
public final class DeathWaypoints extends Module implements WorldEffect {
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFFFF6B6B, false, false));
    private final NumberSetting keep = add(new NumberSetting("keep", "Remember", 3, 1, 10, 1).unit(" deaths"));

    /** Rows of world, dimension, x, y, z and time, newest first; kept over a restart, never exported. */
    private final StringSetting data = add(new StringSetting("data", "Saved deaths", "", 6000).visibleWhen(() -> false).personal());

    private record Death(String world, String dim, Vec3d pos, long time) {}

    private static final String ROW = "¶";
    private static final String FIELD = "§";
    private String parsedFrom;
    private List<Death> deaths = List.of();
    private boolean dead;

    public DeathWaypoints() {
        super("death_waypoints", "Death Waypoints", "Marks where you last died so you can find your items.", Category.UTILITY, true,
                "waypoint", "death", "grave", "marker");
        hideFromModuleList();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) {
            return;
        }
        boolean isDead = mc.currentScreen instanceof DeathScreen || mc.player.isDead();
        if (isDead && !dead) {
            List<Death> l = new ArrayList<>(all());
            l.add(0, new Death(Place.world(), Place.dimension(), mc.player.getEntityPos(), System.currentTimeMillis()));
            save(l);
        }
        dead = isDead;
    }

    private List<Death> all() {
        if (data.get().equals(parsedFrom)) {
            return deaths;
        }
        List<Death> l = new ArrayList<>();
        for (String row : data.get().split(ROW, -1)) {
            String[] f = row.split(FIELD, -1);
            if (f.length == 6) {
                try {
                    l.add(new Death(f[0], f[1], new Vec3d(Double.parseDouble(f[2]), Double.parseDouble(f[3]), Double.parseDouble(f[4])), Long.parseLong(f[5])));
                } catch (NumberFormatException ignored) {
                    // a damaged row
                }
            }
        }
        parsedFrom = data.get();
        deaths = l;
        return l;
    }

    /** Keeps the newest of each world, and no more than a few dozen in all. */
    private void save(List<Death> l) {
        StringBuilder b = new StringBuilder();
        java.util.Map<String, Integer> perWorld = new java.util.HashMap<>();
        int total = 0;
        for (Death d : l) {
            if (total >= 40 || perWorld.merge(d.world, 1, Integer::sum) > keep.i()) {
                continue;
            }
            total++;
            b.append(b.isEmpty() ? "" : ROW).append(d.world.replace(ROW, " ").replace(FIELD, " ")).append(FIELD).append(d.dim).append(FIELD)
                    .append(Math.round(d.pos.x * 10) / 10.0).append(FIELD).append(Math.round(d.pos.y * 10) / 10.0).append(FIELD)
                    .append(Math.round(d.pos.z * 10) / 10.0).append(FIELD).append(d.time);
        }
        data.set(b.toString());
    }

    public int color() {
        return color.color();
    }

    /** Where you last died in this world, if that was in the dimension you are in; else null. */
    @org.jetbrains.annotations.Nullable
    public Vec3d last() {
        String w = Place.world();
        for (Death d : all()) {
            if (d.world.equals(w)) {
                return d.dim.equals(Place.dimension()) ? d.pos : null;
            }
        }
        return null;
    }

    /** Deaths remembered in this world, all dimensions. */
    public int count() {
        String w = Place.world();
        int n = 0;
        for (Death d : all()) {
            if (d.world.equals(w) && n < keep.i()) {
                n++;
            }
        }
        return n;
    }

    public void clear() {
        data.set("");
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        List<Death> l = all();
        if (mc.world == null || mc.player == null || l.isEmpty()) {
            return;
        }
        String w = Place.world(), dim = Place.dimension();
        int n = 0;
        for (int i = 0; i < l.size() && n < keep.i(); i++) {
            Death d = l.get(i);
            if (!d.world.equals(w)) {
                continue;
            }
            n++;
            if (d.dim.equals(dim)) {
                Marker.draw(fx, vcp, n == 1 ? "Last death" : "Death " + n, d.pos.x, d.pos.y, d.pos.z, color.color(), 120, true, n == 1 ? 1f : 0.6f);
            }
        }
    }
}
