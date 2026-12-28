package desktop;

import recruiting.RecruitingBoard;
import recruiting.RecruitingPlayerRecord;
import recruiting.RecruitingSessionData;
import simulation.League;
import simulation.RosterOutlook;
import simulation.SimulationFacade;
import simulation.Team;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Signing day: the board on the left; the prospect picked, roster needs and the class on the right. */
public class RecruitingPanel extends JPanel {

    private static final String[] COLUMNS = {"Pos", "Name", "Stars", "Price", "Rating", "Status"};
    private static final int SIDE = 400;

    private final RecruitingSessionData session;
    private final RecruitingBoard board;
    private final Runnable onChange;
    private final Consumer<String> onFinish;

    private final JComboBox<String> lists = new JComboBox<>();
    private final JComboBox<String> orders = new JComboBox<>();
    private final JCheckBox onlySignable = new JCheckBox("Only players I can sign");
    private final JPanel figures = new JPanel(new FlowLayout(FlowLayout.RIGHT, 24, 0));
    private final JPanel side = Hud.stack(12);
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column >= 2 && column <= 4 ? Integer.class : String.class;
        }
    };
    private final JTable table = new JTable(model);

    private List<RecruitingBoard.Row> rows = new ArrayList<>();
    private boolean filling;
    private boolean askFirst = true;
    /** What the last signing set off, shown until the next one. */
    private String notice;

    /** A board of its own, without saved progress. */
    public RecruitingPanel(League league, Consumer<String> onFinish) {
        this(SimulationFacade.prepareRecruitingSession(league.userTeam), () -> { }, onFinish);
    }

    /**
     * @param onChange runs after money was spent or a player signed
     * @param onFinish gets the signed class once the user is done
     */
    RecruitingPanel(RecruitingSessionData session, Runnable onChange, Consumer<String> onFinish) {
        super(new BorderLayout(12, 8));
        this.session = session;
        this.board = new RecruitingBoard(session);
        this.onChange = onChange;
        this.onFinish = onFinish;
        DesktopTheme.styleTabRoot(this);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setOpaque(false);
        String competition = board.competitionLine();
        top.add(DesktopTheme.buildScreenHeader("Recruiting", competition.isEmpty()
                ? "Pick a player to see his scouting report." : competition), BorderLayout.NORTH);
        top.add(controls(), BorderLayout.WEST);
        figures.setOpaque(false);
        top.add(figures, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);
        add(table(), BorderLayout.CENTER);
        JScrollPane scroll = Hud.scroll(side);
        scroll.setPreferredSize(new Dimension(SIDE, 0));
        add(scroll, BorderLayout.EAST);
        refresh();
    }

    private JComponent controls() {
        for (RecruitingBoard.Order o : RecruitingBoard.Order.values()) orders.addItem(o.label);
        lists.getAccessibleContext().setAccessibleName("Players to list");
        orders.getAccessibleContext().setAccessibleName("Order");
        lists.addActionListener(e -> refresh());
        orders.addActionListener(e -> refresh());
        onlySignable.setOpaque(false);
        onlySignable.setToolTipText("Hides players who cost too much, have committed or play where the roster is full.");
        onlySignable.addActionListener(e -> refresh());
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        p.setOpaque(false);
        p.add(lists);
        p.add(orders);
        p.add(onlySignable);
        return p;
    }

    private JComponent table() {
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!filling && !e.getValueIsAdjusting()) fillSide();
        });
        JScrollPane scroll = new JScrollPane(table);
        DesktopTheme.styleDataTableInScroll(scroll, table, "Recruiting board");
        StripedRowRenderer.install(table);
        table.setRowHeight(26);
        DesktopTheme.compactColumn(table, 0, 48);
        table.getColumnModel().getColumn(1).setPreferredWidth(165);
        DesktopTheme.compactColumn(table, 2, 90);
        DesktopTheme.compactColumn(table, 3, 70);
        DesktopTheme.compactColumn(table, 4, 70);
        table.getColumnModel().getColumn(5).setPreferredWidth(210);
        for (int c = 0; c < COLUMNS.length; c++) {
            int column = c;
            table.getColumnModel().getColumn(c).setCellRenderer(new StripedRowRenderer() {
                @Override
                public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
                                                               int row, int col) {
                    Component cell = super.getTableCellRendererComponent(t, value, selected, focus, row, col);
                    if (cell instanceof JLabel l) draw(l, column, value, rows.get(t.convertRowIndexToModel(row)), selected);
                    return cell;
                }
            });
        }
        return scroll;
    }

    private static void draw(JLabel l, int column, Object value, RecruitingBoard.Row row, boolean selected) {
        boolean gone = row.state() == RecruitingBoard.State.COMMITTED;
        l.setHorizontalAlignment(column == 3 || column == 4 ? SwingConstants.RIGHT : SwingConstants.LEFT);
        if (!selected) l.setForeground(gone ? DesktopTheme.textSecondary() : DesktopTheme.textPrimary());
        if (column == 2) {
            l.setText(Hud.stars((Integer) value));
            l.setFont(DesktopTheme.font(Font.PLAIN, 12)); // the figures' face has no stars
            l.getAccessibleContext().setAccessibleName(value + " stars");
            if (!selected && !gone) l.setForeground(DesktopTheme.warningText());
        } else if (column == 3) {
            l.setText("$" + value);
            if (!selected && !gone && !row.canSign()) l.setForeground(DesktopTheme.dangerRed());
        } else if (column == 4) {
            l.setText((Integer) value == 0 ? "" : String.valueOf(value));
            if (!selected && !gone) l.setForeground(Hud.ratingColor((Integer) value));
        } else if (column == 5 && !selected) {
            l.setForeground(row.state() == RecruitingBoard.State.DECIDING ? DesktopTheme.warningText() : DesktopTheme.textSecondary());
        }
    }

    // ---- filling in ---------------------------------------------------------------

    /** Lists the players again, keeping the one picked. */
    private void refresh() {
        if (filling) return;
        RecruitingPlayerRecord picked = picked();
        int place = table.getSelectedRow();
        filling = true;
        int list = Math.max(0, lists.getSelectedIndex());
        lists.removeAllItems();
        for (String name : board.lists()) lists.addItem(name);
        lists.setSelectedIndex(list);
        rows = board.rows(list, RecruitingBoard.Order.values()[orders.getSelectedIndex()], onlySignable.isSelected());
        table.getRowSorter().setSortKeys(null);
        model.setRowCount(0);
        int at = -1;
        for (RecruitingBoard.Row row : rows) {
            RecruitingPlayerRecord r = row.recruit();
            if (r.equals(picked)) at = model.getRowCount();
            model.addRow(new Object[]{r.position(), r.name(), r.stars(), r.cost(),
                    row.scouted() ? r.recruitOverall() : 0, row.status()});
        }
        // After a signing the next man down is picked, so the list can be worked from the top.
        if (at < 0 && !rows.isEmpty()) at = Math.max(0, Math.min(place, rows.size() - 1));
        if (at >= 0) {
            table.setRowSelectionInterval(at, at);
            table.scrollRectToVisible(table.getCellRect(at, 0, true));
        }
        filling = false;
        fillFigures();
        fillSide();
    }

    private RecruitingPlayerRecord picked() {
        int view = table.getSelectedRow();
        return view < 0 ? null : rows.get(table.convertRowIndexToModel(view)).recruit();
    }

    private void fillFigures() {
        figures.removeAll();
        figures.add(figure("Budget", DesktopRecruitingBudget.format(session.recruitingBudget), DesktopTheme.successGreen()));
        figures.add(figure("Roster spots", String.valueOf(board.spotsLeft()), DesktopTheme.textPrimary()));
        figures.add(figure("Signed", String.valueOf(session.playersRecruited.size()), DesktopTheme.textPrimary()));
        JButton done = new JButton("Finish Recruiting");
        DesktopTheme.styleHudQuickButton(done, true);
        done.addActionListener(e -> finish());
        figures.add(done);
        figures.revalidate();
        figures.repaint();
    }

    private static JComponent figure(String label, String value, Color color) {
        JPanel p = Hud.stack(0);
        p.add(Hud.text(value, Hud.LEAD, true, color));
        p.add(Hud.muted(label));
        return p;
    }

    private void fillSide() {
        side.removeAll();
        if (notice != null) {
            JPanel body = Hud.body(0);
            body.add(Hud.wrapped(notice, SIDE - 130, DesktopTheme.warningText()));
            side.add(Hud.card("Signed elsewhere", body));
        }
        RecruitingPlayerRecord r = picked();
        if (r != null) side.add(report(board.report(r)));
        else {
            JPanel body = Hud.body(0);
            body.add(Hud.muted("No players on this list."));
            side.add(Hud.card("Scouting report", body));
        }
        side.add(needs());
        side.add(signed());
        side.revalidate();
        side.repaint();
    }

    private JComponent report(RecruitingBoard.Report r) {
        JPanel body = Hud.body(8);
        body.add(Hud.line(null, Hud.twoLines(r.recruit().name(), r.line(), false),
                r.overall() > 0 ? Hud.text(String.valueOf(r.overall()), 22, true, Hud.ratingColor(r.overall()))
                        : Hud.text(Hud.stars(r.recruit().stars()), Hud.LEAD, false, DesktopTheme.warningText())));
        if (!r.status().isEmpty()) {
            body.add(Hud.wrapped(r.status(), SIDE - 130, r.state() == RecruitingBoard.State.CONTESTED
                    ? DesktopTheme.warningText() : DesktopTheme.dangerRed()));
        }
        JPanel grades = new JPanel(new GridLayout(0, 2, 20, 6));
        grades.setOpaque(false);
        for (int i = 0; i < Math.max(r.ratings().size(), r.traits().size()); i++) {
            grades.add(grade(r.ratings(), i));
            grades.add(grade(r.traits(), i));
        }
        body.add(Hud.divided(grades));
        body.add(Hud.wrapped(r.fit(), SIDE - 130, DesktopTheme.textSecondary()));

        JPanel buttons = new JPanel(new GridLayout(1, 2, 8, 0));
        buttons.setOpaque(false);
        JButton scout = new JButton(r.scouted() ? "Scouted" : "Scout for $" + r.scoutCost());
        DesktopTheme.styleHudQuickButton(scout, false);
        scout.setToolTipText("Shows his exact ratings and his potential.");
        scout.setEnabled(r.canScout() && r.scoutCost() <= session.recruitingBudget);
        scout.addActionListener(e -> {
            if (session.scoutPlayer(r.recruit())) changed();
        });
        JButton sign = new JButton("Sign for $" + r.recruit().cost());
        DesktopTheme.styleHudQuickButton(sign, true);
        sign.setEnabled(r.blocked() == null);
        sign.addActionListener(e -> sign(r.recruit()));
        buttons.add(scout);
        buttons.add(sign);
        body.add(buttons);
        if (r.blocked() != null && r.state() != RecruitingBoard.State.COMMITTED) {
            body.add(Hud.wrapped(r.blocked() + ".", SIDE - 130, DesktopTheme.dangerRed()));
        }
        return Hud.card("Scouting report", body);
    }

    private static JComponent grade(List<RecruitingBoard.Grade> grades, int i) {
        if (i >= grades.size()) return new JLabel();
        RecruitingBoard.Grade g = grades.get(i);
        return Hud.line(null, Hud.muted(g.name()), g.exact() > 0 ? Hud.figure(String.valueOf(g.exact()), Hud.ratingColor(g.exact()))
                : g.stars() > 0 ? Hud.text(Hud.stars(g.stars()), 12, false, DesktopTheme.warningText()) : Hud.muted("Unknown"));
    }

    private JComponent needs() {
        JPanel body = Hud.body(6);
        for (RecruitingBoard.Need n : board.needs()) {
            body.add(Hud.line(Hud.fixed(Hud.text(n.position(), Hud.ROW, true, DesktopTheme.textPrimary()), 30),
                    Hud.muted(n.have() + (n.best().isEmpty() ? "" : ", best " + n.best())),
                    Hud.figure(n.text(), n.needed() > 0 ? DesktopTheme.dangerRed() : DesktopTheme.textSecondary())));
        }
        return Hud.card("Roster needs", body);
    }

    private JComponent signed() {
        JPanel body = Hud.body(6);
        body.add(Hud.muted(board.classLine()));
        for (RecruitingPlayerRecord r : session.playersRecruited) {
            body.add(Hud.line(Hud.fixed(Hud.text(r.position(), Hud.ROW, true, DesktopTheme.textPrimary()), 30),
                    Hud.row(r.name()), Hud.text(Hud.stars(r.stars()), 12, false, DesktopTheme.warningText())));
        }
        return Hud.card("Your class", body);
    }

    // ---- what the coach does ---------------------------------------------------------

    private void sign(RecruitingPlayerRecord r) {
        if (askFirst) {
            Object[] answers = {"Sign", "Sign, don't ask again", "Cancel"};
            int answer = JOptionPane.showOptionDialog(this, DesktopTheme.messageForDialog(board.signQuestion(r)),
                    "Sign " + r.name(), JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, answers, answers[0]);
            if (answer != 0 && answer != 1) return;
            askFirst = answer == 0;
        }
        session.recruitPlayer(r);
        notice = board.lostNotice();
        changed();
    }

    private void changed() {
        onChange.run();
        refresh();
    }

    private void finish() {
        Object[] answers = {"Finish", "Keep recruiting"};
        int answer = JOptionPane.showOptionDialog(this, DesktopTheme.messageForDialog(board.finishQuestion()),
                "Finish recruiting?", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, answers, answers[1]);
        if (answer == 0) onFinish.accept(session.buildRecruitsSaveData());
    }

    // ---- before signing day --------------------------------------------------------------

    /** The Recruiting screen for the rest of the year: who leaves and what next season's roster needs. */
    static JPanel preview(League league) {
        Team team = league.userTeam;
        JPanel needs = Hud.body(6);
        for (RosterOutlook.Need n : RosterOutlook.of(team)) {
            needs.add(Hud.line(Hud.fixed(Hud.text(n.position(), Hud.ROW, true, DesktopTheme.textPrimary()), 30),
                    Hud.muted(n.returning() + " back"),
                    Hud.figure(n.missing() > 0 ? "needs " + n.missing() : "Set",
                            n.missing() > 0 ? DesktopTheme.warningText() : DesktopTheme.textSecondary())));
        }
        JPanel money = Hud.body(8);
        money.add(Hud.stat("Budget as it stands", Hud.figure(DesktopRecruitingBudget.format(
                DesktopRecruitingBudget.forTeam(team, null)), DesktopTheme.successGreen())));
        money.add(Hud.stat("Players returning", Hud.figure(RosterOutlook.returning(team) + " of "
                + team.getAllPlayers().size(), DesktopTheme.textPrimary())));
        money.add(Hud.divided(Hud.wrapped("Your coach's recruiting skill, the NIL collective and open roster spots add to the "
                + "budget. Every school signs from one national pool, and rivals sign their share before your board opens.",
                380, DesktopTheme.textSecondary())));
        return Hud.screen("Recruiting", "The board opens after the season, once the transfer portal closes.", null,
                Hud.columns(List.of(Hud.card("Next season's roster", needs), Hud.card("Signing day", money))));
    }
}
