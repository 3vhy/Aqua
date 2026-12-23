package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.design.Paint;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.theme.Theme;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Restyled sidebar using the server's own scoreboard data (baseline "scoreboard styling").
 * Text keeps the server's formatting and is drawn with the vanilla text renderer.
 */
public final class ScoreboardWidget extends HudWidget {
    /**
     * The server's lines are drawn with Minecraft's own font, which is only sharp at whole pixels:
     * each of its pixels covers a whole number of screen pixels, about 2 in HUD units.
     */
    @Override
    public float unitScale() {
        float per = HudManager.ratio() * totalScale();
        return Math.max(1f, (float) Math.ceil(2f * per - 0.25f)) / per;
    }

    private final BoolSetting numbers = add(new BoolSetting("numbers", "Show score numbers", true));
    private final BoolSetting accentTitle = add(new BoolSetting("accent_title", "Accent title bar", true));

    private record Row(Text name, Text score, int scoreWidth) {}

    private static final Comparator<ScoreboardEntry> ORDER = Comparator.comparing(ScoreboardEntry::value)
            .reversed().thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER);

    public ScoreboardWidget() {
        super("scoreboard", "Scoreboard", "Restyles the server sidebar scoreboard.", Icon.LIST, true, Anchor.MIDDLE_RIGHT, -10, 0,
                "sidebar", "score", "objective");
    }

    private ScoreboardObjective objective() {
        if (mc.world == null || mc.player == null) {
            return null;
        }
        Scoreboard sb = mc.world.getScoreboard();
        Team team = sb.getScoreHolderTeam(mc.player.getNameForScoreboard());
        ScoreboardObjective obj = null;
        if (team != null) {
            ScoreboardDisplaySlot slot = ScoreboardDisplaySlot.fromFormatting(team.getColor());
            if (slot != null) {
                obj = sb.getObjectiveForSlot(slot);
            }
        }
        return obj != null ? obj : sb.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
    }

    private List<Row> rows(ScoreboardObjective obj, TextRenderer tr) {
        List<Row> out = new ArrayList<>();
        Scoreboard sb = obj.getScoreboard();
        NumberFormat fmt = obj.getNumberFormatOr(StyledNumberFormat.RED);
        sb.getScoreboardEntries(obj).stream().filter(e -> !e.hidden()).sorted(ORDER).limit(15).forEach(e -> {
            Team team = sb.getScoreHolderTeam(e.owner());
            Text name = Team.decorateName(team, e.name());
            Text score = e.formatted(fmt);
            out.add(new Row(name, score, tr.getWidth(score)));
        });
        return out;
    }

    @Override
    public boolean hasContent() {
        return objective() != null;
    }

    private static final float PAD = 7f;
    private static final float TITLE = 17f;
    private static final float ROW = 10f;

    @Nullable private ScoreboardObjective shown;
    private List<Row> lines = List.of();

    @Override
    protected void prepare(boolean preview) {
        shown = objective();
        lines = shown != null ? rows(shown, mc.textRenderer) : List.of();
    }

    @Override
    public float width(boolean preview) {
        TextRenderer tr = mc.textRenderer;
        if (shown == null) {
            return 104;
        }
        int w = tr.getWidth(shown.getDisplayName());
        for (Row r : lines) {
            w = Math.max(w, tr.getWidth(r.name) + (numbers.on() ? r.scoreWidth + 10 : 0));
        }
        return w + PAD * 2;
    }

    @Override
    public float height(boolean preview) {
        return TITLE + 4 + (shown == null ? 2 : lines.size()) * ROW + 4;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        TextRenderer tr = mc.textRenderer;
        float w = width(preview);
        float h = height(preview);
        float r = HudKit.CARD_R / unitScale();
        HudKit.surface(ctx, this, 0, 0, w, h, r, alpha);
        if (accentTitle.on()) {
            R2D.roundCorners(ctx, 0, 0, w, TITLE, r, R2D.TOP, Colors.withAlpha(accentColor(), 0.20f * alpha));
        }
        Paint.fill(ctx, 0, TITLE, w, 0.5f, 0, Colors.withAlpha(0xFFFFFFFF, 0.12f * alpha));
        int white = Colors.withAlpha(0xFFFFFF, Math.round(alpha * 255));
        Text title = shown != null ? shown.getDisplayName() : Text.literal("Scoreboard");
        ctx.drawText(tr, title, Math.round((w - tr.getWidth(title)) / 2f), 5, white, textShadow());
        if (shown == null) {
            int muted = Colors.withAlpha(HudKit.muted(), alpha);
            ctx.drawText(tr, "The server's", (int) PAD, Math.round(TITLE + 5), muted, textShadow());
            ctx.drawText(tr, "lines go here", (int) PAD, Math.round(TITLE + 5 + ROW), muted, textShadow());
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            Row row = lines.get(i);
            int y = Math.round(TITLE + 5 + i * ROW);
            ctx.drawText(tr, row.name, (int) PAD, y, white, textShadow());
            if (numbers.on()) {
                ctx.drawText(tr, row.score, Math.round(w - PAD - row.scoreWidth), y, white, textShadow());
            }
        }
    }
}
