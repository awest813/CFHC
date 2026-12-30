package simulation;

import positions.Player;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The user's play calls in one game: what can be called now, what was called, and what the other
 * staff calls against it. Get it with {@link Game#callSheet()}, then for each snap {@link #advance}
 * to the next one that needs a call, {@link #call} and {@link Game#playNext}.
 *
 * <p>No call ("coach's pick") leaves the snap to the engine, exactly as in a simulated game. The
 * opposing staff never sees the call, only what the user has called before: it leans towards what
 * beats his habits, and a call that keeps coming back loses its edge.
 */
public final class CallSheet {

    /** How fast the user's offense gets to the next snap while the clock runs. */
    public enum Tempo {
        NORMAL("Normal"), HURRY("Hurry up"), SLOW("Slow down");

        private final String label;

        Tempo(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Calls the other staff remembers. */
    private static final int MEMORY = 14;
    /** A call may come up this often in {@link #MEMORY} before they expect it. */
    private static final int FREE_OFFENSE = 4;
    private static final int FREE_DEFENSE = 4;
    /** Edge lost for each time beyond that. */
    private static final double STALE = 0.2;
    /** Edge for a call the scheme is built around, and lost by an option with the wrong one. */
    private static final double FIT = 0.8;
    /** How strongly the other staff leans to what beats the user's habits. */
    private static final double READ = 0.5;

    private final Game game;
    private final Team team;
    private final Deque<OffenseCall> offenseHabits = new ArrayDeque<>();
    private final Deque<DefenseCall> defenseHabits = new ArrayDeque<>();
    private OffenseCall offense;
    private DefenseCall defense;
    private Tempo tempo = Tempo.NORMAL;

    CallSheet(Game game, Team team) {
        this.game = game;
        this.team = team;
    }

    public Team team() {
        return team;
    }

    /** Whether the user has the ball. */
    public boolean onOffense() {
        return game.gamePoss == (team == game.homeTeam);
    }

    /**
     * Plays whatever needs no call (the turnover after a failed fourth down, the second-half
     * kickoff, two-point overtimes) and returns whether a snap is waiting for one.
     */
    public boolean advance() {
        while (game.isUnderway() && !game.awaitsCall()) game.playNext();
        return game.isUnderway();
    }

    /** The call for the next snap; null leaves it to the staff. */
    public void call(OffenseCall call) {
        if (call != null && problem(call) != null) throw new IllegalArgumentException(problem(call));
        offense = call;
        defense = null;
    }

    /** The call for the next snap; null leaves it to the staff. */
    public void call(DefenseCall call) {
        defense = call;
        offense = null;
    }

    /** Why a call cannot be made now, or null when it can. */
    public String problem(OffenseCall call) {
        return switch (call) {
            case PUNT -> game.playingOT ? "No punts in overtime" : game.gameDown < 4 ? "Fourth down only" : null;
            case FIELD_GOAL -> game.fgChanceFromSpot(team) > 0 ? null : "Out of range";
            case KNEEL -> game.kneelMakesSense(team) ? null : "Only to run out the clock";
            default -> null;
        };
    }

    /** What there is to say about a call now: why not, how often they have seen it, that it suits the scheme. */
    public String note(OffenseCall call) {
        String problem = problem(call);
        if (problem != null) return problem;
        if (call == OffenseCall.FIELD_GOAL) {
            return 117 - game.gameYardLine + " yards, " + Math.round(100 * Math.min(1, game.fgChanceFromSpot(team))) + "%";
        }
        if (stale(call) > 0) return "They expect it";
        return call.suits(team.getPlaybookOffNum()) ? "Suits your scheme" : "";
    }

    public String note(DefenseCall call) {
        if (stale(call) > 0) return "They expect it";
        return call.suits(team.getPlaybookDefNum()) ? "Suits your scheme" : "";
    }

    /** "2nd and 6 at the CAL 34"; the last ten yards read "and goal". */
    public String situation() {
        return game.isUnderway() ? situation(game.gameDown, game.gameYardsNeed, game.gameYardLine, game.gamePoss) : "Final";
    }

    /** Where the ball is, in yards from the home team's goal line. */
    public int ballOn() {
        return fromHome(game.gameYardLine);
    }

    /** Where a first down (or the goal line) is, measured the same way. */
    public int lineToGain() {
        return fromHome(Math.min(100, game.gameYardLine + game.gameYardsNeed));
    }

    public boolean homeBall() {
        return game.gamePoss;
    }

    private int fromHome(int spot) {
        return game.gamePoss ? spot : 100 - spot;
    }

    /** "8:21 Q3". */
    public String clock() {
        return game.isUnderway() ? game.peekClock() : "";
    }

    /** The same for a play already run; empty for a kick that has no down. */
    public String situation(PlayRecord p) {
        return p.down() == 0 ? "" : situation(p.down(), p.toGo(), p.ballSpot(), p.homeBall());
    }

    private String situation(int down, int toGo, int spot, boolean homeBall) {
        String[] downs = {"", "1st", "2nd", "3rd", "4th"};
        return downs[Math.max(0, Math.min(4, down))] + " and " + (spot + toGo >= 100 ? "goal" : String.valueOf(toGo)) + spotText(spot, homeBall);
    }

    private String spotText(int spot, boolean homeBall) {
        if (spot == 50) return " at midfield";
        Team side = (spot < 50) == homeBall ? game.homeTeam : game.awayTeam;
        return " at the " + side.getAbbr() + " " + Math.min(spot, 100 - spot);
    }

    /** What happened, without the down and clock the play-by-play puts in front of it. */
    public static String story(PlayRecord p) {
        String text = p.text().replaceAll("(?m)^\\s*\\[.*\\]\\s*$", "")
                .replaceAll("(\\d+:\\d\\d Q\\d|(TOP|BOT) OT\\d+) [^\\n]{2,12}? \\d and \\w+ at \\d+ yard line\\.\\s*", "")
                .replaceFirst("^\\s*(\\d+:\\d\\d Q\\d|(TOP|BOT) OT\\d+)\\s*", "");
        text = text.trim().replaceAll("\\s*\\n\\s*", " ");
        switch (p.kind()) {
            case EXTRA_POINT, TWO_POINT_PASS, TWO_POINT_RUN -> {
                // The log puts the touchdown before its try; it has had its own line.
                Player by = p.passer() != null ? p.passer() : p.carrier();
                int at = by == null ? -1 : text.lastIndexOf(by.name);
                if (at > 0) text = text.substring(at);
            }
            default -> { }
        }
        // A touchdown's line only says who scored.
        if (p.result() == PlayRecord.Result.FUMBLED && p.touchdown()) text = "FUMBLE! " + text;
        return text.replaceFirst(" and was tackled by .*?FUMBLE! .*?fumbled on the run\\.", ". FUMBLE!")
                .replaceAll("(\\d+:\\d\\d Q\\d|(TOP|BOT) OT\\d+) ", "");
    }

    /** "You: Power. Them: Stack the box. They were ready for it."; empty when nobody called the play. */
    public String verdict(PlayRecord p) {
        if (p.offenseCall() == null || p.defenseCall() == null) return "";
        boolean mine = p.homeBall() == (team == game.homeTeam);
        double good = mine ? p.edge() : -p.edge();
        String how = good >= 1 ? " Good call." : good <= -1 ? mine ? " They were ready for it." : " They had the answer." : "";
        return "You: " + (mine ? p.offenseCall().label() : p.defenseCall().label())
                + ". Them: " + (mine ? p.defenseCall().label() : p.offenseCall().label()) + "." + how;
    }

    public Tempo tempo() {
        return tempo;
    }

    public void setTempo(Tempo tempo) {
        this.tempo = tempo;
    }

    public int timeouts() {
        return game.timeoutsLeft(team);
    }

    /** Why a timeout would do nothing now, or null when it stops the clock. */
    public String timeoutProblem() {
        if (game.playingOT) return "No game clock in overtime";
        if (timeouts() == 0) return "None left";
        return game.timeoutSaves() < 5 ? "The clock is stopped" : null;
    }

    /** Stops the clock after the last snap, which gives back the time spent getting to the next one. */
    public void timeout() {
        if (timeoutProblem() == null) game.stopClock(team);
    }

    // Engine side ------------------------------------------------------------------------------

    boolean controls(Team offenseTeam) {
        return offenseTeam == team;
    }

    /** The user's call with the ball, for the snap now being played. */
    OffenseCall offenseCall() {
        return offense;
    }

    /** Tempo and calls are for one snap; the calls are gone after it, flag or no flag. */
    void snapped() {
        offense = null;
        defense = null;
    }

    /** The matchup for a run or pass about to be played: the user's call and the other staff's answer. */
    CallMatchup matchup(boolean run) {
        if (offense != null && !offense.isSpecial()) {
            DefenseCall answer = draw(defenseLeans());
            double edge = edge(offense, answer);
            remember(offenseHabits, offense);
            return new CallMatchup(offense, answer, edge);
        }
        if (defense != null) {
            OffenseCall answer = draw(offenseLeans(run));
            double edge = edge(answer, defense);
            remember(defenseHabits, defense);
            return new CallMatchup(answer, defense, edge);
        }
        return CallMatchup.NONE;
    }

    /** Points of edge for the side with the ball: the table, both schemes, and the user's habits. */
    double edge(OffenseCall o, DefenseCall d) {
        double schemes = onOffense() ? fit(o, team) - fit(d, opponent()) : fit(o, opponent()) - fit(d, team);
        return CallMatchup.table(o, d) + schemes + (onOffense() ? -stale(o) : stale(d));
    }

    /** How much more the other offense wants to throw, from how the user has been defending. */
    double passLean() {
        if (defense == null || defenseHabits.isEmpty()) return 0;
        double lean = 0;
        for (DefenseCall d : defenseHabits) {
            lean += switch (d) {
                case STACK_BOX, RUN_BLITZ -> 0.4;
                case QUARTERS, PREVENT -> -0.4;
                case COVER_2 -> -0.2;
                default -> 0;
            };
        }
        return lean / Math.max(6, defenseHabits.size());
    }

    private Team opponent() {
        return team == game.homeTeam ? game.awayTeam : game.homeTeam;
    }

    private static double fit(OffenseCall call, Team t) {
        if (call == OffenseCall.READ_OPTION && !t.getPlaybookOffense().featuresQbRuns()) return -FIT;
        return call.suits(t.getPlaybookOffNum()) ? FIT : 0;
    }

    private static double fit(DefenseCall call, Team t) {
        return call.suits(t.getPlaybookDefNum()) ? FIT : 0;
    }

    private double stale(OffenseCall call) {
        return STALE * Math.max(0, count(offenseHabits, call) - FREE_OFFENSE);
    }

    private double stale(DefenseCall call) {
        // There is nothing to expect from the defense they line up in anyway.
        return call == DefenseCall.BASE ? 0 : STALE * Math.max(0, count(defenseHabits, call) - FREE_DEFENSE);
    }

    private static int count(Deque<?> habits, Object call) {
        int n = 0;
        for (Object h : habits) if (h == call) n++;
        return n;
    }

    private static <T> void remember(Deque<T> habits, T call) {
        habits.addLast(call);
        if (habits.size() > MEMORY) habits.removeFirst();
    }

    /** The defense against the user: the down and distance, its own scheme, and his habits. */
    Map<DefenseCall, Double> defenseLeans() {
        int need = game.gameYardsNeed;
        int runs = 0;
        for (OffenseCall c : offenseHabits) if (c.isRun()) runs++;
        double usual = game.gameDown >= 3 ? Game.shortYardageRunChance(need, team.getPlaybookOffense())
                : need <= 3 ? 0.7 : need >= 9 && game.gameDown == 2 ? 0.45 : 0.55;
        // What he has called counts as much as the situation once they have seen enough of it.
        double seen = offenseHabits.size();
        double run = (usual * MEMORY + (seen == 0 ? 0 : runs / seen) * seen) / (MEMORY + seen);
        boolean desperate = !game.playingOT && game.gameTime < 60 && game.gameYardLine < 60 && margin() < 0;

        Map<DefenseCall, Double> weights = new EnumMap<>(DefenseCall.class);
        for (DefenseCall d : DefenseCall.values()) {
            double w = switch (d) {
                case BASE -> 2.5;
                case STACK_BOX -> 0.3 + 2.5 * run * run;
                case RUN_BLITZ -> 0.2 + 1.5 * run * run;
                case PASS_BLITZ -> 0.3 + 1.6 * (1 - run);
                case PRESS_MAN -> 0.5 + 0.9 * (1 - run);
                case COVER_2 -> 0.5 + 0.9 * (1 - run);
                case QUARTERS -> 0.2 + 1.3 * (1 - run) + (need >= 12 ? 1 : 0);
                case PREVENT -> desperate ? 6 : need >= 18 ? 0.6 : 0.02;
            };
            double read = 0;
            for (OffenseCall c : offenseHabits) read -= CallMatchup.table(c, d);
            weights.put(d, w * Math.exp(READ * read / (offenseHabits.size() + 4)) * (d.suits(opponent().getPlaybookDefNum()) ? 1.4 : 1));
        }
        return weights;
    }

    /** The offense against the user, once the engine has settled on a run or a pass. */
    Map<OffenseCall, Double> offenseLeans(boolean run) {
        int need = game.gameYardsNeed;
        boolean early = game.gameDown <= 2;
        boolean heave = !game.playingOT && game.gameTime <= 20;
        Map<OffenseCall, Double> weights = new EnumMap<>(OffenseCall.class);
        for (OffenseCall c : OffenseCall.values()) {
            if (c.isSpecial() || c.isRun() != run) continue;
            double w = switch (c) {
                case INSIDE_ZONE -> 3;
                case POWER -> need <= 2 ? 4 : 1.6;
                case OUTSIDE_ZONE -> 2;
                case DRAW -> need >= 7 && !early ? 3 : 0.6;
                case READ_OPTION -> opponent().getPlaybookOffense().featuresQbRuns() ? 2.5 : 0.1;
                case QB_SNEAK -> need <= 1 ? 2 : 0;
                case QUICK_PASS -> need <= 6 ? 3 : 1.6;
                case SCREEN -> 1.2;
                case CROSSERS -> 3;
                case TE_SEAM -> 1.4;
                case PLAY_ACTION -> early ? 1.6 : 0.3;
                default -> heave ? 30 : 1;
            };
            double read = 0;
            for (DefenseCall d : defenseHabits) read += CallMatchup.table(c, d);
            weights.put(c, w * Math.exp(READ * read / (defenseHabits.size() + 4)) * (c.suits(opponent().getPlaybookOffNum()) ? 1.4 : 1));
        }
        return weights;
    }

    private int margin() {
        return team == game.homeTeam ? game.homeScore - game.awayScore : game.awayScore - game.homeScore;
    }

    private static <T> T draw(Map<T, Double> weights) {
        double total = 0;
        for (double w : weights.values()) total += w;
        double at = SimRandom.nextDouble() * total;
        List<T> calls = new ArrayList<>(weights.keySet());
        for (T call : calls) {
            at -= weights.get(call);
            if (at < 0) return call;
        }
        return calls.get(0);
    }
}
