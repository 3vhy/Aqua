package dev.aqua.client.phone;

import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

/**
 * An app on the Aqua phone. Built-in apps, downloaded apps and other Fabric mods all use this class.
 *
 * <p>A mod adds apps by listing a class that implements {@link PhoneAddon} under the
 * {@code "aqua:phone"} entrypoint in its {@code fabric.mod.json}.
 *
 * <p>Coordinates are phone points: (0, 0) is the top left of the app's area. The size given to
 * {@link #render} can change at any time (the Duo opens and folds, the phone turns), so lay out from
 * it every frame. Everything runs on the client thread; never block it.
 */
public abstract class PhoneApp {
    private final String id;
    private final String name;
    private final Icon icon;
    private final int colorTop;
    private final int colorBottom;

    /** @param colorTop,colorBottom gradient of the app's icon tile */
    protected PhoneApp(String id, String name, Icon icon, int colorTop, int colorBottom) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.colorTop = colorTop;
        this.colorBottom = colorBottom;
    }

    public final String id() {
        return id;
    }

    public final String name() {
        return name;
    }

    /** Draws the icon tile. Override for custom artwork; keep the rounded square of radius {@code size * 0.23}. */
    public void drawIcon(DrawContext ctx, float x, float y, float size, float alpha) {
        dev.aqua.client.render.R2D.roundGradientV(ctx, x, y, size, size, size * 0.23f, dev.aqua.client.render.Colors.fade(colorTop, alpha),
                dev.aqua.client.render.Colors.fade(colorBottom, alpha));
        float s = size * 0.56f;
        dev.aqua.client.render.R2D.icon(ctx, icon, x + (size - s) / 2f, y + (size - s) / 2f, s, dev.aqua.client.render.Colors.fade(0xFFFFFFFF, alpha));
    }

    /** Number on the icon's red badge (0 = none). */
    public int badge() {
        return 0;
    }

    /** True to cover the whole screen, under the status bar and home indicator (videos, games, web pages). */
    public boolean fullScreen() {
        return false;
    }

    /** True while the status bar should use dark text (light app backgrounds). */
    public boolean lightBackground() {
        return false;
    }

    /** Colour of the strips beside an app that does not cover the whole screen. */
    public int background() {
        return lightBackground() ? 0xFFFFFFFF : 0xFF000000;
    }

    /** True if the app also works with the phone turned on its side. */
    public boolean landscape() {
        return false;
    }

    /** True while keys belong to a text box (so shortcuts stay out of the way). */
    public boolean typing() {
        return false;
    }

    /** The "next" key: go one video or one page on (1) or back (-1). Return false to scroll by a page. */
    public boolean page(int dir) {
        return false;
    }

    /** The app came to the front. */
    public void onOpen() {}

    /** The app went to the background or the phone was put away. */
    public void onPause() {}

    /** The app was closed from the app switcher, or the game stops. */
    public void onClose() {}

    /** Every client tick while the app is in front. */
    public void tick() {}

    /** Draws one frame. The pointer is in the same coordinates; it is off screen (-1, -1) when the phone is only held. {@code delta} is in seconds. */
    public abstract void render(DrawContext ctx, float width, float height, float mouseX, float mouseY, float delta);

    public boolean mouseDown(float x, float y, int button) {
        return false;
    }

    public boolean mouseUp(float x, float y, int button) {
        return false;
    }

    public boolean mouseDrag(float x, float y, float dx, float dy) {
        return false;
    }

    /** Wheel or swipe; positive dy scrolls towards the end of the content. */
    public boolean scroll(float x, float y, float dx, float dy) {
        return false;
    }

    public boolean key(KeyInput input) {
        return false;
    }

    public boolean character(CharInput input) {
        return false;
    }

    /** The back gesture. Return false to leave the app. */
    public boolean back() {
        return false;
    }
}
