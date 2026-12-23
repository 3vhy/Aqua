package dev.aqua.client.render.world;

/** The field of view the world is drawn with this frame (zoom, sprinting and Custom FOV included). */
public final class WorldView {
    private static float fov = 70f;

    private WorldView() {}

    public static void setFov(float degrees) {
        if (degrees > 0.1f) {
            fov = degrees;
        }
    }

    public static float fov() {
        return fov;
    }

    /** Size in blocks of one screen pixel at this distance. */
    public static float pixel(double distance) {
        int h = Math.max(1, net.minecraft.client.MinecraftClient.getInstance().getWindow().getFramebufferHeight());
        return (float) (2 * distance * Math.tan(Math.toRadians(fov) / 2) / h);
    }
}
