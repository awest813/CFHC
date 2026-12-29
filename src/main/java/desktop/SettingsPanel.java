package desktop;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import simulation.AudioEvent;
import simulation.AudioManager;
import simulation.LeagueRule;
import simulation.LeagueSettingsOptions;

/** The league's rules as they stand, with a button to change them. */
public class SettingsPanel implements LeagueScreen {

    @Override
    public String title() {
        return "Settings";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        LeagueSettingsOptions now = LeagueSettingsOptions.fromLeague(ctx.league());
        List<JPanel> cards = new ArrayList<>();
        JPanel display = Hud.body(6);
        display.add(row("Theme", DesktopTheme.isDark() ? "Dark" : "Light", true));
        display.add(row("High contrast", DesktopTheme.isHighContrast() ? "On" : "Off", DesktopTheme.isHighContrast()));
        cards.add(Hud.card("Display", display));
        LeagueRuleForm.GROUPS.forEach((title, rules) -> {
            JPanel body = Hud.body(6);
            for (LeagueRule rule : rules) {
                boolean on = rule.isOn(now);
                JPanel row = row(rule.title, on ? "On" : "Off", on);
                row.setToolTipText(rule.detail);
                body.add(row);
                if (rule == LeagueRule.WIDE_REALIGNMENT && on) {
                    body.add(row("Lower-division schools moving up", ctx.league().fcsPromotionSummary(), true));
                }
            }
            cards.add(Hud.card(title, body));
        });

        JButton edit = new JButton("Change Settings\u2026");
        DesktopTheme.styleHudQuickButton(edit, false);
        edit.setMnemonic(java.awt.event.KeyEvent.VK_C);
        edit.setToolTipText("Change league rules and display options (Ctrl+,)");
        edit.addActionListener(e -> {
            LeagueHomeView home = ctx.parent() instanceof LeagueHomeView h ? h : null;
            AudioManager sounds = home == null ? null : home.uiSounds();
            if (sounds != null) sounds.play(AudioEvent.UI_CLICK);
            if (!SettingsDialog.show(ctx.parent(), ctx.league(), sounds)) return;
            if (sounds != null) sounds.play(AudioEvent.CONFIRM);
            if (home != null) home.onSettingsAppliedExternally();
        });
        return Hud.screen("Settings", "How this league works and how it looks.", Hud.line(edit, null, null), Hud.columns(cards));
    }

    private static JPanel row(String label, String value, boolean on) {
        JLabel v = Hud.text(value, Hud.ROW, true, on ? DesktopTheme.textPrimary() : DesktopTheme.textSecondary());
        return Hud.line(null, Hud.row(label), v);
    }
}
