package simulation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The schemes a team can run: what each is, in plain words, and what it is worth against the next opponent. */
public final class SchemeRoom {

    public static final String POINTS_HELP =
            "Points are how far a scheme should move the final score your way, compared with an average one. "
                    + "They count the other team's scheme, your players and what your staff knows.";
    public static final String STAFF_PICKS = "Let the staff choose every week";

    /**
     * @param plan    what it does, for somebody who has never heard of it
     * @param profile how often it runs, and what it does well and badly against
     * @param why     where its points come from, and how the staff knows it
     * @param worth   points a game against the next opponent's book, players and staff included; NaN with no opponent
     * @param current the book the team runs now
     * @param pick    the one the staff would run this week
     */
    public record Option(int index, String name, String plan, String profile, String why,
                         double worth, boolean current, boolean pick) {
        /** "+2.4 pts", or empty without an opponent. */
        public String worthText() {
            return Double.isNaN(worth) ? "" : points(worth);
        }

        /** The points in words, so that no one has to read a number or a colour; empty without an opponent. */
        public String verdict() {
            return Double.isNaN(worth) ? "" : worth >= 3 ? "Great choice" : worth >= 1 ? "Good choice" : worth > -1 ? "Fair choice"
                    : worth > -3 ? "Poor choice" : "Bad choice";
        }

        public int worthTone() {
            return Double.isNaN(worth) || Math.abs(worth) < 1 ? 0 : worth > 0 ? 1 : -1;
        }
    }

    /** Points from which a matchup is worth naming. */
    private static final double CLEAR = 1;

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

    /** What the other side runs, and what that is. */
    public String against(boolean offense) {
        if (opponent == null) return "No game left to plan for. A new scheme carries into next season.";
        return opponent.getName() + (offense ? "'s defense runs " + opponent.getPlaybookDefense().getStratName() + ". " + opponent.getPlaybookDefense().getStratDescription()
                : "'s offense runs " + opponent.getPlaybookOffense().getStratName() + ". " + opponent.getPlaybookOffense().getStratDescription());
    }

    /** Every scheme in playbook order. */
    public List<Option> options(boolean offense) {
        List<Option> out = new ArrayList<>();
        int now = current(offense);
        int pick = opponent == null ? -1 : pick(offense);
        int count = offense ? Team.OFFENSE_PLAYBOOKS : Team.DEFENSE_PLAYBOOKS;
        for (int i = 0; i < count; i++) {
            double worth = opponent == null ? Double.NaN : SchemeMatchup.worth(team, offense, i, opposing(offense));
            out.add(new Option(i, name(offense, i),
                    offense ? PlaybookOffense.forIndex(i).getStratDescription() : PlaybookDefense.forIndex(i).getStratDescription(),
                    profile(offense, i), why(offense, i),
                    worth, i == now, i == pick));
        }
        return out;
    }

    /** Every scheme, the most useful this week first. */
    public List<Option> ranked(boolean offense) {
        List<Option> out = options(offense);
        if (opponent != null) out.sort(Comparator.comparingDouble(Option::worth).reversed());
        return out;
    }

    /** Runs a scheme the user picked himself, which takes the weekly choice back from the staff. */
    public void choose(boolean offense, int index) {
        if (team.league != null) team.league.staffPicksSchemes = false;
        run(offense, index);
    }

    private void run(boolean offense, int index) {
        if (offense) team.setPlaybookOffNum(index);
        else team.setPlaybookDefNum(index);
    }

    /** The best answer to the next opponent; null when the current book is as good. */
    public Option better(boolean offense) {
        if (opponent == null) return null;
        List<Option> all = options(offense);
        Option best = all.get(pick(offense));
        return best.worth() > all.get(current(offense)).worth() ? best : null;
    }

    /** What the staff would do this week, in a sentence for each side of the ball. */
    public String advice() {
        if (opponent == null) return "";
        return advice(true) + " " + advice(false);
    }

    private String advice(boolean offense) {
        String side = offense ? "On offense" : "On defense";
        Option better = better(offense);
        Option now = options(offense).get(current(offense));
        double gain = better == null ? 0 : better.worth() - now.worth();
        if (gain < 0.5) return side + ", stay with " + now.name() + ".";
        return side + ", switch to " + better.name() + ": it is worth " + points(gain).substring(1) + " more than " + now.name() + ".";
    }

    /** Runs the staff's pick on both sides, for this week and until somebody changes it. */
    public void useStaffPicks() {
        for (boolean offense : new boolean[]{true, false}) {
            Option better = better(offense);
            if (better != null) run(offense, better.index());
        }
    }

    /** Whether there is anything for {@link #useStaffPicks} to change. */
    public boolean staffWouldChange() {
        return better(true) != null || better(false) != null;
    }

    public boolean staffChooses() {
        return team.league != null && team.league.staffPicksSchemes;
    }

    /** Hands the weekly choice to the staff, or takes it back; the schemes of the moment stay when it is taken back. */
    public void setStaffChooses(boolean on) {
        team.league.staffPicksSchemes = on;
        if (on) useStaffPicks();
    }

    /** Before kickoff, and after each week so the pages show the next plan: the staff answers the opponent if that is its job. */
    static void staffPicks(Team team, Team opponent) {
        SchemeRoom room = new SchemeRoom(team, opponent);
        if (team.isUserControlled() && room.staffChooses()) room.useStaffPicks();
    }

    /** Shown at the start of a career beside a scheme worth a new coach's look, or "". */
    public String badge(boolean offense, int index) {
        if (index == SchemeMatchup.safest(offense)) return "Good first pick";
        double fit = SchemeMatchup.playerFit(team, offense, index);
        if (fit < 0.3) return "";
        for (int i = 0; i < Team.OFFENSE_PLAYBOOKS; i++) if (SchemeMatchup.playerFit(team, offense, i) > fit) return "";
        return "Suits your players";
    }

    static String points(double worth) {
        return String.format(Locale.US, "%s pts", signed(worth));
    }

    private static String signed(double worth) {
        return String.format(Locale.US, "%s%.1f", worth >= 0.05 ? "+" : worth <= -0.05 ? "\u2212" : "", Math.abs(worth));
    }

    private int current(boolean offense) {
        return offense ? team.getPlaybookOffNum() : team.getPlaybookDefNum();
    }

    private int opposing(boolean offense) {
        return offense ? opponent.getPlaybookDefNum() : opponent.getPlaybookOffNum();
    }

    private int pick(boolean offense) {
        return SchemeMatchup.best(team, offense, opposing(offense));
    }

    private static String name(boolean offense, int index) {
        return offense ? PlaybookOffense.forIndex(index).getStratName() : PlaybookDefense.forIndex(index).getStratName();
    }

    /** "Matchup +3.7, your staff -2.0 (new to you and your DC)." A part that changes nothing is left out. */
    private String why(boolean offense, int index) {
        List<String> parts = new ArrayList<>();
        if (opponent != null) parts.add("matchup " + signed(SchemeMatchup.matchup(offense, index, opposing(offense))));
        double players = SchemeMatchup.playerFit(team, offense, index);
        if (Math.abs(players) >= 0.05) parts.add("your players " + signed(players));
        double staff = SchemeMatchup.fitCost(team, offense, index);
        if (staff > 0) parts.add("your staff " + signed(-staff));
        String note = team.schemeFitNote(offense, index);
        if (parts.isEmpty()) return note + ".";
        String text = String.join(", ", parts);
        return Character.toUpperCase(text.charAt(0)) + text.substring(1) + ". " + note + ".";
    }

    /** "Runs on 65 of 100 plays. Beats Tampa 2 and Cover 3 Match. Struggles with Bear Front." */
    private static String profile(boolean offense, int index) {
        List<String> beats = new ArrayList<>();
        List<String> loses = new ArrayList<>();
        for (int i = 0; i < (offense ? Team.DEFENSE_PLAYBOOKS : Team.OFFENSE_PLAYBOOKS); i++) {
            double points = SchemeMatchup.matchup(offense, index, i);
            if (points >= CLEAR) beats.add(name(!offense, i));
            else if (points <= -CLEAR) loses.add(name(!offense, i));
        }
        StringBuilder out = new StringBuilder();
        if (offense) out.append("Runs on ").append(SchemeMatchup.runShare(index)).append(" of 100 plays.");
        sentence(out, "Beats ", beats);
        sentence(out, "Struggles with ", loses);
        return out.toString();
    }

    private static void sentence(StringBuilder out, String start, List<String> items) {
        if (items.isEmpty()) return;
        if (out.length() > 0) out.append(' ');
        out.append(start);
        for (int i = 0; i < items.size(); i++) out.append(i == 0 ? "" : i == items.size() - 1 ? " and " : ", ").append(items.get(i));
        out.append('.');
    }
}
