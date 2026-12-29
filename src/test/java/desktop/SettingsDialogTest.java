package desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;

import javax.swing.JCheckBox;
import javax.swing.JPanel;

import org.junit.Test;

import simulation.League;
import simulation.LeagueRule;
import simulation.PerfBenchmark;

public class SettingsDialogTest {

    private final League league = new PerfBenchmark(new DesktopResourceProvider(System.getProperty("user.dir"))).newLeague(4);

    @Test
    public void rulesThatExcludeEachOtherFollowTheClick() {
        league.confRealignment = false;
        league.advancedRealignment = false;
        LeagueRuleForm rules = new SettingsDialog(league, null).rules();
        rules.boxFor(LeagueRule.WIDE_REALIGNMENT).doClick(0);
        assertTrue(rules.isOn(LeagueRule.REALIGNMENT));
        rules.boxFor(LeagueRule.PROMOTION).doClick(0);
        assertFalse(rules.isOn(LeagueRule.REALIGNMENT));
        assertFalse(rules.isOn(LeagueRule.WIDE_REALIGNMENT));
        rules.boxFor(LeagueRule.WIDE_REALIGNMENT).doClick(0);
        assertFalse(rules.isOn(LeagueRule.PROMOTION));
        rules.boxFor(LeagueRule.REALIGNMENT).doClick(0);
        assertFalse(rules.isOn(LeagueRule.WIDE_REALIGNMENT));
    }

    @Test
    public void applyChangesTheLeagueAndLeavesLockedRulesAlone() {
        league.currentWeek = league.regSeasonWeeks;
        boolean playoff = league.expPlayoffs;
        boolean tv = league.enableTV;
        SettingsDialog settings = new SettingsDialog(league, null);
        settings.rules().boxFor(LeagueRule.TV).doClick(0);
        settings.rules().boxFor(LeagueRule.EXPANDED_PLAYOFF).doClick(0); // disabled: no effect
        settings.apply();
        assertEquals(!tv, league.enableTV);
        assertEquals(playoff, league.expPlayoffs);
    }

    /** Locked check boxes used to throw when they were painted, once the season was underway. */
    @Test
    public void paintsWithLockedRules() throws Exception {
        league.currentWeek = league.regSeasonWeeks;
        com.formdev.flatlaf.FlatLaf.setup(new com.formdev.flatlaf.FlatDarkLaf());
        SettingsDialog settings = new SettingsDialog(league, null);
        JCheckBox locked = settings.rules().boxFor(LeagueRule.EXPANDED_PLAYOFF);
        assertFalse(locked.isEnabled());
        JPanel page = settings.page();
        page.setSize(560, 900);
        page.doLayout();
        locked.setSize(locked.getPreferredSize());
        locked.paint(new BufferedImage(300, 40, BufferedImage.TYPE_INT_ARGB).createGraphics());
    }
}
