package simulation;

/**
 * A defensive scheme, balanced like {@link PlaybookOffense}: each wins 49-52% of its games. runSpy and passSpy are not used by the game.
 */
public class PlaybookDefense {
    public Team team;
    private int runPref;
    private int runStop;
    private int runCoverage;
    private int runSpy;
    private int passPref;
    private int passRush;
    private int passCoverage;
    private int passSpy;
    public final int numPlaybooks = 5;

    private String stratName;
    private String stratDescription;
    /** 0-based position in the book list (Team.playbook*Num, staff *Strat); -1 for a custom book. */
    private int index = -1;

    /** The book at a 0-based index, as Team and the staff scheme fields number them. */
    public static PlaybookDefense forIndex(int index) {
        return new PlaybookDefense(index + 1);
    }

    public PlaybookDefense(String name, String descrip, int rPref, int rProtection, int rPotential, int rUsage, int pPref, int pProtection, int pPotential, int pUsage) {
        stratName = name;
        stratDescription = descrip;
        runPref = rPref;
        runStop = rProtection; //Run Stop at Line Bonus
        runCoverage = rPotential; //Big Run Stop Bonus
        runSpy = rUsage; //Use LB/S to man cover RB
        passPref = pPref;
        passRush = pProtection; //Pass Rush Bonus
        passCoverage = pPotential; //Cover Deep
        passSpy = pUsage; //Use LB/S to Blitz
    }

    /**
     * Playbook number {@code playbook}, 1-5. Anything else is the balanced
     * default (Multiple 4-2-5); it used to be a random book, so a team built with a
     * placeholder (or a caller passing a 0-based index) played a random scheme.
     */
    public PlaybookDefense(int playbook) {
        if (playbook < 1 || playbook > 5) playbook = 1;
        index = playbook - 1;

        if (playbook == 1) playBook1();
        else if (playbook == 2) playBook2();
        else if (playbook == 3) playBook3();
        else if (playbook == 4) playBook4();
        else if (playbook == 5) playBook5();
        else playBook1();
    }

    public void playBook1() {
        stratName = "Multiple 4-2-5";
        stratDescription = "Five defensive backs, ready for the run or the pass. No offense has an easy answer to it.";
        runPref = 1;
        runStop = -1;
        runCoverage = 0;
        runSpy = 1;
        passPref = 1;
        passRush = 0;
        passCoverage = 0;
        passSpy = 1;
    }

    public void playBook2() {
        stratName = "Bear Front";
        stratDescription = "Crowd the line of scrimmage to shut down the run. Leaves room to throw.";
        runPref = 2;
        runStop = 1;
        runCoverage = 2;
        runSpy = 1;
        passPref = 1;
        passRush = 0;
        passCoverage = -1;
        passSpy = 0;
    }

    public void playBook3() {
        stratName = "Zero Pressure";
        stratDescription = "Send extra rushers and leave no one deep. Stops runs and hurries throws, but one miss is a big play.";
        runPref = 1;
        runStop = 0;
        runCoverage = 1;
        runSpy = 1;
        passPref = 1;
        passRush = 1;
        passCoverage = -2;
        passSpy = 1;
    }

    public void playBook4() {
        stratName = "Tampa 2";
        stratDescription = "Two safeties stay deep and the rest guard the short throws. Gives up some yards on the ground.";
        runPref = 2;
        runStop = -1;
        runCoverage = 0;
        runSpy = 1;
        passPref = 3;
        passRush = 0;
        passCoverage = 1;
        passSpy = 0;
    }

    public void playBook5() {
        stratName = "Cover 3 Match";
        stratDescription = "Take away the pass first, above all the long one. A good running team can gash it.";
        runPref = 3;
        runStop = -1;
        runCoverage = -2;
        runSpy = 1;
        passPref = 3;
        passRush = -1;
        passCoverage = 2;
        passSpy = 1;
    }

    public int getIndex() {
        return index;
    }

    public String getStratName() {
        return stratName;
    }

    public String getStratDescription() {
        return stratDescription;
    }

    public int getRunPref() {
        return runPref;
    }

    public int getRunStop() {
        return runStop;
    }

    public int getRunCoverage() {
        return runCoverage;
    }

    public int getRunSpy() {
        return runSpy;
    }

    public int getPassPref() {
        return passPref;
    }

    public int getPassRush() {
        return passRush;
    }

    public int getPassCoverage() {
        return passCoverage;
    }

    public int getPassSpy() {
        return passSpy;
    }

}
