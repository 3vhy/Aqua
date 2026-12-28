package dev.aqua.client.season;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.design.Paint;
import dev.aqua.client.gui.home.Stage;
import dev.aqua.client.gui.home.Wallpaper;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.RotationAxis;

import java.util.function.Supplier;

/**
 * A still 3D thing on the title screen's ground (a tree, pumpkins). It is drawn once for a size and
 * then shown as a picture, so it costs one quad a frame however detailed it is. Models use the game's
 * model space: pixels, y down, the ground at y = 0, the front at -z.
 */
final class Prop {
    private static final float TILT = 9f;
    private final Stage stage;
    private final Supplier<BakedMesh> model;
    private BakedMesh mesh;
    private float turn;
    private int drawnFor;

    Prop(String name, float blocksW, float up, float turn, Supplier<BakedMesh> model) {
        this.stage = new Stage(name, blocksW, up, 0.8f);
        this.turn = turn;
        this.model = model;
    }

    /** Shows it standing at {@code x} (screen units); returns the height of the ground there. */
    float draw(DrawContext ctx, float x, float h, float block, float parX, float pixel, float shadow, float alpha) {
        float ground = Wallpaper.groundY(x / h, parX);
        if (ground < 0f) {
            return -1f;
        }
        float y = ground * h + block * 0.05f;
        x -= parX * 0.03f * h;
        int px = Math.round(block * pixel);
        if (px != drawnFor || !stage.ready()) {
            if (mesh == null) {
                mesh = model.get();
            }
            drawnFor = px;
            stage.render(block * pixel, (ms, queue) -> {
                // Both the model and the picture have y pointing down; the front (-z) leans towards the viewer.
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(TILT));
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(turn));
                ms.scale(1f / 16f, 1f / 16f, 1f / 16f);
                queue.submitCustom(ms, FxLayers.solid(), (entry, vc) -> mesh.draw(new Mesh(entry, vc, 1f)));
            });
        }
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y + 0.02f * block);
        m.scale(1f, 0.20f);
        Paint.radial(ctx, 0, 0, block * shadow, Colors.withAlpha(0xFF050A1E, 0.55f * alpha));
        m.popMatrix();
        stage.show(ctx, x, y, block, alpha);
        return y;
    }

    /** Where a point of the model (pixels) is on the screen, relative to its foot, in blocks: {x, y}. */
    float[] project(float x, float y, float z) {
        double a = Math.toRadians(turn), t = Math.toRadians(TILT);
        double rx = x * Math.cos(a) + z * Math.sin(a), rz = -x * Math.sin(a) + z * Math.cos(a);
        double ry = y * Math.cos(t) - rz * Math.sin(t);
        return new float[]{(float) (rx / 16.0), (float) (ry / 16.0)};
    }

    void close() {
        stage.close();
        drawnFor = 0;
    }
}
