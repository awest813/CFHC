package simulation;

import org.junit.BeforeClass;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The box score, the scouting report and the scheme room over real games. */
public class MatchdayViewsTest {

    private static League league;
    private static Team user;

    @BeforeClass
    public static void playFiveWeeks() {
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(77);
        user = league.userTeam;
        user.setUserControlled(true);
        league.fullGameLog = true;
        SeasonController controller = new SeasonController(league, GameUiBridge.NO_OP);
        for (int i = 0; i < 6; i++) controller.advanceWeek();
    }

    @Test
    public void theBoxScoreAgreesWithTheGame() {
        int games = 0;
        for (Team t : league.getTeamList()) {
            for (Game g : t.getGameSchedule()) {
                if (!g.hasPlayed || g.isByeWeek() || g.homeTeam != t) continue;
                games++;
                BoxScoreView view = new BoxScoreView(g);
                String name = view.headline();
                for (List<String> row : view.score().rows()) {
                    int sum = 0;
                    for (String s : row.subList(1, row.size() - 1)) sum += Integer.parseInt(s);
                    assertEquals(name, String.valueOf(sum), row.get(row.size() - 1));
                    assertEquals(name, view.score().columns().size() + 1, row.size());
                }
                List<BoxScoreView.Score> scoring = view.scoring();
                BoxScoreView.Score last = scoring.get(scoring.size() - 1);
                assertEquals(name, g.awayScore, last.away());
                assertEquals(name, g.homeScore, last.home());
                for (boolean home : new boolean[]{true, false}) {
                    for (StatTable table : view.players(home)) {
                        assertFalse(name, table.rows().isEmpty());
                        for (List<String> row : table.rows()) assertEquals(name + table.title(), table.columns().size() + 1, row.size());
                    }
                }
                assertTrue(name, view.plays().size() >= 4);
                for (BoxScoreView.Period period : view.plays()) {
                    for (BoxScoreView.Play p : period.plays()) {
                        String text = p.situation() + " " + p.text();
                        assertFalse(text, p.text().isEmpty() || text.contains("\n") || text.matches(".* \\d and (\\d+|Goal) at .*") || text.contains("!!"));
                        assertFalse("a clock was left in the text: " + text, p.text().matches("\\d+:\\d\\d Q\\d.*"));
                    }
                }
            }
        }
        assertTrue(games > 200);
    }

    @Test
    public void theScoutingReportCoversBothTeams() {
        Game next = user.getGameSchedule().stream().filter(g -> !g.hasPlayed && !g.isByeWeek()).findFirst().orElseThrow();
        MatchupView view = new MatchupView(next, user);
        assertEquals(WinChance.percent(next, next.homeTeam), view.homeChance());
        assertTrue(view.favorite(), view.favorite().equals("Even game") || view.favorite().matches(".+ \\d\\d% to win"));
        assertTrue("season figures join the ratings after a game", view.teams().size() > 8);
        assertTrue("both sides of the ball", view.advice().size() >= 2);

        Game other = null;
        for (Team t : league.getTeamList()) {
            for (Game g : t.getGameSchedule()) if (!g.hasPlayed && !g.isByeWeek() && g.homeTeam != user && g.awayTeam != user) other = g;
        }
        assertTrue("advice is for the user's own games", new MatchupView(other, user).advice().isEmpty());
    }

    @Test
    public void theSchemeRoomPricesEveryBook() {
        SchemeRoom room = new SchemeRoom(user);
        for (boolean offense : new boolean[]{true, false}) {
            List<SchemeRoom.Option> options = room.options(offense);
            assertEquals(offense ? Team.OFFENSE_PLAYBOOKS : Team.DEFENSE_PLAYBOOKS, options.size());
            assertEquals(1, options.stream().filter(SchemeRoom.Option::current).count());

            double best = options.stream().mapToDouble(SchemeRoom.Option::worth).max().orElseThrow();
            SchemeRoom.Option better = room.better(offense);
            if (better != null) {
                assertEquals(best, better.worth(), 1e-9);
                room.choose(offense, better.index());
                assertNull("nothing beats the best book", room.better(offense));
            }
        }
        SchemeRoom none = new SchemeRoom(user, null);
        assertEquals("", none.options(true).get(0).worthText());
        assertNotNull(none.against(true));
        assertNull(none.better(true));
    }

    @Test
    public void worthIsSignedPoints() {
        assertEquals("+2.4 pts", SchemeRoom.points(2.4));
        assertEquals("\u22121.0 pts", SchemeRoom.points(-1));
        assertEquals("0.0 pts", SchemeRoom.points(0.04));
    }
}
