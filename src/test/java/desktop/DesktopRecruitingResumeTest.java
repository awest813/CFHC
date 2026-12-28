package desktop;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import recruiting.RecruitingBoard;
import recruiting.RecruitingSessionData;
import simulation.GameUiBridge;
import simulation.League;
import simulation.PlatformResourceProvider;
import simulation.SeasonController;
import simulation.SeasonFlowOrder;
import simulation.SimRandom;
import simulation.Team;

import static org.junit.Assert.*;

/** Saving on signing day and coming back later. */
public class DesktopRecruitingResumeTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    static League atTheGate() {
        DesktopResourceProvider r = new DesktopResourceProvider(System.getProperty("user.dir"));
        SimRandom.pinNextSeed(77L);
        League league = new League(r.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                r.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), r.getString(PlatformResourceProvider.KEY_CONFERENCES),
                r.getString(PlatformResourceProvider.KEY_TEAMS), r.getString(PlatformResourceProvider.KEY_BOWLS), false, false);
        league.setPlatformResourceProvider(r);
        Team user = league.getTeamList().get(0);
        user.setupUserCoach("Test Coach");
        user.setUserControlled(true);
        league.userTeam = user;
        SeasonController quiet = new SeasonController(league, GameUiBridge.NO_OP);
        for (int i = 0; i < 80 && league.currentWeek < SeasonFlowOrder.recruitingWeek(league.regSeasonWeeks); i++) quiet.advanceWeek();
        return league;
    }

    static League reload(League league, File save) throws Exception {
        assertTrue(league.saveLeague(save));
        DesktopResourceProvider r = new DesktopResourceProvider(System.getProperty("user.dir"));
        League loaded = new League(save, r.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                r.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES), GameUiBridge.NO_OP, false);
        loaded.setPlatformResourceProvider(r);
        return loaded;
    }

    @Test
    public void aSaveMadeOnSigningDay_canStillFinishRecruiting() throws Exception {
        League league = atTheGate();
        DesktopUiBridge bridge = new DesktopUiBridge(null, league);
        new SeasonController(league, bridge).advanceWeek();
        assertTrue(bridge.isAwaitingDockedRecruiting());

        League loaded = reload(league, tmp.newFile("gate.cfb"));
        DesktopUiBridge after = new DesktopUiBridge(null, loaded);
        new SeasonController(loaded, after).advanceWeek();
        assertTrue("signing day is still on", after.isAwaitingDockedRecruiting());
        after.completeDockedRecruiting("END_RECRUITS%\n");
        assertTrue(after.isNewSeasonPending());
        int year = loaded.getYear();
        loaded.startNextSeason();
        assertEquals(0, loaded.currentWeek);
        assertEquals(year, loaded.getYear());
        assertFalse("the new season does not wait for a class", new DesktopUiBridge(null, loaded).isAwaitingDockedRecruiting());
    }

    @Test
    public void whatWasSignedAndScouted_isSavedWithTheLeague() throws Exception {
        League league = atTheGate();
        league.recruitPlayers();
        File save = new File(tmp.getRoot(), "mine.cfb");
        DesktopRecruitingSessionStore store = new DesktopRecruitingSessionStore();
        assertNull(store.session());
        RecruitingSessionData s = store.open(league, null);
        assertSame("one board per signing day", s, store.open(league, null));
        List<RecruitingBoard.Row> open = new RecruitingBoard(s).rows(1, RecruitingBoard.Order.CHEAPEST, true);
        assertTrue(s.scoutPlayer(open.get(1).recruit()));
        s.recruitPlayer(open.get(0).recruit());
        League loaded = reload(league, save);
        assertTrue(store.saved(save));
        s.recruitPlayer(new RecruitingBoard(s).rows(1, RecruitingBoard.Order.CHEAPEST, true).get(0).recruit()); // not saved

        RecruitingSessionData back = new DesktopRecruitingSessionStore().open(loaded, save);
        assertEquals(List.of(open.get(0).recruit()), back.playersRecruited);
        assertTrue(back.isScouted(open.get(1).recruit()));
        assertEquals(s.recruitingBudget + s.playersRecruited.get(1).cost(), back.recruitingBudget);

        // Finished, but the save on disk is still the one from signing day.
        store.close();
        assertTrue(DesktopRecruitingSessionStore.progressFile(save).isFile());
        assertTrue(store.saved(save));
        assertFalse("nothing left to come back to", DesktopRecruitingSessionStore.progressFile(save).isFile());
    }

    @Test
    public void aProgressFileFromAnotherBoard_isIgnored() throws Exception {
        League league = atTheGate();
        File save = new File(tmp.getRoot(), "other.cfb");
        Files.writeString(DesktopRecruitingSessionStore.progressFile(save).toPath(), "CFHC_RECRUITING_CHECKPOINT_v1\nbudget=3\n");
        RecruitingSessionData s = new DesktopRecruitingSessionStore().open(league, save);
        assertTrue(s.playersRecruited.isEmpty());
        assertTrue(s.recruitingBudget > 3);
    }
}
