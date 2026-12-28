package dev.aqua.client.design.menu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.world.SkyTextures;
import dev.aqua.client.theme.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a saved config looks like, read from its own file away from the client thread: its theme, how
 * many modules are on and which, its sky, and where its HUD elements sit. Drawn as a tiny screen.
 */
record ConfigCard(Theme theme, int on, List<Module> modules, @Nullable java.util.function.Supplier<Identifier> sky, List<float[]> hud, long saved) {
    private static final Map<String, ConfigCard> READY = new ConcurrentHashMap<>();
    private static final Map<String, Long> STAMPS = new ConcurrentHashMap<>();

    /** The picture for a config if it is read already; starts reading it when it is new or has changed. */
    @Nullable
    static ConfigCard of(String name) {
        return READY.get(name);
    }

    /** Looks at the files again (called now and then while the page shows). */
    static void refresh(List<String> names) {
        List<String> list = List.copyOf(names);
        List<Module> all = List.copyOf(Aqua.modules().all());
        List<Path> files = new ArrayList<>();
        for (String n : list) {
            files.add(Aqua.config().profileFile(n));
        }
        Util.getIoWorkerExecutor().execute(() -> {
            for (int i = 0; i < list.size(); i++) {
                try {
                    if (!Files.exists(files.get(i))) {
                        continue;
                    }
                    long at = Files.getLastModifiedTime(files.get(i)).toMillis();
                    if (!Long.valueOf(at).equals(STAMPS.get(list.get(i)))) {
                        READY.put(list.get(i), read(JsonParser.parseString(Files.readString(files.get(i))).getAsJsonObject(), all, at));
                        STAMPS.put(list.get(i), at);
                    }
                } catch (Exception e) {
                    // A file that cannot be read simply keeps its plain tile.
                    STAMPS.remove(list.get(i));
                }
            }
        });
    }

    private static ConfigCard read(JsonObject o, List<Module> all, long at) {
        JsonObject mods = o.has("modules") && o.get("modules").isJsonObject() ? o.getAsJsonObject("modules") : new JsonObject();
        List<Module> on = new ArrayList<>();
        for (Module m : all) {
            if (mods.has(m.id()) && mods.getAsJsonObject(m.id()).has("enabled") && mods.getAsJsonObject(m.id()).get("enabled").getAsBoolean()) {
                on.add(m);
            }
        }
        List<Module> show = new ArrayList<>(on);
        show.sort(Lens::compare);
        java.util.function.Supplier<Identifier> sky = null;
        JsonObject cs = mods.has("custom_sky") ? mods.getAsJsonObject("custom_sky") : null;
        if (cs != null && cs.has("enabled") && cs.get("enabled").getAsBoolean() && cs.has("settings")) {
            JsonObject st = cs.getAsJsonObject("settings");
            String mode = st.has("sky_mode") ? "sky_mode" : "mode";
            if (st.has("sky_mode") && st.get("sky_mode").getAsString().equals("LIVING") && st.has("living")) {
                for (dev.aqua.client.module.visual.CustomSky.Living v : dev.aqua.client.module.visual.CustomSky.Living.values()) {
                    if (v.name().equals(st.get("living").getAsString())) {
                        sky = v::picture;
                    }
                }
            } else if (st.has(mode) && st.get(mode).getAsString().equals("NEBULA") && st.has("nebula")) {
                for (dev.aqua.client.module.visual.CustomSky.Nebula n : dev.aqua.client.module.visual.CustomSky.Nebula.values()) {
                    if (n.name().equals(st.get("nebula").getAsString())) {
                        sky = () -> SkyTextures.thumbnail(n.kind());
                    }
                }
            }
        }
        List<float[]> hud = new ArrayList<>();
        if (o.has("hud") && o.getAsJsonObject("hud").has("layout")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("hud").getAsJsonObject("layout").entrySet()) {
                boolean shown = on.stream().anyMatch(m -> m.id().equals(e.getKey()));
                if (shown && hud.size() < 14) {
                    JsonObject w = e.getValue().getAsJsonObject();
                    String anchor = w.get("anchor").getAsString();
                    float ax = anchor.contains("LEFT") ? 0 : anchor.contains("RIGHT") ? 1 : 0.5f;
                    float ay = anchor.contains("TOP") ? 0 : anchor.contains("BOTTOM") ? 1 : 0.5f;
                    hud.add(new float[]{ax + w.get("x").getAsFloat() / 960f, ay + w.get("y").getAsFloat() / 540f, ax, ay});
                }
            }
        }
        return new ConfigCard(theme(o), on.size(), List.copyOf(show), sky, hud, at);
    }

    private static Theme theme(JsonObject o) {
        Theme d = Theme.LILAC;
        if (!o.has("theme") || !o.get("theme").isJsonObject()) {
            return d;
        }
        JsonObject t = o.getAsJsonObject("theme");
        String preset = t.has("preset") ? dev.aqua.client.theme.ThemeManager.current(t.get("preset").getAsString(), t.has("look") ? t.get("look").getAsInt() : 0) : d.name();
        for (Theme p : Theme.PRESETS) {
            if (p.name().equals(preset)) {
                return p;
            }
        }
        if (t.has("custom")) {
            JsonObject c = t.getAsJsonObject("custom");
            for (String f : new String[]{"background", "panel", "elevated", "accent", "accent2", "text", "muted"}) {
                Integer col = c.has(f) ? Colors.parseHex(c.get(f).getAsString()) : null;
                if (col != null) {
                    d = d.with(f, col | 0xFF000000);
                }
            }
        }
        return d;
    }

    /** The tiny screen: the config's sky, a line of ground, and its HUD where it really is. */
    static void draw(DrawContext ctx, @Nullable ConfigCard c, float x, float y, float w, float h, float r, float a) {
        Theme t = c != null ? c.theme : Theme.LILAC;
        Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(t.background(), t.accent(), 0.66f), a), Colors.withAlpha(Colors.lerp(t.background(), t.accent2(), 0.42f), a));
        Identifier pic = c != null && c.sky != null ? c.sky.get() : null;
        if (pic != null) {
            R2D.texture(ctx, pic, x + 1, y + 1, w - 2, h - 2, Colors.withAlpha(0xFFFFFFFF, a));
        } else {
            R2D.pushClip(ctx, x, y, w, h);
            Paint.radial(ctx, x + w * 0.78f, y + h * 0.24f, h * 0.55f, Colors.withAlpha(Colors.lerp(t.accent2(), 0xFFFFFFFF, 0.4f), 0.6f * a));
            Paint.radial(ctx, x + w * 0.2f, y + h * 1.05f, h * 0.7f, Colors.withAlpha(t.background(), 0.6f * a));
            Paint.radial(ctx, x + w * 0.62f, y + h * 1.12f, h * 0.75f, Colors.withAlpha(t.background(), 0.7f * a));
            R2D.popClip(ctx);
        }
        if (c != null) {
            float pad = 7;
            for (float[] p : c.hud) {
                float bw = Math.max(14, w * 0.13f);
                float bh = Math.max(5, h * 0.07f);
                float bx = x + pad + Math.max(0, Math.min(1, p[0])) * (w - pad * 2 - bw);
                float by = y + pad + Math.max(0, Math.min(1, p[1])) * (h - pad * 2 - bh);
                Paint.fill(ctx, bx, by, bw, bh, 2.2f, Colors.withAlpha(t.panel(), 0.78f * a));
                Paint.fill(ctx, bx + 2, by + bh / 2f - 1, bw * 0.45f, 2, 1, Colors.withAlpha(t.accent(), a));
            }
        }
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, 0.24f * a), Colors.withAlpha(0xFFFFFFFF, 0.07f * a));
    }
}
