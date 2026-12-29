package desktop;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;

import simulation.Conference;
import simulation.League;
import simulation.Team;

/** Conferences beside their schools: how a new game, or a save with no user team, asks who you coach. */
final class TeamPicker extends JPanel {

    private final JList<Team> teams = new JList<>(new DefaultListModel<>());

    /**
     * @param onSelect runs whenever the choice changes, with null when nothing is picked
     * @param onChoose runs on a double-click or Enter
     */
    TeamPicker(League league, java.util.function.Consumer<Team> onSelect, Runnable onChoose) {
        super(new BorderLayout(12, 12));
        setOpaque(false);

        DefaultListModel<Conference> names = new DefaultListModel<>();
        for (Conference c : league.getConferences()) {
            if (!c.getTeams().isEmpty()) names.addElement(c);
        }
        JList<Conference> conferences = new JList<>(names);
        style(conferences, 40, "Conferences", (list, c, index, selected, focused) -> row(selected, null,
                Hud.text(c.confName, Hud.ROW, selected, textColor(selected)),
                Hud.text(String.valueOf(c.getTeams().size()), 12, false, detailColor(selected))));
        style(teams, 48, "Teams", (list, t, index, selected, focused) -> {
            JPanel words = Hud.stack(1);
            words.add(Hud.text(t.getName(), Hud.ROW, true, textColor(selected)));
            words.add(Hud.text(coach(t), 12, false, detailColor(selected)));
            JLabel prestige = Hud.text("Prestige " + t.getTeamPrestige(), 12, true,
                    selected ? textColor(true) : Hud.ratingColor(t.getTeamPrestige()));
            return row(selected, Hud.crest(t, 32), words, prestige);
        });

        conferences.addListSelectionListener(e -> {
            Conference c = conferences.getSelectedValue();
            if (e.getValueIsAdjusting() || c == null) return;
            List<Team> sorted = new ArrayList<>(c.getTeams());
            sorted.sort(Comparator.comparingInt(Team::getTeamPrestige).reversed());
            DefaultListModel<Team> model = new DefaultListModel<>();
            for (Team t : sorted) model.addElement(t);
            teams.setModel(model);
            onSelect.accept(null);
        });
        teams.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onSelect.accept(teams.getSelectedValue());
        });
        teams.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && teams.getSelectedValue() != null) onChoose.run();
            }
        });
        teams.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "choose");
        teams.getActionMap().put("choose", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (teams.getSelectedValue() != null) onChoose.run();
            }
        });

        JScrollPane left = scroll(conferences);
        left.setPreferredSize(new Dimension(220, 0));
        add(left, BorderLayout.WEST);
        add(scroll(teams), BorderLayout.CENTER);
        if (!names.isEmpty()) conferences.setSelectedIndex(0);
    }

    Team selected() {
        return teams.getSelectedValue();
    }

    JList<Team> teamList() {
        return teams;
    }

    private static String coach(Team t) {
        return t.getHeadCoach() == null ? "No head coach" : "Head coach " + t.getHeadCoach().name + " (" + t.getHeadCoach().ratOvr + ")";
    }

    private static <T> void style(JList<T> list, int rowHeight, String name, ListCellRenderer<T> renderer) {
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(rowHeight);
        list.setBackground(DesktopTheme.tableBase());
        list.setCellRenderer(renderer);
        list.getAccessibleContext().setAccessibleName(name);
    }

    private static java.awt.Color textColor(boolean selected) {
        return selected ? java.awt.Color.WHITE : DesktopTheme.textPrimary();
    }

    private static java.awt.Color detailColor(boolean selected) {
        return selected ? java.awt.Color.WHITE : DesktopTheme.textSecondary();
    }

    private static Component row(boolean selected, Component west, Component center, Component east) {
        JPanel row = Hud.line(west, center, east);
        row.setOpaque(true);
        row.setBackground(selected ? DesktopTheme.selectionAccent() : DesktopTheme.tableBase());
        row.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        return row;
    }

    private static JScrollPane scroll(JList<?> list) {
        JScrollPane s = new JScrollPane(list);
        s.setBorder(BorderFactory.createLineBorder(DesktopTheme.borderSubtle()));
        s.getViewport().setBackground(DesktopTheme.tableBase());
        return s;
    }
}
