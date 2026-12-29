package dev.aqua.client.cosmetic.knife;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.module.cosmetic.Knives;
import dev.aqua.client.module.visual.Animations;
import dev.aqua.client.module.visual.HandAura;
import dev.aqua.client.module.visual.HandPose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The knife in your own hands in first person: decides which animation of {@link KnifeMotion} plays
 * (pulling out, swinging, stabbing, using, inspecting, standing still) and draws hand and knife. It only
 * watches what the game does; attacks, cooldown and item use are untouched.
 *
 * <p>Time is counted in game ticks plus the part of the current one, so it looks the same at any frame rate.
 */
public final class KnifeView {
    /** What a hand is doing. */
    public enum Act { IDLE, DRAW, SLASH_A, SLASH_B, STAB, INSPECT }

    private static final class Side {
        Object key;
        Act act = Act.IDLE;
        KnifeMotion.Clip clip;
        float start, length, blendStart, blendTime, amount = 1;
        boolean second, using, aiming;
        float use, sprint, fall, last;
        final float[] from = new float[KnifeMotion.CHANNELS], pose = new float[KnifeMotion.CHANNELS];
        int serial;

        void play(Act a, KnifeMotion.Clip c, float now, float seconds, float blend) {
            System.arraycopy(pose, 0, from, 0, pose.length);
            act = a;
            clip = c;
            start = now;
            length = seconds;
            blendStart = now;
            blendTime = blend;
            amount = 1;
            serial++;
        }
    }

    private static final Side[] SIDES = {new Side(), new Side()};
    private static long ticks;
    private static int lastSwing = -1;
    private static boolean wasSwinging;

    private KnifeView() {}

    private static float now(float tickProgress) {
        return (ticks % 1_000_000L + tickProgress) / 20f;
    }

    /** What the hand is doing right now (used by the in-game tests). */
    public static Act act(boolean mainHand) {
        return SIDES[mainHand ? 0 : 1].act;
    }

    /** The pose drawn in the last frame: a copy of {@link KnifeMotion}'s channels (used by the in-game tests). */
    public static float[] pose(boolean mainHand) {
        return SIDES[mainHand ? 0 : 1].pose.clone();
    }

    /** How many animations have started in this hand (used by the in-game tests). */
    public static int started(boolean mainHand) {
        return SIDES[mainHand ? 0 : 1].serial;
    }

    /** Once per game tick: notices new swings. */
    public static void tick(ClientPlayerEntity p) {
        ticks++;
        boolean fresh = p.handSwinging && (!wasSwinging || p.handSwingTicks < lastSwing);
        wasSwinging = p.handSwinging;
        lastSwing = p.handSwingTicks;
        if (fresh) {
            swing(p, SIDES[p.preferredHand == Hand.OFF_HAND ? 1 : 0]);
        }
    }

    private static void swing(ClientPlayerEntity p, Side s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Knives.Held held = s.key instanceof Key k ? k.held : null;
        if (held == null || now(0) - s.last > 0.5f) {
            return;
        }
        KnifeMotion.Hold h = KnifeMotion.of(held.type().name());
        boolean mining = mc.options.attackKey.isPressed() && mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK;
        boolean use = mc.options.useKey.isPressed() && !mc.options.attackKey.isPressed();
        boolean heavy = use || !mining && !p.isOnGround() && p.getVelocity().y < -0.08 && !p.isTouchingWater() && !p.isClimbing();
        Animations a = Aqua.module(Animations.class);
        float slow = a != null && a.isEnabled() ? a.swingDuration(20) / 20f : 1f;
        s.second = !s.second;
        Act act = heavy ? Act.STAB : s.second ? Act.SLASH_A : Act.SLASH_B;
        KnifeMotion.Clip c = heavy ? h.stab() : s.second ? h.slashA() : h.slashB();
        s.play(act, c, now(0), c.seconds * slow, 0.07f);
        s.amount = mining ? 0.7f : use ? 0.6f : 1f;
    }

    private record Key(Knives.Held held, int slot, Object item) {}

    /**
     * Draws the knife with its hand in place of the held item.
     *
     * @param lowered 0..1, how far the old item has gone down while you switch to another slot
     * @return false if this is not a knife or its model is still being built: the game then draws the item
     */
    public static boolean render(AbstractClientPlayerEntity player, float tickProgress, Hand hand, ItemStack stack, float lowered, MatrixStack matrices,
                                 OrderedRenderCommandQueue queue, int light) {
        Knives module = Aqua.modules() == null ? null : Aqua.module(Knives.class);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (module == null || !module.isEnabled() || player != mc.player || player.isUsingSpyglass()) {
            return false;
        }
        boolean main = hand == Hand.MAIN_HAND;
        Side s = SIDES[main ? 0 : 1];
        int slot = main ? Knives.shownMainSlot() : -1;
        Knives.Held held = module.look(stack, slot);
        if (held == null || held.type() == Knives.Type.STAR_WAND) {
            // Not a knife; the wand has a pose and a swing of its own (WeaponRenderer).
            s.key = null;
            s.act = Act.IDLE;
            s.clip = null;
            java.util.Arrays.fill(s.pose, 0);
            return false;
        }
        KnifeMotion.Hold h = KnifeMotion.of(held.type().name());
        float now = now(tickProgress);
        float dt = Math.max(0f, Math.min(0.1f, now - s.last));
        s.last = now;
        boolean calm = Aqua.ui().reducedMotion.on();
        Key key = new Key(held, slot, stack.getItem());
        if (!key.equals(s.key)) {
            boolean fresh = !(s.key instanceof Key old) || old.slot != slot || old.item != stack.getItem() || old.held.type() != held.type();
            s.key = key;
            if (fresh) {
                boolean show = module.pullOut() && !calm;
                KnifeMotion.Clip c = show ? h.draw() : KnifeMotion.RAISE;
                s.play(Act.DRAW, c, now, c.seconds, 0);
                if (show && main && module.drawSound()) {
                    mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.ITEM_ARMOR_EQUIP_IRON.value(), 1.65f, 0.22f));
                }
            }
        }

        // The animation of the moment.
        Animations a = Aqua.module(Animations.class);
        float inspect = main && a != null && a.inspectingKnife() ? a.inspectProgress(tickProgress) : -1f;
        if (inspect >= 0 && s.act != Act.INSPECT) {
            s.play(Act.INSPECT, h.inspect(), now, 1, 0.12f);
        } else if (inspect < 0 && s.act == Act.INSPECT) {
            s.play(Act.IDLE, null, now, 1, 0.14f);
        } else if (s.act != Act.IDLE && s.act != Act.INSPECT && now - s.start >= s.length) {
            s.play(Act.IDLE, null, now, 1, 0.08f);
        }
        float[] p = new float[KnifeMotion.CHANNELS];
        if (s.clip != null) {
            s.clip.at(inspect >= 0 ? inspect : (now - s.start) / s.length, p);
            if (s.amount != 1) {
                for (int i = 0; i < p.length; i++) {
                    p[i] *= s.amount;
                }
            }
        }
        if (s.blendTime > 0 && now - s.blendStart < s.blendTime) {
            float k = Math.max(0f, (now - s.blendStart) / s.blendTime);
            KnifeMotion.blend(s.from, p, k * k * (3 - 2 * k), p);
        }
        System.arraycopy(p, 0, s.pose, 0, p.length);

        // On top of it: using the item, running, falling and breathing.
        boolean using = player.isUsingItem() && player.getActiveHand() == hand;
        String how = using ? stack.getUseAction().name() : "";
        if (s.using && !using && s.aiming) {
            s.play(Act.STAB, h.stab(), now, h.stab().seconds, 0.05f);
        }
        s.using = using;
        s.aiming = using && (how.equals("BOW") || how.equals("TRIDENT") || how.equals("SPEAR"));
        s.use = follow(s.use, using ? 1 : 0, 14, dt);
        s.sprint = follow(s.sprint, player.isSprinting() && player.isOnGround() && s.act == Act.IDLE && !using ? 1 : 0, 8, dt);
        s.fall = follow(s.fall, player.isOnGround() || calm ? 0 : (float) Math.max(-1, Math.min(1, player.getVelocity().y * 1.4)), 9, dt);
        if (s.aiming) {
            // Drawn back like a throw, then let go forwards.
            p[KnifeMotion.X] += 0.05f * s.use;
            p[KnifeMotion.Y] += 0.16f * s.use;
            p[KnifeMotion.Z] += 0.10f * s.use;
            p[KnifeMotion.TILT] -= 34 * s.use;
        } else {
            // Held across in front of you; eating and drinking bob.
            float bob = how.equals("EAT") || how.equals("DRINK") ? (float) Math.sin(now * 20) * 0.018f : 0;
            p[KnifeMotion.X] -= 0.17f * s.use;
            p[KnifeMotion.Y] += (0.10f + bob) * s.use;
            p[KnifeMotion.LEAN] += 38 * s.use;
            p[KnifeMotion.TILT] -= 16 * s.use;
            p[KnifeMotion.TWIST] += 14 * s.use;
        }
        if (!calm) {
            p[KnifeMotion.Y] += (float) Math.sin(now * 1.9) * 0.0035f - s.fall * 0.035f;
            p[KnifeMotion.LEAN] += (float) Math.sin(now * 1.3 + 1) * 0.6f;
            p[KnifeMotion.TWIST] += (float) Math.sin(now * 0.9) * 1.6f;
            p[KnifeMotion.TILT] += s.fall * 5;
        }
        p[KnifeMotion.X] -= 0.05f * s.sprint;
        p[KnifeMotion.Y] -= 0.05f * s.sprint;
        p[KnifeMotion.LEAN] += 20 * s.sprint;
        p[KnifeMotion.TWIST] += 16 * s.sprint;
        p[KnifeMotion.Y] -= 0.7f * lowered;
        p[KnifeMotion.TILT] += 20 * lowered;

        Matrix4f grip = new Matrix4f(), knife = new Matrix4f();
        KnifeMotion.place(h, p, module.sizeOf(), grip, knife);
        float level = Mesh.lightFactor(light, 0f);
        ModelBatch batch = new ModelBatch().light(level).glint(module.shines(stack, main) ? 1f : 0f);
        int c1 = Aqua.theme().accent(), c2 = Aqua.theme().accent2();
        if (!KnifeSkins.add(batch, held.type(), held.finish().name(), c1, c2, 1f, knife, p[KnifeMotion.FOLD], p[KnifeMotion.FOLD2])) {
            return false;
        }
        boolean right = main == (player.getMainArm() == Arm.RIGHT);
        matrices.push();
        if (a != null) {
            a.apply(matrices, main);
        }
        HandPose pose = Aqua.module(HandPose.class);
        if (pose != null) {
            pose.apply(matrices, main);
        }
        if (!right) {
            matrices.scale(-1f, 1f, 1f);
        }
        if (a != null) {
            a.record(main, matrices.peek().getPositionMatrix().transformPosition(knife.getTranslation(new Vector3f())));
        }
        HandAura ha = Aqua.modules().get(HandAura.class);
        int aura = ha != null ? ha.outline(main) : 0;
        if (aura != 0) {
            batch.submitAura(matrices, queue, aura);
        }
        batch.submit(matrices, queue);
        if (module.arm() && !player.isInvisible()) {
            arm(player, h, p, grip, right, matrices, queue, light);
        }
        matrices.pop();
        Knives.countDrawn(main);
        return true;
    }

    /** The player's own arm with their skin, drawn by the game (or as their 3D Skin's arm). */
    @SuppressWarnings("unchecked")
    private static void arm(AbstractClientPlayerEntity player, KnifeMotion.Hold h, float[] p, Matrix4f grip, boolean right, MatrixStack matrices,
                            OrderedRenderCommandQueue queue, int light) {
        var skin = player.getSkin();
        Matrix4f at = new Matrix4f();
        KnifeMotion.arm(h, p, grip, skin.model() == net.minecraft.entity.player.PlayerSkinType.SLIM, at);
        // The left hand is a mirror image; its arm is the left one, so it is mirrored back.
        float side = right ? 1f : -1f;
        at.scale(side, 1f, 1f);
        // The game puts the arm part at the shoulder, turned a little; undo both.
        at.rotateZ(-0.1f * side).translate(side * 5f / 16f, -2f / 16f, 0);
        var renderer = (net.minecraft.client.render.entity.PlayerEntityRenderer<AbstractClientPlayerEntity>)
                (Object) MinecraftClient.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        matrices.push();
        matrices.multiplyPositionMatrix(at);
        if (right) {
            renderer.renderRightArm(matrices, queue, light, skin.body().texturePath(), player.isModelPartVisible(net.minecraft.entity.player.PlayerModelPart.RIGHT_SLEEVE));
        } else {
            renderer.renderLeftArm(matrices, queue, light, skin.body().texturePath(), player.isModelPartVisible(net.minecraft.entity.player.PlayerModelPart.LEFT_SLEEVE));
        }
        matrices.pop();
    }

    private static float follow(float v, float to, float speed, float dt) {
        return v + (to - v) * (1 - (float) Math.exp(-speed * dt));
    }
}
