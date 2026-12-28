package recruiting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import simulation.AwardText;
import simulation.DepthChart;
import simulation.RosterRules;

/**
 * The recruiting board as both apps show it: the prospects to list, one prospect's
 * scouting report, what the roster needs and the class so far.
 *
 * <p>Star grades are public. A player's exact ratings and his potential show only
 * once he has been scouted ({@link RecruitingSessionData#scoutPlayer}).
 */
public final class RecruitingBoard {

    public enum Order {
        BEST("Best first"), CHEAPEST("Lowest price"), DEADLINE("Deciding soonest");

        public final String label;

        Order(String label) {
            this.label = label;
        }
    }

    /** Where a prospect stands: free to sign whenever, wanted by a rival, wanted and about to decide, or gone. */
    public enum State { OPEN, CONTESTED, DECIDING, COMMITTED }

    /**
     * @param status what to know about him in a few words, "" when nobody else is after him
     * @param canSign whether the budget and the roster allow it now
     */
    public record Row(RecruitingPlayerRecord recruit, String status, State state, boolean scouted, boolean canSign) {
    }

    /**
     * @param stars 1 to 5, 0 while unknown
     * @param exact the number scouting found, 0 when there is only a grade
     */
    public record Grade(String name, int stars, int exact) {
    }

    /**
     * @param line    "QB, TX, 6'2", 210 lbs"
     * @param status  where he stands, in a sentence; "" when nobody else is after him
     * @param overall 0 until he is scouted
     * @param fit     how he fits the roster
     * @param blocked why he cannot sign, or null
     */
    public record Report(RecruitingPlayerRecord recruit, String line, String status, State state, int overall,
                         List<Grade> ratings, List<Grade> traits, String fit, boolean scouted, int scoutCost,
                         String blocked) {
        public boolean canScout() {
            return !scouted && state != State.COMMITTED;
        }
    }

    /**
     * @param needed players still short of the minimum; negative counts those beyond it
     * @param best   "Sam Hill 84", or "" for an empty position
     */
    public record Need(String position, String title, int have, int needed, String best) {
        /** "2 more", "Set" or "3 extra". */
        public String text() {
            return needed > 0 ? needed + " more" : needed == 0 ? "Set" : -needed + " extra";
        }
    }

    private static final String[] POSITIONS = {"QB", "RB", "WR", "TE", "OL", "K", "DL", "LB", "CB", "S"};
    /** What each position's four ratings are, in the order of the record. */
    private static final String[][] RATINGS = {
            {"Pass strength", "Pass accuracy", "Evasion", "Speed"},
            {"Speed", "Evasion", "Power", "Catching"},
            {"Speed", "Catching", "Evasion", "Jumping"},
            {"Run blocking", "Catching", "Evasion", "Speed"},
            {"Run blocking", "Pass blocking", "Strength", "Vision"},
            {"Kick power", "Accuracy", "Pressure", "Form"},
            {"Run stopping", "Tackling", "Pass rush", "Strength"},
            {"Tackling", "Run stopping", "Coverage", "Speed"},
            {"Coverage", "Speed", "Tackling", "Jumping"},
            {"Tackling", "Coverage", "Speed", "Run stopping"}};
    private static final String[] REGIONS = {"West", "Midwest", "Central", "East", "South"};
    /** The best prospects listed first off; kickers have a page of their own. */
    private static final int TOP = 50;

    private final RecruitingSessionData session;

    public RecruitingBoard(RecruitingSessionData session) {
        this.session = session;
    }

    // ---- lists --------------------------------------------------------------------

    /** The lists to choose from, always as many and in the same order; {@link #rows} takes the index. */
    public List<String> lists() {
        List<String> out = new ArrayList<>();
        out.add("Top " + TOP);
        out.add("Everyone");
        out.add("Positions you need");
        for (Need n : needs()) {
            out.add(n.title() + (n.needed() > 0 ? " (need " + n.needed() + ")" : ""));
        }
        for (String region : REGIONS) out.add("From the " + region);
        out.add("Scouted");
        return out;
    }

    /** One list's prospects; those committed elsewhere come last. */
    public List<Row> rows(int list, Order order, boolean onlySignable) {
        List<RecruitingPlayerRecord> found = new ArrayList<>();
        Predicate<RecruitingPlayerRecord> wanted = test(list);
        for (RecruitingPlayerRecord r : session.availAll) if (wanted.test(r)) found.add(r);
        found.sort(openFirst(new CompRecruitScoutGrade()));
        if (list == 0 && found.size() > TOP) found = new ArrayList<>(found.subList(0, TOP));
        if (order == Order.CHEAPEST) {
            found.sort(openFirst(Comparator.comparingInt(RecruitingPlayerRecord::cost)));
        } else if (order == Order.DEADLINE) {
            found.sort(openFirst(Comparator.comparingInt(this::deadline)));
        }
        List<Row> out = new ArrayList<>();
        for (RecruitingPlayerRecord r : found) {
            boolean canSign = session.signingBlockReason(r) == null;
            if (canSign || !onlySignable) {
                out.add(new Row(r, shortStatus(r), state(r), session.isScouted(r), canSign));
            }
        }
        return out;
    }

    private Predicate<RecruitingPlayerRecord> test(int list) {
        int position = list - 3;
        int region = position - POSITIONS.length;
        if (list == 0) return r -> !r.position().equals("K");
        if (list == 1) return r -> true;
        if (list == 2) {
            List<String> thin = new ArrayList<>();
            for (Need n : needs()) if (n.needed() > 0) thin.add(n.position());
            return r -> thin.contains(r.position());
        }
        if (position >= 0 && position < POSITIONS.length) return r -> r.position().equals(POSITIONS[position]);
        if (region >= 0 && region < REGIONS.length) return r -> r.regionBucket() == region;
        return session::isScouted;
    }

    private Comparator<RecruitingPlayerRecord> openFirst(Comparator<RecruitingPlayerRecord> order) {
        return Comparator.comparing((RecruitingPlayerRecord r) -> session.isCommittedElsewhere(r)).thenComparing(order);
    }

    private int deadline(RecruitingPlayerRecord r) {
        int left = session.signingsUntilDecision(r);
        return left < 0 ? Integer.MAX_VALUE : left;
    }

    // ---- one prospect ---------------------------------------------------------------

    public State state(RecruitingPlayerRecord r) {
        if (session.isCommittedElsewhere(r)) return State.COMMITTED;
        int left = session.signingsUntilDecision(r);
        return left < 0 ? State.OPEN : left == 1 ? State.DECIDING : State.CONTESTED;
    }

    private String shortStatus(RecruitingPlayerRecord r) {
        return switch (state(r)) {
            case OPEN -> "";
            case COMMITTED -> "Committed to " + session.committedTo(r);
            case DECIDING -> session.rivalFor(r) + ", decides next";
            case CONTESTED -> session.rivalFor(r) + ", " + session.signingsUntilDecision(r) + " signings left";
        };
    }

    private String status(RecruitingPlayerRecord r) {
        return switch (state(r)) {
            case OPEN -> "";
            case COMMITTED -> "Committed to " + session.committedTo(r) + ".";
            case DECIDING -> session.rivalFor(r) + " wants him too. Sign him next or he goes there.";
            case CONTESTED -> session.rivalFor(r) + " wants him too. He goes there after your next "
                    + session.signingsUntilDecision(r) + " signings.";
        };
    }

    public Report report(RecruitingPlayerRecord r) {
        boolean scouted = session.isScouted(r);
        List<Grade> ratings = new ArrayList<>();
        int at = java.util.Arrays.asList(POSITIONS).indexOf(r.position());
        String[] values = {r.rat1(), r.rat2(), r.rat3(), r.rat4()};
        for (int i = 0; at >= 0 && i < values.length; i++) {
            int value = number(values[i]);
            ratings.add(new Grade(RATINGS[at][i], stars(value), scouted ? value : 0));
        }
        List<Grade> traits = new ArrayList<>();
        traits.add(new Grade("Potential", scouted ? stars(r.potential()) : 0, 0));
        traits.add(new Grade("Football IQ", stars(r.intelligence()), 0));
        traits.add(new Grade("Character", stars(r.character()), 0));
        traits.add(new Grade("Durability", stars(r.durability()), 0));
        return new Report(r, line(r), status(r), state(r), scouted ? r.recruitOverall() : 0, ratings, traits,
                fit(r, scouted), scouted, session.scoutCost(r), session.signingBlockReason(r));
    }

    /** "QB, TX, 6'2", 210 lbs". */
    public static String line(RecruitingPlayerRecord r) {
        return r.position() + ", " + state(r.regionCode()) + ", " + r.heightInches() / 12 + "'" + r.heightInches() % 12 + "\", "
                + r.weightPounds() + " lbs";
    }

    private String fit(RecruitingPlayerRecord r, boolean scouted) {
        List<RecruitingPlayerRecord> mates = session.teamAt(r.position());
        String many = DepthChart.title(r.position()).toLowerCase(java.util.Locale.ROOT);
        int need = RosterRules.minForPosition(r.position()) - mates.size();
        String fit = "You have " + mates.size() + " " + many + (need > 0 ? " and need " + need + " more." : ".");
        if (!scouted || mates.isEmpty()) return fit;
        int better = 0;
        for (RecruitingPlayerRecord mate : mates) if (mate.currentOverall() >= r.recruitOverall()) better++;
        return fit + (better == 0 ? " He would be the best of them."
                : " He would rank " + AwardText.ordinal(better + 1) + " of " + (mates.size() + 1) + ".");
    }

    // ---- the class --------------------------------------------------------------------

    public List<Need> needs() {
        List<Need> out = new ArrayList<>();
        for (String pos : POSITIONS) {
            List<RecruitingPlayerRecord> have = session.teamAt(pos);
            out.add(new Need(pos, DepthChart.title(pos), have.size(), RosterRules.minForPosition(pos) - have.size(),
                    have.isEmpty() ? "" : have.get(0).name() + " " + have.get(0).currentOverall()));
        }
        return out;
    }

    /** "QB 1, OL 2", or "" when no position is short. */
    public String shortPositions() {
        StringBuilder sb = new StringBuilder();
        for (Need n : needs()) {
            if (n.needed() <= 0) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(n.position()).append(' ').append(n.needed());
        }
        return sb.toString();
    }

    public int spotsLeft() {
        return Math.max(0, RosterRules.MAX_PLAYERS - session.projectedRosterSize());
    }

    /** "5 signed, 3.4 stars on average", or "Nobody signed yet". */
    public String classLine() {
        List<RecruitingPlayerRecord> signed = session.playersRecruited;
        if (signed.isEmpty()) return "Nobody signed yet";
        int stars = 0;
        for (RecruitingPlayerRecord r : signed) stars += r.stars();
        return signed.size() + " signed, " + String.format(java.util.Locale.ROOT, "%.1f", stars / (double) signed.size())
                + " stars on average";
    }

    /** "448 of 1,020 prospects committed early. You have lost 2 to rivals.", or "" when nobody competes. */
    public String competitionLine() {
        if (!session.isSharedPool()) return "";
        int lost = session.lostToRivals().size();
        return String.format(java.util.Locale.ROOT, "%,d of %,d prospects committed early.",
                session.poolCommittedAtOpen(), session.poolSize())
                + (lost == 0 ? "" : " You have lost " + lost + " to rivals since.");
    }

    // ---- questions and notices -----------------------------------------------------------

    public String signQuestion(RecruitingPlayerRecord r) {
        int spots = spotsLeft() - 1;
        return "Sign " + r.name() + ", a " + r.stars() + "-star " + r.position() + ", for $" + r.cost()
                + "? You will have $" + (session.recruitingBudget - r.cost()) + " and " + spots
                + (spots == 1 ? " roster spot left." : " roster spots left.");
    }

    public String finishQuestion() {
        int n = session.playersRecruited.size();
        String thin = shortPositions();
        return (n == 0 ? "You have signed nobody." : "You signed " + n + (n == 1 ? " player." : " players."))
                + " $" + session.recruitingBudget + " goes unspent."
                + (thin.isEmpty() ? "" : " Walk-ons will fill the thin positions: " + thin + ".")
                + (session.isSharedPool() ? " Prospects still open sign elsewhere." : "");
    }

    /** Who went to a rival on the last signing: "QB Sam Hill (Alabama) and WR Jo Lee (Auburn) signed elsewhere."; null for nobody. */
    public String lostNotice() {
        List<RecruitingPlayerRecord> gone = new ArrayList<>(session.lastDecisions());
        if (gone.isEmpty()) return null;
        // The ones he looked at first, then the best; a kicker is rarely the news.
        gone.sort(Comparator.comparing((RecruitingPlayerRecord r) -> !session.isScouted(r))
                .thenComparing(r -> r.position().equals("K")).thenComparing(new CompRecruitScoutGrade()));
        StringBuilder sb = new StringBuilder();
        int shown = Math.min(3, gone.size());
        for (int i = 0; i < shown; i++) {
            RecruitingPlayerRecord r = gone.get(i);
            if (i > 0) sb.append(i == gone.size() - 1 ? " and " : ", ");
            sb.append(r.position()).append(' ').append(r.name()).append(" (").append(session.committedTo(r)).append(')');
        }
        if (gone.size() > shown) sb.append(" and ").append(gone.size() - shown).append(" more");
        return sb.append(" signed elsewhere.").toString();
    }

    // ---- words ----------------------------------------------------------------------------

    static int stars(int rating) {
        return rating <= 0 ? 0 : rating > 84 ? 5 : rating > 78 ? 4 : rating > 68 ? 3 : rating > 58 ? 2 : 1;
    }

    private static int number(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String state(int region) {
        return positions.Player.stateName(region);
    }
}
