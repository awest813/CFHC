package simulation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import positions.Player;

/**
 * Redshirts: a player sits out the season, keeps his year of eligibility and still develops. Each player can do it once.
 * The coach decides before Week 1.
 */
public final class Redshirts {

    public static final int LIMIT = 10;

    /**
     * @param detail  where he stands at his position
     * @param advice  "Good candidate", "Needed" or ""
     * @param blocked why he cannot redshirt, or null
     */
    public record Candidate(Player player, String detail, String advice, String blocked) {
    }

    private Redshirts() {
    }

    public static boolean isOpen(League league) {
        return SeasonFlowOrder.isRedshirtWindow(league.currentWeek);
    }

    /** "Fr, potential 88". */
    public static String about(Player p) {
        return DepthChart.about(p);
    }

    /** The players sitting out this season. */
    public static List<Player> redshirting(Team team) {
        List<Player> out = new ArrayList<>();
        for (Player p : team.getAllPlayers()) if (p.isRedshirt && !p.isTransfer) out.add(p);
        return out;
    }

    /** Everyone who could, the ones with least to lose by it first. */
    public static List<Candidate> candidates(Team team) {
        List<Candidate> out = new ArrayList<>();
        for (Player p : team.getAllPlayers()) {
            if (p.isRedshirt || p.wasRedshirt || p.isMedicalRS || p.isTransfer) continue;
            int place = place(team, p);
            int playing = team.playingAt(Team.recruitPositionIndex(p.position));
            String detail = DepthChart.about(p) + " \u00b7 " + AwardText.ordinal(place) + " of " + available(team, p.position) + " "
                    + DepthChart.title(p.position).toLowerCase(java.util.Locale.ROOT);
            String advice = place <= playing ? "Would play" : p.year <= 2 ? "Good candidate" : "";
            out.add(new Candidate(p, detail, advice, blocked(team, p)));
        }
        out.sort(Comparator.comparing((Candidate c) -> !c.advice().equals("Good candidate"))
                .thenComparing(c -> c.advice().equals("Would play"))
                .thenComparingInt(c -> c.player().year)
                .thenComparing(c -> -c.player().ratOvr));
        return out;
    }

    /** Why he cannot redshirt now, or null. */
    public static String blocked(Team team, Player p) {
        if (!isOpen(team.league)) return "Redshirts are decided before Week 1.";
        if (p.wasRedshirt || p.isMedicalRS) return "He has already used his redshirt year.";
        if (p.isTransfer) return "He already sits out after his transfer.";
        if (redshirting(team).size() >= LIMIT) return "You already have " + LIMIT + " redshirts.";
        if (!p.isRedshirt && available(team, p.position) <= team.playingAt(Team.recruitPositionIndex(p.position))) {
            return "You need him: nobody else is left at his position.";
        }
        return null;
    }

    /** Redshirts him, or takes it back. */
    public static boolean set(Team team, Player p, boolean redshirt) {
        if (redshirt == p.isRedshirt || !isOpen(team.league) || redshirt && blocked(team, p) != null) return false;
        p.isRedshirt = redshirt;
        team.sortByPosition(p);
        return true;
    }

    /** "4 of 10 redshirts used." */
    public static String summary(Team team) {
        return redshirting(team).size() + " of " + LIMIT + " redshirts used."
                + (isOpen(team.league) ? " The window closes when Week 1 kicks off." : " They are decided before Week 1.");
    }

    /** CPU staffs sit their weakest freshmen; the better the coach judges talent, the more he can spare. */
    static void chooseCpu(Team team) {
        int max = team.HC.ratTalent / 9;
        List<Player> freshmen = new ArrayList<>();
        for (Player p : team.getAllPlayers()) if (p.year == 1 && !p.wasRedshirt) freshmen.add(p);
        freshmen.sort(new comparator.CompPlayer());
        int used = 0;
        for (Player p : freshmen) {
            if (used >= max) break;
            List<? extends Player> group = team.getPositionList(p.position);
            if (group.indexOf(p) > 1.5 * team.startersAt(Team.recruitPositionIndex(p.position))) {
                p.isRedshirt = true;
                used++;
            }
        }
    }

    private static int place(Team team, Player p) {
        int place = 1;
        for (Player q : team.getPositionList(p.position)) {
            if (q == p) break;
            if (!q.isRedshirt && !q.isTransfer) place++;
        }
        return place;
    }

    private static int available(Team team, String position) {
        int n = 0;
        for (Player q : team.getPositionList(position)) if (!q.isRedshirt && !q.isTransfer) n++;
        return n;
    }
}
