package dev.aqua.client.trapping;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.ChunkStatus;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What you can see for yourself: in front of you, close enough for the game to draw, not invisible,
 * and with nothing solid between your eyes and it (glass is clear). Every Trapping tool asks here
 * first, so none of them shows anything through a wall.
 */
public final class Sight {
    private Sight() {}

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    /** Cosine of the angle from where you look, a little under a wide field of view. */
    private static final double IN_VIEW = Math.cos(Math.toRadians(58));

    public static boolean sees(Entity e) {
        if (mc.player == null || mc.world == null || e == mc.player || e.isRemoved() || e.isInvisibleTo(mc.player) || e.getEntityWorld() != mc.world) {
            return false;
        }
        Vec3d eye = mc.player.getEyePos();
        double d = e.squaredDistanceTo(eye);
        if (d > 128 * 128 || !e.shouldRender(d)) {
            return false;
        }
        var b = e.getBoundingBox();
        double x = (b.minX + b.maxX) / 2;
        double z = (b.minZ + b.maxZ) / 2;
        return clear(eye, new Vec3d(x, b.maxY - b.getLengthY() * 0.12, z)) || clear(eye, new Vec3d(x, (b.minY + b.maxY) / 2, z))
                || clear(eye, new Vec3d(x, b.minY + 0.12, z));
    }

    /** True when a place is in front of you with nothing solid in between. */
    static boolean clear(Vec3d eye, Vec3d to) {
        Vec3d v = to.subtract(eye);
        double len = v.length();
        if (len > 0.8 && v.dotProduct(mc.player.getRotationVec(1f)) / len < IN_VIEW) {
            return false;
        }
        // What the game has not received yet could be a wall: that is not clear sight.
        for (double at = 0; at < len + 8; at += 8) {
            Vec3d p = eye.add(v.multiply(Math.min(1, at / Math.max(len, 1e-6))));
            if (mc.world.getChunk((int) Math.floor(p.x) >> 4, (int) Math.floor(p.z) >> 4, ChunkStatus.FULL, false) == null) {
                return false;
            }
        }
        return mc.world.raycast(new RaycastContext(eye, to, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player)).getType() == HitResult.Type.MISS;
    }

    /** Other players you can see now. */
    public static List<AbstractClientPlayerEntity> players() {
        List<AbstractClientPlayerEntity> out = new ArrayList<>();
        if (mc.world != null) {
            for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
                if (p != mc.player && !p.isSpectator() && p.isAlive() && sees(p)) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    /** The visible player nearest to where you look, within {@code degrees}, or null. */
    @Nullable
    public static AbstractClientPlayerEntity aimed(double degrees) {
        AbstractClientPlayerEntity best = null;
        double most = Math.cos(Math.toRadians(degrees));
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1f);
        for (AbstractClientPlayerEntity p : players()) {
            double dot = p.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look);
            if (dot > most) {
                most = dot;
                best = p;
            }
        }
        return best;
    }

    /** TNT minecarts you can see now. */
    public static List<TntMinecartEntity> carts() {
        List<TntMinecartEntity> out = new ArrayList<>();
        if (mc.world != null) {
            for (Entity e : mc.world.getEntities()) {
                if (e instanceof TntMinecartEntity c && sees(c)) {
                    out.add(c);
                }
            }
        }
        return out;
    }

    public static double distance(PlayerEntity p) {
        return Math.sqrt(mc.player.squaredDistanceTo(p));
    }
}
