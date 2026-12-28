package desktop;

import recruiting.RecruitingController;
import recruiting.RecruitingPlayerRecord;
import recruiting.RecruitingPresentation;
import recruiting.RecruitingSessionData;
import simulation.GameFlowManager;
import simulation.League;
import simulation.PlatformLog;
import simulation.RosterRules;
import simulation.SimulationFacade;
import simulation.Team;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Embeddable recruiting UI (board, scout, recruit, finish) shared by the docked
 * {@link LeagueHomeView} tab and the legacy {@link RecruitingView} dialog.
 */
public class RecruitingPanel extends JPanel {

    private static final String TAG = "RecruitingPanel";
    private static final String[] BOARD_COLUMNS = {"Pos", "Name", "Stars", "Cost", "Overall", "Status"};
    private static final Font MONO = DesktopTheme.mono(Font.PLAIN, 12);

    private final RecruitingController controller;
    private final RecruitingSessionData sessionData;
    private final Consumer<String> onFinish;
    private final ArrayList<String> positionLabels;
    private final String finishButtonText;
    private final String finishDialogTitle;
    private final String finishDialogMessage;

    private JComboBox<String> filterBox;
    private DefaultTableModel boardModel;
    private JTable boardTable;
    private static final String SCOUT_LABEL = "Scout (10% cost)";
    /** Disabled for a recruit already scouted (mirrors the Android board). */
    private JButton scoutButton;
    private JTextArea detailArea;
    private JLabel budgetLabel;
    private JLabel recruitedLabel;
    /** National-pool board: committed count, and who just signed elsewhere. */
    private JLabel competitionLabel;
    private DefaultTableModel rosterModel;

    private List<RecruitingPlayerRecord> currentList;
    private boolean updatingFilterItems;

    /**
     * @param league   active league (CPU teams should already be auto-recruited)
     * @param onFinish called on EDT after the user confirms finish; argument is
     *                 serialized recruit data (may be empty if they signed nobody)
     */
    public RecruitingPanel(League league, Consumer<String> onFinish) {
        this(league, null, "Finish Recruiting", "Finish Recruiting?", null, onFinish);
    }

    public RecruitingPanel(League league, RecruitingSessionData existingSession, String finishButtonText,
                           String finishDialogTitle, String finishDialogMessage, Consumer<String> onFinish) {
        super(new BorderLayout());
        this.onFinish = onFinish;
        this.finishButtonText = finishButtonText;
        this.finishDialogTitle = finishDialogTitle;
        this.finishDialogMessage = finishDialogMessage;
        this.sessionData = existingSession != null ? existingSession : buildSessionData(league.userTeam);
        GameFlowManager noOpFlow = new GameFlowManager() {
            @Override public void startNewGame(simulation.LeagueLaunchCoordinator.LaunchRequest.PrestigeMode p, String u) {}
            @Override public void loadGame(String s) {}
            @Override public void importSave(String u) {}
            @Override public void finishRecruiting(String r) {}
            @Override public void startRecruiting(String u) {}
            @Override public void showNotification(String t, String m) {}
            @Override public void returnToMainHub() {}
        };
        this.controller = new RecruitingController(sessionData, noOpFlow);
        RecruitingSessionData.PositionNeeds needs = sessionData.calculateNeeds();
        this.positionLabels = RecruitingPresentation.buildPositionLabels(sessionData, needs);

        setOpaque(true);
        setBackground(DesktopTheme.windowBackground());

        JPanel north = new JPanel(new BorderLayout(0, 2));
        north.setOpaque(false);
        north.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        north.add(DesktopTheme.buildScreenHeader("Recruiting",
                "Filter the board, scout a prospect, then offer a scholarship."), BorderLayout.NORTH);
        north.add(buildToolBar(), BorderLayout.CENTER);
        add(north, BorderLayout.NORTH);
        add(buildCenterContent(), BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);

        loadBoard(0);
    }

    private static RecruitingSessionData buildSessionData(Team userTeam) {
        return SimulationFacade.prepareRecruitingSession(userTeam);
    }

    private JPanel buildToolBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bar.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));

        JLabel filterLbl = new JLabel("Position:");
        bar.add(filterLbl);
        filterBox = new JComboBox<>(positionLabels.toArray(new String[0]));
        filterBox.setFont(DesktopTheme.font(Font.PLAIN, 13));
        filterBox.getAccessibleContext().setAccessibleName("Recruiting position filter");
        filterLbl.setLabelFor(filterBox);
        filterBox.addActionListener(e -> {
            if (!updatingFilterItems) {
                loadBoard(filterBox.getSelectedIndex());
            }
        });
        bar.add(filterBox);

        JButton sortGradeBtn = new JButton("Sort by Grade");
        DesktopTheme.styleHudQuickButton(sortGradeBtn, false);
        sortGradeBtn.addActionListener(e -> {
            controller.sortByGrade();
            loadBoard(filterBox.getSelectedIndex());
        });
        bar.add(sortGradeBtn);

        JButton sortCostBtn = new JButton("Sort by Cost");
        DesktopTheme.styleHudQuickButton(sortCostBtn, false);
        sortCostBtn.addActionListener(e -> {
            controller.sortByCost();
            loadBoard(filterBox.getSelectedIndex());
        });
        bar.add(sortCostBtn);

        budgetLabel = new JLabel();
        budgetLabel.setFont(DesktopTheme.font(Font.BOLD, 13));
        bar.add(budgetLabel);

        recruitedLabel = new JLabel();
        recruitedLabel.setFont(DesktopTheme.font(Font.PLAIN, 13));
        bar.add(recruitedLabel);

        competitionLabel = new JLabel();
        competitionLabel.setFont(DesktopTheme.font(Font.PLAIN, 12));
        bar.add(competitionLabel);

        DesktopTheme.styleToolbar(bar);
        return bar;
    }

    private JSplitPane buildCenterContent() {
        boardModel = new DefaultTableModel(BOARD_COLUMNS, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int col) {
                return switch (col) {
                    case 2, 3, 4 -> Integer.class;
                    default -> String.class;
                };
            }
        };
        boardTable = new JTable(boardModel);
        boardTable.setRowHeight(22);
        boardTable.setAutoCreateRowSorter(true);
        boardTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        boardTable.setFillsViewportHeight(true);
        boardTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showRecruitDetail();
            }
        });

        JScrollPane tableScroll = new JScrollPane(boardTable);
        StripedRowRenderer.install(boardTable);
        DesktopTheme.styleDataTableInScroll(tableScroll, boardTable, "Recruiting board");
        // Weighted columns: long player names need the lion's share or the
        // default equal split ellipsizes them ("Yehuda Carpe...").
        // Stars and Overall are sized for five glyphs / the header so they never
        // collapse to "★..." / "OVER..." on a narrower window.
        DesktopTheme.compactColumn(boardTable, 0, 48);                   // Pos
        boardTable.getColumnModel().getColumn(1).setPreferredWidth(165); // Name
        DesktopTheme.compactColumn(boardTable, 2, 84);                   // Stars
        DesktopTheme.compactColumn(boardTable, 3, 64);                   // Cost
        DesktopTheme.compactColumn(boardTable, 4, 80);                   // Overall
        boardTable.getColumnModel().getColumn(5).setPreferredWidth(200); // Status ("Committed: Louisville")
        // Stars as gold glyphs (style guide), keeping the Integer model value so
        // the column still sorts numerically.
        boardTable.getColumnModel().getColumn(2).setCellRenderer(new StripedRowRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                java.awt.Component c = super.getTableCellRendererComponent(
                        table, value, isSelected, hasFocus, row, column);
                if (c instanceof JLabel jl && value instanceof Integer stars) {
                    jl.setText("\u2605".repeat(Math.max(0, Math.min(5, stars))));
                    jl.setFont(table.getFont());
                    jl.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
                    jl.setToolTipText(stars + "-star recruit");
                    if (!isSelected) {
                        jl.setForeground(DesktopTheme.isDark() ? DesktopTheme.gold() : DesktopTheme.warningText());
                    }
                }
                return c;
            }
        });
        tableScroll.setPreferredSize(new Dimension(620, 0));

        JPanel rightPanel = new JPanel(new BorderLayout(0, 6));
        rightPanel.setOpaque(true);
        rightPanel.setBackground(DesktopTheme.windowBackground());

        detailArea = new JTextArea("Select a recruit to see scouting, cost, and roster fit.");
        detailArea.setEditable(false);
        detailArea.setFont(MONO);
        DesktopTheme.styleTextContent(detailArea);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        JScrollPane detailScroll = new JScrollPane(detailArea);
        detailScroll.getViewport().setBackground(DesktopTheme.textAreaEditorBackground());
        detailArea.setBorder(BorderFactory.createCompoundBorder(
                DesktopTheme.titledBorder("Player Scouting"),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));

        rosterModel = new DefaultTableModel(new String[]{"Pos", "On Team", "Best", "Needs"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable rosterTable = new JTable(rosterModel);
        rosterTable.setRowHeight(24);
        rosterTable.setRowSelectionAllowed(false);
        StripedRowRenderer.install(rosterTable);
        StripedRowRenderer.setNumericColumns(rosterTable, 1);
        DesktopTheme.compactColumn(rosterTable, 0, 56);
        JScrollPane rosterScroll = new JScrollPane(rosterTable);
        DesktopTheme.styleDataTableInScroll(rosterScroll, rosterTable, "Your roster by position");
        DesktopTheme.compactColumn(rosterTable, 1, 80);
        DesktopTheme.compactColumn(rosterTable, 3, 90);

        // Resizable split: as BorderLayout.NORTH the detail pane kept the height
        // of its one-line placeholder, cutting scouting (ratings, potential) off
        // below the recruit's name.
        detailScroll.setMinimumSize(new Dimension(0, 120));
        rosterScroll.setMinimumSize(new Dimension(0, 120));
        JSplitPane detailSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, detailScroll, rosterScroll);
        detailSplit.setDividerLocation(320);
        detailSplit.setResizeWeight(0.45);
        detailSplit.setBorder(BorderFactory.createEmptyBorder());
        detailSplit.setOpaque(false);
        rightPanel.add(detailSplit, BorderLayout.CENTER);

        JPanel actionPanel = new JPanel(new GridLayout(1, 2, 6, 0));
        actionPanel.setOpaque(true);
        actionPanel.setBackground(DesktopTheme.windowBackground());
        actionPanel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        // One accent action (Recruit) next to a regular secondary (Scout), using
        // the HUD button treatment instead of the off-palette selection blue.
        JButton scoutBtn = new JButton(SCOUT_LABEL);
        scoutButton = scoutBtn;
        DesktopTheme.styleHudQuickButton(scoutBtn, false);
        scoutBtn.setFont(scoutBtn.getFont().deriveFont(Font.BOLD, 13f));
        scoutBtn.addActionListener(e -> scoutSelected());
        actionPanel.add(scoutBtn);

        JButton recruitBtn = new JButton("Recruit");
        DesktopTheme.styleHudQuickButton(recruitBtn, true);
        recruitBtn.setFont(recruitBtn.getFont().deriveFont(Font.BOLD, 13f));
        recruitBtn.addActionListener(e -> recruitSelected());
        actionPanel.add(recruitBtn);

        rightPanel.add(actionPanel, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tableScroll, rightPanel);
        split.setDividerLocation(550);
        // On wide windows give the board ~56% instead of a fixed 550px, so names and
        // "Committed: <school>" statuses are not ellipsized while the scouting pane
        // keeps the remainder. One-shot: a divider the user drags stays put.
        split.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                int w = split.getWidth();
                if (w <= 0) {
                    return;
                }
                split.setDividerLocation(Math.max(550, (int) (w * 0.56)));
                split.removeComponentListener(this);
            }
        });
        split.setOpaque(true);
        split.setBackground(DesktopTheme.windowBackground());
        return split;
    }

    private JPanel buildBottomBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        bar.setOpaque(true);
        bar.setBackground(DesktopTheme.windowBackground());

        JButton doneBtn = new JButton(finishButtonText);
        DesktopTheme.styleHudQuickButton(doneBtn, false);
        doneBtn.setFont(doneBtn.getFont().deriveFont(Font.BOLD, 13f));
        doneBtn.addActionListener(e -> finishRecruiting());
        bar.add(doneBtn);
        return bar;
    }

    private void loadBoard(int filterIndex) {
        if (filterIndex < 0 || filterIndex >= positionLabels.size()) {
            return;
        }
        String label = positionLabels.get(filterIndex);
        currentList = controller.getPlayersForPosition(filterIndex, label);

        boardModel.setRowCount(0);
        for (RecruitingPlayerRecord r : currentList) {
            String committed = sessionData.committedTo(r);
            String tag = RecruitingPresentation.statusTag(sessionData, r);
            boardModel.addRow(new Object[]{
                    r.position(),
                    r.name(),
                    r.stars(),
                    r.cost(),
                    r.recruitOverall(),
                    committed != null ? "Committed: " + committed
                            : tag.isEmpty() ? "Open" : tag + " (" + sessionData.rivalFor(r) + ")"
            });
        }

        if (currentList.isEmpty()) {
            detailArea.setText(RecruitingPresentation.buildEmptyBoardMessage());
        } else if (boardTable.getSelectedRow() < 0) {
            detailArea.setText("Select a recruit to see scouting, cost, and roster fit.");
        }

        updateLabels();
        updateRoster();
    }

    private void updateLabels() {
        budgetLabel.setText("  Budget $" + sessionData.recruitingBudget
                + "    HC " + sessionData.coachTalent);
        budgetLabel.setForeground(DesktopTheme.isDark() ? DesktopTheme.emerald() : DesktopTheme.successGreen());
        recruitedLabel.setText("  Signed " + sessionData.playersRecruited.size());
        recruitedLabel.setForeground(DesktopTheme.gold());
        if (sessionData.isSharedPool()) {
            competitionLabel.setText("  " + sessionData.committedElsewhereCount() + " committed elsewhere, "
                    + sessionData.lostToRivals().size() + " lost to rivals");
            competitionLabel.setToolTipText("Every program signs from one national pool. Contested prospects commit "
                    + "to their rival after a set number of your signings.");
        }

        RecruitingSessionData.PositionNeeds currentNeeds =
                sessionData.calculateNeeds();
        int sel = filterBox.getSelectedIndex();
        ArrayList<String> newLabels = RecruitingPresentation.buildPositionLabels(sessionData, currentNeeds);
        positionLabels.clear();
        positionLabels.addAll(newLabels);
        updatingFilterItems = true;
        filterBox.removeAllItems();
        for (String l : newLabels) {
            filterBox.addItem(l);
        }
        if (sel >= 0 && sel < filterBox.getItemCount()) {
            filterBox.setSelectedIndex(sel);
        }
        updatingFilterItems = false;
    }

    private void updateRoster() {
        RecruitingSessionData.PositionNeeds currentNeeds =
                sessionData.calculateNeeds();
        rosterModel.setRowCount(0);
        addRosterRow("QB", sessionData.teamQBs, currentNeeds.qbs);
        addRosterRow("RB", sessionData.teamRBs, currentNeeds.rbs);
        addRosterRow("WR", sessionData.teamWRs, currentNeeds.wrs);
        addRosterRow("TE", sessionData.teamTEs, currentNeeds.tes);
        addRosterRow("OL", sessionData.teamOLs, currentNeeds.ols);
        addRosterRow("K", sessionData.teamKs, currentNeeds.ks);
        addRosterRow("DL", sessionData.teamDLs, currentNeeds.dls);
        addRosterRow("LB", sessionData.teamLBs, currentNeeds.lbs);
        addRosterRow("CB", sessionData.teamCBs, currentNeeds.cbs);
        addRosterRow("S", sessionData.teamSs, currentNeeds.ss);
    }

    private void addRosterRow(String pos, List<RecruitingPlayerRecord> players, int need) {
        rosterModel.addRow(new Object[]{pos, String.valueOf(players.size()),
                players.isEmpty() ? "\u2014" : players.get(0).name() + "  " + players.get(0).currentOverall(),
                need > 0 ? need + " more" : need == 0 ? "Set" : "Extra " + -need});
    }

    private void showRecruitDetail() {
        int viewRow = boardTable.getSelectedRow();
        if (viewRow < 0 || currentList == null) {
            detailArea.setText("Select a recruit to see scouting, cost, and roster fit.");
            if (scoutButton != null) {
                scoutButton.setEnabled(true);
                scoutButton.setText(SCOUT_LABEL);
            }
            return;
        }
        int modelRow = boardTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= currentList.size()) {
            return;
        }

        RecruitingPlayerRecord recruit = currentList.get(modelRow);
        String pos = recruit.position();
        boolean scouted = sessionData.isScouted(recruit);
        if (scoutButton != null) {
            scoutButton.setEnabled(!scouted);
            scoutButton.setText(scouted ? "Scouted" : SCOUT_LABEL);
        }

        StringBuilder sb = new StringBuilder();
        sb.append(recruit.name()).append("  (").append(pos).append(")\n");
        String status = RecruitingPresentation.statusLine(sessionData, recruit);
        if (status != null) {
            sb.append(status).append("\n");
        }
        sb.append(RecruitingPresentation.getPlayerListRightLabel(recruit)).append("\n");
        sb.append("Cost: $").append(recruit.cost()).append("\n");
        sb.append("Overall: ").append(recruit.recruitOverall()).append("\n\n");
        sb.append(RecruitingPresentation.buildRecruitBoardDetails(recruit, pos)).append("\n\n");
        sb.append(RecruitingPresentation.buildPotentialDetails(recruit, scouted));
        if (recruit.isTransfer()) {
            sb.append("\n\n[TRANSFER]");
        }

        detailArea.setText(sb.toString());
        detailArea.setCaretPosition(0);
    }

    private void scoutSelected() {
        int viewRow = boardTable.getSelectedRow();
        if (viewRow < 0 || currentList == null) {
            return;
        }
        int modelRow = boardTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= currentList.size()) {
            return;
        }

        RecruitingPlayerRecord recruit = currentList.get(modelRow);
        boolean ok = controller.scoutPlayer(recruit);
        if (!ok) {
            JOptionPane.showMessageDialog(this,
                    DesktopTheme.messageForDialog(
                    "Not enough budget to scout this player.\nScouting costs about 10% of the recruit price (minimum $5), reduced slightly by head coach recruiting skill."),
                    "Cannot Scout", JOptionPane.WARNING_MESSAGE);
            return;
        }
        loadBoard(filterBox.getSelectedIndex());
        showRecruitDetail();
    }

    private void recruitSelected() {
        int viewRow = boardTable.getSelectedRow();
        if (viewRow < 0 || currentList == null) {
            return;
        }
        int modelRow = boardTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= currentList.size()) {
            return;
        }

        RecruitingPlayerRecord recruit = currentList.get(modelRow);

        if (sessionData.isCommittedElsewhere(recruit)) {
            JOptionPane.showMessageDialog(this,
                    DesktopTheme.messageForDialog(recruit.name() + " has committed to "
                            + sessionData.committedTo(recruit) + "."),
                    "Cannot Recruit", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!sessionData.canRecruitMore()) {
            JOptionPane.showMessageDialog(this,
                    DesktopTheme.messageForDialog(
                            "Roster is full (" + sessionData.projectedRosterSize()
                                    + "/" + RosterRules.MAX_PLAYERS + ")."),
                    "Cannot Recruit", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String blocked = sessionData.signingBlockReason(recruit);
        if (blocked != null && recruit.cost() <= sessionData.recruitingBudget) {
            JOptionPane.showMessageDialog(this,
                    DesktopTheme.messageForDialog(blocked + "."),
                    "Cannot Recruit", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (recruit.cost() > sessionData.recruitingBudget) {
            JOptionPane.showMessageDialog(this,
                    DesktopTheme.messageForDialog(
                    "Not enough budget ($" + sessionData.recruitingBudget + ") to recruit "
                            + recruit.name() + " ($" + recruit.cost() + ")."),
                    "Cannot Recruit", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String msg = RecruitingPresentation.buildRecruitConfirmMessage(
                sessionData, RosterRules.MAX_PLAYERS, recruit);
        int choice = JOptionPane.showConfirmDialog(this,
                DesktopTheme.messageForDialog(msg), "Confirm Recruit", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            controller.recruitPlayer(recruit, false);
        } catch (IllegalStateException | IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this,
                    DesktopTheme.messageForDialog(ex.getMessage()),
                    "Cannot Recruit", JOptionPane.WARNING_MESSAGE);
            return;
        }
        PlatformLog.i(TAG, "Recruited " + recruit.position() + " " + recruit.name()
                + " for $" + recruit.cost());

        loadBoard(filterBox.getSelectedIndex());
        String lost = RecruitingPresentation.buildLostProspectsNotice(sessionData);
        if (lost != null) {
            JOptionPane.showMessageDialog(this, DesktopTheme.messageForDialog(lost + "."),
                    "Rivals Signed Prospects", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void finishRecruiting() {
        String exitMsg = finishDialogMessage != null
                ? finishDialogMessage
                : RecruitingPresentation.buildExitConfirmMessage(positionLabels, sessionData);
        int choice = JOptionPane.showConfirmDialog(this,
                DesktopTheme.messageForDialog(exitMsg),
                finishDialogTitle, JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        String data = sessionData.buildRecruitsSaveData();
        onFinish.accept(data);
    }
}
