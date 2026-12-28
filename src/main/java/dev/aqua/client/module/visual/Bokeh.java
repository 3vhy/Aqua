package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Bokeh: what you look at is sharp, what lies behind it melts into soft discs of light. The focus glides, like a real lens. */
public final class Bokeh extends Module {
    private final NumberSetting radius = add(new NumberSetting("blur", "Blur", 18.0, 4.0, 34.0, 1).unit("px"));
    private final NumberSetting light = add(new NumberSetting("light", "Discs of light", 1.0, 0.0, 2.0, 0.05));
    private final NumberSetting range = add(new NumberSetting("range", "Sharp range", 0.35, 0.1, 1.5, 0.05).describe("How much before and behind the focus stays sharp"));
    private final NumberSetting speed = add(new NumberSetting("speed", "Focus speed", 6, 1, 20, 1));
    private float now = 6;
    private long last;

    public Bokeh() {
        super("bokeh", "Bokeh", "Sharp where you look, soft discs of light behind.", Category.RENDER, false, "focus", "blur", "lens", "depth of field");
    }

    /** Distance of what is in focus, in blocks. */
    public float focus() {
        long t = System.nanoTime();
        float dt = last == 0 ? 1 : Math.min(0.2f, (t - last) / 1e9f);
        last = t;
        float want = Math.max(0.8f, Math.min(90, target()));
        // Glides in distances' own scale: from 2 to 4 blocks takes as long as from 20 to 40.
        now = (float) Math.exp(Math.log(now) + (Math.log(want) - Math.log(now)) * Math.min(1, dt * speed.f()));
        return now;
    }

    private float target() {
        Entity e = mc.getCameraEntity();
        if (e == null || mc.world == null) {
            return 8;
        }
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        if (!mc.options.getPerspective().isFirstPerson()) {
            return (float) cam.distanceTo(e.getEntityPos().add(0, e.getHeight() * 0.7, 0));
        }
        if (mc.crosshairTarget instanceof EntityHitResult h) {
            return (float) cam.distanceTo(h.getPos());
        }
        Vec3d to = cam.add(e.getRotationVec(1).multiply(90));
        Vec3d end = to;
        HitResult hit = mc.world.raycast(new RaycastContext(cam, to, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.ANY, e));
        if (hit.getType() != HitResult.Type.MISS) {
            end = hit.getPos();
        }
        // Whoever stands in the middle of the picture comes first.
        EntityHitResult body = net.minecraft.entity.projectile.ProjectileUtil.raycast(e, cam, end, e.getBoundingBox().stretch(end.subtract(cam)).expand(1), o -> !o.isSpectator() && !o.isInvisible(), cam.squaredDistanceTo(end));
        return (float) cam.distanceTo(body != null ? body.getPos() : end);
    }

    public float radius() {
        return radius.f();
    }

    public float light() {
        return light.f();
    }

    public float range() {
        return range.f();
    }
}
