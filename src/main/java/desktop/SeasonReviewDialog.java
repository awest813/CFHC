package desktop;

import simulation.SeasonReview;

import javax.swing.JPanel;
import java.awt.Component;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.List;

/** How the user's season went: the finish, where the prestige came from, and any records. */
final class SeasonReviewDialog {

    private SeasonReviewDialog() {
    }

    static void show(Window owner, SeasonReview review) {
        Hud.showPage(owner, review.year() + " Season", buildContent(review), 560, 640);
    }

    static JPanel buildContent(SeasonReview review) {
        JPanel page = Hud.page();
        if (!review.champion().isEmpty()) page.add(Hud.wrapped(review.champion(), 440, DesktopTheme.textPrimary()));
        if (review.team().isEmpty()) return page;

        JPanel facts = new JPanel(new GridLayout(0, 3, 12, 10));
        facts.setOpaque(false);
        for (SeasonReview.Fact f : review.facts()) {
            JPanel cell = Hud.stack(1);
            cell.add(Hud.muted(f.label()));
            cell.add(Hud.text(f.value(), 16, true, DesktopTheme.textPrimary()));
            facts.add(cell);
        }
        JPanel season = Hud.body(8);
        season.add(facts);
        for (String note : review.notes()) season.add(Hud.wrapped(note, 440, DesktopTheme.textPrimary()));
        page.add(Hud.card(review.team(), season));

        JPanel prestige = Hud.body(5);
        List<List<String>> rows = review.prestige().rows();
        for (int i = 0; i < rows.size(); i++) {
            String value = rows.get(i).get(1);
            java.awt.Color color = value.startsWith("+") ? DesktopTheme.successGreen()
                    : value.startsWith("-") ? DesktopTheme.dangerRed() : DesktopTheme.textPrimary();
            JPanel row = Hud.stat(rows.get(i).get(0), Hud.figure(value, color));
            prestige.add((Component) (i == rows.size() - 1 ? Hud.divided(row) : row));
        }
        page.add(Hud.card("Prestige", prestige));

        if (!review.records().isEmpty()) {
            JPanel records = Hud.body(4);
            for (String r : review.records()) records.add(Hud.wrapped(r, 440, DesktopTheme.textPrimary()));
            page.add(Hud.card("Records broken", records));
        }
        return page;
    }
}
