package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import positions.Player;
import simulation.DepthChart;
import simulation.Redshirts;
import simulation.Team;
import ui.LineList.Line;

/** The user's depth chart, a page for each position, and who redshirts ({@link DepthChart}, {@link Redshirts}). */
final class DepthChartDialogController {

    private DepthChartDialogController() {
    }

    static void showDepthChart(MainActivity activity, Team team) {
        LinesDialog dialog = new LinesDialog(activity, activity.getString(R.string.lineup_title))
                .subtitle(activity.getString(R.string.lineup_hint))
                .onClose(activity::updateCurrTeam);
        List<DepthChart.Unit> units = DepthChart.of(team);
        for (int i = 0; i < units.size(); i++) {
            int index = i;
            dialog.page(units.get(i).title(), () -> depth(activity, team, DepthChart.of(team).get(index)));
        }
        dialog.show();
    }

    private static List<Line> depth(MainActivity activity, Team team, DepthChart.Unit unit) {
        List<Line> lines = new ArrayList<>();
        Line head = Line.header(unit.summary());
        lines.add(unit.ordered() ? head.withButton(activity.getString(R.string.lineup_sort),
                () -> DepthChart.reset(team, unit.position())) : head);
        for (DepthChart.Slot slot : unit.slots()) {
            Player p = slot.player();
            Line line = new Line(slot.lead(), p.name, slot.detail(), String.valueOf(p.ratOvr),
                    slot.role() == DepthChart.Role.STARTER, false, () -> open(activity, team, p));
            lines.add(DepthChart.canMoveUp(team, p)
                    ? line.withButton(activity.getString(R.string.lineup_up), () -> DepthChart.moveUp(team, p)) : line);
        }
        return lines;
    }

    static void showRedshirt(MainActivity activity, Team team) {
        new LinesDialog(activity, activity.getString(R.string.redshirt_title))
                .subtitle(activity.getString(R.string.redshirt_hint))
                .onClose(activity::updateCurrTeam)
                .page("", () -> redshirts(activity, team))
                .show();
    }

    private static List<Line> redshirts(MainActivity activity, Team team) {
        boolean open = Redshirts.isOpen(team.league);
        List<Line> lines = new ArrayList<>();
        lines.add(Line.header(activity.getString(R.string.redshirt_now)));
        for (Player p : Redshirts.redshirting(team)) {
            Line line = player(activity, team, p, Redshirts.about(p));
            lines.add(open ? line.withButton(activity.getString(R.string.redshirt_undo), () -> Redshirts.set(team, p, false)) : line);
        }
        lines.add(Line.note(Redshirts.summary(team)));
        if (!team.getRedshirtList().isEmpty()) {
            lines.add(Line.header(activity.getString(R.string.redshirt_kept)));
            for (String kept : team.getRedshirtList()) lines.add(Line.note(kept));
        }
        if (open) {
            lines.add(Line.header(activity.getString(R.string.redshirt_could)));
            for (Redshirts.Candidate c : Redshirts.candidates(team)) {
                Player p = c.player();
                lines.add(player(activity, team, p, c.advice().isEmpty() ? c.detail() : c.detail() + "\n" + c.advice())
                        .withButton(activity.getString(R.string.redshirt_do),
                                c.blocked() == null ? () -> Redshirts.set(team, p, true) : null));
            }
        }
        return lines;
    }

    private static Line player(MainActivity activity, Team team, Player p, String detail) {
        return new Line(p.position, p.name, detail, String.valueOf(p.ratOvr), false, false, () -> open(activity, team, p));
    }

    private static void open(MainActivity activity, Team team, Player p) {
        PlayerProfileDialogController.showProfile(activity, p, team);
    }
}
