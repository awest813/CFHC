package simulation;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Regression tests for signing-class strength index and rankings list CSV shape. */
public class RecruitingClassRankingsTest {

    private League league;

    @Before
    public void setUp() {
        FileSystemResourceProvider resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false,
                false
        );
        league.setPlatformResourceProvider(resources);
        league.currentWeek = 0;
    }

    @Test
    public void recruitingClassRankings_eachRowHasExactlyThreeCommaDelimitedFields() {
        ArrayList<String> rows = league.getTeamRankingsStr(17);
        assertFalse(rows.isEmpty());
        for (String row : rows) {
            String[] parts = row.split(",", 3);
            assertEquals("Expected rank,name,detail for row: " + row, 3, parts.length);
        }
    }

    @Test
    public void draft_projectsSeniorsUntilPlayersLeave_thenHoldsTheRealOne() {
        assertFalse(DraftBoard.isOver(league));
        java.util.List<DraftBoard.Pick> mock = DraftBoard.picks(league);
        assertFalse(mock.isEmpty());
        for (DraftBoard.Pick p : mock) assertTrue(p.player().year >= 4);

        Team t = league.getTeamList().get(0);
        positions.Player gone = t.getTeamQBs().get(0);
        t.removePlayer(gone);
        t.addPlayerLeaving(gone);
        assertTrue(DraftBoard.isOver(league));
        assertEquals(1, DraftBoard.picks(league).size());
        DraftBoard.Pick first = DraftBoard.picks(league).get(0);
        assertEquals(1, first.round());
        assertEquals("Round 1, " + first.club(), DraftBoard.departures(t, league).get(0).where());

        league.draftNightNews();
        assertTrue(league.getNewsStories().get(1).get(league.getNewsStories().get(1).size() - 1)
                .contains("1. " + first.club() + ": QB " + gone.name));
    }

    @Test
    public void classesAreRankedByTheirScore() {
        java.util.List<RecruitClasses.Row> rows = RecruitClasses.of(league);
        assertEquals(league.getTeamList().size(), rows.size());
        for (int i = 1; i < rows.size(); i++) assertTrue(rows.get(i - 1).score() >= rows.get(i).score());
        assertTrue(rows.get(0).about(), rows.get(0).about().matches("\\d+ freshm[ae]n, best [A-Z]+ .* \\d+"));
    }

    @Test
    public void recruitingClassRating_isNonNegativeForAnyTeam() {
        for (Team t : league.getTeamList()) {
            float r = t.getRecruitingClassRat();
            assertTrue(r >= 0f);
            assertTrue(Float.isFinite(r));
        }
    }
}
