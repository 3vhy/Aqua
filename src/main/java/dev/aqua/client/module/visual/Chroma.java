package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;

/**
 * Chroma: the world turns grey and colour stays in a circle around you, blooming again for a while
 * wherever you walked (drawn by {@link dev.aqua.client.render.WorldFx}). Only your own view changes.
 */
public final class Chroma extends Module {
    private final NumberSetting radius = add(new NumberSetting("radius", "Colour radius", 7, 3, 18, 0.5).unit(" blocks")
            .describe("How far colour reaches around you"));
    private final BoolSetting trail = add(new BoolSetting("trail", "Colour where you walk", true)
            .describe("Colour lingers on the ground behind you and fades back to grey"));
    private final NumberSetting fade = add(new NumberSetting("fade", "Trail time", 6, 1, 15, 0.5).unit(" s")
            .visibleWhen(trail::on));
    private final NumberSetting strength = add(new NumberSetting("strength", "Grey amount", 1.0, 0.3, 1.0, 0.05)
            .describe("1 is fully grey; lower keeps some colour everywhere"));
    private final BoolSetting lilac = add(new BoolSetting("lilac", "Lilac grey", true)
            .describe("A faint cool tint in the grey, as in the reference"));

    private record Step(Vec3d pos, long time) {}

    private final ArrayDeque<Step> steps = new ArrayDeque<>();

    public Chroma() {
        super("chroma", "Chroma", "The world waltzes in grey, and colour blooms wherever you walk.", Category.RENDER, false,
                "grey", "gray", "black and white", "monochrome", "desaturate", "colour", "color");
    }

    @Override
    protected void onDisable() {
        steps.clear();
    }

    @Override
    public void onTick() {
        if (mc.player == null || !trail.on()) {
            steps.clear();
            return;
        }
        long now = System.currentTimeMillis();
        long life = (long) (fade.get() * 1000);
        while (!steps.isEmpty() && now - steps.peekFirst().time() > life) {
            steps.pollFirst();
        }
        Vec3d p = mc.player.getEntityPos();
        Step last = steps.peekLast();
        if (last == null || last.pos().squaredDistanceTo(p) > 1.6 * 1.6) {
            steps.addLast(new Step(p, now));
            while (steps.size() > 8) {
                steps.pollFirst();
            }
        }
    }

    public float amount() {
        return strength.f();
    }

    public float radius() {
        return radius.f();
    }

    public float tint() {
        return lilac.on() ? 1f : 0f;
    }

    /** Trail points relative to the camera: x, y, z, radius (up to 8). */
    public int trail(Vec3d cam, float[] out) {
        long now = System.currentTimeMillis();
        float life = (float) (fade.get() * 1000);
        int n = 0;
        if (mc.player != null) {
            // The circle of colour around you, centred on your body (not the camera).
            Vec3d p = mc.player.getLerpedPos(mc.getRenderTickCounter().getTickProgress(true));
            out[0] = (float) (p.x - cam.x);
            out[1] = (float) (p.y + 0.9 - cam.y);
            out[2] = (float) (p.z - cam.z);
            out[3] = radius.f();
            n = 1;
        }
        java.util.Iterator<Step> it = steps.descendingIterator();
        while (it.hasNext()) {
            Step s = it.next();
            if (n >= 8 || !trail.on()) {
                break;
            }
            float age = (now - s.time()) / life;
            float r = radius.f() * 0.75f * Math.max(0f, 1f - age);
            out[n * 4] = (float) (s.pos().x - cam.x);
            out[n * 4 + 1] = (float) (s.pos().y - cam.y);
            out[n * 4 + 2] = (float) (s.pos().z - cam.z);
            out[n * 4 + 3] = r;
            n++;
        }
        return n;
    }
}
