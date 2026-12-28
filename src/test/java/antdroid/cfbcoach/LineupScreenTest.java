package antdroid.cfbcoach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.view.View;
import android.widget.TextView;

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

import java.util.List;

import positions.Player;
import simulation.CoachAgenda;
import simulation.Redshirts;
import simulation.Team;

/** Reordering the depth chart and choosing redshirts from the row buttons, and the season outlook. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xhdpi")
public class LineupScreenTest {

    @Test
    public void buttonsReorderAndRedshirt_dark() {
        run(0, "dark");
    }

    @Test
    public void buttonsReorderAndRedshirt_light() {
        run(1, "light");
    }

    private static void run(int theme, String tag) {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(
                LeagueFixture.mainIntentAtWeek(ApplicationProvider.getApplicationContext(), theme, 0, true))) {
            scenario.onActivity(activity -> {
                try {
                    screens(activity, "lineup_" + tag);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
        }
    }

    private static void screens(MainActivity activity, String tag) throws Exception {
        dismissAll();
        Team team = activity.userTeam;
        activity.openAgendaItem(CoachAgenda.Target.DEPTH_CHART);
        ShadowLooper.idleMainLooper();
        List<? extends Player> qbs = team.getPositionList("QB");
        Player backup = qbs.get(1);
        press(2); // heading, starter, backup
        assertEquals(backup, team.getPositionList("QB").get(0));
        capture(tag + "_depth");
        press(0); // Sort by rating
        assertEquals(backup, team.getPositionList("QB").get(1));
        top().dismiss();

        activity.openAgendaItem(CoachAgenda.Target.REDSHIRTS);
        ShadowLooper.idleMainLooper();
        Player pick = Redshirts.candidates(team).get(0).player();
        press(3); // heading, summary, heading, best candidate
        assertTrue(pick.isRedshirt);
        capture(tag + "_redshirts");
        press(1);
        assertFalse(pick.isRedshirt);
        top().dismiss();

        CareerDialogController.showSeasonOutlook(activity, activity.simLeague);
        capture(tag + "_outlook");
        top().dismiss();
    }

    private static void press(int row) {
        lay(top().getWindow().getDecorView());
        RecyclerView list = top().findViewById(R.id.listViewTeamRankings);
        RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(row);
        assertNotNull(holder);
        TextView button = holder.itemView.findViewById(R.id.lineButton);
        assertTrue(button.getText() + " " + row, button.isShown() && button.performClick());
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
