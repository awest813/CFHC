package antdroid.cfbcoach;

import android.app.Activity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import ui.LineList;

/** Pages of {@link LineList} lines behind a drop-down; with one page there is no drop-down. */
public final class LinesDialog {

    private final Activity activity;
    private final String title;
    private final List<String> names = new ArrayList<>();
    private final List<Supplier<List<LineList.Line>>> pages = new ArrayList<>();
    private String subtitle = "";
    private int neutral;
    private Runnable neutralAction;
    private int negative;
    private Runnable negativeAction;
    private Runnable closed = () -> { };
    private int positive = R.string.action_close;
    private Runnable positiveAction = () -> { };

    public LinesDialog(Activity activity, String title) {
        this.activity = activity;
        this.title = title;
    }

    public LinesDialog subtitle(String text) {
        subtitle = text;
        return this;
    }

    /** {@code lines} is asked for each time the page is opened. */
    public LinesDialog page(String name, Supplier<List<LineList.Line>> lines) {
        names.add(name);
        pages.add(lines);
        return this;
    }

    public LinesDialog onClose(Runnable action) {
        closed = action;
        return this;
    }

    private void fill(RecyclerView list, int page) {
        LineList rows = new LineList(activity, pages.get(page).get());
        rows.afterPress(() -> {
            rows.clear();
            rows.addAll(pages.get(page).get());
        });
        ui.RecyclerLists.setAdapter(list, rows);
    }

    /** Replaces the Close button. */
    public LinesDialog positive(int label, Runnable action) {
        positive = label;
        positiveAction = action;
        return this;
    }

    public LinesDialog negative(int label, Runnable action) {
        negative = label;
        negativeAction = action;
        return this;
    }

    public LinesDialog neutral(int label, Runnable action) {
        neutral = label;
        neutralAction = action;
        return this;
    }

    public void show() {
        show(0);
    }

    void show(int first) {
        AlertDialog.Builder builder = Dialogs.builder(activity)
                .setView(activity.getLayoutInflater().inflate(R.layout.team_rankings_dialog, null, false))
                .setPositiveButton(positive, (d, w) -> positiveAction.run());
        if (negative != 0) builder.setNegativeButton(negative, (d, w) -> negativeAction.run());
        if (neutral != 0) builder.setNeutralButton(neutral, (d, w) -> neutralAction.run());
        AlertDialog dialog = builder.create();
        dialog.setOnDismissListener(d -> closed.run());
        PlatformUiHelper.showImmersive(dialog);
        PlatformUiHelper.bindRankingsDialogShell(dialog, title, subtitle);

        RecyclerView list = dialog.findViewById(R.id.listViewTeamRankings);
        Spinner spinner = dialog.findViewById(R.id.spinnerTeamRankings);
        if (pages.size() == 1) {
            spinner.setVisibility(View.GONE);
            fill(list, 0);
            return;
        }
        PlatformUiHelper.avoidSpinnerDropdownFocus(spinner);
        ArrayAdapter<String> choices = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, names);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(choices);
        spinner.setSelection(first);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                fill(list, position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }
}
