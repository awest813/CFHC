package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import simulation.DraftBoard;
import simulation.League;
import simulation.RecruitClasses;
import simulation.Team;
import ui.LineList;

/** The pages around signing day: who left, the pro draft, and the nation's classes once everyone has signed. */
public final class RecruitingOptionsDialogController {
    private RecruitingOptionsDialogController() {}

    static void showBeginRecruiting(MainActivity activity, Team team, League league, Runnable onRecruiting, Runnable onSave) {
        new LinesDialog(activity, activity.getString(R.string.rec_open_title))
                .subtitle(activity.getString(R.string.rec_open_subtitle))
                .page(activity.getString(R.string.rec_page_left), () -> departures(activity, team, league))
                .page(DraftBoard.title(league), () -> draft(activity, league))
                .positive(R.string.rec_open_board, onRecruiting)
                .negative(R.string.action_back, () -> { })
                .neutral(R.string.rec_save, onSave)
                .show();
    }

    static void showClasses(MainActivity activity, League league, Team team, Runnable onClose) {
        new LinesDialog(activity, activity.getString(R.string.rec_classes_title))
                .subtitle(activity.getString(R.string.rec_classes_subtitle))
                .page("", () -> classes(activity, league, team))
                .onClose(onClose)
                .show();
    }

    static void showDraft(MainActivity activity, League league) {
        new LinesDialog(activity, DraftBoard.title(league)).subtitle(DraftBoard.subtitle(league))
                .page("", () -> draft(activity, league)).show();
    }

    private static List<LineList.Line> departures(MainActivity activity, Team team, League league) {
        List<LineList.Line> lines = new ArrayList<>();
        for (DraftBoard.Departure d : DraftBoard.departures(team, league)) {
            lines.add(new LineList.Line(d.player().position, d.player().name, d.where(), String.valueOf(d.player().ratOvr),
                    false, false, () -> activity.openPlayerProfile(d.player())));
        }
        if (lines.isEmpty()) lines.add(LineList.Line.note(activity.getString(R.string.rec_nobody_left)));
        return lines;
    }

    private static List<LineList.Line> draft(MainActivity activity, League league) {
        List<LineList.Line> lines = new ArrayList<>();
        for (DraftBoard.Pick pick : DraftBoard.picks(league)) {
            if (pick.number() == 1) lines.add(LineList.Line.header(activity.getString(R.string.rec_draft_round, pick.round())));
            lines.add(new LineList.Line(String.valueOf(pick.number()), pick.player().name, pick.about(), pick.club(),
                    pick.player().team == league.userTeam, false, () -> activity.openPlayerProfile(pick.player())));
        }
        if (lines.isEmpty()) lines.add(LineList.Line.note(activity.getString(R.string.rec_draft_empty)));
        return lines;
    }

    private static List<LineList.Line> classes(MainActivity activity, League league, Team team) {
        List<LineList.Line> lines = new ArrayList<>();
        for (RecruitClasses.Row r : RecruitClasses.of(league)) {
            lines.add(new LineList.Line(String.valueOf(r.rank()), r.team().getName(), r.about(), String.valueOf(r.score()),
                    r.team() == team, false, r.best() == null ? null : () -> activity.openPlayerProfile(r.best())));
        }
        return lines;
    }
}
