package dev.aqua.client.module;

import dev.aqua.client.render.Icon;

/** The menu's module categories, in the order of the ring. */
public enum Category {
    RENDER("Render", "The world, in your own light", Icon.EYE),
    PLAYER("Player", "Your hands, your moves, your look", Icon.USER),
    UTILITY("Utility", "Small comforts that stay out of the way", Icon.WRENCH),
    HUD("HUD", "All you need, at a glance", Icon.GRID),
    COSMETICS("Cosmetics", "What you wear, and how it moves", Icon.SPARKLES),
    PHONE("Phone & VR", "Apps, web, calls and spatial windows", Icon.PHONE),
    DONUT("Donut SMP", "Auctions, shop, payments and gambling", Icon.DONUT),
    TRAPPING("Trapping", "Trap status, targets, minecarts and arrows", Icon.CROSSHAIR),
    STREAM("Streaming", "Giveaways and live chat", Icon.BROADCAST),
    CHRISTMAS("Christmas", "Falling snow, songs and a hat for the season", Icon.TREE);

    public final String title;
    public final String subtitle;
    public final Icon icon;

    Category(String title, String subtitle, Icon icon) {
        this.title = title;
        this.subtitle = subtitle;
        this.icon = icon;
    }
}
