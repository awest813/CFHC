package simulation;

import org.junit.Before;
import org.junit.Test;

import java.io.File;

import simulation.AthleticDepartment.Project;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Budget plans, the stadium economy, and sanctions that end. */
public class AthleticDepartmentTest {

    private FileSystemResourceProvider resources;
    private League league;
    private Team team;

    @Before
    public void setUp() {
        resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        SimRandom.pinNextSeed(0xAD01L);
        league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false, false);
        league.setPlatformResourceProvider(resources);
        team = league.getTeamList().get(0);
        team.setUserControlled(true);
        league.userTeam = team;
        team.setTeamPrestige(80);
        team.setTeamFacilities(1);
        team.setNilCollectiveLevel(1);
        team.setTeamStadium(1);
    }

    @Test
    public void focusedPlan_buysItsProjectFirst() {
        // Enough for any one next step, not for two.
        int budget = AthleticDepartment.nextCost(team, Project.FACILITIES) + 1;
        for (Project project : Project.values()) {
            setUp();
            team.setTeamBudget(budget);
            team.setBudgetPlan(BudgetPlan.valueOf(project.name()));
            int before = AthleticDepartment.level(team, project);
            AthleticDepartment.invest(team);
            assertEquals(project + " plan", before + 1, AthleticDepartment.level(team, project));
        }
    }

    @Test
    public void focusedPlan_savesInsteadOfSpendingOnOtherThings() {
        team.setTeamFacilities(3);
        team.setTeamBudget(AthleticDepartment.nextCost(team, Project.NIL) + 5_000);

        team.setBudgetPlan(BudgetPlan.FACILITIES);
        AthleticDepartment.invest(team);
        assertEquals("NIL would eat the savings", 1, team.getNilCollectiveLevel());

        team.setBudgetPlan(BudgetPlan.BALANCED);
        AthleticDepartment.invest(team);
        assertEquals("a balanced plan buys what it can", 2, team.getNilCollectiveLevel());
    }

    @Test
    public void savingsForThePlan_surviveDepartmentSpending() {
        team.setTeamFacilities(3);
        team.setTeamBudget(65_000);
        team.setBudgetPlan(BudgetPlan.BALANCED);
        league.applyOffseasonBudgetExpenses();
        int balanced = team.getTeamBudget();

        team.setTeamBudget(65_000);
        team.setBudgetPlan(BudgetPlan.FACILITIES);
        league.applyOffseasonBudgetExpenses();
        assertTrue(team.getTeamBudget() + " vs " + balanced, team.getTeamBudget() > balanced);
    }

    @Test
    public void expansion_raisesTheGateOnlyWhenFansWantIn() {
        int demand = 70_000;
        double small = AthleticDepartment.gateMultiplier(team, demand);
        team.setTeamStadium(3);
        assertTrue("a sold-out program earns more with more seats",
                AthleticDepartment.gateMultiplier(team, demand) > small);

        team.setTeamStadium(1);
        double empty = AthleticDepartment.gateMultiplier(team, 30_000);
        team.setTeamStadium(3);
        assertEquals("empty seats change nothing", empty, AthleticDepartment.gateMultiplier(team, 30_000), 1e-9);
    }

    @Test
    public void stadium_isNotBuiltWithoutDemand() {
        team.setTeamPrestige(20);
        team.setTeamBudget(1_000_000);
        assertFalse(AthleticDepartment.fund(team, Project.STADIUM));
        assertEquals(1, team.getTeamStadium());
        assertTrue(AthleticDepartment.outlook(team, BudgetPlan.STADIUM).contains("no expansion until demand grows"));
    }

    @Test
    public void cpuProgramsPickPlans_userKeepsTheirs() {
        team.setBudgetPlan(BudgetPlan.STADIUM);
        league.investAthleticBudgets();
        assertEquals(BudgetPlan.STADIUM, team.getBudgetPlan());
        java.util.Set<BudgetPlan> seen = java.util.EnumSet.noneOf(BudgetPlan.class);
        for (Team t : league.getTeamList()) {
            if (t != team) seen.add(t.getBudgetPlan());
        }
        assertTrue("programs should differ: " + seen, seen.size() >= 3);
    }

    @Test
    public void budgetPlan_survivesSaveAndLoad() throws Exception {
        team.setBudgetPlan(BudgetPlan.NIL);
        File file = File.createTempFile("cfhc-budget-plan", ".cfb");
        try {
            assertTrue(league.saveLeague(file));
            League loaded = new League(file,
                    resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                    resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                    GameUiBridge.NO_OP, true);
            assertEquals(BudgetPlan.NIL, loaded.findTeam(team.getName()).getBudgetPlan());
        } finally {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
        assertEquals("saves from before budget plans", BudgetPlan.BALANCED, BudgetPlan.fromSave(null));
    }

    @Test
    public void sanctions_lastOneSeason() {
        team.setTeamDisciplineScore(20);
        league.penalizeTeams();
        assertTrue(team.isPenalized());

        team.setTeamDisciplineScore(30);
        league.penalizeTeams();
        assertFalse("the fine is served", team.isPenalized());
        assertTrue("still on probation", team.isRecentPenalty());

        team.setTeamDisciplineScore(0);
        league.penalizeTeams();
        assertTrue(team.isBowlBan());

        league.penalizeTeams();
        assertFalse("the ban is one postseason", team.isBowlBan());
        assertFalse(team.isRecentPenalty());
    }

    @Test
    public void disciplineScore_staysInRangeAndFollowsTheCoach() {
        team.setTeamDisciplineScore(140);
        assertEquals(100, team.getTeamDisciplineScore());
        team.setTeamDisciplineScore(-7);
        assertEquals(0, team.getTeamDisciplineScore());

        team.getHeadCoach().ratDiscipline = 90;
        team.setTeamDisciplineScore(50);
        league.settleDisciplineCulture();
        assertEquals(58, team.getTeamDisciplineScore());
        team.getHeadCoach().ratDiscipline = 40;
        league.settleDisciplineCulture();
        assertTrue(team.getTeamDisciplineScore() < 58);
    }
}
