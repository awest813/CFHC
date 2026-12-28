package antdroid.cfbcoach;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import simulation.GameUiBridge;
import simulation.League;
import simulation.SeasonController;
import simulation.SeasonFlowOrder;

/** Every page of the history, records, coaching and awards dialogs, after two played seasons. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xhdpi")
public class HistoryScreenTest {

    @Test
    public void everyPageOpens_dark() {
        run(0, "dark");
    }

    @Test
    public void everyPageOpens_light() {
        run(1, "light");
    }

    private static void run(int theme, String tag) {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(
                LeagueFixture.mainIntentAtWeek(ApplicationProvider.getApplicationContext(), theme, 3, true))) {
            scenario.onActivity(activity -> {
                try {
                    dismissAll();
                    pages(activity, "history_" + tag);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
        }
    }

    private static void pages(MainActivity activity, String tag) throws Exception {
        League league = activity.simLeague;
        AwardsDialogController.show(activity, league);
        everyPage(tag + "_races");
        LeagueHistoryDialogController.show(activity, league);
        everyPage(null); // nothing has happened yet: each page says so

        SeasonController controller = new SeasonController(league, GameUiBridge.NO_OP);
        for (int season = 0; season < 2; season++) {
            while (!SeasonFlowOrder.isRecruitingGate(league.currentWeek, league.regSeasonWeeks)) controller.advanceWeek();
            assertTrue(controller.autoCompleteRecruiting());
        }
        while (!league.seasonAwardsDecided) controller.advanceWeek();

        LeagueHistoryDialogController.show(activity, league);
        everyPage(tag + "_league");
        ((Spinner) top().findViewById(R.id.spinnerTeamRankings)).setSelection(0);
        ShadowLooper.idleMainLooper();
        Dialog champions = top();
        tapRow(0);
        assertNotSame("the final poll opens", champions, top());
        capture(tag + "_poll");
        top().dismiss();

        LeagueHistoryDialogController.showCoaches(activity, league);
        everyPage(tag + "_coaches");
        Dialog coaches = top();
        tapRow(0);
        assertNotSame("the coach opens", coaches, top());
        top().dismiss();

        AwardsDialogController.show(activity, league);
        everyPage(tag + "_awards");
        Dialog awards = top();
        tapRow(0);
        assertNotSame("the player opens", awards, top());
        top().dismiss();

        HistoryDialogController.showTeam(activity, activity.userTeam, league);
        everyPage(tag + "_team");
        ((AlertDialog) top()).getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        capture(tag + "_rank_chart");
        HistoryDialogController.showCoach(activity, activity.userTeam.getHeadCoach(), league);
        capture(tag + "_coach");
        ((AlertDialog) top()).getButton(DialogInterface.BUTTON_NEUTRAL).performClick();
        ShadowLooper.idleMainLooper();
        capture(tag + "_prestige_chart");
    }

    private static void everyPage(String name) throws Exception {
        ShadowLooper.idleMainLooper();
        Dialog d = top();
        Spinner spinner = d.findViewById(R.id.spinnerTeamRankings);
        for (int i = 0; i < spinner.getCount(); i++) {
            spinner.setSelection(i);
            ShadowLooper.idleMainLooper();
            assertTrue(name + " page " + i, rows(d).getAdapter().getItemCount() > 0);
            if (name != null && i < 5) capture(name + "_" + i);
        }
    }

    private static RecyclerView rows(Dialog d) {
        return d.findViewById(R.id.listViewTeamRankings);
    }

    private static void tapRow(int row) {
        lay(top().getWindow().getDecorView());
        RecyclerView.ViewHolder holder = rows(top()).findViewHolderForAdapterPosition(row);
        assertNotNull(holder);
        assertTrue(holder.itemView.performClick());
        ShadowLooper.idleMainLooper();
    }

    private static Dialog top() {
        Dialog d = ShadowDialog.getLatestDialog();
        assertNotNull(d);
        return d;
    }

    private static void capture(String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = top().getWindow().getDecorView();
        lay(root);
        ShadowLooper.idleMainLooper();
        lay(root);
        Screenshots.capture(root, name);
    }

    private static void dismissAll() {
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 10; i++) {
            Dialog d = ShadowDialog.getLatestDialog();
            if (d == null || !d.isShowing()) return;
            d.dismiss();
            ShadowLooper.idleMainLooper();
        }
    }

    private static void lay(View root) {
        int w = root.getWidth() > 0 ? root.getWidth() : 800;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1700, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
    }
}
