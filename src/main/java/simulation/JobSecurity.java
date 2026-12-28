package simulation;

import staff.HeadCoach;

/**
 * How safe a head coach's job is, and the one place that decides when a school
 * stops waiting for the contract to run out. Contracts used to be reviewed only
 * near expiry, so a coach could sink a program for five years untouched.
 */
public enum JobSecurity {
    SECURE("Secure", "The program is ahead of where you found it."),
    STABLE("OK", "The athletic director is satisfied for now."),
    UNEASY("Unsafe", "The program has slipped since you signed. A better season would settle nerves."),
    HOT_SEAT("Hot Seat", "Another poor season could cost you the job.");

    /** Seasons a school gives a coach before it will pay to end the contract. */
    static final int MIN_SEASONS_BEFORE_BUYOUT = 2;
    /** Prestige lost since signing at which a school considers a buyout. */
    static final int COLLAPSE_POINTS = 4;
    /** The season has to be a poor one too: AD approval below this. */
    static final int BUYOUT_APPROVAL = 45;
    /** Largest share of the athletic budget a school will spend on a buyout. */
    static final double BUYOUT_BUDGET_SHARE = 0.75;
    private static final int UNEASY_POINTS = 3;
    /** Nobody loses his job right after a season with this many wins and a rising program. */
    static final int SAFE_WINS = 9;
    /** Prestige gained in one season that counts as a turnaround. */
    private static final int TURNAROUND_POINTS = 3;

    private final String label;
    private final String note;

    JobSecurity(String label, String note) {
        this.label = label;
        this.note = note;
    }

    public String label() {
        return label;
    }

    public String note() {
        return note;
    }

    /** Where {@code team}'s head coach stands. */
    public static JobSecurity of(Team team) {
        HeadCoach hc = team.getHeadCoach();
        if (hc == null) {
            return STABLE;
        }
        int gained = team.getTeamPrestige() - hc.baselinePrestige;
        // One season short of the grace period counts: the next one is the test.
        boolean buyoutLooming = gained <= -COLLAPSE_POINTS
                && hc.contractYear + 1 >= MIN_SEASONS_BEFORE_BUYOUT;
        if (League.onHotSeat(team) || buyoutLooming) {
            return HOT_SEAT;
        }
        if (gained <= -UNEASY_POINTS) {
            return UNEASY;
        }
        return gained >= UNEASY_POINTS ? SECURE : STABLE;
    }

    /**
     * Whether the school buys out a coach with years left: the program has
     * collapsed since he signed, this season did not help, and it can afford it.
     */
    static boolean warrantsBuyout(Team team, int prestigeGained) {
        HeadCoach hc = team.getHeadCoach();
        return hc.contractYear >= MIN_SEASONS_BEFORE_BUYOUT
                && prestigeGained <= -COLLAPSE_POINTS
                && team.teamFinance.getAdApproval() < BUYOUT_APPROVAL
                && team.teamFinance.buyoutCharge(hc) <= team.getTeamBudget() * BUYOUT_BUDGET_SHARE;
    }

    /**
     * Still below where the coach started, but clearly up this season: the school argues about a short
     * new deal. A coach who is ahead of where he started is simply renewed.
     */
    static boolean isTurningAround(Team team, int prestigeGained) {
        return prestigeGained < 0
                && team.getTeamPrestige() - team.getTeamPrestigeStart() >= TURNAROUND_POINTS;
    }
}
