package antdroid.cfbcoach;

import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import simulation.League;
import simulation.SeasonFlowOrder;

/**
 * Offseason Hub (desktop parity with {@code desktop.OffseasonHubDialog}): one
 * checklist for the ten offseason steps instead of an unlabeled chain of
 * Play Week taps. "Advance One Step" runs the same week advance as Play Week,
 * so decision steps still open their own dialogs on top of the hub.
 */
final class OffseasonHubDialogController {

    private OffseasonHubDialogController() {
    }

    static boolean isOffseason(League league) {
        return league != null
                && SeasonFlowOrder.offseasonStepIndex(league.currentWeek, league.regSeasonWeeks) >= 0;
    }

    static void show(final MainActivity activity, final League league, final Runnable advanceOneStep) {
        final LinearLayout steps = new LinearLayout(activity);
        steps.setOrientation(LinearLayout.VERTICAL);
        int side = activity.getResources().getDimensionPixelSize(R.dimen.cf_space_xl);
        steps.setPadding(side, activity.getResources().getDimensionPixelSize(R.dimen.cf_space_sm), side, 0);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(steps);
        showSteps(activity, steps, league);
        final AlertDialog dialog = Dialogs.builder(activity)
                .setTitle(activity.getString(R.string.offseason_hub_title, league.getYear()))
                .setView(scroll)
                .setPositiveButton(R.string.offseason_hub_advance, null) // wired below to keep the hub open
                .setNegativeButton(R.string.offseason_hub_close, null)
                .create();
        dialog.setOnShowListener(d -> {
            final Button advance = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            advance.setEnabled(isOffseason(league));
            advance.setOnClickListener(v -> {
                advanceOneStep.run();
                if (activity.isFinishing()) {
                    // Recruiting hands off to another screen.
                    dialog.dismiss();
                    return;
                }
                showSteps(activity, steps, league);
                advance.setEnabled(isOffseason(league));
            });
        });
        PlatformUiHelper.showImmersive(dialog);
    }

    /** Done steps step back; the next one says what it does. */
    private static void showSteps(MainActivity activity, LinearLayout steps, League league) {
        int next = SeasonFlowOrder.offseasonStepIndex(league.currentWeek, league.regSeasonWeeks);
        String[] names = SeasonFlowOrder.offseasonSteps();
        String[] hints = SeasonFlowOrder.offseasonStepHints();
        steps.removeAllViews();
        for (int i = 0; i < names.length; i++) {
            boolean done = next < 0 || i < next;
            boolean now = i == next;
            View row = activity.getLayoutInflater().inflate(R.layout.offseason_step_row, steps, false);
            int accent = ContextCompat.getColor(activity,
                    now ? R.color.cf_gold : done ? R.color.cf_emerald : R.color.cf_text_secondary);
            TextView number = row.findViewById(R.id.stepNumber);
            number.setText(String.valueOf(i + 1));
            number.setTextColor(accent);
            TextView name = row.findViewById(R.id.stepName);
            name.setText(names[i]);
            if (now) name.setTextAppearance(R.style.TextAppearance_Cfhc_Cf_Title);
            TextView hint = row.findViewById(R.id.stepHint);
            hint.setText(hints[i]);
            hint.setVisibility(now ? View.VISIBLE : View.GONE);
            TextView state = row.findViewById(R.id.stepState);
            state.setVisibility(now || done ? View.VISIBLE : View.GONE);
            state.setText(now ? R.string.offseason_hub_next_up : R.string.offseason_hub_step_done);
            state.setTextColor(accent);
            state.setBackgroundResource(now ? R.drawable.bg_cf_pill_gold : R.drawable.bg_cf_pill_emerald);
            steps.addView(row);
        }
        if (next < 0) {
            TextView done = new TextView(activity);
            done.setTextAppearance(R.style.TextAppearance_Cfhc_Cf_Body);
            done.setText(R.string.offseason_hub_done);
            steps.addView(done);
        }
    }
}
