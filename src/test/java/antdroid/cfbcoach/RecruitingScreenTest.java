package antdroid.cfbcoach;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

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

import java.lang.reflect.Field;

import antdroid.cfbcoach.recruiting.RecruitingActivity;
import recruiting.RecruitingPlayerRecord;
import recruiting.RecruitingSessionData;
import simulation.FileSystemResourceProvider;
import simulation.GameUiBridge;
import simulation.League;
import simulation.PlatformResourceProvider;
import simulation.SeasonController;
import simulation.SeasonFlowOrder;
import simulation.SimRandom;
import simulation.SimulationFacade;
import simulation.Team;

import static org.junit.Assert.*;

/**
 * Signing day on the phone: the board on the shared national pool, a prospect's
 * report, the class page, and coming back after Android closed the app.
 */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class RecruitingScreenTest {

    /** A dynasty played headlessly to the recruiting gate, early wave run: the board payload. */
    private static String gatePayload() {
        FileSystemResourceProvider r = new FileSystemResourceProvider(System.getProperty("user.dir"));
        SimRandom.pinNextSeed(0xCF4CL);
        League league = new League(r.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                r.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                r.getString(PlatformResourceProvider.KEY_CONFERENCES),
                r.getString(PlatformResourceProvider.KEY_TEAMS),
                r.getString(PlatformResourceProvider.KEY_BOWLS), false, false);
        league.setPlatformResourceProvider(r);
        Team user = league.getTeamList().get(0);
        user.setupUserCoach("Test Coach");
        league.userTeam = user;
        SeasonController controller = new SeasonController(league, GameUiBridge.NO_OP);
        for (int guard = 0; guard < 80; guard++) {
            if (league.recruitingPhaseActive
                    && SeasonFlowOrder.isRecruitingGate(league.currentWeek, league.regSeasonWeeks)) {
                break;
            }
            controller.advanceWeek();
        }
        assertTrue("reached the recruiting gate", league.recruitingPhaseActive);
        SimulationFacade.prepareCpuRecruiting(league);
        return SimulationFacade.buildRecruitingPayload(user);
    }

    @Test
    public void aSigningDay_dark() throws Exception {
        signingDay(0, "recruiting_dark");
    }

    @Test
    public void aSigningDay_light() throws Exception {
        signingDay(1, "recruiting_light");
    }

    private static void signingDay(int theme, String tag) throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = GameNavigation.createRecruitingIntent(context, gatePayload(), theme);
        String[] left = new String[1];
        try (ActivityScenario<RecruitingActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                RecruitingSessionData session = session(activity);
                draw(activity, tag + "_board");
                assertEquals("the budget shows before anything is spent",
                        activity.getString(R.string.rec_money, session.recruitingBudget), text(activity, R.id.textRecBudget));

                // Tapping a row opens his report under it; scouting keeps it open.
                int open = rowWhere(activity, session, false);
                RecruitingPlayerRecord target = tapRow(activity, open);
                draw(activity, tag + "_report");
                int budget = session.recruitingBudget;
                button(activity, open + 1, R.id.buttonScoutPlayer).performClick();
                assertTrue(session.isScouted(target));
                assertEquals(budget - session.scoutCost(target), session.recruitingBudget);
                draw(activity, tag + "_scouted");
                assertFalse("scouted once", button(activity, open + 1, R.id.buttonScoutPlayer).isEnabled());

                button(activity, open + 1, R.id.buttonRecruitPlayer).performClick();
                press(tag + "_sign", DialogInterface.BUTTON_POSITIVE);
                assertTrue(session.playersRecruited.contains(target));
                assertEquals("1", text(activity, R.id.textRecSigned));

                activity.findViewById(R.id.buttonRecRoster).performClick();
                press(tag + "_class", DialogInterface.BUTTON_POSITIVE);
                left[0] = session.progress();
            });
            scenario.recreate();
            scenario.onActivity(activity -> assertEquals("nothing is lost when Android rebuilds the screen",
                    left[0], session(activity).progress()));
        }
        // The app was closed and the save opened again.
        try (ActivityScenario<RecruitingActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                assertTrue(session(activity).playersRecruited.isEmpty());
                press(tag + "_resume", DialogInterface.BUTTON_POSITIVE);
                assertEquals(left[0], session(activity).progress());
                assertEquals("1", text(activity, R.id.textRecSigned));
            });
        }
    }

    @Test
    public void committedProspects_areMarkedAndCannotBeSigned() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = GameNavigation.createRecruitingIntent(context, gatePayload(), 0);
        try (ActivityScenario<RecruitingActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                RecruitingSessionData session = session(activity);
                assertTrue("the board is the national pool", session.isSharedPool());
                assertTrue(text(activity, R.id.textRecruitSummary), text(activity, R.id.textRecruitSummary).contains(" committed early"));
                ((Spinner) activity.findViewById(R.id.spinnerRec)).setSelection(1); // everyone
                draw(activity, null);

                int row = rowWhere(activity, session, true);
                RecruitingPlayerRecord gone = tapRow(activity, row);
                String school = session.committedTo(gone);
                View report = holder(activity, row + 1);
                assertEquals("Committed to " + school + ".",
                        ((TextView) report.findViewById(R.id.recruitStatus)).getText().toString());
                assertFalse(button(activity, row + 1, R.id.buttonScoutPlayer).isEnabled());
                Button sign = button(activity, row + 1, R.id.buttonRecruitPlayer);
                assertFalse("a committed prospect can't be signed", sign.isEnabled());
                session.recruitingBudget = 1_000_000;
                assertThrows(IllegalStateException.class, () -> session.recruitPlayer(gone));
                assertTrue(session.playersRecruited.isEmpty());
            });
        }
    }

    // ---- helpers --------------------------------------------------------------------

    private static RecyclerView list(RecruitingActivity activity) {
        return activity.findViewById(R.id.recruitList);
    }

    private static int rowWhere(RecruitingActivity activity, RecruitingSessionData s, boolean committed) {
        RecyclerView.Adapter<?> adapter = list(activity).getAdapter();
        for (int i = 0; i < adapter.getItemCount(); i++) {
            RecruitingPlayerRecord r = row(activity, i);
            if (s.isCommittedElsewhere(r) == committed && (committed || s.signingBlockReason(r) == null)) return i;
        }
        throw new AssertionError("no such prospect listed");
    }

    private static RecruitingPlayerRecord row(RecruitingActivity activity, int i) {
        java.util.List<recruiting.RecruitingBoard.Row> rows = field(field(activity, "prospects"), "rows");
        return rows.get(i).recruit();
    }

    private static RecruitingPlayerRecord tapRow(RecruitingActivity activity, int i) {
        RecruitingPlayerRecord r = row(activity, i);
        holder(activity, i).performClick();
        draw(activity, null);
        return r;
    }

    private static View holder(RecruitingActivity activity, int position) {
        RecyclerView list = list(activity);
        if (list.findViewHolderForAdapterPosition(position) == null) list.scrollToPosition(position);
        draw(activity, null);
        return list.findViewHolderForAdapterPosition(position).itemView;
    }

    private static Button button(RecruitingActivity activity, int position, int id) {
        return holder(activity, position).findViewById(id);
    }

    private static void press(String name, int which) {
        ShadowLooper.idleMainLooper();
        Dialog d = ShadowDialog.getLatestDialog();
        assertTrue(name, d instanceof AlertDialog && d.isShowing());
        View root = d.getWindow().getDecorView();
        lay(root);
        ShadowLooper.idleMainLooper();
        lay(root);
        capture(root, name);
        ((AlertDialog) d).getButton(which).performClick();
        ShadowLooper.idleMainLooper();
    }

    private static void draw(RecruitingActivity activity, String name) {
        View root = activity.getWindow().getDecorView();
        for (int i = 0; i < 2; i++) {
            ShadowLooper.idleMainLooper();
            lay(root);
        }
        if (name != null) capture(root, name);
    }

    private static void lay(View root) {
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
    }

    private static void capture(View view, String name) {
        try {
            Screenshots.capture(view, name);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static String text(RecruitingActivity activity, int id) {
        return ((TextView) activity.findViewById(id)).getText().toString();
    }

    private static RecruitingSessionData session(RecruitingActivity activity) {
        return field(activity, "session");
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object owner, String name) {
        try {
            Field f = owner.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return (T) f.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
