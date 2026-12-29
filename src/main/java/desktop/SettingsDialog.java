package desktop;

import java.util.ArrayList;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import simulation.AudioManager;
import simulation.League;
import simulation.LeagueRule;
import simulation.LeagueSettingsOptions;

/** Display options and the league's rules; nothing changes until Apply. */
final class SettingsDialog {

    private final League league;
    private final LeagueRuleForm rules;
    private final JCheckBox dark;
    private final JCheckBox contrast;

    SettingsDialog(League league, AudioManager sounds) {
        this.league = league;
        rules = new LeagueRuleForm(LeagueSettingsOptions.fromLeague(league), league, sounds);
        dark = rules.box("Dark mode", DesktopTheme.isDark());
        contrast = rules.box("High contrast", DesktopTheme.isHighContrast());
    }

    /** Returns true when the settings were applied. */
    static boolean show(JFrame owner, League league, AudioManager sounds) {
        SettingsDialog settings = new SettingsDialog(league, sounds);
        JButton cancel = new JButton("Cancel");
        DesktopTheme.styleSecondaryButton(cancel);
        JButton apply = new JButton("Apply");
        DesktopTheme.stylePrimaryButton(apply);
        JDialog d = Hud.dialog(owner, "Settings", settings.page(), 580, 760, cancel, apply);
        boolean[] applied = {false};
        cancel.addActionListener(e -> d.dispose());
        apply.addActionListener(e -> {
            if (settings.startsPromotion() && !confirmPromotion(d)) return;
            settings.apply();
            applied[0] = true;
            d.dispose();
        });
        d.setVisible(true);
        if (applied[0] && owner instanceof LeagueHomeView home) home.applyDesktopTheme();
        return applied[0];
    }

    JPanel page() {
        JPanel page = Hud.page();
        JPanel display = Hud.body(8);
        display.add(dark);
        display.add(LeagueRuleForm.withDetail(contrast, "Stronger text and borders."));
        page.add(Hud.card("Display", display));
        for (JPanel card : new ArrayList<>(rules.cards())) page.add(card);
        page.add(Hud.muted("League rules are saved with your league."));
        return page;
    }

    LeagueRuleForm rules() {
        return rules;
    }

    void apply() {
        LeagueSettingsOptions options = LeagueSettingsOptions.fromLeague(league);
        rules.writeTo(options);
        options.applyTo(league, LeagueRule.EXPANDED_PLAYOFF.lockedReason(league) == null,
                LeagueRule.PROMOTION.lockedReason(league) == null, true);
        DesktopTheme.setDark(dark.isSelected());
        DesktopTheme.setHighContrast(contrast.isSelected());
    }

    private boolean startsPromotion() {
        return LeagueRule.PROMOTION.lockedReason(league) == null && rules.isOn(LeagueRule.PROMOTION) && !league.enableUnivProRel;
    }

    private static boolean confirmPromotion(JDialog owner) {
        return JOptionPane.showConfirmDialog(owner,
                DesktopTheme.messageForDialog("Promotion and relegation regroups every conference and redraws the schedule. "
                        + "It cannot be undone.\n\nChange this league now?"),
                "Promotion and Relegation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }
}
