package simulation;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LeagueSettingsOptionsTest {
    private FileSystemResourceProvider resources;

    @Before
    public void setUp() {
        resources = new FileSystemResourceProvider(System.getProperty("user.dir"));
    }

    @Test
    public void normalize_advancedRealignmentRequiresConferenceRealignment() {
        LeagueSettingsOptions options = new LeagueSettingsOptions();
        options.advancedRealignment = true;
        options.conferenceRealignment = false;

        options.normalize();

        assertTrue(options.advancedRealignment);
        assertTrue(options.conferenceRealignment);
    }

    @Test
    public void normalize_promotionRelegationDisablesRealignmentModes() {
        LeagueSettingsOptions options = new LeagueSettingsOptions();
        options.universalProRel = true;
        options.conferenceRealignment = true;
        options.advancedRealignment = true;

        options.normalize();

        assertTrue(options.universalProRel);
        assertFalse(options.conferenceRealignment);
        assertFalse(options.advancedRealignment);
    }

    @Test
    public void everyRuleReadsBackWhatItSet() {
        for (LeagueRule rule : LeagueRule.values()) {
            LeagueSettingsOptions options = new LeagueSettingsOptions();
            for (boolean on : new boolean[]{true, false}) {
                rule.set(options, on);
                org.junit.Assert.assertEquals(rule.name(), on, rule.isOn(options));
            }
        }
    }

    /** Starting a season used to switch wider realignment on whenever a conference had an odd number of teams. */
    @Test
    public void aNewSeasonLeavesRealignmentAsTheUserSetIt() {
        League league = newLeague();
        assertTrue(league.conferences.stream().anyMatch(c -> c.confTeams.size() % 2 != 0));
        league.advancedRealignment = false;
        league.setupSeason();
        assertFalse(league.advancedRealignment);
    }

    @Test
    public void applyTo_updatesSharedGameplaySettings() {
        League league = newLeague();
        LeagueSettingsOptions options = LeagueSettingsOptions.fromLeague(league);
        options.showPotential = true;
        options.fullGameLog = true;
        options.careerMode = false;
        options.neverRetire = true;
        options.enableTv = false;
        options.playoffFormat = PlayoffFormat.TWENTY_FOUR;

        options.applyTo(league, true, false, false);

        assertTrue(league.showPotential);
        assertTrue(league.fullGameLog);
        assertFalse(league.careerMode);
        assertTrue(league.neverRetire);
        assertFalse(league.enableTV);
        assertEquals(PlayoffFormat.TWENTY_FOUR, league.playoffFormat);
    }

    @Test
    public void applyTo_preservesLockedPlayoffSettingAfterRegularSeasonStarts() {
        League league = newLeague();
        league.playoffFormat = PlayoffFormat.FOUR;
        LeagueSettingsOptions options = LeagueSettingsOptions.fromLeague(league);
        options.playoffFormat = PlayoffFormat.TWELVE;

        options.applyTo(league, false, false, false);

        assertEquals(PlayoffFormat.FOUR, league.playoffFormat);
    }

    @Test
    public void applyTo_existingPromotionRelegationKeepsRealignmentOff() {
        League league = newLeague();
        league.enableUnivProRel = true;
        LeagueSettingsOptions options = LeagueSettingsOptions.fromLeague(league);
        options.conferenceRealignment = true;
        options.advancedRealignment = true;

        options.applyTo(league, true, false, false);

        assertTrue(league.enableUnivProRel);
        assertFalse(league.confRealignment);
        assertFalse(league.advancedRealignment);
    }

    @Test
    public void applyTo_preservesPromotionRelegationWhenChangeIsLocked() {
        League league = newLeague();
        league.enableUnivProRel = true;
        LeagueSettingsOptions options = LeagueSettingsOptions.fromLeague(league);
        options.universalProRel = false;

        options.applyTo(league, true, false, false);

        assertTrue(league.enableUnivProRel);
        assertFalse(league.confRealignment);
        assertFalse(league.advancedRealignment);
    }

    private League newLeague() {
        League league = new League(
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                resources.getString(PlatformResourceProvider.KEY_TEAMS),
                resources.getString(PlatformResourceProvider.KEY_BOWLS),
                false,
                false
        );
        league.setPlatformResourceProvider(resources);
        return league;
    }
}
