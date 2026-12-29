package dev.aqua.client.design.menu;

import dev.aqua.client.cosmetic.Look;
import dev.aqua.client.cosmetic.character.Characters;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.cosmetic.Cape;
import dev.aqua.client.module.cosmetic.CharacterSkin;
import dev.aqua.client.module.cosmetic.Hats;
import dev.aqua.client.module.cosmetic.KillEffects;
import dev.aqua.client.module.cosmetic.Knives;
import dev.aqua.client.module.cosmetic.Wings;
import dev.aqua.client.module.visual.CustomSky;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.world.SkyTextures;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Everything that can be picked by its picture: characters, wings, hats, capes, blades, skies and effects. */
final class Looks {
    private Looks() {}

    record Thumb(String label, String desc, boolean selected, @Nullable Look look, @Nullable Icon icon, float yaw, Runnable select,
                         @Nullable CustomSky.Mode sky, @Nullable SkyTextures.Kind skyKind, int skyTint, @Nullable Knives.Held knife,
                         @Nullable net.minecraft.util.Identifier picture) {
        Thumb(String label, String desc, boolean selected, @Nullable Look look, @Nullable Icon icon, float yaw, Runnable select) {
            this(label, desc, selected, look, icon, yaw, select, null, null, 0xFFFFFFFF, null, null);
        }

        Thumb(String label, String desc, boolean selected, @Nullable Look look, @Nullable Icon icon, float yaw, Runnable select,
              @Nullable CustomSky.Mode sky) {
            this(label, desc, selected, look, icon, yaw, select, sky, null, 0xFFFFFFFF, null, null);
        }

        /** A knife as a real 3D picture. */
        Thumb(String label, String desc, boolean selected, Knives.Held knife, Runnable select) {
            this(label, desc, selected, null, null, 0, select, null, null, 0xFFFFFFFF, knife, null);
        }

        boolean isSky() {
            return sky != null || skyKind != null || picture != null;
        }
    }

    /** The styles of a module that has some, or an empty list. */
    @SuppressWarnings("unchecked")
    static List<Thumb> thumbs(Module module) {
        List<Thumb> out = new ArrayList<>();
        Look base = Look.current();
        switch (module.id()) {
            case "character_skin" -> {
                CharacterSkin cs = (CharacterSkin) module;
                out.add(new Thumb("Your skin", "Your normal Minecraft skin", !cs.isEnabled(), base.withCharacter(null), null, 20,
                        () -> cs.setEnabled(false, false)));
                for (Characters c : Characters.values()) {
                    out.add(new Thumb(c.label, c.description, cs.isEnabled() && cs.character() == c, base.withCharacter(c), null, 20, () -> {
                        cs.select(c);
                        cs.setEnabled(true, false);
                    }));
                }
            }
            case "wings" -> {
                EnumSetting<Wings.Style> st = (EnumSetting<Wings.Style>) find(module, "style");
                for (Wings.Style s : Wings.Style.values()) {
                    out.add(new Thumb(s.displayName(), "", st.get() == s, base.withWings(s), null, 150, () -> {
                        st.set(s);
                        module.setEnabled(true, false);
                    }));
                }
            }
            case "hats" -> {
                EnumSetting<Hats.Style> st = (EnumSetting<Hats.Style>) find(module, "style");
                for (Hats.Style s : Hats.Style.values()) {
                    out.add(new Thumb(s.displayName(), "", st.get() == s, base.withHat(s), null, 20, () -> {
                        st.set(s);
                        module.setEnabled(true, false);
                    }));
                }
            }
            case "cape" -> {
                EnumSetting<Cape.Style> st = (EnumSetting<Cape.Style>) find(module, "style");
                for (Cape.Style s : Cape.Style.values()) {
                    out.add(new Thumb(s.displayName(), "", st.get() == s, base.withCape(s), null, 160, () -> {
                        st.set(s);
                        module.setEnabled(true, false);
                    }));
                }
            }
            case "garage" -> {
                EnumSetting<dev.aqua.client.garage.Ride> st = (EnumSetting<dev.aqua.client.garage.Ride>) find(module, "ride");
                for (dev.aqua.client.garage.Ride r : dev.aqua.client.garage.Ride.values()) {
                    out.add(new Thumb(r.displayName(), r.line(), st.get() == r, null, null, 0, () -> {
                        st.set(r);
                        module.setEnabled(true, false);
                    }, null, null, 0xFFFFFFFF, null, r.picture()));
                }
            }
            case "knives" -> out.addAll(knives((Knives) module, null, false));
            case "custom_sky" -> {
                EnumSetting<CustomSky.Mode> st = (EnumSetting<CustomSky.Mode>) find(module, "sky_mode");
                EnumSetting<CustomSky.Nebula> pal = (EnumSetting<CustomSky.Nebula>) find(module, "nebula");
                CustomSky cs = (CustomSky) module;
                // The living skies first, then the painted ones, then the drawn styles.
                EnumSetting<CustomSky.Living> alive = (EnumSetting<CustomSky.Living>) find(module, "living");
                for (CustomSky.Living v : CustomSky.Living.values()) {
                    out.add(new Thumb(v.displayName(), v.description(), st.get() == CustomSky.Mode.LIVING && alive.get() == v, null, null, 0, () -> {
                        st.set(CustomSky.Mode.LIVING);
                        alive.set(v);
                        module.setEnabled(true, false);
                    }, null, null, 0xFFFFFFFF, null, v.picture()));
                }
                for (CustomSky.Nebula n : CustomSky.Nebula.values()) {
                    boolean on = st.get() == CustomSky.Mode.NEBULA && pal.get() == n;
                    out.add(new Thumb(n.displayName(), n.description(), on, null, null, 0, () -> {
                        st.set(CustomSky.Mode.NEBULA);
                        pal.set(n);
                        module.setEnabled(true, false);
                    }, null, n.kind(), n == CustomSky.Nebula.AETHER ? cs.aetherColour() : 0xFFFFFFFF, null, null));
                }
                for (CustomSky.Mode m : CustomSky.Mode.values()) {
                    if (m == CustomSky.Mode.NEBULA || m == CustomSky.Mode.LIVING) {
                        continue;
                    }
                    String desc = switch (m) {
                        case TOPOGRAPHIC -> "Contour lines drawn across a pale sky.";
                        case GRADIENT -> "A calm fade from the sky to the horizon.";
                        case LIVING -> "";
                        case NEBULA -> "A luminous nebula over a quiet field of stars.";
                        case AURORA -> "Curtains of green light drifting over the night.";
                        case CELLS -> "Molten cells that glow and slowly shift.";
                    };
                    out.add(new Thumb(m.displayName(), desc, st.get() == m, null, null, 0, () -> {
                        st.set(m);
                        module.setEnabled(true, false);
                    }, m));
                }
            }
            case "kill_effects" -> {
                EnumSetting<KillEffects.Effect> st = (EnumSetting<KillEffects.Effect>) find(module, "effect");
                Icon[] icons = {Icon.BOLT, Icon.DROP, Icon.SPARKLE, Icon.DROP, Icon.STAR, Icon.SUN};
                for (KillEffects.Effect e : KillEffects.Effect.values()) {
                    out.add(new Thumb(e.displayName(), "Plays where something you hit is defeated", st.get() == e, null,
                            icons[e.ordinal() % icons.length], 0, () -> {
                        st.set(e);
                        module.setEnabled(true, false);
                    }));
                }
            }
            default -> {
            }
        }
        return out;
    }

    /**
     * The knives, or the finishes of the chosen knife.
     *
     * @param item the item to choose for, or null for the general knife
     */
    @SuppressWarnings("unchecked")
    static List<Thumb> knives(Knives km, @Nullable String item, boolean finishes) {
        List<Thumb> out = new ArrayList<>();
        Knives.Held now = item != null ? km.lookOf(item) : km.general() ? new Knives.Held(km.type(), km.finish()) : null;
        Knives.Held base = now != null ? now : new Knives.Held(km.type(), km.finish());
        EnumSetting<Knives.Finish> fin = (EnumSetting<Knives.Finish>) find(km, "finish");
        if (finishes) {
            for (Knives.Finish f : Knives.Finish.values()) {
                Knives.Held h = new Knives.Held(base.type(), f);
                out.add(new Thumb(f.displayName(), "", now != null && now.finish() == f, h, () -> choose(km, item, h, fin)));
            }
            return out;
        }
        for (Knives.Type k : Knives.Type.values()) {
            Knives.Held h = new Knives.Held(k, base.finish());
            // The wand comes first: it is not one knife among many.
            int place = k == Knives.Type.STAR_WAND ? 0 : out.size();
            if (k == Knives.Type.STAR_WAND && item == null) {
                // Without an item chosen it goes on your pickaxes and leaves the knife on your swords; another click takes it off.
                out.add(place, new Thumb(k.displayName(), "", km.isEnabled() && km.wandOnPickaxes(), h, () -> wand(km)));
                continue;
            }
            out.add(place, new Thumb(k.displayName(), "", now != null && now.type() == k, h, () -> choose(km, item, h, fin)));
        }
        return out;
    }

    private static void wand(Knives km) {
        boolean on = !(km.isEnabled() && km.wandOnPickaxes());
        km.wandOnPickaxes(on);
        if (!on) {
            dev.aqua.client.Aqua.notifications().info("Star Wand", "Taken off your pickaxes");
            return;
        }
        km.setEnabled(true, false);
        dev.aqua.client.Aqua.notifications().success("Star Wand", km.holdingWand() ? "On all your pickaxes" : "Hold any pickaxe to see it. For another item, click that item in CS Knife first");
    }

    private static void choose(Knives km, @Nullable String item, Knives.Held h, EnumSetting<Knives.Finish> fin) {
        if (item == null) {
            km.select(h.type());
            fin.set(h.finish());
        } else {
            km.setLook(item, h.type(), h.finish());
        }
        km.setEnabled(true, false);
    }

    private static Setting<?> find(Module module, String id) {
        for (Setting<?> s : module.settings()) {
            if (s.id().equals(id)) {
                return s;
            }
        }
        throw new IllegalStateException(module.id() + "/" + id);
    }

    // ------------------------------------------------------------------ drawing

    /** One picture card over a label; the chosen one has an accent edge and a tick. Returns true when clicked. */
    static boolean thumb(Gui g, String id, float x, float y, float w, float h, Thumb t, float a) {
        DrawContext ctx = g.ctx;
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float sel = g.spring(id + "#sel", t.selected() ? 1f : 0f, Motion.FADE).target(t.selected()).get01();
        float r = 13;
        Skin.card(ctx, x, y, w, h, r, hov, sel, Tokens.accent(), a);
        float imgH = h - 28;
        float ix = x + 4;
        float iy = y + 4;
        float iw = w - 8;
        float ih = imgH - 4;
        if (t.look() != null) {
            studio(ctx, ix, iy, iw, ih, r - 3, Tokens.accent(), a);
            if (MinecraftClient.getInstance().player != null) {
                float turn = over && !Motion.reduced() ? (System.currentTimeMillis() % 7200L) / 20f : 0f;
                Stage.player(ctx, t.look(), ix, iy, iw, ih, ih * 0.40f, t.yaw() + turn, 0f);
            } else {
                Paint.icon(ctx, Icon.PERSON, x + w / 2f - 14, iy + ih / 2f - 14, 28, Colors.withAlpha(Tokens.textMuted(), a));
            }
        } else if (t.picture() != null) {
            studio(ctx, ix, iy, iw, ih, r - 3, Tokens.accent(), a);
            dev.aqua.client.render.R2D.texture(ctx, t.picture(), ix, iy, iw, ih, Colors.withAlpha(0xFFFFFFFF, a));
        } else if (t.skyKind() != null) {
            // A real painting of the sky, made from the same generator as the sky itself.
            net.minecraft.util.Identifier pic = SkyTextures.thumbnail(t.skyKind());
            if (pic != null) {
                dev.aqua.client.render.R2D.texture(ctx, pic, ix, iy, iw, ih, Colors.withAlpha(t.skyTint(), a));
            } else {
                Paint.fill(ctx, ix, iy, iw, ih, r - 3, Colors.withAlpha(0xFF1A1D26, a));
            }
        } else if (t.sky() != null) {
            g.pushClip(ix, iy, iw, ih);
            skyArt(ctx, t.sky(), ix, iy, iw, ih, r - 3, a);
            g.popClip();
        } else if (t.knife() != null) {
            studio(ctx, ix, iy, iw, ih, r - 3, Tokens.accent(), a);
            if (a > 0.6f) {
                float turn = over && !Motion.reduced() ? (System.currentTimeMillis() % 3600L) / 10f : 0f;
                dev.aqua.client.cosmetic.knife.KnifeSkins.picture(ctx, t.knife().type(), t.knife().finish().name(), ix + iw / 2f, iy + ih / 2f, iw - 10, ih - 8, turn);
            }
        } else if (t.icon() != null) {
            studio(ctx, ix, iy, iw, ih, r - 3, Tokens.accent(), a);
            float is = Math.min(28, ih - 14);
            Paint.icon(ctx, t.icon(), x + w / 2f - is / 2f, iy + ih / 2f - is / 2f, is,
                    Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), 0xFFFFFFFF, Math.max(sel, hov * 0.5f)), a));
        }
        Type.BODY_MEDIUM.drawCentered(ctx, Type.BODY_MEDIUM.fit(t.label(), w - 12), x + w / 2f, y + h - 13,
                Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), Math.max(sel, hov)), a));
        if (sel > 0.01f) {
            Paint.border(ctx, x, y, w, h, r, 2f, Colors.withAlpha(Tokens.accent(), sel * a));
            Paint.circle(ctx, x + w - 15, y + 15, 8.5f, Colors.withAlpha(Tokens.accent(), sel * a));
            Paint.icon(ctx, Icon.CHECK, x + w - 20, y + 10, 10, Colors.withAlpha(Tokens.onAccent(), sel * a));
        }
        if (over && !t.desc().isEmpty()) {
            g.tooltip(t.desc());
        }
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.1f);
            return true;
        }
        return false;
    }

    /** A quiet studio: a soft backdrop lit from behind, and a floor that catches the light. */
    static void studio(DrawContext ctx, float x, float y, float w, float h, float r, int tone, float a) {
        Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(0xFF16181D, tone, 0.10f), 0.62f * a),
                Colors.withAlpha(Colors.lerp(0xFF24272F, tone, 0.30f), 0.62f * a));
        dev.aqua.client.render.R2D.pushClip(ctx, x + 1, y + 1, w - 2, h - 2);
        Paint.radial(ctx, x + w / 2f, y + h * 0.42f, Math.min(w, h) * 0.62f, Colors.withAlpha(Colors.lerp(tone, 0xFFFFFFFF, 0.45f), 0.30f * a));
        dev.aqua.client.render.R2D.popClip(ctx);
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, 0.16f * a), Colors.withAlpha(0xFFFFFFFF, 0.05f * a));
    }

    /** The round plate a figure stands on, centred at (cx, cy). */
    static void plate(DrawContext ctx, float cx, float cy, float rx, int tone, float a) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, cy);
        ctx.getMatrices().scale(1f, 0.26f);
        Paint.radial(ctx, 0, 0, rx * 1.35f, Colors.withAlpha(0xFF000000, 0.40f * a));
        Paint.circle(ctx, 0, 0, rx, Colors.withAlpha(Colors.lerp(0xFFFFFFFF, tone, 0.35f), 0.15f * a));
        Paint.circle(ctx, 0, -rx * 0.05f, rx * 0.86f, Colors.withAlpha(Colors.lerp(0xFFFFFFFF, tone, 0.35f), 0.12f * a));
        ctx.getMatrices().popMatrix();
    }

    /** A tiny painting of a sky style for its thumbnail. */
    private static void skyArt(DrawContext ctx, CustomSky.Mode mode, float x, float y, float w, float h, float r, float a) {
        float t = (System.currentTimeMillis() % 600_000L) / 1000f;
        switch (mode) {
            case TOPOGRAPHIC -> {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFFBDEFF4, a), Colors.withAlpha(0xFF6FD3E2, a));
                for (int i = 0; i < 5; i++) {
                    float ly = y + h * (0.22f + i * 0.17f);
                    int steps = 28;
                    for (int k = 0; k < steps; k++) {
                        float sx = x + k * w / steps;
                        float wave = (float) Math.sin(k * 0.28f + i * 1.3f + t * 0.4f) * 3f;
                        Paint.fill(ctx, sx, ly + wave, w / steps + 0.6f, 1.1f, 0.5f, Colors.withAlpha(0xFF101A20, 0.4f * a));
                    }
                }
            }
            case GRADIENT -> Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF6FA8F2, a), Colors.withAlpha(0xFFF6C5A8, a));
            case NEBULA -> {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF07040F, a), Colors.withAlpha(0xFF1E0D3C, a));
                Paint.radial(ctx, x + w * 0.35f, y + h * 0.55f, h * 1.3f, Colors.withAlpha(0xFF8A2BE2, 0.55f * a));
                Paint.radial(ctx, x + w * 0.7f, y + h * 0.35f, h * 0.9f, Colors.withAlpha(0xFFE040A0, 0.35f * a));
                Paint.stars(ctx, x, y, w, h, t, a);
            }
            case AURORA -> {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF040A16, a), Colors.withAlpha(0xFF0A1C2C, a));
                for (int k = 0; k < 6; k++) {
                    float cx = x + w * (0.1f + k * 0.16f);
                    float cy = y + h * (0.45f + 0.12f * (float) Math.sin(k * 1.1f + t * 0.6f));
                    Paint.radial(ctx, cx, cy, h * 0.75f, Colors.withAlpha(k % 2 == 0 ? 0xFF2BE3A0 : 0xFF3FB6E8, 0.42f * a));
                }
                Paint.stars(ctx, x, y, w, h * 0.5f, t, 0.7f * a);
            }
            case CELLS -> {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF140404, a), Colors.withAlpha(0xFF3A0E04, a));
                for (int k = 0; k < 5; k++) {
                    float cx = x + w * (0.12f + k * 0.2f);
                    float cy = y + h * (0.7f + 0.15f * (float) Math.sin(k * 2.3f + t * 0.5f));
                    Paint.radial(ctx, cx, cy, h * 0.6f, Colors.withAlpha(0xFFFF4A12, 0.55f * a));
                }
            }
        }
    }
}
