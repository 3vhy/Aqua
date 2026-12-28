package dev.aqua.client.donut;

import dev.aqua.client.setting.EnumSetting;
import org.jetbrains.annotations.Nullable;

/**
 * Donut SMP's overworld: nine by nine regions of 50,000 blocks, each run by a server somewhere in the
 * world. The numbers and places follow the players' map by Miep/StackingDev; the server can change them.
 */
public final class Regions {
    private Regions() {}

    public enum Zone implements EnumSetting.Displayable {
        EU_CENTRAL("EU Central", 0xFF9BD35A), EU_WEST("EU West", 0xFF22B573), NA_EAST("NA East", 0xFF4FB3F6),
        NA_WEST("NA West", 0xFF4B6FE8), ASIA("Asia", 0xFFF6C443), OCEANIA("Oceania", 0xFFFF8A2B);
        final String label;
        public final int color;

        Zone(String label, int color) {
            this.label = label;
            this.color = color;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public record Region(int number, Zone zone) {}

    public static final int ACROSS = 9;
    public static final double SIZE = 50_000;
    /** The north-west corner of the map, on both axes. */
    public static final double EDGE = -225_000;

    // From north to south, each row from west to east.
    private static final int[][] NUMBERS = {
            {82, 100, 101, 102, 103, 104, 105, 106, 91},
            {83, 44, 75, 42, 41, 40, 39, 38, 92},
            {84, 45, 14, 13, 12, 11, 10, 37, 93},
            {85, 46, 74, 3, 2, 1, 25, 36, 94},
            {86, 47, 72, 71, 5, 4, 24, 35, 95},
            {87, 51, 17, 9, 8, 7, 23, 34, 96},
            {88, 54, 18, 61, 62, 21, 22, 33, 97},
            {89, 26, 27, 28, 29, 30, 59, 32, 98},
            {90, 107, 108, 109, 110, 111, 112, 113, 99}};
    // o Oceania, w NA West, e NA East, a Asia, W EU West, c EU Central
    private static final String[] ZONES = {
            "owwweeeee", "owwweeeee", "owwweeeee", "oooweeeee", "aaaaeeeee", "aWWccccce", "aWWcccccc", "cWccccccc", "cWWWWWWWc"};

    /** The region in a column (from the west) and row (from the north), or null outside the map. */
    @Nullable
    public static Region cell(int column, int row) {
        if (column < 0 || row < 0 || column >= ACROSS || row >= ACROSS) {
            return null;
        }
        return new Region(NUMBERS[row][column], switch (ZONES[row].charAt(column)) {
            case 'o' -> Zone.OCEANIA;
            case 'w' -> Zone.NA_WEST;
            case 'e' -> Zone.NA_EAST;
            case 'a' -> Zone.ASIA;
            case 'W' -> Zone.EU_WEST;
            default -> Zone.EU_CENTRAL;
        });
    }

    @Nullable
    public static Region at(double x, double z) {
        return cell(index(x), index(z));
    }

    public static int index(double at) {
        return (int) Math.floor((at - EDGE) / SIZE);
    }
}
