package simulation;

import java.util.ArrayList;
import java.util.List;

import positions.Player;

/** How many players each position brings back next season against the number it needs. */
public final class RosterOutlook {

    public record Need(String position, int returning, int minimum) {
        public int missing() {
            return Math.max(0, minimum - returning);
        }
    }

    private RosterOutlook() {}

    /** Every position, the thinnest first. */
    public static List<Need> of(Team team) {
        List<Need> out = new ArrayList<>();
        for (String pos : Team.RECRUIT_POSITIONS) {
            int back = 0;
            for (Player p : team.getPositionList(pos)) {
                if (returns(p)) back++;
            }
            out.add(new Need(pos, back, RosterRules.minForPosition(pos)));
        }
        out.sort((a, b) -> Integer.compare(b.missing(), a.missing()));
        return out;
    }

    public static int returning(Team team) {
        int back = 0;
        for (Player p : team.getAllPlayers()) {
            if (returns(p)) back++;
        }
        return back;
    }

    /** Seniors are done, except one redshirting this year. */
    private static boolean returns(Player p) {
        return !p.isTransfer && (p.year < 4 || p.isRedshirt || p.isMedicalRS);
    }
}
