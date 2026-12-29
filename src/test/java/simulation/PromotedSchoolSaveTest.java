package simulation;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;

/** A lower-division school that played in the league this season and then joined it. */
public class PromotedSchoolSaveTest {

    @Test
    public void theOpponentAndThePromotedSchoolBothSurviveASave() throws Exception {
        FileSystemResourceProvider resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        League league = new PerfBenchmark(resources).newLeague(31);
        SeasonController controller = new SeasonController(league, GameUiBridge.NO_OP);
        for (int i = 0; i < 4; i++) controller.advanceWeek();

        Game game = null;
        for (Team t : league.getTeamList()) {
            for (Game g : t.getGameSchedule()) if (!g.isByeWeek() && "FCS Division".equals(g.awayTeam.getConference())) game = g;
        }
        assertNotNull("a game against a lower-division school", game);
        // As the offseason promotion does it.
        String name = game.awayTeam.getName();
        Team promoted = new Team(name, "FCS", "Independent", 35, "A", 2, league, true);
        for (Conference c : league.conferences) if (c.confName.equals("Independent")) c.confTeams.add(promoted);
        league.teamList.add(promoted);

        byte[] save = league.serializeSave();
        File f = File.createTempFile("cfhc-promoted", ".cfb");
        try {
            Files.write(f.toPath(), save);
            League loaded = new League(f, resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                    resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), GameUiBridge.NO_OP, true);
            loaded.setPlatformResourceProvider(resources);
            loaded.rebuildScheduleIfNeeded();
            loaded.refreshAfterLoad();
            assertEquals(new String(save, StandardCharsets.UTF_8), new String(loaded.serializeSave(), StandardCharsets.UTF_8));
            for (Game g : loaded.findTeam(game.homeTeam.getName()).getGameSchedule()) {
                if (g.awayTeam.getName().equals(name)) assertNotSame(loaded.findTeam(name), g.awayTeam);
            }
        } finally {
            f.delete();
        }
    }
}
