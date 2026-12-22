package dev.aqua.client.web;

/**
 * The video or sound a page is playing.
 *
 * @param x,y,width,height where the video is on the page in CSS pixels (all 0 if not known or not a video)
 * @param position,duration seconds; the duration is 0 for live streams
 */
public record WebMedia(boolean playing, boolean video, float x, float y, float width, float height, double position, double duration) {
    /** True if the picture's place on the page is known, so it can be shown on its own. */
    public boolean hasPicture() {
        return video && width >= 40 && height >= 30;
    }
}
