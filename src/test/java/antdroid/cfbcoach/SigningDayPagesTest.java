package antdroid.cfbcoach;

import android.view.View;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import simulation.League;
import simulation.SeasonFlowOrder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Who left, the pro draft and the recruiting classes. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class SigningDayPagesTest {

    @Test
    public void pagesOpen() throws Exception {
        int week = SeasonFlowOrder.recruitingWeek(League.STANDARD_REG_SEASON_WEEKS);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(
                LeagueFixture.mainIntentAtWeek(ApplicationProvider.getApplicationContext(), 0, week, true))) {
            scenario.onActivity(activity -> {
                ShadowLooper.idleMainLooper();
                int[] opened = new int[1];
                RecruitingOptionsDialogController.showBeginRecruiting(activity, activity.userTeam, activity.simLeague,
                        () -> opened[0]++, () -> { });
                capture("signing_day_left");
                ((Spinner) top().findViewById(R.id.spinnerTeamRankings)).setSelection(1);
                capture("signing_day_draft");
                top().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                ShadowLooper.idleMainLooper();
                assertEquals(1, opened[0]);

                RecruitingOptionsDialogController.showClasses(activity, activity.simLeague, activity.userTeam, () -> opened[0]++);
                capture("signing_day_classes");
                top().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                ShadowLooper.idleMainLooper();
                assertEquals("the season outlook follows", 2, opened[0]);
            });
        }
    }

    private static AlertDialog top() {
        return (AlertDialog) ShadowDialog.getLatestDialog();
    }

    private static void capture(String name) {
        try {
            View root = top().getWindow().getDecorView();
            for (int i = 0; i < 2; i++) {
                ShadowLooper.idleMainLooper();
                root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, 1233, 2400);
            }
            assertTrue(top().isShowing());
            Screenshots.capture(root, name);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }
}
