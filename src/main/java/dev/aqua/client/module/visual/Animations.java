package dev.aqua.client.module.visual;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RotationAxis;

/**
 * First-person hand/item presentation (R1 "Swing Speed", R3 "Animations"): visual swing length,
 * swing style, equip animation, hand position/scale and an inspect animation. Purely cosmetic -
 * the attack cooldown, reach and hit detection are untouched.
 */
public final class Animations extends Module {
    public enum Swing implements EnumSetting.Displayable {
        VANILLA("Vanilla"), SMOOTH("Smooth"), PUNCH("Punch");
        final String l;

        Swing(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final NumberSetting swingSpeed = add(new NumberSetting("swing_speed", "Swing length", 1.0, 0.5, 2.0, 0.05).unit("x")
            .describe("Visual only: >1 makes the swing animation slower, <1 faster"));
    private final EnumSetting<Swing> swing = add(new EnumSetting<>("swing", "Swing style", Swing.VANILLA));
    private final BoolSetting equip = add(new BoolSetting("equip", "Equip animation", true).describe("Lowering/raising when switching items"));
    private final NumberSetting x = add(new NumberSetting("x", "Hand X", 0, -0.5, 0.5, 0.01));
    private final NumberSetting y = add(new NumberSetting("y", "Hand Y", 0, -0.5, 0.5, 0.01));
    private final NumberSetting z = add(new NumberSetting("z", "Hand Z", 0, -0.5, 0.5, 0.01));
    private final NumberSetting scale = add(new NumberSetting("scale", "Hand scale", 1.0, 0.5, 1.5, 0.05).unit("x"));
    private final BoolSetting inspect = add(new BoolSetting("inspect", "Inspect animation", true)
            .describe("Press the Inspect key (default Y) to admire your held item"));

    private final NumberSetting inspectSpeed = add(new NumberSetting("inspect_speed", "Inspect speed", 1.0, 0.5, 2.0, 0.05).unit("x")
            .describe("How fast the inspect animation plays").visibleWhen(inspect::on));

    // Inspect state. It advances once per game tick; frames in between are interpolated with the
    // partial tick, so it plays at the same speed and just as smoothly at any frame rate.
    private int inspectTicks = -1;
    private int inspectDuration = 44;
    private boolean inspectKnife;
    private dev.aqua.client.module.cosmetic.Knives.Type inspectType = dev.aqua.client.module.cosmetic.Knives.Type.KARAMBIT;
    private ItemStack inspectStack = ItemStack.EMPTY;
    private int inspectSlot = -1;
    private float lastPartialTick;
    /** Where each hand's item ended up in the last frame, main hand first (used by the in-game tests). */
    private final org.joml.Vector3f[] lastItemPos = {new org.joml.Vector3f(), new org.joml.Vector3f()};

    public Animations() {
        super("animations", "Swing Animation", "Swing, equip, hand position and item inspect animations.", Category.PLAYER, false,
                "swing speed", "1.7 animations", "item position", "viewmodel", "inspect");
    }

    public int swingDuration(int vanilla) {
        return Math.max(1, Math.round(vanilla * swingSpeed.f()));
    }

    public float swingProgress(float p) {
        return switch (swing.get()) {
            case SMOOTH -> Anim.easeInOutCubic(p);
            case PUNCH -> p < 0.5f ? Anim.easeOutCubic(p * 2f) * 0.5f : 0.5f + (p - 0.5f);
            default -> p;
        };
    }

    public float equipProgress(float p) {
        return equip.on() ? p : 0f;
    }

    /**
     * The inspect key works whether or not this module is on (the module's other options, such as hand
     * position and swing style, only apply while it is on). Called every client tick.
     */
    public void tickInspect() {
        if (mc.player == null) {
            stopInspect();
            return;
        }
        if (inspectTicks >= 0) {
            inspectTicks++;
        }
        while (Aqua.keybinds().inspect.wasPressed()) {
            if (inspect.on() && mc.currentScreen == null && !mc.player.getMainHandStack().isEmpty()
                    && mc.options.getPerspective().isFirstPerson()) {
                dev.aqua.client.module.cosmetic.Knives knives = Aqua.module(dev.aqua.client.module.cosmetic.Knives.class);
                inspectKnife = knives != null && knives.mainHandIsKnife();
                inspectType = knives != null ? knives.type() : dev.aqua.client.module.cosmetic.Knives.Type.KARAMBIT;
                inspectStack = mc.player.getMainHandStack();
                inspectSlot = mc.player.getInventory().getSelectedSlot();
                inspectDuration = Math.max(10, Math.round((inspectKnife ? 52 : 44) / inspectSpeed.f()));
                inspectTicks = 0;
            }
        }
        if (inspectTicks < 0) {
            return;
        }
        // Stop when it has played, or when the slot or item changes, the item is used, you swing, a
        // menu opens or the camera leaves first person. Everything it changed goes back at once.
        if (inspectTicks >= inspectDuration || mc.player.getInventory().getSelectedSlot() != inspectSlot
                || !ItemStack.areItemsEqual(inspectStack, mc.player.getMainHandStack())
                || mc.player.isUsingItem() || mc.player.handSwinging || mc.currentScreen != null
                || !mc.options.getPerspective().isFirstPerson()) {
            stopInspect();
        }
    }

    private void stopInspect() {
        inspectTicks = -1;
        inspectStack = ItemStack.EMPTY;
        inspectSlot = -1;
    }

    /** Inspect progress 0..1 at this partial tick, or -1 when not inspecting. */
    public float inspectProgress(float partialTick) {
        if (inspectTicks < 0) {
            return -1f;
        }
        return Anim.clamp01((inspectTicks + partialTick) / inspectDuration);
    }

    public boolean inspecting() {
        return inspectTicks >= 0;
    }

    public boolean inspectingKnife() {
        return inspectTicks >= 0 && inspectKnife;
    }

    /** Where the main hand's (or off hand's) item was drawn in the last frame, in view space. */
    public org.joml.Vector3f lastItemPos(boolean mainHand) {
        return new org.joml.Vector3f(lastItemPos[mainHand ? 0 : 1]);
    }

    /** Progress of a knife's inspect in this frame (0..1), or -1: folding knives move their parts by it. */
    public static float knifeInspectProgress() {
        Animations a = Aqua.module(Animations.class);
        return a == null || !a.inspectingKnife() ? -1f : a.inspectProgress(a.lastPartialTick);
    }

    /** How far the butterfly knife's handles are from fully open (0..1) during its inspect, else 0. */
    public static float butterflyOpen() {
        Animations a = Aqua.module(Animations.class);
        float t = knifeInspectProgress();
        if (t < 0f || a.inspectType != dev.aqua.client.module.cosmetic.Knives.Type.BUTTERFLY) {
            return 0f;
        }
        float[] pose = dev.aqua.client.cosmetic.knife.KnifeMotion.inspect(a.inspectType, t);
        return Math.max(Math.abs(pose[1]) / 180f, (float) Math.abs(Math.sin(Math.toRadians(pose[0] / 2))));
    }

    /**
     * Knife inspect animations. They run at the hand, after the game has put the item in the hand, so
     * every turn and spin pivots around the grip and the knife stays in view. {@code l} mirrors them for
     * a left main hand.
     */
    private static void knifeInspect(MatrixStack m, dev.aqua.client.module.cosmetic.Knives.Type type, float t, float l) {
        switch (type) {
            case KARAMBIT -> {
                // Two spins around the finger ring, in the plane of the screen.
                float spin = Anim.easeInOutCubic(Anim.clamp01((t - 0.15f) / 0.45f)) * 720f;
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(spin * l));
            }
            case BUTTERFLY -> {
                // The handles roll out, close and open again (see KnifeMotion) while the knife turns once.
                float turn = Anim.easeInOutCubic(Anim.clamp01((t - 0.1f) / 0.7f)) * 360f;
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(turn * l));
            }
            case BAYONET -> {
                // Toss it up a little, one flip, catch.
                float k = Anim.clamp01((t - 0.2f) / 0.45f);
                m.translate(0f, (float) Math.sin(k * Math.PI) * 0.28f, 0f);
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-360f * Anim.easeInOutCubic(k)));
            }
            case KUNAI -> {
                // Three quick spins around the ring.
                float spin = Anim.easeInOutCubic(Anim.clamp01((t - 0.12f) / 0.6f)) * 1080f;
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-spin * l));
            }
            case SWITCH -> {
                // Fold, show the closed handle, snap open (see KnifeMotion) with a small kick.
                float side = Anim.easeInOutCubic(Anim.clamp01((t - 0.12f) / 0.2f)) - Anim.easeInOutCubic(Anim.clamp01((t - 0.52f) / 0.3f));
                float kick = (float) Math.sin(Anim.clamp01((t - 0.54f) / 0.22f) * Math.PI);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(50f * side * l));
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-14f * kick * l));
            }
            case BOWIE -> {
                // A low toss with half a turn sideways, caught by the grip.
                float k = Anim.clamp01((t - 0.2f) / 0.5f);
                m.translate(0f, (float) Math.sin(k * Math.PI) * 0.2f, 0f);
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-360f * Anim.easeInOutCubic(k) * l));
            }
            case STILETTO, TANTO -> {
                // Twirl around the blade.
                float spin = Anim.easeInOutCubic(Anim.clamp01((t - 0.1f) / 0.6f)) * 540f;
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin * l));
            }
            default -> {
                // Fantasy swords: turn the blade slowly to show both sides.
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) Math.sin(t * Math.PI * 2) * 35f * l));
            }
        }
    }

    /** Hand position and scale (only while the module is on). Applied where the hand is set up. */
    public void apply(MatrixStack m, boolean mainHand) {
        if (isEnabled()) {
            m.translate(x.f() * (mainHand ? 1 : -1), y.f(), z.f());
            float s = scale.f();
            if (s != 1f) {
                m.scale(s, s, s);
            }
        }
    }

    /**
     * The inspect pose, applied just before the held item is drawn (main hand only), with the partial
     * tick of this frame. {@code rightArm} is whether the main hand is the right one.
     */
    public void applyInspect(MatrixStack m, boolean mainHand, boolean rightArm, float partialTick) {
        lastPartialTick = partialTick;
        float t = inspectProgress(partialTick);
        if (t >= 0f && mainHand) {
            inspectPose(m, rightArm ? 1f : -1f, t);
        }
        m.peek().getPositionMatrix().getTranslation(lastItemPos[mainHand ? 0 : 1]);
    }

    private void inspectPose(MatrixStack m, float l, float t) {
        // Raise the item towards the middle of the screen and turn its face to you, then lower it.
        // Knives come up further, so their spins and flips stay on screen.
        float e = Anim.easeInOutCubic(Math.min(1f, Math.min(t * 5f, (1f - t) * 5f)));
        if (inspectKnife) {
            m.translate(-0.2f * l * e, 0.2f * e, 0.04f * e);
        } else {
            m.translate(-0.14f * l * e, 0.07f * e, 0.06f * e);
        }
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-25f * l * e));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(10f * l * e));
        if (inspectKnife) {
            knifeInspect(m, inspectType, t, l);
        } else {
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((-25f + (float) Math.sin(t * Math.PI * 2) * 25f) * l * e));
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) Math.sin(t * Math.PI) * 12f * e));
        }
    }
}
