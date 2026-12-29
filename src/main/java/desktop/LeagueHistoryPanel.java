package desktop;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.List;
import java.util.function.Function;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;

import simulation.League;
import simulation.RecordBook;

/** Season champions beside the all-time leaders among schools. */
public class LeagueHistoryPanel implements LeagueScreen {

    private JComboBox<?> stat;

    @Override
    public String title() {
        return "League History";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        JPanel both = new JPanel(new GridLayout(1, 2, 12, 0));
        both.setOpaque(false);
        both.add(top(champions(ctx)));
        LeaderCard<RecordBook.SchoolStat, RecordBook.Leader> schools = careers("All-time schools", RecordBook.SchoolStat.values(),
                s -> RecordBook.schools(ctx.league(), s), l -> ctx.nav().openTeamDetail(l.team()));
        stat = schools.choice;
        both.add(top(schools));
        return Hud.screen("League History", "Past champions and the programs with the most to show.", null, both);
    }

    private static JPanel top(JComponent card) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(card, BorderLayout.NORTH);
        return p;
    }

    private static JPanel champions(LeagueScreenContext ctx) {
        League league = ctx.league();
        JPanel body = Hud.body(4);
        for (RecordBook.Season s : RecordBook.seasons(league)) {
            JPanel words = Hud.stack(1);
            words.add(Hud.text(s.champion() + ", " + s.championRecord(), 13, true,
                    league.userTeam != null && s.champion().equals(league.userTeam.getName())
                            ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()));
            if (!s.offense().isEmpty()) words.add(Hud.muted("Offensive player: " + s.offense()));
            if (!s.defense().isEmpty()) words.add(Hud.muted("Defensive player: " + s.defense()));
            JPanel left = Hud.line(Hud.figure(String.valueOf(s.year()), DesktopTheme.warningText()),
                    Hud.crest(ctx.teamMap().get(s.champion()), 34), null);
            body.add(Hud.linkRow(left, words, Hud.muted("Final poll \u203A"), "See the final " + s.year() + " poll",
                    () -> poll(ctx, s)));
        }
        if (body.getComponentCount() == 0) body.add(Hud.muted("The first champion is crowned at the end of this season."));
        return Hud.card("Champions", body);
    }

    private static void poll(LeagueScreenContext ctx, RecordBook.Season season) {
        JPanel body = Hud.body(5);
        for (RecordBook.Ranked r : season.top25()) {
            body.add(Hud.line(Hud.rank(r.rank()), Hud.text(r.team(), 13, r.yours(),
                    r.yours() ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()), Hud.figure(r.record(), DesktopTheme.textPrimary())));
        }
        JPanel page = Hud.page();
        page.add(Hud.card("Final top 25", body));
        Hud.showPage(ctx.parent(), season.year() + " final poll", page, 420, 760);
    }

    @Override
    public JComponent searchTarget() {
        return stat;
    }

    /** Schools or coaches by a career total, {@code open} running for a clicked one. */
    static <S> LeaderCard<S, RecordBook.Leader> careers(String title, S[] stats, Function<S, List<RecordBook.Leader>> leaders,
                                                        java.util.function.Consumer<RecordBook.Leader> open) {
        return new LeaderCard<>(title, stats, leaders,
                l -> Hud.linkRow(Hud.line(Hud.rank(l.rank()), Hud.crest(l.team(), 28), null),
                        Hud.twoLines(l.name(), l.detail(), l.yours()),
                        Hud.figure(l.value(), l.yours() ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()),
                        "Open " + l.name(), () -> open.accept(l)),
                "Nobody yet. It fills in as seasons are played.");
    }

    /** A leaderboard with a choice of stat in its title bar. */
    static final class LeaderCard<S, R> extends CustomCardPanel {
        final JComboBox<S> choice;

        LeaderCard(String title, S[] stats, Function<S, List<R>> leaders, Function<R, JComponent> draw, String empty) {
            super(title);
            choice = new JComboBox<>(stats);
            choice.setFont(DesktopTheme.font(java.awt.Font.PLAIN, 13));
            choice.getAccessibleContext().setAccessibleName(title + " by");
            getHeaderBar().add(choice, BorderLayout.EAST);
            JPanel body = Hud.body(0);
            getContentArea().add(body, BorderLayout.CENTER);
            Runnable fill = () -> {
                body.removeAll();
                List<R> rows = leaders.apply(choice.getItemAt(choice.getSelectedIndex()));
                for (R row : rows) body.add(draw.apply(row));
                if (rows.isEmpty()) body.add(Hud.muted(empty));
                body.revalidate();
                body.repaint();
            };
            choice.addActionListener(e -> fill.run());
            fill.run();
        }
    }
}
