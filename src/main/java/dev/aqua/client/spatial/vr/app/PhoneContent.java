package dev.aqua.client.spatial.vr.app;

import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.render.Icon;
import dev.aqua.client.spatial.AirContent;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

/** An app of the Aqua phone on a tall window. */
public final class PhoneContent extends AirContent {
    private final PhoneApp app;
    private boolean opened;

    public PhoneContent(PhoneApp app) {
        this.app = app;
    }

    @Override
    public String title() {
        return app.name();
    }

    @Override
    public Icon icon() {
        return Icon.GRID;
    }

    @Override
    public int[] size() {
        return new int[]{300, 600};
    }

    @Override
    public float metres() {
        return 0.85f;
    }

    @Override
    public float radius() {
        return 28;
    }

    @Override
    public int sharpness() {
        return 3;
    }

    @Override
    public String saveKey() {
        return "phone:" + app.id();
    }

    @Override
    public void render(DrawContext ctx, int w, int h, float mx, float my, float delta) {
        if (!opened) {
            opened = true;
            app.onOpen();
        }
        app.render(ctx, w, h, mx, my, delta);
    }

    @Override
    public void tick() {
        if (opened) {
            app.tick();
        }
    }

    @Override
    public void mouseDown(float x, float y, int button, int modifiers, boolean doubled) {
        // The right button is the back gesture; the app closes with the button under the window.
        if (button == 1) {
            app.back();
        } else {
            app.mouseDown(x, y, button);
        }
    }

    @Override
    public void mouseUp(float x, float y, int button) {
        app.mouseUp(x, y, button);
    }

    @Override
    public void mouseDrag(float x, float y, float dx, float dy, int button) {
        app.mouseDrag(x, y, dx, dy);
    }

    @Override
    public void scroll(float x, float y, double horizontal, double vertical) {
        app.scroll(x, y, (float) -horizontal * 40, (float) -vertical * 40);
    }

    @Override
    public boolean typable() {
        return true;
    }

    @Override
    public void key(KeyInput input, boolean repeat) {
        app.key(input);
    }

    @Override
    public void character(CharInput input) {
        app.character(input);
    }

    @Override
    public void closed() {
        if (opened) {
            app.onPause();
        }
    }
}
