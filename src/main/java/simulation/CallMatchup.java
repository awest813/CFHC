package simulation;

/**
 * One offensive call against one defensive call, as the numbers {@link Game} adds to its ordinary
 * run or pass. {@link #NONE} changes nothing: it is every snap that nobody called.
 */
final class CallMatchup {

    static final CallMatchup NONE = new CallMatchup(null, null, 0);

    // What a point of edge is worth to the offense.
    private static final double EDGE_STUFF = 0.035;
    private static final double EDGE_YARDS = 0.8;
    private static final double EDGE_BREAK = 0.03;
    private static final double EDGE_PRESSURE = 6;
    private static final double EDGE_COMPLETION = 0.09;
    private static final double EDGE_DEPTH = 0.06;
    private static final double EDGE_PICKS = 0.16;

    /**
     * Points of edge for the offense: a row for each {@link OffenseCall}, a column for each {@link DefenseCall}.
     * It follows what coaches teach. Rubs and crossers beat man, quick throws and screens beat a blitz. Quarters
     * gives up the flat and hitches, and its safeties fit the run and bite on a fake. Cover 2 is thin inside and up
     * the seams. A fake moves zone defenders, not a man told to follow a receiver, and takes too long against a blitz.
     */
    private static final double[][] TABLE = {
            // Base Stack RunBl PassBl Press Cov2 Quart Prev
            {0, -2, -1, 0, 0, 1, 0.5, 2},      // Inside zone
            {0, -1, -2, 1, 0, 1, 0, 2},        // Power
            {0, -1, 1, 0, 0.5, -0.5, 0, 2},    // Outside zone
            {-0.5, -2, -1, 2, 0.5, 0.5, 1, 2}, // Draw
            {0, -1, 1, 0, 1, -1, -0.5, 1},     // Read option
            {0, -2, -1, 0, 0, 0, 0, 1},        // QB sneak
            {0, 1, 1, 1.5, -2, -1, 1, 1},      // Quick pass
            {0, 0, 1, 2, -1, -1, 1, 1},        // Screen
            {0, 1, 0, -1, 1, -1, 0.5, 1},      // Crossing routes
            {0, 1, 1, 0, 0, 1, -1, -1},        // Tight end seam
            {0, 2, 2, -2, -1, 0.5, 0.5, -2},   // Play action
            {0, 1, 2, -1, 1, 0, -2, -2},       // Deep shot
    };

    final OffenseCall offense;
    final DefenseCall defense;
    /** Points for the offense (below zero: for the defense), with scheme fit and habits counted. */
    final double edge;

    CallMatchup(OffenseCall offense, DefenseCall defense, double edge) {
        this.offense = offense;
        this.defense = defense;
        this.edge = edge;
    }

    static double table(OffenseCall offense, DefenseCall defense) {
        return offense.isSpecial() ? 0 : TABLE[offense.ordinal()][defense.ordinal()];
    }

    double stuffChance(double usual) {
        if (offense == null) return usual;
        return Math.max(0.02, Math.min(0.40, usual + offense.stuff - EDGE_STUFF * edge));
    }

    double runYards() {
        return offense == null ? 0 : offense.yards + EDGE_YARDS * edge;
    }

    /** Added to the chance of breaking a tackle on a run. */
    double breakTackle() {
        return EDGE_BREAK * edge;
    }

    double runBreakaway() {
        return offense == null ? 1 : offense.breakaway * defense.runBreakaway;
    }

    double passBreakaway() {
        return offense == null ? 1 : Math.max(0, offense.breakaway * defense.passBreakaway * (1 + 0.1 * edge));
    }

    int pressure() {
        return offense == null ? 0 : (int) Math.round(offense.pressure + defense.pressure - EDGE_PRESSURE * edge);
    }

    double completion() {
        return offense == null ? 1 : offense.completion * (1 + EDGE_COMPLETION * edge);
    }

    double depth() {
        return offense == null ? 1 : offense.depth * (1 + EDGE_DEPTH * edge);
    }

    /** On the chance the quarterback takes off: man coverage turns its back on him, a quick throw is gone too soon. */
    double scramble() {
        if (offense == null) return 1;
        double early = offense == OffenseCall.QUICK_PASS || offense == OffenseCall.SCREEN ? 0.3 : 1;
        return early * switch (defense) {
            case PRESS_MAN -> 1.5;
            case PASS_BLITZ -> 1.2;
            case COVER_2 -> 0.8;
            default -> 1;
        };
    }

    double picks() {
        return offense == null ? 1 : offense.picks * Math.max(0.4, 1 - EDGE_PICKS * edge);
    }
}
