package dev.aqua.client.theme;

import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;

/** Holds the active palette (a preset or a user-defined custom palette). */
public final class ThemeManager {
    /** The theme new installs and resets start with. */
    public static final Theme DEFAULT = Theme.LILAC;

    /** Counts the times the default look changed: a config that still has the old default moves on to the new one, once. */
    private static final int LOOK = 3;

    private String presetName = DEFAULT.name();
    private Theme custom = DEFAULT.withName("Custom");
    private Theme active = DEFAULT;

    private Theme glassBase;
    private Theme glassVariant;

    /**
     * The theme in use. With the Glass style, secondary text is a little brighter, because glass
     * shows a lighter, busier backdrop than solid panels do.
     */
    public Theme active() {
        Theme a = active;
        if (dev.aqua.client.Aqua.ui() == null || !dev.aqua.client.Aqua.ui().glass()) {
            return a;
        }
        if (glassBase != a) {
            glassBase = a;
            glassVariant = a.with("muted", dev.aqua.client.render.Colors.lerp(a.muted(), a.text(), 0.3f));
        }
        return glassVariant;
    }

    /** The theme exactly as chosen (no Glass adjustment), for editors. */
    public Theme chosen() {
        return active;
    }

    public String presetName() {
        return presetName;
    }

    public Theme custom() {
        return custom;
    }

    public void select(String name) {
        if ("Custom".equals(name)) {
            presetName = "Custom";
            active = custom;
        } else {
            for (Theme t : Theme.PRESETS) {
                if (t.name().equals(name)) {
                    presetName = t.name();
                    active = t;
                    break;
                }
            }
        }
        Aqua.config().markDirty();
    }

    public void setCustom(Theme t) {
        custom = t.withName("Custom");
        if ("Custom".equals(presetName)) {
            active = custom;
        }
        Aqua.config().markDirty();
    }

    public void reset() {
        presetName = DEFAULT.name();
        custom = DEFAULT.withName("Custom");
        active = DEFAULT;
    }

    /**
     * Sets only the accent colour, keeping everything else of the current look (the Settings page's
     * accent picker). The result is stored as the Custom palette.
     */
    public void setAccent(int accent) {
        Theme base = active;
        int a = accent | 0xFF000000;
        setCustom(base.with("accent", a).with("accent2", dev.aqua.client.design.Tokens.gradientEnd(a)));
        select("Custom");
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("preset", presetName);
        o.addProperty("look", LOOK);
        JsonObject c = new JsonObject();
        c.addProperty("background", Colors.hex(custom.background(), false));
        c.addProperty("panel", Colors.hex(custom.panel(), false));
        c.addProperty("elevated", Colors.hex(custom.elevated(), false));
        c.addProperty("accent", Colors.hex(custom.accent(), false));
        c.addProperty("accent2", Colors.hex(custom.accent2(), false));
        c.addProperty("text", Colors.hex(custom.text(), false));
        c.addProperty("muted", Colors.hex(custom.muted(), false));
        o.add("custom", c);
        return o;
    }

    public void fromJson(JsonObject o) {
        reset();
        if (o == null) {
            return;
        }
        try {
            if (o.has("custom") && o.get("custom").isJsonObject()) {
                JsonObject c = o.getAsJsonObject("custom");
                Theme d = DEFAULT;
                custom = new Theme("Custom",
                        col(c, "background", d.background()), col(c, "panel", d.panel()), col(c, "elevated", d.elevated()),
                        col(c, "accent", d.accent()), col(c, "accent2", d.accent2()), col(c, "text", d.text()), col(c, "muted", d.muted()));
            }
            if (o.has("preset")) {
                String p = current(o.get("preset").getAsString(), o.has("look") ? o.get("look").getAsInt() : 0);
                presetName = DEFAULT.name();
                active = DEFAULT;
                if ("Custom".equals(p)) {
                    presetName = "Custom";
                    active = custom;
                } else {
                    for (Theme t : Theme.PRESETS) {
                        if (t.name().equals(p)) {
                            presetName = p;
                            active = t;
                        }
                    }
                }
            }
        } catch (Exception e) {
            reset();
        }
    }

    /** Today's name for a preset saved by an earlier version. */
    public static String current(String preset, int look) {
        if (preset.equals("Nebula") || look < LOOK && preset.equals("Crystal")) {
            return Theme.LILAC.name();
        }
        return preset;
    }

    private static int col(JsonObject o, String key, int def) {
        if (!o.has(key)) {
            return def;
        }
        Integer c = Colors.parseHex(o.get(key).getAsString());
        return c == null ? def : (c | 0xFF000000);
    }
}
