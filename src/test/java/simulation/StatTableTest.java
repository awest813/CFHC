package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

import positions.Player;

/** The stat tables on player and coach cards. */
public class StatTableTest {

    private League league;

    @Before
    public void playFiveWeeks() {
        PlatformLog.setDebugEnabled(false);
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(4711);
        league.currentWeek = 1;
        for (int i = 0; i < 5; i++) league.playWeek();
    }

    private static void assertFull(String who, StatTable table) {
        for (List<String> row : table.rows()) {
            assertEquals(who + " " + table.title() + " " + row, table.columns().size() + 1, row.size());
            for (String cell : row) assertFalse(who + " " + row, cell.isBlank() || cell.contains("NaN"));
        }
    }

    @Test
    public void everyRow_fillsEveryColumn_atEveryPosition() {
        int tables = 0;
        for (Team t : league.getTeamList()) {
            for (Player p : t.getAllPlayers()) {
                for (StatTable table : p.getStatTables()) {
                    assertFull(p.position, table);
                    tables++;
                }
                assertFull(p.position, p.getRateTable());
                assertEquals(List.of("Season", "Career"), p.getRateTable().columns());
                assertFalse(p.position + " has key numbers", p.getRateTable().rows().isEmpty());
            }
        }
        assertTrue(tables > 1000);
    }

    private Player starter(String position) {
        return league.userTeam.getPositionList(position).stream().filter(p -> p.getGames() > 0).findFirst().orElseThrow();
    }

    private static List<List<String>> rows(Player p, String title) {
        return p.getStatTables().stream().filter(t -> t.title().equals(title)).findFirst().orElseThrow().rows();
    }

    @Test
    public void aDefender_keepsHisCareerBetweenSeasons_withoutAnEmptySeasonRow() {
        Player lb = starter("LB");
        assertEquals("this season and career", 2, rows(lb, "Defense").size());
        String career = String.valueOf(lb.getCareerTackles());

        lb.seasonStatstoCareer();
        lb.year++;
        List<List<String>> after = rows(lb, "Defense");
        assertEquals("the season just played and career", 2, after.size());
        assertEquals(String.valueOf(league.getYear()), after.get(0).get(0));
        assertEquals("Career", after.get(1).get(0));
        assertEquals(career, after.get(1).get(3));
        assertEquals("no games yet this season", "-", lb.getRateTable().rows().get(0).get(1));
    }

    @Test
    public void aRedshirtSeason_hasItsRow() {
        Player lb = starter("LB");
        lb.seasonStatstoCareer(); // class year stays the same
        assertEquals(2, rows(lb, "Defense").size());
    }

    @Test
    public void percentSigns_onlyOnPercentages() {
        for (String position : List.of("CB", "LB", "K")) {
            for (List<String> row : starter(position).getRateTable().rows()) {
                boolean percent = row.get(0).equals("Targets stopped") || position.equals("K");
                assertEquals(row.toString(), percent, row.get(1).endsWith("%"));
                assertEquals(row.toString(), percent, row.get(2).endsWith("%"));
            }
        }
    }

    @Test
    public void aCoachsPostseason_isWonAndLost() {
        StatTable table = league.userTeam.getHeadCoach().getPostseasonTable();
        assertFull("HC", table);
        assertEquals(3, table.rows().size());
        assertEquals("None", league.userTeam.getHeadCoach().getPlayerHonors());
    }
}
