package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Whole games stay near college averages, and a pass splits into air yards and a run. */
public class GameRealismTest {

    @Test
    public void rates_stayNearCollegeFootball() {
        League league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(77L);
        double games = 0, points = 0, throwsMade = 0, caught = 0, longOnes = 0, drops = 0, scrambles = 0;
        double yards = 0, after = 0, thirds = 0, made = 0, plays = 0, hurried = 0, stripped = 0, lost = 0;
        for (int round = 1; round <= 3; round++) {
            for (int i = 0; i < league.getTeamList().size(); i++) {
                Team home = league.getTeamList().get(i);
                Team away = league.getTeamList().get((i + round * 7) % league.getTeamList().size());
                Game g = new Game(home, away, "OOC");
                g.recordPlays();
                g.playGame();
                games += 2;
                points += g.homeScore + g.awayScore;
                for (PlayRecord p : g.takePlays()) {
                    boolean run = p.kind() == PlayRecord.Kind.RUN || p.kind() == PlayRecord.Kind.SCRAMBLE;
                    boolean pass = p.kind() == PlayRecord.Kind.PASS;
                    if (p.kind() == PlayRecord.Kind.SCRAMBLE) scrambles++;
                    if (run || pass) {
                        plays++;
                        if (p.quarter() == 2 && p.clock().matches("[01]:.*")) hurried++;
                        if (p.result() == PlayRecord.Result.FUMBLED) lost++;
                        if (p.result() == PlayRecord.Result.FUMBLED && p.carrier() == p.passer()) stripped++;
                    }
                    if ((run || pass) && p.down() == 3) {
                        thirds++;
                        if (p.touchdown() && p.endSpot() >= 100
                                || p.result() == PlayRecord.Result.ADVANCED && p.yards() >= p.toGo()) made++;
                    }
                    if (!pass || p.result() == PlayRecord.Result.SACKED || p.carrier() == null || p.carrier() == p.passer()) continue;
                    throwsMade++;
                    if (p.result() == PlayRecord.Result.DROPPED) drops++;
                    if (p.result() != PlayRecord.Result.ADVANCED) continue;
                    caught++;
                    yards += p.yards();
                    if (p.yards() >= 20) longOnes++;
                    after += Math.max(0, p.endSpot() - p.airSpot());
                }
            }
        }
        near("points", 27.2, 2.5, points / games);
        near("completions", 0.61, 0.03, caught / throwsMade);
        near("long completions", 0.10, 0.025, longOnes / throwsMade);
        near("drops", 0.04, 0.012, drops / throwsMade);
        near("scrambles", 1.7, 0.6, scrambles / games);
        near("yards after the catch", 0.45, 0.07, after / yards);
        near("plays", 67, 4, plays / games);
        near("plays in the last two minutes before halftime", 4, 1, hurried / games);
        near("fumbles lost", 0.6, 0.2, lost / games);
        assertTrue("sacks knock the ball loose", stripped > 0);
        near("third downs", 0.395, 0.03, made / thirds);
    }

    private static void near(String what, double expected, double within, double actual) {
        assertEquals(what, expected, actual, within);
    }

    @Test
    public void throwDepth_averagesLikeAnEvenRoll_withALongerTail() {
        double sum = 0;
        double last = -1;
        for (int i = 0; i < 1000; i++) {
            double depth = Game.throwDepth((i + 0.5) / 1000);
            assertTrue(depth > last);
            last = depth;
            sum += depth;
        }
        assertEquals(0.5, sum / 1000, 0.005);
        assertTrue(last > 1.4);
    }

    @Test
    public void scrambles_needSpeed() {
        assertTrue(Game.scrambleChance(85, 80) > 2 * Game.scrambleChance(60, 80));
        assertTrue(Game.scrambleChance(70, 110) > Game.scrambleChance(70, 80));
    }

    @Test
    public void catchPoint_isNeverPastTheEndOfThePlay() {
        for (OffenseCall call : new OffenseCall[]{null, OffenseCall.QUICK_PASS, OffenseCall.SCREEN, OffenseCall.CROSSERS, OffenseCall.DEEP_SHOT}) {
            for (int yards = -6; yards <= 99; yards++) {
                for (String pos : new String[]{"WR", "TE", "RB"}) {
                    int depth = CatchPoint.depth(yards, pos, call, yards * 31L + 7);
                    assertTrue(call + " " + pos + " " + yards + " " + depth, depth <= yards && depth >= Math.min(yards, -5));
                    if (call == OffenseCall.QUICK_PASS) assertTrue(depth <= 10);
                }
            }
        }
    }
}
