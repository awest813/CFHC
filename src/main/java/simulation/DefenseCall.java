package simulation;

import java.util.List;

/** What the coach can call without the ball. {@link CallMatchup} says what each is good against. */
public enum DefenseCall {
    BASE("Base", "Sound against everything, great against nothing", 0, 1, 1),
    STACK_BOX("Stack the box", "Stops the run. Open to play action", 0, 1, 1.15),
    RUN_BLITZ("Run blitz", "Stops runs cold or gives up a long one", 4, 1.5, 1.1),
    PASS_BLITZ("Pass blitz", "Rushes the passer. Open to screens", 14, 1.2, 1.1),
    PRESS_MAN("Press man", "No quick throws. Open to crossers", 2, 1.1, 1.15),
    COVER_2("Cover 2", "Crowds short throws. Open deep middle", 0, 1, 0.9),
    QUARTERS("Quarters", "No long passes. Soft underneath", 0, 0.9, 0.7),
    PREVENT("Prevent", "Nothing deep. Everything short is open", -10, 0.6, 0.3);

    private final String label;
    private final String hint;
    /** Added to the pass rush. */
    final int pressure;
    /** Times the chance of a run, and of a catch, breaking into the open field. */
    final double runBreakaway;
    final double passBreakaway;

    DefenseCall(String label, String hint, int pressure, double runBreakaway, double passBreakaway) {
        this.label = label;
        this.hint = hint;
        this.pressure = pressure;
        this.runBreakaway = runBreakaway;
        this.passBreakaway = passBreakaway;
    }

    public String label() {
        return label;
    }

    public String hint() {
        return hint;
    }

    /** Whether a scheme (by {@link PlaybookDefense} number) is built around this call. */
    public boolean suits(int book) {
        return book >= 0 && book < BOOKS.size() && BOOKS.get(book).contains(this);
    }

    /** Two calls for each defensive scheme, in {@link PlaybookDefense} order. */
    private static final List<List<DefenseCall>> BOOKS = List.of(
            List.of(BASE, PASS_BLITZ),       // Multiple 4-2-5
            List.of(STACK_BOX, RUN_BLITZ),   // Bear Front
            List.of(PASS_BLITZ, PRESS_MAN),  // Zero Pressure
            List.of(COVER_2, PREVENT),       // Tampa 2
            List.of(QUARTERS, PRESS_MAN));   // Cover 3 Match
}
