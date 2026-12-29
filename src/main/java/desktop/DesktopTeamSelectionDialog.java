package desktop;

import simulation.League;
import simulation.Team;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;

/**
 * Desktop user-team picker used when a loaded Android/portable save has no
 * active user team marker.
 */
public class DesktopTeamSelectionDialog extends JDialog {
    private final League league;
    private Team selectedTeam;
    private boolean confirmed;

    private DesktopTeamSelectionDialog(JFrame owner, League league, String title) {
        super(owner, title, true);
        this.league = league;
        setSize(760, 600);
        setLayout(new BorderLayout());
        DesktopTheme.styleDialogContentPane(getContentPane());
        DesktopTheme.applyWindowIcon(this);
        buildUi();
    }

    private void buildUi() {
        JPanel page = new JPanel(new BorderLayout(10, 10));
        page.setOpaque(true);
        page.setBackground(DesktopTheme.windowBackground());
        page.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Select Your Team");
        title.setFont(DesktopTheme.font(Font.BOLD, 20));
        title.setForeground(DesktopTheme.textPrimary());
        page.add(title, BorderLayout.NORTH);

        JButton selectBtn = new JButton("Use Team");
        DesktopTheme.stylePrimaryButton(selectBtn);
        selectBtn.setEnabled(false);
        TeamPicker picker = new TeamPicker(league, team -> selectBtn.setEnabled(team != null), selectBtn::doClick);
        page.add(picker, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        JButton cancelBtn = new JButton("Cancel");
        DesktopTheme.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());
        selectBtn.addActionListener(e -> {
            Team team = picker.selected();
            if (team == null) return;
            markUserTeam(league, team);
            selectedTeam = team;
            confirmed = true;
            dispose();
        });
        buttons.add(cancelBtn);
        buttons.add(selectBtn);
        page.add(buttons, BorderLayout.SOUTH);

        add(page, BorderLayout.CENTER);
    }

    private static void markUserTeam(League league, Team selected) {
        for (Team team : league.getTeamList()) {
            team.setUserControlled(false);
            if (team.getHeadCoach() != null) {
                team.getHeadCoach().user = false;
            }
        }
        selected.setUserControlled(true);
        if (selected.getHeadCoach() != null) {
            selected.getHeadCoach().user = true;
        }
        league.userTeam = selected;
    }

    public static boolean ensureUserTeam(JFrame owner, League league) {
        if (league.userTeam != null) {
            markUserTeam(league, league.userTeam);
            return true;
        }
        for (Team team : league.getTeamList()) {
            if (team.userControlled) {
                markUserTeam(league, team);
                return true;
            }
        }

        DesktopTeamSelectionDialog dialog = new DesktopTeamSelectionDialog(
                owner, league, "Select User Team");
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
        return dialog.confirmed && dialog.selectedTeam != null;
    }
}
