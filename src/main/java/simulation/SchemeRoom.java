package simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The schemes a team can run, with what each does and what it is worth against the next opponent. */
public final class SchemeRoom {

    /** {@code tone} is 1 for a strength, -1 for a weakness. */
    public record Trait(String text, int tone) {
    }

    /**
     * @param staff   how the staff knows it, coloured by {@code tone}
     * @param worth   points a game against the next opponent's book, staff fit included; NaN with no opponent
     * @param current the book the team runs now
     */
    public record Option(int index, String name, String plan, List<Trait> traits, String staff, Team.SchemeFitTone tone,
                         double worth, boolean current) {
        /** "+2.4 pts", or empty without an opponent. */
        public String worthText() {
            return Double.isNaN(worth) ? "" : points(worth);
        }

        public int worthTone() {
            return Double.isNaN(worth) || Math.abs(worth) < 0.5 ? 0 : worth > 0 ? 1 : -1;
        }
    }

    private final Team team;
    private final Team opponent;

    public SchemeRoom(Team team) {
        this(team, nextOpponent(team));
    }

    public SchemeRoom(Team team, Team opponent) {
        this.team = team;
        this.opponent = opponent;
    }

    static Team nextOpponent(Team team) {
        for (Game g : team.getGameSchedule()) {
            if (!g.hasPlayed && !g.isByeWeek()) return g.homeTeam == team ? g.awayTeam : g.homeTeam;
        }
        return null;
    }

    /** What the figures on the options mean. */
    public String against(boolean offense) {
        if (opponent == null) return "No game left to plan for. A new scheme carries into next season.";
        String book = offense ? opponent.getPlaybookDefense().getStratName() : opponent.getPlaybookOffense().getStratName();
        return opponent.getName() + " runs " + book + ". Points are what each scheme is worth a game against it, your staff included.";
    }

    public List<Option> options(boolean offense) {
        List<Option> out = new ArrayList<>();
        int now = offense ? team.getPlaybookOffNum() : team.getPlaybookDefNum();
        int count = offense ? Team.OFFENSE_PLAYBOOKS : Team.DEFENSE_PLAYBOOKS;
        for (int i = 0; i < count; i++) {
            double worth = opponent == null ? Double.NaN
                    : SchemeMatchup.worth(team, offense, i, offense ? opponent.getPlaybookDefNum() : opponent.getPlaybookOffNum());
            out.add(new Option(i, offense ? PlaybookOffense.forIndex(i).getStratName() : PlaybookDefense.forIndex(i).getStratName(),
                    offense ? PlaybookOffense.forIndex(i).getStratDescription() : PlaybookDefense.forIndex(i).getStratDescription(),
                    offense ? traits(PlaybookOffense.forIndex(i)) : traits(PlaybookDefense.forIndex(i)),
                    team.schemeFitNote(offense, i), team.schemeFitTone(offense, i), worth, i == now));
        }
        return out;
    }

    public void choose(boolean offense, int index) {
        if (offense) team.setPlaybookOffNum(index);
        else team.setPlaybookDefNum(index);
    }

    /** The best answer to the next opponent and what it gains over the current book; null when the current book is as good. */
    public Option better(boolean offense) {
        if (opponent == null) return null;
        List<Option> all = options(offense);
        Option now = all.get(offense ? team.getPlaybookOffNum() : team.getPlaybookDefNum());
        Option best = all.get(SchemeMatchup.best(team, offense, offense ? opponent.getPlaybookDefNum() : opponent.getPlaybookOffNum()));
        return best.worth() > now.worth() ? best : null;
    }

    static String points(double worth) {
        return String.format(Locale.US, "%s%.1f pts", worth >= 0.05 ? "+" : worth <= -0.05 ? "\u2212" : "", Math.abs(worth));
    }

    private static List<Trait> traits(PlaybookOffense b) {
        List<Trait> out = new ArrayList<>();
        out.add(new Trait(b.getRunPref() > b.getPassPref() ? "Runs first" : b.getRunPref() < b.getPassPref() ? "Throws first" : "Balanced calls", 0));
        trait(out, "run blocking", b.getRunProtection());
        trait(out, "big runs", b.getRunPotential());
        trait(out, "pass protection", b.getPassProtection());
        trait(out, "deep passes", b.getPassPotential());
        if (b.featuresQbRuns()) out.add(new Trait("Needs a running QB", 0));
        return out;
    }

    private static List<Trait> traits(PlaybookDefense b) {
        List<Trait> out = new ArrayList<>();
        out.add(new Trait(b.getRunPref() > b.getPassPref() ? "Plays the run" : b.getRunPref() < b.getPassPref() ? "Plays the pass" : "Balanced calls", 0));
        trait(out, "run stopping", b.getRunStop());
        trait(out, "stopping big runs", b.getRunCoverage());
        trait(out, "pass rush", b.getPassRush());
        trait(out, "coverage", b.getPassCoverage());
        return out;
    }

    private static void trait(List<Trait> out, String what, int value) {
        if (value == 0) return;
        String how = value >= 2 ? "Very good " : value > 0 ? "Good " : value <= -2 ? "Poor " : "Weak ";
        out.add(new Trait(how + what, Integer.signum(value)));
    }
}
