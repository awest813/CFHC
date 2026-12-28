package desktop;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

import positions.Player;
import simulation.Injuries;
import simulation.InjuryReportView;
import simulation.Team;

/** The user's injury report, where hurt players are asked to play or told to sit. */
public final class InjuryReportDialog extends JDialog {

    private static final String[] COLUMNS = {"Pos", "Name", "OVR", "Injury", "Status", "Plays At", "Risk"};

    private final InjuryReportView view;
    private List<Player> shown = new ArrayList<>();

    public InjuryReportDialog(JFrame owner, Team team, Runnable onChange) {
        super(owner, "Injury Report", true);
        view = new InjuryReportView(team);
        setSize(860, 520);
        setLayout(new BorderLayout());
        DesktopTheme.styleDialogContentPane(getContentPane());
        DesktopTheme.applyWindowIcon(this);

        JLabel summary = new JLabel();
        summary.setFont(new Font("SansSerif", Font.BOLD, 14));
        summary.setForeground(DesktopTheme.textPrimary());
        summary.setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));
        add(summary, BorderLayout.NORTH);

        DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
            @Override public Class<?> getColumnClass(int col) { return col == 2 ? Integer.class : String.class; }
        };
        JTable table = new JTable(model);
        table.setRowHeight(35);
        table.setFillsViewportHeight(true);
        table.setBackground(DesktopTheme.windowBackground());
        table.setForeground(DesktopTheme.textPrimary());
        table.setGridColor(DesktopTheme.borderSubtle());
        table.setShowVerticalLines(false);
        table.setSelectionBackground(DesktopTheme.selectionAccent());
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getAccessibleContext().setAccessibleName("Injured players");
        StripedRowRenderer.install(table);
        DesktopTheme.installBroadcastHeader(table);
        DesktopTheme.compactColumn(table, 0, 56);
        DesktopTheme.compactColumn(table, 2, 64);
        DesktopTheme.compactColumn(table, 5, 84);
        DesktopTheme.compactColumn(table, 6, 64);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(DesktopTheme.windowBackground());
        add(scroll, BorderLayout.CENTER);

        String hint = "Players close to healthy can play hurt. Select one to decide.";
        JLabel note = new JLabel(hint);
        note.setFont(new Font("SansSerif", Font.ITALIC, 12));
        note.setForeground(DesktopTheme.textSecondary());
        note.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 0));

        JButton act = DesktopTheme.createGlassButton("PLAY HIM HURT", DesktopTheme.emerald());
        act.setEnabled(false);
        JButton close = DesktopTheme.createGlassButton("CLOSE", DesktopTheme.accentBlue());
        DesktopTheme.installDialogKeys(this, close);
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 16));
        buttons.setOpaque(false);
        buttons.add(act);
        buttons.add(close);
        JPanel south = new JPanel(new BorderLayout());
        south.setBackground(DesktopTheme.tableBase());
        south.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, DesktopTheme.borderSubtle()));
        south.setPreferredSize(new Dimension(0, 72));
        south.add(note, BorderLayout.CENTER);
        south.add(buttons, BorderLayout.EAST);
        add(south, BorderLayout.SOUTH);

        Runnable refresh = () -> {
            shown = view.players();
            model.setRowCount(0);
            for (Player p : shown) {
                boolean can = Injuries.canPlayHurt(p);
                model.addRow(new Object[]{p.position, p.name, p.ratOvr, InjuryReportView.injury(p),
                        InjuryReportView.status(p), can ? Injuries.ratingHurt(p) + " OVR" : "",
                        can ? InjuryReportView.riskPercent(p) + "%" : ""});
            }
            summary.setText(view.summary());
        };
        Runnable selected = () -> {
            int row = table.getSelectedRow();
            Player p = row < 0 || row >= shown.size() ? null : shown.get(row);
            String action = p == null ? null : view.action(p);
            act.setEnabled(action != null);
            act.setText(action == null ? "PLAY HIM HURT" : action.toUpperCase(Locale.ROOT));
            note.setText(p == null ? hint : view.note(p));
        };
        act.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0 || row >= shown.size()) return;
            view.toggle(shown.get(row));
            if (onChange != null) onChange.run();
            refresh.run();
            table.setRowSelectionInterval(row, row);
            selected.run();
        });
        table.getSelectionModel().addListSelectionListener(e -> selected.run());
        refresh.run();
    }

    public static void show(JFrame owner, Team team, Runnable onChange) {
        if (team == null) return;
        InjuryReportDialog dlg = new InjuryReportDialog(owner, team, onChange);
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
    }
}
