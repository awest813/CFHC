package antdroid.cfbcoach;

import android.view.View;
import android.widget.Button;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import simulation.Game;
import simulation.GamedayPlan;
import simulation.SeasonAdvanceResult;
import simulation.SeasonController;
import simulation.Team;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The scheme room, the gameday plan, a week's review, a box score and a scouting report. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class MatchdayPagesTest {

    @Test
    public void pagesOpenAndTheirButtonsWork() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(
                LeagueFixture.mainIntentAtWeek(ApplicationProvider.getApplicationContext(), 0, 5, true))) {
            scenario.onActivity(activity -> {
                ShadowLooper.idleMainLooper();
                Team user = activity.userTeam;

                TeamStrategyDialogController.show(activity, user);
                capture("matchday_schemes");
                int before = user.getPlaybookOffNum();
                press(activity.getString(R.string.scheme_run));
                assertNotEquals("the button changes the offense", before, user.getPlaybookOffNum());
                capture("matchday_schemes_changed");
                View row = null;
                androidx.recyclerview.widget.RecyclerView list = top().findViewById(R.id.listViewTeamRankings);
                for (int i = 0; i < list.getChildCount(); i++) if (list.getChildAt(i).isClickable()) row = list.getChildAt(i);
                assertNotNull("a scheme opens its details", row);
                row.performClick();
                ShadowLooper.idleMainLooper();
                capture("matchday_scheme_details");
                close();
                close();

                assertTrue(GamedayPlanDialogController.load(activity).isEmpty());
                GamedayPlanDialogController.show(activity, activity.simLeague);
                capture("matchday_plan");
                assertNull(activity.simLeague.getGameCoachListener());
                press(activity.getString(R.string.gameday_choose));
                GamedayPlan plan = GamedayPlanDialogController.load(activity);
                assertFalse("kept at once", plan.isEmpty());
                assertNotNull("and in force", activity.simLeague.getGameCoachListener());
                close();

                SeasonAdvanceResult week = new SeasonController(activity.simLeague, activity).advanceWeek();
                assertNotNull(week.getWeekReview());
                while (ShadowDialog.getLatestDialog() != null && ShadowDialog.getLatestDialog().isShowing()) close();
                WeekReviewDialogController.show(activity, week.getWeekReview(), user);
                capture("matchday_review");
                close();

                Game played = null;
                Game next = null;
                for (Game g : user.getGameSchedule()) {
                    if (g.isByeWeek()) continue;
                    if (g.hasPlayed) played = g;
                    else if (next == null) next = g;
                }
                GameDialogController.show(activity, played, user);
                for (int page = 0; page < 4; page++) {
                    ((Spinner) top().findViewById(R.id.spinnerTeamRankings)).setSelection(page);
                    capture("matchday_box" + page);
                }
                close();

                GameDialogController.show(activity, next, user);
                capture("matchday_scout");
                top().getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
                ShadowLooper.idleMainLooper();
                assertEquals("the report leads to the schemes", View.VISIBLE, top().findViewById(R.id.spinnerTeamRankings).getVisibility());
                close();
            });
        }
    }

    /** Presses the first enabled button of that name in the list. */
    private static void press(String label) {
        RecyclerView list = top().findViewById(R.id.listViewTeamRankings);
        for (int i = 0; i < list.getChildCount(); i++) {
            Button b = list.getChildAt(i).findViewById(R.id.lineButton);
            if (b.getVisibility() == View.VISIBLE && label.contentEquals(b.getText())) {
                b.performClick();
                ShadowLooper.idleMainLooper();
                return;
            }
        }
        throw new AssertionError("no button " + label);
    }

    private static AlertDialog top() {
        return (AlertDialog) ShadowDialog.getLatestDialog();
    }

    private static void close() {
        ShadowDialog.getLatestDialog().dismiss();
        ShadowLooper.idleMainLooper();
    }

    private static void capture(String name) {
        try {
            View root = top().getWindow().getDecorView();
            for (int i = 0; i < 2; i++) {
                ShadowLooper.idleMainLooper();
                root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, 1233, 2673);
            }
            assertTrue(top().isShowing());
            Screenshots.capture(root, name);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }
}
