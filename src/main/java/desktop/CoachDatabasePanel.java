package desktop;

import javax.swing.JComponent;
import javax.swing.JPanel;

import simulation.RecordBook;

/** All-time coaching leaders, the ones still at work and the retired. */
public class CoachDatabasePanel implements LeagueScreen {

    private JComponent stat;

    @Override
    public String title() {
        return "Coaches";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        LeagueHistoryPanel.LeaderCard<RecordBook.CoachStat, RecordBook.Leader> card = LeagueHistoryPanel.careers("Career leaders",
                RecordBook.CoachStat.values(), s -> RecordBook.coaches(ctx.league(), s),
                l -> CoachProfilePanel.show(ctx.parent(), l.coach()));
        stat = card.choice;
        return Hud.screen("Coaches", "Career leaders among every coach in the league. Click one for a full profile.", null, card);
    }

    @Override
    public JComponent searchTarget() {
        return stat;
    }
}
