package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.List;

/** The grouped scoreboard and the season review, over a whole season in both playoff formats. */
public class GameBoardTest {

    private League league;
    private SeasonController controller;

    @Before
    public void setUp() {
        PlatformLog.setDebugEnabled(false);
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(4711);
        league.userTeam.setUserControlled(true);
        GameUiBridge bridge = (GameUiBridge) Proxy.newProxyInstance(GameUiBridge.class.getClassLoader(),
                new Class<?>[]{GameUiBridge.class}, (p, m, a) -> {
                    if (m.getReturnType() == boolean.class) return false;
                    return m.getReturnType() == int.class ? (Object) 0 : null;
                });
        controller = new SeasonController(league, bridge);
    }

    private void playTo(int week) {
        for (int i = 0; i < 60 && league.currentWeek < week; i++) controller.advanceWeek();
        assertEquals(week, league.currentWeek);
    }

    /** Every line of the league's scoreboard is on the board once, and every final opens its own game. */
    private void checkWeeks() {
        List<List<String>> raw = league.getWeeklyScores();
        for (int w = 0; w < raw.size(); w++) {
            long lines = raw.get(w).stream().filter(s -> s.contains("\n")).count();
            long shown = 0;
            for (GameBoard.Section section : GameBoard.week(league, w)) {
                assertFalse(section.title(), section.games().isEmpty());
                for (GameBoard.Line line : section.games()) {
                    shown++;
                    if (line.played()) {
                        assertNotNull("week " + w + " " + line, line.game());
                        assertEquals(line.away().score().intValue(), line.game().awayScore);
                        assertEquals(line.home().score().intValue(), line.game().homeScore);
                        assertTrue(line.awayWon() != line.homeWon());
                    }
                }
            }
            assertEquals("week " + w, lines, shown);
            assertEquals("no game twice on page " + w, lines, raw.get(w).stream().filter(s -> s.contains("\n")).distinct().count());
        }
    }

    private static List<String> titles(List<GameBoard.Section> sections) {
        return sections.stream().map(GameBoard.Section::title).toList();
    }

    @Test
    public void aWeek_putsYourGameFirst_thenTheTop25_thenConferences() {
        playTo(3);
        for (int w = GameBoard.FIRST_PAGE; w <= GameBoard.lastPage(league); w++) {
            List<GameBoard.Section> board = GameBoard.week(league, w);
            int first = 0;
            if (board.get(0).title().equals("Your game")) { // not in a bye week
                assertEquals(1, board.get(0).games().size());
                assertTrue(board.get(0).games().get(0).involves(league.userTeam));
                assertFalse("says which kind of game", board.get(0).games().get(0).label().isEmpty());
                first = 1;
            }
            assertEquals("Top 25", board.get(first).title());
            for (GameBoard.Section s : board.subList(first + 1, board.size())) {
                for (GameBoard.Line line : s.games()) {
                    assertTrue(Math.min(line.away().rank(), line.home().rank()) > 25);
                    assertFalse(line.away().label(), line.away().label().startsWith("#"));
                    assertEquals("the heading says it already", "", line.label());
                }
            }
        }
        checkWeeks();
    }

    @Test
    public void weekOnesFinals_replaceItsSchedule_onThePageCalledWeek1() {
        playTo(1);
        assertEquals(GameBoard.FIRST_PAGE, GameBoard.currentPage(league));
        assertEquals("Week 1", SeasonPresentation.getWeekPageName(GameBoard.FIRST_PAGE, league.regSeasonWeeks, PlayoffFormat.TWELVE));
        int set = count(GameBoard.FIRST_PAGE, false);
        assertTrue("every opening game, once: " + set, set > 50 && set <= league.getTeamList().size() * 2 / 3);
        playTo(2);
        assertEquals("the page to open first is the one with the finals", GameBoard.FIRST_PAGE, GameBoard.currentPage(league));
        assertEquals(0, count(GameBoard.FIRST_PAGE, false));
        assertEquals(set, count(GameBoard.FIRST_PAGE, true));
        assertTrue("next week is there too", count(GameBoard.lastPage(league), false) > 50);
    }

    private int count(int page, boolean played) {
        return (int) GameBoard.week(league, page).stream().flatMap(s -> s.games().stream())
                .filter(l -> l.played() == played).count();
    }

    @Test
    public void aRematchNotYetPlayed_opensNothing() {
        playTo(4);
        Game first = league.userTeam.getGameSchedule().stream().filter(g -> g.hasPlayed).findFirst().orElseThrow();
        assertNull(ScoreboardLookup.findPlayedGame(league, 9, "ACC CCG>#1 " + first.awayTeam.getName() + " (3-0)\n#2 "
                + first.homeTeam.getName() + " (3-0)"));
    }

    private void playPostseason() {
        int r = league.regSeasonWeeks;
        assertEquals(List.of("If the season ended today"), titles(GameBoard.conferenceChampionships(league)));
        playTo(r);
        assertEquals(List.of("Conference championships"), titles(GameBoard.conferenceChampionships(league)));
        for (GameBoard.Line line : GameBoard.conferenceChampionships(league).get(0).games()) assertNotNull(line.game());
        assertEquals(List.of("Bowls"), titles(GameBoard.bowlsAndPlayoff(league)).stream().filter("Bowls"::equals).toList());
        playTo(r + 4);
        checkWeeks();
    }

    @Test
    public void twelveTeamPlayoff_readsFromTheTitleGameDown() {
        league.playoffFormat = PlayoffFormat.TWELVE;
        playPostseason();
        List<GameBoard.Section> board = GameBoard.bowlsAndPlayoff(league);
        assertEquals(List.of("National championship", "Semifinals", "Quarterfinals", "First round", "Bowls"), titles(board));
        assertEquals(List.of(1, 2, 4, 4), board.subList(0, 4).stream().map(s -> s.games().size()).toList());
        board.forEach(s -> s.games().forEach(l -> assertNotNull(l.toString(), l.game())));
    }

    @Test
    public void fourTeamPlayoff_readsFromTheTitleGameDown() {
        league.playoffFormat = PlayoffFormat.FOUR;
        assertEquals(List.of("If the season ended today", "Projected bowls"), titles(GameBoard.bowlsAndPlayoff(league)));
        playPostseason();
        assertEquals(List.of("National championship", "Semifinals", "Bowls"), titles(GameBoard.bowlsAndPlayoff(league)));
    }

    @Test
    public void theReview_isFiledOnItsNewsPage_andKept_whateverHappensLater() {
        int summary = SeasonFlowOrder.seasonSummaryWeek(league.regSeasonWeeks);
        playTo(summary);
        assertTrue(league.getNewsStories().get(summary + 1).isEmpty());
        // Last year's contract news must not show up in this year's summary.
        league.userTeam.newContract = true;
        controller.advanceWeek();

        SeasonReview review = league.getSeasonReview();
        assertEquals(league.userTeam.getName(), review.team());
        assertEquals(1, league.getNewsStories().get(summary + 1).stream().filter(s -> s.startsWith("Season Summary>")).count());
        assertFalse(review.text(), review.text().toLowerCase().contains("contract"));

        String before = review.text();
        for (int i = 0; i < 4; i++) controller.advanceWeek();
        league.userTeam = league.getTeamList().get(40); // took another job
        assertSame(review, league.getSeasonReview());
        assertEquals(before, league.getSeasonReview().text());
    }

    @Test
    public void thePrestigeRows_addUp_forEveryTeam() {
        playTo(SeasonFlowOrder.seasonSummaryWeek(league.regSeasonWeeks) + 1);
        for (Team t : league.getTeamList()) {
            league.userTeam = t;
            List<List<String>> rows = SeasonReview.of(league).prestige().rows();
            int total = points(rows.get(0).get(1));
            for (List<String> row : rows.subList(1, rows.size() - 1)) total += Integer.parseInt(row.get(1));
            assertEquals(t.getName() + rows, points(rows.get(rows.size() - 1).get(1)), total);
            assertEquals(t.getTeamPrestige(), total);
        }
    }

    private static int points(String cell) {
        return Integer.parseInt(cell.substring(0, cell.indexOf(' ')));
    }

    @Test
    public void everyOffseasonStep_saysWhatItDoes() {
        assertEquals(SeasonFlowOrder.offseasonSteps().length, SeasonFlowOrder.offseasonStepHints().length);
        assertNull(GameBoard.of(league.userTeam.getGameSchedule().get(0), "").game()); // nothing to open before kickoff
    }
}
