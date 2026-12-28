package dev.aqua.client.season;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.StringSetting;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;

/** A season as a module: switch it on whenever you like; the title screen suggests it when its time comes. */
public abstract class SeasonModule extends Module implements Season {
    private final MonthDay day;
    private final int before;
    private final int after;
    /** The year in which the suggestion was turned down, so it is made once a year. */
    private final StringSetting asked = add(new StringSetting("asked", "Suggested in", "", 8).visibleWhen(() -> false));

    /** @param day the day itself; the season runs from {@code before} days before it to {@code after} days after it */
    protected SeasonModule(String id, String name, String description, Category category, MonthDay day, int before, int after, String... keywords) {
        super(id, name, description, category, false, keywords);
        this.day = day;
        this.before = before;
        this.after = after;
    }

    /** Days until the day itself (0 on the day). */
    public int daysLeft() {
        LocalDate today = Seasons.now().toLocalDate();
        LocalDate next = day.atYear(today.getYear());
        if (next.isBefore(today)) {
            next = day.atYear(today.getYear() + 1);
        }
        return (int) ChronoUnit.DAYS.between(today, next);
    }

    /** True around its time of the year. */
    public boolean inSeason() {
        return distance() == 0;
    }

    /** 0 in season, otherwise the days until the day. */
    int distance() {
        LocalDate today = Seasons.now().toLocalDate();
        for (int y = -1; y <= 1; y++) {
            LocalDate d = day.atYear(today.getYear() + y);
            if (!today.isBefore(d.minusDays(before)) && !today.isAfter(d.plusDays(after))) {
                return 0;
            }
        }
        return daysLeft();
    }

    /** Days to the day itself, whichever side of it today is. */
    int away() {
        return Math.min(daysLeft(), 365 - daysLeft());
    }

    boolean suggest() {
        return inSeason() && !isEnabled() && !asked.get().equals(String.valueOf(Seasons.now().getYear()));
    }

    /** The icon its suggestion carries. */
    public abstract Icon icon();

    void turnDown() {
        asked.set(String.valueOf(Seasons.now().getYear()));
    }

    /** What the day is called in "3 days until ...". */
    public abstract String dayName();

    /** What the suggestion says. */
    public abstract String invitation();

    @Override
    @Nullable
    public String countdown() {
        return Seasons.until(daysLeft(), dayName());
    }
}
