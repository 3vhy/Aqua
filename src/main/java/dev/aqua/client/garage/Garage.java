package dev.aqua.client.garage;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.surface.SurfaceLayers;
import dev.aqua.client.render.surface.SurfaceQueue;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Nine rides that only you see. You walk, sprint, jump and swim exactly as fast as always and the server is told
 * nothing new; Aqua draws a car, bike, quad or bicycle around you and puts the camera in its seat.
 */
public final class Garage extends Module implements WorldEffect {
    public enum Paint implements EnumSetting.Displayable {
        FACTORY("As it came"), THEME("Your accent"), OWN("Own colour");
        final String l;

        Paint(String l) {
            this.l = l;
        }

        @Override
        public String displayName() {
            return l;
        }
    }

    public enum State { GONE, PARKED, ENTERING, DRIVING, LEAVING }

    private final EnumSetting<Ride> ride = add(new EnumSetting<>("ride", "Ride", Ride.LAGOON));
    private final EnumSetting<Paint> paint = add(new EnumSetting<>("paint", "Paint", Paint.FACTORY));
    private final ColorSetting own = add(new ColorSetting("own_paint", "Colour", 0xFFB5179E)).visibleWhen(() -> paint.is(Paint.OWN));
    private final KeySetting summonKey = add(new KeySetting("summon_key", "Call or send away").withDefault("KEYSYM:" + dev.aqua.client.module.KeybindManager.garageKey()));
    private final KeySetting switchKey = add(new KeySetting("switch_key", "Next ride").withDefault("KEYSYM:" + GLFW.GLFW_KEY_X));
    private final KeySetting lightsKey = add(new KeySetting("lights_key", "Lights"));
    private final KeySetting hornKey = add(new KeySetting("horn_key", "Horn or bell"));
    private final NumberSetting volume = add(new NumberSetting("sound", "Engine and horn", 0.5, 0, 1, 0.05).describe("0 keeps the ride silent"));
    private final BoolSetting autoLights = add(new BoolSetting("auto_lights", "Lights come on at night", true));
    private final BoolSetting mirrors = add(new BoolSetting("mirrors", "Mirrors and reflections", true).describe("Mirrors, paint and chrome show the blocks and sky around you"));
    private final BoolSetting screen = add(new BoolSetting("dash", "Screen on the dash", true).describe("Map, music, lights and horn. Look at a button and click it"));
    private final BoolSetting body = add(new BoolSetting("hands", "Hands on the wheel", true).describe("Your own arms and legs in first person"));
    private final NumberSetting distance = add(new NumberSetting("distance", "Camera distance", 1.3, 1, 3, 0.1).unit("x").describe("In third person"));

    private State state = State.GONE;
    /** Position of the ride's middle on the ground, now and a tick ago. */
    private double x, y, z, ox, oy, oz;
    private float heading, oHeading, pitch, oPitch, roll, oRoll, steer, oSteer, lean, oLean, squat, oSquat;
    private double spin, oSpin;
    private float speed, rev, appear, oAppear;
    private final float[] door = new float[2], oDoor = new float[2];
    /** 0 = you stand beside it, 1 = you sit in it. */
    private float seated, oSeated;
    private double lastX, lastZ;
    private double offX, offZ;
    private boolean reverse, lightsOn, lightsForced, brake, was;
    private int hint;
    private float turnYaw;
    @Nullable private Ride shown;
    private final WorldEye world = new WorldEye();
    private final DashScreen dash = new DashScreen();
    private final EngineSound engine = new EngineSound();
    private long lastFrame, drawn;
    private boolean registered;
    private int age;

    public Garage() {
        super("garage", "Garage", "Nine rides, drawn on your screen only: call one, get in and drive at your normal walking and sprinting speed.",
                Category.PLAYER, false, "car", "bike", "drive", "vehicle", "ride", "superbike", "quad", "bicycle", "motorbike");
    }

    @Nullable
    public static Garage get() {
        return Aqua.modules() == null ? null : Aqua.modules().get(Garage.class);
    }

    // ------------------------------------------------------------------ what others ask

    /** You sit in it, or are just getting in or out. */
    public static boolean riding() {
        Garage g = get();
        return g != null && g.isEnabled() && (g.state == State.DRIVING || g.state == State.ENTERING || g.state == State.LEAVING);
    }

    public State state() {
        return state;
    }

    public Ride ride() {
        return shown != null ? shown : ride.get();
    }

    RideModel model() {
        return ride().model();
    }

    WorldEye eyeOfWorld() {
        return world;
    }

    public float heading() {
        return heading;
    }

    public float kmh() {
        return speed * 20 * 3.6f;
    }

    float rev() {
        return rev;
    }

    public boolean lights() {
        return lightsOn;
    }

    public long drawn() {
        return drawn;
    }

    public double[] place() {
        return new double[]{x, y, z};
    }

    public boolean modelReady() {
        return model().ready();
    }

    /** Doors, steering and lean for the tests. */
    public float[] moving() {
        return new float[]{door[0], door[1], steer, lean, (float) spin, seated};
    }

    public int soundVolume() {
        return engine.sounding() ? Math.round(volume.f() * 100) : 0;
    }

    /** Points at a button of the dash screen and presses it (for the tests). */
    public boolean pressDash(String name) {
        float[] m = DashScreen.middle(DashScreen.Button.valueOf(name));
        dash.point(m[0], m[1]);
        boolean ok = useDash();
        dash.away();
        return ok;
    }

    // ------------------------------------------------------------------ keys

    @Override
    protected void onEnable() {
        if (mc.player != null && Aqua.notifications() != null) {
            Aqua.notifications().info("Garage", "Press " + summonKey.display() + " to call your " + ride.get().label);
        }
    }

    @Override
    protected void onDisable() {
        gone();
    }

    @Override
    public void onWorldChange() {
        gone();
        world.forget();
    }

    private void gone() {
        state = State.GONE;
        engine.stop();
        seated = oSeated = 0;
        appear = oAppear = 0;
        shown = null;
        dash.away();
    }

    @Override
    public void onKeySetting(KeySetting k) {
        if (mc.player == null) {
            return;
        }
        if (k == summonKey) {
            if (state == State.GONE) {
                call();
            } else if (state == State.PARKED) {
                sparkle();
                gone();
            } else if (state == State.DRIVING) {
                leave();
            }
        } else if (k == switchKey) {
            Ride[] all = Ride.values();
            ride.set(all[(ride.get().ordinal() + 1) % all.length]);
            mc.inGameHud.setOverlayMessage(Text.literal(ride.get().label), false);
        } else if (k == lightsKey && state != State.GONE) {
            toggleLights();
        } else if (k == hornKey && state != State.GONE) {
            EngineSound.horn(ride().kind, volume.f());
        }
    }

    private void toggleLights() {
        lightsOn = !lightsOn;
        lightsForced = true;
    }

    /** Puts the ride on the ground in front of you, side on, with the driver's door towards you. */
    public void call() {
        ClientPlayerEntity p = mc.player;
        shown = ride.get();
        RideModel m = model();
        double yaw = Math.toRadians(p.getYaw()), far = m.half + 2.1;
        x = ox = p.getX() - Math.sin(yaw) * far;
        z = oz = p.getZ() + Math.cos(yaw) * far;
        // Its left side looks back at you.
        heading = oHeading = MathHelper.wrapDegrees(p.getYaw() + 90);
        double g = ground(x, z, p.getY());
        y = oy = Double.isNaN(g) ? p.getY() : g;
        speed = steer = oSteer = lean = oLean = squat = oSquat = 0;
        door[0] = door[1] = oDoor[0] = oDoor[1] = 0;
        appear = oAppear = 0;
        seated = oSeated = 0;
        lightsForced = false;
        age = 0;
        state = State.PARKED;
        sparkle();
        hint = 100;
    }

    private void sparkle() {
        var ui = Aqua.ui();
        if (ui != null && ui.sounds.on()) {
            dev.aqua.client.gui.UiSounds.click(1.4f);
        }
    }

    public void enter() {
        if (state != State.PARKED || !model().ready()) {
            return;
        }
        state = State.ENTERING;
        mc.inGameHud.setOverlayMessage(Text.empty(), false);
        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
        if (model().car) {
            EngineSound.door(true, volume.f());
        }
        turnYaw = heading;
    }

    public void leave() {
        if (state == State.DRIVING) {
            state = State.LEAVING;
            engine.stop();
            dash.away();
            if (model().car) {
                EngineSound.door(true, volume.f());
            }
        }
    }

    // ------------------------------------------------------------------ clicks (from the client mixin)

    /** @return true when the click belongs to the ride */
    public static boolean onUse() {
        Garage g = get();
        if (g == null || !g.isEnabled() || mc.player == null) {
            return false;
        }
        if (g.state == State.PARKED && g.aimed()) {
            g.enter();
            return true;
        }
        if (!riding() || !g.inside()) {
            return false;
        }
        g.useDash();
        return true;
    }

    public static boolean onAttack() {
        Garage g = get();
        if (g == null || !g.isEnabled() || !riding() || !g.inside()) {
            return false;
        }
        g.useDash();
        return true;
    }

    private boolean inside() {
        return mc.options.getPerspective().isFirstPerson();
    }

    private boolean useDash() {
        DashScreen.Button b = dash.press();
        if (b == null) {
            return false;
        }
        dev.aqua.client.gui.UiSounds.click(1.1f);
        if (b == DashScreen.Button.LIGHTS) {
            toggleLights();
        } else if (b == DashScreen.Button.HORN) {
            EngineSound.horn(ride().kind, volume.f());
        }
        return true;
    }

    /** Whether you look at the parked ride from close by. */
    public boolean aimed() {
        ClientPlayerEntity p = mc.player;
        RideModel m = model();
        Matrix4f in = new Matrix4f().rotateY((float) Math.toRadians(heading));
        Vector3f e = new Vector3f((float) (p.getX() - x), (float) (p.getEyeY() - y), (float) (p.getZ() - z)).mulPosition(in);
        Vec3d l = p.getRotationVec(1);
        Vector3f d = new Vector3f((float) l.x, (float) l.y, (float) l.z).mulDirection(in);
        float[] lo = {-m.half - 0.1f, 0, -m.length / 2}, hi = {m.half + 0.1f, m.height + 0.2f, m.length / 2};
        float t0 = 0, t1 = 4.2f;
        for (int i = 0; i < 3; i++) {
            float o = e.get(i), v = d.get(i);
            if (Math.abs(v) < 1e-6f) {
                if (o < lo[i] || o > hi[i]) {
                    return false;
                }
                continue;
            }
            float a = (lo[i] - o) / v, b = (hi[i] - o) / v;
            t0 = Math.max(t0, Math.min(a, b));
            t1 = Math.min(t1, Math.max(a, b));
        }
        return t0 <= t1;
    }

    // ------------------------------------------------------------------ each tick

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || state == State.GONE) {
            engine.stop();
            return;
        }
        if (shown != ride.get() && state == State.PARKED) {
            shown = ride.get();
            appear = oAppear = 0;
            sparkle();
        } else if (shown != ride.get() && state == State.DRIVING) {
            shown = ride.get();
        }
        RideModel m = model();
        if (!m.ready()) {
            return;
        }
        age++;
        ox = x;
        oy = y;
        oz = z;
        oHeading = heading;
        oPitch = pitch;
        oRoll = roll;
        oSteer = steer;
        oLean = lean;
        oSquat = squat;
        oSpin = spin;
        oAppear = appear;
        oSeated = seated;
        oDoor[0] = door[0];
        oDoor[1] = door[1];
        appear = Math.min(1, appear + 0.07f);
        boolean unfit = p.hasVehicle() || p.isGliding() || p.isSwimming() || p.isDead() || p.isSleeping() || p.getAbilities().flying;
        switch (state) {
            case PARKED -> parked(p);
            case ENTERING -> entering(p, m);
            case DRIVING -> {
                drive(p, m);
                if (unfit || mc.options.sneakKey.isPressed() && !mc.options.jumpKey.isPressed()) {
                    leave();
                }
            }
            case LEAVING -> leaving(p, m);
            default -> {
            }
        }
        settle(m, p);
        if (autoLights.on() && !lightsForced) {
            boolean dark = mc.world.getTimeOfDay() % 24000 > 12800 && mc.world.getTimeOfDay() % 24000 < 23300 || light() < 7;
            lightsOn = dark && state != State.PARKED;
        }
        world.tick(mc.world, x, y, z, mirrors.on() && dist2(p) < 24 * 24, screen.on() && riding());
        double far = dist2(p);
        if (state == State.PARKED && far > 160 * 160) {
            gone();
            return;
        }
        if (state == State.DRIVING) {
            engine.run(ride().voice, rev, volume.f());
        } else {
            engine.stop();
        }
    }

    private double dist2(ClientPlayerEntity p) {
        return (p.getX() - x) * (p.getX() - x) + (p.getZ() - z) * (p.getZ() - z);
    }

    private int light() {
        return Math.max(mc.world.getLightLevel(net.minecraft.world.LightType.BLOCK, BlockPos.ofFloored(x, y + 1, z)), mc.world.getLightLevel(net.minecraft.world.LightType.SKY, BlockPos.ofFloored(x, y + 1, z)));
    }

    private void parked(ClientPlayerEntity p) {
        speed *= 0.6f;
        steer *= 0.8f;
        rev = 0;
        brake = false;
        door[0] = Math.max(0, door[0] - 0.09f);
        lean += ((ride().kind == Ride.Kind.BIKE ? 0.13f : ride().kind == Ride.Kind.CYCLE ? 0.10f : 0) - lean) * 0.2f;
        if (aimed()) {
            if (hint <= 0 || age % 40 == 0) {
                mc.inGameHud.setOverlayMessage(Text.literal(mc.options.useKey.getBoundKeyLocalizedText().getString() + "  ·  Get " + (model().car ? "in" : "on")), false);
                hint = 40;
            }
        }
        hint--;
    }

    /** The door opens, you slide into the seat, the door shuts. */
    private void entering(ClientPlayerEntity p, RideModel m) {
        float step = m.car ? 1 / 26f : 1 / 14f;
        seated = Math.min(1, seated + step);
        door[0] = m.car ? doorFor(seated) : 0;
        lean *= 0.8f;
        // The view turns ahead while you sit down, as if you moved the mouse.
        float want = MathHelper.wrapDegrees(heading - p.getYaw());
        float k = !m.car ? 0.2f : seated < 0.26f ? 0 : 0.17f;
        p.setYaw(p.getYaw() + want * k);
        p.setPitch(p.getPitch() + (8 - p.getPitch()) * k * 0.8f);
        if (seated >= 1) {
            state = State.DRIVING;
            door[0] = 0;
            if (m.car) {
                EngineSound.door(false, volume.f());
            }
            Vector3f hip = turned(m.hip, heading);
            offX = x + hip.x - p.getX();
            offZ = z + hip.z - p.getZ();
            lastX = p.getX();
            lastZ = p.getZ();
            mc.inGameHud.setOverlayMessage(Text.literal(mc.options.sneakKey.getBoundKeyLocalizedText().getString() + (ride().kind == Ride.Kind.CAR ? "  ·  Get out" : "  ·  Get off")), false);
        }
    }

    /** You step out where you really stand; the ride makes room to the side. */
    private void leaving(ClientPlayerEntity p, RideModel m) {
        speed *= 0.5f;
        rev = 0;
        seated = Math.max(0, seated - (m.car ? 1 / 22f : 1 / 12f));
        door[0] = m.car ? doorFor(seated) : 0;
        Vector3f right = turned(new Vector3f(-1, 0, 0), heading);
        double tx = p.getX() + right.x * (m.half + 0.65), tz = p.getZ() + right.z * (m.half + 0.65);
        x += (tx - x) * 0.16;
        z += (tz - z) * 0.16;
        if (seated <= 0) {
            state = State.PARKED;
            hint = 60;
            if (m.car) {
                EngineSound.door(false, volume.f());
            }
        }
    }

    private static float doorFor(float t) {
        return smooth(Math.min(1, t / 0.30f)) * (1 - smooth(MathHelper.clamp((t - 0.72f) / 0.28f, 0, 1)));
    }

    static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    private void drive(ClientPlayerEntity p, RideModel m) {
        double dx = p.getX() - lastX, dz = p.getZ() - lastZ, dist = Math.sqrt(dx * dx + dz * dz);
        lastX = p.getX();
        lastZ = p.getZ();
        if (dist > 6) {
            dist = 0;
        }
        float before = speed;
        speed += ((float) dist - speed) * 0.55f;
        if (speed < 0.002f) {
            speed = 0;
        }
        float want = 0;
        if (dist > 0.012) {
            float way = (float) Math.toDegrees(Math.atan2(-dx, dz));
            reverse = Math.abs(MathHelper.wrapDegrees(way - p.getYaw())) > 115 && Math.abs(MathHelper.wrapDegrees(way - heading)) > 80;
            float diff = MathHelper.wrapDegrees((reverse ? way + 180 : way) - heading);
            float most = (float) Math.min(24, 5 + dist * 60);
            float turn = MathHelper.clamp(diff * 0.42f, -most, most);
            heading = MathHelper.wrapDegrees(heading + turn);
            // Yaw grows to the right, the wheels are measured to the left.
            want = MathHelper.clamp(-diff * 1.3f - turn * 0.8f, -most(), most()) * (reverse ? -1 : 1);
        }
        steer += ((float) Math.toRadians(want) - steer) * 0.34f;
        spin += (reverse ? -1 : 1) * dist;
        brake = speed < before - 0.012f || reverse;
        float revs = Math.min(1, speed / 0.30f);
        rev += ((mc.options.forwardKey.isPressed() ? 0.12f : 0) + revs * 0.86f - rev) * 0.18f;
        squat += (MathHelper.clamp((speed - before) * 0.9f, -0.045f, 0.045f) - squat) * 0.30f;
        boolean two = ride().kind == Ride.Kind.BIKE || ride().kind == Ride.Kind.CYCLE;
        float bend = two ? MathHelper.clamp(steer * Math.min(1, speed / 0.18f) * (ride().kind == Ride.Kind.BIKE ? 1.25f : 0.75f), -0.62f, 0.62f) : -steer * speed * 0.18f;
        lean += (bend - lean) * 0.25f;
        // The gap left from getting in closes as you roll off.
        double k = Math.exp(-dist * 1.2);
        offX *= k;
        offZ *= k;
        Vector3f hip = turned(m.hip, heading);
        x = p.getX() + offX - hip.x;
        z = p.getZ() + offZ - hip.z;
        if (dist > 0.05 && speed > 0.05f) {
            dust(m, p);
        }
    }

    /** How far the front wheels turn: in cars only as far as the arches have room. */
    private float most() {
        return ride().kind == Ride.Kind.CAR ? 17 : 25;
    }

    private void dust(RideModel m, ClientPlayerEntity p) {
        if (!p.isOnGround() || ride().kind == Ride.Kind.CYCLE || age % (p.isSprinting() ? 2 : 4) != 0) {
            return;
        }
        BlockPos below = BlockPos.ofFloored(p.getX(), p.getY() - 0.2, p.getZ());
        var s = mc.world.getBlockState(below);
        if (s.isAir()) {
            return;
        }
        for (RideModel.Wheel w : m.wheels) {
            if (w.z() < 0) {
                Vector3f at = turned(new Vector3f(w.x(), 0, w.z() - 0.2f), heading);
                mc.particleManager.addParticle(new net.minecraft.particle.BlockStateParticleEffect(net.minecraft.particle.ParticleTypes.BLOCK, s), x + at.x, y + 0.08, z + at.z, 0, 0.04, 0);
            }
        }
    }

    /** Stands on its wheels: height, nose and roll follow the blocks below. */
    private void settle(RideModel m, ClientPlayerEntity p) {
        boolean mine = state == State.DRIVING;
        double ref = mine ? p.getY() : y;
        double f = 0, r = 0, l = 0, g = 0;
        int n = 0;
        float w = Math.max(0.2f, m.half * 0.8f);
        double[] h = new double[4];
        for (int i = 0; i < 4; i++) {
            Vector3f at = turned(new Vector3f(i % 2 == 0 ? w : -w, 0, i < 2 ? m.front : m.rear), heading);
            h[i] = ground(x + at.x, z + at.z, ref);
            if (Double.isNaN(h[i])) {
                h[i] = ref - (mine && !p.isOnGround() ? 0 : 0.35);
            }
        }
        f = (h[0] + h[1]) / 2;
        r = (h[2] + h[3]) / 2;
        l = (h[0] + h[2]) / 2;
        g = (h[1] + h[3]) / 2;
        boolean air = mine && !p.isOnGround() && ref > Math.max(f, r) + 0.2;
        boolean two = m.half < 0.5f;
        float wantPitch = air ? (float) MathHelper.clamp(p.getVelocity().y * 0.5, -0.35, 0.3) : (float) Math.atan((f - r) / (m.front - m.rear));
        float wantRoll = air || two ? 0 : (float) Math.atan((l - g) / (2 * w));
        pitch += (MathHelper.clamp(wantPitch, -0.6f, 0.6f) - pitch) * 0.30f;
        roll += (MathHelper.clamp(wantRoll, -0.4f, 0.4f) - roll) * 0.30f;
        double mean = (f + r) / 2, want = air ? ref : mine ? Math.max(mean, Math.min(ref, Math.max(f, r))) : mean;
        y += (want - y) * (air ? 0.8 : 0.42);
        if (Math.abs(want - y) > 3) {
            y = want;
        }
    }

    /** Top of what one can stand on at a column, near {@code ref}; NaN over a hole. */
    private static double ground(double px, double pz, double ref) {
        ClientWorld w = mc.world;
        BlockPos.Mutable at = new BlockPos.Mutable();
        int bx = MathHelper.floor(px), bz = MathHelper.floor(pz), top = MathHelper.floor(ref + 1.15);
        for (int by = top; by >= top - 4; by--) {
            at.set(bx, by, bz);
            VoxelShape s = w.getBlockState(at).getCollisionShape(w, at);
            if (!s.isEmpty()) {
                double h = by + s.getMax(Direction.Axis.Y);
                if (h <= ref + 1.15) {
                    return h;
                }
            } else if (!w.getFluidState(at).isEmpty()) {
                return by + 0.55;
            }
        }
        return Double.NaN;
    }

    /** From the ride's own directions to the world's. */
    static Vector3f turned(Vector3f v, float yaw) {
        return new Vector3f(v).rotateY((float) Math.toRadians(-yaw));
    }

    // ------------------------------------------------------------------ where things are between two ticks

    /** The ride at a moment between ticks: its ground point in the world and its turn. */
    private record Pose(double x, double y, double z, Matrix4f turn, float seated) {
        Vec3d at(Vector3f v) {
            Vector3f q = new Vector3f(v).mulPosition(turn);
            return new Vec3d(x + q.x, y + q.y, z + q.z);
        }
    }

    private Pose pose(float t) {
        double px = MathHelper.lerp(t, ox, x), py = MathHelper.lerp(t, oy, y), pz = MathHelper.lerp(t, oz, z);
        float h = MathHelper.lerpAngleDegrees(t, oHeading, heading);
        if (state == State.DRIVING && oSeated >= 1 && mc.player != null) {
            // Tied to where you really are, so that nothing trembles.
            Vector3f hip = turned(model().hip, h);
            px = MathHelper.lerp(t, mc.player.lastRenderX, mc.player.getX()) + offX - hip.x;
            pz = MathHelper.lerp(t, mc.player.lastRenderZ, mc.player.getZ()) + offZ - hip.z;
        }
        Matrix4f m = new Matrix4f().rotateY((float) Math.toRadians(-h)).rotateX(-MathHelper.lerp(t, oPitch, pitch) - MathHelper.lerp(t, oSquat, squat))
                .rotateZ(MathHelper.lerp(t, oRoll, roll) - MathHelper.lerp(t, oLean, lean));
        return new Pose(px, py, pz, m, MathHelper.lerp(t, oSeated, seated));
    }

    /** How far the way into the seat has gone: you wait for the door first. */
    private static float way(float seated, boolean car) {
        return smooth(MathHelper.clamp(car ? (seated - 0.24f) / 0.52f : seated, 0, 1));
    }

    /** Where the camera stands in first person, or null when it is not the ride's. */
    @Nullable
    public Vec3d camera(Vec3d normal, float t) {
        if (!riding() || !model().ready()) {
            return null;
        }
        Pose p = pose(t);
        float w = way(p.seated, model().car);
        Vec3d seat = p.at(model().eye);
        Vec3d r = normal.lerp(seat, w);
        return w > 0 && w < 1 && model().car ? r.add(0, -0.22 * Math.sin(w * Math.PI), 0) : r;
    }

    /** Roll of the camera in first person on two wheels. */
    public float cameraRoll(float t) {
        return riding() && !model().car && model().half < 0.5f ? MathHelper.lerp(t, oLean, lean) * 0.55f * MathHelper.lerp(t, oSeated, seated) : 0;
    }

    public float thirdPerson(float d) {
        return riding() ? d * (1 + (distance.f() - 1) * seated) : d;
    }

    /** Where your own player model is drawn instead: the change from where it stands. */
    @Nullable
    public Vec3d playerShift(float t, float bent) {
        if (!riding() || mc.player == null || !model().ready()) {
            return null;
        }
        Pose p = pose(t);
        float w = way(p.seated, model().car);
        Vector3f hip = new Vector3f(model().hip);
        // Bent forward, the model's hips move back and up: bring them onto the seat again.
        float back = 12 * SkinLimbs.PX * (float) Math.sin(bent), up = 12 * SkinLimbs.PX * (1 - (float) Math.cos(bent));
        hip.add(0, 0, back);
        Vec3d s = p.at(hip).subtract(0, 12 * SkinLimbs.PX + up, 0);
        Vec3d me = new Vec3d(MathHelper.lerp(t, mc.player.lastRenderX, mc.player.getX()), MathHelper.lerp(t, mc.player.lastRenderY, mc.player.getY()),
                MathHelper.lerp(t, mc.player.lastRenderZ, mc.player.getZ()));
        return s.subtract(me).multiply(w);
    }

    /** 0..1: how much of the sitting pose your own model takes. */
    public float sitting(float t) {
        return riding() ? way(MathHelper.lerp(t, oSeated, seated), model().car) : 0;
    }

    public float headingAt(float t) {
        return MathHelper.lerpAngleDegrees(t, oHeading, heading);
    }

    public float leanAt(float t) {
        return MathHelper.lerp(t, oLean, lean);
    }

    float steerAt(float t) {
        return MathHelper.lerp(t, oSteer, steer);
    }

    double pedals(float t) {
        return MathHelper.lerp(t, oSpin, spin) / 0.40 * 0.42;
    }

    // ------------------------------------------------------------------ drawing

    private int paintColour() {
        return 0xFF000000 | switch (paint.get()) {
            case FACTORY -> ride().paint;
            case THEME -> Tokens.accent();
            case OWN -> own.color();
        };
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (state == State.GONE || mc.player == null) {
            return;
        }
        if (!registered) {
            registered = true;
            SurfaceQueue.beforeWorld("garage", this::beforeWorld);
        }
        RideModel m = model();
        if (!m.ready()) {
            return;
        }
        drawn++;
        float t = fx.tickDelta;
        Pose p = pose(t);
        float in = smooth(MathHelper.lerp(t, oAppear, appear));
        MatrixStack ms = fx.matrices;
        ms.push();
        ms.translate(p.x - fx.cam.x, p.y - fx.cam.y, p.z - fx.cam.z);
        shadow(ms, vcp, m, in);
        ms.multiplyPositionMatrix(p.turn);
        if (in < 1) {
            ms.translate(0, (1 - in) * 0.5f, 0);
            ms.scale(0.6f + 0.4f * in, 0.6f + 0.4f * in, 0.6f + 0.4f * in);
        }
        int packed = WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(p.x, p.y + 1.2, p.z));
        float dark = 1 - Math.max(0.12f, daylight());
        float lf = Mesh.lightFactor(packed, dark);
        boolean first = riding() && inside() && !fx.camera.isThirdPerson() && sitting(t) > 0.55f;
        float turn = steerAt(t);
        ModelBatch solid = new ModelBatch().light(lf), clear = new ModelBatch().light(lf);
        if (mirrors.on() && world.environment.ready()) {
            solid.around(world.environment.id);
            clear.around(world.environment.id);
        }
        int colour = paintColour();
        Matrix4f id = new Matrix4f();
        solid.add(m.paint, id, colour).add(m.trim, id, 0xFFFFFFFF);
        Matrix4f steering = m.steering(turn);
        solid.add(m.steer, steering, 0xFFFFFFFF);
        if (m.steerPaint != null && m.steerPaint.ready()) {
            solid.add(m.steerPaint, steering, colour);
        }
        double roll = MathHelper.lerp(t, oSpin, spin);
        for (RideModel.Wheel w : m.wheels) {
            Matrix4f at;
            if (w.steers() && !m.car && m.half < 0.5f) {
                at = new Matrix4f(steering).translate(w.x(), w.r(), w.z());
            } else {
                at = new Matrix4f().translate(w.x(), w.r(), w.z());
                if (w.steers()) {
                    at.rotateY(turn);
                }
            }
            if (w.mirrored()) {
                at.rotateY((float) Math.PI);
            }
            if (w.still() != null && w.still().ready()) {
                solid.add(w.still(), at, 0xFFFFFFFF);
            }
            solid.add(w.mesh(), new Matrix4f(at).rotateX((float) ((w.mirrored() ? -1 : 1) * (roll / w.r()) % (Math.PI * 2))), 0xFFFFFFFF);
        }
        if (m.crank != null && m.crank.ready()) {
            solid.add(m.crank, new Matrix4f().translate(m.crankAt).rotateX((float) (pedals(t) % (Math.PI * 2))), 0xFFFFFFFF);
        }
        Matrix4f[] doors = new Matrix4f[m.doors.size()];
        for (int i = 0; i < doors.length; i++) {
            RideModel.Door d = m.doors.get(i);
            doors[i] = m.door(d, MathHelper.lerp(t, oDoor[i], door[i]));
            solid.add(d.paint(), doors[i], colour).add(d.trim(), doors[i], 0xFFFFFFFF);
            clear.add(d.glass(), doors[i], first ? 0x59FFFFFF : 0xFFFFFFFF);
        }
        if (m.glass != null && m.glass.ready()) {
            clear.add(m.glass, id, first && m.car ? 0x59FFFFFF : 0xFFFFFFFF);
        }
        solid.drawNow(ms.peek(), vcp.getBuffer(FxLayers.solid()));
        if (first && body.on()) {
            limbs(ms, vcp, m, steering, packed, t);
        }
        pictures(ms, vcp, m, doors, steering, lf, first);
        lamps(fx, vcp, ms, m, p, lf);
        if (vcp instanceof VertexConsumerProvider.Immediate im) {
            im.draw();
        } else {
            dev.aqua.client.render.world.FxBuffers.flush();
        }
        clear.drawNow(ms.peek(), vcp.getBuffer(FxLayers.solid()));
        ms.pop();
        aim(fx, p, m, steering, first);
        ask(fx, p, m, doors, first);
    }

    private static float daylight() {
        double a = (mc.world.getTimeOfDay() % 24000L) / 24000.0;
        return (float) Math.max(0, Math.min(1, Math.sin((a + 0.02) * Math.PI * 2) * 2.4 + 0.30));
    }

    private void shadow(MatrixStack ms, VertexConsumerProvider vcp, RideModel m, float in) {
        VertexConsumer vc = vcp.getBuffer(FxLayers.COLOR);
        Matrix4f at = new Matrix4f(ms.peek().getPositionMatrix()).rotateY((float) Math.toRadians(-headingAt(1))).rotateX(-pitch).rotateZ(roll);
        float a = m.length / 2 * 1.10f, b = m.half * (m.half < 0.5f ? 0.9f : 1.12f);
        int rings = 5, seg = 36;
        for (int k = 0; k < rings; k++) {
            float r0 = 0.45f + 0.62f * k / rings, r1 = 0.45f + 0.62f * (k + 1) / rings;
            float f0 = 0.50f * (1 - k / (float) rings) * in, f1 = 0.50f * (1 - (k + 1) / (float) rings) * in;
            for (int i = 0; i < seg; i++) {
                double p0 = Math.PI * 2 * i / seg, p1 = Math.PI * 2 * (i + 1) / seg;
                float c0 = CarBuilder.shape(Math.cos(p0), 3.5f), s0 = CarBuilder.shape(Math.sin(p0), 3.5f), c1 = CarBuilder.shape(Math.cos(p1), 3.5f), s1 = CarBuilder.shape(Math.sin(p1), 3.5f);
                float h = 0.012f;
                if (k == 0) {
                    int full = Colors.withAlpha(0xFF000000, f0);
                    vc.vertex(at, 0, h, 0).color(full);
                    vc.vertex(at, 0, h, 0).color(full);
                    vc.vertex(at, c0 * b * r0, h, s0 * a * r0).color(full);
                    vc.vertex(at, c1 * b * r0, h, s1 * a * r0).color(full);
                }
                vc.vertex(at, c0 * b * r0, h, s0 * a * r0).color(Colors.withAlpha(0xFF000000, f0));
                vc.vertex(at, c0 * b * r1, h, s0 * a * r1).color(Colors.withAlpha(0xFF000000, f1));
                vc.vertex(at, c1 * b * r1, h, s1 * a * r1).color(Colors.withAlpha(0xFF000000, f1));
                vc.vertex(at, c1 * b * r0, h, s1 * a * r0).color(Colors.withAlpha(0xFF000000, f0));
            }
        }
    }

    private void limbs(MatrixStack ms, VertexConsumerProvider vcp, RideModel m, Matrix4f steering, int light, float t) {
        Vector3f e = m.eye;
        boolean bent = !m.car && m.half < 0.5f;
        for (int k = 0; k < 2; k++) {
            boolean left = k == 0;
            float s = left ? 1 : -1;
            Vector3f hand = new Vector3f(left ? m.gripLeft : m.gripRight).mulPosition(steering);
            Vector3f shoulder = new Vector3f(e.x + s * (m.car ? 0.27f : 0.36f), e.y - (m.car ? 0.78f : 0.50f), e.z + (m.car ? 0.06f : -0.02f));
            // The fist closes a little past the grip.
            Vector3f on = new Vector3f(hand).sub(shoulder).normalize().mul(0.04f).add(hand);
            SkinLimbs.draw(ms.peek(), vcp, mc.player, true, left, shoulder, on, m.car ? 0.64f : 0.72f, light);
            Vector3f hip = new Vector3f(m.hip).add(s * 0.12f, 0.02f, 0.02f), foot = new Vector3f(left ? m.footLeft : m.footRight);
            if (m.crank != null) {
                double a = pedals(t) + (left ? 0 : Math.PI);
                foot.set(s * 0.14f, m.crankAt.y + (float) Math.cos(a) * 0.15f + 0.05f, m.crankAt.z + (float) Math.sin(a) * 0.15f + 0.05f);
            }
            if (bent && m.crank == null) {
                hip.add(s * 0.06f, 0, 0.05f);
            }
            SkinLimbs.draw(ms.peek(), vcp, mc.player, false, left, hip, foot, 0.9f, light);
        }
    }

    /** The mirrors, the dash screen and the clocks: pictures on flat faces. */
    private void pictures(MatrixStack ms, VertexConsumerProvider vcp, RideModel m, Matrix4f[] doors, Matrix4f steering, float lf, boolean first) {
        Matrix4f base = ms.peek().getPositionMatrix();
        if (mirrors.on() && world.environment.ready()) {
            int tone = 0xFFFFFFFF;
            for (int i = 0; i < m.mirrors.size(); i++) {
                int d = m.mirrorDoor.get(i);
                Matrix4f at = d >= 0 ? new Matrix4f(base).mul(doors[d]) : base;
                face(vcp.getBuffer(SurfaceLayers.of(picture(m, i).id)), at, m.mirrors.get(i), tone, false);
            }
        }
        if (first && screen.on() && dash.surface().ready()) {
            Matrix4f at = m.screenSteers ? new Matrix4f(base).mul(steering) : base;
            face(vcp.getBuffer(SurfaceLayers.of(dash.surface().texture())), at, m.screen, 0xFFFFFFFF, true);
            if (m.dials != null && dash.dials().ready()) {
                face(vcp.getBuffer(SurfaceLayers.of(dash.dials().texture())), base, m.dials, 0xFFFFFFFF, true);
            }
        }
    }

    private WorldEye.Picture picture(RideModel m, int i) {
        return world.mirrors[i];
    }

    private static void face(VertexConsumer vc, Matrix4f at, Vector3f[] c, int colour, boolean flipped) {
        float[] u = {0, 1, 1, 0}, v = flipped ? new float[]{1, 1, 0, 0} : new float[]{0, 0, 1, 1};
        for (int i = 0; i < 4; i++) {
            vc.vertex(at, c[i].x, c[i].y, c[i].z).texture(u[i], v[i]).color(colour);
        }
    }

    private void lamps(Fx fx, VertexConsumerProvider vcp, MatrixStack ms, RideModel m, Pose p, float lf) {
        if (!lightsOn && !brake) {
            return;
        }
        VertexConsumer sparks = vcp.getBuffer(FxLayers.spark());
        for (Vector3f l : m.tails) {
            Vec3d a = p.at(l);
            fx.billboardTex(sparks, a.x, a.y, a.z, m.lampSize * (brake ? 1.7f : 0.9f), Colors.withAlpha(0xFFFF2A30, brake ? 0.95f : 0.45f));
        }
        if (!lightsOn) {
            return;
        }
        VertexConsumer glow = vcp.getBuffer(FxLayers.GLOW);
        Matrix4f at = ms.peek().getPositionMatrix();
        boolean first = !fx.camera.isThirdPerson() && riding();
        for (Vector3f l : m.lamps) {
            Vec3d a = p.at(l);
            if (!first) {
                fx.billboardTex(sparks, a.x, a.y, a.z, m.lampSize * 2.6f, 0xD0FFF4DC);
                beam(glow, at, l);
            }
        }
        // A pool of light on the road.
        float w = m.car ? 2.4f : 1.5f;
        VertexConsumer pool = vcp.getBuffer(FxLayers.spark());
        for (int k = 0; k < 2; k++) {
            float z0 = m.length / 2 + 0.2f + k * 0.8f, z1 = z0 + 5.5f + k * 3.5f, h = 0.05f + k * 0.02f;
            int c = Colors.withAlpha(0xFFFFF0D0, 0.50f - 0.16f * k);
            pool.vertex(at, w, h, z1).texture(0, 0).color(c);
            pool.vertex(at, -w, h, z1).texture(1, 0).color(c);
            pool.vertex(at, -w, h, z0).texture(1, 1).color(c);
            pool.vertex(at, w, h, z0).texture(0, 1).color(c);
        }
    }

    private static void beam(VertexConsumer vc, Matrix4f at, Vector3f l) {
        int near = Colors.withAlpha(0xFFFFF2D8, 0.13f), far = Colors.withAlpha(0xFFFFF2D8, 0f);
        int n = 14;
        float len = 4.2f;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            vc.vertex(at, l.x + c0 * 0.08f, l.y + s0 * 0.06f, l.z).color(near);
            vc.vertex(at, l.x + c1 * 0.08f, l.y + s1 * 0.06f, l.z).color(near);
            vc.vertex(at, l.x + c1 * 0.85f, l.y - 0.45f + s1 * 0.45f, l.z + len).color(far);
            vc.vertex(at, l.x + c0 * 0.85f, l.y - 0.45f + s0 * 0.45f, l.z + len).color(far);
        }
    }

    /** What you look at on the dash. */
    private void aim(Fx fx, Pose p, RideModel m, Matrix4f steering, boolean first) {
        dash.away();
        if (!first || !screen.on()) {
            return;
        }
        Matrix4f at = new Matrix4f(p.turn);
        if (m.screenSteers) {
            at.mul(steering);
        }
        Vector3f[] c = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            c[i] = new Vector3f(m.screen[i]).mulPosition(at).add((float) (p.x - fx.cam.x), (float) (p.y - fx.cam.y), (float) (p.z - fx.cam.z));
        }
        Vector3f d = new Vector3f(0, 0, -1).rotate(fx.camera.getRotation());
        Vector3f across = new Vector3f(c[1]).sub(c[0]), down = new Vector3f(c[3]).sub(c[0]), n = new Vector3f(across).cross(down);
        float k = n.dot(d);
        if (Math.abs(k) < 1e-6f) {
            return;
        }
        float dist = n.dot(c[0]) / k;
        if (dist <= 0) {
            return;
        }
        Vector3f hit = d.mul(dist).sub(c[0]);
        float u = hit.dot(across) / across.lengthSquared(), v = hit.dot(down) / down.lengthSquared();
        if (u >= -0.02f && u <= 1.02f && v >= -0.04f && v <= 1.04f) {
            dash.point(MathHelper.clamp(u, 0, 1), MathHelper.clamp(v, 0, 1));
        }
    }

    /** Hands the helper what the mirrors and the paint need. */
    private void ask(Fx fx, Pose p, RideModel m, Matrix4f[] doors, boolean first) {
        if (!mirrors.on()) {
            return;
        }
        List<WorldEye.Glass> glass = new ArrayList<>();
        Vector3f behind = new Vector3f(0, -0.015f, -1).normalize().mulDirection(p.turn);
        for (int i = 0; i < m.mirrors.size(); i++) {
            int d = m.mirrorDoor.get(i);
            Matrix4f at = new Matrix4f(p.turn);
            if (d >= 0) {
                at.mul(doors[d]);
            }
            Vector3f[] c = new Vector3f[4];
            for (int k = 0; k < 4; k++) {
                c[k] = new Vector3f(m.mirrors.get(i)[k]).mulPosition(at);
            }
            glass.add(new WorldEye.Glass(c, behind));
        }
        Vector3f eye = first ? new Vector3f((float) (fx.cam.x - p.x), (float) (fx.cam.y - p.y), (float) (fx.cam.z - p.z)) : new Vector3f(m.eye).mulPosition(p.turn);
        world.look(p.x, p.y, p.z, eye, glass, true, new Vector3f(0, m.height * 0.8f, 0));
    }

    private void beforeWorld() {
        if (state == State.GONE || !isEnabled()) {
            return;
        }
        if (mirrors.on() || screen.on()) {
            world.upload();
        }
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (screen.on() && riding() && inside()) {
            dash.draw(this, world.map, dt);
        }
    }

    /** Tilt of the ride for the camera's roll. */
    public static void roll(Camera camera, float t) {
        Garage g = get();
        if (g != null && g.isEnabled()) {
            float r = g.cameraRoll(t);
            if (Math.abs(r) > 0.0005f) {
                camera.getRotation().mul(new Quaternionf().rotateZ(r));
            }
        }
    }
}
