package simulation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import positions.Player;

/**
 * The pro draft: a projection of this year's seniors until the season's players leave,
 * then the draft itself. Draft Night's news and both apps' draft pages read the same picks.
 */
public final class DraftBoard {

    static final int ROUNDS = 7;
    private static final String[] CLUBS = {"New England", "Buffalo", "New York Jets", "Miami", "Pittsburgh", "Baltimore",
            "Cincinnati", "Cleveland", "Jacksonville", "Indianapolis", "Houston", "Tennessee", "Kansas City", "Las Vegas",
            "Denver", "Los Angeles Chargers", "New York Giants", "Philadelphia", "Dallas", "Washington", "Minnesota",
            "Chicago", "Green Bay", "Detroit", "New Orleans", "Carolina", "Tampa Bay", "Atlanta", "Seattle",
            "Los Angeles Rams", "San Francisco", "Arizona"};

    /** @param number his place in the round, from 1 */
    public record Pick(int round, int number, Player player, String club) {
        /** "RB, Alabama, rated 91". */
        public String about() {
            return player.position + (player.team == null ? "" : ", " + player.team.getName()) + ", rated " + player.ratOvr;
        }
    }

    /** @param where "Round 2, Dallas", "Undrafted", "To Alabama" or "In the transfer portal" */
    public record Departure(Player player, String where) {
    }

    private DraftBoard() {
    }

    /** Whether this year's players have left, so the picks are final. */
    public static boolean isOver(League league) {
        for (Team t : league.getTeamList()) if (!t.getPlayersLeaving().isEmpty()) return true;
        return false;
    }

    public static String title(League league) {
        return isOver(league) ? "Pro draft" : "Mock draft";
    }

    public static String subtitle(League league) {
        return isOver(league) ? "Every pick of this year's draft." : "This year's seniors. Younger stars can still declare.";
    }

    public static List<Pick> picks(League league) {
        boolean over = isOver(league);
        List<Player> pool = new ArrayList<>();
        for (Team t : league.getTeamList()) {
            if (over) {
                pool.addAll(t.getPlayersLeaving());
            } else {
                for (Player p : t.getAllPlayers()) if (p.year >= 4 && !p.isRedshirt && !p.isMedicalRS) pool.add(p);
            }
        }
        Map<Player, Double> value = values(pool);
        pool.sort(Comparator.comparingDouble((Player p) -> -value.get(p))
                .thenComparing(p -> p.name).thenComparing(p -> p.team == null ? "" : p.team.getName()));
        // The clubs' order belongs to the season, from a stream of its own: reading a page draws nothing from the league's.
        List<String> clubs = new ArrayList<>(List.of(CLUBS));
        SimRandom.onSideStream(0x4D4F434BL ^ league.getYear(), () -> {
            SimRandom.shuffle(clubs);
            return null;
        });
        List<Pick> picks = new ArrayList<>();
        for (int i = 0; i < Math.min(pool.size(), ROUNDS * clubs.size()); i++) {
            int number = i % clubs.size();
            picks.add(new Pick(i / clubs.size() + 1, number + 1, pool.get(i), clubs.get(number)));
        }
        return picks;
    }

    /** About how many players of each position the clubs take; together seven rounds. */
    private static final Map<String, Integer> TAKEN = Map.of("QB", 12, "RB", 19, "WR", 33, "TE", 14, "OL", 40, "K", 2,
            "DL", 42, "LB", 28, "CB", 22, "S", 12);

    /**
     * How far each prospect stands above the last one the clubs would take at his position.
     * Positions are rated on different scales, so ratings alone would fill a round with quarterbacks.
     */
    private static Map<Player, Double> values(List<Player> pool) {
        Map<Player, Double> value = new IdentityHashMap<>();
        for (Map.Entry<String, Integer> e : TAKEN.entrySet()) {
            List<Player> group = new ArrayList<>();
            for (Player p : pool) if (p.position.equals(e.getKey())) group.add(p);
            if (group.isEmpty()) continue;
            group.sort(Comparator.comparingDouble(DraftBoard::grade).reversed());
            double last = grade(group.get(Math.min(e.getValue(), group.size()) - 1));
            double weight = e.getKey().equals("QB") ? 1.3 : e.getKey().equals("K") ? 0.5 : 1;
            for (Player p : group) value.put(p, (grade(p) - last) * weight);
        }
        return value;
    }

    /** His rating first; then room to grow, what kind of player he is, and whether he started. */
    static double grade(Player p) {
        return p.ratOvr + 0.1 * (p.ratPot - 70) + 0.04 * (p.character + p.ratIntelligence + p.ratDurability - 225)
                + 0.15 * Math.min(12, p.getGamesStarted());
    }

    /** Who left {@code team} after the season and where they went, the best first. */
    public static List<Departure> departures(Team team, League league) {
        Map<Player, Pick> picked = new IdentityHashMap<>();
        for (Pick pick : picks(league)) picked.put(pick.player(), pick);
        List<Departure> out = new ArrayList<>();
        for (Player p : team.getPlayersLeaving()) {
            Pick pick = picked.get(p);
            out.add(new Departure(p, pick == null ? "Undrafted" : "Round " + pick.round() + ", " + pick.club()));
        }
        for (Player p : team.getTransferringPlayers()) {
            out.add(new Departure(p, p.team == null || p.team == team ? "In the transfer portal" : "To " + p.team.getName()));
        }
        Collections.sort(out, Comparator.comparingInt((Departure d) -> -d.player().ratOvr));
        return out;
    }
}
