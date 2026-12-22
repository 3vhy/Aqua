package dev.aqua.client.spatial.vr;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

public final class VrHome {
    private VrHome() {}

    public static void open() {}

    public static void recentre() {}

    public static void onHurt() {}

    public static void leave() {}

    public static boolean enclosed() {
        return false;
    }

    public static void renderBehind(MatrixStack ms, Vec3d cam) {}

    public static void renderFront(MatrixStack ms, Vec3d cam) {}
}
