package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

import positions.Player;

/** The to-do list and the other figures both home pages show. */
public class HomePageTest {

    private League league;
    private Team user;

    @Before
    public void setUp() {
        PlatformLog.setDebugEnabled(false);
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(4711);
        user = league.userTeam;
        for (Team t : league.getTeamList()) t.curePlayers();
    }

    private CoachAgenda.Item find(CoachAgenda.Target target) {
        return CoachAgenda.of(league).stream().filter(i -> i.target() == target).findFirst().orElse(null);
    }

    @Test
    public void preseason_asksForRedshirtsAndPracticeUntilTheyClose() {
        league.currentWeek = 0;
        user.practiceFocus = PracticeFocus.BALANCED;
        assertNotNull(find(CoachAgenda.Target.REDSHIRTS));
        assertNotNull(find(CoachAgenda.Target.PRACTICE));
        league.currentWeek = 3;
        assertNull(find(CoachAgenda.Target.REDSHIRTS));
        assertNull(find(CoachAgenda.Target.PRACTICE));
    }

    @Test
    public void aHurtPlayer_isAskedAboutOnlyWhileUndecidedAndWhileGamesRemain() {
        league.currentWeek = 5;
        Player p = user.getAllPlayers().get(0);
        p.injury = new Injury(1, Injury.Type.values()[0].title, p);
        p.isInjured = true;
        user.addPlayerInjured(p);
        assertTrue(Injuries.canPlayHurt(p));
        assertEquals("Play or sit a hurt player", find(CoachAgenda.Target.INJURIES).title());
        assertTrue(find(CoachAgenda.Target.INJURIES).detail().contains(p.name));

        for (Game g : user.getGameSchedule()) g.hasPlayed = true;
        assertNull("no game left to play in", find(CoachAgenda.Target.INJURIES));
        for (Game g : user.getGameSchedule()) g.hasPlayed = false;

        p.isInjured = false; // cleared to play hurt
        assertNull(find(CoachAgenda.Target.INJURIES));
    }

    @Test
    public void aPositionWithoutEnoughHealthyPlayers_isFlagged() {
        league.currentWeek = 5;
        assertNull(find(CoachAgenda.Target.DEPTH_CHART));
        for (Player p : user.getPositionList("K")) p.isSuspended = true;
        assertEquals("Short at K", find(CoachAgenda.Target.DEPTH_CHART).title());
    }

    @Test
    public void aSchemeTheNextOpponentHandles_isFlaggedUntilTheBetterOneRuns() {
        league.currentWeek = 5;
        SchemeRoom room = new SchemeRoom(user);
        int worst = 0;
        for (SchemeRoom.Option o : room.options(true)) {
            if (o.worth() < room.options(true).get(worst).worth()) worst = o.index();
        }
        room.choose(false, room.better(false) != null ? room.better(false).index() : user.getPlaybookDefNum());
        room.choose(true, worst);
        CoachAgenda.Item item = find(CoachAgenda.Target.SCHEMES);
        assertEquals("Look at your offensive scheme", item.title());
        assertTrue(item.detail(), item.detail().matches(room.better(true).name() + " is worth \\d+\\.\\d pts more against .+\\."));
        room.choose(true, room.better(true).index());
        assertNull(find(CoachAgenda.Target.SCHEMES));
    }

    @Test
    public void readingIt_leavesTheRandomSequenceAlone() {
        SimRandom.bind(99);
        double expected = SimRandom.nextDouble();
        SimRandom.bind(99);
        for (int week = 0; week < 8; week++) {
            league.currentWeek = week;
            CoachAgenda.of(league);
        }
        RosterOutlook.of(user);
        assertEquals(expected, SimRandom.nextDouble(), 0);
    }

    @Test
    public void winChance_addsUpAndFollowsRatingsAndHomeField() {
        Game g = new TeamHomeView(user).nextGame();
        assertEquals(100, WinChance.percent(g, g.homeTeam) + WinChance.percent(g, g.awayTeam), 1);
        g.homeTeam.teamOffTalent = g.awayTeam.teamOffTalent = 80;
        g.homeTeam.teamDefTalent = g.awayTeam.teamDefTalent = 80;
        assertEquals("home teams win about 6 in 10 even games", 61, WinChance.percent(g, g.homeTeam), 1);
        g.awayTeam.teamOffTalent = 95;
        assertTrue(WinChance.percent(g, g.awayTeam) > 80);
    }

    @Test
    public void rosterOutlook_countsSeniorsAsGone() {
        List<Player> qbs = List.copyOf(user.getPositionList("QB"));
        for (Player p : qbs) {
            p.year = 4;
            p.isRedshirt = false;
            p.isMedicalRS = false;
        }
        RosterOutlook.Need first = RosterOutlook.of(user).stream().filter(n -> n.position().equals("QB")).findFirst().orElseThrow();
        assertEquals(0, first.returning());
        assertEquals(RosterRules.MIN_QBS, first.missing());
        qbs.get(0).isRedshirt = true;
        assertEquals(1, RosterOutlook.of(user).stream().filter(n -> n.position().equals("QB")).findFirst().orElseThrow().returning());
    }

    @Test
    public void everyTeam_hasAHomePageFromTheFirstWeek() {
        for (int week : new int[]{0, 1}) {
            league.currentWeek = week;
            for (Team t : league.getTeamList()) {
                TeamHomeView view = new TeamHomeView(t);
                assertNull(view.lastResult());
                assertTrue(view.week(view.nextGame()) >= 1);
                assertFalse(view.injuries().isEmpty());
                assertFalse(view.suspensions().isEmpty());
            }
        }
    }

    @Test
    public void lastResult_isWrittenFromEachSide() {
        Game g = new TeamHomeView(user).nextGame();
        g.hasPlayed = true;
        g.homeScore = 31;
        g.awayScore = 21;
        assertEquals("beat " + g.awayTeam.getName() + " 31-21", new TeamHomeView(g.homeTeam).lastResult());
        assertEquals("lost to " + g.homeTeam.getName() + " 31-21", new TeamHomeView(g.awayTeam).lastResult());
    }
}
