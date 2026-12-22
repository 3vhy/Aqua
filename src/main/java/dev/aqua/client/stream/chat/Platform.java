package dev.aqua.client.stream.chat;

/** Where a chat message (or a giveaway entry) came from. */
public enum Platform {
    TWITCH("Twitch", 0xFF9B72FF),
    YOUTUBE("YouTube", 0xFFFF5252),
    TIKTOK("TikTok", 0xFF35DDD6),
    MINECRAFT("Minecraft", 0xFF62D465),
    MANUAL("Added by you", 0xFF93A4BC);

    public final String label;
    /** The colour of the platform's dot. */
    public final int color;

    Platform(String label, int color) {
        this.label = label;
        this.color = color;
    }
}
