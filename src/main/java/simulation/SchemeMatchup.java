package simulation;

import java.util.List;

import positions.Player;

/**
 * What a scheme is worth: how each offense does against each defense, and what it costs to run a
 * book the staff does not know. CPU staffs counter with it and both apps show it.
 */
public final class SchemeMatchup {

    /**
     * What an offense (row) adds to its team's margin a game against a defense (column). It is the
     * margin and not the points scored, because a passing offense also gives the other side more
     * snaps. Measured over 880,000 team games between even teams with random books, 0.1 points
     * uncertain. Measure it again after changing a book or how {@link Game} uses one.
     */
    private static final double[][] POINTS = {
            // 4-2-5, Bear, Zero, Tampa 2, Cover 3
            {0.3, -0.5, 0.5, 1.2, 1.7},      // Multiple Pro
            {0.3, -4.0, -1.9, 1.2, 5.0},     // Power Spread
            {-1.4, 0.6, 1.5, -0.5, -3.3},    // Quick Game
            {-1.0, 1.7, 1.9, 0.2, -3.2},     // Air Raid
            {0.3, -3.7, -1.1, 1.3, 3.8},     // Zone Read
            {-0.9, 0.8, 1.7, 0.0, -2.5},     // Spread RPO
    };

    /** Plays out of 100 that are runs, from the same games. */
    private static final int[] RUN_SHARE = {52, 65, 38, 36, 62, 39};

    /** Points a game for each rating point the passers are better than the runners, beyond the usual gap. */
    private static final double[] PASSERS = {0, -0.25, 0.13, 0.15, -0.14, 0.11};
    private static final double USUAL_GAP = 1.3;

    /** Points a game for each ten points of quarterback speed over 75. */
    private static final double[] QB_SPEED = {-0.07, 0.02, -0.30, -0.29, 0.51, 0.11};

    /** Points a game lost by a book only the head coach knows, and by one neither coach knows. */
    static final double HEAD_COACH_ONLY = 0.8, NEITHER = 2.7;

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

    /** Points a game {@code team}'s players add in this offense; a defense plays much the same with anyone. */
    public static double playerFit(Team team, boolean offense, int index) {
        if (!offense || index < 0 || index >= PASSERS.length) return 0;
        double passers = (team.getCompositeOLPass() + average(team.getTeamQBs(), 1) + average(team.getTeamWRs(), 3)) / 3;
        double runners = (team.getCompositeOLRush() + average(team.getTeamRBs(), 2)) / 2;
        double fit = PASSERS[index] * (passers - runners - USUAL_GAP) + QB_SPEED[index] * (team.starterQbSpeed() - 75) / 10;
        return Math.max(-3, Math.min(3, fit));
    }

    private static double average(List<? extends Player> group, int starters) {
        int n = Math.min(starters, group.size());
        double sum = 0;
        for (int i = 0; i < n; i++) sum += group.get(i).ratOvr;
        return n == 0 ? 0 : sum / n;
    }

    /** What the two books are worth to the side running {@code index}, before its own staff and players. */
    static double matchup(boolean offense, int index, int opposing) {
        return offense ? points(index, opposing) : -points(opposing, index);
    }

    /** What {@code team} gains by running a book against the opponent's, its players and staff included. */
    public static double worth(Team team, boolean offense, int index, int opposing) {
        return matchup(offense, index, opposing) + playerFit(team, offense, index) - fitCost(team, offense, index);
    }

    /** Plays out of 100 this offense runs the ball. */
    static int runShare(int offense) {
        return RUN_SHARE[Math.max(0, Math.min(5, offense))];
    }

    /** The book whose worst matchup is the least bad: a good first choice. */
    public static int safest(boolean offense) {
        int best = 0;
        double bestWorst = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < (offense ? Team.OFFENSE_PLAYBOOKS : Team.DEFENSE_PLAYBOOKS); i++) {
            double worst = Double.POSITIVE_INFINITY;
            for (int j = 0; j < (offense ? Team.DEFENSE_PLAYBOOKS : Team.OFFENSE_PLAYBOOKS); j++) worst = Math.min(worst, matchup(offense, i, j));
            if (worst > bestWorst) {
                bestWorst = worst;
                best = i;
            }
        }
        return best;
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
