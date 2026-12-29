package antdroid.cfbcoach;

import androidx.appcompat.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import simulation.GameBoard;
import simulation.League;
import simulation.SeasonPresentation;
import ui.GameBoardList;

final class WeeklyScoresDialogController {
    private WeeklyScoresDialogController() {
    }

    static void show(final MainActivity activity, final League simLeague) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle("Weekly Scoreboard")
                .setPositiveButton(R.string.action_ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        // Do nothing
                    }
                })
                .setView(activity.getLayoutInflater().inflate(R.layout.team_rankings_dialog, null, false));
        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        PlatformUiHelper.showImmersive(dialog);
        PlatformUiHelper.bindRankingsDialogShell(dialog, "Scores", "Tap a final score for its box score.");

        String[] weekSelection = new String[GameBoard.lastPage(simLeague) - GameBoard.FIRST_PAGE + 1];
        for (int i = 0; i < weekSelection.length; ++i) {
            weekSelection[i] = SeasonPresentation.getWeekPageName(
                    GameBoard.FIRST_PAGE + i, simLeague.regSeasonWeeks, simLeague.playoffFormat);
        }

        Spinner weekSelectionSpinner = dialog.findViewById(R.id.spinnerTeamRankings);
        PlatformUiHelper.avoidSpinnerDropdownFocus(weekSelectionSpinner);
        ArrayAdapter<String> weekSelectionSpinnerAdapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item, weekSelection);
        weekSelectionSpinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        weekSelectionSpinner.setAdapter(weekSelectionSpinnerAdapter);

        weekSelectionSpinner.setSelection(GameBoard.currentPage(simLeague) - GameBoard.FIRST_PAGE);

        final androidx.recyclerview.widget.RecyclerView games = dialog.findViewById(R.id.listViewTeamRankings);
        final GameBoardList rows = new GameBoardList(activity, simLeague.userTeam, activity::showGameDialog);
        ui.RecyclerLists.setAdapter(games, rows);

        weekSelectionSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    public void onItemSelected(
                            AdapterView<?> parent, View view, int position, long id) {
                        rows.show(GameBoard.week(simLeague, GameBoard.FIRST_PAGE + position),
                                activity.getString(R.string.dlg_scores_empty));
                        games.scrollToPosition(0);
                    }

                    public void onNothingSelected(AdapterView<?> parent) {
                        // do nothing
                    }
                });
    }
}
