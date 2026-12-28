package simulation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import comparator.CompPlayer;
import positions.Player;

/**
 * Who plays at each position. A team lists its players best first; once a coach has moved somebody, that position
 * keeps his order ({@link Player#depthRank}) through injuries, suspensions and progress until the season ends.
 * Players who cannot play always stand behind those who can.
 */
public final class DepthChart {

    public enum Role {STARTER, ROTATION, RESERVE, OUT}

    /**
     * @param lead   what stands in front of his name: his place, or why he has none
     * @param detail his class and ratings, or how long he is out
     */
    public record Slot(Player player, Role role, String lead, String detail) {
    }

    /** @param ordered whether the coach has set this position himself */
    public record Unit(String position, String title, String summary, boolean ordered, List<Slot> slots) {
    }

    private static final String[] TITLES = {"Quarterbacks", "Running backs", "Wide receivers", "Tight ends", "Offensive linemen",
            "Kickers", "Defensive linemen", "Linebackers", "Cornerbacks", "Safeties"};

    private static final Comparator<Player> ORDER = Comparator.<Player>comparingInt(p -> group(p))
            .thenComparing((a, b) -> a.depthRank > 0 && b.depthRank > 0 ? Integer.compare(a.depthRank, b.depthRank)
                    : a.depthRank > 0 ? -1 : b.depthRank > 0 ? 1 : 0)
            .thenComparing(new CompPlayer());

    private DepthChart() {
    }

    private static int group(Player p) {
        return p.isInjured ? 4 : p.isRedshirt ? 3 : p.isTransfer ? 2 : p.isSuspended ? 1 : 0;
    }

    static boolean isAvailable(Player p) {
        return group(p) == 0;
    }

    static void sort(List<? extends Player> group) {
        group.sort(ORDER);
    }

    // ---- the page -------------------------------------------------------------

    /** Every position, offense first. */
    public static List<Unit> of(Team team) {
        List<Unit> units = new ArrayList<>();
        for (int i = 0; i < Team.RECRUIT_POSITIONS.length; i++) units.add(unit(team, i));
        return units;
    }

    private static Unit unit(Team team, int index) {
        String position = Team.RECRUIT_POSITIONS[index];
        int starters = team.startersAt(index);
        int playing = team.playingAt(index);
        List<Slot> slots = new ArrayList<>();
        List<Slot> out = new ArrayList<>();
        boolean ordered = false;
        for (Player p : team.getPositionList(position)) {
            if (p.depthRank > 0) ordered = true;
            if (isAvailable(p)) {
                int place = slots.size() + 1;
                Role role = place <= starters ? Role.STARTER : place <= playing ? Role.ROTATION : Role.RESERVE;
                String hurt = p.injury != null ? "Playing hurt. " : "";
                slots.add(new Slot(p, role, String.valueOf(place), hurt + about(p) + " \u00b7 " + ratings(p)));
            } else {
                out.add(new Slot(p, Role.OUT, p.isInjured ? "Hurt" : p.isRedshirt ? "RS" : p.isTransfer ? "Tr" : "Susp", why(p)));
            }
        }
        String summary = AwardText.count(starters, "starter")
                + (playing > starters ? ", " + (playing - starters) + " more in the rotation" : "");
        slots.addAll(out);
        return new Unit(position, TITLES[index], summary, ordered, slots);
    }

    /** "Quarterbacks". */
    public static String title(String position) {
        return TITLES[Team.recruitPositionIndex(position)];
    }

    private static String why(Player p) {
        if (p.isInjured && p.injury != null) return InjuryReportView.injury(p) + ", " + InjuryReportView.timeLeft(p);
        if (p.isRedshirt) return about(p) + " \u00b7 Redshirting this season";
        if (p.isTransfer) return about(p) + " \u00b7 Sits out a year after his transfer";
        return "Suspended for " + AwardText.count(Math.max(1, p.weeksSuspended), "week");
    }

    /** "Fr, potential 88". */
    static String about(Player p) {
        String potential = p.potentialText();
        return potential.isEmpty() ? p.getYrStr() : p.getYrStr() + ", " + potential;
    }

    /** "Pass strength 93, accuracy 80, evasion 72, speed 75". */
    static String ratings(Player p) {
        String[] parts = p.getPlayerRatings().split(",");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i + 1 < parts.length; i += 2) {
            String name = parts[i].trim().toLowerCase(java.util.Locale.ROOT);
            String shared = parts[0].toLowerCase(java.util.Locale.ROOT).split(" ")[0] + " ";
            if (i > 0 && name.startsWith(shared)) name = name.substring(shared.length());
            if (sb.length() == 0) name = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            else sb.append(", ");
            sb.append(name).append(' ').append(parts[i + 1].trim());
        }
        return sb.toString();
    }

    // ---- the coach's changes --------------------------------------------------

    /** Whether he has an available player ahead of him. */
    public static boolean canMoveUp(Team team, Player p) {
        return isAvailable(p) && ahead(team, p) != null;
    }

    /** Puts him one place higher. */
    public static boolean moveUp(Team team, Player p) {
        Player other = canMoveUp(team, p) ? ahead(team, p) : null;
        if (other == null) return false;
        List<? extends Player> group = team.getPositionList(p.position);
        fix(group);
        int rank = p.depthRank;
        p.depthRank = other.depthRank;
        other.depthRank = rank;
        sort(group);
        return true;
    }

    /** Back to best rating first. */
    public static void reset(Team team, String position) {
        List<? extends Player> group = team.getPositionList(position);
        for (Player p : group) p.depthRank = 0;
        sort(group);
    }

    static void resetAll(Team team) {
        for (String position : Team.RECRUIT_POSITIONS) reset(team, position);
    }

    private static Player ahead(Team team, Player p) {
        Player last = null;
        for (Player q : team.getPositionList(p.position)) {
            if (q == p) return last;
            if (isAvailable(q)) last = q;
        }
        return null;
    }

    /** Writes the order down before its first change. A player who is out keeps the place his rating gives him. */
    private static void fix(List<? extends Player> group) {
        List<Player> order = new ArrayList<>();
        for (Player p : group) if (isAvailable(p)) order.add(p);
        for (Player p : group) {
            if (isAvailable(p)) continue;
            int at = 0;
            while (at < order.size() && (p.depthRank > 0 && order.get(at).depthRank > 0
                    ? order.get(at).depthRank < p.depthRank : order.get(at).ratOvr >= p.ratOvr)) at++;
            order.add(at, p);
        }
        for (int i = 0; i < order.size(); i++) order.get(i).depthRank = i + 1;
    }

    // ---- saves ----------------------------------------------------------------

    /** Everyone the coach has placed, in his order. */
    static List<Player> placed(Team team) {
        List<Player> out = new ArrayList<>();
        for (Player p : team.getAllPlayers()) if (p.depthRank > 0) out.add(p);
        out.sort(Comparator.comparingInt((Player p) -> Team.recruitPositionIndex(p.position)).thenComparingInt(p -> p.depthRank));
        return out;
    }

    static void place(List<Player> saved) {
        int rank = 0;
        for (Player p : saved) p.depthRank = ++rank; // only compared within a position
    }
}
