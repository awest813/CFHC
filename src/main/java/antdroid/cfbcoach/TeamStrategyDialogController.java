package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import simulation.SchemeRoom;
import simulation.Team;
import ui.LineList;

/** The scheme room ({@link SchemeRoom}): every offense and defense, and a button to run it. */
final class TeamStrategyDialogController {

    private TeamStrategyDialogController() {
    }

    static void show(MainActivity activity, Team team) {
        new LinesDialog(activity, activity.getString(R.string.scheme_title))
                .page(activity.getString(R.string.scheme_offense), () -> lines(activity, team, true))
                .page(activity.getString(R.string.scheme_defense), () -> lines(activity, team, false))
                .onClose(activity::refreshHomePage)
                .show();
    }

    private static List<LineList.Line> lines(MainActivity activity, Team team, boolean offense) {
        SchemeRoom room = new SchemeRoom(team);
        List<LineList.Line> out = new ArrayList<>();
        out.add(LineList.Line.note(room.against(offense)));
        for (SchemeRoom.Option o : room.options(offense)) {
            StringBuilder detail = new StringBuilder(o.plan()).append('\n');
            for (int i = 0; i < o.traits().size(); i++) {
                String trait = o.traits().get(i).text();
                detail.append(i == 0 ? trait : ", " + trait.substring(0, 1).toLowerCase(Locale.ROOT) + trait.substring(1));
            }
            detail.append(".\n").append(o.staff());
            LineList.Line line = new LineList.Line("", o.name(), detail.toString(), o.worthText(), o.current(), false, null);
            out.add(o.current() ? line : line.withButton(activity.getString(R.string.scheme_run), () -> room.choose(offense, o.index())));
        }
        return out;
    }
}
