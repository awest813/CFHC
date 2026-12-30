package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import positions.Player;
import simulation.PlayRecord.Kind;
import simulation.PlayRecord.Result;

/** Games played a snap at a time, and the records a 3D view draws them from. */
public class PlayRecordTest {

    private static League league(long seed) {
        League l = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(seed);
        l.fullGameLog = true;
        return l;
    }

    private static String result(Game g) {
        return g.awayScore + "-" + g.homeScore + " " + SimRandom.exportState() + "\n" + g.getPlayByPlayLog();
    }

    /** Snap by snap with recording on; {@code out} gets every play. */
    private static Game watch(League l, int home, List<PlayRecord> out) {
        Game g = new Game(l.getTeamList().get(home), l.getTeamList().get(home + 1), "OOC");
        g.recordPlays();
        assertFalse(g.isUnderway());
        g.kickOffGame();
        assertTrue(g.isUnderway());
        out.addAll(g.takePlays());
        boolean more = true;
        while (more) {
            more = g.playNext();
            assertEquals(more, g.isUnderway());
            out.addAll(g.takePlays());
        }
        assertTrue(g.hasPlayed);
        assertFalse(g.playNext());
        return g;
    }

    @Test
    public void snapBySnapWithRecording_playsTheSameGame() {
        League whole = league(21L);
        List<String> expected = new ArrayList<>();
        for (int i = 0; i < 24; i += 2) {
            Game g = new Game(whole.getTeamList().get(i), whole.getTeamList().get(i + 1), "OOC");
            g.playGame();
            assertTrue("nothing is kept unless asked for", g.takePlays().isEmpty());
            expected.add(result(g));
        }
        League stepped = league(21L);
        for (int i = 0; i < 24; i += 2) {
            assertEquals(expected.get(i / 2), result(watch(stepped, i, new ArrayList<>())));
        }
    }

    @Test
    public void playGame_finishesAGameAlreadyStarted() {
        League whole = league(22L);
        Game a = new Game(whole.getTeamList().get(0), whole.getTeamList().get(1), "OOC");
        a.playGame();
        String expected = result(a);
        League partly = league(22L);
        Game b = new Game(partly.getTeamList().get(0), partly.getTeamList().get(1), "OOC");
        b.kickOffGame();
        for (int i = 0; i < 30; i++) b.playNext();
        b.playGame();
        assertEquals(expected, result(b));
        int wins = partly.getTeamList().get(0).getWins() + partly.getTeamList().get(1).getWins();
        b.playGame();
        assertEquals("a finished game is not booked twice", wins,
                partly.getTeamList().get(0).getWins() + partly.getTeamList().get(1).getWins());
    }

    @Test
    public void records_tellTheWholeGame() {
        League l = league(23L);
        Set<Kind> kinds = EnumSet.noneOf(Kind.class);
        Set<Result> results = EnumSet.noneOf(Result.class);
        int size = l.getTeamList().size() / 2 * 2;
        for (int i = 0; i < size; i += 2) {
            List<PlayRecord> plays = new ArrayList<>();
            Game g = watch(l, i, plays);
            assertEquals(Kind.KICKOFF, plays.get(0).kind());
            PlayRecord last = plays.get(plays.size() - 1);
            assertEquals(g.homeScore, last.homeScore());
            assertEquals(g.awayScore, last.awayScore());
            int home = 0, away = 0;
            int[] yards = new int[2];
            for (PlayRecord p : plays) {
                kinds.add(p.kind());
                results.add(p.result());
                check(g, p);
                assertEquals(p.toString(), points(p), p.homeScore() + p.awayScore() - home - away);
                home = p.homeScore();
                away = p.awayScore();
                boolean scrimmage = p.kind() == Kind.RUN || p.kind() == Kind.SCRAMBLE || p.kind() == Kind.PASS;
                if (scrimmage && p.result() != Result.INTERCEPTED) yards[p.homeBall() ? 0 : 1] += p.yards();
            }
            assertEquals("home yards", g.homeYards, yards[0]);
            assertEquals("away yards", g.awayYards, yards[1]);
        }
        assertEquals("every kind of play turned up", EnumSet.complementOf(EnumSet.of(Kind.FREE_KICK, Kind.FAKE_PUNT)),
                without(kinds, Kind.FREE_KICK, Kind.FAKE_PUNT));
        assertTrue(results.toString(), results.size() >= Result.values().length - 2);
    }

    private static Set<Kind> without(Set<Kind> kinds, Kind... rare) {
        Set<Kind> out = EnumSet.copyOf(kinds);
        for (Kind k : rare) out.remove(k);
        return out;
    }

    private static int points(PlayRecord p) {
        if (p.touchdown()) return 6;
        if (p.result() == Result.SAFETY) return 2;
        if (p.result() != Result.GOOD) return 0;
        return p.kind() == Kind.FIELD_GOAL ? 3 : p.kind() == Kind.EXTRA_POINT ? 1 : 2;
    }

    private static void check(Game g, PlayRecord p) {
        String play = p.toString();
        assertFalse(play, p.text().isEmpty());
        assertFalse(play, p.clock().isEmpty());
        assertTrue(play, p.ballSpot() > 0 && p.ballSpot() < 100);
        assertTrue(play, p.endSpot() > -30 && p.endSpot() <= 110);
        if (p.touchdown()) assertTrue(play, p.endSpot() == 100 || p.endSpot() == 0);
        if (p.result() == Result.SAFETY) assertTrue(play, p.endSpot() <= 0);
        if (p.airSpot() != PlayRecord.UNKNOWN) assertTrue(play, p.airSpot() > -20 && p.airSpot() < 140);

        Team withBall = p.homeBall() ? g.homeTeam : g.awayTeam;
        Team other = p.homeBall() ? g.awayTeam : g.homeTeam;
        switch (p.kind()) {
            case RUN, SCRAMBLE, PASS -> {
                assertTrue(play, p.down() >= 1 && p.down() <= 4 && p.toGo() > 0);
                assertEquals(play, 11, p.offense().size());
                assertEquals(play, 11, p.defense().size());
                assertEquals(play, 11, new HashSet<>(p.offense()).size());
                for (Player x : p.offense()) assertEquals(play, withBall, x.team);
                for (Player x : p.defense()) assertEquals(play, other, x.team);
                if (p.result() == Result.SACKED) {
                    assertNotNull(play, p.passer());
                } else if (p.carrier() != null) {
                    assertTrue(play, p.offense().contains(p.carrier()));
                } else {
                    assertEquals(play, Result.SAFETY, p.result()); // sacked in the end zone
                }
                if (p.result() == Result.FUMBLED) {
                    assertTrue(play, p.lostSpot() != PlayRecord.UNKNOWN && p.endSpot() <= p.lostSpot());
                    if (p.touchdown()) assertEquals(play, 0, p.endSpot());
                } else assertEquals(play, PlayRecord.UNKNOWN, p.lostSpot());
                if (p.defender() != null) assertTrue(play, p.defense().contains(p.defender()));
                else assertTrue("only a scorer gets away: " + play, p.touchdown());
            }
            case KICKOFF, FREE_KICK, PUNT -> {
                assertNotNull(play, p.carrier());
                if (p.result() == Result.RETURNED) {
                    assertEquals(play, other, p.returner().team);
                    assertTrue(play, p.endSpot() <= p.airSpot());
                }
            }
            default -> { }
        }
    }
}
