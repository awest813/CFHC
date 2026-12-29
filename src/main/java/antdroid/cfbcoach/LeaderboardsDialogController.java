package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import simulation.Leaderboards;
import simulation.League;
import ui.LineList.Line;

/** This season's league tables, from {@link Leaderboards}. */
final class LeaderboardsDialogController {

    private LeaderboardsDialogController() {
    }

    static void showTeams(MainActivity activity, League league) {
        LinesDialog dialog = new LinesDialog(activity, activity.getString(R.string.leaders_teams));
        for (Leaderboards.TeamStat stat : Leaderboards.TeamStat.values()) {
            dialog.page(stat.toString(), () -> lines(activity, Leaderboards.teams(league, stat)));
        }
        dialog.show();
    }

    /** One table on its own page. */
    static void showTeams(MainActivity activity, League league, Leaderboards.TeamStat stat, int title) {
        new LinesDialog(activity, activity.getString(title))
                .page(stat.toString(), () -> lines(activity, Leaderboards.teams(league, stat)))
                .show();
    }

    static void showPlayers(MainActivity activity, League league) {
        LinesDialog dialog = new LinesDialog(activity, activity.getString(R.string.leaders_players))
                .subtitle(activity.getString(R.string.leaders_players_note));
        for (Leaderboards.PlayerStat stat : Leaderboards.PlayerStat.values()) {
            dialog.page(stat.toString(), () -> lines(activity, Leaderboards.players(league, stat)));
        }
        dialog.show();
    }

    private static List<Line> lines(MainActivity activity, List<Leaderboards.Row> rows) {
        List<Line> lines = new ArrayList<>();
        for (Leaderboards.Row r : rows) {
            Runnable open = r.player() != null ? () -> activity.openPlayerProfile(r.player())
                    : r.coach() != null ? () -> activity.openCoachProfile(r.coach()) : null;
            lines.add(new Line(String.valueOf(r.rank()), r.name(), r.detail(), r.value(), r.yours(), false, open));
        }
        if (lines.isEmpty()) lines.add(Line.note(Leaderboards.emptyNote(activity.simLeague)));
        return lines;
    }
}
