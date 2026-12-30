package simulation;

/**
 * An offensive scheme. The numbers are balanced by measurement: with books handed
 * out at random across simulated leagues, each wins 48-52% of its games. Measure again
 * (and refill {@link SchemeMatchup}'s tables) after changing a number. Only
 * the pass/run weights, potentials and protections, and passUsage reach the game;
 * runUsage is not used.
 */
public class PlaybookOffense {

    public Team team;
    private int runPref;
    private int runProtection;
    private int runPotential;
    private int runUsage;
    private int passPref;
    private int passProtection;
    private int passPotential;
    private int passUsage;
    public final int numPlaybooks = 6;


    private String stratName;
    private String stratDescription;
    /** 0-based position in the book list (Team.playbook*Num, staff *Strat); -1 for a custom book. */
    private int index = -1;

    /** The book at a 0-based index, as Team and the staff scheme fields number them. */
    public static PlaybookOffense forIndex(int index) {
        return new PlaybookOffense(index + 1);
    }

    public PlaybookOffense(String name, String descrip, int rPref, int rProtection, int rPotential, int rUsage, int pPref, int pProtection, int pPotential, int pUsage) {
        stratName = name;
        stratDescription = descrip;
        runPref = rPref;  //Run Frequency  Based on runPref / (runPref+passPref)
        runProtection = rProtection; //Block Bonus
        runPotential = rPotential; //RB Hole opening bonus
        runUsage = rUsage; //Use TE to Block
        passPref = pPref;  //Pass Frequency
        passProtection = pProtection; //Block Bonus + accuracy
        passPotential = pPotential; //Big Play Potential
        passUsage = pUsage; //use TE more often in passing
    }

    /**
     * Playbook number {@code playbook}, 1-6. Anything else is the balanced
     * default (Multiple Pro); it used to be a random book, so a team built with a
     * placeholder (or a caller passing a 0-based index) played a random scheme.
     */
    public PlaybookOffense(int playbook) {
        if (playbook < 1 || playbook > 6) playbook = 1;
        index = playbook - 1;

        if (playbook == 1) playBook1();
        else if (playbook == 2) playBook2();
        else if (playbook == 3) playBook3();
        else if (playbook == 4) playBook4();
        else if (playbook == 5) playBook5();
        else if (playbook == 6) playBook6();
        else playBook1();
    }

    public void playBook1() {
        stratName = "Multiple Pro";
        stratDescription = "A bit of everything, half runs and half passes. No defense has an easy answer to it.";
        runPref = 1;
        runProtection = 0;
        runPotential = 0;
        runUsage = 1;
        passPref = 1;
        passProtection = 0;
        passPotential = 1;
        passUsage = 1;
    }

    public void playBook2() {
        stratName = "Power Spread";
        stratDescription = "Run the ball behind strong blocking, then fake the run and throw.";
        runPref = 2;
        runProtection = 1;
        runPotential = 0;
        runUsage = 1;
        passPref = 1;
        passProtection = 2;
        passPotential = 1;
        passUsage = 0;
    }

    public void playBook3() {
        stratName = "Quick Game";
        stratDescription = "Short, safe passes that keep the chains moving. The ball is out before the rush arrives.";
        runPref = 2;
        runProtection = 0;
        runPotential = 1;
        runUsage = 0;
        passPref = 3;
        passProtection = 2;
        passPotential = 0;
        passUsage = 1;
    }

    public void playBook4() {
        stratName = "Air Raid";
        stratDescription = "Spread the receivers wide and throw most of the time. Big plays, but the quarterback gets hit.";
        runPref = 1;
        runProtection = -2;
        runPotential = 1;
        runUsage = 0;
        passPref = 2;
        passProtection = -2;
        passPotential = 1;
        passUsage = 1;
    }

    public void playBook5() {
        stratName = "Zone Read";
        stratDescription = "The quarterback reads one defender, then hands off or keeps it. A fast quarterback helps.";
        runPref = 3;
        runProtection = 0;
        runPotential = 1;
        runUsage = 1;
        passPref = 2;
        passProtection = -1;
        passPotential = 0;
        passUsage = 0;
    }

    public void playBook6() {
        stratName = "Spread RPO";
        stratDescription = "One play, two choices: the quarterback hands off or throws, whichever is open. Passes more than it runs.";
        runPref = 2;
        runProtection = -1;
        runPotential = 1;
        runUsage = 1;
        passPref = 3;
        passProtection = -1;
        passPotential = 0;
        passUsage = 1;
    }


    public int getIndex() {
        return index;
    }

    /** Zone Read and Spread RPO: the quarterback is a ball carrier (Game gives him designed runs). */
    public boolean featuresQbRuns() {
        return index == 4 || index == 5;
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

    public int getRunProtection() {
        return runProtection;
    }

    public int getRunPotential() {
        return runPotential;
    }

    public int getRunUsage() {
        return runUsage;
    }

    public int getPassPref() {
        return passPref;
    }

    public int getPassProtection() {
        return passProtection;
    }

    public int getPassPotential() {
        return passPotential;
    }

    public int getPassUsage() {
        return passUsage;
    }

}
