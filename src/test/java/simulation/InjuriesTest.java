package simulation;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import positions.Player;

/** Who gets hurt, and playing through it. */
public class InjuriesTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private FileSystemResourceProvider resources;
    private League league;
    private Team user;
    private Team other;

    @Before
    public void setUp() {
        PlatformLog.setDebugEnabled(false);
        resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        league = new PerfBenchmark(resources).newLeague(4711);
        league.currentWeek = 5;
        user = league.getTeamList().get(3);
        other = league.getTeamList().get(4);
        league.userTeam.setUserControlled(false);
        league.userTeam = user;
        user.setUserControlled(true);
        other.setUserControlled(false);
        for (Team t : List.of(user, other)) t.curePlayers();
    }

    private static Injury hurt(Player p, Injury.Type type, int weeks) {
        p.injury = new Injury(weeks, type.title, p);
        p.team.addPlayerInjured(p);
        p.team.sortPlayers();
        return p.injury;
    }

    private static int[] ratings(Player p) {
        return new int[]{p.ratAttr1, p.ratAttr2, p.ratAttr3, p.ratAttr4, p.ratOvr};
    }

    @Test
    public void everyPositionOnTheField_getsHurtAtASimilarRate() {
        Map<String, Integer> hurt = new HashMap<>();
        int seasonEnding = 0;
        int total = 0;
        List<Team> teams = league.getTeamList();
        for (int i = 0; i < 900; i++) {
            Team h = teams.get(i % teams.size());
            Team a = teams.get((i + 7) % teams.size());
            h.curePlayers();
            a.curePlayers();
            new Game(h, a, "OOC").playGame();
            for (Team t : List.of(h, a)) {
                for (Player p : t.getPlayersInjured()) {
                    if (p.injury == null) continue;
                    hurt.merge(p.position, 1, Integer::sum);
                    total++;
                    if (p.injury.isSeasonEnding()) seasonEnding++;
                }
            }
        }
        for (String pos : new String[]{"QB", "RB", "WR", "TE", "OL", "DL", "LB", "CB", "S"}) {
            double each = hurt.getOrDefault(pos, 0)
                    / (double) teams.get(0).startersAt(Team.recruitPositionIndex(pos)) / (total / 24.0);
            assertTrue(pos + " injuries against the average: " + each, each > 0.5 && each < 1.7);
        }
        double share = seasonEnding / (double) total;
        assertTrue("season-ending share " + share, share > 0.02 && share < 0.10);
    }

    @Test
    public void onlyPlayersCloseToHealthy_canPlayHurt() {
        Player p = user.getTeamRBs().get(0);
        hurt(p, Injury.Type.HAMSTRING, 3);
        assertFalse(Injuries.canPlayHurt(p));
        assertFalse(Injuries.setPlaying(p, true));
        hurt(p, Injury.Type.HAMSTRING, 2);
        assertTrue(Injuries.canPlayHurt(p));
        hurt(p, Injury.Type.CONCUSSION, 1);
        assertFalse("never with a concussion", Injuries.canPlayHurt(p));
    }

    @Test
    public void playingHurt_costsRatingsForTheGameOnly() {
        Player p = user.getTeamRBs().get(0);
        hurt(p, Injury.Type.ANKLE_SPRAIN, 1);
        int[] healthy = ratings(p);
        int hurtRating = Injuries.ratingHurt(p);
        assertTrue(hurtRating < p.ratOvr);
        assertArrayEquals("asking changes nothing", healthy, ratings(p));

        assertTrue(Injuries.setPlaying(p, true));
        assertTrue(Game.canPlay(p));
        assertTrue(Injuries.isPlayingHurt(p));
        Injuries.GameToll toll = Injuries.beforeGame(user, other, false);
        assertEquals(hurtRating, p.ratOvr);
        assertTrue("an ankle costs speed most", healthy[3] - p.ratAttr4 > healthy[1] - p.ratAttr2);
        toll.settle();
        assertArrayEquals(healthy, ratings(p));
    }

    @Test
    public void playingHurt_sometimesMakesItWorse() {
        Player p = user.getTeamRBs().get(0);
        int worse = 0;
        int n = 600;
        for (int i = 0; i < n; i++) {
            p.ratDurability = 70;
            hurt(p, Injury.Type.ANKLE_SPRAIN, 2);
            Injuries.setPlaying(p, true);
            Injuries.GameToll toll = Injuries.beforeGame(user, other, false);
            p.gameSnaps = 20;
            toll.settle();
            if (p.isInjured) {
                worse++;
                assertTrue(p.injury.getDuration() > 2);
                user.healInjury(1);
                assertTrue("this week's healing does not count", p.injury.getDuration() > 2);
            }
        }
        double rate = worse / (double) n;
        assertEquals(0.32, rate, 0.07);
    }

    @Test
    public void userPlayers_sitUntilAsked_andCpuCoachesDecideForThemselves() {
        Player mine = user.getTeamQBs().get(0);
        hurt(mine, Injury.Type.ANKLE_SPRAIN, 1);
        Player his = other.getTeamQBs().get(0);
        for (Player q : other.getTeamQBs()) if (q != his) q.ratOvr = 40;
        hurt(his, Injury.Type.ANKLE_SPRAIN, 1);
        Injuries.GameToll toll = Injuries.beforeGame(user, other, true);
        assertFalse(Injuries.isPlayingHurt(mine));
        assertTrue("far better than his backup", Injuries.isPlayingHurt(his));
        toll.settle();
        assertFalse("decided again next week", Injuries.isPlayingHurt(his));

        for (Player q : other.getTeamQBs()) if (q != his) q.ratOvr = 99;
        Injuries.beforeGame(user, other, true).settle();
        assertFalse(Injuries.isPlayingHurt(his));
    }

    @Test
    public void healing_countsGamesMissed() {
        Player p = user.getTeamWRs().get(0);
        p.injury = new Injury(p, Injury.Type.BACK);
        int weeks = p.injury.getDuration();
        user.healInjury(1);
        assertEquals("the week he was hurt", weeks, p.injury.getDuration());
        for (int i = 0; i < weeks; i++) {
            assertNotNull(p.injury);
            user.healInjury(1);
        }
        assertNull(p.injury);
        assertFalse(p.isInjured);
    }

    @Test
    public void earlySeasonEndingInjury_isAMedicalRedshirt() {
        Player p = user.getTeamWRs().get(5);
        p.wasRedshirt = false;
        league.currentWeek = 2;
        int potential = p.ratPot;
        p.injury = new Injury(p, Injury.Type.ACL);
        assertTrue(p.isMedicalRS);
        assertTrue(p.ratPot <= potential && p.ratPot >= potential - 5);
        assertFalse(Injuries.canPlayHurt(p));
        assertEquals("Torn ACL (season) Med RS", p.injury.toString());
    }

    @Test
    public void save_keepsAPlayerPlayingHurt() throws Exception {
        Player p = user.getTeamRBs().get(0);
        hurt(p, Injury.Type.ANKLE_SPRAIN, 2);
        assertTrue(Injuries.setPlaying(p, true));
        File save = tmp.newFile("hurt.cfb");
        assertTrue(league.saveLeague(save));
        League loaded = new League(save,
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), GameUiBridge.NO_OP, true);
        Player q = null;
        for (Player r : loaded.findTeam(user.getName()).getTeamRBs()) if (r.injury != null) q = r;
        assertNotNull(q);
        assertTrue(Injuries.isPlayingHurt(q));
        assertEquals(2, q.injury.getDuration());
        assertEquals(Injury.Area.LEGS, q.injury.area());
    }

    @Test
    public void report_offersTheRightChoice() {
        InjuryReportView view = new InjuryReportView(user);
        assertEquals("Nobody is hurt", view.summary());
        Player can = user.getTeamLBs().get(3);
        hurt(user.getTeamQBs().get(0), Injury.Type.HAND, 5);
        hurt(can, Injury.Type.RIBS, 1);
        assertEquals("2 hurt, 1 can play", view.summary());
        assertEquals("the decision comes first", can, view.players().get(0));
        assertEquals("Play Him Hurt", view.action(can));
        assertNull(view.action(user.getTeamQBs().get(user.getTeamQBs().size() - 1)));
        assertTrue(view.toggle(can));
        assertEquals("Sit Him Down", view.action(can));
        assertEquals("Playing hurt", InjuryReportView.status(can));
        assertTrue(view.details(can).contains("Chance he makes it worse"));
    }

    @Test
    public void suspension_neverEndsACareerOrRewardsTheProgram() {
        Player p = user.getTeamCBs().get(0);
        p.character = 80;
        p.ratPot = 6;
        int score = user.getTeamDisciplineScore();
        user.disciplineAction(p, "Drugs", 14, 1);
        assertEquals(0, p.ratPot);
        assertTrue(user.getTeamDisciplineScore() < score);
    }
}
