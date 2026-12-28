package desktop;

import simulation.GameBoard;
import simulation.Team;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.GridLayout;

import java.util.List;

/** Bowls, playoff and conference title games, one card per round. */
final class PostseasonDialog {

    private PostseasonDialog() {
    }

    static void show(JFrame owner, String title, List<GameBoard.Section> sections, String empty, Team userTeam) {
        Hud.showPage(owner, title, buildContent(owner, sections, empty, userTeam), 720, 680);
    }

    static JPanel buildContent(JFrame owner, List<GameBoard.Section> sections, String empty, Team userTeam) {
        JPanel page = Hud.page();
        if (sections.isEmpty()) page.add(Hud.row(empty));
        for (GameBoard.Section section : sections) {
            JPanel body = Hud.body(2);
            if (!section.note().isEmpty()) body.add(Hud.wrapped(section.note(), 600, DesktopTheme.textSecondary()));
            for (GameBoard.Line line : section.games()) body.add(gameRow(owner, line, userTeam));
            page.add(Hud.card(section.title(), body));
        }
        return page;
    }

    /** "Rose Bowl      #3 Ohio State  31  28  #9 Oregon", the winner in full strength. */
    private static JPanel gameRow(JFrame owner, GameBoard.Line line, Team userTeam) {
        JPanel teams = new JPanel(new GridLayout(1, 2, 16, 0));
        teams.setOpaque(false);
        teams.add(side(line.away(), line.homeWon(), userTeam, false));
        teams.add(side(line.home(), line.awayWon(), userTeam, true));
        JLabel label = Hud.fixed(Hud.muted(line.label()), 170);
        label.setToolTipText(line.label());
        return Hud.linkRow(label, teams, null, line.game() == null ? null : "Open the box score",
                line.game() == null ? null : () -> GameBoxScoreView.show(owner, line.game(), userTeam));
    }

    /** Scores meet in the middle, names on the outside. */
    private static JPanel side(GameBoard.Side side, boolean lost, Team userTeam, boolean home) {
        boolean mine = userTeam != null && userTeam.getName().equals(side.name());
        java.awt.Color color = mine ? DesktopTheme.successGreen() : lost ? DesktopTheme.textSecondary() : DesktopTheme.textPrimary();
        JLabel name = Hud.text(side.label(), Hud.ROW, !lost && side.score() != null || mine, color);
        name.setHorizontalAlignment(home ? JLabel.LEFT : JLabel.RIGHT);
        JLabel figure = Hud.figure(side.score() == null ? side.record() : String.valueOf(side.score()),
                side.score() == null ? DesktopTheme.textSecondary() : color);
        Hud.fixed(figure, 40);
        if (home) figure.setHorizontalAlignment(JLabel.LEFT);
        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setOpaque(false);
        p.add(name, BorderLayout.CENTER);
        p.add(figure, home ? BorderLayout.WEST : BorderLayout.EAST);
        return p;
    }
}
