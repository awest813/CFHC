package desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import positions.Player;
import simulation.CoachAgenda;
import simulation.Game;
import simulation.League;
import simulation.SeasonFlowOrder;
import simulation.SeasonPresentation;
import simulation.Team;
import simulation.TeamColors;

/** The desktop home screen: the next game on top, then what to do and how the program stands. */
public class DashboardPanel implements LeagueScreen {

    public record Callbacks(
        Runnable playWeek,
        Runnable openUserTeamDetail,
        Runnable saveLeague,
        Consumer<CoachAgenda.Target> openAgenda
    ) {}

    private final Callbacks cb;
    private final DesktopUiBridge bridge;
    private final League league;

    public DashboardPanel(League league, DesktopUiBridge bridge, Callbacks cb) {
        this.league = league;
        this.bridge = bridge;
        this.cb = cb;
    }

    @Override
    public String title() {
        return "Home";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        return buildPanel(ctx);
    }

    private JPanel buildPanel(LeagueScreenContext ctx) {
        JPanel panel = new JPanel(new BorderLayout(DashboardCardGrid.GAP, DashboardCardGrid.GAP));
        panel.setOpaque(true);
        panel.setBackground(DesktopTheme.windowBackground());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panel.add(new Banner(), BorderLayout.NORTH);
        Team team = league.userTeam;
        if (team == null) return panel;

        Runnable roster = cb.openUserTeamDetail();
        Consumer<Team> openTeam = t -> {
            if (ctx != null) ctx.nav().openTeamDetail(t);
        };
        Consumer<Player> openPlayer = p -> {
            if (ctx != null && ctx.parent() != null) PlayerDetailView.show(ctx.parent(), p);
        };
        JLabel budget = Hud.figure(DesktopRecruitingBudget.format(budget(ctx)), DesktopTheme.successGreen());

        DashboardCardGrid grid = new DashboardCardGrid();
        grid.add(HomeCards.agenda(league, cb.openAgenda()));
        if (league.currentWeek == 0) grid.add(HomeCards.outlook(league));
        grid.add(HomeCards.overall(team, roster));
        grid.add(HomeCards.schedule(team, roster, openTeam));
        grid.add(HomeCards.standings(team, screen(ctx, "Standings"), openTeam));
        grid.add(HomeCards.poll(league, screen(ctx, "Poll Rankings"), openTeam));
        grid.add(HomeCards.news(league, screen(ctx, "News")));
        grid.add(HomeCards.bestPlayers(team, roster, openPlayer));
        grid.add(HomeCards.leaders(team, screen(ctx, "Player Stats"), openPlayer));
        grid.add(HomeCards.recruiting(team, budget, screen(ctx, "Recruiting")));
        grid.add(HomeCards.morale(team));
        grid.add(HomeCards.program(team, () -> cb.openAgenda().accept(CoachAgenda.Target.PROGRAM)));
        grid.add(HomeCards.coach(team, screen(ctx, "My Coach")));

        JScrollPane scroll = new JScrollPane(grid,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        panel.add(scroll, BorderLayout.CENTER);

        // Changing screens only flips cards, so money spent on the recruiting
        // board is read again whenever Home comes back.
        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                budget.setText(DesktopRecruitingBudget.format(budget(ctx)));
            }
        });
        return panel;
    }

    private int budget(LeagueScreenContext ctx) {
        return DesktopRecruitingBudget.forTeam(league.userTeam, ctx != null ? ctx.parent() : null);
    }

    private static Runnable screen(LeagueScreenContext ctx, String title) {
        return () -> {
            if (ctx != null) ctx.nav().selectScreen(title);
        };
    }

    /** Next game, how the teams compare, and the button that plays it. */
    private final class Banner extends JPanel {
        private final Color accent;

        Banner() {
            super(new BorderLayout(24, 12));
            Team user = league.userTeam;
            accent = user != null ? TeamColors.primary(user.getAbbr()) : DesktopTheme.selectionAccent();
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(14, 20, 16, 20));
            add(phases(), BorderLayout.NORTH);
            Game next = user != null ? DesktopWeekResult.findUpcomingGame(user) : null;
            add(next != null ? matchup(user, next) : message(), BorderLayout.CENTER);
            add(actions(user), BorderLayout.EAST);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Hud.smooth(g);
            g2.setColor(DesktopTheme.tableBase());
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.setPaint(new java.awt.GradientPaint(0, 0, alpha(accent, 110), getWidth() * 0.7f, 0, alpha(accent, 0)));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.setColor(DesktopTheme.borderSubtle());
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.dispose();
            super.paintComponent(g);
        }

        private Color alpha(Color c, int a) {
            return new Color(c.getRed(), c.getGreen(), c.getBlue(), DesktopTheme.isDark() ? a : a / 2);
        }
    }

    /** Where the year stands: Preseason, Regular Season, Postseason, Offseason, Recruiting. */
    private JComponent phases() {
        String now = SeasonFlowOrder.isRecruitingGate(league.currentWeek, league.regSeasonWeeks)
                ? "Recruiting" : SeasonPresentation.getSeasonCycleLabel(league);
        JPanel p = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        for (String phase : SeasonFlowOrder.CYCLE_ORDER) {
            if (p.getComponentCount() > 0) p.add(Hud.text("   \u203A   ", Hud.LABEL, false, DesktopTheme.textSecondary()));
            boolean on = phase.equals(now);
            p.add(Hud.text(phase, 12, on, on ? DesktopTheme.textPrimary() : DesktopTheme.textSecondary()));
        }
        return p;
    }

    private JComponent matchup(Team user, Game game) {
        Team opp = game.homeTeam == user ? game.awayTeam : game.homeTeam;
        boolean home = DesktopWeekResult.userIsHome(game, user);
        JPanel sides = new JPanel(new GridBagLayout());
        sides.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0;
        c.weightx = 0;
        sides.add(side(user, false), c);
        c.insets = new java.awt.Insets(0, 26, 0, 26);
        sides.add(Hud.text(home ? "vs" : "at", Hud.LEAD, true, DesktopTheme.textSecondary()), c);
        c.insets = new java.awt.Insets(0, 0, 0, 0);
        sides.add(side(opp, true), c);
        int chance = simulation.WinChance.percent(game, user);
        JPanel odds = Hud.stack(2);
        odds.add(Hud.text(chance + "%", 20, true, HomeCards.chanceColor(chance)));
        odds.add(Hud.text("chance to win", 12, false, DesktopTheme.textSecondary()));
        c.insets = new java.awt.Insets(0, 40, 0, 0);
        sides.add(odds, c);
        c.weightx = 1;
        sides.add(new JLabel(), c);

        JPanel body = Hud.stack(12);
        body.add(sides);
        body.add(Hud.text(gameLine(user, game), 12, false, DesktopTheme.textSecondary()));
        return body;
    }

    private static JComponent side(Team t, boolean opponent) {
        JPanel words = Hud.stack(2);
        words.add(Hud.text(HomeCards.ranked(t), 20, true, DesktopTheme.textPrimary()));
        words.add(Hud.text(HomeCards.record(t) + "   \u00b7   Off " + (int) t.teamOffTalent + "   Def " + (int) t.teamDefTalent,
                Hud.ROW, false, DesktopTheme.textSecondary()));
        return Hud.line(Hud.crest(t, 52), words, null);
    }

    /** "Week 8, ACC game. Last time out: beat UConn 33-21." */
    private String gameLine(Team user, Game game) {
        StringBuilder sb = new StringBuilder(league.currentWeek == 0 ? "Week 1"
                : SeasonPresentation.getSeasonWeekChipText(league).split("  ")[0]);
        String name = game.gameName == null ? "" : game.gameName;
        if (name.equals("OOC")) sb.append(", non-conference");
        else if (name.equals("Conference") || name.contains(String.valueOf(user.getConference()))) sb.append(", conference game");
        else if (!name.isEmpty()) sb.append(", ").append(name);
        Game last = DesktopWeekResult.findMostRecentPlayed(user);
        if (last != null) {
            int us = DesktopWeekResult.userScore(last, user);
            int them = DesktopWeekResult.opponentScore(last, user);
            sb.append("   \u00b7   Last game: ").append(us > them ? "beat " : "lost to ")
                    .append(DesktopWeekResult.opponentName(last, user)).append(' ')
                    .append(Math.max(us, them)).append('-').append(Math.min(us, them));
        }
        return sb.toString();
    }

    /** Between games the banner says what the next step is. */
    private JComponent message() {
        JPanel body = Hud.stack(4);
        body.add(Hud.text(SeasonPresentation.getPlayWeekLabel(league), 24, true, DesktopTheme.textPrimary()));
        body.add(Hud.text(bridge != null && bridge.isAwaitingDockedRecruiting()
                ? "Finish recruiting before rolling into the next year." : SeasonPresentation.getNextActionHint(league),
                Hud.ROW, false, DesktopTheme.textSecondary()));
        return body;
    }

    private JComponent actions(Team user) {
        JButton play = new JButton(SeasonPresentation.getPlayWeekLabel(league));
        DesktopTheme.styleHudQuickButton(play, true);
        play.setFont(DesktopTheme.font(Font.BOLD, 15));
        play.setMargin(new java.awt.Insets(12, 26, 12, 26));
        play.setToolTipText("Space");
        play.addActionListener(e -> cb.playWeek().run());

        JPanel more = new JPanel(new java.awt.GridLayout(1, 0, 8, 0));
        more.setOpaque(false);
        if (user != null) {
            JButton mine = new JButton("My Program");
            mine.setToolTipText("Roster, depth chart and team tools (Ctrl+U)");
            DesktopTheme.styleHudQuickButton(mine, false);
            mine.addActionListener(e -> cb.openUserTeamDetail().run());
            more.add(mine);
        }
        JButton save = new JButton("Save");
        save.setToolTipText("Save the league (Ctrl+S)");
        DesktopTheme.styleHudQuickButton(save, false);
        save.addActionListener(e -> cb.saveLeague().run());
        more.add(save);

        JPanel p = Hud.stack(8);
        p.add(play);
        p.add(more);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(p, BorderLayout.NORTH);
        return wrap;
    }
}
