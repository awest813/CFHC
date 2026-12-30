package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Calling the plays of a game. */
public class CallSheetTest {

    private static League league(long seed) {
        League l = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(seed);
        l.fullGameLog = true;
        for (Team t : l.getTeamList()) t.setUserControlled(false);
        return l;
    }

    private static Game game(League l, int home) {
        l.getTeamList().get(home).setUserControlled(true);
        return new Game(l.getTeamList().get(home), l.getTeamList().get(home + 1), "OOC");
    }

    private static List<PlayRecord> play(Game g, Consumer<CallSheet> caller) {
        g.recordPlays();
        g.kickOffGame();
        CallSheet sheet = g.callSheet();
        while (sheet.advance()) {
            caller.accept(sheet);
            g.playNext();
        }
        assertTrue(g.hasPlayed);
        return g.takePlays();
    }

    @Test
    public void coachsPickEverySnap_isTheOrdinaryGame() {
        for (int i = 0; i < 20; i += 2) {
            Game plain = game(league(31L), i);
            plain.playGame();
            String expected = plain.getPlayByPlayLog() + SimRandom.exportState();
            Game called = game(league(31L), i);
            for (PlayRecord p : play(called, s -> s.call((OffenseCall) null))) assertNull(p.offenseCall());
            assertEquals(expected, called.getPlayByPlayLog() + SimRandom.exportState());
        }
    }

    @Test
    public void aCall_isThePlayThatIsRun() {
        League l = league(32L);
        for (OffenseCall call : OffenseCall.values()) {
            if (call.isSpecial()) continue;
            Game g = game(l, 2 * call.ordinal());
            int seen = 0;
            for (PlayRecord p : play(g, s -> s.call(s.onOffense() ? call : null))) {
                if (!p.homeBall() || p.down() == 0 || p.kind() == PlayRecord.Kind.PENALTY) {
                    assertNull(p.toString(), p.offenseCall());
                    continue;
                }
                seen++;
                assertEquals(call, p.offenseCall());
                assertNotNull(p.defenseCall());
                assertEquals(p.toString(), call.isRun(), p.kind() == PlayRecord.Kind.RUN);
                if (call == OffenseCall.QB_SNEAK) assertEquals("QB", p.carrier().position);
                if (call == OffenseCall.SCREEN && p.kind() == PlayRecord.Kind.PASS && p.carrier() != null
                        && p.carrier() != p.passer()) { // a sack that knocked the ball loose
                    assertEquals("RB", p.carrier().position);
                }
                assertFalse(CallSheet.story(p), CallSheet.story(p).isEmpty() || CallSheet.story(p).contains("yard line. "));
                assertTrue(g.callSheet().verdict(p).startsWith("You: " + call.label() + ". Them: "));
            }
            assertTrue(call + " " + seen, seen > 20);
        }
    }

    @Test
    public void kicksAndKneels_onlyWhenTheyMakeSense() {
        League l = league(33L);
        boolean[] punted = new boolean[1];
        for (int i = 0; i < 20; i += 2) {
            Game g = game(l, i);
            play(g, s -> {
                assertEquals(s.problem(OffenseCall.PUNT) == null, g.gameDown == 4 && !g.playingOT);
                if (g.gameTime > 2000) assertNotNull(s.problem(OffenseCall.KNEEL));
                if (!s.onOffense()) {
                    s.call(DefenseCall.BASE);
                } else if (s.problem(OffenseCall.PUNT) == null) {
                    s.call(OffenseCall.PUNT);
                    punted[0] = true;
                } else if (s.problem(OffenseCall.KNEEL) == null) {
                    s.call(OffenseCall.KNEEL);
                } else {
                    s.call(OffenseCall.CROSSERS);
                }
            });
            assertEquals(0, g.calls(g.homeTeam).goAttempts);
        }
        assertTrue(punted[0]);
    }

    @Test
    public void aTimeout_putsTimeBackOnce() {
        Game g = game(league(34L), 0);
        int[] used = new int[1];
        play(g, s -> {
            if (s.timeoutProblem() == null && used[0] < 2) {
                int clock = g.gameTime;
                int left = s.timeouts();
                s.timeout();
                used[0]++;
                assertTrue(g.gameTime >= clock + 5 && g.gameTime <= clock + 40);
                assertEquals(left - 1, s.timeouts());
                assertNotNull("the clock is stopped now", s.timeoutProblem());
            }
            s.call((OffenseCall) null);
        });
        assertEquals(2, used[0]);
    }

    /** Margin a game for the coached team, over the whole league at home. */
    private static double margin(Consumer<CallSheet> caller) {
        int total = 0;
        int games = 0;
        for (long seed = 40; seed < 42; seed++) {
            League l = league(seed);
            for (int i = 0; i + 1 < l.getTeamList().size(); i += 2) {
                Game g = game(l, i);
                play(g, caller);
                total += g.homeScore - g.awayScore;
                games++;
            }
        }
        return (double) total / games;
    }

    @Test
    public void theSameCallEverySnap_neverPays() {
        double coach = margin(s -> s.call((OffenseCall) null));
        List<String> pays = new ArrayList<>();
        for (OffenseCall call : OffenseCall.values()) {
            if (call.isSpecial()) continue;
            double m = margin(s -> s.call(s.onOffense() && s.problem(OffenseCall.PUNT) != null ? call : null));
            if (m > coach - 3) pays.add(call + " " + m + " against " + coach);
        }
        for (DefenseCall call : DefenseCall.values()) {
            if (call == DefenseCall.BASE) continue; // the usual defense: even, by design
            double m = margin(s -> {
                if (s.onOffense()) s.call((OffenseCall) null);
                else s.call(call);
            });
            if (m > coach - 3) pays.add(call + " " + m + " against " + coach);
        }
        assertTrue(pays.toString(), pays.isEmpty());
    }

    @Test
    public void theHost_getsTheUsersGameBeforeKickoff_andTheRestIsSimulated() {
        League l = league(35L);
        Game g = game(l, 0);
        int[] hosted = new int[1];
        l.setGameCoachListener(new GameCoachListener() {
            @Override
            public GameCoachPlan decide(Game game, Checkpoint checkpoint) {
                return null;
            }

            @Override
            public void play(Game game) {
                hosted[0]++;
                game.kickOffGame();
                for (int i = 0; i < 10; i++) game.playNext();
            }
        });
        new Game(l.getTeamList().get(4), l.getTeamList().get(5), "OOC").playGame();
        assertEquals("only his own games", 0, hosted[0]);
        g.playGame();
        g.playGame();
        assertEquals(1, hosted[0]);
        assertTrue(g.hasPlayed);
    }

    @Test
    public void story_saysEachThingOnce() {
        League l = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(4713L);
        l.fullGameLog = true;
        int tries = 0;
        int fumbles = 0;
        for (int i = 0; i < 40; i += 2) {
            Game g = new Game(l.getTeamList().get(i), l.getTeamList().get(i + 1), "OOC");
            g.recordPlays();
            g.playGame();
            for (PlayRecord p : g.takePlays()) {
                String story = CallSheet.story(p);
                switch (p.kind()) {
                    case EXTRA_POINT, TWO_POINT_PASS, TWO_POINT_RUN -> {
                        tries++;
                        assertFalse(story, story.isEmpty() || story.contains("TOUCHDOWN") || story.contains(" for a TD"));
                    }
                    default -> { }
                }
                if (p.result() == PlayRecord.Result.FUMBLED) {
                    fumbles++;
                    assertTrue(story, story.contains("FUMBLE!") && !story.contains("FIRST DOWN"));
                }
                assertFalse(story, story.matches(".*\\d:\\d\\d Q\\d.*"));
            }
        }
        assertTrue(tries > 40 && fumbles > 0);
    }
}
