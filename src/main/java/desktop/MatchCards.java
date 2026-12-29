package desktop;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JPanel;

import simulation.BoxScoreView;
import simulation.Game;
import simulation.Team;

/** What the game pages share: the two teams at the top, and lines that set one against the other. */
final class MatchCards {

    private MatchCards() {
    }

    /** Both crests and names with {@code middle} between them, over a muted note. */
    static JPanel header(Game game, String away, String home, String middle, String note) {
        JPanel row = new JPanel(new GridBagLayout());
        row.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        row.add(side(game.awayTeam, away, false), c);
        c.weightx = 0;
        c.insets = new Insets(0, 14, 0, 14);
        row.add(Hud.text(middle, 24, true, DesktopTheme.textPrimary()), c);
        c.weightx = 1;
        c.insets = new Insets(0, 0, 0, 0);
        row.add(side(game.homeTeam, home, true), c);
        JPanel body = Hud.body(10);
        body.add(row);
        JLabel under = Hud.muted(note);
        under.setHorizontalAlignment(JLabel.CENTER);
        body.add(under);
        return body;
    }

    private static JPanel side(Team team, String under, boolean right) {
        JPanel words = Hud.stack(2);
        JLabel name = Hud.text(HomeCards.ranked(team), 18, true, DesktopTheme.textPrimary());
        JLabel line = Hud.muted(under);
        if (right) {
            name.setHorizontalAlignment(JLabel.RIGHT);
            line.setHorizontalAlignment(JLabel.RIGHT);
        }
        words.add(name);
        words.add(line);
        Component crest = Hud.crest(team, 48);
        JPanel side = right ? Hud.line(null, words, crest) : Hud.line(crest, words, null);
        side.setPreferredSize(new Dimension(10, side.getPreferredSize().height)); // both sides equally wide
        return side;
    }

    /** One line for each comparison: away on the left, home on the right, the better side bright. */
    static JPanel compare(List<BoxScoreView.Compare> lines) {
        JPanel body = Hud.body(6);
        for (BoxScoreView.Compare c : lines) {
            JPanel row = new JPanel(new GridBagLayout());
            row.setOpaque(false);
            GridBagConstraints at = new GridBagConstraints();
            at.fill = GridBagConstraints.HORIZONTAL;
            at.weightx = 1;
            row.add(value(c.away(), c.better() < 0, c.better() == 0, JLabel.LEFT), at);
            at.weightx = 0;
            JLabel label = Hud.muted(c.label());
            label.setHorizontalAlignment(JLabel.CENTER);
            row.add(Hud.fixed(label, 130), at);
            at.weightx = 1;
            row.add(value(c.home(), c.better() > 0, c.better() == 0, JLabel.RIGHT), at);
            body.add(body.getComponentCount() > 0 ? Hud.divided(row) : row);
        }
        return body;
    }

    private static Component value(String text, boolean better, boolean even, int align) {
        JPanel lines = Hud.stack(1);
        String[] parts = text.split("\n");
        for (int i = 0; i < parts.length; i++) {
            Color color = i > 0 || !better && !even ? DesktopTheme.textSecondary() : DesktopTheme.textPrimary();
            JLabel l = Hud.text(parts[i], i > 0 ? 12 : Hud.ROW, better || parts.length > 1 && i == 0, color);
            l.setHorizontalAlignment(align);
            lines.add(l);
        }
        lines.setPreferredSize(new Dimension(10, lines.getPreferredSize().height));
        return lines;
    }

    /** Plain lines, one under the other. */
    static JPanel list(List<String> lines, int width) {
        JPanel body = Hud.body(6);
        for (String line : lines) body.add(Hud.wrapped(line, width, DesktopTheme.textPrimary()));
        return body;
    }
}
