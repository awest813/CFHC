package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import simulation.PracticePlan;
import simulation.Team;
import ui.LineList;

/** What the team works on in practice ({@link PracticePlan}); each choice is kept as soon as it is made. */
final class PracticeDialogController {

    private PracticeDialogController() {
    }

    static void show(MainActivity activity, Team team) {
        if (team == null) return;
        new LinesDialog(activity, activity.getString(R.string.menu_practice))
                .page("", () -> lines(activity, team))
                .show();
    }

    private static List<LineList.Line> lines(MainActivity activity, Team team) {
        List<LineList.Line> out = new ArrayList<>();
        for (PracticePlan.Section section : new PracticePlan(team).sections()) {
            out.add(LineList.Line.header(section.title()));
            if (!section.note().isEmpty()) out.add(LineList.Line.note(section.note()));
            for (PracticePlan.Choice c : section.choices()) {
                String detail = c.value().isEmpty() ? c.detail() : c.detail().isEmpty() ? c.value() : c.value() + ". " + c.detail();
                LineList.Line line = new LineList.Line("", c.title(), detail, "", c.current(), false, null);
                out.add(c.current() ? line : line.withButton(activity.getString(R.string.gameday_choose), () -> {
                    c.choose().run();
                    activity.refreshHomePage();
                }));
            }
        }
        return out;
    }
}
