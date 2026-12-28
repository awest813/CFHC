package simulation;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class CoachSkillsTest {
    private FileSystemResourceProvider resources;

    @Before
    public void setUp() {
        resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
    }

    @Test
    public void getRank_returnsZeroForDefaultPacked() {
        assertEquals(0, CoachSkills.getRank(0, CoachSkills.RECRUITING));
        assertEquals(0, CoachSkills.getRank(0, CoachSkills.DEVELOPMENT));
        assertEquals(0, CoachSkills.getRank(0, CoachSkills.GAME_PREP));
        assertEquals(0, CoachSkills.getRank(0, CoachSkills.DISCIPLINE_CULTURE));
        assertEquals(0, CoachSkills.getRank(0, CoachSkills.NIL_MARKETING));
    }

    @Test
    public void getRank_extractsPackedBits() {
        int packed = CoachSkills.withRank(0, CoachSkills.RECRUITING, 3);
        packed = CoachSkills.withRank(packed, CoachSkills.DEVELOPMENT, 1);
        packed = CoachSkills.withRank(packed, CoachSkills.NIL_MARKETING, 2);

        assertEquals(3, CoachSkills.getRank(packed, CoachSkills.RECRUITING));
        assertEquals(1, CoachSkills.getRank(packed, CoachSkills.DEVELOPMENT));
        assertEquals(0, CoachSkills.getRank(packed, CoachSkills.GAME_PREP));
        assertEquals(0, CoachSkills.getRank(packed, CoachSkills.DISCIPLINE_CULTURE));
        assertEquals(2, CoachSkills.getRank(packed, CoachSkills.NIL_MARKETING));
    }

    @Test
    public void withRank_clampsRankToMax() {
        int packed = CoachSkills.withRank(0, CoachSkills.RECRUITING, 99);
        assertEquals(3, CoachSkills.getRank(packed, CoachSkills.RECRUITING));
    }

    @Test
    public void withRank_clampsRankToMin() {
        int packed = CoachSkills.withRank(0, CoachSkills.DEVELOPMENT, -5);
        assertEquals(0, CoachSkills.getRank(packed, CoachSkills.DEVELOPMENT));
    }

    @Test
    public void withRank_ignoresInvalidBranch() {
        int packed = CoachSkills.withRank(42, 99, 2);
        assertEquals(42, packed);
    }

    @Test
    public void getRank_returnsZeroForInvalidBranch() {
        assertEquals(0, CoachSkills.getRank(42, 99));
    }

    @Test
    public void getRank_branchesAreIndependent() {
        int packed = 0;
        for (int b = 0; b < CoachSkills.BRANCH_COUNT; b++) {
            packed = CoachSkills.withRank(packed, b, b % 4);
        }
        for (int b = 0; b < CoachSkills.BRANCH_COUNT; b++) {
            assertEquals(b % 4, CoachSkills.getRank(packed, b));
        }
    }

    @Test
    public void costForNextRank_returnsFiniteValuesBelowMax() {
        assertEquals(40, CoachSkills.costForNextRank(0));
        assertEquals(78, CoachSkills.costForNextRank(1));
        assertEquals(116, CoachSkills.costForNextRank(2));
    }

    @Test
    public void costForNextRank_returnsMaxAtMaxRank() {
        assertEquals(Integer.MAX_VALUE, CoachSkills.costForNextRank(3));
        assertEquals(Integer.MAX_VALUE, CoachSkills.costForNextRank(4));
    }

    @Test
    public void branchTitle_returnsExpectedStrings() {
        assertEquals("Recruiting pitch", CoachSkills.branchTitle(CoachSkills.RECRUITING));
        assertEquals("Player development", CoachSkills.branchTitle(CoachSkills.DEVELOPMENT));
        assertEquals("Game prep", CoachSkills.branchTitle(CoachSkills.GAME_PREP));
        assertEquals("Discipline & culture", CoachSkills.branchTitle(CoachSkills.DISCIPLINE_CULTURE));
        assertEquals("NIL & boosters", CoachSkills.branchTitle(CoachSkills.NIL_MARKETING));
        assertEquals("Skill", CoachSkills.branchTitle(99));
    }

    @Test
    public void costForNextRank_returnsMaxForNegativeRank() {
        assertEquals(Integer.MAX_VALUE, CoachSkills.costForNextRank(-1));
        assertEquals(Integer.MAX_VALUE, CoachSkills.costForNextRank(-99));
    }

    @Test
    public void withRank_preservesOtherBranches() {
        int packed = CoachSkills.withRank(0, CoachSkills.RECRUITING, 3);
        packed = CoachSkills.withRank(packed, CoachSkills.DEVELOPMENT, 2);
        int modified = CoachSkills.withRank(packed, CoachSkills.NIL_MARKETING, 1);
        // RECRUITING should still be 3, DEVELOPMENT 2
        assertEquals(3, CoachSkills.getRank(modified, CoachSkills.RECRUITING));
        assertEquals(2, CoachSkills.getRank(modified, CoachSkills.DEVELOPMENT));
        assertEquals(1, CoachSkills.getRank(modified, CoachSkills.NIL_MARKETING));
    }

    @Test
    public void getRank_handlesPackedWithGarbageBits() {
        // Bits 15+ could be set; rank extraction should only use 3 bits per branch
        int packed = 0xFFFF;
        for (int b = 0; b < CoachSkills.BRANCH_COUNT; b++) {
            assertEquals(CoachSkills.MAX_RANK, CoachSkills.getRank(packed, b));
        }
    }

    @Test
    public void withRank_chainAllBranchesIndependently() {
        int packed = 0;
        int[] expected = {2, 0, 3, 1, 3};
        for (int b = 0; b < CoachSkills.BRANCH_COUNT; b++) {
            packed = CoachSkills.withRank(packed, b, expected[b]);
        }
        for (int b = 0; b < CoachSkills.BRANCH_COUNT; b++) {
            assertEquals("branch " + b, expected[b], CoachSkills.getRank(packed, b));
        }
    }

    @Test
    public void costForNextRank_isMonotonicallyIncreasing() {
        int prev = -1;
        for (int r = 0; r < CoachSkills.MAX_RANK; r++) {
            int cost = CoachSkills.costForNextRank(r);
            assertTrue("cost for rank " + r + " should increase", cost > prev);
            prev = cost;
        }
    }

    @Test
    public void MAX_RANK_cannotBeExceeded() {
        int packed = CoachSkills.withRank(0, CoachSkills.RECRUITING, CoachSkills.MAX_RANK + 10);
        assertEquals(CoachSkills.MAX_RANK, CoachSkills.getRank(packed, CoachSkills.RECRUITING));
    }

    @Test
    public void withRank_negativeBranchReturnsUnmodified() {
        int packed = CoachSkills.withRank(123, CoachSkills.DEVELOPMENT, 2);
        int unchanged = CoachSkills.withRank(packed, -1, 3);
        assertEquals(packed, unchanged);
    }

    @Test
    public void branchBlurb_returnsExpectedStrings() {
        assertTrue(CoachSkills.branchBlurb(CoachSkills.RECRUITING).contains("recruiting"));
        assertTrue(CoachSkills.branchBlurb(CoachSkills.DEVELOPMENT).contains("attribute"));
        assertTrue(CoachSkills.branchBlurb(CoachSkills.GAME_PREP).contains("coaching"));
        assertTrue(CoachSkills.branchBlurb(CoachSkills.DISCIPLINE_CULTURE).contains("discipline"));
        assertTrue(CoachSkills.branchBlurb(CoachSkills.NIL_MARKETING).contains("collective"));
        assertEquals("", CoachSkills.branchBlurb(99));
    }

    @Test
    public void skills_listEveryBranchWithItsRankAndNextCost() {
        staff.HeadCoach hc = new staff.HeadCoach("Test Coach", newTeam());
        hc.coachSkillRanksBits = CoachSkills.withRank(0, CoachSkills.RECRUITING, 3);
        java.util.List<CoachSkills.Skill> skills = CoachSkills.skills(hc);
        assertEquals(CoachSkills.BRANCH_COUNT, skills.size());

        CoachSkills.Skill top = skills.get(CoachSkills.RECRUITING);
        assertTrue(top.maxed());
        assertFalse("nothing left to buy", top.affordable(10_000));

        CoachSkills.Skill fresh = skills.get(CoachSkills.GAME_PREP);
        assertEquals("Game prep", fresh.title());
        assertEquals(0, fresh.rank());
        assertEquals(40, fresh.cost());
        assertFalse(fresh.affordable(39));
        assertTrue(fresh.affordable(40));
    }

    private Team newTeam() {
        League league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false, false
        );
        league.setPlatformResourceProvider(resources);
        return league.getTeamList().get(0);
    }
}
