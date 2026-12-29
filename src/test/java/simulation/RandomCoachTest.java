package simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import positions.Player;
import recruiting.RecruitingPlayerRecord;
import recruiting.RecruitingSessionData;
import staff.HeadCoach;

/**
 * A coach who answers every question and presses every button at random. Other long runs leave the
 * user passive, so the user's own choices only meet each other here.
 */
public class RandomCoachTest {

    private final Random dice = new Random(12);
    private League league;
    private int signed;

    private final GameUiBridge answers = (GameUiBridge) Proxy.newProxyInstance(GameUiBridge.class.getClassLoader(),
            new Class<?>[]{GameUiBridge.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "transferPlayer" -> answerTransfer((Player) args[0]);
                    case "disciplineAction" -> {
                        int choice = 1 + dice.nextInt(3);
                        league.userTeam.disciplineAction = false;
                        league.userTeam.disciplineAction((Player) args[0], (String) args[1], (Integer) args[choice == 1 ? 3 : 2], choice);
                    }
                    case "showJobOffersDialog" -> lookAtJobs(true);
                    case "showPromotionsDialog" -> lookAtJobs(false);
                    case "showCoordinatorHiringDialog" -> hire(StaffSearch.due(league.userTeam));
                    default -> { }
                }
                return method.getReturnType() == boolean.class ? (Object) false : null;
            });

    private boolean chance(double p) {
        return dice.nextDouble() < p;
    }

    private <T> T any(List<T> list) {
        return list.get(dice.nextInt(list.size()));
    }

    private void answerTransfer(Player p) {
        if (!TransferPortal.isWaiting(league, p) || chance(0.2)) return;
        if (chance(0.5)) TransferPortal.accept(league, p);
        else TransferPortal.decline(league, p);
    }

    private void lookAtJobs(boolean fired) {
        HeadCoach coach = league.userTeam.getHeadCoach();
        if (!fired && !coach.promotionCandidate) return;
        List<CoachMarket.Offer> offers = CoachMarket.offers(league, coach, fired);
        if (fired) assertFalse("a fired coach always has somewhere to go", offers.isEmpty());
        if (!offers.isEmpty() && chance(0.7)) {
            CoachMarket.accept(league, coach, any(offers).team());
            hire(List.of(StaffSearch.Side.values()));
        } else if (!fired) {
            coach.promotionCandidate = false;
        }
    }

    private void hire(List<StaffSearch.Side> sides) {
        for (StaffSearch.Side side : sides) {
            List<StaffSearch.Candidate> list = StaffSearch.candidates(league, league.userTeam, side);
            assertFalse(list.isEmpty());
            if (chance(0.7)) StaffSearch.choose(league, league.userTeam, side, any(list));
        }
    }

    private void pressButtons() {
        Team t = league.userTeam;
        t.setBudgetPlan(BudgetPlan.values()[dice.nextInt(BudgetPlan.values().length)]);
        for (PracticePlan.Section s : new PracticePlan(t).sections()) any(s.choices()).choose().run();
        for (int i = 0; i < 6; i++) {
            Player p = any(t.getAllPlayers());
            if (DepthChart.canMoveUp(t, p)) DepthChart.moveUp(t, p);
        }
        for (int i = 0; i < 25; i++) Redshirts.set(t, any(t.getAllPlayers()), chance(0.8));
        InjuryReportView hurt = new InjuryReportView(t);
        for (Player p : hurt.players()) if (hurt.action(p) != null && chance(0.5)) hurt.toggle(p);
        if (TransferPortal.isOpen(league)) {
            for (Player p : new ArrayList<>(TransferPortal.players(league))) {
                if (TransferPortal.offerProblem(league, p) == null && chance(0.3)) TransferPortal.offer(league, p);
            }
        }
    }

    private void recruit() {
        league.recruitPlayers();
        RecruitingSessionData board = SimulationFacade.prepareRecruitingSession(league.userTeam);
        for (int i = 0; i < 200 && board.canRecruitMore(); i++) {
            RecruitingPlayerRecord r = any(board.availAll);
            if (chance(0.3)) board.scoutPlayer(r);
            if (board.signingBlockReason(r) == null) {
                board.recruitPlayer(r);
                signed++;
            }
        }
        league.finishRecruitingSeason(board.buildRecruitsSaveData());
    }

    @Test
    public void aCareerOfRandomChoices_keepsTheLeagueWhole() {
        PlatformLog.setDebugEnabled(false);
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(12);
        league.careerMode = true;
        league.userTeam.setUserControlled(true);
        SeasonController controller = new SeasonController(league, answers);
        int seasons = 0;
        for (int step = 0; seasons < 5; step++) {
            assertTrue("stuck in week " + league.currentWeek, step < 300);
            if (league.recruitingPhaseActive && SeasonFlowOrder.isRecruitingGate(league.currentWeek, league.regSeasonWeeks)) {
                recruit();
                seasons++;
            } else {
                pressButtons();
                controller.advanceWeek();
                if (league.userTeam.disciplineAction) league.userTeam.suspendPlayerSetup(answers);
            }
            check();
        }
        assertTrue("signed " + signed, signed > 30);
    }

    private void check() {
        String when = "week " + league.currentWeek + " of " + league.getYear();
        assertEquals(when, 1, league.getTeamList().stream().filter(Team::isUserControlled).count());
        assertTrue(when, league.userTeam.isUserControlled());
        boolean season = league.currentWeek >= 1 && league.currentWeek <= league.regSeasonWeeks;
        for (Team t : league.getTeamList()) {
            for (Player p : t.getAllPlayers()) assertEquals(when + " " + p.name, t, p.team);
            assertTrue(when + " " + t.getName(), t.getTeamBudget() >= 0);
            if (!season) continue;
            assertNotNull(when + " " + t.getName(), t.getHeadCoach());
            assertNotNull(when + " " + t.getName(), t.getOC());
            assertNotNull(when + " " + t.getName(), t.getDC());
            for (String position : Team.RECRUIT_POSITIONS) {
                assertFalse(when + " " + t.getName() + " has no " + position, t.getPositionList(position).isEmpty());
            }
        }
        for (String headline : league.getNewsHeadlines()) assertFalse(headline, headline.contains("null"));
    }
}
