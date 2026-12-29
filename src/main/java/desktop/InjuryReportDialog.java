package desktop;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;

import positions.Player;
import simulation.Injuries;
import simulation.InjuryReportView;
import simulation.Team;

/** The user's injury report, where hurt players are asked to play or told to sit. */
public final class InjuryReportDialog {

    private InjuryReportDialog() {
    }

    public static void show(JFrame owner, Team team, Runnable onChange) {
        if (team == null) return;
        JPanel page = Hud.page();
        fill(page, owner, team, onChange);
        Hud.showPage(owner, "Injury Report", page, 760, 700);
    }

    static void fill(JPanel page, JFrame owner, Team team, Runnable onChange) {
        page.removeAll();
        InjuryReportView view = new InjuryReportView(team);
        List<Player> yours = new ArrayList<>();
        List<Player> out = new ArrayList<>();
        for (Player p : view.players()) (view.action(p) != null ? yours : out).add(p);

        page.add(Hud.muted(view.summary() + "."));
        if (!yours.isEmpty()) {
            JPanel body = Hud.body(0);
            for (Player p : yours) {
                JButton b = new JButton(view.action(p));
                DesktopTheme.styleHudQuickButton(b, false);
                b.setToolTipText(view.note(p));
                b.addActionListener(e -> {
                    view.toggle(p);
                    if (onChange != null) onChange.run();
                    fill(page, owner, team, onChange);
                });
                body.add(row(owner, p, InjuryReportView.injury(p) + ". Plays at " + Injuries.ratingHurt(p) + ", "
                        + InjuryReportView.riskPercent(p) + "% chance he makes it worse", b));
            }
            page.add(Hud.card("Your call", body));
        }
        if (!out.isEmpty()) {
            JPanel body = Hud.body(0);
            for (Player p : out) {
                body.add(row(owner, p, InjuryReportView.injury(p) + ". " + view.note(p), Hud.muted(InjuryReportView.status(p))));
            }
            page.add(Hud.card("Out", body));
        }
        page.revalidate();
        page.repaint();
    }

    private static JPanel row(JFrame owner, Player p, String detail, javax.swing.JComponent end) {
        JPanel east = Hud.line(null, Hud.fixed(Hud.figure(String.valueOf(p.ratOvr), Hud.ratingColor(p.ratOvr)), 26),
                end instanceof JButton b ? Hud.steady(b) : end);
        return Hud.linkRow(Hud.fixed(Hud.text(p.position, Hud.ROW, true, DesktopTheme.textSecondary()), 36),
                Hud.twoLines(p.name, detail, Injuries.isPlayingHurt(p)), east, "Open " + p.name + "'s card",
                () -> PlayerDetailView.show(owner, p));
    }
}
