package desktop;

import simulation.Game;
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
import java.util.List;

public class ScoreboardPanel implements LeagueScreen {

    private int currentWeek;

    @Override
    public String title() {
        return "Scoreboard";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        currentWeek = Math.max(0, ctx.league().currentWeek);
        return buildContent(ctx);
    }

    @Override
    public void refresh(LeagueScreenContext ctx) {
        currentWeek = Math.max(0, ctx.league().currentWeek);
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

        // Emphasise the user's game with the shared highlight treatment (bold,
        // user-team tint, accent bar) instead of a one-off renderer.
        final String userTeamName = ctx.league().userTeam != null ? ctx.league().userTeam.getName() : null;
        StripedRowRenderer.setRowEmphasis(table, modelRow ->
                isUserGame(model, modelRow, userTeamName));

        JPanel topPanel = new JPanel(new BorderLayout(0, 6));
        topPanel.setOpaque(false);
        topPanel.add(DesktopTheme.buildScreenHeader("Scoreboard", "Browse completed weeks and open box scores."), BorderLayout.NORTH);

        JPanel navPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        JButton prevBtn = new JButton("\u2039 Prev Week");
        JButton nextBtn = new JButton("Next Week \u203A");
        JButton currentBtn = new JButton("Current Week");
        styleWeekNavButtons(prevBtn, nextBtn, currentBtn);
        JLabel weekLabel = new JLabel();
        weekLabel.setFont(DesktopTheme.font(Font.BOLD, 15));
        weekLabel.setForeground(DesktopTheme.textPrimary());

        JLabel weekTypeLabel = new JLabel();
        weekTypeLabel.setFont(DesktopTheme.font(Font.PLAIN, 12));
        weekTypeLabel.setForeground(DesktopTheme.textSecondary());

        Runnable updateScoreboard = () -> {
            String title = currentWeek <= 0
                    ? SeasonPresentation.getSeasonCycleLabel(ctx.league())
                    : "Week " + currentWeek;
            String type = getWeekType(currentWeek, ctx.league());
            weekLabel.setText(title);
            // "Preseason  Preseason": only show the week type when it adds something.
            weekTypeLabel.setText(type.equalsIgnoreCase(title) ? "" : type);
            model.setRowCount(0);
            List<List<String>> scores = ctx.league().getWeeklyScores();
            if (scores != null && currentWeek >= 0 && currentWeek < scores.size()) {
                for (String s : scores.get(currentWeek)) {
                    if (s == null) continue;
                    parseAndAddScoreRow(s, model);
                }
                // The user's own game is the first thing they look for.
                for (int r = 1; r < model.getRowCount(); r++) {
                    if (isUserGame(model, r, userTeamName)) model.moveRow(r, r, 0);
                }
            }
            if (model.getRowCount() == 0) {
                model.addRow(new Object[]{currentWeek <= 0
                        ? "No games in the preseason. Week 1 opens the schedule."
                        : "No games played yet this week.", "", "", "", ""});
            }
            prevBtn.setEnabled(currentWeek > 0);
            nextBtn.setEnabled(currentWeek < ctx.league().currentWeek);
            currentBtn.setEnabled(currentWeek != ctx.league().currentWeek);
        };

        prevBtn.addActionListener(e -> { if(currentWeek > 0) { currentWeek--; updateScoreboard.run(); } });
        nextBtn.addActionListener(e -> { if(currentWeek < ctx.league().currentWeek) { currentWeek++; updateScoreboard.run(); } });
        currentBtn.addActionListener(e -> { currentWeek = Math.max(0, ctx.league().currentWeek); updateScoreboard.run(); });

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = table.rowAtPoint(e.getPoint());
                    if (row >= 0) {
                        showBoxScore(stripRank(String.valueOf(table.getValueAt(row, 0))),
                                stripRank(String.valueOf(table.getValueAt(row, 3))), currentWeek, ctx);
                    }
                }
            }
        });

        navPanel.add(prevBtn);
        navPanel.add(weekLabel);
        navPanel.add(weekTypeLabel);
        navPanel.add(nextBtn);
        navPanel.add(currentBtn);

        panel.setFocusable(true);
        panel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_LEFT) {
                    if(currentWeek > 0) { currentWeek--; updateScoreboard.run(); }
                } else if (e.getKeyCode() == KeyEvent.VK_RIGHT) {
                    if(currentWeek < ctx.league().currentWeek) { currentWeek++; updateScoreboard.run(); }
                } else if (e.getKeyCode() == KeyEvent.VK_HOME) {
                    currentWeek = Math.max(0, ctx.league().currentWeek);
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
        JLabel scoreHint = new JLabel("Double-click any game to view the box score.");
        scoreHint.setForeground(DesktopTheme.textSecondary());
        panel.add(scoreHint, BorderLayout.SOUTH);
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

    private static boolean isUserGame(DefaultTableModel model, int row, String userTeam) {
        return userTeam != null && (userTeam.equals(stripRank(String.valueOf(model.getValueAt(row, 0))))
                || userTeam.equals(stripRank(String.valueOf(model.getValueAt(row, 3)))));
    }

    private static String stripRank(String side) {
        return side.replaceAll("^#\\d+\\s*", "").trim();
    }

    private static String getWeekType(int week, League league) {
        return SeasonPresentation.getScoreboardWeekType(week, league.regSeasonWeeks);
    }

    private static void parseAndAddScoreRow(String s, DefaultTableModel model) {
        if (s == null || s.trim().isEmpty()) return;

        String header = "Game";
        String body = s;
        int gt = s.indexOf('>');
        if (gt >= 0) {
            header = s.substring(0, gt).trim();
            body = s.substring(gt + 1).trim();
        }

        if (body.isEmpty() || body.startsWith("No games")) {
            // Engine placeholder ("Scores:>No games this week."): the table's own empty
            // state covers it, instead of a "Scores:" fragment in the Type column.
            return;
        }

        String[] lines = body.split("\n");
        if (lines.length >= 2) {
            Object[] away = nameAndScore(lines[0].trim());
            Object[] home = nameAndScore(lines[1].trim());
            model.addRow(new Object[]{away[0], away[1], home[1], home[0], header});
        } else {
            model.addRow(new Object[]{body, "", "", "", header});
        }
    }

    /** "#4 Clemson 31" as the name and the score, or an empty score if it hasn't been played. */
    private static Object[] nameAndScore(String line) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*\\S)\\s+(\\d+)$").matcher(line);
        return m.matches() ? new Object[]{m.group(1), Integer.valueOf(m.group(2))} : new Object[]{line, ""};
    }

    private static void showBoxScore(String teamA, String teamH, int week, LeagueScreenContext ctx) {
        Team away = ctx.teamMap() != null ? ctx.teamMap().get(teamA) : null;
        Team home = ctx.teamMap() != null ? ctx.teamMap().get(teamH) : null;

        if (away != null && home != null && away.getGameSchedule() != null) {
            Game fallback = null;
            for (Game g : away.getGameSchedule()) {
                if ((g.homeTeam == home && g.awayTeam == away) || (g.homeTeam == away && g.awayTeam == home)) {
                    if (g.hasPlayed) {
                        int gWeek = g.week > 0 ? g.week : away.getGameSchedule().indexOf(g) + 1;
                        if (gWeek == week) {
                            GameBoxScoreView.show(ctx.parent(), g, ctx.league().userTeam);
                            return;
                        }
                        fallback = g;
                    }
                }
            }
            if (fallback != null) {
                GameBoxScoreView.show(ctx.parent(), fallback, ctx.league().userTeam);
            }
        }
    }
}
