package desktop.scene;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import desktop.scene.PlayScene.Actor;
import simulation.CallSheet;
import simulation.DefenseCall;
import simulation.FileSystemResourceProvider;
import simulation.Game;
import simulation.League;
import simulation.OffenseCall;
import simulation.PerfBenchmark;
import simulation.PlayRecord;
import simulation.PlayRecord.Kind;
import simulation.PlayRecord.Result;
import simulation.SimRandom;
import simulation.Team;

/** Every kind of play, acted out: it has to end where the engine said, and look possible on the way. */
public class ChoreographerTest {

    private static final List<PlayScene> SCENES = new ArrayList<>();

    @BeforeClass
    public static void playGames() {
        League l = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(77);
        Random calls = new Random(5);
        List<Team> teams = l.getTeamList();
        for (int i = 0; i + 1 < teams.size(); i += 6) {
            Team user = teams.get(i);
            boolean was = user.isUserControlled();
            user.setUserControlled(true);
            Game g = new Game(user, teams.get(i + 1), "OOC");
            g.recordPlays();
            CallSheet sheet = g.callSheet();
            g.kickOffGame();
            while (sheet.advance()) {
                if (!sheet.onOffense()) sheet.call(DefenseCall.values()[calls.nextInt(DefenseCall.values().length)]);
                else if (!sheet.situation().startsWith("4th")) sheet.call(OffenseCall.values()[calls.nextInt(12)]);
                g.playNext();
            }
            user.setUserControlled(was);
            double y = PlayScene.WIDTH / 2;
            for (PlayRecord p : g.takePlays()) {
                PlayScene s = Choreographer.stage(p, y);
                y = s.nextY();
                SCENES.add(s);
            }
        }
    }

    /** Thousands of scenes would crowd out the tests that share this process. */
    @AfterClass
    public static void letGo() {
        SCENES.clear();
    }

    private static String about(PlayScene s) {
        PlayRecord p = s.play();
        return p.kind() + " " + p.result() + " " + p.ballSpot() + ">" + p.endSpot() + " " + p.text();
    }

    private static boolean scored(PlayRecord p) {
        return p.touchdown() || p.result() == Result.GOOD;
    }

    @Test
    public void everyKindOfPlayIsCovered() {
        Set<Kind> seen = EnumSet.noneOf(Kind.class);
        for (PlayScene s : SCENES) {
            seen.add(s.play().kind());
            assertEquals(about(s), 22, s.actors().size());
            assertEquals(about(s), 11, s.actors().stream().filter(Actor::home).count());
            assertTrue(about(s), s.seconds() < 30);
        }
        assertTrue(seen.toString(), seen.containsAll(EnumSet.of(Kind.RUN, Kind.PASS, Kind.PUNT, Kind.KICKOFF, Kind.FIELD_GOAL,
                Kind.EXTRA_POINT, Kind.PENALTY)));
    }

    @Test
    public void playsEndAtTheEnginesSpot() {
        for (PlayScene s : SCENES) {
            PlayRecord p = s.play();
            double x = s.ballX(s.whistle());
            double spot = PlayScene.fieldX(p, p.endSpot());
            switch (p.result()) {
                case ADVANCED, SACKED, FUMBLED, INTERCEPTED, RETURNED, BLOCKED, RECOVERED, LOST -> {
                    if (scored(p)) assertTrue(about(s), spot <= 0 ? x < 0 : x > 100);
                    else assertEquals(about(s), spot, x, 0.6);
                }
                case SAFETY -> assertTrue(about(s), p.homeBall() ? x > 100 : x < 0);
                case FLAG -> assertEquals(about(s), spot, s.ballX(s.seconds()), 0.3);
                default -> { }
            }
        }
    }

    @Test
    public void goodKicksGoThroughTheUprights_badOnesDoNot() {
        for (PlayScene s : SCENES) {
            PlayRecord p = s.play();
            if (p.kind() != Kind.FIELD_GOAL && p.kind() != Kind.EXTRA_POINT || p.result() == Result.BLOCKED) continue;
            double t = s.whistle();
            assertEquals(about(s), p.homeBall() ? -10 : 110, s.ballX(t), 1);
            boolean through = Math.abs(s.ballY(t) - PlayScene.WIDTH / 2) < 3.08 && s.ballZ(t) > 3.3;
            assertEquals(about(s), p.result() == Result.GOOD, through);
        }
    }

    @Test
    public void aFumbleComesLooseWhereItWasLost_andIsCarriedBack() {
        int returned = 0;
        for (PlayScene s : SCENES) {
            PlayRecord p = s.play();
            if (p.result() != Result.FUMBLED) continue;
            double loose = s.moments().stream().filter(m -> m.cue() == PlayScene.Cue.LOOSE).findFirst().orElseThrow().time();
            assertEquals(about(s), PlayScene.fieldX(p, p.lostSpot()), s.ballX(loose), 1);
            if (p.endSpot() == p.lostSpot()) continue;
            returned++;
            assertSame(about(s), p.defender(), s.holder(s.whistle()).player());
        }
        assertTrue(returned > 0);
    }

    @Test
    public void theNamedTacklerIsThere_andTheNamedManHasTheBall() {
        int checked = 0;
        for (PlayScene s : SCENES) {
            PlayRecord p = s.play();
            if (p.defender() == null || scored(p) || p.result() != Result.ADVANCED && p.result() != Result.SACKED) continue;
            Actor with = s.holder(s.whistle());
            assertNotNull(about(s), with);
            if (p.carrier() != null) assertSame(about(s), p.carrier(), with.player());
            Actor tackler = s.actors().stream().filter(a -> a.player() == p.defender()).findFirst().orElseThrow();
            double t = s.whistle();
            assertTrue(about(s), Math.hypot(s.x(tackler, t) - s.x(with, t), s.y(tackler, t) - s.y(with, t)) < 1.6);
            checked++;
        }
        assertTrue(checked > 1000);
    }

    @Test
    public void nobodyMovesImpossiblyFast_orLeavesTheField() {
        for (PlayScene s : SCENES) {
            for (Actor a : s.actors()) {
                for (int f = 0; f < s.frames(); f++) {
                    if (a.x()[f] < -10.5 || a.x()[f] > 110.5 || a.y()[f] < -1.5 || a.y()[f] > PlayScene.WIDTH + 1.5) {
                        throw new AssertionError(a.position() + " off the field: " + about(s));
                    }
                    if (f > 0 && Math.hypot(a.x()[f] - a.x()[f - 1], a.y()[f] - a.y()[f - 1]) / PlayScene.STEP > 11.5) {
                        throw new AssertionError(a.position() + " too fast at " + f * PlayScene.STEP + ": " + about(s));
                    }
                }
            }
            for (double t = PlayScene.STEP; t <= s.seconds(); t += PlayScene.STEP) {
                double moved = Math.hypot(s.ballX(t) - s.ballX(t - PlayScene.STEP), s.ballY(t) - s.ballY(t - PlayScene.STEP));
                assertTrue("ball jumps: " + about(s), moved / PlayScene.STEP < 45);
                assertTrue("ball under the grass: " + about(s), s.ballZ(t) > -0.01);
            }
        }
    }

    @Test
    public void aReplayLooksTheSame_andTheGameIsLeftAlone() {
        String before = SimRandom.exportState();
        for (int i = 0; i < SCENES.size(); i += 40) {
            PlayRecord p = SCENES.get(i).play();
            PlayScene a = Choreographer.stage(p, 25);
            PlayScene b = Choreographer.stage(p, 25);
            assertEquals(a.frames(), b.frames());
            for (int k = 0; k < 22; k++) assertTrue(about(a), Arrays.equals(a.actors().get(k).x(), b.actors().get(k).x()));
        }
        assertEquals(before, SimRandom.exportState());
    }
}
