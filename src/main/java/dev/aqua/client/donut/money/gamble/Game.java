package dev.aqua.client.donut.money.gamble;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

/** The games: what can be picked, how likely it is and what it pays. */
public enum Game {
    COIN("Coin flip", 2, new String[]{"Heads", "Tails"}, new int[]{1, 1}),
    DICE("Two dice", 36, new String[]{"Under 7", "Exactly 7", "Over 7"}, new int[]{15, 6, 15}),
    WHEEL("Wheel", 37, new String[]{"Red", "Black", "Green 0"}, new int[]{18, 18, 1});

    /** The order of the numbers around a European wheel. */
    public static final int[] AROUND = {0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26};
    private static final Set<Integer> RED = Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

    public final String title;
    /** Equally likely results, and how many of them win for each pick. */
    public final int results;
    public final String[] picks;
    public final int[] winning;

    Game(String title, int results, String[] picks, int[] winning) {
        this.title = title;
        this.results = results;
        this.picks = picks;
        this.winning = winning;
    }

    public static boolean red(int number) {
        return RED.contains(number);
    }

    /** What a winning bet pays in hundredths of the wager (195 is 1.95x), rounded down. */
    public int pays(int pick, double edgePercent) {
        return BigDecimal.valueOf(100 - edgePercent).multiply(BigDecimal.valueOf(results)).divide(BigDecimal.valueOf(winning[pick]), 0, RoundingMode.DOWN).intValue();
    }

    public double chance(int pick) {
        return 100.0 * winning[pick] / results;
    }

    /** The result of a round: a side, two dice (1-6 each, as a*10+b) or a number on the wheel. */
    public int play(String secret, String seed, int round) {
        return switch (this) {
            case COIN -> Fair.pick(secret, seed, round, 0, 2);
            case DICE -> (Fair.pick(secret, seed, round, 0, 6) + 1) * 10 + Fair.pick(secret, seed, round, 1, 6) + 1;
            case WHEEL -> Fair.pick(secret, seed, round, 0, 37);
        };
    }

    public boolean wins(int pick, int result) {
        return switch (this) {
            case COIN -> pick == result;
            case DICE -> {
                int sum = result / 10 + result % 10;
                yield pick == 0 ? sum < 7 : pick == 1 ? sum == 7 : sum > 7;
            }
            case WHEEL -> pick == 2 ? result == 0 : result != 0 && red(result) == (pick == 0);
        };
    }

    public String describe(int result) {
        return switch (this) {
            case COIN -> picks[result];
            case DICE -> result / 10 + " + " + result % 10 + " = " + (result / 10 + result % 10);
            case WHEEL -> result == 0 ? "Green 0" : (red(result) ? "Red " : "Black ") + result;
        };
    }
}
