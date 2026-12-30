package simulation;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.List;

import positions.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The schemes page: plain words, a fair price for each scheme, and a staff that can do the choosing. */
public class SchemeRoomTest {

    @Rule
    public final TemporaryFolder tmp = new TemporaryFolder();
    private final FileSystemResourceProvider resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
    private League league;
    private Team user;

    @Before
    public void setUp() {
        league = new PerfBenchmark(resources).newLeague(71);
        user = league.userTeam;
        user.setUserControlled(true);
    }

    @Test
    public void everySchemeIsExplained_andTheBestComesFirst() {
        SchemeRoom room = new SchemeRoom(user);
        for (boolean offense : new boolean[]{true, false}) {
            List<SchemeRoom.Option> ranked = room.ranked(offense);
            assertEquals(1, ranked.stream().filter(SchemeRoom.Option::pick).count());
            for (int i = 0; i < ranked.size(); i++) {
                SchemeRoom.Option o = ranked.get(i);
                if (i > 0) assertTrue(ranked.get(i - 1).worth() >= o.worth());
                assertFalse(o.verdict().isEmpty());
                assertTrue(o.profile(), o.profile().contains("Beats ") || o.profile().contains("Struggles with "));
                assertTrue(o.why(), o.why().matches("Matchup \\S+?(, your players \\S+?)?(, your staff \\S+?)?\\. .+\\."));
            }
        }
        for (SchemeRoom.Option o : new SchemeRoom(user, null).ranked(true)) {
            assertEquals("", o.verdict());
            assertFalse(o.pick());
        }
        assertEquals("", new SchemeRoom(user, null).advice());
    }

    @Test
    public void noSchemeIsBestOrWorstAgainstEverything() {
        for (boolean offense : new boolean[]{true, false}) {
            int count = offense ? Team.OFFENSE_PLAYBOOKS : Team.DEFENSE_PLAYBOOKS;
            int against = offense ? Team.DEFENSE_PLAYBOOKS : Team.OFFENSE_PLAYBOOKS;
            for (int i = 0; i < count; i++) {
                double sum = 0;
                for (int j = 0; j < against; j++) sum += SchemeMatchup.matchup(offense, i, j);
                assertTrue("within a point of average", Math.abs(sum / against) <= 1);
            }
        }
        assertEquals("Multiple Pro", PlaybookOffense.forIndex(SchemeMatchup.safest(true)).getStratName());
        assertEquals("Multiple 4-2-5", PlaybookDefense.forIndex(SchemeMatchup.safest(false)).getStratName());
    }

    @Test
    public void thePlayersCount() {
        rate("RB", 95);
        rate("QB", 60);
        rate("WR", 60);
        assertTrue(SchemeMatchup.playerFit(user, true, 1) > 1);  // Power Spread
        assertTrue(SchemeMatchup.playerFit(user, true, 3) < -1); // Air Raid
        assertEquals(0, SchemeMatchup.playerFit(user, false, 1), 0);
        for (String position : new String[]{"RB", "QB", "WR"}) rate(position, 75);
        for (Player p : user.getPositionList("QB")) p.ratAttr4 = 95;
        double fast = SchemeMatchup.playerFit(user, true, 4);
        for (Player p : user.getPositionList("QB")) p.ratAttr4 = 50;
        assertTrue("Zone Read wants a runner", fast > SchemeMatchup.playerFit(user, true, 4) + 1.5);
    }

    private void rate(String position, int rating) {
        for (Player p : user.getPositionList(position)) p.ratOvr = rating;
    }

    @Test
    public void theStaffAnswersEveryOpponent_untilTheUserPicks() throws Exception {
        SchemeRoom room = new SchemeRoom(user);
        room.setStaffChooses(true);
        assertFalse(room.staffWouldChange());
        SeasonController c = new SeasonController(league, GameUiBridge.NO_OP);
        for (int week = 0; week < 6; week++) {
            PerfBenchmark.step(league, c);
            SchemeRoom now = new SchemeRoom(user);
            assertNull("week " + league.currentWeek, now.better(true));
            assertNull("week " + league.currentWeek, now.better(false));
            assertFalse(CoachAgenda.of(league).stream().anyMatch(i -> i.target() == CoachAgenda.Target.SCHEMES));
        }

        File file = tmp.newFile();
        assertTrue(league.saveLeague(file));
        League loaded = new League(file, resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), false);
        assertTrue(new SchemeRoom(loaded.userTeam).staffChooses());

        int other = (user.getPlaybookOffNum() + 1) % Team.OFFENSE_PLAYBOOKS;
        room.choose(true, other);
        assertFalse("a pick by hand takes the job back", room.staffChooses());
        PerfBenchmark.step(league, c);
        assertEquals(other, user.getPlaybookOffNum());
        assertNotEquals("", new SchemeRoom(user).advice());
    }
}
