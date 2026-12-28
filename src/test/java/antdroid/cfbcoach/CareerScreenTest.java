package antdroid.cfbcoach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.DialogInterface;
import android.view.View;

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

import simulation.Team;
import staff.HeadCoach;

/** The coach's career dialogs: the contract, job offers after a firing, and both coordinator searches. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xhdpi")
public class CareerScreenTest {

    @Test
    public void aFiredCoachPicksASchoolAndItsCoordinators_dark() throws Exception {
        run(0, "dark");
    }

    @Test
    public void aFiredCoachPicksASchoolAndItsCoordinators_light() throws Exception {
        run(1, "light");
    }

    private static void run(int theme, String tag) {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(
                LeagueFixture.mainIntentAtWeek(ApplicationProvider.getApplicationContext(), theme, 8, true))) {
            scenario.onActivity(activity -> {
                try {
                    career(activity, tag);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
        }
    }

    private static void career(MainActivity activity, String tag) throws Exception {
        dismissAll();
        activity.simLeague.careerMode = true;
        Team old = activity.userTeam;
        HeadCoach coach = old.getHeadCoach();

        activity.showContractDialog();
        press(capture("career_" + tag + "_contract"), DialogInterface.BUTTON_POSITIVE);

        coach.age = 70;
        activity.showContractDialog();
        press(capture("career_" + tag + "_retirement"), DialogInterface.BUTTON_POSITIVE);
        assertTrue("he goes on, and sees his contract", top().isShowing());
        press(top(), DialogInterface.BUTTON_POSITIVE);

        for (int i : new int[]{12, 40, 77}) activity.simLeague.getTeamList().get(i).setHeadCoach(null);
        old.setFired(true);
        activity.showJobOffersDialog();
        AlertDialog offers = capture("career_" + tag + "_offers");
        assertEquals("a fired coach has to pick", "", offers.getButton(DialogInterface.BUTTON_NEGATIVE).getText().toString());
        tapRow(offers, 0);
        press(capture("career_" + tag + "_offer"), DialogInterface.BUTTON_NEGATIVE);
        ShadowLooper.idleMainLooper();
        tapRow(top(), 0);
        press(top(), DialogInterface.BUTTON_POSITIVE);
        ShadowLooper.idleMainLooper();

        assertNotSame(old, activity.userTeam);
        assertSame(activity.userTeam, activity.simLeague.userTeam);
        assertSame(coach, activity.userTeam.getHeadCoach());
        assertNotNull("the old school hired someone", old.getHeadCoach());

        tapRow(capture("career_" + tag + "_coordinators"), 1);
        ShadowLooper.idleMainLooper();
        tapRow(top(), 0);
        ShadowLooper.idleMainLooper();
        assertFalse("both jobs are settled", top().isShowing());
        assertEquals(3, activity.userTeam.getOC().contractLength);
        assertEquals(3, activity.userTeam.getDC().contractLength);
    }

    private static AlertDialog top() {
        Dialog d = ShadowDialog.getLatestDialog();
        assertNotNull(d);
        return (AlertDialog) d;
    }

    private static AlertDialog capture(String name) throws Exception {
        ShadowLooper.idleMainLooper();
        AlertDialog d = top();
        assertTrue(name, d.isShowing());
        View root = d.getWindow().getDecorView();
        lay(root);
        ShadowLooper.idleMainLooper();
        lay(root);
        Screenshots.capture(root, name);
        return d;
    }

    private static void press(AlertDialog d, int button) {
        d.getButton(button).performClick();
        ShadowLooper.idleMainLooper();
    }

    private static void tapRow(AlertDialog d, int row) {
        View root = d.getWindow().getDecorView();
        lay(root);
        RecyclerView list = d.findViewById(R.id.listViewDialog);
        RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(row);
        assertNotNull(holder);
        assertTrue(holder.itemView.performClick());
        ShadowLooper.idleMainLooper();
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
