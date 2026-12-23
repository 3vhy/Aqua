package dev.aqua.client.design.menu;

import dev.aqua.client.module.Category;
import dev.aqua.client.render.Icon;
import org.jetbrains.annotations.Nullable;

/** The menu's places, in the order of the sidebar: you, the module categories, then the apps. */
public enum Tab {
    PROFILE("Profile", "You, and how you play", Icon.USER, null, 0xFF7FB2FF, 0xFF3D6FE0),
    RENDER(Category.RENDER, 0xFF8E8CFF, 0xFF5A55E0),
    PLAYER(Category.PLAYER, 0xFF5FD98A, 0xFF23A65A),
    UTILITY(Category.UTILITY, 0xFFFFB454, 0xFFF08A1C),
    HUD(Category.HUD, 0xFF5CC4FF, 0xFF1F8FE8),
    COSMETICS(Category.COSMETICS, 0xFFFF86C0, 0xFFEC4892),
    PHONE(Category.PHONE, 0xFF5BE0D0, 0xFF17A398),
    DONUT(Category.DONUT, 0xFFFFA9A0, 0xFFE8625C),
    TRAPPING(Category.TRAPPING, 0xFFFF7B6B, 0xFFD93A32),
    STREAM(Category.STREAM, 0xFFC28BFF, 0xFF8A45E6),
    WARDROBE("Wardrobe", "Try on every look, all around", Icon.HANGER, null, 0xFFFF9ED8, 0xFFC94FE0),
    MUSIC("Music", "What is playing, and your library", Icon.NOTE, null, 0xFFFF7A8E, 0xFFF0324F),
    FRIENDS("Friends", "People on Aqua, and your green names", Icon.HEART, null, 0xFF7BE495, 0xFF2BB673),
    THEMES("Themes", "Colour, glass and light", Icon.PALETTE, null, 0xFF6FD3FF, 0xFF7A5CFF),
    CONFIGS("Configs", "Whole set-ups, saved side by side", Icon.LAYERS, null, 0xFFF2C063, 0xFFC9862B),
    KEYS("Keyboard", "Every key, and what shares it", Icon.KEYBOARD, null, 0xFFA7ADBA, 0xFF666C7A),
    SETTINGS("Settings", "How Aqua looks and behaves", Icon.GEAR, null, 0xFF9DA3AF, 0xFF5C626F);

    public final String label;
    public final String tagline;
    public final Icon icon;
    @Nullable public final Category category;
    /** Gradient of the place's icon tile. */
    public final int top;
    public final int bottom;

    Tab(String label, String tagline, Icon icon, @Nullable Category category, int top, int bottom) {
        this.label = label;
        this.tagline = tagline;
        this.icon = icon;
        this.category = category;
        this.top = top;
        this.bottom = bottom;
    }

    Tab(Category c, int top, int bottom) {
        this(c.title, c.subtitle, c.icon, c, top, bottom);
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

    /** The place for one id of the saved window layout, or null. */
    @Nullable
    static Tab byName(String name) {
        for (Tab t : values()) {
            if (t.name().equalsIgnoreCase(name)) {
                return t;
            }
        }
        return null;
    }
}
