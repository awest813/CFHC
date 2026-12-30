package desktop;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.SecondaryLoop;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;

import desktop.scene.Choreographer;
import desktop.scene.PlayScene;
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
    private static final String DOT = "   \u00b7   ";
    private static final String KEY_WATCH = "watchPlays";

    /** How plays are shown from above. */
    private enum Watch {
        NORMAL("Normal speed", 1), FAST("Fast", 2.5), OFF("Don't show", 1);

        private final String label;
        private final double speed;

        Watch(String label, double speed) {
            this.label = label;
            this.speed = speed;
        }

        @Override
        public String toString() {
            return label;
        }
    }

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
    private final JComboBox<Watch> watch = new JComboBox<>(Watch.values());
    private final JButton replay = new JButton("Replay");
    private final PlayFieldView view;
    /** Plays waiting to be shown, and what happens once they have been. */
    private final Deque<PlayRecord> waiting = new ArrayDeque<>();
    private Runnable shown;
    private PlayRecord showing;
    private boolean told;
    private boolean replaying;
    /** Everything since the last call, for a replay, and where its first ball was spotted. */
    private final List<PlayRecord> latest = new ArrayList<>();
    private double latestY = PlayScene.WIDTH / 2;
    private double spotY = latestY;
    /** The score as far as the user has seen. */
    private int homeScore;
    private int awayScore;
    private String homeRecord;
    private String awayRecord;
    /** When the last show ended. */
    private long showEnded = System.nanoTime() - 1_000_000_000L;
    private boolean skipping;
    private boolean skipDrive;

    PlayCallWindow(Window owner, Game game) {
        super(owner, game.awayTeam.getName() + " at " + game.homeTeam.getName(), ModalityType.APPLICATION_MODAL);
        this.game = game;
        this.sheet = game.callSheet();
        this.view = new PlayFieldView(game);
        DesktopTheme.styleDialogContentPane(getContentPane());
        DesktopTheme.applyWindowIcon(this);
        setContentPane(content());
        getRootPane().setDefaultButton(coach);
        sheet.advance();
        List<PlayRecord> opening = game.takePlays();
        refresh();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                show(opening, PlayCallWindow.this::proceed);
            }
        });
        java.awt.Rectangle screen = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1120, screen.width), Math.min(800, screen.height));
        setMinimumSize(new Dimension(Math.min(980, screen.width), Math.min(700, screen.height)));
        setLocationRelativeTo(owner);
    }

    /** Whether the rest is being played without the user, so nothing should stop to ask. */
    boolean isSkipping() {
        return skipping || !isVisible();
    }

    /** Shows what has happened so far, before a question that comes in the middle of a snap. */
    void catchUp() {
        SecondaryLoop loop = getToolkit().getSystemEventQueue().createSecondaryLoop();
        boolean[] over = {false};
        show(game.takePlays(), () -> {
            over[0] = true;
            loop.exit();
        });
        if (!over[0]) loop.enter();
    }

    @Override
    public void dispose() {
        view.stop();
        super.dispose();
        waiting.clear();
        showing = null;
        Runnable after = shown;
        shown = null;
        // Lets a question waiting for its play go on; the rest has nobody left to see it.
        if (after != null) after.run();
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
        calls.add(watching(), "watch");
        CustomCardPanel plays = Hud.card("Play by play", new JPanel(new BorderLayout()));
        plays.getContentArea().removeAll();
        javax.swing.JScrollPane scroll = Hud.scroll(feed);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        if (scroll.getViewport().getView() instanceof JComponent inner) inner.setOpaque(false);
        plays.getContentArea().add(scroll, BorderLayout.CENTER);
        plays.getContentArea().add(watchBar(), BorderLayout.SOUTH);
        plays.setPreferredSize(new Dimension(410, 100));
        JPanel middle = new JPanel(new BorderLayout(12, 0));
        middle.setOpaque(false);
        middle.add(calls, BorderLayout.CENTER);
        middle.add(plays, BorderLayout.EAST);
        root.add(middle, BorderLayout.CENTER);
        root.add(footer(), BorderLayout.SOUTH);
        return root;
    }

    private JComponent watching() {
        view.onFrame(() -> {
            if (!told && view.time() >= view.whistle()) reveal();
        });
        view.setToolTipText("Click to go on");
        view.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                view.finish();
            }
        });
        return view;
    }

    private JPanel watchBar() {
        DesktopTheme.styleFormControl(watch);
        watch.getAccessibleContext().setAccessibleName("Show plays");
        watch.setToolTipText("How fast plays are shown from above");
        String saved = preferences().get(KEY_WATCH, Watch.NORMAL.name());
        for (Watch w : Watch.values()) if (w.name().equals(saved)) watch.setSelectedItem(w);
        watch.addActionListener(e -> {
            preferences().put(KEY_WATCH, speed().name());
            if (speed() == Watch.OFF) skipShow();
            else view.setSpeed(speed().speed);
        });
        DesktopTheme.styleHudQuickButton(replay, false);
        replay.setToolTipText("Shows the last play again");
        replay.addActionListener(e -> {
            replaying = true;
            spotY = latestY;
            waiting.addAll(latest);
            shown = this::proceed;
            next();
        });
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        bar.add(Hud.muted("Show plays"));
        bar.add(watch);
        bar.add(replay);
        return bar;
    }

    private static Preferences preferences() {
        return Preferences.userRoot().node(DesktopTheme.PREF_NODE);
    }

    private Watch speed() {
        return (Watch) watch.getSelectedItem();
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

    private JButton callButton(Runnable action) {
        JButton b = new JButton();
        DesktopTheme.styleHudQuickButton(b, false);
        b.setFont(DesktopTheme.font(java.awt.Font.PLAIN, 12));
        b.setHorizontalAlignment(JButton.LEFT);
        b.setPreferredSize(new Dimension(100, 44));
        b.addActionListener(e -> {
            if (!justShown()) action.run();
        });
        return b;
    }

    private JPanel footer() {
        DesktopTheme.stylePrimaryButton(coach);
        coach.addActionListener(e -> {
            if (showing != null) view.finish();
            else if (justShown()) return;
            else if (!game.isUnderway()) dispose();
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
            // A play on show may have ended its drive already.
            PlayRecord last = latest.isEmpty() ? null : latest.get(latest.size() - 1);
            skipDrive = showing == null || last.down() == 0 || last.homeBall() == sheet.homeBall();
            if (showing != null) skipShow();
            else proceed();
        });
        DesktopTheme.styleHudQuickButton(end, false);
        end.setToolTipText("The staff finishes the game");
        end.addActionListener(e -> {
            skipping = true;
            if (showing != null) skipShow();
            else proceed();
        });
        DesktopTheme.styleFormControl(tempo);
        tempo.getAccessibleContext().setAccessibleName("Tempo");
        tempo.setToolTipText("How fast your offense gets to the next snap");
        tempo.addActionListener(e -> sheet.setTempo((CallSheet.Tempo) tempo.getSelectedItem()));
        staffDefense.setOpaque(false);
        staffDefense.setForeground(DesktopTheme.textPrimary());
        staffDefense.setFont(DesktopTheme.font(java.awt.Font.PLAIN, 12));
        staffDefense.addActionListener(e -> {
            if (showing == null) proceed();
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

    /** Runs the snap just called and shows it. */
    private void snap() {
        latest.clear();
        latestY = spotY;
        show(play(), this::proceed);
    }

    /** What comes after a play: the staff's plays when it has been left some, or the user's next call. */
    private void proceed() {
        if (skipDrive && !skipping) {
            boolean mine = sheet.onOffense();
            leaveToStaff(() -> sheet.onOffense() == mine);
            skipDrive = false;
        }
        if (skipping) leaveToStaff(() -> true); // also when asked for during that drive
        if (game.isUnderway() && staffDefense.isSelected() && !sheet.onOffense()) {
            sheet.call((DefenseCall) null);
            snap();
        } else {
            refresh();
        }
    }

    /** Plays on without showing it. */
    private void leaveToStaff(BooleanSupplier until) {
        while (game.isUnderway() && until.getAsBoolean()) {
            sheet.call((OffenseCall) null);
            latest.clear();
            latestY = spotY;
            for (PlayRecord p : play()) {
                latest.add(p);
                tell(p);
            }
        }
    }

    private List<PlayRecord> play() {
        game.playNext();
        sheet.advance();
        return game.takePlays();
    }

    // Showing plays -------------------------------------------------------------------------------

    /** Shows the plays one after another, or just tells of them, and goes on with {@code after}. */
    private void show(List<PlayRecord> plays, Runnable after) {
        latest.addAll(plays);
        if (speed() == Watch.OFF || isSkipping()) {
            for (PlayRecord p : plays) tell(p);
            after.run();
            return;
        }
        waiting.addAll(plays);
        shown = after;
        next();
    }

    private void next() {
        showing = waiting.poll();
        if (showing == null) {
            replaying = false;
            showEnded = System.nanoTime();
            Runnable after = shown;
            shown = null;
            if (after != null) after.run();
            return;
        }
        PlayScene scene = Choreographer.stage(showing, spotY);
        spotY = scene.nextY();
        told = replaying;
        refresh();
        coach.requestFocusInWindow();
        view.play(scene, speed().speed, () -> {
            if (!told) reveal();
            next();
        });
    }

    /** A second click on "Next" or on the field must not make a call. */
    private boolean justShown() {
        return System.nanoTime() - showEnded < 400_000_000L;
    }

    /** The whistle: now the user may know. */
    private void reveal() {
        told = true;
        tell(showing);
        refresh();
    }

    /** Goes straight to the end of everything waiting to be shown. */
    private void skipShow() {
        if (showing == null) return;
        view.stop();
        if (!told) tell(showing);
        for (PlayRecord p : waiting) if (!replaying) tell(p);
        waiting.clear();
        next();
    }

    /** Puts a play on top of the list. */
    private void tell(PlayRecord p) {
        homeScore = p.homeScore();
        awayScore = p.awayScore();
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
        boolean watched = showing != null;
        boolean on = watched || game.isUnderway();
        boolean home = watched ? showing.homeBall() : sheet.homeBall();
        boolean mine = on && home == (sheet.team() == game.homeTeam);
        if (!watched) {
            homeScore = game.homeScore;
            awayScore = game.awayScore;
            homeRecord = HomeCards.record(game.homeTeam);
            awayRecord = HomeCards.record(game.awayTeam);
        }
        String note = "Final";
        if (on) {
            boolean kickoff = watched && switch (showing.kind()) {
                case KICKOFF, FREE_KICK, ONSIDE_KICK -> true;
                default -> false;
            };
            note = (mine ? "Your" : (home ? game.homeTeam : game.awayTeam).getAbbr()) + (kickoff ? " kick" : " ball");
            String where = watched ? sheet.situation(showing) : sheet.situation();
            note += DOT + (watched ? showing.clock() : sheet.clock()) + (where.isEmpty() ? "" : DOT + where)
                    + (watched ? "" : DOT + "Timeouts: " + sheet.timeouts());
        }
        JPanel head = Hud.stack(8);
        head.add(MatchCards.header(game, awayRecord, homeRecord,
                awayScore + "  \u2013  " + homeScore, note));
        head.add(field);
        top.removeAll();
        top.add(Hud.card(replaying ? "Replay" : watched ? "On the field" : on ? "Your call" : "Final", head));
        field.repaint();

        if (!watched) {
            offense.forEach((c, b) -> show(b, c.label(), c.hint(), mine ? sheet.note(c) : "", mine && sheet.problem(c) == null));
            defense.forEach((c, b) -> show(b, c.label(), c.hint(), on && !mine ? sheet.note(c) : "", true));
        }
        sides.show(calls, watched ? "watch" : !on ? "over" : mine ? "offense" : "defense");

        if (!on && over.getComponentCount() == 0) {
            BoxScoreView box = new BoxScoreView(game);
            over.add(Hud.card("Team stats", MatchCards.compare(box.teams())));
            over.add(Hud.card("Leaders", MatchCards.compare(box.leaders())));
        }

        String noTimeout = watched ? "Wait for the play to end" : on ? sheet.timeoutProblem() : "The game is over";
        timeout.setEnabled(noTimeout == null);
        timeout.setToolTipText(noTimeout == null ? "Stop the clock. Your staff also calls them late in a half" : noTimeout);
        drive.setVisible(on);
        end.setVisible(on);
        tempo.setEnabled(on);
        staffDefense.setEnabled(on);
        coach.setText(watched ? "Next" : on ? "Coach's pick" : "Done");
        coach.setToolTipText(watched ? "Goes to the end of this play (Enter)" : on ? "The staff calls this one (Enter)" : null);
        replay.setEnabled(!watched && !latest.isEmpty());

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
            PlayRecord p = showing;
            if (p != null || game.isUnderway()) {
                boolean home = p != null ? p.homeBall() : sheet.homeBall();
                double gain = p == null ? 100 - sheet.lineToGain() : PlayScene.fieldX(p, Math.min(100, p.ballSpot() + p.toGo()));
                double ball = p == null ? 100 - sheet.ballOn() : PlayScene.fieldX(p, p.ballSpot());
                if (p == null || p.down() > 0) {
                    g2.setColor(PlayFieldView.TO_GAIN);
                    g2.fillRect((int) Math.round((10 + gain) * yard) - 1, 0, 3, h);
                }
                int x = (int) Math.round((10 + ball) * yard);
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
