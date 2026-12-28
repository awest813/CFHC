package simulation;

import java.util.ArrayList;
import java.util.List;

import staff.DC;
import staff.OC;
import staff.Staff;

/** The user's coordinator jobs: which are up, who applies, and the hire. Both platforms draw this. */
public final class StaffSearch {

    public static final int CONTRACT_YEARS = 3;

    public enum Side {
        OFFENSE("Offensive Coordinator", "offense"),
        DEFENSE("Defensive Coordinator", "defense");

        private final String title;
        private final String unit;

        Side(String title, String unit) {
            this.title = title;
            this.unit = unit;
        }

        public String title() {
            return title;
        }

        Staff on(Team t) {
            return this == OFFENSE ? t.getOC() : t.getDC();
        }
    }

    /**
     * @param rating  his side of the ball; on game day it counts twice as much as the head coach's
     * @param scheme  the scheme he runs
     * @param fits    whether that is the head coach's scheme too
     * @param background where he comes from
     */
    public record Candidate(Staff coach, boolean current, int age, int rating, String scheme, boolean fits, String background) {
        public String name() {
            return coach.name;
        }
    }

    private StaffSearch() {
    }

    /** The jobs to settle this offseason: open ones and contracts that are up. */
    public static List<Side> due(Team team) {
        List<Side> out = new ArrayList<>();
        for (Side side : Side.values()) {
            Staff c = side.on(team);
            if (c == null || c.contractYear >= c.contractLength) out.add(side);
        }
        return out;
    }

    /** The coordinator in the job first, then the applicants, best rated first. Asking again brings new names. */
    public static List<Candidate> candidates(League league, Team team, Side side) {
        List<Candidate> out = new ArrayList<>();
        Staff now = side.on(team);
        if (now != null) out.add(candidate(team, side, now, true));
        for (Staff c : side == Side.OFFENSE ? league.getOCList(team.getHeadCoach()) : league.getDCList(team.getHeadCoach())) {
            out.add(candidate(team, side, c, false));
        }
        return out;
    }

    private static Candidate candidate(Team team, Side side, Staff c, boolean current) {
        boolean offense = side == Side.OFFENSE;
        int scheme = offense ? c.offStrat : c.defStrat;
        String name = offense ? PlaybookOffense.forIndex(scheme).getStratName() : PlaybookDefense.forIndex(scheme).getStratName();
        String background = current ? "Your coordinator"
                : League.hasHeadCoachingRecord(c) ? "Former head coach, " + c.getWins() + "-" + c.getLosses()
                : c.year > 0 ? c.year + (c.year == 1 ? " season" : " seasons") + " as a coordinator" : "First coordinator job";
        return new Candidate(c, current, c.age, offense ? c.ratOff : c.ratDef, name,
                scheme == (offense ? team.getHeadCoach().offStrat : team.getHeadCoach().defStrat), background);
    }

    /** Gives {@code pick} the job for {@link #CONTRACT_YEARS} years: a new deal for the current man, or a hire. */
    public static void choose(League league, Team team, Side side, Candidate pick) {
        if (!pick.current()) {
            league.releaseCoordinator(side.on(team), team);
            if (side == Side.OFFENSE) team.setOC(new OC(pick.coach(), team));
            else team.setDC(new DC(pick.coach(), team));
            league.removeCoachFreeAgent(pick.coach());
            String abbr = side == Side.OFFENSE ? "Off" : "Def";
            league.addNewsHeadline(team.getName() + " adds new " + abbr + " Coord " + pick.name());
            league.addNewsStory(league.currentWeek, abbr + " Coord Change: " + team.getName() + ">After an extensive search for a new coordinator, "
                    + team.getName() + " has hired " + pick.name() + " to lead the " + side.unit + ".");
        }
        renew(side.on(team));
    }

    /** Keeps everyone whose contract is up; an empty job goes to the best applicant. */
    public static void settle(League league, Team team) {
        for (Side side : due(team)) {
            choose(league, team, side, candidates(league, team, side).get(0));
        }
    }

    private static void renew(Staff c) {
        c.contractLength = CONTRACT_YEARS;
        c.contractYear = 0;
        c.baselinePrestige = 0;
    }
}
