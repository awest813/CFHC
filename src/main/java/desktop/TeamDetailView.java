package desktop;

import positions.Player;
import simulation.DataRecord;
import simulation.Game;
import simulation.LeagueRecord;
import simulation.PlayerRecord;
import simulation.Team;
import simulation.TeamColors;
import simulation.TeamHistoryRecord;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Detailed dialog for a single team. Combines roster, schedule, coaching-staff,
 * season history, team records, and depth chart in a tabbed layout.
 *
 * <p>Double-click a roster row to view player details. Double-click a schedule
 * row to view the game box score.
 */
public class TeamDetailView extends JDialog {

    private static final String[] ROSTER_COLUMNS   = {"Pos", "Name", "Yr", "OVR", "Pot", "IQ"};
    private static final String[] SCHEDULE_COLUMNS = {"Wk", "Opponent", "Site", "Result"};
    private static final String[] HISTORY_COLUMNS  = {"Season", "Record", "Final Rank", "Pts For \u2013 Pts Against"};
    private static final String[] RECORDS_COLUMNS  = {"Record", "Value", "Holder", "Year"};
    private static final String[] DEPTH_COLUMNS    = {"Depth", "Pos", "Name", "Yr", "OVR"};

    private final JFrame ownerFrame;
    private final Team liveTeam;
    private final Runnable onChanged;

    public TeamDetailView(JFrame owner, LeagueRecord.TeamRecord team, Team liveTeam) {
        this(owner, team, liveTeam, null);
    }

    public TeamDetailView(JFrame owner, LeagueRecord.TeamRecord team, Team liveTeam, Runnable onChanged) {
        super(owner, dialogTitle(team, liveTeam), true);
        this.ownerFrame = owner;
        this.liveTeam = liveTeam;
        this.onChanged = onChanged != null ? onChanged : () -> {};
        setSize(1080, 740);
        setLayout(new BorderLayout());
        DesktopTheme.applyWindowIcon(this);
        // Esc closes, like the other career dialogs.
        DesktopTheme.installDialogKeys(this, null);

        add(buildIdentityHeader(team, liveTeam), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        tabs.addTab("ROSTER",  buildRosterTab(team));
        if (liveTeam != null) {
            tabs.addTab("SCHEDULE", buildScheduleTab(liveTeam));
            tabs.addTab("DEPTH CHART", buildDepthChartTab(liveTeam));
        }
        tabs.addTab("COACHES", buildCoachesTab(team));
        if (liveTeam != null) {
            tabs.addTab("TEAM STATS", buildTeamStatsTab(liveTeam));
            tabs.addTab("BUDGET & FACILITIES", buildBudgetFacilitiesTab(liveTeam));
        }
        if (liveTeam != null && !liveTeam.getTeamHistory().isEmpty()) {
            tabs.addTab("HISTORY", buildHistoryTab(liveTeam));
        }
        if (!team.records().isEmpty()) {
            tabs.addTab("RECORDS", buildRecordsTab(team.records()));
        }

        JPanel footer = buildFooter(team, liveTeam);
        add(tabs, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
        themeTeamDetailShell(tabs, footer);
    }

    private void themeTeamDetailShell(JTabbedPane tabs, JPanel footer) {
        Color shell = DesktopTheme.windowBackground();
        JPanel root = (JPanel) getContentPane();
        root.setOpaque(true);
        root.setBackground(shell);
        tabs.setOpaque(true);
        tabs.setBackground(shell);
        tabs.setForeground(DesktopTheme.textPrimary());
        for (int i = 0; i < tabs.getTabCount(); i++) {
            themeTeamDetailSubtree(tabs.getComponentAt(i), shell);
        }
        footer.setOpaque(true);
        footer.setBackground(shell);
        for (Component c : footer.getComponents()) {
            if (c instanceof JLabel jl) {
                jl.setForeground(DesktopTheme.textPrimary());
            }
        }
    }

    private void themeTeamDetailSubtree(Component c, Color shell) {
        if (c instanceof JScrollPane sp) {
            sp.setOpaque(true);
            sp.setBackground(shell);
            Component v = sp.getViewport().getView();
            if (v instanceof JTable t) {
                DesktopTheme.styleDataTable(t, "Team detail table");
                sp.getViewport().setBackground(DesktopTheme.tableBase());
            } else if (v instanceof JPanel) {
                sp.getViewport().setBackground(shell);
                themeTeamDetailSubtree(v, shell);
            } else {
                sp.getViewport().setBackground(shell);
            }
            return;
        }
        if (c instanceof JPanel jp) {
            jp.setOpaque(true);
            jp.setBackground(shell);
            for (Component ch : jp.getComponents()) {
                if (ch instanceof JLabel jl) {
                    jl.setForeground(DesktopTheme.textPrimary());
                } else {
                    themeTeamDetailSubtree(ch, shell);
                }
            }
        }
    }

    /** Dark identity strip: monogram, school, mascot, and the record line. */
    private JPanel buildIdentityHeader(LeagueRecord.TeamRecord team, Team live) {
        JPanel header = new JPanel(new BorderLayout(14, 0)) {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(DesktopTheme.headerBackground());
                g2.fillRect(0, 0, getWidth(), getHeight());
                Color stripe = live != null ? TeamColors.primary(live.getAbbr()) : DesktopTheme.emerald();
                if (stripe != null) {
                    g2.setColor(stripe);
                    g2.fillRect(0, 0, 4, getHeight());
                }
                g2.setColor(DesktopTheme.borderSubtle());
                g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
                g2.dispose();
            }
        };
        header.setOpaque(false);
        header.setPreferredSize(new Dimension(0, 78));
        header.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));

        String mono = team.abbr() != null && team.abbr().length() >= 2
                ? team.abbr().substring(0, Math.min(3, team.abbr().length())).toUpperCase(Locale.ROOT)
                : "CF";
        JPanel crest = new JPanel() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int s = Math.min(getWidth(), getHeight()) - 2;
                g2.setColor(new Color(15, 41, 30));
                g2.fillOval(1, 1, s, s);
                g2.setColor(DesktopTheme.headerAccentGold());
                g2.drawOval(1, 1, s, s);
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
                g2.setColor(Color.WHITE);
                java.awt.FontMetrics fm = g2.getFontMetrics();
                g2.drawString(mono, 1 + (s - fm.stringWidth(mono)) / 2,
                        1 + (s + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        };
        crest.setOpaque(false);
        crest.setPreferredSize(new Dimension(48, 48));

        String nickname = live != null && live.nickname != null ? live.nickname : "";
        JPanel nameRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        nameRow.setOpaque(false);
        JLabel school = new JLabel(team.name().toUpperCase(Locale.ROOT));
        school.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        school.setForeground(DesktopTheme.headerText());
        nameRow.add(school);
        if (!nickname.isBlank()) {
            JLabel mascot = new JLabel(nickname);
            mascot.setFont(new Font(Font.SERIF, Font.BOLD | Font.ITALIC, 20));
            mascot.setForeground(DesktopTheme.headerAccentGold());
            nameRow.add(mascot);
        }

        String meta;
        if (live != null) {
            String conf = live.conference == null || live.conference.isBlank() ? "" : "   ·   " + live.conference;
            int poll = live.getRankTeamPollScore();
            String pollText = poll > 0 && poll <= 25 ? "   ·   Poll #" + poll : "";
            meta = live.getWins() + "-" + live.getLosses()
                    + "   ·   Conf " + live.getConfWins() + "-" + live.getConfLosses()
                    + conf
                    + "   ·   Prestige " + team.prestige()
                    + pollText
                    + "   ·   " + team.roster().size() + " players";
        } else {
            meta = "Prestige " + team.prestige() + "   ·   " + team.roster().size() + " players";
        }
        JLabel metaLabel = new JLabel(meta.toUpperCase(Locale.ROOT));
        metaLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        metaLabel.setForeground(DesktopTheme.headerSubtleText());

        JPanel text = new JPanel(new BorderLayout(0, 4));
        text.setOpaque(false);
        text.add(nameRow, BorderLayout.NORTH);
        text.add(metaLabel, BorderLayout.SOUTH);

        header.add(crest, BorderLayout.WEST);
        header.add(text, BorderLayout.CENTER);
        return header;
    }

    private static String dialogTitle(LeagueRecord.TeamRecord team, Team live) {
        if (live != null) {
            return team.name() + "  \u2014  " + live.getWins() + "-" + live.getLosses()
                    + "  (Poll #" + live.getRankTeamPollScore() + ")";
        }
        return team.name() + " Roster";
    }

    // -------------------------------------------------------------------------
    // Roster tab (double-click for player detail)
    // -------------------------------------------------------------------------

    private JScrollPane buildRosterTab(LeagueRecord.TeamRecord team) {
        DefaultTableModel model = new DefaultTableModel(ROSTER_COLUMNS, 0) {
            @Override
            public Class<?> getColumnClass(int column) {
                return switch (column) {
                    case 3, 4, 5 -> Integer.class;
                    default -> String.class;
                };
            }

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        // Potential follows the league setting (a saved roster without a live team shows it).
        boolean showPot = liveTeam == null || liveTeam.league == null || liveTeam.league.showPotential;
        team.roster().stream()
                .sorted(Comparator.comparingInt(PlayerRecord::ratOvr).reversed())
                .forEach(p -> model.addRow(new Object[]{
                        p.position(),
                        p.name(),
                        DesktopTheme.yearAbbreviation(p.year()),
                        p.ratOvr(),
                        showPot ? p.ratPot() : null,
                        p.ratIntelligence()
                }));

        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(24);
        StripedRowRenderer.install(table);
        DesktopTheme.compactColumn(table, 0, 56);
        DesktopTheme.compactColumn(table, 2, 56);
        DesktopTheme.compactColumn(table, 3, 72);
        DesktopTheme.compactColumn(table, 4, 72);
        DesktopTheme.compactColumn(table, 5, 72);
        if (!showPot) {
            // Potential hidden by league setting: no blank column.
            table.removeColumn(table.getColumnModel().getColumn(4));
        }

        // Double-click to show player detail (from live team)
        if (liveTeam != null) {
            table.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        int row = table.rowAtPoint(e.getPoint());
                        if (row >= 0) {
                            String name = (String) table.getValueAt(row, 1);
                            Player p = PlayerSearch.findByName(liveTeam, name);
                            if (p != null) {
                                PlayerDetailView.show(ownerFrame, p);
                            }
                        }
                    }
                }
            });
        }

        return new JScrollPane(table);
    }

    // -------------------------------------------------------------------------
    // Schedule tab (double-click for box score)
    // -------------------------------------------------------------------------

    private JScrollPane buildScheduleTab(Team team) {
        DefaultTableModel model = new DefaultTableModel(SCHEDULE_COLUMNS, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        for (int i = 0; i < team.getGameSchedule().size(); i++) {
            Game g = team.getGameSchedule().get(i);
            String opponent;
            String site;
            if ("BYE WEEK".equals(g.gameName)) {
                opponent = "BYE";
                site = "";
            } else if (g.homeTeam == team) {
                opponent = g.awayTeam.getName();
                site = "Home";
            } else {
                opponent = g.homeTeam.getName();
                site = "Away";
            }
            String result = formatResult(g, team);
            model.addRow(new Object[]{i + 1, opponent, site, result});
        }

        JTable table = new JTable(model);
        table.setRowHeight(24);
        StripedRowRenderer.install(table);
        DesktopTheme.compactColumn(table, 0, 56);
        DesktopTheme.compactColumn(table, 2, 80);

        // Double-click a game row to show box score
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = table.rowAtPoint(e.getPoint());
                    if (row >= 0 && row < team.getGameSchedule().size()) {
                        Game g = team.getGameSchedule().get(row);
                        GameBoxScoreView.show(ownerFrame, g, team);
                    }
                }
            }
        });

        return new JScrollPane(table);
    }

    private String formatResult(Game g, Team viewer) {
        if ("BYE WEEK".equals(g.gameName) || !g.hasPlayed) {
            if ("BYE WEEK".equals(g.gameName)) return "\u2014";
            return "Scheduled";
        }
        int forScore = g.homeTeam == viewer ? g.homeScore : g.awayScore;
        int againstScore = g.homeTeam == viewer ? g.awayScore : g.homeScore;
        String outcome = forScore > againstScore ? "W" : (forScore < againstScore ? "L" : "T");
        return outcome + " " + forScore + "-" + againstScore;
    }

    // -------------------------------------------------------------------------
    // Depth Chart tab (editable for user-controlled teams)
    // -------------------------------------------------------------------------

    /** All position groups in display order. */
    private static final String[] POSITION_ORDER = {"QB", "RB", "WR", "TE", "OL", "DL", "LB", "CB", "S", "K"};

    private JPanel buildDepthChartTab(Team team) {
        JPanel wrapper = new JPanel(new BorderLayout());
        DefaultTableModel model = new DefaultTableModel(DEPTH_COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        Runnable reloadDepthChart = () -> {
            model.setRowCount(0);
            for (String pos : POSITION_ORDER) {
                addDepthRow(model, team.getAllPlayers(), pos);
            }
        };
        reloadDepthChart.run();

        JTable table = new JTable(model);
        table.setRowHeight(24);
        StripedRowRenderer.install(table);
        DesktopTheme.compactColumn(table, 0, 72);
        DesktopTheme.compactColumn(table, 1, 56);
        DesktopTheme.compactColumn(table, 3, 56);
        DesktopTheme.compactColumn(table, 4, 72);

        if (liveTeam != null) {
            table.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        int row = table.rowAtPoint(e.getPoint());
                        if (row >= 0) {
                            String name = (String) table.getValueAt(row, 2);
                            Player p = PlayerSearch.findByName(liveTeam, name);
                            if (p != null) PlayerDetailView.show(ownerFrame, p);
                        }
                    }
                }
            });
        }

        wrapper.add(new JScrollPane(table), BorderLayout.CENTER);

        // Add move-up/move-down buttons only for the user's team
        if (team.isUserControlled()) {
            JPanel buttonPanel = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 4));
            JButton upBtn = new JButton("\u25B2 Move Up");
            upBtn.setToolTipText("Promote the selected player one depth-chart slot");
            upBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            DesktopTheme.styleSecondaryButton(upBtn);
            JButton downBtn = new JButton("\u25BC Move Down");
            downBtn.setToolTipText("Demote the selected player one depth-chart slot");
            downBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            DesktopTheme.styleSecondaryButton(downBtn);

            upBtn.addActionListener(e -> {
                int row = table.getSelectedRow();
                if (row < 0) return;
                String pos = (String) table.getValueAt(row, 1);
                String name = (String) table.getValueAt(row, 2);
                moveDepthChart(team, pos, name, -1);
                reloadDepthChart.run();
                if (row > 0) table.setRowSelectionInterval(row - 1, row - 1);
            });
            downBtn.addActionListener(e -> {
                int row = table.getSelectedRow();
                if (row < 0) return;
                String pos = (String) table.getValueAt(row, 1);
                String name = (String) table.getValueAt(row, 2);
                moveDepthChart(team, pos, name, 1);
                reloadDepthChart.run();
                if (row < table.getRowCount() - 1) table.setRowSelectionInterval(row + 1, row + 1);
            });

            buttonPanel.add(upBtn);
            buttonPanel.add(downBtn);
            JLabel hint = new JLabel("  Select a player, then promote or demote one depth-chart slot.");
            hint.setForeground(DesktopTheme.textSecondary());
            buttonPanel.add(hint);
            wrapper.add(buttonPanel, BorderLayout.SOUTH);
        }

        return wrapper;
    }

    /**
     * Moves a player up or down one slot in their position's depth chart.
     *
     * @param team      the team whose depth chart to modify
     * @param pos       the position group abbreviation
     * @param name      the player's name
     * @param direction -1 for up (promote), +1 for down (demote)
     */
    private void moveDepthChart(Team team, String pos, String name, int direction) {
        java.util.List<? extends Player> posList = team.getPositionList(pos);
        if (posList == null) return;
        for (int i = 0; i < posList.size(); i++) {
            if (posList.get(i).name.equals(name)) {
                int target = i + direction;
                if (target >= 0 && target < posList.size()) {
                    team.swapDepthChartOrder(pos, i, target);
                    onChanged.run();
                }
                return;
            }
        }
    }

    private void addDepthRow(DefaultTableModel model, List<Player> allPlayers, String pos) {
        int depth = 1;
        for (Player p : allPlayers) {
            if (p.position.equals(pos)) {
                model.addRow(new Object[]{
                        depth == 1 ? "Starter" : "Backup " + depth,
                        pos, p.name, DesktopTheme.yearAbbreviation(p.year), p.ratOvr
                });
                depth++;
            }
        }
    }

    // -------------------------------------------------------------------------
    // Coaches tab
    // -------------------------------------------------------------------------

    private JPanel buildCoachesTab(LeagueRecord.TeamRecord team) {
        JPanel panel = new JPanel();
        panel.setOpaque(true);
        panel.setBackground(DesktopTheme.windowBackground());
        panel.setLayout(new java.awt.GridLayout(0, 1, 6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        // A post can be vacant in the offseason (between the carousel and the
        // coordinator hires, or after a firing): this used to throw and the team
        // window never opened.
        panel.add(coachLine("Head Coach", team.headCoach()));
        panel.add(coachLine("Offensive Coordinator", team.offenseCoach()));
        panel.add(coachLine("Defensive Coordinator", team.defenseCoach()));
        return panel;
    }

    private JLabel coachLine(String role, simulation.StaffRecord coach) {
        String text = coach == null
                ? String.format(Locale.ROOT, "%-25s %s", role + ":", "Vacant")
                : String.format(Locale.ROOT, "%-25s %s  (Overall %d)", role + ":", coach.name(), coach.ratOvr());
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.PLAIN, 14));
        label.setForeground(DesktopTheme.textPrimary());
        return label;
    }

    // -------------------------------------------------------------------------
    // Team Stats tab
    // -------------------------------------------------------------------------

    private JScrollPane buildTeamStatsTab(Team team) {
        DefaultTableModel model = new DefaultTableModel(new String[]{"Stat", "Value", "Rank"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        int games = Math.max(1, team.numGames());
        model.addRow(new Object[]{"Record", team.getWins() + "-" + team.getLosses(), ""});
        model.addRow(new Object[]{"Conf Record", team.getConfWins() + "-" + team.getConfLosses(), ""});
        model.addRow(new Object[]{"Poll Rank", "#" + team.getRankTeamPollScore(), ""});
        model.addRow(new Object[]{"Prestige", team.getTeamPrestige(), "#" + team.getRankTeamPrestige()});
        model.addRow(new Object[]{"", "", ""});
        model.addRow(new Object[]{"Points/Game", String.format(Locale.ROOT, "%.1f", (float) team.getTeamPoints() / games), "#" + team.getRankTeamPoints()});
        model.addRow(new Object[]{"Opp Points/Game", String.format(Locale.ROOT, "%.1f", (float) team.getTeamOppPoints() / games), "#" + team.getRankTeamOppPoints()});
        model.addRow(new Object[]{"Total Yards/Game", String.format(Locale.ROOT, "%.1f", (float) team.getTeamYards() / games), "#" + team.getRankTeamYards()});
        model.addRow(new Object[]{"Opp Yards/Game", String.format(Locale.ROOT, "%.1f", (float) team.getTeamOppYards() / games), "#" + team.getRankTeamOppYards()});
        model.addRow(new Object[]{"Pass Yards/Game", String.format(Locale.ROOT, "%.1f", (float) team.getTeamPassYards() / games), "#" + team.getRankTeamPassYards()});
        model.addRow(new Object[]{"Rush Yards/Game", String.format(Locale.ROOT, "%.1f", (float) team.getTeamRushYards() / games), "#" + team.getRankTeamRushYards()});
        model.addRow(new Object[]{"", "", ""});
        model.addRow(new Object[]{"Offensive Talent", String.format(Locale.ROOT, "%.1f", team.getOffTalent()), "#" + team.getRankTeamOffTalent()});
        model.addRow(new Object[]{"Defensive Talent", String.format(Locale.ROOT, "%.1f", team.getDefTalent()), "#" + team.getRankTeamDefTalent()});
        model.addRow(new Object[]{"Chemistry", String.format(Locale.ROOT, "%.1f", team.getTeamChemistry()), "#" + team.getRankTeamChemistry()});
        model.addRow(new Object[]{"Discipline", team.getTeamDisciplineScore() + "%", "#" + team.getRankTeamDisciplineScore()});
        model.addRow(new Object[]{"", "", ""});
        model.addRow(new Object[]{"SOS", String.format(Locale.ROOT, "%.3f", team.getSOS()), "#" + team.getRankTeamSOS()});
        model.addRow(new Object[]{"RPI", String.format(Locale.ROOT, "%.3f", team.getRPI()), "#" + team.getRankTeamRPI()});

        JTable table = new JTable(model);
        table.setRowHeight(26);
        StripedRowRenderer.install(table);
        table.setFont(new Font("SansSerif", Font.PLAIN, 13));
        table.getColumnModel().getColumn(0).setPreferredWidth(200);
        table.getColumnModel().getColumn(1).setPreferredWidth(100);
        table.getColumnModel().getColumn(2).setPreferredWidth(80);
        return new JScrollPane(table);
    }

    // -------------------------------------------------------------------------
    // Budget & Facilities tab
    // -------------------------------------------------------------------------

    private JPanel buildBudgetFacilitiesTab(Team team) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(true);
        panel.setBackground(DesktopTheme.windowBackground());
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        DefaultTableModel model = new DefaultTableModel(new String[]{"Category", "Value"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        model.addRow(new Object[]{"Team Budget", "$" + String.format(Locale.ROOT, "%,d", team.getTeamBudget())});
        model.addRow(new Object[]{"Recruiting Budget",
                DesktopRecruitingBudget.format(DesktopRecruitingBudget.forTeam(team, ownerFrame))});
        model.addRow(new Object[]{"Discipline Budget", "$" + String.format(Locale.ROOT, "%,d", team.getTeamDisciplineBudget())});
        model.addRow(new Object[]{"", ""});
        model.addRow(new Object[]{"Facilities Level", team.getTeamFacilities()});
        simulation.NilCollectiveStatus nil = simulation.NilCollectiveStatus.of(team);
        model.addRow(new Object[]{"NIL collective", nil.tierLabel()});
        model.addRow(new Object[]{"NIL effects", nil.effectsLine()});
        model.addRow(new Object[]{"NIL next tier", nil.isMaxed() ? "Maxed"
                : String.format(java.util.Locale.ROOT, "Tier %d at $%,d (%d%% funded)",
                        nil.nextTier, nil.nextTierCost, nil.progressPercent())});
        model.addRow(new Object[]{"Discipline Score", team.getTeamDisciplineScore() + "%"});
        model.addRow(new Object[]{"", ""});
        model.addRow(new Object[]{"Prestige", team.getTeamPrestige()});
        model.addRow(new Object[]{"Prestige Rank", "#" + team.getRankTeamPrestige()});

        model.addRow(new Object[]{"Stadium", simulation.AthleticDepartment.stadiumLabel(team)});
        model.addRow(new Object[]{"Ticket Demand",
                String.format(Locale.ROOT, "%,d fans", simulation.AthleticDepartment.ticketDemand(team))});
        model.addRow(new Object[]{"Budget Plan", team.getBudgetPlan().displayName()});

        int nextUpgradeCost = simulation.AthleticDepartment.nextCost(team,
                simulation.AthleticDepartment.Project.FACILITIES);
        model.addRow(new Object[]{"", ""});
        model.addRow(new Object[]{"Next Facility Upgrade Cost", "$" + String.format(Locale.ROOT, "%,d", nextUpgradeCost)});
        boolean canAfford = team.getTeamBudget() > nextUpgradeCost;
        model.addRow(new Object[]{"Can Afford Upgrade?", canAfford ? "Yes" : "No"});

        JTable table = new JTable(model);
        table.setRowHeight(26);
        StripedRowRenderer.install(table);
        table.setFont(new Font("SansSerif", Font.PLAIN, 14));
        table.getColumnModel().getColumn(0).setPreferredWidth(240);
        table.getColumnModel().getColumn(1).setPreferredWidth(200);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);

        JLabel hint = new JLabel(
                "The budget is spent each offseason on the program's budget plan. Set yours under Coach Program.");
        hint.setFont(new Font("SansSerif", Font.ITALIC, 11));
        hint.setForeground(DesktopTheme.textSecondary());
        hint.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        panel.add(hint, BorderLayout.SOUTH);

        return panel;
    }

    // -------------------------------------------------------------------------
    // History tab
    // -------------------------------------------------------------------------

    private JScrollPane buildHistoryTab(Team team) {
        DefaultTableModel model = new DefaultTableModel(HISTORY_COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        List<TeamHistoryRecord> history = team.getTeamHistory();
        for (int i = history.size() - 1; i >= 0; i--) {
            TeamHistoryRecord hr = history.get(i);
            String rankStr = hr.rank() > 0 ? "#" + hr.rank() : "\u2014";
            String pts = hr.pointsFor() + " \u2013 " + hr.pointsAgainst();
            model.addRow(new Object[]{hr.year(), hr.wins() + "-" + hr.losses(), rankStr, pts});
        }

        JTable table = new JTable(model);
        table.setRowHeight(24);
        StripedRowRenderer.install(table);
        return new JScrollPane(table);
    }

    // -------------------------------------------------------------------------
    // Team Records tab
    // -------------------------------------------------------------------------

    private JScrollPane buildRecordsTab(List<DataRecord> records) {
        DefaultTableModel model = new DefaultTableModel(RECORDS_COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        for (DataRecord dr : records) {
            if (dr == null) continue;
            String holder = LeagueScreenContext.formatHolder(dr.holder());
            String value = dr.value() == (int) dr.value()
                    ? String.valueOf((int) dr.value())
                    : String.format(Locale.ROOT, "%.2f", dr.value());
            model.addRow(new Object[]{dr.key(), value, holder, dr.year()});
        }

        JTable table = new JTable(model);
        table.setRowHeight(24);
        StripedRowRenderer.install(table);
        return new JScrollPane(table);
    }

    // -------------------------------------------------------------------------
    // Footer
    // -------------------------------------------------------------------------

    private JPanel buildFooter(LeagueRecord.TeamRecord team, Team live) {
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        JLabel recordLbl = new JLabel("Double-click a player or a game for the full page.");
        recordLbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
        footer.add(recordLbl, BorderLayout.WEST);

        if (live != null && live.isUserControlled()) {
            JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            actionPanel.setOpaque(false);

            JButton schemesBtn = new JButton("Schemes");
            schemesBtn.setToolTipText("Adjust offensive and defensive playbooks");
            schemesBtn.addActionListener(e -> PlaybookDialog.show(ownerFrame, live, onChanged));
            DesktopTheme.styleHudQuickButton(schemesBtn, false);
            actionPanel.add(schemesBtn);

            JButton coachBtn = new JButton("Coach / NIL");
            coachBtn.setToolTipText("Upgrade coach skill tree and manage NIL tier");
            coachBtn.addActionListener(e -> CoachProgramDialog.show(ownerFrame, live, onChanged));
            DesktopTheme.styleHudQuickButton(coachBtn, false);
            actionPanel.add(coachBtn);

            if (live.league != null) {
                JButton redshirtBtn = new JButton("Redshirts");
                redshirtBtn.setToolTipText("Designate players to preserve eligibility");
                redshirtBtn.addActionListener(e -> RedshirtDialog.show(ownerFrame, live.league));
                DesktopTheme.styleHudQuickButton(redshirtBtn, false);
                actionPanel.add(redshirtBtn);

                JButton portalBtn = new JButton("Transfer Portal");
                portalBtn.setToolTipText("View players in the NCAA transfer registry");
                portalBtn.addActionListener(e -> TransferPortalDialog.show(ownerFrame, live.league));
                DesktopTheme.styleHudQuickButton(portalBtn, false);
                actionPanel.add(portalBtn);
            }

            footer.add(actionPanel, BorderLayout.EAST);
        }

        return footer;
    }

    // -------------------------------------------------------------------------
    // Utilities
    // -------------------------------------------------------------------------

    public static void show(JFrame owner, LeagueRecord.TeamRecord team, Team live) {
        show(owner, team, live, null);
    }

    public static void show(JFrame owner, LeagueRecord.TeamRecord team, Team live, Runnable onChanged) {
        TeamDetailView view = new TeamDetailView(owner, team, live, onChanged);
        view.setLocationRelativeTo(owner);
        view.setVisible(true);
    }
}
