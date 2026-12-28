package dev.aqua.client.spar;

import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.MannequinEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.thrown.SplashPotionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.potion.Potions;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

/** The opponent: a mannequin that walks with a player's physics, and the head that steers it. */
final class SparBot {
    static final String TAG = "aqua_sparring";
    final MannequinEntity body;
    final ServerPlayerEntity rival;
    private final Sparring rules;
    private final Sparring.Bot kind;
    private final Random random = Random.create();
    int swings, hits, healed, launches, shots;
    private int cooldown = 10, side = 1, sideFor, using, launch, potions, apples, rest, shield;
    private boolean eating, drawing, falling;
    private double apex;

    private SparBot(Sparring rules, Sparring.Bot kind, MannequinEntity body, ServerPlayerEntity rival) {
        this.rules = rules;
        this.kind = kind;
        this.body = body;
        this.rival = rival;
        potions = rules.potions();
        apples = rules.apples();
        launch = 60;
    }

    static ItemStack healing() {
        return PotionContentsComponent.createStack(Items.SPLASH_POTION, Potions.STRONG_HEALING);
    }

    /** Puts one down a few steps in front of the player, on ground it can stand on; null without room. */
    @Nullable
    static SparBot create(Sparring rules, Sparring.Bot kind, ServerPlayerEntity p) {
        ServerWorld w = p.getEntityWorld();
        for (int far = 7; far >= 2; far--) {
            for (int turn = 0; turn < 8; turn++) {
                double a = Math.toRadians(p.getYaw() + 90) + (turn + 1) / 2 * (turn % 2 == 0 ? 0.6 : -0.6);
                BlockPos.Mutable at = BlockPos.ofFloored(p.getX() + Math.cos(a) * far, p.getY() + 3, p.getZ() + Math.sin(a) * far).mutableCopy();
                for (int down = 0; down < 7; down++, at.move(0, -1, 0)) {
                    if (w.getBlockState(at).getCollisionShape(w, at).isEmpty() && w.getBlockState(at.up()).getCollisionShape(w, at.up()).isEmpty()
                            && w.getFluidState(at).isEmpty() && w.getBlockState(at.down()).isSolidBlock(w, at.down())) {
                        MannequinEntity m = EntityType.MANNEQUIN.create(w, SpawnReason.COMMAND);
                        if (m == null) {
                            return null;
                        }
                        m.addCommandTag(TAG);
                        m.setCustomName(Text.literal(kind.label));
                        m.setCustomNameVisible(true);
                        m.setHideDescription(true);
                        SparBot b = new SparBot(rules, kind, m, p);
                        m.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                        b.dress();
                        b.look(0);
                        w.spawnEntity(m);
                        return b;
                    }
                }
            }
        }
        return null;
    }

    private void dress() {
        body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(kind == Sparring.Bot.MACE ? Items.MACE : Items.DIAMOND_SWORD));
        if (kind == Sparring.Bot.UHC) {
            body.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        }
        if (rules.armour()) {
            body.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            body.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            body.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            body.equipStack(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        }
        body.setHealth(body.getMaxHealth());
    }

    void sound(SoundEvent s, float volume, float pitch) {
        world().playSound(null, rival.getX(), rival.getY(), rival.getZ(), s, SoundCategory.PLAYERS, volume, pitch);
    }

    private void here(SoundEvent s, float volume, float pitch) {
        world().playSound(null, body.getX(), body.getY(), body.getZ(), s, SoundCategory.PLAYERS, volume, pitch);
    }

    private ServerWorld world() {
        return (ServerWorld) body.getEntityWorld();
    }

    /** Turns to the rival; {@code down} looks lower by that many degrees. */
    private void look(float down) {
        Vec3d d = rival.getEyePos().subtract(body.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalLength()));
        // It turns fast, not at once.
        yaw = body.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(yaw - body.getYaw()), -38, 38);
        body.setYaw(yaw);
        body.setHeadYaw(yaw);
        body.setBodyYaw(yaw);
        body.setPitch(MathHelper.clamp(pitch + down, -90, 90));
    }

    void stand() {
        look(0);
        move(0, 0, false);
        body.setJumping(false);
    }

    /** The round is over: it bows its head, or cheers with a jump. */
    void end(boolean beaten) {
        stop();
        move(0, 0, false);
        body.setJumping(!beaten);
        if (beaten) {
            body.setPitch(50);
            world().spawnParticles(ParticleTypes.POOF, body.getX(), body.getY() + 1, body.getZ(), 14, 0.3, 0.6, 0.3, 0.03);
        }
    }

    private void stop() {
        body.clearActiveItem();
        using = 0;
        eating = drawing = false;
        shield = 0;
    }

    private void move(float forward, float left, boolean sprint) {
        body.forwardSpeed = forward;
        body.sidewaysSpeed = left;
        body.setSprinting(sprint && forward > 0);
        // Running is a third faster, as for you; hurrying with something in use is slow.
        body.setMovementSpeed((sprint && forward > 0 ? 0.13f : 0.1f) * (body.isUsingItem() ? 0.25f : 1f));
    }

    void tick() {
        double dist = Math.sqrt(body.squaredDistanceTo(rival));
        cooldown = Math.max(0, cooldown - 1);
        rest = Math.max(0, rest - 1);
        look(0);
        body.setJumping(false);
        if (--sideFor <= 0) {
            side = random.nextBoolean() ? 1 : -1;
            sideFor = 10 + random.nextInt(26);
        }
        if (dist > 40) {
            // You left it behind: it comes after you.
            move(1, 0, true);
            hop();
            return;
        }
        boolean busy = switch (kind) {
            case SWORD -> false;
            case MACE -> mace(dist);
            case POT -> pot(dist);
            case UHC -> uhc(dist);
        };
        if (!busy) {
            duel(dist);
        }
    }

    /** Over a step in the way. */
    private void hop() {
        if (body.horizontalCollision && body.isOnGround() || body.isTouchingWater()) {
            body.setJumping(true);
        }
    }

    /** Spacing: in for the hit, out while the weapon recovers, always to one side. */
    private void duel(double dist) {
        Sparring.Level l = rules.level();
        boolean ready = cooldown <= 2;
        float forward = dist > 4 || ready ? 1 : dist < 2.6 ? -0.8f : 0;
        move(forward, side * (dist < 5 ? 0.7f : 0.15f), dist > 3.4 || ready);
        hop();
        if (ready && dist < 4.2 && dist > 2.4 && body.isOnGround() && random.nextFloat() < l.aim * 0.35f) {
            body.setJumping(true); // for a critical hit on the way down
        }
        if (cooldown > 0 || dist > l.reach + 0.6 || reach() > l.reach || !body.canSee(rival)) {
            return;
        }
        boolean up = !body.isOnGround() && body.getVelocity().y > 0;
        if (up && l.ordinal() > 0) {
            return;
        }
        swing(kind == Sparring.Bot.MACE ? 6 : 7, !body.isOnGround(), kind == Sparring.Bot.MACE ? 33 : 13);
    }

    /** From its eyes to the nearest point of you. */
    private double reach() {
        Vec3d eye = body.getEyePos();
        var box = rival.getBoundingBox();
        double x = MathHelper.clamp(eye.x, box.minX, box.maxX) - eye.x, y = MathHelper.clamp(eye.y, box.minY, box.maxY) - eye.y, z = MathHelper.clamp(eye.z, box.minZ, box.maxZ) - eye.z;
        return Math.sqrt(x * x + y * y + z * z);
    }

    private void swing(float damage, boolean critical, int recover) {
        Sparring.Level l = rules.level();
        body.swingHand(Hand.MAIN_HAND, true);
        swings++;
        cooldown = recover + (l.wait > 0 ? random.nextInt(l.wait + 1) : 0);
        if (random.nextFloat() > l.aim) {
            here(SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE, 0.8f, 1f);
            return;
        }
        if (hurt(damage * (critical ? 1.5f : 1f) * l.power)) {
            float push = body.isSprinting() ? 0.9f : 0.45f, yaw = body.getYaw() * MathHelper.RADIANS_PER_DEGREE;
            rival.takeKnockback(push, MathHelper.sin(yaw), -MathHelper.cos(yaw));
            rival.knockedBack = true;
            body.setSprinting(false);
            here(critical ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1f, 1f);
            if (critical) {
                world().spawnParticles(ParticleTypes.CRIT, rival.getX(), rival.getBodyY(0.6), rival.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
            }
        }
    }

    /** Damage as it is meant, whatever the world's difficulty would make of it. */
    private boolean hurt(float amount) {
        amount = switch (world().getDifficulty()) {
            case EASY -> amount <= 2 ? amount : amount * 2 - 2;
            case HARD -> amount / 1.5f;
            default -> amount;
        };
        boolean hit = rival.damage(world(), world().getDamageSources().mobAttack(body), amount);
        if (hit) {
            hits++;
            body.onAttacking(rival);
        }
        return hit;
    }

    // ------------------------------------------------------------------ mace

    private boolean mace(double dist) {
        if (falling) {
            Vec3d to = rival.getEntityPos().add(rival.getVelocity().multiply(3, 0, 3)).subtract(body.getEntityPos());
            Vec3d v = body.getVelocity();
            double steer = 0.05 + 0.03 * rules.level().ordinal(), most = 0.55;
            Vec3d flat = new Vec3d(MathHelper.clamp(to.x * 0.14, -most, most), 0, MathHelper.clamp(to.z * 0.14, -most, most));
            body.setVelocity(MathHelper.lerp(steer * 3, v.x, flat.x), v.y, MathHelper.lerp(steer * 3, v.z, flat.z));
            body.knockedBack = true;
            apex = Math.max(apex, body.getY());
            double fallen = apex - body.getY();
            if (v.y < 0 && fallen > 1.5 && reach() < rules.level().reach + 0.3) {
                // The mace's own rule: 4 for each of the first three blocks, 2 for the next five, then 1.
                double bonus = Math.min(fallen, 3) * 4 + MathHelper.clamp(fallen - 3, 0, 5) * 2 + Math.max(0, fallen - 8);
                body.swingHand(Hand.MAIN_HAND, true);
                swings++;
                if (random.nextFloat() < rules.level().aim && hurt((float) (6 + bonus) * rules.level().power)) {
                    Vec3d away = rival.getEntityPos().subtract(body.getEntityPos()).multiply(1, 0, 1).normalize();
                    rival.addVelocity(away.x * 0.6, 0.45, away.z * 0.6);
                    rival.knockedBack = true;
                    here(fallen > 5 ? SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY : SoundEvents.ITEM_MACE_SMASH_GROUND, 1f, 1f);
                    world().spawnParticles(ParticleTypes.GUST, rival.getX(), rival.getY() + 0.3, rival.getZ(), 3, 0.6, 0.1, 0.6, 0);
                }
                body.setVelocity(body.getVelocity().multiply(0.4, 0, 0.4).add(0, 0.35, 0));
                body.fallDistance = 0;
                falling = false;
                cooldown = 30;
                launch = 50 + random.nextInt(50) + 20 * rules.level().wait;
            } else if (body.isOnGround() && v.y <= 0.01 && fallen > 0.5) {
                falling = false;
                cooldown = 14;
                launch = 40 + random.nextInt(40);
            }
            return true;
        }
        if (--launch > 0 || !body.isOnGround() || dist > 18) {
            return false;
        }
        for (int i = 2; i < 9; i++) {
            BlockPos over = body.getBlockPos().up(i);
            if (!world().getBlockState(over).getCollisionShape(world(), over).isEmpty()) {
                launch = 20;
                return false; // a roof
            }
        }
        // A wind charge at its own feet.
        look(90);
        body.swingHand(Hand.MAIN_HAND, true);
        Vec3d to = rival.getEntityPos().subtract(body.getEntityPos()).multiply(0.045);
        body.setVelocity(to.x, 1.15 + 0.12 * rules.level().ordinal(), to.z);
        body.knockedBack = true;
        here(SoundEvents.ENTITY_WIND_CHARGE_THROW, 0.6f, 0.9f);
        here(SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), 1f, 1f);
        world().spawnParticles(ParticleTypes.GUST_EMITTER_SMALL, body.getX(), body.getY() + 0.2, body.getZ(), 1, 0, 0, 0, 0);
        apex = body.getY();
        falling = true;
        launches++;
        return true;
    }

    // ------------------------------------------------------------------ potions

    private boolean pot(double dist) {
        if (using > 0) {
            // Down to the ground, a few steps away from you.
            using--;
            move(dist < 6 ? -1 : 0.4f, side * 0.5f, false);
            look(80);
            if (using == 4) {
                ItemStack stack = healing();
                SplashPotionEntity p = new SplashPotionEntity(world(), body, stack);
                p.setVelocity(body.getVelocity().x, -0.5, body.getVelocity().z);
                world().spawnEntity(p);
                body.swingHand(Hand.MAIN_HAND, true);
                here(SoundEvents.ENTITY_SPLASH_POTION_THROW, 0.5f, 0.8f);
                potions--;
                healed++;
            }
            if (using == 0) {
                body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
                rest = 12;
            }
            return true;
        }
        if (potions > 0 && rest == 0 && body.getHealth() <= 8 + rules.level().ordinal()) {
            body.equipStack(EquipmentSlot.MAINHAND, healing());
            using = 10;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ UHC

    private boolean uhc(double dist) {
        if (eating) {
            move(-1, side * 0.6f, false);
            if (--using <= 0) {
                eating = false;
                body.clearActiveItem();
                body.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
                body.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 2400, 0));
                here(SoundEvents.ENTITY_PLAYER_BURP, 0.5f, 1f);
                body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
                healed++;
            }
            return true;
        }
        if (drawing) {
            move(0, side * 0.8f, false);
            if (--using <= 0 || dist < 4) {
                if (using <= 0 && body.canSee(rival)) {
                    shoot(dist);
                }
                drawing = false;
                body.clearActiveItem();
                body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
                rest = 14;
            }
            return true;
        }
        if (apples > 0 && body.getHealth() <= 9 && dist > 2.5) {
            apples--;
            shield = 0;
            body.clearActiveItem();
            body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_APPLE));
            body.setCurrentHand(Hand.MAIN_HAND);
            eating = true;
            using = 32;
            return true;
        }
        if (dist > 8 && rest == 0 && body.canSee(rival)) {
            shield = 0;
            body.clearActiveItem();
            body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            body.setCurrentHand(Hand.MAIN_HAND);
            drawing = true;
            using = 22;
            return true;
        }
        // An axe against a raised shield.
        if (rival.isBlocking() && cooldown == 0 && reach() < rules.level().reach) {
            body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
            body.clearActiveItem();
            body.swingHand(Hand.MAIN_HAND, true);
            swings++;
            cooldown = 20;
            shield = 0;
            if (random.nextFloat() < rules.level().aim) {
                rival.getItemCooldownManager().set(rival.getActiveItem(), 100);
                rival.clearActiveItem();
                here(SoundEvents.ITEM_SHIELD_BREAK.value(), 1f, 1f);
            }
            return true;
        }
        if (cooldown == 0 && body.getMainHandStack().isOf(Items.DIAMOND_AXE)) {
            body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        }
        // The shield goes up while the sword recovers.
        if (shield > 0) {
            if (--shield == 0 || cooldown <= 1) {
                shield = 0;
                body.clearActiveItem();
            }
        } else if (cooldown > 6 && dist < 4 && random.nextFloat() < 0.04f + 0.05f * rules.level().ordinal()) {
            body.setCurrentHand(Hand.OFF_HAND);
            shield = 9;
        }
        return false;
    }

    private void shoot(double dist) {
        ArrowEntity a = new ArrowEntity(world(), body, new ItemStack(Items.ARROW), body.getMainHandStack());
        Vec3d aim = rival.getEntityPos().add(rival.getVelocity().multiply(dist / 3, 0, dist / 3)).add(0, rival.getHeight() * 0.45, 0);
        Vec3d d = aim.subtract(a.getEntityPos());
        a.setVelocity(d.x, d.y + d.horizontalLength() * 0.09, d.z, 2.9f, 6f - 1.7f * rules.level().ordinal());
        a.pickupType = PersistentProjectileEntity.PickupPermission.DISALLOWED;
        a.setDamage(2.0 * rules.level().power);
        world().spawnEntity(a);
        shots++;
        here(SoundEvents.ENTITY_ARROW_SHOOT, 1f, 1.1f);
    }
}
