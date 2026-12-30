package simulation;

import java.util.Random;

/**
 * Where a completed pass was caught: how a gain splits into yards through the air and yards after the
 * catch. The engine settles the gain first, so this only tells a view where the catch was made and
 * never uses {@link SimRandom}. Across all catches about half the yards come after the catch (NFL: 48.6%
 * in 2015; college is much the same).
 */
final class CatchPoint {

    /** Farthest throws, past the line of scrimmage: ordinary ones and called deep shots. */
    private static final int LONGEST_THROW = 42;
    private static final int LONGEST_DEEP_SHOT = 52;

    private CatchPoint() {}

    /**
     * Yards past the line of scrimmage where the ball was caught, never beyond where the play ended.
     *
     * @param yards what the play gained
     * @param pos   the receiver's position
     * @param call  the user's or his opponent's call, null for a snap nobody called
     * @param seed  anything that differs from play to play
     */
    static int depth(int yards, String pos, OffenseCall call, long seed) {
        Random random = new Random(seed * 0x9E3779B97F4A7C15L);
        random.nextDouble();
        double roll = random.nextDouble();
        if (call == OffenseCall.SCREEN) return Math.min(yards, -4 + (int) (roll * 4));
        if (pos.equals("RB")) return Math.min(yards, -3 + (int) (roll * 7));
        if (yards <= 1) return yards;
        // One catch in five ends on the spot, in a crowd or on the sideline.
        double after = roll < 0.2 ? 0 : 0.85 * Math.pow((roll - 0.2) / 0.8, 0.9);
        int longest = LONGEST_THROW;
        if (call != null) {
            switch (call) {
                case DEEP_SHOT -> {
                    after *= 0.45;
                    longest = LONGEST_DEEP_SHOT;
                }
                case PLAY_ACTION, TE_SEAM -> after *= 0.8;
                case QUICK_PASS -> longest = 7 + (int) (random.nextDouble() * 4);
                case CROSSERS -> longest = 14 + (int) (random.nextDouble() * 8);
                default -> { }
            }
        }
        // Everything past the longest throw was run.
        return Math.min(longest, yards - (int) Math.round(yards * after));
    }
}
