package antdroid.cfbcoach;

import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import simulation.CoachAgenda;
import simulation.Team;

import static org.junit.Assert.*;

/** Getting around from the phone's home page: tabs, the to-do list, and the Depth Chart button. */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class HomeNavigationTest {

    private interface Check {
        void on(MainActivity activity);
    }

    private static void run(Check check) throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(
                LeagueFixture.mainIntent(ApplicationProvider.getApplicationContext(), 0))) {
            scenario.onActivity(activity -> {
                closeDialogs();
                check.on(activity);
            });
        }
    }

    @Test
    public void tabs_openTheirPageAndFollowTheDrawer() throws Exception {
        run(activity -> {
            BottomNavigationView tabs = activity.findViewById(R.id.mainTabs);
            tabs.setSelectedItemId(R.id.nav_roster);
            ShadowLooper.idleMainLooper();
            assertEquals(R.id.nav_roster, tabs.getSelectedItemId());
            assertEquals("Roster", title(activity));

            activity.onNavigationItemSelected(tabs.getMenu().findItem(R.id.nav_schedule));
            assertEquals(R.id.nav_schedule, tabs.getSelectedItemId());

            activity.updateRankings(); // a page with no tab of its own
            assertEquals(R.id.tab_more, tabs.getSelectedItemId());
        });
    }

    @Test
    public void more_opensTheMenuAndKeepsThePage() throws Exception {
        run(activity -> {
            BottomNavigationView tabs = activity.findViewById(R.id.mainTabs);
            tabs.setSelectedItemId(R.id.tab_more);
            DrawerLayout drawer = activity.findViewById(R.id.drawer_layout);
            for (int i = 0; i < 40; i++) { // nothing draws frames here, so step the slide by hand
                ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS);
                drawer.computeScroll();
            }
            assertTrue(drawer.isDrawerOpen(GravityCompat.START));
            assertEquals("the page did not change", R.id.nav_home, tabs.getSelectedItemId());
        });
    }

    @Test
    public void depthChartButton_opensTheDepthChart() throws Exception {
        run(activity -> {
            TextView button = activity.findViewById(R.id.buttonDepthChart);
            assertEquals("Depth Chart", button.getText().toString());
            button.performClick();
            ShadowLooper.idleMainLooper();
            assertTrue(ShadowDialog.getLatestDialog().isShowing());
            closeDialogs();
        });
    }

    @Test
    public void home_listsEveryAgendaItem_andEachRowOpensSomething() throws Exception {
        run(activity -> {
            int items = CoachAgenda.of(activity.simLeague).size();
            assertTrue("the preseason has things to decide", items > 0);
            for (int i = 0; i < items; i++) {
                ViewGroup rows = home(activity).findViewById(R.id.home_agenda_rows);
                assertEquals(items, rows.getChildCount());
                rows.getChildAt(i).performClick();
                ShadowLooper.idleMainLooper();
                Dialog d = ShadowDialog.getLatestDialog();
                assertTrue("row " + i, d != null && d.isShowing());
                closeDialogs();
            }
        });
    }

    @Test
    public void anotherTeamsHome_hasNoToDoList_andAnAmpersandInTheNameIsHarmless() throws Exception {
        run(activity -> {
            Team other = null;
            for (Team t : activity.simLeague.getTeamList()) if (t.getName().equals("Texas A&M")) other = t;
            assertNotNull(other);
            assertNotSame(activity.userTeam, other);
            activity.examineTeam(other.getName());
            View home = home(activity);
            assertEquals(View.GONE, home.findViewById(R.id.home_agenda_card).getVisibility());
            assertEquals("None", ((TextView) home.findViewById(R.id.home_suspensions)).getText().toString());
            assertTrue(((TextView) home.findViewById(R.id.home_next_ratings)).getText().toString().startsWith("0-0"));
        });
    }

    @Test
    public void coachProgram_buysASkillFromItsRow_andOnlyWhenAffordable() throws Exception {
        run(activity -> {
            staff.Staff coach = activity.userTeam.getHeadCoach();
            coach.coachSkillRanksBits = 0;
            coach.coachSkillXp = 100; // one first rank (40) leaves 60: enough for another first rank, not a second (78)
            CoachProgramDialogController.show(activity, activity.userTeam);
            ShadowLooper.idleMainLooper();
            ViewGroup skills = ShadowDialog.getLatestDialog().findViewById(R.id.listCoachSkills);
            assertEquals(simulation.CoachSkills.BRANCH_COUNT, skills.getChildCount());

            skills.getChildAt(1).findViewById(R.id.skillUpgrade).performClick();
            assertEquals(1, simulation.CoachSkills.getRank(coach.coachSkillRanksBits, 1));
            assertEquals(60, coach.coachSkillXp);
            assertEquals("1/3", ((TextView) skills.getChildAt(1).findViewById(R.id.skillRank)).getText().toString());
            assertFalse(skills.getChildAt(1).findViewById(R.id.skillUpgrade).isEnabled());
            assertTrue(skills.getChildAt(0).findViewById(R.id.skillUpgrade).isEnabled());
        });
    }

    private static String title(MainActivity activity) {
        return ((TextView) activity.findViewById(R.id.mainPageTitle)).getText().toString();
    }

    private static View home(MainActivity activity) {
        layout(activity);
        return ((RecyclerView) activity.findViewById(R.id.mainList)).getChildAt(0);
    }

    private static void layout(MainActivity activity) {
        ShadowLooper.idleMainLooper();
        View root = activity.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
    }

    private static void closeDialogs() {
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 10; i++) {
            Dialog d = ShadowDialog.getLatestDialog();
            if (d == null || !d.isShowing()) return;
            d.dismiss();
            ShadowLooper.idleMainLooper();
        }
    }
}
