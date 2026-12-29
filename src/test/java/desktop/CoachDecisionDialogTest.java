package desktop;

import org.junit.Test;
import simulation.FileSystemResourceProvider;
import simulation.Game;
import simulation.GameCoachListener;
import simulation.League;
import simulation.PlatformResourceProvider;
import simulation.PlaybookDefense;
import simulation.PlaybookOffense;
import simulation.SchemeRoom;
import simulation.Team;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CoachDecisionDialogTest {

    @Test
    public void schemeOptionsNameTheSchemeTheySelect() {
        FileSystemResourceProvider res = new FileSystemResourceProvider(System.getProperty("user.dir"));
        League league = new League(
                res.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                res.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                res.getString(PlatformResourceProvider.KEY_CONFERENCES),
                res.getString(PlatformResourceProvider.KEY_TEAMS),
                res.getString(PlatformResourceProvider.KEY_BOWLS), false, false);
        Team user = league.getTeamList().get(0);
        user.setUserControlled(true);
        user.setPlaybookOffNum(3);
        user.setPlaybookDefNum(0);
        Game game = new Game(user, league.getTeamList().get(1), "OOC");

        SchemeRoom room = new SchemeRoom(user, league.getTeamList().get(1));
        String[] off = CoachDecisionDialog.schemeNames(room, true);
        assertEquals(Team.OFFENSE_PLAYBOOKS + 1, off.length);
        assertTrue(off[0], off[0].startsWith("Keep Air Raid, "));
        for (int i = 0; i < Team.OFFENSE_PLAYBOOKS; i++) {
            // Entry i + 1 becomes plan.offScheme = i.
            assertTrue(off[i + 1], off[i + 1].startsWith(PlaybookOffense.forIndex(i).getStratName() + ", "));
        }

        String[] def = CoachDecisionDialog.schemeNames(room, false);
        assertEquals(Team.DEFENSE_PLAYBOOKS + 1, def.length);
        assertTrue(def[0], def[0].startsWith("Keep Multiple 4-2-5, "));
        for (int i = 0; i < Team.DEFENSE_PLAYBOOKS; i++) {
            assertTrue(def[i + 1], def[i + 1].startsWith(PlaybookDefense.forIndex(i).getStratName() + ", "));
        }

        // Untouched controls change nothing, at every stop of the game.
        for (GameCoachListener.Checkpoint checkpoint : GameCoachListener.Checkpoint.values()) {
            assertTrue(CoachDecisionDialog.form(game, checkpoint).plan().isEmpty());
        }
    }
}
