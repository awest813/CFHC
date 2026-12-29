package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import positions.Player;

/** The transfer portal: who enters, where they go, and the user's offers and requests. */
public class TransferPortalTest {

    private static final GameUiBridge NOBODY_ANSWERS = GameUiBridge.NO_OP;

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private FileSystemResourceProvider resources;
    private League league;
    private Team user;

    @Before
    public void openThePortal() {
        PlatformLog.setDebugEnabled(false);
        resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        league = new PerfBenchmark(resources).newLeague(20260);
        user = league.getTeamList().get(20);
        league.userTeam = user;
        user.setUserControlled(true);
        league.currentWeek = SeasonFlowOrder.graduationWeek(league.regSeasonWeeks);
        league.advanceSeason();
        league.currentWeek++;
    }

    private Player find(TransferPortal.Reason why) {
        for (Player p : TransferPortal.players(league)) {
            if (p.team != user && TransferPortal.reason(league, p) == why) return p;
        }
        return null;
    }

    private static boolean onRoster(Team t, Player p) {
        for (Player q : t.getAllPlayers()) {
            if (q == p) return true;
        }
        return false;
    }

    private Team teamOf(Player p) {
        for (Team t : league.getTeamList()) {
            if (onRoster(t, p)) return t;
        }
        return null;
    }

    @Test
    public void entrants_haveAReasonAndLeaveAFullLineup() {
        List<Player> in = TransferPortal.players(league);
        assertTrue("portal size " + in.size(), in.size() > 100 && in.size() < 500);
        for (Player p : in) {
            assertNotNull(TransferPortal.reason(league, p));
            assertTrue("no true freshmen", p.year >= TransferPortal.MIN_YEAR);
            assertFalse(p.name + " is still on a roster", onRoster(p.team, p));
        }
        for (Team t : league.getTeamList()) {
            assertTrue(t.getTransferringPlayers().size() <= TransferPortal.MAX_EXITS);
        }
    }

    @Test
    public void nobodyIsLost_whenTheHostNeverAnswersRequests() {
        List<Player> in = TransferPortal.players(league);
        league.transferPlayers(NOBODY_ANSWERS);
        TransferPortal.settleRequests(league);

        assertTrue(TransferPortal.players(league).isEmpty());
        assertTrue(league.getUserTransferList().isEmpty());
        int fcs = 0;
        for (Player p : in) {
            Team t = teamOf(p);
            if (t == null) {
                fcs++;
            } else {
                assertSame("credited to the team he plays for", t, p.team);
            }
        }
        int fcsLines = 0;
        for (String line : league.transfersList) {
            if (line.contains("(FCS)")) fcsLines++;
        }
        assertEquals("every player without a team left for the FCS", fcsLines, fcs);
        assertTrue("few leave FBS: " + fcs + " of " + in.size(), fcs < in.size() / 5);

        Set<Player> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Team t : league.getTeamList()) {
            for (Player p : t.getAllPlayers()) assertTrue(p.name + " is on two rosters", seen.add(p));
        }
    }

    @Test
    public void onlyDismissedPlayersSitOut() {
        Map<Player, TransferPortal.Reason> why = new IdentityHashMap<>();
        Map<Player, Team> from = new IdentityHashMap<>();
        for (Player p : TransferPortal.players(league)) {
            why.put(p, TransferPortal.reason(league, p));
            from.put(p, p.team);
        }
        league.transferPlayers(NOBODY_ANSWERS);
        TransferPortal.settleRequests(league);
        for (Player p : why.keySet()) {
            Team t = teamOf(p);
            if (t == null || t == from.get(p)) continue;
            assertEquals(p.name, why.get(p) == TransferPortal.Reason.DISMISSED, p.isTransfer);
            if (why.get(p) == TransferPortal.Reason.STEPPING_UP) {
                assertTrue("a bigger stage: " + from.get(p).getTeamPrestige() + " to " + t.getTeamPrestige(),
                        t.getTeamPrestige() >= from.get(p).getTeamPrestige() + TransferPortal.STEP_UP_PRESTIGE);
            }
        }
    }

    @Test
    public void offers_areLimitedAndCanBeWithdrawn() {
        List<Player> takers = new ArrayList<>();
        for (Player p : TransferPortal.players(league)) {
            if (TransferPortal.offerProblem(league, p) == null) takers.add(p);
        }
        int limit = TransferPortal.offerLimit(user);
        assertTrue(takers.size() > limit);
        for (int i = 0; i < limit; i++) assertTrue(TransferPortal.offer(league, takers.get(i)));
        assertEquals(0, TransferPortal.offersLeft(league));
        assertFalse(TransferPortal.offer(league, takers.get(limit)));
        assertTrue(TransferPortal.withdraw(league, takers.get(0)));
        assertTrue(TransferPortal.offer(league, takers.get(limit)));

        league.currentWeek++;
        assertFalse("closed once the week passes", TransferPortal.isOpen(league));
        assertNotNull(TransferPortal.offerProblem(league, takers.get(0)));
    }

    @Test
    public void aBiggerCollective_buysMoreOffers() {
        user.setNilCollectiveLevel(0);
        int base = TransferPortal.offerLimit(user);
        user.setNilCollectiveLevel(9);
        assertEquals(base + 3, TransferPortal.offerLimit(user));
    }

    @Test
    public void nilAndMorale_keepPlayersHome() {
        user.setNilCollectiveLevel(0);
        double poor = TransferPortal.restlessness(user);
        user.setNilCollectiveLevel(10);
        assertTrue(TransferPortal.restlessness(user) < poor * 0.75);
    }

    @Test
    public void highInterestOffers_usuallyLandThePlayer() {
        List<Player> offered = new ArrayList<>();
        for (Player p : TransferPortal.players(league)) {
            if (p.team != user && TransferPortal.interest(league, p) == TransferPortal.Interest.HIGH
                    && TransferPortal.offer(league, p)) {
                offered.add(p);
            }
        }
        assertFalse("somebody is interested", offered.isEmpty());
        league.transferPlayers(NOBODY_ANSWERS);
        int signed = 0;
        for (Player p : offered) {
            if (onRoster(user, p)) signed++;
            assertFalse("an offered player never asks again", TransferPortal.isWaiting(league, p));
        }
        assertTrue(signed + " of " + offered.size() + " signed", signed > 0);
        assertTrue(league.userTransfers.contains("Transfers In:"));
    }

    @Test
    public void interest_readsOnly() {
        String before = SimRandom.exportState();
        for (Player p : TransferPortal.players(league)) TransferPortal.interest(league, p);
        assertEquals(before, SimRandom.exportState());
    }

    @Test
    public void requests_waitForAnAnswerAndAcceptKeepsTheSamePlayer() {
        Player p = find(TransferPortal.Reason.PLAYING_TIME);
        league.userTransferList = new ArrayList<>(List.of(p));
        league.userTransfers = "";
        league.sumTransfers = "";
        assertTrue(TransferPortal.accept(league, p));
        assertTrue(onRoster(user, p));
        assertSame(user, p.team);
        assertFalse("plays right away", p.isTransfer);
        assertFalse("a second answer does nothing", TransferPortal.accept(league, p));
        assertFalse(TransferPortal.decline(league, p));
        assertEquals(1, TransferSummaryLine.playerCount(TransferSummaryLine.parse(league.userTransfers)));
        assertEquals(1, TransferSummaryLine.playerCount(TransferSummaryLine.parse(league.sumTransfers)));
    }

    @Test
    public void declinedPlayer_goesSomewhereElse() {
        Player p = find(TransferPortal.Reason.PLAYING_TIME);
        league.userTransferList = new ArrayList<>(List.of(p));
        league.sumTransfers = "";
        assertTrue(TransferPortal.decline(league, p));
        assertFalse(onRoster(user, p));
        assertNotNull("he found a school", teamOf(p));
    }

    @Test
    public void releasedPlayer_ageUpAndNeverReturnToTheTeamThatCutThem() {
        league.transferPlayers(NOBODY_ANSWERS);
        TransferPortal.settleRequests(league);
        league.currentWeek = 5;
        Player junior = null, senior = null;
        for (Player p : user.getAllPlayers()) {
            if (p.year == 2 && junior == null) junior = p;
            if (p.year == 4 && senior == null) senior = p;
        }
        user.cutPlayer(junior);
        user.cutPlayer(senior);
        assertEquals(TransferPortal.Reason.CUT, TransferPortal.reason(league, junior));
        TransferPortal.advanceReleased(league);
        assertEquals(3, junior.year);
        assertFalse("a senior's career is over", TransferPortal.players(league).contains(senior));
        league.currentWeek = SeasonFlowOrder.transferPortalWeek(league.regSeasonWeeks);
        assertNotNull(TransferPortal.offerProblem(league, junior));
        league.transferPlayers(NOBODY_ANSWERS);
        TransferPortal.settleRequests(league);
        assertFalse(onRoster(user, junior));
    }

    @Test
    public void save_keepsReasonsAndOffers() throws Exception {
        for (Player p : TransferPortal.players(league)) TransferPortal.offer(league, p);
        List<String> reasons = TransferPortal.saveReasons(league);
        int offers = league.portalOffers.size();
        assertTrue(offers > 0);

        java.io.File save = tmp.newFile("portal.cfb");
        assertTrue(league.saveLeague(save));
        League loaded = new League(save,
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), NOBODY_ANSWERS, true);
        assertEquals(reasons, TransferPortal.saveReasons(loaded));
        assertEquals(offers, loaded.portalOffers.size());
        List<Player> pool = TransferPortal.players(loaded);
        for (Player p : loaded.portalOffers) assertTrue(pool.contains(p));
        assertTrue(new TransferPortalView(loaded).open());
    }

    @Test
    public void save_keepsUnansweredRequests() throws Exception {
        Player p = find(TransferPortal.Reason.PLAYING_TIME);
        league.userTransferList = new ArrayList<>(List.of(p));
        java.io.File save = tmp.newFile("requests.cfb");
        assertTrue(league.saveLeague(save));
        League loaded = new League(save,
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), NOBODY_ANSWERS, true);
        assertEquals(1, loaded.getUserTransferList().size());
        Player q = loaded.getUserTransferList().get(0);
        assertEquals(p.name, q.name);
        assertTrue(TransferPortal.isWaiting(loaded, q));
        assertTrue(TransferPortal.accept(loaded, q));
        assertSame(loaded.userTeam, q.team);
        assertFalse(TransferPortal.players(loaded).contains(q));
    }

    @Test
    public void view_offersToggleAndCopyMatches() {
        TransferPortalView view = new TransferPortalView(league);
        assertTrue(view.open());
        List<Player> fits = view.players(TransferPortalView.FILTER_FITS);
        assertFalse(fits.isEmpty());
        Player p = fits.get(0);
        assertEquals("Make Offer", view.offerAction(p));
        assertTrue(view.toggleOffer(p));
        assertEquals("Offer out", view.statusLine(p));
        assertEquals("Withdraw Offer", view.offerAction(p));
        assertTrue(view.offersLine().startsWith("1 of "));
        assertTrue(view.toggleOffer(p));
        for (Player own : view.players(TransferPortalView.FILTER_MINE)) assertSame(user, own.team);

        league.currentWeek++;
        assertNull("no offers after it closes", view.offerAction(p));
    }

    @Test
    public void lastYearsResults_areGoneWhenThePortalOpensAgain() {
        League l = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(12L);
        l.userTransfers = "Transfers Out:\n\nQB Old News, Sr  Ovr: 92 (Alabama)\n\n";
        l.sumTransfers = "92 QB Old News [Sr] Alabama (BC)\n\n";
        l.userTeam.identifyTransferCandidates();
        assertEquals(0, TransferSummaryLine.playerCount(TransferSummaryLine.parse(l.userTransfers)));
        assertEquals(0, TransferSummaryLine.playerCount(TransferSummaryLine.parse(l.sumTransfers)));
    }
}
