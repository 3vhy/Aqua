package dev.aqua.client.design.menu;

import dev.aqua.client.module.Category;
import dev.aqua.client.render.Icon;
import org.jetbrains.annotations.Nullable;

/**
 * The menu's places. Most are a planet of the orbit; the others live beside a planet they belong to
 * (Friends beside Profile, the Closet beside Cosmetics) and are reached from its page.
 */
public enum Tab {
    PROFILE("Profile", "You, and how you play", Icon.USER, null),
    RENDER(Category.RENDER),
    PLAYER(Category.PLAYER),
    UTILITY(Category.UTILITY),
    HUD(Category.HUD),
    COSMETICS(Category.COSMETICS),
    PHONE(Category.PHONE),
    DONUT(Category.DONUT),
    TRAPPING(Category.TRAPPING),
    STREAM(Category.STREAM),
    CHRISTMAS(Category.CHRISTMAS),
    WARDROBE("Closet", "Try on every look, all around", Icon.HANGER, null),
    MUSIC("Music", "What is playing, and your library", Icon.NOTE, null),
    FRIENDS("Friends", "People on Aqua, and your green names", Icon.HEART, null),
    THEMES("Themes", "Colour, glass and light", Icon.PALETTE, null),
    CONFIGS("Configs", "Whole set-ups, saved side by side", Icon.LAYERS, null),
    KEYS("Keyboard", "Every key, and what shares it", Icon.KEYBOARD, null),
    SETTINGS("Client", "Make Aqua your own", Icon.GEAR, null);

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

    /** The planet this place belongs to: itself, unless it is a page beside another. */
    public Tab home() {
        return switch (this) {
            case FRIENDS -> PROFILE;
            case STREAM, MUSIC -> UTILITY;
            case WARDROBE -> COSMETICS;
            case TRAPPING -> DONUT;
            case THEMES, KEYS -> SETTINGS;
            default -> this;
        };
    }

    private static final Tab[] PLANETS = {PROFILE, RENDER, PLAYER, UTILITY, HUD, COSMETICS, PHONE, DONUT, SETTINGS, CONFIGS};
    private static final Tab[] WINTER_PLANETS = {PROFILE, CHRISTMAS, RENDER, PLAYER, UTILITY, HUD, COSMETICS, PHONE, DONUT, SETTINGS, CONFIGS};

    /** The planets, in the order they stand on the ring; Christmas joins them from 1 December to 7 January. */
    static Tab[] planets() {
        return dev.aqua.client.season.Seasons.christmasTime() ? WINTER_PLANETS : PLANETS;
    }

    /** This planet's own page and the ones beside it, or just itself. */
    Tab[] pages() {
        return java.util.Arrays.stream(values()).filter(t -> t.home() == home()).sorted(java.util.Comparator.comparing(t -> t != home())).toArray(Tab[]::new);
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
