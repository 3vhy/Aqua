package dev.aqua.client.donut.money.fx;

import dev.aqua.client.render.Icon;

/** The six sizes of payment, each with its own effect. */
public enum Tier {
    COIN("Coin", 1, 0xFFE99A58, 0xFFFFD9A8, 2.8f, 0.12f, "A warm rim of light and a flipped copper coin"),
    SILVER("Silver", 100_000, 0xFFC4D2E4, 0xFFFFFFFF, 3.6f, 0.14f, "Ribbons of steel and a fountain of silver coins"),
    GOLD("Gold", 1_000_000, 0xFFFFC23C, 0xFFFFF0B8, 5.2f, 0.42f, "Liquid gold runs down the screen while coins and bars rain"),
    DIAMOND("Diamond", 10_000_000, 0xFF62DCFF, 0xFFF0FEFF, 6.0f, 0.24f, "Ice grows from the edges, cut gems fall, pillars of light rise"),
    NEBULA("Nebula", 100_000_000, 0xFFB06CFF, 0xFFFFC4F2, 7.5f, 0.40f, "A galaxy turns above you with planets in orbit"),
    MYTHIC("Mythic", 1_000_000_000, 0xFFFF7A3C, 0xFFFFF3C4, 9.5f, 0.42f, "Aurora fire, a ring of pillars, shockwaves and one enormous coin");

    public final String title;
    public final long threshold;
    public final int color;
    public final int light;
    /** Seconds from start to finish. */
    public final float seconds;
    /** How far the frame of light can reach into the screen, in screen heights. */
    public final float depth;
    public final String about;

    Tier(String title, long threshold, int color, int light, float seconds, float depth, String about) {
        this.title = title;
        this.threshold = threshold;
        this.color = color;
        this.light = light;
        this.seconds = seconds;
        this.depth = depth;
        this.about = about;
    }

    public Icon icon() {
        return this.ordinal() < 3 ? Icon.DISC : this == DIAMOND ? Icon.SPARKLE : this == NEBULA ? Icon.ORBIT : Icon.SPARKLES;
    }
}
