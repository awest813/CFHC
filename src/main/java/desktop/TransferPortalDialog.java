package desktop;

import positions.Player;
import simulation.League;
import simulation.TransferPortal;
import simulation.TransferPortalView;
import simulation.TransferSummaryLine;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Transfer portal registry plus Android-parity transfer summaries
 * ({@link League#userTransfers} / {@link League#sumTransfers}).
 */
public class TransferPortalDialog extends JDialog {

    private static final String[] COLUMNS = {"Pos", "Name", "OVR", "Yr", "From", "Why", "Role", "Interest", "Offer"};
    private static final String[] CLOSED_COLUMNS = {"Pos", "Name", "OVR", "Yr", "From", "Why"};
    private static final String[] RESULT_COLUMNS = {"Pos", "Name", "OVR", "New School"};

    private final League league;
    private DefaultTableModel tableModel;
    private final TransferPortalView view;
    private List<Player> shown = new ArrayList<>();

    public TransferPortalDialog(JFrame owner, League league) {
        super(owner, league != null ? league.getYear() + " Transfer Portal" : "Transfer Portal", true);
        this.league = league;
        this.view = new TransferPortalView(league);
        setSize(1000, 720);
        setLayout(new BorderLayout());
        DesktopTheme.styleDialogContentPane(getContentPane());
        DesktopTheme.applyWindowIcon(this);

        buildContent();
    }

    /** Android-parity "your program" transfer blurb. */
    static String userTransferSummary(League league) {
        if (league == null) {
            return "No transfer data.";
        }
        String text = league.userTransfers;
        if (text == null || text.trim().isEmpty()) {
            return "No transfers involving your program this cycle.";
        }
        return text.trim();
    }

    /** Android-parity league-wide transfer dump. */
    static String leagueTransferSummary(League league) {
        if (league == null) {
            return "No transfer data.";
        }
        String text = league.sumTransfers;
        if (text == null || text.trim().isEmpty()) {
            return "No league-wide transfer summary available yet.";
        }
        return text.trim();
    }

    private void buildContent() {
        JPanel north = new JPanel(new BorderLayout());
        north.setOpaque(true);
        north.setBackground(DesktopTheme.tableBase());

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 12)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(DesktopTheme.borderSubtle());
                g2.fillRect(0, getHeight() - 1, getWidth(), 1);
                g2.dispose();
            }
        };
        topBar.setBackground(DesktopTheme.tableBase());

        JLabel posLabel = new JLabel("PORTAL FILTER:");
        posLabel.setFont(new Font("SansSerif", Font.BOLD, 10));
        posLabel.setForeground(DesktopTheme.accentBlue());
        topBar.add(posLabel);

        JComboBox<String> filterBox = new JComboBox<>(view.filters());
        filterBox.setFont(new Font("SansSerif", Font.BOLD, 13));
        filterBox.setBackground(DesktopTheme.windowBackground());
        filterBox.setForeground(DesktopTheme.textPrimary());
        filterBox.setPreferredSize(new Dimension(180, 30));
        filterBox.getAccessibleContext().setAccessibleName("Transfer portal position filter");
        posLabel.setLabelFor(filterBox);
        topBar.add(filterBox);

        JLabel countLabel = new JLabel();
        countLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        countLabel.setForeground(DesktopTheme.textSecondary());
        topBar.add(countLabel);

        JButton myTransfersBtn = new JButton("My Transfers");
        DesktopTheme.styleHudQuickButton(myTransfersBtn, false);
        myTransfersBtn.setMnemonic(java.awt.event.KeyEvent.VK_M);
        myTransfersBtn.addActionListener(e -> DesktopTheme.showScrollableText(
                this, yearLabel() + " Your Transfers", userTransferSummary(league)));
        topBar.add(myTransfersBtn);

        JButton allTransfersBtn = new JButton("All Transfers");
        DesktopTheme.styleHudQuickButton(allTransfersBtn, false);
        allTransfersBtn.setMnemonic(java.awt.event.KeyEvent.VK_A);
        allTransfersBtn.addActionListener(e -> DesktopTheme.showScrollableText(
                this, yearLabel() + " All Transfers", leagueTransferSummary(league)));
        topBar.add(allTransfersBtn);

        north.add(topBar, BorderLayout.NORTH);

        JTextArea summary = new JTextArea(userTransferSummary(league));
        summary.setEditable(false);
        summary.setLineWrap(true);
        summary.setWrapStyleWord(true);
        summary.setRows(4);
        DesktopTheme.styleTextContent(summary);
        JScrollPane summaryScroll = new JScrollPane(summary);
        // Themed card caption (the classic Swing TitledBorder drew a plain default-font label).
        summaryScroll.setBorder(DesktopTheme.titledBorder("Your Program This Cycle"));
        summaryScroll.getViewport().setBackground(DesktopTheme.textAreaEditorBackground());
        summaryScroll.setPreferredSize(new Dimension(0, 124));
        north.add(summaryScroll, BorderLayout.CENTER);

        add(north, BorderLayout.NORTH);

        // Once the portal has resolved it is empty: list where everyone went instead.
        final List<TransferSummaryLine> results = view.players(null).isEmpty() && league != null
                ? TransferSummaryLine.parse(league.sumTransfers) : new ArrayList<>();
        final boolean showResults = TransferSummaryLine.playerCount(results) > 0;
        tableModel = new DefaultTableModel(showResults ? RESULT_COLUMNS : view.open() ? COLUMNS : CLOSED_COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
            @Override public Class<?> getColumnClass(int col) {
                return col == 2 ? Integer.class : String.class;
            }
        };

        JTable table = new JTable(tableModel);
        table.setRowHeight(35);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setBackground(DesktopTheme.windowBackground());
        table.setForeground(DesktopTheme.textPrimary());
        table.setGridColor(DesktopTheme.borderSubtle());
        table.setShowVerticalLines(false);
        table.setSelectionBackground(DesktopTheme.selectionAccent());
        table.getAccessibleContext().setAccessibleName("Transfer portal prospects");
        StripedRowRenderer.install(table);
        DesktopTheme.installBroadcastHeader(table);
        DesktopTheme.compactColumn(table, 0, 56);
        DesktopTheme.compactColumn(table, 2, 64);
        if (!showResults) DesktopTheme.compactColumn(table, 3, 72);
        if (!showResults && view.open()) DesktopTheme.compactColumn(table, 8, 64);
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = table.rowAtPoint(e.getPoint());
                    if (row >= 0 && !showResults) {
                        PlayerDetailView.show(TransferPortalDialog.this, shown.get(table.convertRowIndexToModel(row)));
                    }
                }
            }
        });

        table.getTableHeader().setBackground(DesktopTheme.tableBase());
        table.getTableHeader().setForeground(DesktopTheme.textSecondary());
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 11));
        table.getTableHeader().setPreferredSize(new Dimension(0, 40));
        table.getTableHeader().setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, DesktopTheme.borderSubtle()));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(DesktopTheme.windowBackground());
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(DesktopTheme.tableBase());
        bottom.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, DesktopTheme.borderSubtle()));
        bottom.setPreferredSize(new Dimension(0, 80));

        final String hint = showResults ? "This year's transfers and where they went."
                : view.hasRequests() ? "These players asked to join your program. Select one to answer."
                : view.open() ? "Select a player to make an offer. Players decide when you advance. Double-click for details."
                : "Double-click any row to view player details.";
        JLabel hintLabel = new JLabel(hint);
        hintLabel.setFont(new Font("SansSerif", Font.ITALIC, 11));
        hintLabel.setForeground(DesktopTheme.textSecondary());
        hintLabel.setBorder(BorderFactory.createEmptyBorder(0, 30, 0, 0));
        bottom.add(hintLabel, BorderLayout.WEST);

        JButton closeBtn = DesktopTheme.createGlassButton("CLOSE PORTAL", DesktopTheme.accentBlue());
        DesktopTheme.installDialogKeys(this, closeBtn);
        closeBtn.addActionListener(e -> dispose());

        JPanel closePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 30, 20));
        closePanel.setOpaque(false);
        JButton offerBtn = DesktopTheme.createGlassButton("MAKE OFFER", DesktopTheme.emerald());
        offerBtn.setEnabled(false);
        if (view.open() || view.hasRequests()) closePanel.add(offerBtn);
        closePanel.add(closeBtn);
        bottom.add(closePanel, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        Runnable applyFilter = () -> {
            tableModel.setRowCount(0);
            if (showResults) {
                for (TransferSummaryLine line : results) {
                    if (line.section || !matches((String) filterBox.getSelectedItem(), line.position)) continue;
                    tableModel.addRow(new Object[]{line.position, line.name, Integer.valueOf(line.overall), line.destination});
                }
                countLabel.setText("  " + tableModel.getRowCount() + " TRANSFERS");
                return;
            }
            shown = view.players((String) filterBox.getSelectedItem());
            for (Player p : shown) {
                tableModel.addRow(playerRow(p));
            }
            countLabel.setText(shown.isEmpty() && view.players(null).isEmpty() ? "  THE PORTAL IS EMPTY"
                    : "  " + shown.size() + (shown.size() == 1 ? " PLAYER" : " PLAYERS")
                    + (view.open() ? "  \u00b7  " + view.offersLine().toUpperCase(Locale.ROOT) : ""));
        };
        Runnable updateOffer = () -> {
            int row = table.getSelectedRow();
            Player p = row < 0 || showResults ? null : shown.get(table.convertRowIndexToModel(row));
            String action = p == null ? null : view.isRequest(p) ? "Answer Request" : view.offerAction(p);
            offerBtn.setEnabled(action != null);
            offerBtn.setText(action == null ? view.open() ? "MAKE OFFER" : "ANSWER REQUEST" : action.toUpperCase(Locale.ROOT));
            hintLabel.setText(p == null || !view.open() ? hint : view.offerNote(p));
        };
        offerBtn.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) return;
            int modelRow = table.convertRowIndexToModel(row);
            Player p = shown.get(modelRow);
            if (view.isRequest(p)) {
                answerRequest(p);
                applyFilter.run();
                updateOffer.run();
                return;
            }
            view.toggleOffer(p);
            applyFilter.run();
            int viewRow = table.convertRowIndexToView(modelRow);
            table.setRowSelectionInterval(viewRow, viewRow);
            updateOffer.run();
        });
        table.getSelectionModel().addListSelectionListener(e -> updateOffer.run());
        filterBox.addActionListener(e -> applyFilter.run());
        applyFilter.run();
    }

    private void answerRequest(Player p) {
        String[] options = {"Accept", "Decline", "Decide Later"};
        int choice = javax.swing.JOptionPane.showOptionDialog(this,
                DesktopTheme.messageForDialog(TransferPortalView.requestText(league, p)), "Transfer Request: " + p.name,
                javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        if (choice == 0 || choice == 1) view.answer(p, choice == 0);
    }

    private static boolean matches(String filter, String position) {
        return filter == null || filter.equals(TransferPortalView.FILTER_ALL) || filter.equals(position);
    }

    private String yearLabel() {
        return league != null ? String.valueOf(league.getYear()) : "Transfer";
    }

    private Object[] playerRow(Player p) {
        String from = p.team != null ? p.team.getName() : "Unknown";
        if (!view.open()) {
            return new Object[]{p.position, p.name, p.ratOvr, p.getYrStr(), from, view.reason(p)};
        }
        return new Object[]{p.position, p.name, p.ratOvr, p.getYrStr(), from, view.reason(p),
                TransferPortal.roleLabel(league, p), view.interest(p).label(), view.hasOffer(p) ? "Out" : ""};
    }

    public static void show(JFrame owner, League league) {
        TransferPortalDialog dlg = new TransferPortalDialog(owner, league);
        DesktopTheme.fitDialogHeight(dlg);
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
    }
}
