package desktop;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JPanel;

import simulation.AwardsView;
import simulation.League;

/** The award races while they run, and the winners and honor teams afterwards ({@link AwardsView}). */
final class SeasonAwardsDialog {

    private SeasonAwardsDialog() {
    }

    static void show(JFrame owner, League league) {
        AwardsView view = AwardsView.of(league);
        Hud.showPage(owner, view.decided() ? "Season awards" : "Award races", page(owner, view), 1000, 820);
    }

    static JPanel page(JFrame owner, AwardsView view) {
        JPanel page = Hud.page();
        page.add(Hud.muted(view.note()));
        List<CustomCardPanel> races = new ArrayList<>();
        for (AwardsView.Race race : view.races()) {
            if (race.candidates().isEmpty()) continue;
            JPanel body = Hud.body(0);
            for (AwardsView.Candidate c : race.candidates()) {
                boolean won = view.decided() && c.rank() == 1;
                body.add(row(owner, c, Hud.line(Hud.rank(c.rank()), Hud.crest(c.team(), won ? 40 : 28), null), won));
            }
            races.add(Hud.card(race.title(), body));
        }
        page.add(Hud.columns(races));
        List<CustomCardPanel> teams = new ArrayList<>();
        for (AwardsView.HonorTeam team : view.teams()) {
            JPanel body = Hud.body(0);
            for (AwardsView.Candidate c : team.members()) {
                body.add(row(owner, c, Hud.fixed(Hud.pill(c.position(), DesktopTheme.accentBlue()), 44), false));
            }
            teams.add(Hud.card(team.title(), body));
        }
        if (!teams.isEmpty()) page.add(Hud.columns(teams));
        return page;
    }

    private static JPanel row(JFrame owner, AwardsView.Candidate c, Component lead, boolean won) {
        JPanel words = Hud.twoLines((c.player() == null || c.rank() == 0 ? "" : c.position() + " ") + c.name(),
                c.school() + (c.line().isEmpty() ? "" : " \u00b7 " + c.line()), c.yours());
        return Hud.linkRow(lead, words, won ? Hud.pill("Winner", DesktopTheme.warningText()) : null, "Open " + c.name() + "'s card", () -> {
            if (c.player() != null) PlayerDetailView.show(owner, c.player());
            else CoachProfilePanel.show(owner, c.coach());
        });
    }
}
