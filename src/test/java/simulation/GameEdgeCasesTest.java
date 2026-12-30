package simulation;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import positions.Player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** Games nobody would play on purpose, with the rules checked after every snap. */
public class GameEdgeCasesTest {

    private static final int GAMES = 30;
    private final Random random = new Random(5);

    private static League league(long seed) {
        League l = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(seed);
        for (Team t : l.getTeamList()) t.setUserControlled(false);
        return l;
    }

    private interface Setup {
        void change(Team t, boolean first);
    }

    private void play(long seed, boolean calls, Setup setup) {
        List<Team> teams = league(seed).getTeamList();
        for (int i = 0; i < GAMES * 2; i += 2) {
            Team a = teams.get(i);
            Team b = teams.get(i + 1);
            setup.change(a, true);
            setup.change(b, false);
            a.setUserControlled(calls);
            check(i % 4 == 0 ? new Game(a, b, "OOC") : new Game(b, a, "OOC"), calls);
            a.setUserControlled(false);
        }
    }

    private void check(Game g, boolean calls) {
        g.recordPlays();
        CallSheet sheet = calls ? g.callSheet() : null;
        g.kickOffGame();
        int snaps = 0;
        boolean more = true;
        while (more) {
            if (sheet != null) {
                if (!sheet.advance()) break;
                sheet.setTempo(CallSheet.Tempo.values()[random.nextInt(3)]);
                if (random.nextInt(6) == 0) sheet.timeout();
                if (sheet.onOffense()) {
                    List<OffenseCall> allowed = new ArrayList<>();
                    for (OffenseCall c : OffenseCall.values()) if (sheet.problem(c) == null) allowed.add(c);
                    sheet.call(allowed.get(random.nextInt(allowed.size())));
                } else {
                    sheet.call(DefenseCall.values()[random.nextInt(DefenseCall.values().length)]);
                }
            }
            more = g.playNext();
            String at = "down " + g.gameDown + " and " + g.gameYardsNeed + " at " + g.gameYardLine + ", " + g.gameTime + " s";
            assertTrue("never ends", ++snaps < 700);
            if (more) {
                assertTrue(at, g.gameYardLine >= 1 && g.gameYardLine <= 99);
                assertTrue(at, g.gameDown >= 1 && g.gameDown <= 5);
                assertTrue(at, g.gameYardsNeed >= 1 || g.gameDown == 5);
                assertTrue(at, g.homeTimeouts >= 0 && g.awayTimeouts >= 0);
            }
            for (PlayRecord p : g.takePlays()) {
                boolean tryKick = p.kind() == PlayRecord.Kind.EXTRA_POINT || p.kind() == PlayRecord.Kind.TWO_POINT_RUN
                        || p.kind() == PlayRecord.Kind.TWO_POINT_PASS;
                assertTrue("only a try is left at 0:00: " + p, tryKick || !p.clock().startsWith("0:00"));
                assertFalse(p.toString(), p.text().contains("null"));
            }
        }
        assertNotEquals(g.homeScore, g.awayScore);
        assertEquals(g.homeScore, Arrays.stream(g.homeQScore).sum());
        assertEquals(g.awayScore, Arrays.stream(g.awayQScore).sum());
        assertFalse(g.gameEventLog.toString().contains(" -1 yard"));
    }

    private static void rate(Team t, int rating) {
        for (Player p : t.getAllPlayers()) {
            p.ratOvr = rating;
            p.ratAttr1 = rating;
            p.ratAttr2 = rating;
            p.ratAttr3 = rating;
            p.ratAttr4 = rating;
        }
    }

    @Test
    public void oddCalls() {
        play(61, true, (t, first) -> { });
    }

    @Test
    public void theBestAgainstTheWorst() {
        play(62, false, (t, first) -> rate(t, first ? 100 : 1));
    }

    @Test
    public void nobodyIsAnyGood() {
        play(63, true, (t, first) -> rate(t, 1));
    }

    @Test
    public void aWholePositionIsHurt() {
        play(64, true, (t, first) -> {
            String position = Team.RECRUIT_POSITIONS[random.nextInt(Team.RECRUIT_POSITIONS.length)];
            for (Player p : t.getPositionList(position)) {
                p.injury = new Injury(9, "Knee", p);
                p.isInjured = true;
            }
        });
    }

    @Test
    public void onePlayerAtEachPosition_orNone() {
        play(65, false, (t, first) -> {
            for (String position : Team.RECRUIT_POSITIONS) {
                List<? extends Player> group = t.getPositionList(position);
                while (group.size() > 1) group.remove(group.size() - 1);
            }
            if (first) t.getPositionList(Team.RECRUIT_POSITIONS[random.nextInt(Team.RECRUIT_POSITIONS.length)]).clear();
        });
    }

    @Test
    public void aTrailingTeamKeepsItsLastSnap() {
        List<Team> teams = league(66).getTeamList();
        Game g = new Game(teams.get(0), teams.get(1), "OOC");
        g.homeTimeouts = 1;
        g.homeScore = 17;
        g.awayScore = 21;
        g.gamePoss = true;
        g.gameDown = 2;
        g.gameYardLine = 60;
        g.gameTime = -10; // a run in bounds from 0:25
        g.clockTimeout(teams.get(0), true, 25);
        assertEquals(15, g.gameTime);
        assertEquals(0, g.homeTimeouts);
    }
}
