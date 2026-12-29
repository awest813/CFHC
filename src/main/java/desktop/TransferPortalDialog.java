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
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/**
 * The transfer portal: who is in it, the user's offers and requests, and where everyone went
 * once it has settled. The panel on the right is the user's own program.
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
        setSize(1180, 720);
        setLayout(new BorderLayout());
        DesktopTheme.styleDialogContentPane(getContentPane());
        DesktopTheme.applyWindowIcon(this);

        buildContent();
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

        JLabel posLabel = new JLabel("Show");
        posLabel.setFont(DesktopTheme.font(Font.PLAIN, 12));
        posLabel.setForeground(DesktopTheme.textSecondary());
        topBar.add(posLabel);

        JComboBox<String> filterBox = new JComboBox<>(view.filters());
        filterBox.setFont(DesktopTheme.font(Font.BOLD, 13));
        filterBox.setBackground(DesktopTheme.windowBackground());
        filterBox.setForeground(DesktopTheme.textPrimary());
        filterBox.setPreferredSize(new Dimension(180, 30));
        filterBox.getAccessibleContext().setAccessibleName("Transfer portal position filter");
        posLabel.setLabelFor(filterBox);
        topBar.add(filterBox);

        JLabel countLabel = new JLabel();
        countLabel.setFont(DesktopTheme.font(Font.BOLD, 12));
        countLabel.setForeground(DesktopTheme.textSecondary());
        topBar.add(countLabel);

        north.add(topBar, BorderLayout.NORTH);
        add(north, BorderLayout.NORTH);

        // Once the portal has resolved it is empty: list where everyone went instead.
        final List<TransferSummaryLine> results = view.players(null).isEmpty() && league != null
                ? TransferSummaryLine.parse(league.sumTransfers) : new ArrayList<>();
        final boolean showResults = TransferSummaryLine.playerCount(results) > 0;
        final List<TransferSummaryLine> signed = league == null ? new ArrayList<>() : TransferSummaryLine.parse(league.sumTransfers);
        if (!showResults && TransferSummaryLine.playerCount(signed) > 0) {
            // Requests are still open: the table lists those, so the finished transfers get their own page.
            JButton allTransfersBtn = new JButton("All Transfers");
            DesktopTheme.styleHudQuickButton(allTransfersBtn, false);
            allTransfersBtn.setMnemonic(java.awt.event.KeyEvent.VK_A);
            allTransfersBtn.addActionListener(e -> showSigned(signed));
            topBar.add(allTransfersBtn);
        }
        tableModel = new DefaultTableModel(showResults ? RESULT_COLUMNS : view.open() ? COLUMNS : CLOSED_COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
            @Override public Class<?> getColumnClass(int col) {
                return col == 2 ? Integer.class : String.class;
            }
        };

        JTable table = new JTable(tableModel);
        table.setRowHeight(30);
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
        table.getTableHeader().setFont(DesktopTheme.font(Font.BOLD, 11));
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        table.getTableHeader().setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, DesktopTheme.borderSubtle()));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(DesktopTheme.windowBackground());
        add(scroll, BorderLayout.CENTER);

        JPanel yours = Hud.page();
        JScrollPane side = Hud.scroll(yours);
        side.setPreferredSize(new Dimension(290, 0));
        side.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, DesktopTheme.borderSubtle()));
        add(side, BorderLayout.EAST);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(DesktopTheme.tableBase());
        bottom.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, DesktopTheme.borderSubtle()));

        final String hint = showResults ? "This year's transfers and where they went."
                : view.hasRequests() ? "These players asked to join your program. Select one to answer."
                : view.open() ? "Select a player to make an offer. Players decide when you advance. Double-click for details."
                : "Double-click any row to view player details.";
        JLabel hintLabel = new JLabel(hint);
        hintLabel.setFont(DesktopTheme.font(Font.PLAIN, 12));
        hintLabel.setForeground(DesktopTheme.textSecondary());
        hintLabel.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 0));
        bottom.add(hintLabel, BorderLayout.WEST);

        JButton closeBtn = new JButton("Close");
        DesktopTheme.styleSecondaryButton(closeBtn);
        DesktopTheme.installDialogKeys(this, closeBtn);
        closeBtn.addActionListener(e -> dispose());

        JPanel closePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        closePanel.setOpaque(false);
        JButton offerBtn = new JButton("Make Offer");
        DesktopTheme.stylePrimaryButton(offerBtn);
        offerBtn.setEnabled(false);
        if (view.open() || view.hasRequests()) closePanel.add(offerBtn);
        closePanel.add(closeBtn);
        bottom.add(closePanel, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        Runnable applyFilter = () -> {
            fillYours(yours, this, league, view);
            tableModel.setRowCount(0);
            if (showResults) {
                for (TransferSummaryLine line : results) {
                    if (line.section || !matches((String) filterBox.getSelectedItem(), line.position)) continue;
                    tableModel.addRow(new Object[]{line.position, line.name, Integer.valueOf(line.overall), line.destination});
                }
                countLabel.setText("  " + tableModel.getRowCount() + " transfers");
                return;
            }
            shown = view.players((String) filterBox.getSelectedItem());
            for (Player p : shown) {
                tableModel.addRow(playerRow(p));
            }
            countLabel.setText(shown.isEmpty() && view.players(null).isEmpty() ? "  The portal is empty"
                    : "  " + shown.size() + (shown.size() == 1 ? " player" : " players")
                    + (view.open() ? "  \u00b7  " + view.offersLine() : ""));
        };
        Runnable updateOffer = () -> {
            int row = table.getSelectedRow();
            Player p = row < 0 || showResults ? null : shown.get(table.convertRowIndexToModel(row));
            String action = p == null ? null : view.isRequest(p) ? "Answer Request" : view.offerAction(p);
            offerBtn.setEnabled(action != null);
            offerBtn.setText(action == null ? view.open() ? "Make Offer" : "Answer Request" : action);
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
        updateOffer.run();
    }

    /** The user's own side of the portal: who is leaving and who he is after, or how it turned out. */
    static void fillYours(JPanel page, JDialog window, League league, TransferPortalView view) {
        page.removeAll();
        if (view.open()) {
            List<Player> leaving = view.players(TransferPortalView.FILTER_MINE);
            JPanel out = Hud.body(0);
            for (Player p : leaving) out.add(playerLine(window, p, view.hasOffer(p) ? "Asked to stay" : view.reason(p)));
            if (leaving.isEmpty()) out.add(Hud.muted("Nobody is leaving."));
            page.add(Hud.card("Leaving your team", out));

            JPanel offers = Hud.body(0);
            int count = 0;
            for (Player p : view.offered()) {
                if (p.team == league.userTeam) continue;
                offers.add(playerLine(window, p, p.team.getName() + ", " + (view.interest(p) == TransferPortal.Interest.NONE ? "not interested"
                        : view.interest(p).label().toLowerCase(java.util.Locale.ROOT) + " interest")));
                count++;
            }
            if (count == 0) offers.add(Hud.muted("No offers out yet."));
            page.add(Hud.card("Your offers", offers));
        } else {
            JPanel out = Hud.body(0);
            JPanel in = Hud.body(0);
            boolean joining = false;
            for (TransferSummaryLine line : league == null ? List.<TransferSummaryLine>of() : TransferSummaryLine.parse(league.userTransfers)) {
                if (line.section) {
                    joining = line.sectionTitle.equals("Transfers In");
                } else {
                    (joining ? in : out).add(line(line.position, line.name, joining ? "From " + line.destination
                            : line.destination.equals("Stayed") ? "Came back" : "To " + line.destination, line.overall, null));
                }
            }
            if (out.getComponentCount() == 0) out.add(Hud.muted("Nobody left."));
            if (in.getComponentCount() == 0) in.add(Hud.muted("Nobody joined."));
            page.add(Hud.card("Left your team", out));
            page.add(Hud.card("Joined your team", in));
        }
        page.revalidate();
        page.repaint();
    }

    private static JPanel playerLine(JDialog window, Player p, String detail) {
        return line(p.position, p.name, detail, String.valueOf(p.ratOvr), () -> PlayerDetailView.show(window, p));
    }

    /** A line of the side panel or of the transfers page. */
    private static JPanel line(String position, String name, String detail, String overall, Runnable open) {
        int rating = overall.matches("\\d+") ? Integer.parseInt(overall) : 0;
        return Hud.linkRow(Hud.fixed(Hud.text(position, Hud.ROW, true, DesktopTheme.textSecondary()), 28),
                Hud.twoLines(name, detail, false), Hud.figure(overall, Hud.ratingColor(rating)),
                open == null ? null : "Open " + name + "'s card", open);
    }

    /** Every transfer already settled, best first. */
    private void showSigned(List<TransferSummaryLine> signed) {
        JPanel body = Hud.body(0);
        for (TransferSummaryLine l : signed) {
            if (!l.section) body.add(line(l.position, l.name, "To " + l.destination, l.overall, null));
        }
        JPanel page = Hud.page();
        page.add(Hud.card("Signed so far", body));
        Hud.showPage(this, "All Transfers", page, 480, 700);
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
