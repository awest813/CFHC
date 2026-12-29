package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** The arranged news page: nothing lost, nothing repeated, your team first. */
public class NewsPageTest {

    private League league;

    @Before
    public void setUp() {
        PlatformLog.setDebugEnabled(false);
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(4711);
        league.userTeam.setUserControlled(true);
    }

    private void playTo(int week) {
        GameUiBridge bridge = (GameUiBridge) Proxy.newProxyInstance(GameUiBridge.class.getClassLoader(),
                new Class<?>[]{GameUiBridge.class}, (p, m, a) -> {
                    if (m.getReturnType() == boolean.class) return false;
                    return m.getReturnType() == int.class ? (Object) 0 : null;
                });
        SeasonController controller = new SeasonController(league, bridge);
        for (int i = 0; i < 80 && league.currentWeek < week; i++) controller.advanceWeek();
        assertEquals(week, league.currentWeek);
    }

    private static List<NewsPage.Story> stories(List<NewsPage.Section> page) {
        List<NewsPage.Story> out = new ArrayList<>();
        page.forEach(s -> out.addAll(s.stories()));
        return out;
    }

    /** Old sentences a list line should have shortened; seeing one means a story and its pattern drifted apart. */
    private static final String UNSHORTENED = ".*(was able to pull off|played an absolutely|their first loss of|will compete with"
            + "|took care of business|surprised many|has fired their|After an extensive|hopes to continue|has announced his transfer"
            + "|has entered the transfer|was suspended from|television contract has|additional 2-year|let go of their|has struggled over|future is in jeopardy|building a strong program|stadium expansion|, winning \\d).*";

    @Test
    public void everyStoryOfASeason_isOnItsPage_asAShortLineOrWhole() {
        for (PlayoffFormat format : PlayoffFormat.values()) {
            setUp();
            league.playoffFormat = format;
            playTo(league.regSeasonWeeks + 12);
            for (int p = 0; p < league.getNewsStories().size(); p++) {
                List<String> raw = league.getNewsStories().get(p);
                List<NewsPage.Section> page = NewsPage.of(league, p);
                assertEquals(raw.isEmpty(), page.isEmpty());
                assertEquals("one card per section", page.size(), page.stream().map(NewsPage.Section::title).distinct().count());
                for (NewsPage.Section s : page) {
                    assertEquals(s.title() + " repeats a headline", s.stories().size(),
                            s.stories().stream().map(NewsPage.Story::title).distinct().count());
                }
                int listed = 0;
                int whole = 0;
                for (NewsPage.Story story : stories(page)) {
                    assertFalse(story.title(), story.text().isEmpty() && story.lines().isEmpty());
                    assertTrue(story.title(), new HashSet<>(story.lines()).containsAll(story.shortList()));
                    assertFalse(story.title() + story.text(), story.text().contains("\n"));
                    for (NewsPage.Line line : story.lines()) {
                        assertFalse(line.text(), line.text().isBlank() || line.text().contains("\n"));
                        assertFalse(line.text(), line.text().matches(UNSHORTENED));
                    }
                    if (raw.stream().filter(r -> r.startsWith("Injury Report>") || r.startsWith("Medical Redshirt>")).count() > 0
                            && story.title().equals("Injuries")) listed += story.lines().size();
                    if (story.title().startsWith("Injury Report")) whole++;
                }
                assertEquals("injuries on page " + p, raw.stream()
                        .filter(r -> r.startsWith("Injury Report>") || r.startsWith("Medical Redshirt>")).count(), listed);
                assertEquals(0, whole);
            }
        }
    }

    @Test
    public void pages_skipEmptyWeeks_andEndWithTheLatestNews() {
        assertEquals(List.of(0), NewsPage.pages(league));
        playTo(1); // nothing has been filed for the opening week
        assertEquals(List.of(0), NewsPage.pages(league));
        playTo(4);
        assertEquals(List.of(0, 2, 3, 4), NewsPage.pages(league));
    }

    @Test
    public void yourTeam_comesFirst_evenBelowTheCutOfALongList() {
        String mine = league.userTeam.getName();
        for (int i = 0; i < 12; i++) league.addNewsStory(5, "Injury Report>Auburn QB Man " + (char) ('A' + i) + " suffered a sprain and will miss 4 weeks.");
        league.addNewsStory(5, "Injury Report>" + mine + " LB Joe Fox suffered a torn ACL and is out for the season.");
        league.addNewsStory(5, "New Top 25 Released>\n" + String.join("\n", java.util.Collections.nCopies(24, "1. Auburn (3-0)")) + "\n25. " + mine + " (2-1)");
        List<NewsPage.Section> page = NewsPage.of(league, 5);

        assertEquals(mine, page.get(0).title());
        assertEquals("Injuries", page.get(0).stories().get(0).title());
        NewsPage.Story others = page.get(2).stories().get(0);
        assertEquals(12, others.lines().size());
        assertTrue(others.isLong());
        assertEquals(6, others.shortList().size());
        NewsPage.Story poll = page.get(1).stories().get(0);
        assertEquals("Top 25", poll.title());
        assertEquals("25. " + mine + " (2-1)", poll.shortList().get(poll.shortList().size() - 1).text());
        assertTrue(poll.shortList().get(poll.shortList().size() - 1).yours());
    }

    @Test
    public void aMention_isNotALongerSchoolName_orAPersonsName() {
        pick("Miami");
        NewsPage.TeamMention miami = new NewsPage.TeamMention(league);
        assertTrue(miami.in("#5 Miami beat #6 Stanford, 55-53"));
        assertTrue(miami.in("Congratulations Miami!"));
        assertTrue(miami.in("Miami DL Alexander Meadows suffered a separated shoulder."));
        assertFalse(miami.in("Miami OH OC Hudson Collins was let go"));
        assertTrue(miami.in("Miami OH lost to Miami."));
        pick("Rice");
        NewsPage.TeamMention rice = new NewsPage.TeamMention(league);
        assertFalse(rice.in("So QB Kamar Rice (82) has announced his transfer to New Mexico."));
        assertTrue(rice.in("So QB Kamar Rice (82) has announced his transfer to Rice."));
    }

    private void pick(String name) {
        league.userTeam = league.findTeam(name);
        assertEquals(name, league.userTeam.getName());
    }

    @Test
    public void hotSeatsAndStadiums_areLists_oldWordingIncluded() {
        league.addNewsStory(5, "Coaching Hot Seat: Navy>Head Coach Pat Booth's future is in jeopardy at #127 Navy (1-6). The coach started badly.");
        league.addNewsStory(5, "Coaching Hot Seat: Rice>Head Coach Sam Hill has struggled over the course of his current contract with #90 Rice (0-0)"
                + " and has failed to raise the team prestige. Because this is his final contract year, the team will be evaluating.");
        league.addNewsStory(5, "Coaching Hot Seat: UCLA>Head Coach Al Day has struggled over the course of this contract with #40 UCLA (0-0)"
                + " and has failed to raise the team prestige. The contract has years left, but the school is ready.");
        league.addNewsStory(5, "Stadium Expansion: Army>Army has finished a stadium expansion, raising capacity to 59,000 seats.");
        league.addNewsStory(5, "Stadium Expansion: BYU>BYU has finished a stadium expansion, raising capacity to 71,000 seats.");
        List<String> lines = stories(NewsPage.of(league, 5)).stream().flatMap(s -> s.lines().stream()).map(NewsPage.Line::text)
                .collect(java.util.stream.Collectors.toList());
        assertEquals(List.of("#127 Navy (1-6): Pat Booth", "#90 Rice: Sam Hill, final year of the contract",
                "#40 UCLA: Al Day, could be bought out", "Army: 59,000 seats", "BYU: 71,000 seats"), lines);
    }

    @Test
    public void aWinningCoach_isNotInJeopardyAtMidseason() {
        playTo(8);
        for (String story : league.getNewsStories().get(8)) {
            if (!story.startsWith("Coaching Hot Seat: ")) continue;
            java.util.regex.Matcher record = java.util.regex.Pattern.compile("\\((\\d+)-(\\d+)\\)").matcher(story);
            assertTrue(story, record.find());
            int losses = Integer.parseInt(record.group(2));
            assertTrue(story, losses >= Integer.parseInt(record.group(1)) || losses >= 3);
        }
    }

    @Test
    public void aStoryWordedAnotherWay_isKeptAsItIs() {
        league.addNewsStory(5, "Upset! A beats B>An older save told it differently.");
        league.addNewsStory(5, "Something New!>Nobody has seen this headline before.");
        List<NewsPage.Story> stories = stories(NewsPage.of(league, 5));
        assertEquals("Something New!", stories.get(0).title());
        assertEquals("An older save told it differently.", stories.get(1).lines().get(0).text());
    }

    @Test
    public void paragraphs_stayProse_andListsStayLists() {
        league.addNewsStory(5, "Season Goals>Welcome to the season, Coach!\n\nYou should finish 4th in the ACC.\n\nYour contract has 2 years left.");
        league.addNewsStory(5, "Season Summary>Alabama won the title.\n\nBoston College\nRecord: 4-8\nFinal rank: #72");
        List<NewsPage.Story> stories = stories(NewsPage.of(league, 5));
        assertTrue(stories.get(0).lines().isEmpty());
        assertEquals(3, stories.get(0).text().split("\n").length);
        assertEquals(3, stories.get(1).lines().size() + (stories.get(1).text().isEmpty() ? -1 : 0));
    }

    @Test
    public void anAwardLine_leavesOutZeros() {
        assertEquals("61 tackles, 5 sacks and 1 fumble recovery", AwardText.defense(61, 5, 1));
        assertEquals("61 tackles and 1 sack", AwardText.defense(61, 1, 0));
        assertEquals("61 tackles and 2 fumble recoveries", AwardText.defense(61, 0, 2));
        assertEquals("61 tackles", AwardText.defense(61, 0, 0));
    }

    @Test
    public void aSpotlight_leavesOutWhatThePlayerHasNotDone() {
        playTo(12);
        long spotlights = 0;
        for (List<String> page : league.getNewsStories()) {
            for (String s : page) {
                if (!s.startsWith("Player Spotlight>")) continue;
                spotlights++;
                assertFalse(s, s.matches(".*(?<!-)\\b0 .*")); // a 9-0 record may stand
            }
        }
        assertEquals(7, spotlights);
    }
}
