package desktop;

import simulation.GameBoard;
import simulation.League;
import simulation.SeasonPresentation;
import simulation.Team;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

public class ScoreboardPanel implements LeagueScreen {

    private int page;

    @Override
    public String title() {
        return "Scoreboard";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        page = GameBoard.currentPage(ctx.league());
        return buildContent(ctx);
    }

    @Override
    public void refresh(LeagueScreenContext ctx) {
        page = GameBoard.currentPage(ctx.league());
    }

    private JPanel buildContent(LeagueScreenContext ctx) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        DesktopTheme.styleTabRoot(panel);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        DefaultTableModel model = new DefaultTableModel(new String[]{"Away", "", "", "Home", "Game"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable table = new JTable(model) {
            /** The winner's name and score stand out; the loser's step back. */
            @Override
            public java.awt.Component prepareRenderer(javax.swing.table.TableCellRenderer r, int row, int col) {
                java.awt.Component c = super.prepareRenderer(r, row, col);
                if (!isRowSelected(row) && col < 4 && model.getValueAt(row, 1) instanceof Integer away
                        && model.getValueAt(row, 2) instanceof Integer home) {
                    boolean winner = (col < 2) == (away > home);
                    c.setForeground(winner ? DesktopTheme.textPrimary() : DesktopTheme.textSecondary());
                    if (winner) c.setFont(c.getFont().deriveFont(Font.BOLD));
                }
                if (c instanceof JLabel l && col < 3) {
                    // Both scores sit together in the middle, with the names on the outside.
                    l.setHorizontalAlignment(col == 2 ? JLabel.LEFT : JLabel.RIGHT);
                }
                return c;
            }
        };
        table.setRowHeight(32);
        table.setFont(DesktopTheme.font(Font.PLAIN, 13));
        table.getColumnModel().getColumn(0).setPreferredWidth(360);
        DesktopTheme.compactColumn(table, 1, 56);
        DesktopTheme.compactColumn(table, 2, 56);
        table.getColumnModel().getColumn(3).setPreferredWidth(360);
        DesktopTheme.compactColumn(table, 4, 190);
        StripedRowRenderer.installWithHover(table);

        // The game behind each row, in model order.
        final List<GameBoard.Line> games = new ArrayList<>();
        final Team userTeam = ctx.league().userTeam;
        StripedRowRenderer.setRowEmphasis(table, modelRow ->
                modelRow >= 0 && modelRow < games.size() && games.get(modelRow).involves(userTeam));

        JPanel topPanel = new JPanel(new BorderLayout(0, 6));
        topPanel.setOpaque(false);
        topPanel.add(DesktopTheme.buildScreenHeader("Scoreboard", "Results and next week's games. Double-click a final for its box score."), BorderLayout.NORTH);

        JPanel navPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        JButton prevBtn = new JButton("\u2039 Prev Week");
        JButton nextBtn = new JButton("Next Week \u203A");
        JButton currentBtn = new JButton("Current Week");
        styleWeekNavButtons(prevBtn, nextBtn, currentBtn);
        JLabel weekLabel = new JLabel();
        weekLabel.setFont(DesktopTheme.font(Font.BOLD, 15));
        weekLabel.setForeground(DesktopTheme.textPrimary());

        Runnable updateScoreboard = () -> {
            League league = ctx.league();
            weekLabel.setText(SeasonPresentation.getWeekPageName(page, league.regSeasonWeeks, league.playoffFormat));
            model.setRowCount(0);
            games.clear();
            for (GameBoard.Section section : GameBoard.week(ctx.league(), page)) {
                for (GameBoard.Line line : section.games()) {
                    games.add(line);
                    model.addRow(new Object[]{name(line.away()), score(line.away()), score(line.home()), name(line.home()),
                            line.label().isEmpty() ? section.title() : line.label()});
                }
            }
            if (model.getRowCount() == 0) {
                model.addRow(new Object[]{"No games are set for this week yet.", "", "", "", ""});
            }
            prevBtn.setEnabled(page > GameBoard.FIRST_PAGE);
            nextBtn.setEnabled(page < GameBoard.lastPage(league));
            currentBtn.setEnabled(page != GameBoard.currentPage(league));
        };

        prevBtn.addActionListener(e -> { if(page > GameBoard.FIRST_PAGE) { page--; updateScoreboard.run(); } });
        nextBtn.addActionListener(e -> { if(page < GameBoard.lastPage(ctx.league())) { page++; updateScoreboard.run(); } });
        currentBtn.addActionListener(e -> { page = GameBoard.currentPage(ctx.league()); updateScoreboard.run(); });

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = table.rowAtPoint(e.getPoint());
                    int at = row < 0 ? -1 : table.convertRowIndexToModel(row);
                    if (at >= 0 && at < games.size() && games.get(at).game() != null) {
                        GameBoxScoreView.show(ctx.parent(), games.get(at).game(), ctx.league().userTeam);
                    }
                }
            }
        });

        navPanel.add(prevBtn);
        navPanel.add(weekLabel);
        navPanel.add(nextBtn);
        navPanel.add(currentBtn);

        panel.setFocusable(true);
        panel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_LEFT) {
                    if(page > GameBoard.FIRST_PAGE) { page--; updateScoreboard.run(); }
                } else if (e.getKeyCode() == KeyEvent.VK_RIGHT) {
                    if(page < GameBoard.lastPage(ctx.league())) { page++; updateScoreboard.run(); }
                } else if (e.getKeyCode() == KeyEvent.VK_HOME) {
                    page = GameBoard.currentPage(ctx.league());
                    updateScoreboard.run();
                }
            }
        });
        panel.setFocusTraversalKeysEnabled(false);

        DesktopTheme.styleToolbar(navPanel);
        updateScoreboard.run();

        topPanel.add(navPanel, BorderLayout.SOUTH);
        panel.add(topPanel, BorderLayout.NORTH);
        JScrollPane scoreScroll = new JScrollPane(table);
        DesktopTheme.styleDataTableInScroll(scoreScroll, table, "Scoreboard");
        panel.add(scoreScroll, BorderLayout.CENTER);
        return panel;
    }

    /**
     * Shared look for the Prev/Next/Current week buttons on Scoreboard and News: the
     * compact HUD treatment used by the other screen toolbars, with arrow-key hints.
     */
    static void styleWeekNavButtons(JButton prev, JButton next, JButton current) {
        DesktopTheme.styleHudQuickButton(prev, false);
        DesktopTheme.styleHudQuickButton(next, false);
        DesktopTheme.styleHudQuickButton(current, false);
        prev.setToolTipText("Previous week (Left arrow)");
        next.setToolTipText("Next week (Right arrow)");
        current.setToolTipText("Jump to the current week (Home)");
    }

    /** The name, with the record until there is a score. */
    private static String name(GameBoard.Side side) {
        return side.score() != null || side.record().isEmpty() ? side.label() : side.label() + " (" + side.record() + ")";
    }

    private static Object score(GameBoard.Side side) {
        return side.score() == null ? "" : side.score();
    }
}
