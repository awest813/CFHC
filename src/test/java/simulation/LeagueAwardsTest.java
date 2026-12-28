package simulation;

import org.junit.Before;
import org.junit.Test;
import positions.Player;

import java.util.List;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The award races of {@link LeagueAwards} in a league that has not played yet.
 */
public class LeagueAwardsTest {

    private League league;

    @Before
    public void setUp() {
        FileSystemResourceProvider resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
        league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false,
                false
        );
        league.setPlatformResourceProvider(resources);
    }

    @Test
    public void racesAreRankedBeforeAnyGameAndHoldOnlyTheirOwnPlayers() {
        for (Player p : LeagueAwards.offense(league)) assertTrue(List.of("QB", "RB", "WR", "TE").contains(p.position));
        for (Player p : LeagueAwards.defense(league)) assertTrue(List.of("DL", "LB", "CB", "S").contains(p.position));
        assertFalse(LeagueAwards.offense(league).isEmpty());
        assertFalse(LeagueAwards.defense(league).isEmpty());
        assertFalse(LeagueAwards.linemen(league).isEmpty());
        assertFalse(LeagueAwards.freshmen(league).isEmpty());
        assertFalse("looking decides nothing", league.seasonAwardsDecided);
    }
}
