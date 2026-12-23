package dev.aqua.client.phone.ui;

import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

/** An app drawn with the phone's widget kit. It covers the whole screen and keeps {@code ui.top} and {@code ui.bottom} free. */
public abstract class UiApp extends PhoneApp {
    protected final Ui ui = new Ui();

    protected UiApp(String id, String name, Icon icon, int colorTop, int colorBottom) {
        super(id, name, icon, colorTop, colorBottom);
    }

    protected abstract void draw(Ui u);

    public final Ui ui() {
        return ui;
    }

    @Override
    public boolean fullScreen() {
        return true;
    }

    @Override
    public boolean lightBackground() {
        return !PhoneOs.get().dark();
    }

    @Override
    public void render(DrawContext ctx, float width, float height, float mouseX, float mouseY, float delta) {
        ui.begin(ctx, width, height, mouseX, mouseY, delta);
        ui.fill(ui.grouped);
        draw(ui);
        ui.end();
    }

    @Override
    public boolean mouseDown(float x, float y, int button) {
        return button == 0 && ui.down(x, y);
    }

    @Override
    public boolean mouseUp(float x, float y, int button) {
        return button == 0 && ui.up(x, y);
    }

    @Override
    public boolean mouseDrag(float x, float y, float dx, float dy) {
        return ui.drag(x, y);
    }

    @Override
    public boolean scroll(float x, float y, float dx, float dy) {
        return ui.wheel(x, y, dy);
    }

    @Override
    public boolean key(KeyInput input) {
        return ui.key(input);
    }

    @Override
    public boolean character(CharInput input) {
        return input.isValidChar() && ui.typed(input.asString());
    }

    @Override
    public boolean typing() {
        return ui.focused() != null;
    }

    @Override
    public boolean back() {
        return ui.back();
    }
}
