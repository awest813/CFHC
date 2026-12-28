package simulation;

import org.junit.Test;

import java.util.List;

import positions.PlayerRB;

import static org.junit.Assert.assertTrue;

/** The third back spells the starters, and the best back still carries most. */
public class BackfieldRotationTest {

    @Test
    public void thirdBackGetsCarries_leadBackStillLeads() {
        FileSystemResourceProvider resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        SimRandom.pinNextSeed(0xBACCL);
        League league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false, false);
        int[] carries = new int[3];
        List<Team> teams = league.getTeamList();
        for (int i = 0; i + 1 < teams.size(); i += 2) {
            new Game(teams.get(i), teams.get(i + 1), "OOC").playGame();
        }
        for (Team t : teams) {
            List<PlayerRB> backs = t.getTeamRBs();
            for (int i = 0; i < 3 && i < backs.size(); i++) carries[i] += backs.get(i).getRushAtt();
        }
        double total = carries[0] + carries[1] + carries[2];
        assertTrue("third back share " + carries[2] / total, carries[2] / total > 0.08);
        assertTrue("lead back " + carries[0] + " vs third " + carries[2], carries[0] > 1.5 * carries[2]);
    }
}
