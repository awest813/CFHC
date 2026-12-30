package simulation;

import java.util.List;

/**
 * What the coach can call with the ball. A call shapes the engine's ordinary run or pass; how well it
 * does against the defense's call is {@link CallMatchup}'s table. The numbers are balanced by
 * simulation (see docs/play-calling-3d-plan.md): measure again after changing one.
 */
public enum OffenseCall {
    INSIDE_ZONE("Inside zone", "The steady run between the tackles", Type.RUN, 0, 0.2, 1, 0, 1, 1, 1),
    POWER("Power", "Few losses, few long runs", Type.RUN, -0.03, 0, 0.7, 0, 1, 1, 1),
    OUTSIDE_ZONE("Outside zone", "Boom or bust to the edge", Type.RUN, 0.04, 0.5, 1.5, 0, 1, 1, 1),
    DRAW("Draw", "Looks like a pass. Hurts a blitz", Type.RUN, 0.01, 0.3, 1.1, 0, 1, 1, 1),
    READ_OPTION("Read option", "Your quarterback may keep it", Type.RUN, 0.01, 0.3, 1.2, 0, 1, 1, 1),
    QB_SNEAK("QB sneak", "One to three yards, no more", Type.RUN, 0, 0, 0, 0, 1, 1, 1),
    QUICK_PASS("Quick pass", "Short and safe, out before the rush", Type.PASS, 0, 0, 0.8, -14, 1.15, 0.65, 0.7),
    SCREEN("Screen", "A throw to the back. Hurts a blitz", Type.PASS, 0, 0, 1, -14, 1.18, 0.75, 1),
    CROSSERS("Crossing routes", "The all-round pass. Rubs beat man", Type.PASS, 0, 0, 1, 0, 1, 1, 1),
    TE_SEAM("Tight end seam", "Up the middle, between the safeties", Type.PASS, 0, 0, 1, 2, 0.95, 1.1, 1),
    PLAY_ACTION("Play action", "Fake the run. Bad into a blitz or man", Type.PASS, 0, 0, 1.1, 5, 0.95, 1.2, 1),
    DEEP_SHOT("Deep shot", "Big gains, more picks and sacks", Type.PASS, 0, 0, 1.3, 8, 0.72, 1.75, 1.35),
    PUNT("Punt", "Give it up and pin them back", Type.SPECIAL, 0, 0, 1, 0, 1, 1, 1),
    FIELD_GOAL("Field goal", "Three points if it is good", Type.SPECIAL, 0, 0, 1, 0, 1, 1, 1),
    KNEEL("Kneel", "Burn the clock", Type.SPECIAL, 0, 0, 1, 0, 1, 1, 1);

    enum Type { RUN, PASS, SPECIAL }

    private final String label;
    private final String hint;
    final Type type;
    /** Runs: added to the chance of a stuff, and to the yards of the rest. */
    final double stuff;
    final double yards;
    /** Times the chance of breaking into the open field. */
    final double breakaway;
    /** Passes: added to the rush, then times the completion score, the depth and the interception chance. */
    final int pressure;
    final double completion;
    final double depth;
    final double picks;

    OffenseCall(String label, String hint, Type type, double stuff, double yards, double breakaway,
                int pressure, double completion, double depth, double picks) {
        this.label = label;
        this.hint = hint;
        this.type = type;
        this.stuff = stuff;
        this.yards = yards;
        this.breakaway = breakaway;
        this.pressure = pressure;
        this.completion = completion;
        this.depth = depth;
        this.picks = picks;
    }

    public String label() {
        return label;
    }

    public String hint() {
        return hint;
    }

    public boolean isRun() {
        return type == Type.RUN;
    }

    public boolean isPass() {
        return type == Type.PASS;
    }

    /** A kick or a kneel, not a play from the playbook. */
    public boolean isSpecial() {
        return type == Type.SPECIAL;
    }

    /** Whether a scheme (by {@link PlaybookOffense} number) is built around this call. */
    public boolean suits(int book) {
        return book >= 0 && book < BOOKS.size() && BOOKS.get(book).contains(this);
    }

    /** Three calls for each offensive scheme, in {@link PlaybookOffense} order. */
    private static final List<List<OffenseCall>> BOOKS = List.of(
            List.of(POWER, TE_SEAM, PLAY_ACTION),        // Multiple Pro
            List.of(INSIDE_ZONE, POWER, PLAY_ACTION),    // Power Spread
            List.of(QUICK_PASS, SCREEN, DRAW),           // Quick Game
            List.of(CROSSERS, DEEP_SHOT, SCREEN),        // Air Raid
            List.of(READ_OPTION, OUTSIDE_ZONE, INSIDE_ZONE), // Zone Read
            List.of(QUICK_PASS, READ_OPTION, CROSSERS)); // Spread RPO
}
