package dev.aqua.client.social.video;

/** One picture of a video, as opaque 0xRRGGBB pixels, first row on top. */
public record Frame(int width, int height, int[] rgb) {}
