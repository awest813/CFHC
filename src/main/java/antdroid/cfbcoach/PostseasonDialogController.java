package antdroid.cfbcoach;

import androidx.appcompat.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import simulation.GameBoard;
import simulation.League;
import ui.GameBoardList;

final class PostseasonDialogController {

    private PostseasonDialogController() {
    }

    static void show(final MainActivity activity, final League simLeague) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle("Postseason Games")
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
        PlatformUiHelper.bindRankingsDialogShell(dialog, "Postseason", "");

        String[] selection = {"Bowls & Playoff", GameBoard.titleRacesName(simLeague)};
        Spinner roundSpinner = dialog.findViewById(R.id.spinnerTeamRankings);
        PlatformUiHelper.avoidSpinnerDropdownFocus(roundSpinner);
        ArrayAdapter<String> roundAdapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item, selection);
        roundAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        roundSpinner.setAdapter(roundAdapter);

        final androidx.recyclerview.widget.RecyclerView games = dialog.findViewById(R.id.listViewTeamRankings);
        final GameBoardList rows = new GameBoardList(activity, simLeague.userTeam, activity::showGameDialog);
        ui.RecyclerLists.setAdapter(games, rows);

        roundSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    public void onItemSelected(
                            AdapterView<?> parent, View view, int position, long id) {
                        rows.show(position == 0 ? GameBoard.bowlsAndPlayoff(simLeague)
                                : GameBoard.conferenceChampionships(simLeague), activity.getString(R.string.dlg_postseason_empty));
                        games.scrollToPosition(0);
                    }

                    public void onNothingSelected(AdapterView<?> parent) {
                        // do nothing
                    }
                });
    }
}
