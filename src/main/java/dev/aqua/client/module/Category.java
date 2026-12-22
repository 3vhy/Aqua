package dev.aqua.client.module;

import dev.aqua.client.render.Icon;

/** The menu's module categories, in the order of the orbit ring and the tab strip. */
public enum Category {
    RENDER("Render", "See the world in a different light", Icon.EYE),
    PLAYER("Player", "Your hands, your moves, your look", Icon.USER),
    UTILITY("Utility", "Small comforts that stay out of the way", Icon.WRENCH),
    HUD("HUD", "Everything worth a glance", Icon.GRID),
    COSMETICS("Cosmetics", "Wear a little light", Icon.SPARKLES),
    PHONE("Phone & VR", "Apps, web, calls and spatial windows", Icon.MONITOR),
    DONUT("Donut SMP", "Auctions, shop, payments and gambling", Icon.STAR),
    TRAPPING("Trapping", "Trap status, targets, minecarts and arrows", Icon.CROSSHAIR),
    STREAM("Streaming", "Giveaways and live chat", Icon.MONITOR);

    public final String title;
    public final String subtitle;
    public final Icon icon;

    Category(String title, String subtitle, Icon icon) {
        this.title = title;
        this.subtitle = subtitle;
        this.icon = icon;
    }
}
