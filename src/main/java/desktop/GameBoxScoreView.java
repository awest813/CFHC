package desktop;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

import simulation.BoxScoreView;
import simulation.Game;
import simulation.MatchupView;
import simulation.StatTable;
import simulation.Team;

/** One game: the box score ({@link BoxScoreView}) once it is played, the scouting report ({@link MatchupView}) before. */
final class GameBoxScoreView {

    private static final int WIDTH = 1000;
    private static final int HEIGHT = 800;

    private GameBoxScoreView() {
    }

    static void show(JFrame owner, Game game, Team viewerTeam) {
        if (game.isByeWeek()) {
            JOptionPane.showMessageDialog(owner, DesktopTheme.messageForDialog("No game that week."), "Open week",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (!game.hasPlayed) {
            MatchupView view = new MatchupView(game, viewerTeam);
            Hud.showPage(owner, view.title(), scout(game, view), 720, HEIGHT);
            return;
        }
        BoxScoreView view = new BoxScoreView(game);
        JDialog d = new JDialog(owner, view.headline(), true);
        d.setLayout(new BorderLayout());
        DesktopTheme.styleDialogContentPane(d.getContentPane());
        DesktopTheme.applyWindowIcon(d);
        DesktopTheme.installDialogKeys(d, null);
        d.add(boxScore(game, view), BorderLayout.CENTER);
        d.setSize(WIDTH, HEIGHT);
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    static JPanel boxScore(Game game, BoxScoreView view) {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(DesktopTheme.windowBackground());
        JPanel top = Hud.page();
        top.add(Hud.card("Final", MatchCards.header(game, HomeCards.record(game.awayTeam), HomeCards.record(game.homeTeam),
                game.awayScore + "  \u2013  " + game.homeScore, view.note())));
        root.add(top, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(DesktopTheme.font(Font.BOLD, 12));
        tabs.setOpaque(true);
        tabs.setBackground(DesktopTheme.windowBackground());
        tabs.setForeground(DesktopTheme.textPrimary());
        tabs.addTab("Summary", Hud.scroll(summary(view)));
        tabs.addTab("Player stats", Hud.scroll(players(game, view)));
        tabs.addTab("Play by play", Hud.scroll(plays(view)));
        root.add(tabs, BorderLayout.CENTER);
        return root;
    }

    private static JPanel summary(BoxScoreView view) {
        JPanel quarters = Hud.stack(0);
        quarters.add(PlayerDetailView.buildStatTable(view.score()));
        JPanel scoring = Hud.body(6);
        for (BoxScoreView.Score s : view.scoring()) {
            JPanel row = Hud.line(Hud.fixed(Hud.muted(s.clock()), 66), Hud.wrapped(s.team() + ": " + s.text(), 190, DesktopTheme.textPrimary()),
                    Hud.figure(s.away() + "-" + s.home(), DesktopTheme.textPrimary()));
            scoring.add(scoring.getComponentCount() > 0 ? Hud.divided(row) : row);
        }
        if (scoring.getComponentCount() == 0) scoring.add(Hud.muted("The play-by-play of this game was not kept."));

        JPanel left = Hud.stack(12);
        left.add(Hud.card("Score by quarter", quarters));
        left.add(Hud.card("Team stats", MatchCards.compare(view.teams())));
        left.add(Hud.card("Leaders", MatchCards.compare(view.leaders())));
        JPanel page = new JPanel(new GridLayout(1, 2, 12, 0));
        return framed(page, left, Hud.card("Scoring", scoring));
    }

    private static JPanel players(Game game, BoxScoreView view) {
        return framed(new JPanel(new GridLayout(1, 2, 12, 0)), team(game.awayTeam, view.players(false)), team(game.homeTeam, view.players(true)));
    }

    private static JPanel team(Team team, List<StatTable> tables) {
        JPanel all = Hud.stack(10);
        for (StatTable t : tables) all.add(PlayerDetailView.buildStatTable(t, 155));
        return Hud.card(team.getName(), all);
    }

    /** Two columns at the top of a page. */
    private static JPanel framed(JPanel page, Component left, Component right) {
        page.setBackground(DesktopTheme.windowBackground());
        page.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 16, 12, 16));
        for (Component c : new Component[]{left, right}) {
            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            top.add(c, BorderLayout.NORTH);
            page.add(top);
        }
        return page;
    }

    private static JPanel plays(BoxScoreView view) {
        JPanel page = Hud.page();
        for (BoxScoreView.Period period : view.plays()) {
            JPanel body = Hud.body(6);
            for (BoxScoreView.Play p : period.plays()) {
                JPanel words = Hud.stack(1);
                if (!p.situation().isEmpty()) words.add(Hud.muted(p.situation()));
                words.add(Hud.wrapped(p.text(), 500, DesktopTheme.textPrimary()));
                JPanel row = Hud.line(Hud.fixed(Hud.muted(p.clock()), 48), words,
                        p.score().isEmpty() ? null : Hud.pill(p.score(), DesktopTheme.successGreen()));
                body.add(body.getComponentCount() > 0 ? Hud.divided(row) : row);
            }
            page.add(Hud.card(period.title(), body));
        }
        if (page.getComponentCount() == 0) page.add(Hud.muted("The play-by-play of this game was not kept."));
        return page;
    }

    static JPanel scout(Game game, MatchupView view) {
        JPanel page = Hud.page();
        int home = view.homeChance();
        page.add(Hud.card("Matchup", MatchCards.header(game, 100 - home + "% to win", home + "% to win",
                game.isNeutralSite() ? "v" : "at", view.note())));
        List<String> advice = view.advice();
        if (!advice.isEmpty()) page.add(Hud.card("What your staff sees", MatchCards.list(advice, 480)));
        page.add(Hud.card("Side by side", MatchCards.compare(view.teams())));
        for (boolean side : new boolean[]{false, true}) {
            List<String> hurt = view.injuries(side);
            if (!hurt.isEmpty()) page.add(Hud.card((side ? game.homeTeam : game.awayTeam).getName() + " injuries", MatchCards.list(hurt, 480)));
        }
        return page;
    }
}
