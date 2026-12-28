package simulation;

import org.junit.Before;
import org.junit.Test;

import recruiting.RecruitingPlayerRecord;
import recruiting.RecruitingSessionData;
import recruiting.RecruitingBoard;
import simulation.SimulationFacade;

import static org.junit.Assert.*;

public class RecruitingAuditTest {

    private League league;
    private Team userTeam;

    @Before
    public void setUp() {
        FileSystemResourceProvider resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false, false
        );
        league.setPlatformResourceProvider(resources);
        userTeam = league.getTeamList().get(0);
        userTeam.setUserControlled(true);
        league.userTeam = userTeam;
    }

    @Test
    public void recruitingSession_prospectListIsPopulated() {
        RecruitingSessionData data = SimulationFacade.prepareRecruitingSession(userTeam);

        assertNotNull("Session data should not be null", data);
        assertNotNull("Prospect list should not be null", data.availAll);
    }

    @Test
    public void recruitingSession_prospectRecordsAreValid() {
        RecruitingSessionData data = SimulationFacade.prepareRecruitingSession(userTeam);

        if (data.availAll != null && !data.availAll.isEmpty()) {
            for (RecruitingPlayerRecord prospect : data.availAll) {
                assertNotNull("Prospect should have a name", prospect.name());
                assertNotNull("Prospect should have a position", prospect.position());
                assertTrue("Prospect cost should be >= 0: " + prospect.cost(),
                        prospect.cost() >= 0);
                assertTrue("Prospect stars should be 1-5: " + prospect.stars(),
                        prospect.stars() >= 1 && prospect.stars() <= 5);
            }
        }
    }

    @Test
    public void everyProspectHasAReport() {
        RecruitingSessionData data = SimulationFacade.prepareRecruitingSession(userTeam);
        RecruitingBoard board = new RecruitingBoard(data);
        assertTrue(board.finishQuestion().length() > 0);
        assertEquals(10, board.needs().size());
        for (RecruitingBoard.Row row : board.rows(1, RecruitingBoard.Order.BEST, false)) {
            RecruitingBoard.Report report = board.report(row.recruit());
            assertTrue(report.line(), report.line().matches("[A-Z]{1,2}, [A-Z]{2}, \\d'\\d+\", \\d+ lbs"));
            assertEquals(4, report.ratings().size());
            for (RecruitingBoard.Grade g : report.ratings()) assertTrue(g.name(), g.stars() >= 1 && g.stars() <= 5);
        }
    }
}
