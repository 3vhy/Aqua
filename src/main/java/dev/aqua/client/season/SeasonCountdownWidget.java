package dev.aqua.client.season;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.gui.DrawContext;

/** Days left until Christmas, New Year or Halloween. */
public final class SeasonCountdownWidget extends HudWidget {
    public enum Day implements EnumSetting.Displayable {
        NEXT("Whichever is next"), CHRISTMAS("Christmas"), NEW_YEAR("New Year"), HALLOWEEN("Halloween");
        final String label;

        Day(String l) {
            label = l;
        }

        public String displayName() {
            return label;
        }
    }

    private final EnumSetting<Day> day = add(new EnumSetting<>("day", "Count down to", Day.NEXT));

    public SeasonCountdownWidget() {
        super("season_countdown", "Season Countdown", "Days left until Christmas, New Year or Halloween.", Icon.TREE, false, Anchor.TOP_LEFT, 10, 282,
                "christmas", "countdown", "days", "new year", "halloween");
        hide(align);
    }

    private SeasonModule season() {
        SeasonModule best = null;
        for (SeasonModule s : Seasons.all()) {
            if (day.is(Day.NEXT) ? best == null || s.daysLeft() < best.daysLeft() : s.dayName().equals(day.get().label)) {
                best = s;
            }
        }
        return best;
    }

    private HudKit.Row row() {
        SeasonModule s = season();
        int d = s.daysLeft();
        HudKit.Row r = HudKit.row(this).icon(s.icon());
        return d == 0 ? r.value(s.dayName()).unit("today") : r.value(String.valueOf(d)).unit((d == 1 ? "day until " : "days until ") + s.dayName());
    }

    @Override
    public boolean hasContent() {
        return mc.world != null;
    }

    @Override
    public float width(boolean preview) {
        return row().width();
    }

    @Override
    public float height(boolean preview) {
        return HudKit.PILL_H;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        row().draw(ctx, 0, 0, true, alpha);
    }
}
