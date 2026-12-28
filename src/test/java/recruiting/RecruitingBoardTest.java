package recruiting;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** The lists, reports and wording both recruiting screens draw. */
public class RecruitingBoardTest {

    private static String recruit(String pos, String name, int state, int overall, int cost) {
        return pos + "," + name + ",1," + state + ",70,75,3,false,false,90,80," + overall + "," + cost + ",98,85,75,65,74,205,80,F";
    }

    private static RecruitingSessionData session(String... recruits) {
        StringBuilder sb = new StringBuilder("Big East,Test U,TST,5,70%\nEND_TEAM_INFO%\n");
        for (String r : recruits) sb.append(r).append("%\n");
        RecruitingSessionData s = RecruitingSessionData.fromUserTeamInfo(sb + "END_RECRUITS%\n");
        s.recruitingBudget = 500;
        return s;
    }

    private static int listNamed(RecruitingBoard board, String start) {
        List<String> lists = board.lists();
        for (int i = 0; i < lists.size(); i++) if (lists.get(i).startsWith(start)) return i;
        throw new AssertionError(start + " not in " + lists);
    }

    @Test
    public void aGradeHasFiveSteps() {
        assertEquals(5, RecruitingBoard.stars(98));
        assertEquals(4, RecruitingBoard.stars(84));
        assertEquals(3, RecruitingBoard.stars(75));
        assertEquals(2, RecruitingBoard.stars(65));
        assertEquals(1, RecruitingBoard.stars(40));
        assertEquals("unknown", 0, RecruitingBoard.stars(0));
    }

    @Test
    public void exactRatingsAndPotentialShowOnlyOnceScouted() {
        RecruitingSessionData s = session(recruit("QB", "Casey Arm", 18, 82, 100));
        RecruitingBoard board = new RecruitingBoard(s);
        RecruitingPlayerRecord r = s.availAll.get(0);

        RecruitingBoard.Report before = board.report(r);
        assertEquals("QB, TX, 6'2\", 205 lbs", before.line());
        assertEquals(new RecruitingBoard.Grade("Pass strength", 5, 0), before.ratings().get(0));
        assertEquals(new RecruitingBoard.Grade("Potential", 0, 0), before.traits().get(0));
        assertEquals(0, before.overall());
        assertTrue(before.canScout());
        assertNull(before.blocked());

        assertTrue(s.scoutPlayer(r));
        RecruitingBoard.Report after = board.report(r);
        assertEquals(new RecruitingBoard.Grade("Pass strength", 5, 98), after.ratings().get(0));
        assertEquals(new RecruitingBoard.Grade("Potential", 5, 0), after.traits().get(0));
        assertEquals(82, after.overall());
        assertFalse("he is scouted once", after.canScout());
    }

    @Test
    public void aRatingThatIsNoNumber_isUnknown() {
        RecruitingSessionData s = session("QB,Odd One,1,1,50,50,3,false,false,70,70,75,50,N/A,50,50,50,70,200,75,F");
        assertEquals(new RecruitingBoard.Grade("Pass strength", 0, 0),
                new RecruitingBoard(s).report(s.availAll.get(0)).ratings().get(0));
    }

    @Test
    public void listsPickTheirPlayers_andTheTopListLeavesOutKickers() {
        String[] raws = new String[70];
        for (int i = 0; i < 60; i++) raws[i] = recruit(i % 2 == 0 ? "QB" : "WR", "Player " + i, 21, 60 + i % 30, 100 + i);
        for (int i = 60; i < 70; i++) raws[i] = recruit("K", "Kicker " + i, 1, 95, 10);
        RecruitingSessionData s = session(raws);
        RecruitingBoard board = new RecruitingBoard(s);

        List<RecruitingBoard.Row> top = board.rows(0, RecruitingBoard.Order.BEST, false);
        assertEquals(50, top.size());
        for (int i = 0; i < top.size(); i++) {
            assertNotEquals("K", top.get(i).recruit().position());
            if (i > 0) assertTrue(top.get(i - 1).recruit().recruitOverall() >= top.get(i).recruit().recruitOverall());
        }
        assertEquals(70, board.rows(1, RecruitingBoard.Order.BEST, false).size());
        assertEquals(10, board.rows(listNamed(board, "Kickers"), RecruitingBoard.Order.BEST, false).size());
        assertEquals("Alaska is in the West", 10, board.rows(listNamed(board, "From the West"), RecruitingBoard.Order.BEST, false).size());
        assertEquals(60, board.rows(listNamed(board, "From the Central"), RecruitingBoard.Order.BEST, false).size());
        assertEquals(10, board.rows(1, RecruitingBoard.Order.CHEAPEST, false).get(0).recruit().cost());
        assertTrue(board.rows(listNamed(board, "Scouted"), RecruitingBoard.Order.BEST, false).isEmpty());
    }

    @Test
    public void onlyPlayersICanSign_hidesTheRestWithoutLosingThem() {
        RecruitingSessionData s = session(recruit("QB", "Cheap One", 1, 70, 100), recruit("QB", "Dear One", 1, 90, 900));
        RecruitingBoard board = new RecruitingBoard(s);
        assertEquals(1, board.rows(1, RecruitingBoard.Order.BEST, true).size());
        s.recruitPlayer(board.rows(1, RecruitingBoard.Order.BEST, true).get(0).recruit());
        assertEquals("the dear one is still on the board", 1, board.rows(1, RecruitingBoard.Order.BEST, false).size());
    }

    @Test
    public void needsCountDownAsPlayersSign() {
        RecruitingSessionData s = session(recruit("QB", "Casey Arm", 1, 80, 100));
        RecruitingBoard board = new RecruitingBoard(s);
        int before = board.needs().get(0).needed();
        assertTrue(board.shortPositions().startsWith("QB " + before));
        s.recruitPlayer(s.availAll.get(0));
        RecruitingBoard.Need after = board.needs().get(0);
        assertEquals(before - 1, after.needed());
        assertEquals(1, after.have());
        assertEquals("Casey Arm 80", after.best());
        assertEquals("1 signed, 3.0 stars on average", board.classLine());
        assertEquals("", board.competitionLine());
    }
}
