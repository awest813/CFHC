package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import simulation.SchemeRoom;
import simulation.Team;
import ui.LineList;

/** The scheme room ({@link SchemeRoom}): the staff's advice, then every offense and defense to choose from, the best first. */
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
        if (!room.advice().isEmpty()) {
            LineList.Line advice = new LineList.Line("", activity.getString(R.string.scheme_advice), room.advice(), "", false, false, null);
            out.add(room.staffWouldChange() ? advice.withButton(activity.getString(R.string.scheme_use), room::useStaffPicks) : advice);
        }
        boolean weekly = room.staffChooses();
        out.add(new LineList.Line("", SchemeRoom.STAFF_PICKS, activity.getString(weekly ? R.string.scheme_weekly_on : R.string.scheme_weekly_off),
                "", false, false, null)
                .withButton(activity.getString(weekly ? R.string.scheme_turn_off : R.string.scheme_turn_on), () -> room.setStaffChooses(!weekly)));
        out.add(LineList.Line.note(room.against(offense) + "\n" + activity.getString(R.string.scheme_more)));
        for (SchemeRoom.Option o : room.ranked(offense)) {
            StringBuilder detail = new StringBuilder();
            if (o.current()) detail.append(activity.getString(R.string.scheme_running)).append(". ");
            if (o.pick()) detail.append(activity.getString(R.string.scheme_pick)).append(". ");
            if (!o.verdict().isEmpty()) detail.append(o.verdict()).append(", ").append(o.worthText()).append('.');
            if (detail.length() > 0) detail.append('\n');
            detail.append(o.plan());
            LineList.Line line = new LineList.Line("", o.name(), detail.toString().trim(), "", o.current(), false, () -> details(activity, o));
            out.add(o.current() ? line : line.withButton(activity.getString(R.string.scheme_run), () -> room.choose(offense, o.index())));
        }
        out.add(LineList.Line.note(SchemeRoom.POINTS_HELP));
        return out;
    }

    /** What there is no room for in the list: what the scheme beats, and where its points come from. */
    private static void details(MainActivity activity, SchemeRoom.Option o) {
        List<LineList.Line> lines = new ArrayList<>();
        lines.add(LineList.Line.note(o.plan()));
        lines.add(LineList.Line.note(o.profile()));
        lines.add(new LineList.Line("", o.verdict(), o.why(), o.worthText(), false, false, null));
        lines.add(LineList.Line.note(SchemeRoom.POINTS_HELP));
        new LinesDialog(activity, o.name()).page(o.name(), () -> lines).show();
    }
}
