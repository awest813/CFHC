package antdroid.cfbcoach;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToDoubleFunction;

import simulation.League;
import simulation.RecordBook;
import simulation.Team;
import simulation.TrendChartModel;
import staff.Staff;

/** The past of one school or one coach: seasons, records and charts. */
final class HistoryDialogController {

    private HistoryDialogController() {
    }

    static void showTeam(MainActivity activity, Team team, League league) {
        List<RecordBook.Campaign> seasons = RecordBook.campaigns(team);
        LinesDialog dialog = new LinesDialog(activity, activity.getString(R.string.history_of, team.getName()))
                .page(activity.getString(R.string.history_seasons), () -> LeagueHistoryDialogController.campaigns(activity, seasons))
                .page(activity.getString(R.string.history_records),
                        () -> LeagueHistoryDialogController.records(activity, RecordBook.school(team)))
                .page(activity.getString(R.string.history_hall_of_fame), () -> LeagueHistoryDialogController.famers(activity, league,
                        RecordBook.hallOfFame(league, team.getHallOfFame())));
        charts(activity, dialog, team.getName(), seasons, league).show();
    }

    static void showCoach(MainActivity activity, Staff coach, League league) {
        List<RecordBook.Campaign> seasons = RecordBook.campaigns(coach);
        LinesDialog dialog = new LinesDialog(activity, activity.getString(R.string.history_of, coach.getName()))
                .page(activity.getString(R.string.history_seasons), () -> LeagueHistoryDialogController.campaigns(activity, seasons));
        charts(activity, dialog, coach.getName(), seasons, league).show();
    }

    /** Two seasons make a line; before that there is nothing to chart. */
    private static LinesDialog charts(MainActivity activity, LinesDialog dialog, String name,
                                      List<RecordBook.Campaign> seasons, League league) {
        if (seasons.size() < 2) return dialog;
        int teams = league.getTeamList().size();
        return dialog
                .neutral(R.string.history_chart_prestige, () -> chart(activity, activity.getString(R.string.history_chart_prestige_title, name),
                        activity.getString(R.string.history_chart_prestige_note), seasons, RecordBook.Campaign::prestige,
                        topPrestige(league) + 10.0, null))
                // Drawn as "teams - rank", so a better season stands higher; the axis shows the rank.
                .negative(R.string.history_chart_rank, () -> chart(activity, activity.getString(R.string.history_chart_rank_title, name),
                        activity.getString(R.string.history_chart_rank_note), seasons, s -> teams - s.rank(), teams,
                        v -> Integer.toString(Math.max(1, teams - (int) Math.round(v)))));
    }

    private static void chart(MainActivity activity, String title, String note, List<RecordBook.Campaign> latestFirst,
                              ToDoubleFunction<RecordBook.Campaign> value, double max, TrendChartModel.ValueLabeler labeler) {
        List<RecordBook.Campaign> seasons = new ArrayList<>(latestFirst);
        Collections.reverse(seasons);
        double[] values = new double[seasons.size()];
        String[] labels = new String[seasons.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = value.applyAsDouble(seasons.get(i));
            labels[i] = String.valueOf(seasons.get(i).year());
        }
        AlertDialog dialog = Dialogs.builder(activity)
                .setView(activity.getLayoutInflater().inflate(R.layout.graphview, null, false))
                .setPositiveButton(R.string.action_close, null).create();
        activity.showImmersive(dialog);
        PlatformUiHelper.bindGraphDialogShell(dialog, title, note);
        ui.TrendChartView chart = dialog.findViewById(R.id.graph);
        chart.setModel(new TrendChartModel(values, labels, 0.0, max, labeler), Math.min(5, values.length));
    }

    /** Highest prestige in the league now (0 for an empty league); reads the teams without sorting them. */
    static int topPrestige(League league) {
        int top = 0;
        for (Team t : league.getTeamList()) top = Math.max(top, t.teamPrestige);
        return top;
    }
}
