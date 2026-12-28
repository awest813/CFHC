package antdroid.cfbcoach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import simulation.NewsPage;
import ui.NewsPageList;
import ui.RowAdapter.RowHolder;

/** A long list on the News page opens in full when its card is tapped, and closes again. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NewsScreenTest {

    @Test
    public void tappingALongStory_showsAllOfIt_andBack() throws Exception {
        List<NewsPage.Line> lines = new ArrayList<>();
        for (int i = 1; i <= 9; i++) lines.add(new NewsPage.Line("Line " + i, i == 9));
        NewsPage.Story longStory = new NewsPage.Story("Injuries", "", lines, 3);
        NewsPage.Story shortStory = new NewsPage.Story("Dismissed", "", lines.subList(0, 2), 3);

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(
                LeagueFixture.mainIntentAtWeek(ApplicationProvider.getApplicationContext(), 0, 1, true))) {
            scenario.onActivity(activity -> {
                NewsPageList list = new NewsPageList(activity);
                list.show(List.of(new NewsPage.Section("Players", List.of(longStory, shortStory))), "Boston College");
                ViewGroup parent = new FrameLayout(activity);
                RowHolder row = list.onCreateViewHolder(parent, 0);

                list.onBindViewHolder(row, 0);
                assertEquals("three lines and your team's", 4, lineCount(row));
                assertEquals("Show all 9", ((TextView) row.view(R.id.newsMore)).getText().toString());

                assertTrue(row.view(R.id.newsCard).performClick());
                list.onBindViewHolder(row, 0);
                assertEquals(9, lineCount(row));
                assertEquals("Show less", ((TextView) row.view(R.id.newsMore)).getText().toString());

                assertTrue(row.view(R.id.newsCard).performClick());
                list.onBindViewHolder(row, 0);
                assertEquals(4, lineCount(row));

                // The same row reused for a short story must not stay tappable.
                list.onBindViewHolder(row, 1);
                assertEquals(View.GONE, row.view(R.id.newsMore).getVisibility());
                assertEquals(View.GONE, row.view(R.id.newsSection).getVisibility());
                assertTrue(!row.view(R.id.newsCard).isClickable());
            });
        }
    }

    private static int lineCount(RowHolder row) {
        return ((TextView) row.view(R.id.newsLines)).getText().toString().split("\n").length;
    }
}
