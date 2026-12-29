package antdroid.cfbcoach;

import androidx.appcompat.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import java.util.List;

import simulation.League;
import simulation.NewsPage;
import simulation.SeasonPresentation;
import ui.NewsPageList;

final class NewsDialogController {
    private NewsDialogController() {
    }

    static void show(final MainActivity activity, final League simLeague) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle("News Stories")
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
        PlatformUiHelper.bindRankingsDialogShell(dialog, "News", "");

        final List<Integer> pages = NewsPage.pages(simLeague);
        String[] weekSelection = new String[pages.size()];
        for (int i = 0; i < weekSelection.length; ++i) {
            weekSelection[i] = SeasonPresentation.getWeekPageName(pages.get(i), simLeague.regSeasonWeeks, simLeague.playoffFormat);
        }

        Spinner weekSelectionSpinner = dialog.findViewById(R.id.spinnerTeamRankings);
        PlatformUiHelper.avoidSpinnerDropdownFocus(weekSelectionSpinner);
        ArrayAdapter<String> weekSelectionSpinnerAdapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item, weekSelection);
        weekSelectionSpinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        weekSelectionSpinner.setAdapter(weekSelectionSpinnerAdapter);
        weekSelectionSpinner.setSelection(pages.size() - 1);

        final androidx.recyclerview.widget.RecyclerView stories = dialog.findViewById(R.id.listViewTeamRankings);
        final NewsPageList rows = new NewsPageList(activity);
        ui.RecyclerLists.setAdapter(stories, rows);

        weekSelectionSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    public void onItemSelected(
                            AdapterView<?> parent, View view, int position, long id) {
                        rows.show(NewsPage.of(simLeague, pages.get(position)), simLeague.userTeam.getName());
                        stories.scrollToPosition(0);
                    }

                    public void onNothingSelected(AdapterView<?> parent) {
                        // do nothing
                    }
                });
    }
}
