package desktop;

import positions.Player;
import simulation.Redshirts;
import simulation.Team;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import java.util.List;

/** Who sits out this season, and before Week 1 who else could ({@link Redshirts}). */
public final class RedshirtDialog {

    private RedshirtDialog() {
    }

    public static void show(JFrame owner, Team team, Runnable onChanged) {
        if (team == null) return;
        JPanel page = Hud.page();
        fill(page, owner, team, onChanged);
        Hud.showPage(owner, "Redshirts", page, 760, 760);
    }

    static void fill(JPanel page, JFrame owner, Team team, Runnable onChanged) {
        page.removeAll();
        Runnable changed = () -> {
            onChanged.run();
            fill(page, owner, team, onChanged);
        };
        boolean open = Redshirts.isOpen(team.league);
        page.add(Hud.wrapped("A redshirted player sits out the season, still develops and keeps his year of eligibility. "
                + Redshirts.summary(team), 530, DesktopTheme.textSecondary()));

        List<Player> out = Redshirts.redshirting(team);
        JPanel now = Hud.body(0);
        for (Player p : out) {
            now.add(row(owner, p, Redshirts.about(p), open ? button("Take back", "Let " + p.name + " play this season", () -> {
                Redshirts.set(team, p, false);
                changed.run();
            }) : null));
        }
        if (out.isEmpty()) now.add(Hud.muted("Nobody is redshirting."));
        page.add(Hud.card("Sitting out this season", now));

        if (!team.getRedshirtList().isEmpty()) {
            JPanel kept = Hud.body(4);
            for (String line : team.getRedshirtList()) kept.add(Hud.row(line));
            page.add(Hud.card("Kept a year of eligibility last season", kept));
        }
        if (open) {
            JPanel could = Hud.body(0);
            for (Redshirts.Candidate c : Redshirts.candidates(team)) {
                Player p = c.player();
                String detail = c.detail() + (c.advice().isEmpty() ? "" : " \u00b7 " + c.advice());
                JButton b = button("Redshirt", c.blocked() == null ? "Sit " + p.name + " out this season" : c.blocked(), () -> {
                    Redshirts.set(team, p, true);
                    changed.run();
                });
                b.setEnabled(c.blocked() == null);
                could.add(row(owner, p, detail, b));
            }
            page.add(Hud.card("Could redshirt", could));
        }
        page.revalidate();
        page.repaint();
    }

    private static JPanel row(JFrame owner, Player p, String detail, JComponent action) {
        JPanel east = Hud.line(null, Hud.fixed(Hud.figure(String.valueOf(p.ratOvr), Hud.ratingColor(p.ratOvr)), 26), Hud.steady(action));
        return Hud.linkRow(Hud.fixed(Hud.text(p.position, Hud.ROW, true, DesktopTheme.textSecondary()), 36),
                Hud.twoLines(p.name, detail, false), east, "Open " + p.name + "'s card", () -> PlayerDetailView.show(owner, p));
    }

    private static JButton button(String label, String hint, Runnable action) {
        JButton b = new JButton(label);
        DesktopTheme.styleHudQuickButton(b, false);
        b.setToolTipText(hint);
        b.addActionListener(e -> action.run());
        return b;
    }
}
