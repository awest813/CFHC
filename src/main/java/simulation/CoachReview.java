package simulation;

import java.util.ArrayList;
import java.util.List;

import staff.HeadCoach;

/**
 * How a school judges its head coach when his contract comes up. The same points decide every review, and
 * the coach screens show them all year, so a firing or an extension never comes out of nowhere.
 */
public final class CoachReview {

    /** Past this age the user is asked each year whether he goes on. */
    public static final int RETIREMENT_AGE = 67;

    public enum Outcome { EXTEND, PROVE_IT, DISMISS }

    /** One reason for or against, in the coach's favour when {@code points} is positive. */
    public record Factor(String text, int points) {
    }

    /** @param years length of the new contract, 0 when he is dismissed */
    public record Verdict(Outcome outcome, int years, int score, List<Factor> factors) {
        /** What the school would do, as a sentence. */
        public String text() {
            return switch (outcome) {
                case EXTEND -> "A new " + years + "-year contract";
                case PROVE_IT -> "A " + years + "-year deal to prove himself";
                case DISMISS -> "Dismissal";
            };
        }
    }

    static final int PROVE_IT_YEARS = 2;
    /** Total points at or below which a coach who has lost ground is let go. */
    private static final int DISMISS_SCORE = -2;
    /** A coach who did not lose more than he won gets the benefit of the doubt down to here. */
    private static final int DISMISS_SCORE_EVEN_SEASON = -4;
    /** Points that earn a new contract before the old one is up. */
    static final int EARLY_EXTENSION_SCORE = 6;
    private static final int STANDING_STEP = 12;
    private static final int STANDING_MAX = 3;
    private static final int SEASON_MAX = 2;

    private CoachReview() {
    }

    /** The review of {@code team}'s head coach with {@code gained} prestige points since he signed. */
    static Verdict of(Team team, int gained) {
        List<Factor> factors = new ArrayList<>();
        factors.add(new Factor(gained == 0 ? "The program stands where it did when you signed"
                : "Prestige " + (gained > 0 ? "up " : "down ") + Math.abs(gained) + " since you signed", gained));

        int finish = team.getRankTeamPollScore();
        int standing = team.getRankTeamPrestige();
        if (team.getWins() + team.getLosses() > 0 && finish > 0 && standing > 0) {
            int points = Math.max(-STANDING_MAX, Math.min(STANDING_MAX, (standing - finish) / STANDING_STEP));
            factors.add(new Factor("Ranked #" + finish + "; the program ranks #" + standing, points));
        }
        int margin = team.getWins() - team.getLosses();
        if (team.getWins() + team.getLosses() > 0) {
            factors.add(new Factor(team.getWins() + "-" + team.getLosses() + " this season",
                    Math.max(-SEASON_MAX, Math.min(SEASON_MAX, margin / 3))));
        }
        if ("CC".equals(team.confChampion)) factors.add(new Factor("Conference champions", 2));
        if ("NCW".equals(team.natChampWL)) factors.add(new Factor("National champions", 12));
        else if ("NCL".equals(team.natChampWL)) factors.add(new Factor("Played for the national title", 5));

        int score = 0;
        for (Factor f : factors) score += f.points();
        Outcome outcome = outcome(team, gained, score);
        int years = switch (outcome) {
            case EXTEND -> score >= 14 ? 7 : score >= 9 ? 5 : score >= 4 ? 4 : 3;
            case PROVE_IT -> PROVE_IT_YEARS;
            case DISMISS -> 0;
        };
        return new Verdict(outcome, years, score, factors);
    }

    private static Outcome outcome(Team team, int gained, int score) {
        if (gained >= 0 || score >= 0) return Outcome.EXTEND;
        boolean safe = JobSecurity.isTurningAround(team, gained) || team.getWins() >= JobSecurity.SAFE_WINS;
        int limit = team.getWins() < team.getLosses() ? DISMISS_SCORE : DISMISS_SCORE_EVEN_SEASON;
        return score <= limit && !safe ? Outcome.DISMISS : Outcome.PROVE_IT;
    }

    /** Whether the school sits down with him this offseason: the deal is up, or he has earned a new one early. */
    static boolean isDue(Team team, Verdict verdict) {
        HeadCoach hc = team.getHeadCoach();
        int left = hc.contractLength - hc.contractYear;
        return left <= 0
                || left <= 2 && verdict.score() >= EARLY_EXTENSION_SCORE
                || left <= 4 && "NCW".equals(team.natChampWL);
    }

    /**
     * The review as it would go today. During the season the prestige this season is heading for counts,
     * as it will when the books close.
     */
    public static Verdict today(Team team) {
        HeadCoach hc = team.getHeadCoach();
        if (hc == null) return new Verdict(Outcome.EXTEND, 0, 0, List.of());
        int prestige = team.getTeamPrestige();
        int summary = SeasonFlowOrder.seasonSummaryWeek(team.league.regSeasonWeeks);
        boolean booked = team.league.currentWeek > summary
                || team.league.currentWeek == summary && team.isSeasonPrestigeBooked();
        if (!booked && team.getWins() + team.getLosses() > 0) prestige = team.calcSeasonPrestige()[0];
        return of(team, prestige - hc.baselinePrestige);
    }
}
