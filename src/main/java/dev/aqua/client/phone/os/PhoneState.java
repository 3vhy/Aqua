package dev.aqua.client.phone.os;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.device.PhoneDevice;
import dev.aqua.client.phone.device.PhoneModel;

/** Moving parts of the device itself: in the hand or not, folded or open, upright or on its side. */
public final class PhoneState {
    /** 0 = put away, 1 = in the hand. */
    static final Spring HELD = new Spring(new Motion(0.46f, 0.80f));
    static final Spring OPEN = new Spring(new Motion(0.62f, 0.94f));
    static final Spring TURN = new Spring(new Motion(0.44f, 0.86f));
    private static boolean inner;
    private static boolean started;

    private PhoneState() {}

    static void frame(PhoneModule m) {
        PhoneOs os = PhoneOs.get();
        boolean open = m.duoOpen(os.inFullView());
        if (!started) {
            started = true;
            OPEN.snap(open ? 1 : 0);
        }
        // The hand lets go while the phone is in front of you, and while the other item is used.
        var p = net.minecraft.client.MinecraftClient.getInstance().player;
        boolean busy = p == null || p.isUsingItem() && p.getActiveHand() == net.minecraft.util.Hand.OFF_HAND;
        HELD.target(m.isOut() && !os.inFullView() && !busy ? 1 : 0).get();
        OPEN.target(open ? 1 : 0).get();
        TURN.target(os.sideways() ? 1 : 0).get();
        // The picture moves to the other screen while neither can be seen well.
        float o = OPEN.get01Raw();
        inner = m.model.get().folds() && (open ? o > 0.22f : o > 0.42f);
    }

    static boolean visible() {
        return HELD.peek() > 0.01f || HELD.target() > 0 || PhoneOs.get().inFullView();
    }

    static boolean innerPicture() {
        return inner;
    }

    static float cornerPoints() {
        PhoneModel p = PhoneModule.get().model.get();
        return p.screenCorner() * PhoneOs.get().height() / (PhoneOs.get().sideways() ? p.screenW(false) : p.screenH());
    }

    public static float held() {
        return HELD.peek();
    }

    public static float open() {
        return OPEN.get01Raw();
    }

    public static float turn() {
        return TURN.peek();
    }

    public static PhoneDevice.State device(float glare) {
        PhoneModule m = PhoneModule.get();
        return new PhoneDevice.State(m.model.get(), m.finish.get(), m.model.get().folds() ? open() : 1, inner,
                PhoneOs.get().ready() ? PhoneOs.get().brightness() : 0, glare, PhoneOs.get().sideways());
    }
}
