package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import positions.Player;

public class PracticePlanTest {

    private final League league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(3);
    private final Team team = league.getTeamList().get(0);

    @Test
    public void groupAndIntensityAppearOnceThereIsAFocus() {
        PracticePlan plan = new PracticePlan(team);
        team.practiceFocus = PracticeFocus.BALANCED;
        assertEquals(1, plan.sections().size());
        plan.sections().get(0).choices().get(PracticeFocus.FUNDAMENTALS.ordinal()).choose().run();
        assertEquals(PracticeFocus.FUNDAMENTALS, team.practiceFocus);
        assertEquals(3, plan.sections().size());
        for (PracticePlan.Section s : plan.sections()) {
            assertEquals(s.title(), 1, s.choices().stream().filter(PracticePlan.Choice::current).count());
        }
    }

    /** A picked position used to get no more than a whole-team practice gives it, so picking one only cost the others. */
    @Test
    public void aPickedPositionGainsAndTheOthersPay() {
        double[] all = weeklyGain(PracticeFocus.PositionGroup.ALL);
        double[] qb = weeklyGain(PracticeFocus.PositionGroup.QB);
        assertTrue(qb[0] + " vs " + all[0], qb[0] > all[0] * 1.2);
        assertTrue(qb[1] + " vs " + all[1], qb[1] < all[1] * 0.85);
    }

    /** Main-skill points gained by a quarterback and a lineman over many weeks of practice. */
    private double[] weeklyGain(PracticeFocus.PositionGroup group) {
        SimRandom.bind(11L);
        double[] out = new double[2];
        Player[] players = {team.getTeamQBs().get(0), team.getTeamOLs().get(0)};
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            for (int week = 0; week < 4000; week++) {
                p.ratIntelligence = p.ratAttr1 = p.ratAttr2 = p.ratAttr3 = p.ratAttr4 = p.ratDurability = 70;
                p.applyWeeklyPractice(PracticeFocus.FUNDAMENTALS, group, PracticeFocus.FocusIntensity.NORMAL);
                out[i] += p.ratAttr1 + p.ratAttr2 - 140;
            }
        }
        return out;
    }
}
