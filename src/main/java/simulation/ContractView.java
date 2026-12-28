package simulation;

import java.util.List;

import staff.HeadCoach;

/**
 * The user's contract as the coach screens show it: what was decided, the numbers, and how the school would
 * judge him today.
 *
 * @param outlook what a review would bring now
 * @param asOf    what that outlook means: a review is near, or only what would happen if it were
 * @param due     when that review is, such as "Review after this season"
 */
public record ContractView(String headline, String years, String salary, int approval, JobSecurity status,
                           String outlook, String asOf, String due, List<CoachReview.Factor> factors, boolean fired) {

    public static ContractView of(Team team) {
        HeadCoach hc = team.getHeadCoach();
        if (hc == null) return null;
        int left = Math.max(0, hc.contractLength - hc.contractYear);
        boolean justSigned = team.newContract && hc.contractYear == 0;
        String headline = team.fired ? team.getName() + " has let you go"
                : justSigned && hc.contractLength == CoachReview.PROVE_IT_YEARS ? "Two years to prove yourself"
                : justSigned ? "Extended for " + hc.contractLength + " years"
                : left <= 1 ? "Your contract is up after this season" : left + " years left";
        CoachReview.Verdict today = CoachReview.today(team);
        return new ContractView(headline, left + " of " + hc.contractLength, TeamFinance.salaryStr(team.teamFinance.headCoachSalary()),
                team.teamFinance.getAdApproval(), JobSecurity.of(team), today.text(),
                team.fired ? "Why" : left <= 1 ? "If reviewed today" : "If your contract were up today",
                left <= 1 ? "Review after this season" : "Review in " + left + " seasons", today.factors(), team.fired);
    }

    /** "+3", "−2" or "0". */
    public static String points(int points) {
        return points > 0 ? "+" + points : points < 0 ? "\u2212" + -points : "0";
    }
}
