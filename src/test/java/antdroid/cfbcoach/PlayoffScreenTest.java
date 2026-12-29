package antdroid.cfbcoach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.view.View;
import android.widget.Spinner;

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
import simulation.PlayoffFormat;

/** The playoff setting and the 24-team bracket on the phone. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class PlayoffScreenTest {

    private interface Check {
        void on(MainActivity activity) throws Exception;
    }

    private static void open(int theme, int week, PlayoffFormat format, Check check) {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(LeagueFixture.mainIntentAtWeek(
                ApplicationProvider.getApplicationContext(), theme, week, format))) {
            scenario.onActivity(activity -> {
                try {
                    check.on(activity);
                } catch (Exception e) {
                    throw new AssertionError(e);
                }
            });
        }
    }

    private static Dialog capture(String name) throws Exception {
        ShadowLooper.idleMainLooper();
        Dialog dialog = ShadowDialog.getLatestDialog();
        View root = dialog.getWindow().getDecorView();
        for (int i = 0; i < 2; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
            ShadowLooper.idleMainLooper();
        }
        Screenshots.capture(root, name);
        return dialog;
    }

    @Test
    public void theFormatIsPickedInTheSettings() {
        open(0, 0, PlayoffFormat.TWELVE, activity -> {
            SettingsDialogController.show(activity, activity.simLeague);
            Dialog dialog = capture("playoff_settings");
            Spinner format = dialog.findViewById(R.id.spinnerPlayoffFormat);
            assertTrue(format.isEnabled());
            assertEquals(PlayoffFormat.TWELVE, format.getSelectedItem());
            format.setSelection(PlayoffFormat.TWENTY_FOUR.ordinal());
            ShadowLooper.idleMainLooper();
            capture("playoff_settings_24");
            dialog.findViewById(R.id.buttonOkSettings).performClick();
            ShadowLooper.idleMainLooper();
            assertEquals(PlayoffFormat.TWENTY_FOUR, activity.simLeague.playoffFormat);
        });
    }

    @Test
    public void theBracketOnceTheFieldIsSet() {
        open(1, League.STANDARD_REG_SEASON_WEEKS - 1, PlayoffFormat.TWENTY_FOUR, activity -> {
            Screenshots.capture(activity.getWindow().getDecorView(), "playoff_home");
            PostseasonDialogController.show(activity, activity.simLeague);
            Dialog dialog = capture("playoff_bracket");
            ((Spinner) dialog.findViewById(R.id.spinnerTeamRankings)).setSelection(1);
            capture("playoff_champions").dismiss();
            SettingsDialogController.show(activity, activity.simLeague);
            dialog = capture("playoff_settings_locked");
            assertFalse(dialog.findViewById(R.id.spinnerPlayoffFormat).isEnabled());
        });
    }
}
