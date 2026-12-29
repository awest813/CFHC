package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import java.util.List;

public class LeaderboardsTest {

    private static League league;

    @BeforeClass
    public static void playHalfASeason() {
        PlatformLog.setDebugEnabled(false);
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(909);
        for (Leaderboards.PlayerStat stat : Leaderboards.PlayerStat.values()) {
            assertTrue(stat + " before a game", Leaderboards.players(league, stat).isEmpty());
        }
        SeasonController controller = new SeasonController(league, GameUiBridge.NO_OP);
        for (int i = 0; i < 7; i++) controller.advanceWeek();
    }

    @Test
    public void everySchoolIsRankedByEveryStat() {
        for (Leaderboards.TeamStat stat : Leaderboards.TeamStat.values()) {
            List<Leaderboards.Row> rows = Leaderboards.teams(league, stat);
            assertEquals(stat.toString(), league.getTeamList().size(), rows.size());
            assertEquals(1, rows.get(0).rank());
            assertEquals(1, rows.stream().filter(Leaderboards.Row::yours).count());
        }
        List<Leaderboards.Row> defenses = Leaderboards.teams(league, Leaderboards.TeamStat.POINTS_ALLOWED);
        assertTrue("fewest first", Double.parseDouble(defenses.get(0).value()) < Double.parseDouble(defenses.get(99).value()));
    }

    @Test
    public void playersAreBestFirst_andTiesShareARank() {
        for (Leaderboards.PlayerStat stat : Leaderboards.PlayerStat.values()) {
            List<Leaderboards.Row> rows = Leaderboards.players(league, stat);
            for (int i = 1; i < rows.size(); i++) {
                Leaderboards.Row a = rows.get(i - 1);
                Leaderboards.Row b = rows.get(i);
                double before = Double.parseDouble(a.value().replace("%", ""));
                double now = Double.parseDouble(b.value().replace("%", ""));
                assertTrue(stat.toString(), before >= now);
                if (a.value().equals(b.value())) assertEquals(stat.toString(), a.rank(), b.rank());
                else assertTrue(b.rank() > a.rank());
                assertTrue(b.rank() <= 100 || b.yours());
            }
        }
        assertFalse(Leaderboards.players(league, Leaderboards.PlayerStat.RUSH_YARDS).isEmpty());
    }

    @Test
    public void aFewLuckyKicksOrThrows_doNotLeadTheNation() {
        for (Leaderboards.Row r : Leaderboards.players(league, Leaderboards.PlayerStat.FIELD_GOAL_PCT)) {
            assertTrue(r.detail(), r.player().getFGAtt() >= r.team().getWins() + r.team().getLosses());
        }
        for (Leaderboards.Row r : Leaderboards.players(league, Leaderboards.PlayerStat.PASS_RATING)) {
            assertTrue(r.detail(), r.player().getPassAtt() >= 10 * (r.team().getWins() + r.team().getLosses()));
        }
    }
}
