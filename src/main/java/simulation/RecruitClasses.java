package simulation;

import java.util.ArrayList;
import java.util.List;

import comparator.CompTeamRecruitClass;
import positions.Player;

/** The nation's freshman classes, the strongest first. */
public final class RecruitClasses {

    /** @param best the highest rated freshman, kickers aside; null without one */
    public record Row(int rank, Team team, int score, int signed, Player best) {
        /** "18 freshmen, best QB Sam Hill 74". */
        public String about() {
            return signed + (signed == 1 ? " freshman" : " freshmen")
                    + (best == null ? "" : ", best " + best.position + " " + best.name + " " + best.ratOvr);
        }
    }

    private RecruitClasses() {
    }

    public static List<Row> of(League league) {
        List<Team> teams = new ArrayList<>(league.getTeamList());
        teams.sort(new CompTeamRecruitClass());
        List<Row> rows = new ArrayList<>();
        for (Team t : teams) {
            int signed = 0;
            Player best = null;
            for (Player p : t.getAllPlayers()) {
                if (p.year != 1 || p.wasRedshirt) continue;
                signed++;
                if (!p.position.equals("K") && (best == null || p.ratOvr > best.ratOvr)) best = p;
            }
            rows.add(new Row(rows.size() + 1, t, Math.round(t.getRecruitingClassRat()), signed, best));
        }
        return rows;
    }
}
