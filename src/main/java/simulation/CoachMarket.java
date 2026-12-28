package simulation;

import java.util.ArrayList;
import java.util.List;

import staff.DC;
import staff.HeadCoach;
import staff.OC;
import staff.Staff;

/**
 * Head coaching jobs: who CPU schools hire, and the offers the user gets.
 *
 * <p>Openings are filled from the most prestigious school down. Each school lists everyone who would take the
 * job (rising coaches elsewhere, coaches let go this year or earlier, its own coordinators) and hires the one
 * it rates highest. A coach hired away leaves an opening that is filled in turn.
 */
public final class CoachMarket {

    /** Length of a new head coach's first contract. */
    public static final int NEW_CONTRACT_YEARS = 6;
    private static final int[] EVEN = {1, 1, 1, 1};
    private static final int MAX_OFFERS = 6;
    /** Prestige difference that makes a job a step up or down. */
    private static final int STEP = 5;

    private CoachMarket() {
    }

    // ------------------------------------------------------------------ CPU hiring

    private enum Source { RISING, FIRED, UNEMPLOYED, IN_HOUSE }

    private record Applicant(Staff coach, Source source, double score) {
    }

    /** Fills every opening in {@code schools}, and those the hires leave behind. */
    static void fill(League league, List<Team> schools) {
        List<Team> open = new ArrayList<>();
        for (Team t : schools) {
            if (t.getHeadCoach() == null) open.add(t);
        }
        open.sort((a, b) -> Integer.compare(b.teamPrestige, a.teamPrestige));
        while (!open.isEmpty()) {
            Team school = open.remove(0);
            if (school.getHeadCoach() != null) continue;
            Applicant best = best(league, school);
            if (best == null || best.source() == Source.IN_HOUSE) {
                promote(league, school);
                continue;
            }
            Team left = hire(league, school, best);
            if (left != null) open.add(left);
        }
    }

    private static Applicant best(League league, Team school) {
        int needed = school.getMinCoachHireReq();
        Applicant best = null;
        for (Staff c : league.coachStarList) {
            if (!League.holdsPost(c) || c.team == school || c.user || !League.isRisingStarMove(c, school)) continue;
            best = better(best, needed, c, Source.RISING, 0);
        }
        for (Staff c : league.coachList) {
            if (c == null || c.user || !League.hasHeadCoachingRecord(c)) continue;
            if (c.team != null && c.team.getName().equals(school.getName())) continue;
            best = better(best, needed, c, Source.FIRED, 0);
        }
        for (Staff c : league.coachFreeAgents) {
            if (c.retired || c.user || !League.hasHeadCoachingRecord(c)) continue;
            best = better(best, needed, c, Source.UNEMPLOYED, -1);
        }
        // His own school knows a coordinator and takes him without the usual standard; after a good year more so.
        int trust = school.getRankTeamPollScore() < school.getRankTeamPrestige() ? 5 : 1;
        for (Staff c : new Staff[]{school.getOC(), school.getDC()}) {
            if (c != null) best = better(best, 0, c, Source.IN_HOUSE, trust);
        }
        return best;
    }

    private static Applicant better(Applicant best, int needed, Staff c, Source source, double lean) {
        int ovr = c.getStaffOverall(EVEN);
        if (ovr < needed) return best;
        double score = ovr + lean + resume(c) + 5 * SimRandom.nextDouble() - Math.max(0, c.age - 60);
        return best == null || score > best.score() ? new Applicant(c, source, score) : best;
    }

    /** What a head coaching record adds: a winner is worth up to 14 points, a loser costs up to 5. */
    static double resume(Staff c) {
        if (!League.hasHeadCoachingRecord(c)) return 0;
        double games = c.getWins() + c.getLosses();
        double winning = (c.getWins() / games - 0.5) * 20 * Math.min(1, games / 24);
        return Math.max(-5, Math.min(8, winning)) + Math.min(6, 3 * c.getNCWins() + c.getConfWins());
    }

    /** Signs him; returns the school he left without a head coach, if any. */
    private static Team hire(League league, Team school, Applicant pick) {
        Staff c = pick.coach();
        Team from = c.team;
        String pos = c.position;
        HeadCoach hc = new HeadCoach(c, school);
        school.setHeadCoach(hc);
        startContract(hc, school);
        String ranked = school.strRankTeamRecord();
        Team left = null;
        switch (pick.source()) {
            case RISING -> {
                league.coachStarList.remove(c);
                news(league, "Rising Star Head Coach Hired: " + school.getName() + ">Coach " + hc.name + " has announced his departure from "
                        + from.getName() + " after being selected by " + ranked + " as their new head coach. His track record had him on the lists of many schools.");
                league.newsHeadlines.add(school.getName() + " has hired " + hc.name + " away from " + from.getName() + ".");
                if (pos.equals("HC")) {
                    from.setHeadCoach(null);
                    left = from;
                } else {
                    replaceCoordinator(league, from, pos, hc.name);
                }
            }
            case FIRED -> {
                league.coachList.remove(c);
                news(league, "Coaching Switch: " + school.getName() + ">After an extensive search for a new head coach, " + ranked + " has hired "
                        + hc.name + " to lead the team. Head Coach " + hc.name + " previously coached at " + (from != null ? from.getName() : "another school")
                        + ", before being let go this past season.");
                league.newsHeadlines.add(school.getName() + " has hired " + hc.name + ", let go this past season.");
            }
            default -> {
                league.coachFreeAgents.remove(c);
                news(league, "Return to the Sidelines: " + school.getName() + ">After an extensive search for a new head coach, " + ranked + " has hired "
                        + hc.name + " to lead the team. Head Coach " + hc.name + " has been out of football, but is returning this season!");
                league.newsHeadlines.add(school.getName() + " has hired " + hc.name + ", who was out of football.");
            }
        }
        school.newCoachDecisions();
        return left;
    }

    private static void promote(League league, Team school) {
        school.promoteCoach();
        HeadCoach hc = school.getHeadCoach();
        startContract(hc, school);
        hc.history.add("");
        news(league, "Coaching Promotion: " + school.getName() + ">Following the departure of their previous head coach, " + school.strRankTeamRecord()
                + " has promoted assistant " + hc.name + " to lead the team.");
        league.newsHeadlines.add(school.getName() + " has promoted " + hc.name + " to head coach.");
    }

    /** A coordinator who leaves for a head job is replaced by an assistant; the user picks his own replacement. */
    private static void replaceCoordinator(League league, Team from, String pos, String who) {
        boolean offense = pos.equals("OC");
        if (offense) from.setOC(null);
        else from.setDC(null);
        if (from.isUserControlled()) return;
        String name = league.getRandName();
        if (offense) from.setOC(new OC(name, from.assistantCoachStars(), 0, from));
        else from.setDC(new DC(name, from.assistantCoachStars(), 0, from));
        news(league, "Replacement Promoted: " + from.getName() + ">" + from.strRankTeamRecord() + " hopes to continue their recent success, despite the loss of "
                + pos + " " + who + ". The team has promoted his assistant coach " + name + " to the " + (offense ? "Off" : "Def") + " Coordinator job at the school.");
    }

    private static void startContract(HeadCoach hc, Team school) {
        hc.team = school;
        hc.contractLength = NEW_CONTRACT_YEARS;
        hc.contractYear = 0;
        hc.baselinePrestige = school.getTeamPrestige();
    }

    private static void news(League league, String story) {
        league.addNewsStory(league.currentWeek + 1, story);
    }

    // ------------------------------------------------------------------ the user's offers

    /**
     * A head coaching job the user can take.
     *
     * @param opening why it is open
     * @param goal    what the school will measure him by
     * @param step    1 for a better program than his, -1 for a lesser one, 0 for much the same
     */
    public record Offer(Team team, String name, String conference, int prestige, int prestigeRank, String record,
                        String opening, int years, String salary, String goal, String roster, int step) {
        public String stepText() {
            return step > 0 ? "Step up" : step < 0 ? "Step down" : "Similar";
        }
    }

    /** Offers for a coach who was let go ({@code fired}) or has raised his program; the best programs first. */
    public static List<Offer> offers(League league, HeadCoach coach, boolean fired) {
        List<Offer> out = new ArrayList<>();
        if (coach == null || !fired && !coach.promotionCandidate) return out;
        int rating = Math.max(40, coach.getStaffOverall(coach.overallWt));
        String old = coach.team != null ? coach.team.getName() : "";
        List<Team> schools = new ArrayList<>(fired ? league.getCoachListFired(rating, old) : league.getCoachPromotionList(rating, 2, old));
        schools.sort((a, b) -> Integer.compare(b.teamPrestige, a.teamPrestige));
        for (Team t : schools) {
            if (out.size() == MAX_OFFERS) break;
            out.add(offer(league, coach, t));
        }
        return out;
    }

    /** A fired coach who never picked a school goes to the best one that wants him, before the carousel fills it. */
    static void placeFiredUser(League league) {
        Team team = league.userTeam;
        if (team == null || !team.fired || !team.isUserControlled() || team.getHeadCoach() == null) return;
        List<Offer> offers = offers(league, team.getHeadCoach(), true);
        if (!offers.isEmpty()) accept(league, team.getHeadCoach(), offers.get(0).team());
    }

    /** What the job at {@code t} would be for {@code coach}. */
    public static Offer offer(League league, HeadCoach coach, Team t) {
        int gap = t.getTeamPrestige() - (coach.team != null ? coach.team.getTeamPrestige() : coach.baselinePrestige);
        int rank = t.getRankTeamPrestige();
        return new Offer(t, t.getName(), t.getConference(), t.getTeamPrestige(), rank, t.getWins() + "-" + t.getLosses(),
                opening(league, t), NEW_CONTRACT_YEARS, TeamFinance.salaryStr(t.teamFinance.headCoachSalary(coach, t.getTeamPrestige())),
                "Keep the program at #" + rank + " or better", roster(t), gap >= STEP ? 1 : gap <= -STEP ? -1 : 0);
    }

    private static String opening(League league, Team t) {
        if (t.getHeadCoach() != null) return "Would replace " + t.getHeadCoach().name;
        for (Staff c : league.coachList) {
            if (c != null && c.team == t && League.hasHeadCoachingRecord(c)) return c.name + " was let go";
        }
        return "Their coach retired";
    }

    /** "28 starters-to-be return"-style summary: who comes back, and the thinnest position. */
    private static String roster(Team t) {
        String text = RosterOutlook.returning(t) + " players return";
        List<RosterOutlook.Need> needs = RosterOutlook.of(t);
        return !needs.isEmpty() && needs.get(0).missing() > 0
                ? text + ", short at " + needs.get(0).position() : text;
    }

    /**
     * Moves the user's coach to {@code destination}: his old school hires a replacement and he starts a new
     * contract. Pick his coordinators next, with {@link StaffSearch}.
     */
    public static Team accept(League league, HeadCoach coach, Team destination) {
        Team old = league.userTeam;
        if (!old.fired) {
            old.newCoachTeamChanges(); // a firing already cost the program its prestige
        }
        old.setUserControlled(false);
        old.setHeadCoach(null);
        fill(league, List.of(old));
        old.setFired(false);

        league.newJobtransfer(destination.getName());
        Team team = league.userTeam;
        team.setHeadCoach(coach);
        startContract(coach, team);
        team.setFired(false);
        coach.promotionCandidate = false;
        news(league, "Coaching Hire: " + team.getName() + ">After an extensive search for a new head coach, " + team.getName()
                + " has hired " + coach.name + " to lead the team.");
        return team;
    }
}
