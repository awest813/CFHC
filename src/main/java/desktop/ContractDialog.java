package desktop;

import java.awt.BorderLayout;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import simulation.CoachReview;
import simulation.ContractView;
import simulation.JobSecurity;
import simulation.League;
import simulation.Team;
import staff.HeadCoach;

/** The offseason contract review ({@link ContractView}), or the retirement question for an older coach. */
final class ContractDialog {

    private static final int WIDTH = 560;

    private ContractDialog() {
    }

    /** @return true when the coach retired */
    static boolean show(JFrame owner, League league) {
        Team team = league.userTeam;
        HeadCoach hc = team != null ? team.getHeadCoach() : null;
        if (hc == null) return false;
        if (league.isCareerMode() && hc.age > CoachReview.RETIREMENT_AGE && !league.neverRetire) {
            return askToRetire(owner, hc);
        }
        Hud.showPage(owner, league.getYear() + " contract review", page(team), WIDTH, 700);
        return false;
    }

    static JPanel page(Team team) {
        JPanel page = Hud.page();
        page.add(contractCard(team, 380));
        return page;
    }

    /** The contract, and how the school would judge the coach today. Also shown on My Coach all year. */
    static CustomCardPanel contractCard(Team team, int textWidth) {
        ContractView v = ContractView.of(team);
        JPanel body = Hud.body(8);
        body.add(Hud.text(v.headline(), Hud.LEAD, true, v.fired() ? DesktopTheme.dangerRed() : DesktopTheme.textPrimary()));
        body.add(Hud.facts(3, "Years left", v.years(), "Salary", v.salary() + " a year", "Athletic director approval", v.approval() + "%"));
        if (!v.fired()) body.add(Hud.wrapped(v.status().note(), textWidth, DesktopTheme.textSecondary()));

        JPanel review = Hud.stack(4);
        review.add(Hud.line(null, Hud.label(v.asOf()),
                v.fired() ? null : Hud.muted(v.due())));
        if (!v.fired()) review.add(Hud.row(v.outlook()));
        for (CoachReview.Factor f : v.factors()) {
            review.add(Hud.stat(f.text(), Hud.figure(ContractView.points(f.points()),
                    f.points() > 0 ? DesktopTheme.successGreen() : f.points() < 0 ? DesktopTheme.dangerRed() : DesktopTheme.textSecondary())));
        }
        body.add(Hud.divided(review));

        CustomCardPanel card = Hud.card("Contract", body);
        JobSecurity status = v.status();
        if (!v.fired()) card.getHeaderBar().add(Hud.pill(status.label(), HomeCards.jobColor(status)), BorderLayout.EAST);
        return card;
    }

    private static boolean askToRetire(JFrame owner, HeadCoach hc) {
        JPanel page = Hud.page();
        JPanel body = Hud.body(10);
        body.add(Hud.wrapped("You are " + hc.age + ". You can keep coaching, or end your career here. Ratings slip a little each year past 60.",
                380, DesktopTheme.textPrimary()));
        body.add(Hud.facts(3, "Record", hc.getWins() + "-" + hc.getLosses(),
                "Winning percentage", String.format(Locale.ROOT, "%.0f%%", hc.getWinPCT()),
                "Seasons", String.valueOf(hc.year),
                "National titles", String.valueOf(hc.getNCWins()),
                "Conference titles", String.valueOf(hc.getConfWins()),
                "Bowl wins", String.valueOf(hc.getBowlWins())));
        page.add(Hud.card(hc.name, body));

        JButton retire = new JButton("Retire");
        DesktopTheme.styleSecondaryButton(retire);
        JButton stay = new JButton("Keep coaching");
        DesktopTheme.stylePrimaryButton(stay);
        JDialog d = Hud.dialog(owner, "Retirement", page, WIDTH, 700, retire, stay);
        boolean[] retired = {false};
        stay.addActionListener(e -> d.dispose());
        retire.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(d, DesktopTheme.messageForDialog("End " + hc.name + "'s career?"),
                    "Retire", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            hc.retirement = true;
            retired[0] = true;
            d.dispose();
        });
        d.setVisible(true);
        return retired[0];
    }
}
