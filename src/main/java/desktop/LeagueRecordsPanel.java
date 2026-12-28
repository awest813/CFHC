package desktop;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JPanel;

import simulation.RecordBook;

/** The league's records, a card for each kind. */
public class LeagueRecordsPanel implements LeagueScreen {

    @Override
    public String title() {
        return "Records";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        return Hud.screen("League Records", "The best seasons and careers so far. Your program's are in green.", null,
                sections(RecordBook.league(ctx.league()), "Records are entered when a season ends."));
    }

    /** Two columns of record cards, or {@code none} when nothing has been set. */
    static JPanel sections(List<RecordBook.Section> sections, String none) {
        List<CustomCardPanel> cards = new ArrayList<>();
        for (RecordBook.Section section : sections) {
            JPanel body = Hud.body(6);
            for (RecordBook.Entry e : section.entries()) {
                String where = e.team().isEmpty() ? e.year() : e.team() + ", " + e.year();
                JPanel row = Hud.line(null, Hud.twoLines(e.label(), e.holder().isEmpty() ? where : e.holder() + ", " + where, e.yours()),
                        Hud.figure(e.value(), e.yours() ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()));
                body.add(body.getComponentCount() == 0 ? row : Hud.divided(row));
            }
            cards.add(Hud.card(section.title(), body));
        }
        if (cards.isEmpty()) {
            JPanel body = Hud.body(4);
            body.add(Hud.muted(none));
            return Hud.card("Records", body);
        }
        return Hud.columns(cards);
    }
}
