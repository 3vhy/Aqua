package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.qol.StreamerMode;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.util.TextUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Coordinates in two layouts. Card: stacked X / Y / Z with accent letters and the way you face
 * underneath ({@code ◎ North −Z}). Inline: {@code X 215128 · Y 95 · Z −5105} on one line.
 */
public final class PositionWidget extends HudWidget {
    public enum Layout implements EnumSetting.Displayable {
        CARD("Card"), INLINE("Inline");
        final String l;

        Layout(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Format implements EnumSetting.Displayable {
        BLOCK("Block (609 -35 985)"), DECIMAL("Decimal (609.4 -35.0 985.1)");
        final String l;

        Format(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Layout> layout = add(new EnumSetting<>("layout", "Layout", Layout.CARD));
    private final EnumSetting<Format> format = add(new EnumSetting<>("format", "Coordinate format", Format.BLOCK));
    private final BoolSetting facing = add(new BoolSetting("facing", "Facing", true).describe("The way you face and its axis, like North −Z"));
    private final BoolSetting biome = add(new BoolSetting("biome", "Biome", false));
    private final BoolSetting speed = add(new BoolSetting("speed", "Speed (blocks/s)", false));

    private static final float ROW = 21.5f;
    private static final float PAD = 13f;
    /** Where the values start, past the axis letters and the compass. */
    private static final float TEXT = 23f;
    private static final float SIZE = 15.5f;

    private Vec3d lastPos;
    private long lastTime;
    private double bps;
    private BlockPos biomePos;
    private String biomeName = "";

    public PositionWidget() {
        super("position", "Coordinates", "Where you are and which way you face.", Icon.COMPASS, true, Anchor.TOP_LEFT, 10, 90,
                "coordinates", "xyz", "position", "biome", "speed", "bps", "direction", "facing");
        hide(align);
        stretches = true;
    }

    @Override
    public void onTick() {
        if (mc.player == null) {
            return;
        }
        Vec3d p = mc.player.getEntityPos();
        long now = System.nanoTime();
        if (lastPos != null) {
            double dt = (now - lastTime) / 1.0e9;
            if (dt > 0) {
                double dx = p.x - lastPos.x;
                double dz = p.z - lastPos.z;
                double inst = Math.sqrt(dx * dx + dz * dz) / dt;
                bps = bps * 0.6 + inst * 0.4;
            }
        }
        lastPos = p;
        lastTime = now;
    }

    private String biomeName() {
        BlockPos bp = mc.player.getBlockPos();
        if (!bp.equals(biomePos)) {
            biomePos = bp;
            biomeName = mc.world.getBiome(bp).getKey().map(k -> TextUtil.titleCase(k.getValue().getPath())).orElse("Unknown");
        }
        return biomeName;
    }

    private boolean hidden() {
        StreamerMode sm = Aqua.modules().get(StreamerMode.class);
        return sm != null && sm.isEnabled() && sm.hideCoordinates();
    }

    /** X, Y and Z as text (samples in the editor when there is no world). */
    private String[] xyz() {
        if (mc.player == null) {
            return new String[]{"-200", "102", "336"};
        }
        if (hidden()) {
            return new String[]{"Hidden", "Hidden", "Hidden"};
        }
        if (format.is(Format.BLOCK)) {
            BlockPos b = mc.player.getBlockPos();
            return new String[]{String.valueOf(b.getX()), String.valueOf(b.getY()), String.valueOf(b.getZ())};
        }
        Vec3d v = mc.player.getEntityPos();
        return new String[]{TextUtil.fmt1(v.x), TextUtil.fmt1(v.y), TextUtil.fmt1(v.z)};
    }

    private Direction direction() {
        return mc.player != null ? mc.player.getHorizontalFacing() : Direction.NORTH;
    }

    /** Extra lines under the card: label, value. */
    private List<String[]> extras() {
        List<String[]> out = new ArrayList<>();
        if (biome.on()) {
            out.add(new String[]{"Biome", mc.player != null && mc.world != null ? biomeName() : "Plains"});
        }
        if (speed.on()) {
            out.add(new String[]{"Speed", TextUtil.fmt2(mc.player != null ? bps : 4.32) + " b/s"});
        }
        return out;
    }

    // ------------------------------------------------------------------ inline

    private HudKit.Row inline() {
        String[] v = xyz();
        HudKit.Row r = HudKit.row(this).accent("X").value(v[0]).dot().accent("Y").value(v[1]).dot().accent("Z").value(v[2]);
        if (facing.on()) {
            Direction d = direction();
            r.dot().icon(Icon.COMPASS).value(HudData.facingName(d)).unit(HudData.facingAxis(d));
        }
        for (String[] e : extras()) {
            r.dot().value(e[1]);
        }
        return r;
    }

    // ------------------------------------------------------------------ card

    private float cardWidth() {
        String[] v = xyz();
        float w = 0;
        for (String s : v) {
            w = Math.max(w, HudKit.width(s, SIZE, Weight.MEDIUM));
        }
        float textX = PAD + TEXT;
        float need = textX + w + PAD;
        if (facing.on()) {
            Direction d = direction();
            need = Math.max(need, PAD + TEXT + HudKit.width(HudData.facingName(d) + "  " + HudData.facingAxis(d), SIZE, Weight.MEDIUM) + PAD);
        }
        for (String[] e : extras()) {
            need = Math.max(need, PAD + HudKit.width(e[0], HudKit.SMALL, Weight.MEDIUM) + 10 + HudKit.width(e[1], HudKit.BODY, Weight.MEDIUM) + PAD);
        }
        return Math.max(122, need);
    }

    private float cardHeight() {
        float h = 8 + ROW * 3;
        if (facing.on()) {
            h += 9 + ROW;
        }
        if (!extras().isEmpty()) {
            h += extras().size() * 21f + (facing.on() ? 2 : 9);
        }
        return h + 6;
    }

    @Override
    public float width(boolean preview) {
        return layout.is(Layout.CARD) ? cardWidth() : inline().width();
    }

    @Override
    public float height(boolean preview) {
        return layout.is(Layout.CARD) ? cardHeight() : HudKit.PILL_H;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        if (layout.is(Layout.INLINE)) {
            inline().draw(ctx, 0, 0, boxW(preview), true, alpha);
            return;
        }
        float w = boxW(preview);
        float h = cardHeight();
        HudKit.surface(ctx, this, 0, 0, w, h, HudKit.CARD_R, alpha);
        int text = Colors.withAlpha(Tokens.textPrimary(), alpha);
        int acc = Colors.withAlpha(accentColor(), alpha);
        String[] v = xyz();
        String[] letters = {"X", "Y", "Z"};
        float y = 8 + ROW / 2f;
        for (int i = 0; i < 3; i++) {
            HudKit.text(ctx, this, letters[i], PAD, y, SIZE, Weight.SEMIBOLD, acc);
            HudKit.text(ctx, this, v[i], PAD + TEXT, y, SIZE, Weight.MEDIUM, text);
            y += ROW;
        }
        y -= ROW / 2f;
        if (facing.on()) {
            y += 4;
            HudKit.rule(ctx, PAD, y, w - PAD * 2, alpha);
            y += 5 + ROW / 2f;
            Direction d = direction();
            HudKit.icon(ctx, this, Icon.COMPASS, PAD, y - 8f, 16, acc);
            float x = PAD + TEXT;
            x += HudKit.text(ctx, this, HudData.facingName(d), x, y, SIZE, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
            HudKit.text(ctx, this, HudData.facingAxis(d), x + 8, y, SIZE, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
            y += ROW / 2f;
        }
        List<String[]> ex = extras();
        if (!ex.isEmpty()) {
            y += facing.on() ? 2 : 9;
            for (String[] e : ex) {
                y += 10.5f;
                HudKit.text(ctx, this, e[0], PAD, y, HudKit.SMALL, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
                HudKit.textRight(ctx, this, e[1], w - PAD, y, HudKit.BODY, Weight.MEDIUM, text);
                y += 10.5f;
            }
        }
    }
}
