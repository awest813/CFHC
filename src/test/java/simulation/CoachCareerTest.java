package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

import staff.HeadCoach;
import staff.OC;
import staff.Staff;

/** The user's contract reviews, job offers and coordinator searches. */
public class CoachCareerTest {

    private final PlatformResourceProvider resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
    private League league;
    private Team team;
    private HeadCoach coach;

    @Before
    public void setUp() {
        SimRandom.pinNextSeed(77L);
        league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false, false);
        league.careerMode = true;
        team = league.getTeamList().get(20);
        league.userTeam = team;
        team.setupUserCoach("Test Coach");
        team.setUserControlled(true);
        coach = team.getHeadCoach();
        coach.baselinePrestige = team.getTeamPrestige();
    }

    private void record(int wins, int losses, int poll) {
        team.setWins(wins);
        team.setLosses(losses);
        team.rankTeamPollScore = poll;
    }

    @Test
    public void betterSeasonsBringLongerContracts() {
        int last = 0;
        for (int gained : new int[]{2, 5, 9, 16}) {
            record(10, 3, team.getRankTeamPrestige());
            CoachReview.Verdict v = CoachReview.of(team, gained);
            assertEquals(CoachReview.Outcome.EXTEND, v.outcome());
            assertTrue(gained + ": " + v.years(), v.years() >= last);
            last = v.years();
        }
        assertEquals(7, last);
    }

    @Test
    public void aCoachWhoWonNineIsNeverLetGo() {
        record(JobSecurity.SAFE_WINS, 4, 129);
        assertFalse(CoachReview.of(team, -15).outcome() == CoachReview.Outcome.DISMISS);
        record(2, 10, 129);
        assertEquals(CoachReview.Outcome.DISMISS, CoachReview.of(team, -15).outcome());
    }

    @Test
    public void aLossOfPrestigeAloneIsShownAsSuch() {
        record(2, 10, 129);
        CoachReview.Verdict v = CoachReview.of(team, -8);
        assertTrue(v.factors().toString(), v.factors().stream().anyMatch(f -> f.points() < 0 && f.text().startsWith("Prestige down 8")));
        assertEquals(v.score(), v.factors().stream().mapToInt(CoachReview.Factor::points).sum());
    }

    @Test
    public void withoutCareerMovementABadReviewMeansAProveItDeal() {
        league.careerMode = false;
        record(1, 11, 129);
        coach.contractYear = coach.contractLength;
        coach.baselinePrestige = team.getTeamPrestige() + 12;
        team.teamFinance.coachContracts(-12);
        assertFalse(team.isFired());
        assertEquals(CoachReview.PROVE_IT_YEARS, coach.contractLength);
        assertEquals(0, coach.contractYear);
    }

    @Test
    public void takingAJobMovesTheCoachAndTheOldSchoolHiresAnother() {
        Team next = league.getTeamList().get(60);
        next.setHeadCoach(null);
        team.setFired(true);
        List<CoachMarket.Offer> offers = CoachMarket.offers(league, coach, true);
        assertFalse(offers.isEmpty());
        assertTrue("never his old school", offers.stream().noneMatch(o -> o.team() == team));
        for (int i = 1; i < offers.size(); i++) {
            assertTrue("best programs first", offers.get(i - 1).prestige() >= offers.get(i).prestige());
        }

        CoachMarket.Offer offer = offers.get(0);
        Team now = CoachMarket.accept(league, coach, offer.team());
        assertSame(offer.team(), now);
        assertSame(now, league.userTeam);
        assertSame(coach, now.getHeadCoach());
        assertEquals(offer.years(), coach.contractLength);
        assertEquals(0, coach.contractYear);
        assertEquals(now.getTeamPrestige(), coach.baselinePrestige);
        assertEquals("the salary on the offer is what he is paid", offer.salary(), TeamFinance.salaryStr(now.teamFinance.headCoachSalary()));
        assertTrue(now.isUserControlled());
        assertFalse(team.isUserControlled());
        assertFalse(team.isFired());
        assertNotNull(team.getHeadCoach());
        assertNotSame(coach, team.getHeadCoach());
    }

    @Test
    public void aFiredCoachWhoNeverPickedStillGetsATeam() {
        league.getTeamList().get(60).setHeadCoach(null);
        team.setFired(true);
        CoachMarket.placeFiredUser(league);
        assertNotSame(team, league.userTeam);
        assertFalse(league.userTeam.isFired());
        assertSame(coach, league.userTeam.getHeadCoach());
        Team placed = league.userTeam;
        CoachMarket.placeFiredUser(league);
        assertSame("a coach with a job stays put", placed, league.userTeam);
    }

    @Test
    public void onlyACoachOnTheRiseHearsFromOtherSchools() {
        league.getTeamList().get(60).setHeadCoach(null);
        coach.promotionCandidate = false;
        assertTrue(CoachMarket.offers(league, coach, false).isEmpty());
    }

    @Test
    public void everyOpeningIsFilledIncludingTheOnesThatHiringLeaves() {
        for (int i = 0; i < 12; i++) league.getTeamList().get(i * 9 + 3).setHeadCoach(null);
        league.coachCarousel();
        java.util.Set<Staff> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Team t : league.getTeamList()) {
            assertNotNull(t.getName(), t.getHeadCoach());
            assertTrue(t.getName() + " shares a coach", seen.add(t.getHeadCoach()));
            assertSame(t, t.getHeadCoach().team);
        }
        assertSame("the user is never hired away", coach, team.getHeadCoach());
    }

    @Test
    public void coordinatorSearchListsTheIncumbentFirstAndRenewsOrHires() {
        assertTrue("nobody's contract is up", keepAll().isEmpty());
        team.getOC().contractYear = team.getOC().contractLength;
        assertEquals(List.of(StaffSearch.Side.OFFENSE), StaffSearch.due(team));

        List<StaffSearch.Candidate> list = StaffSearch.candidates(league, team, StaffSearch.Side.OFFENSE);
        assertTrue(list.get(0).current());
        assertTrue(list.size() > 1);
        OC before = team.getOC();
        StaffSearch.choose(league, team, StaffSearch.Side.OFFENSE, list.get(0));
        assertSame(before, team.getOC());
        assertTrue(StaffSearch.due(team).isEmpty());

        StaffSearch.choose(league, team, StaffSearch.Side.OFFENSE, list.get(1));
        assertEquals(list.get(1).name(), team.getOC().name);
        assertEquals(list.get(1).rating(), team.getOC().ratOff);
        assertEquals(StaffSearch.CONTRACT_YEARS, team.getOC().contractLength);
        assertSame(team, team.getOC().team);
    }

    @Test
    public void cpuCoordinatorHiresLeaveTheUsersJobsToTheUser() {
        Team other = league.getTeamList().get(40);
        other.setOC(null);
        other.setDC(null);
        team.setOC(null);
        team.setDC(null);
        league.cpuCoordinatorHires();
        assertNotNull(other.getOC());
        assertNotNull(other.getDC());
        assertNull(team.getOC());
        assertNull(team.getDC());
        league.hireMissingCoaches();
        assertNotNull("a job nobody picked for is filled before the season", team.getOC());
        assertNotNull(team.getDC());
    }

    @Test
    public void theContractScreenShowsTheSameVerdictAsTheReview() {
        record(4, 8, 90);
        ContractView v = ContractView.of(team);
        assertEquals(CoachReview.today(team).text(), v.outlook());
        assertEquals(CoachReview.today(team).factors(), v.factors());
        assertEquals("+3", ContractView.points(3));
        assertEquals("0", ContractView.points(0));
    }

    /** Fresh staff on running contracts. */
    private List<StaffSearch.Side> keepAll() {
        for (Staff c : new Staff[]{team.getOC(), team.getDC()}) {
            c.contractYear = 0;
            c.contractLength = 3;
        }
        return StaffSearch.due(team);
    }
}
