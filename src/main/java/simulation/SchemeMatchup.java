package simulation;

/**
 * What a scheme is worth: how each offense does against each defense, and what it costs to run a
 * book the staff does not know. CPU staffs counter with it and both apps show it.
 */
public final class SchemeMatchup {

    /**
     * Points a game an offense (row) scores above or below average against a defense (column).
     * Measured over 112,000 team games between even teams with random books, about 0.2 points
     * uncertain. Measure it again after changing a book or how {@link Game} uses one.
     */
    private static final double[][] POINTS = {
            // 4-2-5, Bear, Zero, Tampa 2, Cover 3
            {-2.2, -0.5, -1.5, -1.5, 0.0},   // Multiple Pro
            {-1.6, -3.2, -2.8, -0.5, 3.8},   // Power Spread
            {-0.5, 4.4, 2.1, -0.4, -1.7},    // Quick Game
            {0.9, 5.9, 3.2, 1.0, -1.0},      // Air Raid
            {-2.3, -3.7, -2.9, -1.8, 1.2},   // Zone Read
            {0.0, 4.4, 2.8, 0.4, -1.5},      // Spread RPO
    };

    /** Points a game lost by a book only the head coach knows, and by one neither coach knows. */
    static final double HEAD_COACH_ONLY = 0.7, NEITHER = 2;

    private SchemeMatchup() {
    }

    /** Points a game above or below average for {@code offense} against {@code defense} (0-based books). */
    public static double points(int offense, int defense) {
        return POINTS[Math.max(0, Math.min(5, offense))][Math.max(0, Math.min(4, defense))];
    }

    /** Points a game it costs {@code team} to run this book; 0 for its coordinator's own. */
    public static double fitCost(Team team, boolean offense, int index) {
        return switch (team.schemeFit(offense, index)) {
            case HEAD_COACH_ONLY -> HEAD_COACH_ONLY;
            case NEITHER -> NEITHER;
            default -> 0;
        };
    }

    /** What {@code team} gains by running a book against the opponent's, staff fit included. */
    public static double worth(Team team, boolean offense, int index, int opposing) {
        double edge = offense ? points(index, opposing) : -points(opposing, index);
        return edge - fitCost(team, offense, index);
    }

    /** The best answer to the opponent's book. A quarterback who cannot run rules out the option books. */
    static int best(Team team, boolean offense, int opposing) {
        int best = -1;
        for (int i = 0; i < (offense ? Team.OFFENSE_PLAYBOOKS : Team.DEFENSE_PLAYBOOKS); i++) {
            if (offense && PlaybookOffense.forIndex(i).featuresQbRuns() && team.starterQbSpeed() < Team.READ_OPTION_QB_SPEED) continue;
            if (best < 0 || worth(team, offense, i, opposing) > worth(team, offense, best, opposing)) best = i;
        }
        return best;
    }
}
