package desktop;

import java.awt.Color;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;

import simulation.MatchupView;
import simulation.Team;
import simulation.WeekReview;

/** The page after a week is played ({@link WeekReview}). */
final class WeekReviewDialog {

    private static final int WIDTH = 620;

    private WeekReviewDialog() {
    }

    static void show(JFrame owner, WeekReview review, Team user) {
        JButton go = new JButton("Continue");
        DesktopTheme.stylePrimaryButton(go);
        JButton box = new JButton("Box score");
        DesktopTheme.styleSecondaryButton(box);
        JDialog d = review.game == null ? Hud.dialog(owner, review.title, page(owner, review, user), WIDTH, 760, go)
                : Hud.dialog(owner, review.title, page(owner, review, user), WIDTH, 760, box, go);
        box.addActionListener(e -> GameBoxScoreView.show(owner, review.game, user));
        go.addActionListener(e -> d.dispose());
        d.setVisible(true);
    }

    static JPanel page(JFrame owner, WeekReview review, Team user) {
        JPanel page = Hud.page();
        if (!review.result.isEmpty()) {
            JPanel body = Hud.body(6);
            Color color = review.outcome > 0 ? DesktopTheme.successGreen() : review.outcome < 0 ? DesktopTheme.dangerRed() : DesktopTheme.textPrimary();
            body.add(Hud.line(null, Hud.text(review.result, 20, true, color), Hud.text(HomeCards.record(user), Hud.LEAD, true, DesktopTheme.textPrimary())));
            for (String line : review.leaders) body.add(Hud.muted(line));
            page.add(Hud.card(user.getName(), body));
        }
        if (review.next != null) {
            MatchupView next = new MatchupView(review.next, user);
            JPanel body = Hud.body(4);
            boolean home = review.next.homeTeam == user;
            int chance = home ? next.homeChance() : 100 - next.homeChance();
            body.add(Hud.linkRow(null, Hud.twoLines(next.title(), next.note(), false),
                    Hud.figure(chance + "% to win", HomeCards.chanceColor(chance)), "Open the scouting report",
                    () -> GameBoxScoreView.show(owner, review.next, user)));
            page.add(Hud.card("Next game", body));
        }
        if (!review.headlines.isEmpty()) page.add(Hud.card("Headlines", MatchCards.list(review.headlines, 420)));
        if (!review.injuries.isEmpty()) page.add(Hud.card("Injuries", MatchCards.list(review.injuries, 420)));

        JPanel poll = Hud.body(5);
        for (WeekReview.Ranked r : review.poll) {
            boolean yours = r.team() == user;
            poll.add(Hud.line(Hud.rank(r.rank()),
                    Hud.text(r.team().getName(), Hud.ROW, yours, yours ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()),
                    Hud.line(Hud.muted(r.record()), null, Hud.fixed(moved(r), 44))));
        }
        page.add(Hud.card("Top 10", poll));
        return page;
    }

    private static javax.swing.JLabel moved(WeekReview.Ranked r) {
        if (r.entered()) return Hud.figure("New", DesktopTheme.successGreen());
        if (r.move() == 0) return Hud.figure("", DesktopTheme.textSecondary());
        return Hud.figure((r.move() > 0 ? "+" : "\u2212") + Math.abs(r.move()), r.move() > 0 ? DesktopTheme.successGreen() : DesktopTheme.dangerRed());
    }
}
