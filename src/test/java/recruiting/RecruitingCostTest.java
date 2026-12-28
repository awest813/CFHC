package recruiting;

import org.junit.Test;

import static org.junit.Assert.*;

public class RecruitingCostTest {

    @Test
    public void applyBudgetBonuses_neverProducesNegativeBudget() {
        RecruitingSessionData session = RecruitingSessionData.fromUserTeamInfo(
                "Big East,Test U,TST,5,70%\nEND_TEAM_INFO%\n");
        session.recruitingBudget = 100;
        int before = session.recruitingBudget;
        // minPlayers less than current roster size yields negative recBonus,
        // but Math.max(0, ...) clamps so budget is never reduced.
        session.applyBudgetBonuses(0);
        assertTrue("Budget should never go below initial after applyBudgetBonuses",
                session.recruitingBudget >= before);
    }

    @Test
    public void applyBudgetBonuses_addsPositiveContribution() {
        RecruitingSessionData session = RecruitingSessionData.fromUserTeamInfo(
                "Big East,Test U,TST,5,70%\nEND_TEAM_INFO%\n");
        session.recruitingBudget = 100;
        int before = session.recruitingBudget;
        // minPlayers large enough to produce positive bonus
        session.applyBudgetBonuses(50);
        assertTrue("Budget should increase when large minPlayers is given",
                session.recruitingBudget > before);
    }

}
