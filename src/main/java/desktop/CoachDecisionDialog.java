package desktop;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.KeyStroke;

import simulation.Game;
import simulation.GameCoachListener;
import simulation.GameCoachPlan;
import simulation.GameCoachPlan.FourthDownCall;
import simulation.GameCoachPlan.HalftimeFocus;
import simulation.MatchupView;
import simulation.SchemeRoom;
import simulation.Team;

/**
 * Coaching a game as it is played: one dialog before kickoff, at the half and before the fourth quarter.
 * The simulation waits for the answer; no answer leaves the calls to the staff.
 */
final class CoachDecisionDialog {

    private CoachDecisionDialog() {
    }

    /** A dialog's content and the plan its controls fill in. */
    record Form(JPanel page, GameCoachPlan plan) {
    }

    static GameCoachPlan show(java.awt.Window owner, Game game, GameCoachListener.Checkpoint checkpoint) {
        Form form = form(game, checkpoint);
        JButton staff = new JButton("Leave it to the staff");
        DesktopTheme.styleSecondaryButton(staff);
        JButton go = new JButton(switch (checkpoint) {
            case PREGAME -> "Kick off";
            case HALFTIME -> "Start the second half";
            case CRUNCH_TIME -> "Start the fourth quarter";
        });
        DesktopTheme.stylePrimaryButton(go);
        JDialog d = Hud.dialog(owner, title(checkpoint), form.page(), 640, 760, staff, go);
        boolean[] coached = {false};
        staff.addActionListener(e -> d.dispose());
        go.addActionListener(e -> {
            coached[0] = true;
            d.dispose();
        });
        d.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "staff");
        d.getRootPane().getActionMap().put("staff", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                d.dispose();
            }
        });
        d.setVisible(true);
        return coached[0] ? form.plan() : null;
    }

    private static String title(GameCoachListener.Checkpoint checkpoint) {
        return switch (checkpoint) {
            case PREGAME -> "Before kickoff";
            case HALFTIME -> "Halftime";
            case CRUNCH_TIME -> "Fourth quarter";
        };
    }

    static Form form(Game game, GameCoachListener.Checkpoint checkpoint) {
        GameCoachPlan plan = new GameCoachPlan();
        boolean home = game.homeTeam.isUserControlled();
        Team user = home ? game.homeTeam : game.awayTeam;
        MatchupView matchup = new MatchupView(game, user);
        JPanel page = Hud.page();
        boolean pregame = checkpoint == GameCoachListener.Checkpoint.PREGAME;
        page.add(Hud.card(title(checkpoint), pregame
                ? MatchCards.header(game, 100 - matchup.homeChance() + "% to win", matchup.homeChance() + "% to win",
                        game.isNeutralSite() ? "v" : "at", matchup.note())
                : MatchCards.header(game, HomeCards.record(game.awayTeam), HomeCards.record(game.homeTeam),
                        game.awayScore + "  \u2013  " + game.homeScore, situation(game, home))));

        switch (checkpoint) {
            case PREGAME -> {
                page.add(Hud.card("What your staff sees", MatchCards.list(matchup.advice(), 420)));
                page.add(schemes(game, user, plan));
                page.add(Hud.card("Fourth downs", choices(List.of(
                        new String[]{"Usual calls", "Go for it when the odds favor it"},
                        new String[]{"Go for it more", "Gamble in more spots"},
                        new String[]{"Go for it less", "Punt and kick more often"}),
                        i -> plan.fourthDownBias = i == 1 ? 1 : i == 2 ? -1 : 0)));
            }
            case HALFTIME -> {
                HalftimeFocus[] focus = {HalftimeFocus.NONE, HalftimeFocus.AGGRESSIVE, HalftimeFocus.CONSERVATIVE};
                page.add(Hud.card("Second half", choices(List.of(
                        new String[]{"Keep to the game plan", "The staff calls it as in the first half"},
                        new String[]{"Attack", "More passes and deep shots, no huddle, more interceptions"},
                        new String[]{"Control the ball", "More runs, a slower clock, fewer turnovers"}), i -> plan.halftimeFocus = focus[i])));
                page.add(schemes(game, user, plan));
            }
            case CRUNCH_TIME -> {
                FourthDownCall[] calls = {FourthDownCall.AUTO, FourthDownCall.GO_FOR_IT, FourthDownCall.FIELD_GOAL, FourthDownCall.PUNT};
                page.add(Hud.card("Fourth downs", choices(List.of(
                        new String[]{"The staff decides", "By score, distance and clock"},
                        new String[]{"Go for it", "Every fourth down from here"},
                        new String[]{"Kick field goals", "Take the points past midfield"},
                        new String[]{"Punt", "Pin them deep from your side of the field"}), i -> plan.crunchFourthDownCall = calls[i])));
            }
        }
        return new Form(page, plan);
    }

    private static String situation(Game game, boolean home) {
        int margin = home ? game.homeScore - game.awayScore : game.awayScore - game.homeScore;
        return margin == 0 ? "Tied" : (margin > 0 ? "You lead by " : "You trail by ") + Math.abs(margin);
    }

    private static CustomCardPanel schemes(Game game, Team user, GameCoachPlan plan) {
        SchemeRoom room = new SchemeRoom(user, game.homeTeam == user ? game.awayTeam : game.homeTeam);
        JPanel body = Hud.body(8);
        for (boolean offense : new boolean[]{true, false}) {
            JComboBox<String> box = new JComboBox<>(schemeNames(room, offense));
            DesktopTheme.styleFormControl(box);
            box.getAccessibleContext().setAccessibleName(offense ? "Offense" : "Defense");
            box.addActionListener(e -> {
                int scheme = box.getSelectedIndex() - 1; // the first entry keeps the current one
                if (offense) plan.offScheme = scheme;
                else plan.defScheme = scheme;
            });
            body.add(Hud.line(Hud.fixed(Hud.muted(offense ? "Offense" : "Defense"), 70), box, null));
        }
        body.add(Hud.wrapped("Points are how far a scheme should move the final score your way. A change is for this game only.", 390, DesktopTheme.textSecondary()));
        return Hud.card("Schemes", body);
    }

    /** "Keep Air Raid, +1.0 pts", then every scheme in order: entry i + 1 is scheme i. */
    static String[] schemeNames(SchemeRoom room, boolean offense) {
        List<String> names = new ArrayList<>();
        for (SchemeRoom.Option o : room.options(offense)) {
            String line = o.name() + ", " + o.worthText() + ", " + o.verdict().toLowerCase(java.util.Locale.ROOT)
                    + (o.pick() ? " (staff pick)" : "");
            names.add(line);
            if (o.current()) names.add(0, "Keep " + line);
        }
        return names.toArray(new String[0]);
    }

    /** Radio buttons, each with what it does; the first is on. */
    private static JPanel choices(List<String[]> options, Consumer<Integer> chosen) {
        JPanel body = Hud.body(6);
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < options.size(); i++) {
            int index = i;
            JRadioButton button = new JRadioButton(options.get(i)[0], i == 0);
            button.setOpaque(false);
            button.setFont(DesktopTheme.font(java.awt.Font.BOLD, Hud.ROW));
            button.setForeground(DesktopTheme.textPrimary());
            button.getAccessibleContext().setAccessibleDescription(options.get(i)[1]);
            button.addActionListener(e -> chosen.accept(index));
            group.add(button);
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            button.setPreferredSize(new java.awt.Dimension(180, button.getPreferredSize().height));
            row.add(button, BorderLayout.WEST);
            row.add(Hud.muted(options.get(i)[1]), BorderLayout.CENTER);
            body.add(row);
        }
        return body;
    }
}
