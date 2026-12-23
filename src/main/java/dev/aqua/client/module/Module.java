package dev.aqua.client.module;

import dev.aqua.client.Aqua;
import dev.aqua.client.setting.Setting;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Base class for every Aqua feature that can be toggled. */
public abstract class Module {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    private final String id;
    private final String name;
    private final String description;
    private final Category category;
    private final String[] keywords;
    private final boolean enabledByDefault;
    private boolean enabled;
    private final Keybind bind = new Keybind();
    private final Keybind defaultBind = new Keybind();
    private final List<Setting<?>> settings = new ArrayList<>();
    private boolean showInModuleList = true;

    protected Module(String id, String name, String description, Category category, boolean enabledByDefault, String... keywords) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.enabledByDefault = enabledByDefault;
        this.enabled = false;
        this.keywords = keywords;
    }

    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        setting.setDirtyHook(() -> Aqua.config().markDirty());
        return setting;
    }

    protected void defaultKey(int glfwKey) {
        defaultBind.set(net.minecraft.client.util.InputUtil.Type.KEYSYM, glfwKey);
        bind.set(defaultBind);
    }

    protected void hideFromModuleList() {
        this.showInModuleList = false;
    }

    private boolean toggleMessage = true;
    private boolean defaultShowInModuleList = true;
    private boolean defaultsCaptured;

    /** "Show in HUD": whether the module appears in the Module List widget. */
    public void setShowInModuleList(boolean on) {
        captureDefaults();
        showInModuleList = on;
        Aqua.config().markDirty();
    }

    /** "Toggle Message": whether switching the module shows a notification. */
    public boolean toggleMessage() {
        return toggleMessage;
    }

    public void setToggleMessage(boolean on) {
        toggleMessage = on;
        Aqua.config().markDirty();
    }

    public boolean defaultShowInModuleList() {
        captureDefaults();
        return defaultShowInModuleList;
    }

    private void captureDefaults() {
        if (!defaultsCaptured) {
            defaultsCaptured = true;
            defaultShowInModuleList = showInModuleList;
        }
    }

    /** This module's settings and key as text, for Copy Config. */
    public String exportConfig() {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("module", id);
        o.add("bind", bind.toJson());
        com.google.gson.JsonObject so = new com.google.gson.JsonObject();
        for (Setting<?> s : settings) {
            if (s.persistent() && !s.isPersonal()) {
                so.add(s.id(), s.toJson());
            }
        }
        o.add("settings", so);
        return o.toString();
    }

    /** Applies text from {@link #exportConfig()}; returns false if it is not a config of this module. */
    public boolean importConfig(String text) {
        try {
            com.google.gson.JsonElement e = com.google.gson.JsonParser.parseString(text.trim());
            if (!e.isJsonObject()) {
                return false;
            }
            com.google.gson.JsonObject o = e.getAsJsonObject();
            if (!o.has("module") || !id.equals(o.get("module").getAsString())) {
                return false;
            }
            if (o.has("settings") && o.get("settings").isJsonObject()) {
                com.google.gson.JsonObject so = o.getAsJsonObject("settings");
                for (Setting<?> s : settings) {
                    if (s.persistent() && !s.isPersonal() && so.has(s.id())) {
                        s.fromJson(so.get(s.id()));
                    }
                }
            }
            if (o.has("bind")) {
                bind.fromJson(o.get("bind"));
            }
            Aqua.config().markDirty();
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public boolean showInModuleList() {
        return showInModuleList;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String description() {
        String other = handledBy();
        return other == null ? description : description + " Not available while " + other + " is installed: it already does this.";
    }

    /**
     * The name of another installed mod that does this module's job on the same game code, or null.
     * Aqua then leaves that code to the other mod (see {@code AquaMixinPlugin}) and this module stays off.
     */
    @org.jetbrains.annotations.Nullable
    public String handledBy() {
        return dev.aqua.client.compat.AquaMixinPlugin.handledBy(id);
    }

    public Category category() {
        return category;
    }

    public Keybind bind() {
        return bind;
    }

    public Keybind defaultBind() {
        return defaultBind;
    }

    /**
     * The settings-sheet group a setting is listed under, or null for the module's own "Settings"
     * group (HUD elements list their shared look settings under "Look").
     */
    @org.jetbrains.annotations.Nullable
    public String settingGroup(Setting<?> s) {
        return null;
    }

    public List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean enabledByDefault() {
        return enabledByDefault;
    }

    /** True for modules that are on only while something they opened is showing; that state is not restored from a profile. */
    public boolean momentary() {
        return false;
    }

    public void toggle() {
        setEnabled(!enabled, true);
    }

    public void setEnabled(boolean on, boolean notify) {
        if (on == enabled) {
            return;
        }
        if (on && handledBy() != null) {
            if (notify && Aqua.notifications() != null) {
                Aqua.notifications().info(name, handledBy() + " is installed and already does this");
            }
            return;
        }
        enabled = on;
        try {
            if (on) {
                onEnable();
            } else {
                onDisable();
            }
        } catch (Throwable t) {
            dev.aqua.client.util.Problems.report("Module " + id + " failed to " + (on ? "enable" : "disable"), t);
        }
        Aqua.config().markDirty();
        if (notify) {
            Aqua.notifications().moduleToggled(this);
        }
    }

    /** Restores this module's settings, key and enabled state to defaults. */
    public void resetToDefaults() {
        for (Setting<?> s : settings) {
            s.reset();
        }
        bind.set(defaultBind);
        setEnabled(enabledByDefault, false);
        showInModuleList = defaultShowInModuleList();
        toggleMessage = true;
    }

    public boolean matches(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String q = query.toLowerCase(Locale.ROOT).trim();
        if (name.toLowerCase(Locale.ROOT).contains(q) || description.toLowerCase(Locale.ROOT).contains(q)
                || category.title.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        for (String k : keywords) {
            if (k.toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        for (Setting<?> s : settings) {
            if (s.name().toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }

    protected void onEnable() {}

    protected void onDisable() {}

    /**
     * Called once when the game has finished starting, if enabled. Saved modules are switched on before
     * Minecraft has its options, session or skin services, so anything that needs those is done here.
     */
    public void onClientStarted() {}

    /** Called when the world goes away or is replaced (leaving, another server, another dimension), enabled or not. */
    public void onWorldChange() {}

    /** Resource packs were loaded again: forget anything worked out from their pictures. */
    public void onResourceReload() {}

    /** Called every client tick while enabled. */
    public void onTick() {}

    /** Called when one of this module's key settings is pressed in game (module enabled, no screen open). */
    public void onKeySetting(dev.aqua.client.setting.KeySetting key) {}
}
