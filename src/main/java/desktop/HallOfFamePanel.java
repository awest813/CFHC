package desktop;

import java.util.List;

import javax.swing.JPanel;

import simulation.League;
import simulation.RecordBook;

/** Everyone in the Hall of Fame, the latest class first. */
public class HallOfFamePanel implements LeagueScreen {

    @Override
    public String title() {
        return "Hall of Fame";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        League league = ctx.league();
        return Hud.screen("Hall of Fame", "The best careers in the league. Click a player for his card.", null,
                card(ctx.parent(), league, RecordBook.hallOfFame(league, league.getLeagueHoF())));
    }

    static JPanel card(javax.swing.JFrame owner, League league, List<RecordBook.Famer> famers) {
        JPanel body = Hud.body(0);
        for (RecordBook.Famer f : famers) {
            body.add(Hud.linkRow(Hud.fixed(Hud.pill(f.position(), DesktopTheme.warningText()), 44),
                    Hud.twoLines(f.name(), f.school() + ", " + f.honors(), f.yours()), null,
                    "Open " + f.name() + "'s card", () -> PlayerDetailView.show(owner, f.card(league))));
        }
        if (famers.isEmpty()) body.add(Hud.muted("Nobody yet. Players are considered when their college careers end."));
        return Hud.card(famers.isEmpty() ? "Inductees" : famers.size() + " inducted", body);
    }
}
