package desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.WindowConstants;

import simulation.CoachMarket;
import simulation.League;
import simulation.Team;
import staff.HeadCoach;

/** The head coaching jobs on offer ({@link CoachMarket#offers}), one card each. */
final class JobOffersDialog {

    private static final int WIDTH = 620;

    private JobOffersDialog() {
    }

    /** Offers after a firing, one of which has to be taken. @return true when the coach took a job */
    static boolean showJobOffers(JFrame owner, League league) {
        return show(owner, league, true);
    }

    /** Offers to a coach on the rise, who may stay. @return true when the coach took a job */
    static boolean showPromotions(JFrame owner, League league) {
        return show(owner, league, false);
    }

    private static boolean show(JFrame owner, League league, boolean fired) {
        Team team = league.userTeam;
        HeadCoach coach = team != null ? team.getHeadCoach() : null;
        List<CoachMarket.Offer> offers = CoachMarket.offers(league, coach, fired);
        if (offers.isEmpty()) {
            if (coach != null) coach.promotionCandidate = false;
            return false;
        }
        boolean[] accepted = {false};
        JDialog[] d = new JDialog[1];
        JPanel page = page(league, coach, offers, fired, offer -> {
            if (JOptionPane.showConfirmDialog(d[0], DesktopTheme.messageForDialog("Take over " + offer.name() + "?\n"
                            + offer.years() + " years at " + offer.salary() + " a year."),
                    "New job", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            CoachMarket.accept(league, coach, offer.team());
            accepted[0] = true;
            d[0].dispose();
        });
        if (fired) {
            d[0] = Hud.dialog(owner, "Job offers", page, WIDTH, 760);
            d[0].setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE); // a fired coach has to pick one
        } else {
            JButton stay = new JButton("Stay at " + team.getName());
            DesktopTheme.stylePrimaryButton(stay);
            d[0] = Hud.dialog(owner, "Job offers", page, WIDTH, 760, stay);
            stay.addActionListener(e -> d[0].dispose());
        }
        d[0].setVisible(true);
        if (!accepted[0]) coach.promotionCandidate = false;
        return accepted[0];
    }

    static JPanel page(League league, HeadCoach coach, List<CoachMarket.Offer> offers, boolean fired,
                       java.util.function.Consumer<CoachMarket.Offer> onTake) {
        JPanel page = Hud.page();
        Team now = league.userTeam;
        page.add(Hud.wrapped(fired ? now.getName() + " has let you go. These schools want to talk."
                : "Your work at " + now.getName() + " (prestige #" + now.getRankTeamPrestige() + ") has been noticed.",
                430, DesktopTheme.textPrimary()));
        for (CoachMarket.Offer o : offers) {
            JPanel body = Hud.body(8);
            JPanel head = Hud.stack(2);
            head.add(Hud.text(o.name(), Hud.LEAD, true, DesktopTheme.textPrimary()));
            head.add(Hud.muted(o.record() + " last season  \u00b7  " + o.opening()));
            JButton take = new JButton("Take the job");
            DesktopTheme.styleSecondaryButton(take);
            take.getAccessibleContext().setAccessibleName("Take the job at " + o.name());
            take.addActionListener(e -> onTake.accept(o));
            JPanel east = new JPanel(new BorderLayout());
            east.setOpaque(false);
            east.add(take, BorderLayout.NORTH);
            body.add(Hud.line(Hud.crest(o.team(), 40), head, east));
            body.add(Hud.facts(3, "Prestige", o.prestige() + " (#" + o.prestigeRank() + ")", "Contract", o.years() + " years",
                    "Salary", o.salary() + " a year"));
            body.add(Hud.muted(o.goal() + ".  " + o.roster() + "."));
            CustomCardPanel card = Hud.card(o.conference(), body);
            Color color = o.step() > 0 ? DesktopTheme.successGreen() : o.step() < 0 ? DesktopTheme.warningText() : DesktopTheme.textSecondary();
            card.getHeaderBar().add(Hud.pill(o.stepText(), color), BorderLayout.EAST);
            page.add(card);
        }
        return page;
    }
}
