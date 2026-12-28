package simulation;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import positions.Player;

import static org.junit.Assert.*;

/** The coach's lineup, redshirts and the preseason outlook. */
public class DepthChartOrderTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private League league;
    private Team user;

    @Before
    public void setUp() {
        FileSystemResourceProvider r = new FileSystemResourceProvider(System.getProperty("user.dir"));
        SimRandom.pinNextSeed(41L);
        league = new League(r.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                r.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), r.getString(PlatformResourceProvider.KEY_CONFERENCES),
                r.getString(PlatformResourceProvider.KEY_TEAMS), r.getString(PlatformResourceProvider.KEY_BOWLS), false, false);
        league.setPlatformResourceProvider(r);
        user = league.getTeamList().get(0);
        user.setUserControlled(true);
        league.userTeam = user;
    }

    private static List<String> names(Team t, String pos) {
        return t.getPositionList(pos).stream().map(p -> p.name).collect(Collectors.toList());
    }

    private static DepthChart.Unit unit(Team t, String pos) {
        return DepthChart.of(t).stream().filter(u -> u.position().equals(pos)).findFirst().orElseThrow();
    }

    @Test
    public void theCoachsOrderHoldsThroughInjuriesSuspensionsAndSorting() {
        Player star = user.getPositionList("WR").get(0);
        Player second = user.getPositionList("WR").get(1);
        assertTrue(DepthChart.moveUp(user, second));
        List<String> order = names(user, "WR");
        assertEquals(second.name, order.get(0));

        user.sortPlayers();
        assertEquals(order, names(user, "WR"));

        Player third = user.getPositionList("WR").get(2);
        third.injury = new Injury(2, "Ankle sprain", third);
        user.sortByPosition(third);
        assertEquals("a hurt player stands behind the others", third, user.getPositionList("WR").get(order.size() - 1));
        third.injury = null;
        third.isInjured = false;
        user.sortByPosition(third);
        assertEquals("and gets his place back", order, names(user, "WR"));

        star.isSuspended = true;
        user.sortPlayers();
        star.isSuspended = false;
        user.sortPlayers();
        assertEquals(order, names(user, "WR"));
        assertTrue(unit(user, "WR").ordered());

        DepthChart.reset(user, "WR");
        assertEquals(star, user.getPositionList("WR").get(0));
        assertFalse(unit(user, "WR").ordered());
    }

    @Test
    public void aHurtStarterKeepsHisPlaceWhileOthersMove() {
        Player star = user.getPositionList("LB").get(0);
        star.injury = new Injury(1, "Ankle sprain", star);
        user.sortByPosition(star);
        Player down = user.getPositionList("LB").get(3);
        assertTrue(DepthChart.moveUp(user, down));
        star.injury = null;
        star.isInjured = false;
        user.sortByPosition(star);
        assertEquals(star, user.getPositionList("LB").get(0));
    }

    @Test
    public void nobodyMovesPastTheTopOrWhileOut() {
        assertFalse(DepthChart.canMoveUp(user, user.getPositionList("QB").get(0)));
        Player last = user.getPositionList("QB").get(2);
        last.isRedshirt = true;
        user.sortPlayers();
        assertFalse(DepthChart.moveUp(user, last));
        List<DepthChart.Slot> slots = unit(user, "QB").slots();
        assertEquals(DepthChart.Role.OUT, slots.get(slots.size() - 1).role());
    }

    @Test
    public void theOrderIsSavedAndEndsWithTheSeason() throws Exception {
        DepthChart.moveUp(user, user.getPositionList("CB").get(2));
        DepthChart.moveUp(user, user.getPositionList("QB").get(1));
        List<String> cbs = names(user, "CB");
        File save = tmp.newFile("depth.cfb");
        assertTrue(league.saveLeague(save));
        FileSystemResourceProvider r = new FileSystemResourceProvider(System.getProperty("user.dir"));
        League loaded = new League(save, r.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                r.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), GameUiBridge.NO_OP, false);
        Team again = loaded.findTeam(user.getName());
        again.sortPlayers();
        assertEquals(cbs, names(again, "CB"));
        assertTrue(unit(again, "QB").ordered());
        assertFalse(unit(again, "S").ordered());

        again.advanceSeasonPlayers();
        for (DepthChart.Unit u : DepthChart.of(again)) assertFalse(u.position(), u.ordered());
    }

    @Test
    public void redshirtsHaveOneSetOfRules() {
        List<Redshirts.Candidate> candidates = Redshirts.candidates(user);
        assertFalse(candidates.isEmpty());
        assertEquals("young players who would not play come first", "Good candidate", candidates.get(0).advice());
        int set = 0;
        for (Redshirts.Candidate c : candidates) if (Redshirts.set(user, c.player(), true)) set++;
        assertEquals(Redshirts.LIMIT, set);
        for (int i = 0; i < Team.RECRUIT_POSITIONS.length; i++) {
            int left = 0;
            for (Player p : user.getPositionList(Team.RECRUIT_POSITIONS[i])) if (!p.isRedshirt) left++;
            assertTrue(Team.RECRUIT_POSITIONS[i], left >= user.playingAt(i));
        }
        Player back = Redshirts.redshirting(user).get(0);
        assertTrue(Redshirts.set(user, back, false));
        league.currentWeek = 1;
        assertFalse("the window has closed", Redshirts.set(user, back, true));
        assertFalse(Redshirts.set(user, Redshirts.redshirting(user).get(0), false));
    }

    @Test
    public void onlyLastSeasonsRedshirtsAreListed() {
        Player p = Redshirts.candidates(user).get(0).player();
        Redshirts.set(user, p, true);
        user.addRedshirt("QB Long Gone  [70]");
        int year = p.year;
        user.advanceSeasonPlayers();
        assertEquals("he keeps his year", year, p.year);
        List<String> kept = new ArrayList<>(user.getRedshirtList());
        assertTrue(kept.toString(), kept.stream().anyMatch(s -> s.contains(p.name)));
        assertTrue(kept.toString(), kept.stream().noneMatch(s -> s.contains("Long Gone")));
    }

    @Test
    public void theOutlookPlacesEverySchoolOnceInItsConference() {
        for (Conference c : league.getConferences()) {
            List<String> places = new ArrayList<>();
            for (Team t : c.confTeams) {
                league.userTeam = t;
                SeasonOutlook o = SeasonOutlook.of(league);
                places.add(o.conference().split(" ")[0]);
                String[] record = o.record().split("-");
                assertEquals(League.REGULAR_SEASON_GAMES, Integer.parseInt(record[0]) + Integer.parseInt(record[1]));
            }
            for (int i = 1; i <= c.confTeams.size(); i++) assertTrue(c.confName + places, places.contains(AwardText.ordinal(i)));
        }
        league.userTeam = user;
    }
}
