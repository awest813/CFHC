package simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import positions.Player;

/** What the injury report shows for one team, shared by Android and desktop. */
public final class InjuryReportView {
    private final Team team;

    public InjuryReportView(Team team) {
        this.team = team;
    }

    /** Everyone with an injury: the ones the coach can decide on first, then by rating. */
    public List<Player> players() {
        List<Player> out = new ArrayList<>();
        if (team == null) return out;
        for (Player p : team.getAllPlayers()) {
            if (p.injury != null) out.add(p);
        }
        out.sort((a, b) -> {
            boolean ca = Injuries.canPlayHurt(a);
            boolean cb = Injuries.canPlayHurt(b);
            if (ca != cb) return ca ? -1 : 1;
            return Integer.compare(b.ratOvr, a.ratOvr);
        });
        return out;
    }

    /** "5 hurt, 2 can play". */
    public String summary() {
        int hurt = 0;
        int can = 0;
        for (Player p : players()) {
            hurt++;
            if (Injuries.canPlayHurt(p)) can++;
        }
        return hurt == 0 ? "Nobody is hurt" : hurt + " hurt" + (can == 0 ? "" : ", " + can + " can play");
    }

    /** "Out 3 weeks", "Can play hurt" or "Playing hurt". */
    public static String status(Player p) {
        if (Injuries.isPlayingHurt(p)) return "Playing hurt";
        if (Injuries.canPlayHurt(p)) return "Can play hurt";
        if (p.isMedicalRS) return "Medical redshirt";
        return p.injury.isSeasonEnding() ? "Out for season" : "Out " + AwardText.count(p.injury.getDuration(), "week");
    }

    public static String injury(Player p) {
        return p.injury.getDescription();
    }

    /** What the prompt says about a player. */
    public String details(Player p) {
        StringBuilder sb = new StringBuilder();
        sb.append(p.getYrStr()).append("  \u00b7  ").append(p.ratOvr).append(" OVR\n");
        sb.append(p.injury.getDescription()).append(", ").append(timeLeft(p)).append("\n\n");
        if (Injuries.canPlayHurt(p)) {
            sb.append("Rating if he plays: ").append(Injuries.ratingHurt(p)).append("\n");
            Player next = replacement(p);
            if (next != null) {
                sb.append("In his place: ").append(next.name).append(", ").append(next.ratOvr).append(" OVR\n");
            }
            sb.append("Chance he makes it worse: ").append(riskPercent(p)).append("%\n\n");
        }
        return sb.append(note(p)).toString();
    }

    /** One sentence on whether he can play. */
    public String note(Player p) {
        if (Injuries.isPlayingHurt(p)) return "He will play this week, at a lower rating, and might make it worse.";
        if (Injuries.canPlayHurt(p)) return "He sits unless you ask him to play.";
        if (p.isMedicalRS) return "He keeps his year of eligibility.";
        if (p.injury.isSeasonEnding()) return "He will be back next season.";
        if (p.injury.area() == Injury.Area.HEAD) return "Doctors will not clear him to play with a concussion.";
        if (p.isSuspended) return "He is also suspended.";
        return "He can play hurt once he is within " + Injuries.MAX_WEEKS_TO_PLAY + " weeks of healthy.";
    }

    /** Label for the button, or null when there is nothing to decide. */
    public String action(Player p) {
        if (Injuries.isPlayingHurt(p)) return "Sit Him Down";
        return Injuries.canPlayHurt(p) ? "Play Him Hurt" : null;
    }

    /** Does what {@link #action} says. */
    public boolean toggle(Player p) {
        return Injuries.setPlaying(p, !Injuries.isPlayingHurt(p));
    }

    public static int riskPercent(Player p) {
        return (int) Math.round(100 * Injuries.aggravationRisk(p));
    }

    private static String timeLeft(Player p) {
        return p.injury.isSeasonEnding() ? "out for the season"
                : AwardText.count(p.injury.getDuration(), "week").toLowerCase(Locale.ROOT) + " left";
    }

    /** The healthy player who starts if he sits, or null when he would not start anyway. */
    private Player replacement(Player p) {
        List<Player> healthy = new ArrayList<>();
        for (Player q : team.getPositionList(p.position)) {
            if (q != p && Game.canPlay(q) && !q.isRedshirt && !q.isTransfer) healthy.add(q);
        }
        healthy.sort((a, b) -> Integer.compare(b.ratOvr, a.ratOvr));
        int starters = team.startersAt(Team.recruitPositionIndex(p.position));
        return healthy.size() < starters ? null : healthy.get(starters - 1);
    }
}
