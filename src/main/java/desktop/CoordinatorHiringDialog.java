package desktop;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

import simulation.League;
import simulation.StaffSearch;
import simulation.StaffSearch.Candidate;
import simulation.StaffSearch.Side;
import simulation.Team;

/** Picks the user's coordinators ({@link StaffSearch}): one card for each job that is up. */
final class CoordinatorHiringDialog {

    private CoordinatorHiringDialog() {
    }

    /** The jobs that are open or whose contract is up. */
    static void show(JFrame owner, League league) {
        show(owner, league, StaffSearch.due(league.userTeam));
    }

    /** Closing the window keeps what is picked: the current coordinators, or the best applicant for an open job. */
    static void show(JFrame owner, League league, List<Side> sides) {
        Team team = league.userTeam;
        if (sides.isEmpty() || team == null || team.getHeadCoach() == null) return;
        Map<Side, List<Candidate>> lists = new LinkedHashMap<>();
        Map<Side, Candidate> picks = new LinkedHashMap<>();
        for (Side side : sides) {
            List<Candidate> list = StaffSearch.candidates(league, team, side);
            lists.put(side, list);
            picks.put(side, list.get(0));
        }
        JButton done = new JButton("Confirm");
        DesktopTheme.stylePrimaryButton(done);
        JDialog d = Hud.dialog(owner, "Coordinators", page(lists, picks), 640, 820, done);
        done.addActionListener(e -> d.dispose());
        d.setVisible(true);
        picks.forEach((side, pick) -> StaffSearch.choose(league, team, side, pick));
    }

    static JPanel page(Map<Side, List<Candidate>> lists, Map<Side, Candidate> picks) {
        JPanel page = Hud.page();
        page.add(Hud.wrapped("A coordinator's rating counts twice as much on game day as yours. His scheme should match the one you call.",
                450, DesktopTheme.textSecondary()));
        lists.forEach((side, list) -> page.add(card(side, list, picks)));
        return page;
    }

    private static CustomCardPanel card(Side side, List<Candidate> list, Map<Side, Candidate> picks) {
        JPanel body = Hud.body(0);
        ButtonGroup group = new ButtonGroup();
        for (Candidate c : new ArrayList<>(list)) {
            JRadioButton radio = new JRadioButton();
            radio.setOpaque(false);
            radio.setSelected(picks.get(side) == c);
            radio.getAccessibleContext().setAccessibleName(c.name() + ", rated " + c.rating() + ", " + c.scheme());
            radio.addActionListener(e -> picks.put(side, c));
            group.add(radio);

            JPanel text = Hud.stack(1);
            text.add(Hud.text(c.name(), Hud.ROW, c.current(), DesktopTheme.textPrimary()));
            text.add(Hud.muted(c.background() + "  \u00b7  age " + c.age()));
            JPanel east = new JPanel(new BorderLayout(14, 0));
            east.setOpaque(false);
            javax.swing.JLabel scheme = Hud.text(c.scheme(), 12, false, c.fits() ? DesktopTheme.successGreen() : DesktopTheme.textSecondary());
            scheme.setToolTipText(c.fits() ? "Your scheme" : "Not the scheme you run");
            east.add(Hud.fixed(scheme, 110), BorderLayout.CENTER);
            javax.swing.JLabel rating = Hud.figure(String.valueOf(c.rating()), Hud.ratingColor(c.rating()));
            rating.setPreferredSize(new Dimension(28, 20));
            east.add(rating, BorderLayout.EAST);

            JPanel row = Hud.linkRow(radio, text, east, "Pick " + c.name(), radio::doClick);
            row.setBorder(BorderFactory.createEmptyBorder(5, Hud.BLEED, 5, Hud.BLEED));
            body.add(row);
        }
        return Hud.card(side.title(), body);
    }
}
