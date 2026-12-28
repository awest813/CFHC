package antdroid.cfbcoach;

import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import simulation.StatTable;
import ui.components.StatGridView;
import ui.components.StatTableView;

/** The facts_dialog layout: a sentence, a card of facts, a card with a small table. Leave out what a screen has no use for. */
final class FactsDialog {

    private final MainActivity activity;
    private final View content;
    private final AlertDialog.Builder builder;
    private final StatGridView grid;

    FactsDialog(MainActivity activity, String title) {
        this.activity = activity;
        content = activity.getLayoutInflater().inflate(R.layout.facts_dialog, null, false);
        builder = Dialogs.builder(activity).setTitle(title).setView(content);
        grid = content.findViewById(R.id.factsGrid);
        grid.clear();
        content.findViewById(R.id.factsLead).setVisibility(View.GONE);
        content.findViewById(R.id.factsCard).setVisibility(View.GONE);
        content.findViewById(R.id.factsNote).setVisibility(View.GONE);
        content.findViewById(R.id.factsTableCard).setVisibility(View.GONE);
    }

    FactsDialog lead(String text) {
        return text(R.id.factsLead, text);
    }

    FactsDialog fact(int label, String value) {
        grid.addCell(activity.getString(label), value);
        content.findViewById(R.id.factsCard).setVisibility(View.VISIBLE);
        return this;
    }

    FactsDialog note(String text) {
        return text(R.id.factsNote, text);
    }

    FactsDialog table(StatTable table) {
        ((StatTableView) content.findViewById(R.id.factsTable)).show(table);
        content.findViewById(R.id.factsTableCard).setVisibility(View.VISIBLE);
        return this;
    }

    private FactsDialog text(int id, String text) {
        TextView view = content.findViewById(id);
        view.setText(text);
        view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        return this;
    }

    FactsDialog positive(int label, Runnable action) {
        builder.setPositiveButton(label, (d, which) -> action.run());
        return this;
    }

    FactsDialog negative(int label, Runnable action) {
        builder.setNegativeButton(label, (d, which) -> action.run());
        return this;
    }

    FactsDialog neutral(int label, Runnable action) {
        builder.setNeutralButton(label, (d, which) -> action.run());
        return this;
    }

    /** Only the buttons close it. */
    void show() {
        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        activity.showImmersive(dialog);
    }
}
