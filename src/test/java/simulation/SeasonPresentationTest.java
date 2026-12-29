package simulation;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Verifies that the week/phase chips track the actual game flow:
 * regSeasonWeeks-1 is the CCG week, regSeasonWeeks..+2 are bowl/playoff
 * weeks, and regSeasonWeeks+3 is the National Championship.
 */
public class SeasonPresentationTest {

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
    }

    @Test
    public void drawerTeamLine_skipsEmptyHonors() {
        Team team = league.getTeamList().get(0);
        team.setConfChampion("");
        team.semiFinalWL = "";
        team.natChampWL = "";
        String line = SeasonPresentation.getDrawerTeamLine(team);
        assertTrue(line, line.startsWith("#"));
        assertTrue(line, line.contains(team.getName() + " ("));
        assertTrue("no double spaces: " + line, !line.contains("  "));
        assertTrue("no trailing space: " + line, !line.endsWith(" "));
    }

    @Test
    public void drawerTeamLine_appendsHonorsInOrder() {
        Team team = league.getTeamList().get(0);
        team.setConfChampion("CC");
        team.semiFinalWL = "SFW";
        team.natChampWL = "NCW";
        String line = SeasonPresentation.getDrawerTeamLine(team);
        assertTrue(line, line.endsWith(") CC SFW NCW"));
    }

    @Test
    public void weekChip_preseason() {
        league.currentWeek = 0;
        assertEquals("Week 0", SeasonPresentation.getSeasonWeekChipText(league));
    }

    @Test
    public void weekChip_regularSeason() {
        league.currentWeek = 5;
        assertEquals("Week 5", SeasonPresentation.getSeasonWeekChipText(league));
    }

    @Test
    public void weekChip_ccgWeek() {
        league.currentWeek = league.regSeasonWeeks - 1;
        assertTrue(SeasonPresentation.getSeasonWeekChipText(league).endsWith("CCG"));
    }

    @Test
    public void weekChip_postseasonBowls() {
        league.currentWeek = league.regSeasonWeeks;
        assertTrue(SeasonPresentation.getSeasonWeekChipText(league).endsWith("Bowls"));
        league.currentWeek = league.regSeasonWeeks + 2;
        assertTrue(SeasonPresentation.getSeasonWeekChipText(league).endsWith("Bowls"));
    }

    @Test
    public void weekChip_ncg() {
        league.currentWeek = league.regSeasonWeeks + 3;
        assertTrue(SeasonPresentation.getSeasonWeekChipText(league).endsWith("NCG"));
    }

    @Test
    public void weekChip_offseason() {
        league.currentWeek = league.regSeasonWeeks + 5;
        assertTrue(SeasonPresentation.getSeasonWeekChipText(league).endsWith("Offseason"));
    }

    @Test
    public void phaseChip_preseason() {
        league.currentWeek = 0;
        assertEquals("Phase  Preseason", SeasonPresentation.getSeasonPhaseChipText(league));
    }

    @Test
    public void phaseChip_regularSeason() {
        league.currentWeek = 5;
        assertEquals("Phase  Regular Season", SeasonPresentation.getSeasonPhaseChipText(league));
    }

    @Test
    public void phaseChip_championshipWeek() {
        // Conference championships actually play at currentWeek == regSeasonWeeks-1.
        league.currentWeek = league.regSeasonWeeks - 1;
        assertEquals("Phase  Championship Week", SeasonPresentation.getSeasonPhaseChipText(league));
    }

    @Test
    public void phaseChip_postseason() {
        league.currentWeek = league.regSeasonWeeks;
        assertEquals("Phase  Postseason", SeasonPresentation.getSeasonPhaseChipText(league));
        league.currentWeek = league.regSeasonWeeks + 2;
        assertEquals("Phase  Postseason", SeasonPresentation.getSeasonPhaseChipText(league));
    }

    @Test
    public void phaseChip_nationalChampionship() {
        league.currentWeek = league.regSeasonWeeks + 3;
        assertEquals("Phase  National Championship", SeasonPresentation.getSeasonPhaseChipText(league));
    }

    @Test
    public void phaseChip_offseason() {
        league.currentWeek = league.regSeasonWeeks + 5;
        assertEquals("Phase  Offseason", SeasonPresentation.getSeasonPhaseChipText(league));
    }

    @Test
    public void cycleLabel_transitionsAtExpectedBoundaries() {
        league.currentWeek = 0;
        assertEquals("Preseason", SeasonPresentation.getSeasonCycleLabel(league));

        league.currentWeek = league.regSeasonWeeks - 1;
        assertEquals("Regular Season", SeasonPresentation.getSeasonCycleLabel(league));

        league.currentWeek = league.regSeasonWeeks;
        assertEquals("Postseason", SeasonPresentation.getSeasonCycleLabel(league));

        league.currentWeek = league.regSeasonWeeks + 4;
        assertEquals("Offseason", SeasonPresentation.getSeasonCycleLabel(league));

        league.currentWeek = league.regSeasonWeeks + 13;
        assertEquals("Recruiting", SeasonPresentation.getSeasonCycleLabel(league));
    }

    @Test
    public void cycleLabel_clampsNegativeWeekToPreseason() {
        league.currentWeek = -1;
        assertEquals("Preseason", SeasonPresentation.getSeasonCycleLabel(league));
        league.currentWeek = -99;
        assertEquals("Preseason", SeasonPresentation.getSeasonCycleLabel(league));
    }

    @Test
    public void cycleLabel_postseasonBoundaries() {
        league.currentWeek = league.regSeasonWeeks;
        assertEquals("Postseason", SeasonPresentation.getSeasonCycleLabel(league));
        league.currentWeek = league.regSeasonWeeks + 1;
        assertEquals("Postseason", SeasonPresentation.getSeasonCycleLabel(league));
        league.currentWeek = league.regSeasonWeeks + 2;
        assertEquals("Postseason", SeasonPresentation.getSeasonCycleLabel(league));
        league.currentWeek = league.regSeasonWeeks + 3;
        assertEquals("Postseason", SeasonPresentation.getSeasonCycleLabel(league));
    }

    @Test
    public void cycleLabel_regularSeasonBoundaries() {
        league.currentWeek = 1;
        assertEquals("Regular Season", SeasonPresentation.getSeasonCycleLabel(league));
        league.currentWeek = league.regSeasonWeeks - 2;
        assertEquals("Regular Season", SeasonPresentation.getSeasonCycleLabel(league));
        league.currentWeek = league.regSeasonWeeks - 1;
        assertEquals("Regular Season", SeasonPresentation.getSeasonCycleLabel(league));
    }

    @Test
    public void weekChip_negativeWeek() {
        league.currentWeek = -3;
        assertEquals("Week 0", SeasonPresentation.getSeasonWeekChipText(league));
    }

    @Test
    public void scoreboardWeekType_matchesSeasonBoundaries() {
        int reg = league.regSeasonWeeks;
        assertEquals("Preseason", SeasonPresentation.getScoreboardWeekType(0, reg));
        assertEquals("Regular Season", SeasonPresentation.getScoreboardWeekType(1, reg));
        assertEquals("Conference Championship", SeasonPresentation.getScoreboardWeekType(reg - 1, reg));
        assertEquals("Bowl Season", SeasonPresentation.getScoreboardWeekType(reg, reg));
        assertEquals("Bowl Season", SeasonPresentation.getScoreboardWeekType(reg + 2, reg));
        assertEquals("National Championship", SeasonPresentation.getScoreboardWeekType(reg + 3, reg));
        assertEquals("Offseason", SeasonPresentation.getScoreboardWeekType(reg + 5, reg));
    }

    @Test
    public void nextActionHint_preseasonUsesCanonicalVocabulary() {
        league.currentWeek = 0;
        assertTrue(SeasonPresentation.getNextActionHint(league).startsWith("Preseason"));
    }

    @Test
    public void weekPages_areNamedForTheWeekTheyHold() {
        int reg = 14;
        assertEquals("Preseason", SeasonPresentation.getWeekPageName(0, reg, PlayoffFormat.TWELVE));
        assertEquals("Week 1", SeasonPresentation.getWeekPageName(2, reg, PlayoffFormat.TWELVE));
        assertEquals("Week 12", SeasonPresentation.getWeekPageName(reg - 1, reg, PlayoffFormat.TWELVE));
        assertEquals("Conference Championships", SeasonPresentation.getWeekPageName(reg, reg, PlayoffFormat.TWELVE));
        assertEquals("Quarterfinals", SeasonPresentation.getWeekPageName(reg + 2, reg, PlayoffFormat.TWELVE));
        assertEquals("Bowl Week 2", SeasonPresentation.getWeekPageName(reg + 2, reg, PlayoffFormat.FOUR));
        assertEquals("National Championship", SeasonPresentation.getWeekPageName(reg + 4, reg, PlayoffFormat.FOUR));
        assertEquals("Season Summary", SeasonPresentation.getWeekPageName(reg + 5, reg, PlayoffFormat.FOUR));
    }
}
