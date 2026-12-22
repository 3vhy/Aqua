package dev.aqua.client.cosmetic.wear;

/**
 * How a pair of wings is held at one moment.
 *
 * @param fold    0 = spread wide, 1 = folded against the back
 * @param open    degrees the wings point backwards, away from the plane of the back (0 = flat like a glider's)
 * @param raise   degrees the wings are lifted (+) or lowered (-) in the plane of the back
 * @param flex    how far the tips trail behind the shoulders, in either direction (-1..1): the bend of a beating wing
 * @param time    seconds, for small movements
 * @param power   0..1, how hard the wings are working (sprinting, flying): light and fire react to it
 */
public record WingPose(float fold, float open, float raise, float flex, float time, float power) {
    /** At rest, for still pictures. */
    public static final WingPose REST = new WingPose(0.62f, 24, 0, 0, 1.3f, 0);
    public static final WingPose SPREAD = new WingPose(0f, 12, 6, 0.1f, 1.3f, 0.4f);
}
