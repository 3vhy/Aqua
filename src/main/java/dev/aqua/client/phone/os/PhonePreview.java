package dev.aqua.client.phone.os;

import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.device.PhoneDevice;
import dev.aqua.client.phone.device.PhoneModel;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Anim;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/** The slowly turning phone in the Settings app. */
public final class PhonePreview {
    private static final PhoneStage STAGE = new PhoneStage("preview");
    private static int w, h;
    private static long asked = -10;
    private static float angle = 200, from;
    private static boolean held;

    private PhonePreview() {}

    public static void want(int width, int height) {
        w = width;
        h = height;
        asked = Anim.frameId();
    }

    public static boolean ready() {
        return STAGE.ready();
    }

    public static Identifier texture() {
        return STAGE.texture();
    }

    public static void drag(float x, int phase) {
        if (phase != Ui.Drag.DOWN) {
            angle += (x - from) * 0.8f;
        }
        from = x;
        held = phase != Ui.Drag.UP;
    }

    /** Before the surfaces are drawn. */
    static void frame(float dt) {
        if (Anim.frameId() - asked > 2 || w < 8 || h < 8) {
            if (STAGE.ready()) {
                STAGE.close();
            }
            return;
        }
        if (!held) {
            angle += dt * 26;
        }
        PhoneModule m = PhoneModule.get();
        PhoneModel p = m.model.get();
        float open = p.folds() ? 0.62f : 1;
        float mm = Math.min(h * 0.88f / p.height, w * 0.8f / p.deviceWidth(p.folds()));
        Matrix4f pose = new Matrix4f().rotateX(0.16f).rotateY((float) Math.toRadians(angle));
        STAGE.draw(w, h, mm, pose, new PhoneDevice.State(p, m.finish.get(), open, p.folds() && PhoneState.innerPicture(), PhoneOs.get().ready() ? 1 : 0, angle / 60f, false), PhoneOs.get().texture());
    }
}
