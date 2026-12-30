package simulation;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Two seasons of promotion and relegation with every playoff size. With 4 or 12 teams, the sizes that have
 * conference title games, the first offseason used to crash.
 */
public class PromotionRelegationTest {

    @Test
    public void theFinalistsGoUp_andTheBottomTwoGoDown() {
        for (PlayoffFormat format : PlayoffFormat.values()) {
            League l = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(17);
            LeagueSettingsOptions o = LeagueSettingsOptions.fromLeague(l);
            o.playoffFormat = format;
            o.universalProRel = true;
            o.applyTo(l, true, true, true);
            SeasonController c = new SeasonController(l, GameUiBridge.NO_OP);
            for (int season = 0; season < 2; season++) {
                while (l.currentWeek != SeasonFlowOrder.realignmentWeek(l.regSeasonWeeks)) PerfBenchmark.step(l, c);
                List<Conference> tiers = new ArrayList<>();
                for (Conference k : l.getConferences()) if (!k.confTeams.isEmpty()) tiers.add(k);
                Map<Conference, List<Team>> before = new HashMap<>();
                List<Set<Team>> up = new ArrayList<>();
                for (Conference k : tiers) {
                    before.put(k, new ArrayList<>(k.confTeams));
                    Game title = k.getChampionshipGame();
                    assertEquals(format.hasTitleGames(), title != null);
                    up.add(title == null ? new HashSet<>(k.titleStandings().subList(0, 2)) : Set.of(title.homeTeam, title.awayTeam));
                    List<Team> standings = k.titleStandings();
                    Collections.shuffle(k.confTeams, new Random(season)); // as a loaded save might have it
                    assertEquals(standings.subList(0, 2), k.titleStandings().subList(0, 2));
                }
                PerfBenchmark.step(l, c);
                for (int i = 0; i < tiers.size(); i++) {
                    Conference k = tiers.get(i);
                    assertEquals(format + " " + k.confName, before.get(k).size(), new HashSet<>(k.confTeams).size());
                    for (Team t : k.confTeams) assertEquals(k.confName, t.getConference());
                    if (i > 0) assertTrue(tiers.get(i - 1).confTeams.containsAll(up.get(i)));
                    if (i + 1 == tiers.size()) continue;
                    List<Team> down = new ArrayList<>(before.get(k));
                    down.retainAll(tiers.get(i + 1).confTeams);
                    assertEquals(2, down.size());
                    for (Team t : down) {
                        for (Team stayed : before.get(k)) {
                            if (k.confTeams.contains(stayed)) assertTrue(stayed.getConfWins() >= t.getConfWins());
                        }
                    }
                }
                for (String h : l.getNewsHeadlines()) assertFalse(h, h.contains(">"));
                while (l.currentWeek != 0) PerfBenchmark.step(l, c);
            }
        }
    }
}
