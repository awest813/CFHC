package desktop;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;

import simulation.League;
import simulation.Leaderboards;
import simulation.Leaderboards.PlayerStat;
import simulation.Leaderboards.TeamStat;

/** Two league tables side by side, each with its own choice of stat. */
final class LeaderboardPanel implements LeagueScreen {

    private final boolean players;
    private JComboBox<?> first;
    /** The stat last picked on each card, kept when a new week rebuilds the page. */
    private final java.util.Map<String, Integer> picked = new java.util.HashMap<>();

    private LeaderboardPanel(boolean players) {
        this.players = players;
    }

    static LeaderboardPanel teams() {
        return new LeaderboardPanel(false);
    }

    static LeaderboardPanel players() {
        return new LeaderboardPanel(true);
    }

    @Override
    public String title() {
        return players ? "Player Stats" : "Team Rankings";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        first = null;
        JPanel both = new JPanel(new GridLayout(1, 2, 12, 0));
        both.setOpaque(false);
        League league = ctx.league();
        if (players) {
            PlayerStat[] offense = Arrays.stream(PlayerStat.values()).filter(PlayerStat::isOffense).toArray(PlayerStat[]::new);
            PlayerStat[] others = Arrays.stream(PlayerStat.values()).filter(s -> !s.isOffense()).toArray(PlayerStat[]::new);
            both.add(card(ctx, "Offense", offense, s -> Leaderboards.players(league, s)));
            both.add(card(ctx, "Defense and kicking", others, s -> Leaderboards.players(league, s)));
        } else {
            TeamStat[] standing = Arrays.stream(TeamStat.values()).filter(s -> !s.isGameStat()).toArray(TeamStat[]::new);
            TeamStat[] games = Arrays.stream(TeamStat.values()).filter(TeamStat::isGameStat).toArray(TeamStat[]::new);
            both.add(card(ctx, "Ratings and standing", standing, s -> Leaderboards.teams(league, s)));
            both.add(card(ctx, "On the field", games, s -> Leaderboards.teams(league, s)));
        }
        return Hud.screen(title(), players ? "This season's leaders. Your players are always listed." : "Every program, by any measure.",
                null, both);
    }

    private <S> JPanel card(LeagueScreenContext ctx, String title, S[] stats, Function<S, List<Leaderboards.Row>> rows) {
        LeagueHistoryPanel.LeaderCard<S, Leaderboards.Row> card = new LeagueHistoryPanel.LeaderCard<>(title, stats, rows,
                r -> Hud.linkRow(Hud.line(Hud.rank(r.rank()), Hud.crest(r.team(), 28), null),
                        Hud.twoLines(r.name(), r.detail(), r.yours()),
                        Hud.figure(r.value(), r.yours() ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()),
                        "Open " + r.name(), () -> {
                            if (r.player() != null) PlayerDetailView.show(ctx.parent(), r.player());
                            else ctx.nav().openTeamDetail(r.team());
                        }),
                players ? "Nothing yet. It fills in as games are played." : "");
        card.choice.setSelectedIndex(picked.getOrDefault(title, 0));
        card.choice.addActionListener(e -> picked.put(title, card.choice.getSelectedIndex()));
        if (first == null) first = card.choice;
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(card, BorderLayout.NORTH);
        return top;
    }

    @Override
    public JComponent searchTarget() {
        return first;
    }
}
