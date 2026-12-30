package desktop;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;

import simulation.BoxScoreView;
import simulation.CallSheet;
import simulation.DefenseCall;
import simulation.Game;
import simulation.OffenseCall;
import simulation.PlayRecord;
import simulation.Team;

/**
 * The user's game, one call at a time: the situation, the calls and what came of them. The week waits
 * behind it; closing it leaves the rest of the game to the staff.
 */
final class PlayCallWindow extends JDialog {

    private static final int FEED = 40;

    private final Game game;
    private final CallSheet sheet;
    private final JPanel top = new JPanel(new BorderLayout());
    private final Field field = new Field();
    private final CardLayout sides = new CardLayout();
    private final JPanel calls = new JPanel(sides);
    private final Map<OffenseCall, JButton> offense = new EnumMap<>(OffenseCall.class);
    private final Map<DefenseCall, JButton> defense = new EnumMap<>(DefenseCall.class);
    private final JPanel over = Hud.stack(12);
    private final JPanel feed = Hud.body(8);
    private final List<JComponent> lines = new ArrayList<>();
    private final JButton coach = new JButton("Coach's pick");
    private final JButton timeout = new JButton("Timeout");
    private final JButton drive = new JButton("Skip this drive");
    private final JButton end = new JButton("Skip to the end");
    private final JComboBox<CallSheet.Tempo> tempo = new JComboBox<>(CallSheet.Tempo.values());
    private final JCheckBox staffDefense = new JCheckBox("Staff calls the defense");
    private boolean skipping;

    PlayCallWindow(Window owner, Game game) {
        super(owner, game.awayTeam.getName() + " at " + game.homeTeam.getName(), ModalityType.APPLICATION_MODAL);
        this.game = game;
        this.sheet = game.callSheet();
        DesktopTheme.styleDialogContentPane(getContentPane());
        DesktopTheme.applyWindowIcon(this);
        setContentPane(content());
        getRootPane().setDefaultButton(coach);
        for (PlayRecord p : game.takePlays()) tell(p);
        sheet.advance();
        refresh();
        setSize(1120, 800);
        setMinimumSize(new Dimension(980, 700));
        setLocationRelativeTo(owner);
    }

    /** Whether the rest is being played without the user, so nothing should stop to ask. */
    boolean isSkipping() {
        return skipping || !isVisible();
    }

    private JPanel content() {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(DesktopTheme.windowBackground());
        root.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        top.setOpaque(false);
        root.add(top, BorderLayout.NORTH);

        calls.setOpaque(false);
        calls.add(offenseCalls(), "offense");
        calls.add(defenseCalls(), "defense");
        calls.add(over, "over");
        CustomCardPanel plays = Hud.card("Play by play", new JPanel(new BorderLayout()));
        plays.getContentArea().removeAll();
        javax.swing.JScrollPane scroll = Hud.scroll(feed);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        plays.getContentArea().add(scroll, BorderLayout.CENTER);
        plays.setPreferredSize(new Dimension(410, 100));
        JPanel middle = new JPanel(new BorderLayout(12, 0));
        middle.setOpaque(false);
        middle.add(calls, BorderLayout.CENTER);
        middle.add(plays, BorderLayout.EAST);
        root.add(middle, BorderLayout.CENTER);
        root.add(footer(), BorderLayout.SOUTH);
        return root;
    }

    private JPanel offenseCalls() {
        JPanel runs = Hud.stack(6);
        JPanel passes = Hud.stack(6);
        JPanel special = new JPanel(new GridLayout(1, 3, 8, 0));
        special.setOpaque(false);
        for (OffenseCall c : OffenseCall.values()) {
            JButton b = callButton(() -> {
                sheet.call(c);
                snap();
            });
            offense.put(c, b);
            (c.isRun() ? runs : c.isPass() ? passes : special).add(b);
        }
        JPanel both = new JPanel(new GridLayout(1, 2, 12, 0));
        both.setOpaque(false);
        both.add(Hud.card("Run", runs));
        both.add(Hud.card("Pass", passes));
        JPanel all = Hud.stack(12);
        all.add(both);
        all.add(special);
        return all;
    }

    private JPanel defenseCalls() {
        JPanel grid = new JPanel(new GridLayout(0, 2, 8, 8));
        grid.setOpaque(false);
        for (DefenseCall c : DefenseCall.values()) {
            JButton b = callButton(() -> {
                sheet.call(c);
                snap();
            });
            defense.put(c, b);
            grid.add(b);
        }
        JPanel all = Hud.stack(12);
        all.add(Hud.card("Defense", grid));
        return all;
    }

    private static JButton callButton(Runnable action) {
        JButton b = new JButton();
        DesktopTheme.styleHudQuickButton(b, false);
        b.setFont(DesktopTheme.font(java.awt.Font.PLAIN, 12));
        b.setHorizontalAlignment(JButton.LEFT);
        b.setPreferredSize(new Dimension(100, 56));
        b.addActionListener(e -> action.run());
        return b;
    }

    private JPanel footer() {
        DesktopTheme.stylePrimaryButton(coach);
        coach.setToolTipText("The staff calls this one (Enter)");
        coach.addActionListener(e -> {
            if (!game.isUnderway()) dispose();
            else {
                sheet.call((OffenseCall) null);
                snap();
            }
        });
        DesktopTheme.styleHudQuickButton(timeout, false);
        timeout.addActionListener(e -> {
            sheet.timeout();
            refresh();
        });
        DesktopTheme.styleHudQuickButton(drive, false);
        drive.setToolTipText("The staff calls the plays until the ball changes hands");
        drive.addActionListener(e -> {
            boolean mine = sheet.onOffense();
            leaveToStaff(() -> sheet.onOffense() == mine);
        });
        DesktopTheme.styleHudQuickButton(end, false);
        end.setToolTipText("The staff finishes the game");
        end.addActionListener(e -> {
            skipping = true;
            leaveToStaff(() -> true);
        });
        DesktopTheme.styleFormControl(tempo);
        tempo.getAccessibleContext().setAccessibleName("Tempo");
        tempo.setToolTipText("How fast your offense gets to the next snap");
        tempo.addActionListener(e -> sheet.setTempo((CallSheet.Tempo) tempo.getSelectedItem()));
        staffDefense.setOpaque(false);
        staffDefense.setForeground(DesktopTheme.textPrimary());
        staffDefense.setFont(DesktopTheme.font(java.awt.Font.PLAIN, 12));
        staffDefense.addActionListener(e -> {
            if (staffDefense.isSelected() && !sheet.onOffense()) leaveToStaff(() -> !sheet.onOffense());
        });

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(timeout);
        left.add(Hud.muted("Tempo"));
        left.add(tempo);
        left.add(staffDefense);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(end);
        right.add(drive);
        right.add(coach);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(left, BorderLayout.WEST);
        footer.add(right, BorderLayout.EAST);
        return footer;
    }

    /** Runs the snap just called, and the other side's plays when the staff has the defense. */
    private void snap() {
        play();
        if (staffDefense.isSelected() && !sheet.onOffense()) leaveToStaff(() -> !sheet.onOffense());
        else refresh();
    }

    private void leaveToStaff(BooleanSupplier until) {
        while (game.isUnderway() && until.getAsBoolean()) {
            sheet.call((OffenseCall) null);
            play();
        }
        refresh();
    }

    private void play() {
        game.playNext();
        sheet.advance();
        for (PlayRecord p : game.takePlays()) tell(p);
    }

    /** Puts a play on top of the list. */
    private void tell(PlayRecord p) {
        boolean mine = p.homeBall() == (sheet.team() == game.homeTeam);
        JPanel row = Hud.stack(2);
        String where = sheet.situation(p);
        row.add(Hud.muted((p.homeBall() ? game.homeTeam : game.awayTeam).getAbbr() + "  " + p.clock() + (where.isEmpty() ? "" : "  " + where)));
        boolean score = p.touchdown() || p.result() == PlayRecord.Result.SAFETY
                || p.kind() == PlayRecord.Kind.FIELD_GOAL && p.result() == PlayRecord.Result.GOOD;
        row.add(Hud.wrapped(CallSheet.story(p), 280, score ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()));
        String verdict = sheet.verdict(p);
        if (!verdict.isEmpty()) {
            boolean good = mine ? p.edge() >= 1 : p.edge() <= -1;
            row.add(Hud.wrapped(verdict, 280, good ? DesktopTheme.successGreen() : DesktopTheme.textSecondary()));
        }
        if (!lines.isEmpty()) Hud.divided(lines.get(0));
        lines.add(0, row);
        if (lines.size() > FEED) lines.remove(lines.size() - 1);
    }

    private void refresh() {
        boolean on = game.isUnderway();
        boolean mine = on && sheet.onOffense();
        String note = !on ? "Final" : (mine ? "Your ball" : sheet.team() == game.homeTeam ? game.awayTeam.getAbbr() + " ball" : game.homeTeam.getAbbr() + " ball")
                + "   \u00b7   " + sheet.clock() + "   \u00b7   " + sheet.situation() + "   \u00b7   Timeouts: " + sheet.timeouts();
        JPanel head = Hud.stack(8);
        head.add(MatchCards.header(game, HomeCards.record(game.awayTeam), HomeCards.record(game.homeTeam),
                game.awayScore + "  \u2013  " + game.homeScore, note));
        head.add(field);
        top.removeAll();
        top.add(Hud.card(on ? "Your call" : "Final", head));
        field.repaint();

        offense.forEach((c, b) -> show(b, c.label(), c.hint(), mine ? sheet.note(c) : "", mine && sheet.problem(c) == null));
        defense.forEach((c, b) -> show(b, c.label(), c.hint(), on && !mine ? sheet.note(c) : "", true));
        sides.show(calls, !on ? "over" : mine ? "offense" : "defense");

        if (!on && over.getComponentCount() == 0) {
            BoxScoreView box = new BoxScoreView(game);
            over.add(Hud.card("Team stats", MatchCards.compare(box.teams())));
            over.add(Hud.card("Leaders", MatchCards.compare(box.leaders())));
        }

        String noTimeout = on ? sheet.timeoutProblem() : "The game is over";
        timeout.setEnabled(noTimeout == null);
        timeout.setToolTipText(noTimeout == null ? "Stop the clock. Your staff also calls them late in a half" : noTimeout);
        drive.setVisible(on);
        end.setVisible(on);
        tempo.setEnabled(on);
        staffDefense.setEnabled(on);
        coach.setText(on ? "Coach's pick" : "Done");

        feed.removeAll();
        for (JComponent line : lines) feed.add(line);
        javax.swing.SwingUtilities.invokeLater(() -> feed.scrollRectToVisible(new java.awt.Rectangle(0, 0, 1, 1)));
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    private static void show(JButton b, String name, String hint, String note, boolean enabled) {
        // A call that cannot be made says why in place of what it does.
        b.setText("<html><b>" + name + "</b>" + (note.isEmpty() || !enabled ? "" : " &nbsp;<i>" + note + "</i>")
                + "<br>" + (enabled ? hint : note) + "</html>");
        b.getAccessibleContext().setAccessibleName(name + (note.isEmpty() ? "" : ", " + note));
        b.getAccessibleContext().setAccessibleDescription(hint);
        b.setEnabled(enabled);
    }

    /** The field from above: where the ball is, which way it goes and the line to gain. */
    private final class Field extends JComponent {

        Field() {
            setPreferredSize(new Dimension(400, 46));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Hud.smooth(g);
            int w = getWidth();
            int h = getHeight() - 4;
            double yard = w / 120.0;
            g2.setColor(new Color(0x2E6B3A));
            g2.fillRoundRect(0, 0, w, h, 8, 8);
            // The away side is on the left, as on the scoreboard.
            endZone(g2, game.awayTeam, 0, yard, h);
            endZone(g2, game.homeTeam, 110, yard, h);
            g2.setFont(DesktopTheme.font(java.awt.Font.BOLD, 11));
            for (int y = 0; y <= 100; y += 10) {
                int x = (int) Math.round((10 + y) * yard);
                g2.setColor(new Color(255, 255, 255, 110));
                g2.drawLine(x, 0, x, h);
                if (y > 0 && y < 100) {
                    String n = String.valueOf(Math.min(y, 100 - y));
                    g2.setColor(new Color(255, 255, 255, 190));
                    g2.drawString(n, x - g2.getFontMetrics().stringWidth(n) / 2, h - 5);
                }
            }
            if (game.isUnderway()) {
                boolean home = sheet.homeBall();
                g2.setColor(new Color(0xFFD54A));
                g2.fillRect((int) Math.round((110 - sheet.lineToGain()) * yard) - 1, 0, 3, h);
                int x = (int) Math.round((110 - sheet.ballOn()) * yard);
                int way = home ? -1 : 1;
                g2.setColor(Color.WHITE);
                g2.fillPolygon(new int[]{x, x - way * 10, x - way * 10}, new int[]{h / 2 - 6, h / 2 - 13, h / 2 + 1}, 3);
            }
            g2.dispose();
        }

        private void endZone(Graphics2D g2, Team team, int from, double yard, int h) {
            int x = (int) Math.round(from * yard);
            int width = (int) Math.round(10 * yard);
            g2.setColor(new Color(0x1F4A28));
            g2.fillRoundRect(x, 0, width, h, 8, 8);
            g2.setFont(DesktopTheme.font(java.awt.Font.BOLD, 13));
            g2.setColor(Color.WHITE);
            String abbr = team.getAbbr();
            g2.drawString(abbr, x + (width - g2.getFontMetrics().stringWidth(abbr)) / 2, h / 2 + 5);
        }
    }
}
