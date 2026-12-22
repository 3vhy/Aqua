package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.Particles;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.render.world.WorldText;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Hit FX (R6 "HitFX", "TargetAura", "Damage Markers", "Hit Sounds"): effects when you hit something - a
 * hit marker on the crosshair, a slash or burst at the hit, a fading ring at the target's feet, a
 * floating HIT/CRIT marker and a sound only you hear. Visual and local only: it shows no health,
 * damage numbers or anything the game does not already show, and the ring fades after the hit.
 */
public final class HitFx extends Module implements WorldEffect {
    public enum Style implements EnumSetting.Displayable {
        SLASH("Slash"), BURST("Burst"), STAR("Star"), SPLASH("Hit Splash"), RIPPLE("Ripple"), NONE("None");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Sound implements EnumSetting.Displayable {
        NONE("None"), CLICK("Click"), DING("Ding"), CHIME("Chime"), BELL("Bell"), PLING("Pling"), BONK("Bonk"), CRYSTAL("Crystal"),
        ARROW("Arrow hit");
        final String l;

        Sound(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Effect", Style.SLASH));
    private final BoolSetting marker = add(new BoolSetting("marker", "Hit marker on crosshair", true));
    private final BoolSetting ring = add(new BoolSetting("ring", "Ring at target's feet", true)
            .describe("A ring that fades out a second after each hit (R6 \"TargetAura\")"));
    private final BoolSetting floating = add(new BoolSetting("floating", "Floating HIT / CRIT markers", true)
            .describe("Shows that you hit or landed a critical hit; no damage numbers or health"));
    private final EnumSetting<Sound> sound = add(new EnumSetting<>("sound", "Hit sound", Sound.CLICK));
    private final NumberSetting volume = add(new NumberSetting("volume", "Sound volume", 0.6, 0.0, 1.0, 0.05)
            .visibleWhen(() -> !sound.is(Sound.NONE)));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFF52E4F2, false, true));
    private final BoolSetting critStars = add(new BoolSetting("crit_stars", "Crits throw stars", true)
            .describe("Critical hits throw little stars that tumble to the ground"));
    private final ColorSetting critColor = add(new ColorSetting("crit_color", "Critical hit colour", 0xFFFFC23D, false, false));

    private record Hit(Entity target, Vec3d at, boolean crit, long start, float seed, double ground) {}

    private final List<Hit> hits = new ArrayList<>();
    private final Random random = Random.create();
    private long markerAt = -1;
    private boolean markerCrit;

    public HitFx() {
        super("hit_fx", "Hit FX", "Hit marker, slash, ring, floating CRIT markers and a hit sound when you hit.", Category.RENDER, false,
                "hit fx", "hitfx", "hit marker", "hit sound", "hit sounds", "damage markers", "target aura", "crit", "slash");
    }

    /** Called when you attack an entity (before the attack is sent). */
    public void onHit(Entity target) {
        if (mc.player == null) {
            return;
        }
        boolean crit = isCritical(target);
        Vec3d at = new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.6, target.getZ());
        hits.add(new Hit(target, at, crit, System.currentTimeMillis(), random.nextFloat(), groundBelow(target)));
        while (hits.size() > 10) {
            hits.remove(0);
        }
        markerAt = System.currentTimeMillis();
        markerCrit = crit;
        int c = crit ? critColor.color() : color.color();
        if (style.is(Style.SPLASH)) {
            // Ink thrown from the hit: droplets that fall back to the ground.
            int n = Math.round((crit ? 22 : 14) * Aqua.ui().effectIntensity.f());
            for (int i = 0; i < n; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                float sp = 1.2f + random.nextFloat() * 2.6f;
                Particles.spawn(at.x, at.y, at.z, (float) Math.cos(a) * sp, 1.2f + random.nextFloat() * 2.5f, (float) Math.sin(a) * sp,
                        0.55f + random.nextFloat() * 0.35f, 0.07f, c, 9f, 1f);
            }
        }
        if (style.is(Style.BURST)) {
            int n = Math.round((crit ? 26 : 16) * Aqua.ui().effectIntensity.f());
            for (int i = 0; i < n; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                float sp = 2f + random.nextFloat() * 3f;
                Particles.spawn(at.x, at.y, at.z, (float) Math.cos(a) * sp, (random.nextFloat() - 0.3f) * 3f, (float) Math.sin(a) * sp,
                        0.3f + random.nextFloat() * 0.25f, 0.05f, c, 4f, 4f);
            }
        }
        playSound(crit);
    }

    /** The top of the first solid block under the target (up to 6 blocks down), for ground effects. */
    private double groundBelow(Entity e) {
        if (mc.world == null) {
            return e.getY();
        }
        net.minecraft.util.math.BlockPos.Mutable p = net.minecraft.util.math.BlockPos.ofFloored(e.getX(), e.getY() + 0.1, e.getZ()).mutableCopy();
        for (int i = 0; i < 6; i++) {
            var shape = mc.world.getBlockState(p).getCollisionShape(mc.world, p);
            if (!shape.isEmpty()) {
                return p.getY() + shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
            }
            p.move(0, -1, 0);
        }
        return e.getY();
    }

    /** The same conditions under which the game makes a hit critical (all of them known to your client). */
    private boolean isCritical(Entity target) {
        var p = mc.player;
        return target instanceof LivingEntity && p.fallDistance > 0 && !p.isOnGround() && !p.isClimbing() && !p.isTouchingWater()
                && !p.hasStatusEffect(StatusEffects.BLINDNESS) && !p.hasVehicle() && !p.isSprinting()
                && p.getAttackCooldownProgress(0.5f) > 0.9f;
    }

    private void playSound(boolean crit) {
        SoundEvent ev = switch (sound.get()) {
            case NONE -> null;
            case CLICK -> SoundEvents.BLOCK_NOTE_BLOCK_HAT.value();
            case DING -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            case CHIME -> SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value();
            case BELL -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
            case PLING -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
            case BONK -> SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value();
            case CRYSTAL -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case ARROW -> SoundEvents.ENTITY_ARROW_HIT_PLAYER;
        };
        if (ev == null) {
            return;
        }
        float pitch = crit ? 1.35f : 1.0f + random.nextFloat() * 0.1f;
        mc.getSoundManager().play(new PositionedSoundInstance(ev, SoundCategory.PLAYERS, volume.f(), pitch, Random.create(),
                mc.player.getX(), mc.player.getEyeY(), mc.player.getZ()));
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        long now = System.currentTimeMillis();
        VertexConsumer glow = vcp.getBuffer(FxLayers.GLOW);
        Iterator<Hit> it = hits.iterator();
        while (it.hasNext()) {
            Hit h = it.next();
            float age = (now - h.start) / 1000f;
            if (age > (style.is(Style.SPLASH) ? 2.6f : 1.4f)) {
                it.remove();
                continue;
            }
            int c = h.crit ? critColor.color() : color.color();
            // Ring at the feet: follows the target while it fades.
            if (ring.on()) {
                float t = Math.min(1f, age / 1.4f);
                Entity e = h.target;
                double x = e.isRemoved() ? h.at.x : e.getLerpedPos(fx.tickDelta).x;
                double y = e.isRemoved() ? h.at.y - e.getHeight() * 0.6 : e.getLerpedPos(fx.tickDelta).y;
                double z = e.isRemoved() ? h.at.z : e.getLerpedPos(fx.tickDelta).z;
                float rad = Math.max(0.45f, e.getWidth() * 0.9f) * (0.85f + 0.15f * Anim.easeOutCubic(Math.min(1f, age * 4)));
                float a = (1f - t) * (1f - t);
                fx.ring(glow, x, y + 0.03, z, rad, 0.06f, Colors.fade(c, a * 0.95f), 48);
                fx.ring(glow, x, y + 0.03, z, rad * 0.97f, 0.28f, Colors.fade(c, a * 0.2f), 48);
            }
            // Slash: a bright crescent across the target, drawn as a sweep.
            if (style.is(Style.SLASH) && age < 0.35f) {
                float t = age / 0.35f;
                drawSlash(fx, glow, h, c, t);
            }
            if (style.is(Style.STAR) && age < 0.45f) {
                float t = age / 0.45f;
                float size = (0.25f + 0.55f * Anim.easeOutCubic(t)) * (h.crit ? 1.3f : 1f);
                float a = 1f - t;
                Vec3d p = h.at;
                for (int k = 0; k < 4; k++) {
                    double ang = Math.PI / 4 * k + h.seed;
                    Vec3d off = new Vec3d(fx.right.x * Math.cos(ang) + fx.up.x * Math.sin(ang), fx.right.y * Math.cos(ang) + fx.up.y * Math.sin(ang),
                            fx.right.z * Math.cos(ang) + fx.up.z * Math.sin(ang)).multiply(size);
                    fx.ribbon(glow, p.subtract(off), p.add(off), 0.0f, 0.0f, 0, 0);
                    fx.ribbon(glow, p.subtract(off), p, 0.0f, 0.06f, Colors.fade(c, 0f), Colors.fade(c, a));
                    fx.ribbon(glow, p, p.add(off), 0.06f, 0.0f, Colors.fade(c, a), Colors.fade(c, 0f));
                }
                fx.spark(p.x, p.y, p.z, 0.25f * (1 - t) + 0.05f, Colors.fade(0xFFFFFFFF, a));
            }
            if (style.is(Style.SPLASH)) {
                drawSplash(fx, vcp, h, c, age);
            }
            if (style.is(Style.RIPPLE) && age < 1.2f) {
                drawRipple(fx, glow, h, c, age / 1.2f);
            }
            if (h.crit && critStars.on() && age < 1.1f) {
                drawStars(fx, glow, h, critColor.color(), age);
            }
            if (floating.on() && age < 1.1f) {
                float t = age / 1.1f;
                float a = t < 0.15f ? t / 0.15f : 1f - Anim.clamp01((t - 0.55f) / 0.45f);
                double rise = 0.25 + 0.6 * Anim.easeOutCubic(t);
                double side = (h.seed - 0.5) * 0.6;
                String label = h.crit ? "CRIT!" : "HIT";
                WorldText.draw(fx, vcp, label, h.at.x + fx.right.x * side, h.at.y + 0.35 + rise, h.at.z + fx.right.z * side,
                        h.crit ? 0.32f : 0.22f, AquaFont.Weight.BOLD, Colors.fade(h.crit ? critColor.color() : 0xFFFFFFFF, a), c, a * 0.8f);
            }
        }
    }

    private void drawSlash(Fx fx, VertexConsumer glow, Hit h, int c, float t) {
        float len = h.crit ? 1.5f : 1.15f;
        double tilt = (h.seed - 0.5) * 1.2 + 0.6;
        float rx = fx.right.x, ry = fx.right.y, rz = fx.right.z;
        float ux = fx.up.x, uy = fx.up.y, uz = fx.up.z;
        int segs = 14;
        float head = Anim.easeOutCubic(Math.min(1f, t * 1.6f));
        float tail = Anim.easeInOutCubic(Math.max(0f, (t - 0.25f) / 0.75f));
        Vec3d prev = null;
        for (int i = 0; i <= segs; i++) {
            float k = i / (float) segs;
            if (k < tail || k > head) {
                prev = null;
                continue;
            }
            double ang = tilt + (k - 0.5) * 1.6;
            double bend = Math.sin(k * Math.PI) * 0.22;
            double sx = Math.cos(ang) * (k - 0.5) * len * 2, sy = Math.sin(ang) * (k - 0.5) * len * 2;
            double bx = -Math.sin(ang) * bend, by = Math.cos(ang) * bend;
            Vec3d p = h.at.add(rx * (sx + bx) + ux * (sy + by), ry * (sx + bx) + uy * (sy + by), rz * (sx + bx) + uz * (sy + by));
            if (prev != null) {
                float w = (float) Math.sin(k * Math.PI) * 0.09f + 0.01f;
                fx.ribbon(glow, prev, p, w, w, Colors.fade(c, 0.95f), Colors.fade(c, 0.95f));
                fx.ribbon(glow, prev, p, w * 3, w * 3, Colors.fade(c, 0.25f), Colors.fade(c, 0.25f));
                fx.ribbon(glow, prev, p, w * 0.35f, w * 0.35f, 0xFFFFFFFF, 0xFFFFFFFF);
            }
            prev = p;
        }
    }

    /** Glowing ink on the ground where the hit landed: it spreads fast, then soaks away. */
    private void drawSplash(Fx fx, VertexConsumerProvider vcp, Hit h, int c, float age) {
        float grow = Anim.easeOutCubic(Math.min(1f, age / 0.18f));
        float fade = age < 1.4f ? 1f : Math.max(0f, 1f - (age - 1.4f) / 1.2f);
        float size = (h.crit ? 1.6f : 1.25f) * (0.45f + 0.55f * grow);
        int variant = (int) (h.seed * 4) & 3;
        float angle = h.seed * 6.283f;
        dev.aqua.client.render.world.Splats.draw(fx, vcp, variant, h.at.x, h.ground + 0.015, h.at.z, size, angle, Colors.fade(c, 0.85f * fade));
        // A second, smaller splat to one side.
        double ox = Math.cos(angle * 3) * 0.7, oz = Math.sin(angle * 3) * 0.7;
        dev.aqua.client.render.world.Splats.draw(fx, vcp, (variant + 1) & 3, h.at.x + ox, h.ground + 0.017, h.at.z + oz, size * 0.45f,
                angle * 2, Colors.fade(c, 0.7f * fade * grow));
        if (age < 0.25f) {
            float t = age / 0.25f;
            fx.spark(h.at.x, h.at.y, h.at.z, 0.5f * (1f - t) + 0.1f, Colors.fade(0xFFFFFFFF, 1f - t));
        }
    }

    /** Rings that run out over the ground, with cracks of light between them. */
    private void drawRipple(Fx fx, VertexConsumer glow, Hit h, int c, float t) {
        double y = h.ground + 0.03;
        for (int k = 0; k < 3; k++) {
            float tk = (t - k * 0.12f) / (1f - k * 0.12f);
            if (tk <= 0f || tk >= 1f) {
                continue;
            }
            float r = 0.3f + Anim.easeOutCubic(tk) * (h.crit ? 2.6f : 2.0f);
            float a = (1f - tk) * (1f - tk);
            fx.ring(glow, h.at.x, y, h.at.z, r, 0.05f, Colors.fade(0xFFFFFFFF, a * 0.8f), 56);
            fx.ring(glow, h.at.x, y, h.at.z, r, 0.22f, Colors.fade(c, a * 0.45f), 56);
        }
        int cracks = 9;
        float reach = Anim.easeOutCubic(Math.min(1f, t * 1.8f)) * (h.crit ? 2.4f : 1.8f);
        float a = 1f - t;
        java.util.Random r = new java.util.Random((long) (h.seed * 1e6));
        for (int i = 0; i < cracks; i++) {
            double ang = i * Math.PI * 2 / cracks + r.nextDouble() * 0.5;
            Vec3d prev = new Vec3d(h.at.x, y, h.at.z);
            int steps = 5;
            for (int s = 1; s <= steps; s++) {
                double d = reach * s / steps;
                double jag = (r.nextDouble() - 0.5) * 0.5;
                Vec3d p = new Vec3d(h.at.x + Math.cos(ang + jag) * d, y, h.at.z + Math.sin(ang + jag) * d);
                float w = 0.035f * (1f - s / (float) (steps + 1));
                fx.ribbon(glow, prev, p, w, w * 0.8f, Colors.fade(0xFFFFFFFF, a * 0.9f), Colors.fade(c, a * 0.8f));
                fx.ribbon(glow, prev, p, w * 4, w * 3, Colors.fade(c, a * 0.25f), Colors.fade(c, a * 0.15f));
                prev = p;
            }
        }
    }

    /** Small four-point stars thrown out of a critical hit, falling and spinning. */
    private void drawStars(Fx fx, VertexConsumer glow, Hit h, int c, float age) {
        java.util.Random r = new java.util.Random((long) (h.seed * 7e5) + 3);
        float a = age < 0.8f ? 1f : 1f - (age - 0.8f) / 0.3f;
        for (int i = 0; i < 7; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double sp = 1.6 + r.nextDouble() * 1.8;
            double vy = 2.4 + r.nextDouble() * 2.0;
            double x = h.at.x + Math.cos(ang) * sp * age;
            double z = h.at.z + Math.sin(ang) * sp * age;
            double y = Math.max(h.ground + 0.1, h.at.y + vy * age - 6.0 * age * age);
            float size = 0.13f + 0.06f * (float) r.nextDouble();
            double spin = age * (5 + r.nextDouble() * 6);
            Vec3d p = new Vec3d(x, y, z);
            for (int k = 0; k < 2; k++) {
                double sa = spin + k * Math.PI / 2;
                Vec3d off = new Vec3d(fx.right.x * Math.cos(sa) + fx.up.x * Math.sin(sa), fx.right.y * Math.cos(sa) + fx.up.y * Math.sin(sa),
                        fx.right.z * Math.cos(sa) + fx.up.z * Math.sin(sa)).multiply(size);
                fx.ribbon(glow, p.subtract(off), p, 0.0f, 0.045f, Colors.fade(c, 0f), Colors.fade(c, a));
                fx.ribbon(glow, p, p.add(off), 0.045f, 0.0f, Colors.fade(c, a), Colors.fade(c, 0f));
            }
            fx.spark(x, y, z, size * 0.7f, Colors.fade(0xFFFFFFFF, a * 0.8f));
        }
    }

    /** Hits whose effects are still showing (used by the in-game tests). */
    public int active() {
        return hits.size();
    }

    /** Crosshair hit marker (four short diagonal strokes that pop and fade). */
    public void drawMarker(DrawContext ctx) {
        if (!isEnabled() || !marker.on() || markerAt < 0 || mc.options.hudHidden) {
            return;
        }
        float t = (System.currentTimeMillis() - markerAt) / 260f;
        if (t >= 1f) {
            markerAt = -1;
            return;
        }
        float cx = ctx.getScaledWindowWidth() / 2f, cy = ctx.getScaledWindowHeight() / 2f;
        int c = Colors.fade(markerCrit ? critColor.color() : 0xFFFFFFFF, 1f - t * t);
        float gap = 3f + 2f * Anim.easeOutCubic(t);
        float len = markerCrit ? 4.5f : 3.5f;
        for (int k = 0; k < 4; k++) {
            float dx = (k % 2 == 0) ? 1 : -1, dy = (k < 2) ? 1 : -1;
            float x0 = cx + dx * gap * 0.707f, y0 = cy + dy * gap * 0.707f;
            float x1 = cx + dx * (gap + len) * 0.707f, y1 = cy + dy * (gap + len) * 0.707f;
            R2D.line(ctx, x0, y0, x1, y1, markerCrit ? 1.3f : 1f, c);
        }
    }
}
