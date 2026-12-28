package simulation;

import org.junit.Before;
import org.junit.Test;

import staff.HeadCoach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Mid-contract buyouts and the job-security label that warns about them. */
public class JobSecurityTest {

    private League league;
    private Team team;

    @Before
    public void setUp() {
        FileSystemResourceProvider resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        SimRandom.pinNextSeed(0x10B5L);
        league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false, false);
        league.setPlatformResourceProvider(resources);
        team = league.getTeamList().get(1);
        collapse(team);
    }

    /** Year 2 of 6, ten points under the hiring baseline, after a 2-10 season. */
    private static void collapse(Team t) {
        HeadCoach hc = t.getHeadCoach();
        hc.age = 45;
        hc.contractLength = 6;
        hc.contractYear = 2;
        hc.baselinePrestige = t.getTeamPrestige() + 10;
        t.teamPrestigeStart = t.getTeamPrestige() + 4;
        t.wins = 2;
        t.losses = 10;
        t.setTeamBudget(60_000);
    }

    private static int gained(Team t) {
        return t.getTeamPrestige() - t.getHeadCoach().baselinePrestige;
    }

    @Test
    public void collapsedProgram_buysOutItsCoachMidContract() {
        int budget = team.getTeamBudget();
        int charge = team.teamFinance.buyoutCharge(team.getHeadCoach());
        team.coachContracts(gained(team));
        assertNull(team.getHeadCoach());
        assertTrue(team.fired);
        assertEquals(budget - charge, team.getTeamBudget());
    }

    @Test
    public void schoolThatCannotPay_waits() {
        team.setTeamBudget(500);
        assertFalse(JobSecurity.warrantsBuyout(team, gained(team)));
    }

    @Test
    public void newCoachesAndGoodSeasons_areSafe() {
        team.getHeadCoach().contractYear = 1;
        assertFalse("first season", JobSecurity.warrantsBuyout(team, gained(team)));

        collapse(team);
        team.wins = 10;
        team.losses = 2;
        team.teamPrestigeStart = team.getTeamPrestige() - 3;
        assertFalse("turning it around", JobSecurity.warrantsBuyout(team, gained(team)));
    }

    @Test
    public void everyBuyoutWasPrecededByAHotSeatLabel() {
        HeadCoach hc = team.getHeadCoach();
        hc.contractYear = JobSecurity.MIN_SEASONS_BEFORE_BUYOUT - 1;
        assertEquals("the season before the test season", JobSecurity.HOT_SEAT, JobSecurity.of(team));
        assertEquals("staff screens show the same status", "Hot Seat", hc.coachStatus());

        hc.baselinePrestige = team.getTeamPrestige();
        assertEquals(JobSecurity.STABLE, JobSecurity.of(team));
        hc.baselinePrestige = team.getTeamPrestige() - 5;
        assertEquals(JobSecurity.SECURE, JobSecurity.of(team));
    }

    @Test
    public void userIsOnlyBoughtOutWithCareerMovementOn() {
        league.userTeam = team;
        team.setUserControlled(true);
        league.careerMode = false;
        team.coachContracts(gained(team));
        assertFalse(team.fired);

        league.careerMode = true;
        collapse(team);
        team.coachContracts(gained(team));
        assertTrue(team.fired);
        assertNotNull("the user keeps their coach to take another job", team.getHeadCoach());
    }

    /** A contract that is up, a program that climbed this season, and {@code gained} points since he signed. */
    private void contractUpAfterARisingSeason(int gained, int wins) {
        HeadCoach hc = team.getHeadCoach();
        hc.age = 45;
        hc.contractLength = 5;
        hc.contractYear = 5;
        hc.baselinePrestige = team.getTeamPrestige() - gained;
        team.teamPrestigeStart = team.getTeamPrestige() - 4;
        team.wins = wins;
        team.losses = 12 - wins;
        team.fired = false;
        team.newContract = false;
    }

    @Test
    public void aCoachWhoIsAhead_isNeverFiredForARisingSeason() {
        for (int i = 0; i < 40; i++) {
            contractUpAfterARisingSeason(2, 8);
            team.coachContracts(gained(team));
            assertFalse(team.fired);
            assertNotNull(team.getHeadCoach());
            assertTrue("renewed", team.newContract);
        }
    }

    @Test
    public void aTurnaroundWithNineWins_keepsItsCoach() {
        for (int i = 0; i < 40; i++) {
            contractUpAfterARisingSeason(-2, JobSecurity.SAFE_WINS);
            team.coachContracts(gained(team));
            assertFalse(team.fired);
        }
    }
}
