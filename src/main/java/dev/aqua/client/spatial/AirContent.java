package dev.aqua.client.spatial;

import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;

/**
 * What a window in the air shows. Coordinates are units of the window (like GUI units), (0, 0) top
 * left. Everything runs on the client thread.
 */
public abstract class AirContent {
    /** The window showing this, set when it opens. */
    protected AirWindow window;

    final void attach(AirWindow w) {
        window = w;
    }

    public abstract String title();

    public Icon icon() {
        return Icon.LAYOUT;
    }

    /** Size a new window gets, in units. */
    public int[] size() {
        return new int[]{640, 360};
    }

    /** Width of a new window in blocks at normal distance. */
    public float metres() {
        return size()[0] * 0.0045f;
    }

    /** Texture pixels per unit. */
    public int sharpness() {
        return 2;
    }

    public float radius() {
        return 20;
    }

    /** True to keep the shape when resized and make the picture larger instead (films). */
    public boolean keepsShape() {
        return false;
    }

    /** False for a picture without a glass pane behind it. */
    public boolean glass() {
        return true;
    }

    /** Colour over the blurred world behind it; alpha is how much of it covers. */
    public int tint() {
        return SpatialStyle.windowTint();
    }

    /** What to write down so a pinned window can come back next time, or null if it cannot. */
    @Nullable
    public String saveKey() {
        return null;
    }

    /** Called once when the window appears and whenever its size changes. */
    public void resized(int w, int h) {}

    /** Draws one picture. The pointer is at (-1, -1) while it is elsewhere. */
    public abstract void render(DrawContext ctx, int w, int h, float mx, float my, float delta);

    /** Draws things standing in front of the pane (after it). */
    public void renderWorld(AirPainter p, float opacity) {}

    /** How far (blocks) things of {@link #renderWorld} stand out: the pointer is drawn in front of them. */
    public float pointerLift() {
        return 0;
    }

    /** True while it moves and must be redrawn every frame even if nobody points at it. */
    public boolean animating() {
        return false;
    }

    /** Redraws per second while nobody points at it. */
    public float idleRate() {
        return 6;
    }

    public void tick() {}

    public void mouseDown(float x, float y, int button, int modifiers, boolean doubled) {}

    public void mouseUp(float x, float y, int button) {}

    public void mouseDrag(float x, float y, float dx, float dy, int button) {}

    /** Wheel steps; positive = away from you, as in screens. */
    public void scroll(float x, float y, double horizontal, double vertical) {}

    public void key(KeyInput input, boolean repeat) {}

    public void keyUp(KeyInput input) {}

    public void character(CharInput input) {}

    /** True while a text field is active. */
    public boolean wantsKeyboard() {
        return false;
    }

    public void releaseKeyboard() {}

    /** True if there is something to type into (shows the keyboard button). */
    public boolean typable() {
        return false;
    }

    /** The window was closed. */
    public void closed() {}
}
