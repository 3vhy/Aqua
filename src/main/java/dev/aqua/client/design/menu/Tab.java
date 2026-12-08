package dev.aqua.client.design.menu;

import dev.aqua.client.module.Category;
import dev.aqua.client.render.Icon;
import org.jetbrains.annotations.Nullable;

/** The menu's places, in the order of the orbit ring and the tab strip. */
public enum Tab {
    PROFILE("Profile", "Your face, your friends", Icon.SMILE, null),
    RENDER(Category.RENDER),
    PLAYER(Category.PLAYER),
    UTILITY(Category.UTILITY),
    HUD(Category.HUD),
    COSMETICS(Category.COSMETICS),
    SETTINGS("Settings", "How Aqua looks and listens", Icon.GEAR, null),
    CONFIGS("Configs", "Every look you love, saved", Icon.LAYERS, null);

    public final String label;
    public final String tagline;
    public final Icon icon;
    @Nullable public final Category category;

    Tab(String label, String tagline, Icon icon, @Nullable Category category) {
        this.label = label;
        this.tagline = tagline;
        this.icon = icon;
        this.category = category;
    }

    Tab(Category c) {
        this(c.title, c.subtitle, c.icon, c);
    }

    @Nullable
    public static Tab of(Category c) {
        for (Tab t : values()) {
            if (t.category == c) {
                return t;
            }
        }
        return null;
    }
}
