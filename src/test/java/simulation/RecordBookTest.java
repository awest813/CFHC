package simulation;

import org.junit.BeforeClass;
import org.junit.Test;

import positions.Player;
import staff.Staff;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

/** What the history, record and awards screens say, checked against two played seasons. */
public class RecordBookTest {

    private static League league;
    private static int firstYear;

    @BeforeClass
    public static void playTwoSeasons() {
        FileSystemResourceProvider r = new FileSystemResourceProvider(System.getProperty("user.dir"));
        SimRandom.pinNextSeed(77L);
        league = new League(r.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                r.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), r.getString(PlatformResourceProvider.KEY_CONFERENCES),
                r.getString(PlatformResourceProvider.KEY_TEAMS), r.getString(PlatformResourceProvider.KEY_BOWLS), false, false);
        league.setPlatformResourceProvider(r);
        league.userTeam = league.getTeamList().get(0);
        league.userTeam.setupUserCoach("Book Keeper");
        firstYear = league.getYear();
        assertTrue("nothing is listed before it is set", RecordBook.league(league).isEmpty());
        SeasonController c = new SeasonController(league, GameUiBridge.NO_OP);
        for (int s = 0; s < 2; s++) {
            for (int g = 0; g < 60 && !SeasonFlowOrder.isRecruitingGate(league.currentWeek, league.regSeasonWeeks); g++) c.advanceWeek();
            assertTrue(c.autoCompleteRecruiting());
        }
    }

    @Test
    public void everyRecordIsDatedInASeasonThatWasPlayed() {
        List<RecordBook.Section> book = RecordBook.league(league);
        assertTrue(book.size() >= 4);
        for (RecordBook.Section s : book) {
            for (RecordBook.Entry e : s.entries()) {
                assertFalse(e.label(), e.holder().contains("%"));
                String[] years = e.year().split("\\D+");
                int last = Integer.parseInt(years[years.length - 1]);
                assertTrue(s.title() + " " + e, last >= firstYear && last <= firstYear + 1);
            }
        }
    }

    @Test
    public void seasonsListTheChampionAndTheWholePoll() {
        List<RecordBook.Season> seasons = RecordBook.seasons(league);
        assertEquals(2, seasons.size());
        assertEquals("latest first", firstYear + 1, seasons.get(0).year());
        for (RecordBook.Season s : seasons) {
            assertNotNull(league.findTeam(s.champion()));
            assertEquals(25, s.top25().size());
            assertTrue(s.championRecord(), s.championRecord().matches("\\d+-\\d+"));
        }
    }

    @Test
    public void everySchoolAndCoachHasReadableSeasons() {
        for (Team t : league.getTeamList()) {
            List<RecordBook.Campaign> seasons = RecordBook.campaigns(t);
            assertEquals(t.getName(), 2, seasons.size());
            assertEquals(firstYear + 1, seasons.get(0).year());
            assertEquals(t.getName(), seasons.get(0).team());
            for (Staff s : List.of(t.getHeadCoach(), t.getOC(), t.getDC())) {
                long lines = s.history.stream().filter(l -> l != null && l.contains("#")).count();
                assertEquals(s.name + " " + s.history, lines, RecordBook.campaigns(s).size());
            }
        }
    }

    @Test
    public void leadersAreInOrderAndTiesShareARank() {
        for (RecordBook.SchoolStat stat : RecordBook.SchoolStat.values()) check(stat.toString(), RecordBook.schools(league, stat));
        for (RecordBook.CoachStat stat : RecordBook.CoachStat.values()) check(stat.toString(), RecordBook.coaches(league, stat));
        assertEquals("two champions, or one twice", 2, RecordBook.schools(league, RecordBook.SchoolStat.NATIONAL_TITLES).stream()
                .mapToInt(l -> Integer.parseInt(l.value())).sum());
    }

    private static void check(String what, List<RecordBook.Leader> leaders) {
        RecordBook.Leader last = null;
        for (int i = 0; i < leaders.size(); i++) {
            RecordBook.Leader l = leaders.get(i);
            if (last == null) assertEquals(what, 1, l.rank());
            else if (l.value().equals(last.value()) && !l.value().contains("%")) assertEquals(what, last.rank(), l.rank());
            assertTrue(what, l.rank() <= i + 1);
            last = l;
        }
    }

    @Test
    public void linemenBlockAndFreshmenAreFreshmen() {
        for (Player p : LeagueAwards.linemen(league)) assertEquals("OL", p.position);
        for (Player p : LeagueAwards.freshmen(league)) {
            assertTrue(p.name, p.year <= 1);
            assertNotEquals("K", p.position);
        }
    }

    @Test
    public void anHonorTeamNeverNamesAPlayerTwice() {
        for (AwardsView.HonorTeam t : AwardsView.of(league).teams()) {
            Set<Player> seen = new HashSet<>();
            for (AwardsView.Candidate c : t.members()) assertTrue(t.title() + " " + c.name(), seen.add(c.player()));
        }
    }

    @Test
    public void aBetterMarkReplacesARecordAndAWorseOneDoesNot() {
        RecordTable t = new RecordTable();
        String key = RecordBook.keys().iterator().next();
        t.checkRecord(key, 0, "Nobody%AAA", 2030);
        assertNull("zero is not a record", t.get(key));
        t.checkRecord(key, 100, "First Holder%AAA", 2030);
        t.checkRecord(key, 90, "Second Holder%BBB", 2031);
        assertEquals("First Holder%AAA", t.get(key).holder());
        t.checkRecord(key, 110, "Third Holder%BBB", 2032);
        assertEquals("Third Holder%BBB", t.get(key).holder());
        assertEquals(1, t.brokenRecords(2032, "BBB").size());
        assertTrue(t.brokenRecords(2031, "BBB").isEmpty());
        t.addRecord(new DataRecord(key, 0, "XXX%XXX", 0));
        assertEquals("an unset record of an old save changes nothing", 110f, t.get(key).value(), 0f);
    }

    @Test
    public void renamingASchoolRenamesItsPast() {
        RecordTable t = new RecordTable();
        t.checkRecord("Team PPG", 50, "Old Name%OLD", 2030);
        t.checkRecord("Pass Yards", 4000, "Cole Hart%OLD", 2030);
        t.checkRecord("Rush Yards", 2000, "Dee Fox%OTH", 2030);
        t.rename("Old Name", "OLD", "New Name", "NEW");
        assertEquals("New Name%NEW", t.get("Team PPG").holder());
        assertEquals("Cole Hart%NEW", t.get("Pass Yards").holder());
        assertEquals("Dee Fox%OTH", t.get("Rush Yards").holder());
    }
}
