package desktop;

import positions.Player;
import simulation.DepthChart;
import simulation.Team;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** The depth chart, a card for each position; the user reorders their own team ({@link DepthChart}). */
final class DepthChartPanel {

    private DepthChartPanel() {
    }

    static JComponent build(JFrame owner, Team team, Runnable onChanged) {
        JPanel holder = Hud.page();
        fill(holder, owner, team, onChanged);
        return Hud.scroll(holder);
    }

    private static void fill(JPanel holder, JFrame owner, Team team, Runnable onChanged) {
        holder.removeAll();
        boolean mine = team.isUserControlled();
        if (mine) {
            holder.add(Hud.muted("Move a player up to play him ahead of somebody rated higher. Your order holds through injuries and lasts the season."));
        }
        Runnable changed = () -> {
            onChanged.run();
            fill(holder, owner, team, onChanged);
        };
        List<CustomCardPanel> cards = new ArrayList<>();
        for (DepthChart.Unit unit : DepthChart.of(team)) {
            JPanel body = Hud.body(0);
            JButton reset = null;
            if (mine && unit.ordered()) {
                reset = new JButton("Sort by rating");
                DesktopTheme.styleHudQuickButton(reset, false);
                reset.addActionListener(e -> {
                    DepthChart.reset(team, unit.position());
                    changed.run();
                });
            }
            body.add(Hud.line(null, Hud.muted(unit.summary()), reset));
            DepthChart.Role last = null;
            for (DepthChart.Slot slot : unit.slots()) {
                JPanel row = row(owner, team, slot, mine, changed);
                body.add(last == null || last == slot.role() ? row : Hud.divided(row));
                last = slot.role();
            }
            cards.add(Hud.card(unit.title(), body));
        }
        holder.add(Hud.columns(cards));
        holder.revalidate();
        holder.repaint();
    }

    private static JPanel row(JFrame owner, Team team, DepthChart.Slot slot, boolean mine, Runnable changed) {
        Player p = slot.player();
        Color lead = switch (slot.role()) {
            case STARTER -> DesktopTheme.successGreen();
            case OUT -> DesktopTheme.dangerRed();
            default -> DesktopTheme.textSecondary();
        };
        JButton up = null;
        if (mine) {
            up = new JButton("Move up");
            DesktopTheme.styleHudQuickButton(up, false);
            up.setToolTipText("Put " + p.name + " one place higher");
            up.setVisible(DepthChart.canMoveUp(team, p));
            up.addActionListener(e -> {
                DepthChart.moveUp(team, p);
                changed.run();
            });
        }
        JPanel east = Hud.line(null, Hud.fixed(Hud.figure(String.valueOf(p.ratOvr), Hud.ratingColor(p.ratOvr)), 26), Hud.steady(up));
        return Hud.linkRow(Hud.fixed(Hud.text(slot.lead(), Hud.ROW, true, lead), 36),
                Hud.twoLines(p.name, slot.detail(), false), east, "Open " + p.name + "'s card", () -> PlayerDetailView.show(owner, p));
    }
}
