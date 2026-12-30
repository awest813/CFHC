package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;

public class PlayoffFormatTest {

    private League league;
    private SeasonController controller;

    @Before
    public void setUp() {
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(24);
        league.playoffFormat = PlayoffFormat.TWENTY_FOUR;
        controller = new SeasonController(league, GameUiBridge.NO_OP);
    }

    private void playTo(int week) {
        for (int guard = 0; league.currentWeek < week && guard < 60; guard++) controller.advanceWeek();
        assertEquals(week, league.currentWeek);
    }

    /** "1:16-17" for each second-round host and the first-round game he waits for. */
    private static List<String> bracket(PlayoffFormat format) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < format.byes; i++) {
            int host = format.firstRoundHost(i);
            out.add(format.byeSeeds()[i] + 1 + ":" + (host + 1) + "-" + (format.visitorOf(host) + 1));
        }
        return out;
    }

    @Test
    public void theBrackets() {
        assertEquals(List.of("4:5-12", "1:8-9", "3:6-11", "2:7-10"), bracket(PlayoffFormat.TWELVE));
        assertEquals(List.of("1:16-17", "8:9-24", "4:13-20", "5:12-21", "3:14-19", "6:11-22", "2:15-18", "7:10-23"),
                bracket(PlayoffFormat.TWENTY_FOUR));
    }

    @Test
    public void theMajorConferences() {
        Set<String> names = new HashSet<>();
        for (Conference c : league.bowlManager.majorConferences()) names.add(c.confName);
        assertEquals(Set.of("ACC", "Big Ten", "Big 12", "SEC"), names);
    }

    @Test
    public void theFieldIsSetByTheRegularSeason() {
        int r = league.regSeasonWeeks;
        assertEquals("If the season ended today", GameBoard.bowlsAndPlayoff(league).get(0).title());
        assertEquals(8, GameBoard.bowlsAndPlayoff(league).get(0).games().size());
        playTo(r - 1);

        List<Team> field = league.getPlayoffTeams();
        assertEquals(24, new HashSet<>(field).size());
        List<Conference> majors = league.bowlManager.majorConferences();
        Team bestOther = null;
        for (Conference c : league.getConferences()) {
            assertNull(c.confName + " has no title game", c.getChampionshipGame());
            if (!c.hasTitleRace()) continue;
            List<Team> champions = c.confTeams.stream().filter(t -> "CC".equals(t.getConfChampion())).toList();
            assertEquals(c.confName, 1, champions.size());
            if (majors.contains(c)) assertTrue(champions.get(0).getName(), field.contains(champions.get(0)));
            else for (Team t : c.confTeams) {
                if (t.getWins() >= 6 && !t.isBowlBan() && (bestOther == null
                        || t.getTeamPollScore() > bestOther.getTeamPollScore())) bestOther = t;
            }
        }
        assertTrue(bestOther.getName(), field.contains(bestOther));
        for (int i = 1; i < 24; i++) {
            assertTrue("seeds follow the poll of selection week", field.get(i - 1).getRankTeamPollScore() < field.get(i).getRankTeamPollScore());
        }
        assertTrue("awards are out", league.seasonAwardsDecided);

        assertEquals("Play First Round", SeasonPresentation.getPlayWeekLabel(league));
        assertEquals("First Round", SeasonPresentation.getWeekPageName(r, r, league.playoffFormat));
        assertEquals(SeasonFlowOrder.Phase.POSTSEASON, SeasonFlowOrder.phaseAt(league));
        assertEquals("Conference champions", GameBoard.conferenceChampionships(league).get(0).title());
        assertTrue(GameBoard.week(league, r).stream().anyMatch(s -> s.title().equals("Playoff")));
        assertNotNull(PlayoffFormat.lockedReason(league));

        league.userTeam = field.get(0);
        String note = "No. 1 seed. You rest this week, then host the winner of " + field.get(16).getName() + " v "
                + field.get(15).getName() + ".";
        assertEquals(note, new TeamHomeView(field.get(0)).noGameNote());
        assertEquals(note, SeasonPresentation.getNextActionHint(league));
        league.userTeam = field.get(16);
        assertEquals("Next for you: " + field.get(15).getName() + " in the first round.",
                SeasonPresentation.getNextActionHint(league));
        // Somebody with neither a playoff place nor a bowl.
        league.userTeam = league.getTeamList().stream().filter(t -> !field.contains(t) && java.util.Arrays.stream(league.bowlGames)
                .noneMatch(g -> g != null && (g.homeTeam == t || g.awayTeam == t))).findFirst().orElseThrow();
        assertEquals("Your games are done. The postseason goes on without you.", SeasonPresentation.getNextActionHint(league));
    }

    @Test
    public void theBracketPlaysOut() {
        int r = league.regSeasonWeeks;
        assertEquals("2026 preseason", SeasonPresentation.getWhenText(league));
        playTo(5);
        assertEquals("Week 5, 2026", SeasonPresentation.getWhenText(league));
        playTo(r);
        assertEquals("Second Round, 2026", SeasonPresentation.getWhenText(league));
        List<Team> field = new ArrayList<>(league.getPlayoffTeams());
        Set<Team> bowlTeams = new HashSet<>();
        for (Game g : league.bowlGames) {
            if (g == null) continue;
            assertTrue(bowlTeams.add(g.homeTeam) && bowlTeams.add(g.awayTeam));
            assertTrue(!field.contains(g.homeTeam) && !field.contains(g.awayTeam));
        }
        assertTrue("" + bowlTeams.size(), bowlTeams.size() >= 32);
        // The seeds at rest keep their place ahead of the teams that played.
        for (int i = 0; i < 8; i++) assertTrue(field.get(i) + "", field.get(i).getRankTeamPollScore() <= 16);
        for (int i = 8; i < 16; i++) {
            assertTrue(league.cfpGames[i].homeTeam == field.get(PlayoffFormat.TWENTY_FOUR.byeSeeds()[i - 8]));
            assertTrue("on campus", !league.cfpGames[i].isNeutralSite());
        }

        playTo(r + 2);
        assertEquals("Play Semifinals", SeasonPresentation.getPlayWeekLabel(league));
        for (int i = 16; i < 20; i++) assertTrue(league.cfpGames[i].hasPlayed && league.cfpGames[i].isNeutralSite());

        playTo(r + 4);
        for (Conference c : league.getConferences()) {
            if (c.hasTitleRace()) assertEquals(c.confName, "CC", c.titleStandings().get(0).getConfChampion());
        }
        List<GameBoard.Section> board = GameBoard.bowlsAndPlayoff(league);
        assertEquals(List.of(1, 2, 4, 8, 8), board.subList(0, 5).stream().map(s -> s.games().size()).toList());
        assertEquals(List.of("National championship", "Semifinals", "Quarterfinals", "Second round", "First round"),
                board.subList(0, 5).stream().map(GameBoard.Section::title).toList());
        assertTrue(field.contains(league.ncg.homeTeam) && field.contains(league.ncg.awayTeam));
        Team quarterLoser = loser(league.cfpGames[16]);
        Team roundTwoLoser = loser(league.cfpGames[8]);
        int champions = 0;
        for (Team t : league.getTeamList()) {
            assertTrue(t.getName(), t.getWins() + t.getLosses() <= 17);
            if ("NCW".equals(t.getNatChampWL())) champions++;
        }
        assertEquals(1, champions);

        for (String line : league.getConfStandings()) {
            String note = simulation.rows.RankingRow.parse(line).note();
            assertTrue(line, note.isEmpty() || note.matches("(Conference champions)?( . )?(Made the playoff|Playoff quarterfinal"
                    + "|Playoff semifinal|Lost the title game|National champions|Won their bowl|Lost their bowl)?"));
        }
        Team winner = league.bowlManager.getWinner(league.ncg);
        assertTrue(winner.postseasonNote().endsWith("National champions"));
        assertEquals("Playoff quarterfinal", quarterLoser.postseasonNote().replace("Conference champions \u00b7 ", ""));

        playTo(SeasonFlowOrder.recruitingWeek(r));
        assertEquals("After the 2026 season", SeasonPresentation.getWhenText(league));
        assertEquals("Playoff quarterfinal", honor(quarterLoser));
        assertEquals("Made the playoff", honor(roundTwoLoser));
    }

    @Test
    public void promotionNeedsNoTitleGames() {
        league.convertUnivProRel();
        league.enableUnivProRel = true;
        Set<Integer> before = sizes();
        playTo(SeasonFlowOrder.recruitingWeek(league.regSeasonWeeks));
        assertEquals("everyone who went up was replaced", before, sizes());
    }

    private static Team loser(Game g) {
        return g.homeScore > g.awayScore ? g.awayTeam : g.homeTeam;
    }

    /** What the history page says of his season, a conference title aside. */
    private static String honor(Team t) {
        return RecordBook.campaigns(t).get(0).honor().replace(", conference champions", "");
    }

    private Set<Integer> sizes() {
        Set<Integer> out = new HashSet<>();
        for (Conference c : league.getConferences()) if (c.hasTitleRace()) out.add(c.confTeams.size());
        return out;
    }

    @Test
    public void savesNameTheFormat_andOlderOnesStillLoad() {
        for (PlayoffFormat f : PlayoffFormat.values()) {
            league.playoffFormat = f;
            String line = league.settingsRecord().toSaveLine();
            assertEquals(f, LeagueRecord.Settings.fromSaveLine(line).playoffFormat());
        }
        assertEquals(PlayoffFormat.FOUR, LeagueRecord.Settings.fromSaveLine("expandedPlayoffs=0").playoffFormat());
        assertEquals(PlayoffFormat.TWELVE, LeagueRecord.Settings.fromSaveLine("expandedPlayoffs=1").playoffFormat());
    }
}
