package dev.aqua.client.spatial;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

import java.lang.reflect.Method;

/**
 * A real VR headset through the Vivecraft mod, if that is installed. Nothing here is needed to run:
 * Vivecraft's public API is looked up by name, and without it every answer is "no headset".
 */
public final class Headset {
    private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("vivecraft");
    private static boolean broken;
    @Nullable private static Object api;
    private static Method isActive, renderPose, mainHand, offHand, pos, dir, rotation;
    @Nullable private static String problem;

    private Headset() {}

    public static boolean installed() {
        return INSTALLED;
    }

    /** One line for the settings: what was found. */
    public static String status() {
        if (!INSTALLED) {
            return "No headset mod. VR mode runs on this monitor.";
        }
        if (broken) {
            return "Vivecraft is installed but could not be used: " + problem;
        }
        return active() ? "Headset connected through Vivecraft." : "Vivecraft is installed. Its VR is off.";
    }

    private static boolean find() {
        if (!INSTALLED || broken) {
            return false;
        }
        if (api != null) {
            return true;
        }
        try {
            Class<?> client = Class.forName("org.vivecraft.api.client.VRClientAPI");
            Class<?> pose = Class.forName("org.vivecraft.api.data.VRPose");
            Class<?> part = Class.forName("org.vivecraft.api.data.VRBodyPartData");
            isActive = client.getMethod("isVRActive");
            renderPose = client.getMethod("getWorldRenderPose");
            mainHand = pose.getMethod("getMainHand");
            offHand = pose.getMethod("getOffHand");
            pos = part.getMethod("getPos");
            dir = part.getMethod("getDir");
            rotation = part.getMethod("getRotation");
            api = client.getMethod("instance").invoke(null);
            return api != null;
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    private static void fail(Throwable t) {
        // An unexpected Vivecraft version is not an error of the game: VR mode stays on the monitor.
        broken = true;
        problem = t.getClass().getSimpleName();
        dev.aqua.client.AquaClient.LOGGER.info("Vivecraft was found but its interface could not be used: {}", String.valueOf(t));
    }

    /** True while the picture goes to a headset. */
    public static boolean active() {
        if (!find()) {
            return false;
        }
        try {
            return (boolean) isActive.invoke(api);
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    /** The line the main controller points along, or null without a headset. */
    @Nullable
    static Windows.Ray pointer() {
        return hand(true);
    }

    @Nullable
    public static Windows.Ray hand(boolean main) {
        if (!INSTALLED || !active()) {
            return null;
        }
        try {
            Object pose = renderPose.invoke(api);
            Object h = pose == null ? null : (main ? mainHand : offHand).invoke(pose);
            if (h == null) {
                return null;
            }
            return new Windows.Ray((Vec3d) pos.invoke(h), ((Vec3d) dir.invoke(h)).normalize(), new Quaternionf((Quaternionfc) rotation.invoke(h)));
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }
}
