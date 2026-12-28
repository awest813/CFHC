package simulation;

import java.util.Locale;

import staff.HeadCoach;

/**
 * How a program turns its athletic budget into facilities, NIL tiers and
 * stadium seats, and what the seats earn back.
 *
 * <p>Spending used to be automatic and identical everywhere (facilities, then
 * NIL, then a stadium no budget could ever reach), so every program climbed the
 * same ladder in step. Each program now follows a {@link BudgetPlan}: the user
 * picks one, CPU programs take the one that suits their head coach and gate.
 */
public final class AthleticDepartment {

    /** One thing an athletic department can build. */
    public enum Project { FACILITIES, NIL, STADIUM }

    static final int FACILITY_COST_STEP = 17500;
    static final int STADIUM_COST_STEP = 16000;
    public static final int STADIUM_MAX_TIER = 5;
    /** Stadium tier from which the building itself adds to the home crowd. */
    public static final int LOUD_STADIUM_TIER = 3;
    /** Seats in the stadium every program starts with (tier 1). */
    static final int BASE_CAPACITY = 47000;
    /**
     * A focused plan funds another project only if this share of its own next
     * step is still in the bank afterwards.
     */
    static final double FOCUS_RESERVE = 0.5;
    /** A head coach's recruiting rating this far from the league average steers a CPU budget. */
    private static final int RECRUITING_GAP = 10;
    /** CPU programs chase seats once demand is this far past capacity. */
    private static final double SOLD_OUT_RATIO = 1.1;

    private AthleticDepartment() {
    }

    /** Level of {@code project} the program has now. */
    public static int level(Team team, Project project) {
        return switch (project) {
            case FACILITIES -> team.getTeamFacilities();
            case NIL -> team.getNilCollectiveLevel();
            case STADIUM -> team.getTeamStadium();
        };
    }

    /** Cost of the next step, or 0 when the project is maxed out. */
    public static int nextCost(Team team, Project project) {
        int next = level(team, project) + 1;
        return switch (project) {
            case FACILITIES -> FACILITY_COST_STEP * next;
            case NIL -> League.nilCollectiveUpgradeCost(next);
            case STADIUM -> next > STADIUM_MAX_TIER ? 0 : STADIUM_COST_STEP * next;
        };
    }

    /**
     * Whether the project has a next step worth building: not maxed out, and for
     * a stadium only when more fans want in than there are seats.
     */
    public static boolean isOpen(Team team, Project project) {
        if (nextCost(team, project) <= 0) {
            return false;
        }
        return project != Project.STADIUM || ticketDemand(team) > team.getStadiumCapacity();
    }

    /** Fans who would buy a ticket to a regular home game, from prestige and this season's record. */
    public static int ticketDemand(Team team) {
        int games = team.getWins() + team.getLosses();
        double winPct = games > 0 ? team.getWins() / (double) games : 0.5;
        return (int) Math.round(13000 + team.getTeamPrestige() * 650 + 8000 * winPct);
    }

    /**
     * Home-gate multiplier for {@code demand} fans: revenue follows the seats
     * actually sold. (It used to follow the percentage of the stadium filled, so
     * an expansion lowered the gate.)
     */
    static double gateMultiplier(Team home, int demand) {
        int fans = Math.min(demand, home.getStadiumCapacity());
        return 0.25 + 0.90 * fans / BASE_CAPACITY;
    }

    /** Builds one step of {@code project} if the budget covers it. */
    static boolean fund(Team team, Project project) {
        int cost = nextCost(team, project);
        if (!isOpen(team, project) || team.getTeamBudget() <= cost) {
            return false;
        }
        team.setTeamBudget(team.getTeamBudget() - cost);
        switch (project) {
            case FACILITIES -> {
                int next = team.getTeamFacilities() + 1;
                team.setTeamFacilities(next);
                team.setFacilityUpgrade(true);
                team.setTeamPrestige(Team.applyPrestigeGain(team.getTeamPrestige(), next));
                if (team.getHeadCoach() != null) {
                    team.getHeadCoach().baselinePrestige += next;
                }
            }
            case NIL -> {
                team.setNilCollectiveLevel(team.getNilCollectiveLevel() + 1);
                team.nilCollectiveUpgrade = true;
                team.setTeamPrestige(Team.applyPrestigeGain(team.getTeamPrestige(), 1));
            }
            case STADIUM -> {
                team.setTeamStadium(team.getTeamStadium() + 1);
                League league = team.league;
                league.addNewsStory(league.currentWeek, "Stadium Expansion: " + team.getName() + ">" + team.getName()
                        + " has finished a stadium expansion, raising capacity to "
                        + String.format(Locale.ROOT, "%,d", team.getStadiumCapacity()) + " seats.");
                league.addNewsHeadline(team.getName() + " expands its stadium to "
                        + String.format(Locale.ROOT, "%,d", team.getStadiumCapacity()) + " seats.");
            }
        }
        return true;
    }

    /** Spends one offseason's budget on the program's plan: at most one step of each project. */
    static void invest(Team team) {
        team.setFacilityUpgrade(false);
        team.nilCollectiveUpgrade = false;
        Project focus = activeFocus(team);
        if (focus != null) {
            fund(team, focus);
        }
        int reserve = (int) (earmark(team) * FOCUS_RESERVE);
        for (Project project : Project.values()) {
            if (project != focus && team.getTeamBudget() - nextCost(team, project) >= reserve) {
                fund(team, project);
            }
        }
    }

    /** The plan's focus while it still has something to build, else null. */
    private static Project activeFocus(Team team) {
        Project focus = team.getBudgetPlan().focus();
        return focus != null && isOpen(team, focus) ? focus : null;
    }

    /** Money the plan is saving toward its next step; offseason department spending leaves it alone. */
    static int earmark(Team team) {
        Project focus = activeFocus(team);
        return focus == null ? 0 : nextCost(team, focus);
    }

    /**
     * The plan a CPU program follows. Recruiters sell NIL, a full house builds
     * seats, and coaches who cannot recruit develop what they have; the rest
     * stay balanced. No dice: the plan changes when the coach or program does.
     */
    static BudgetPlan cpuPlan(Team team, int typicalRecruiter) {
        HeadCoach hc = team.getHeadCoach();
        int edge = hc != null ? hc.ratTalent - typicalRecruiter : 0;
        if (edge >= RECRUITING_GAP && isOpen(team, Project.NIL)) {
            return BudgetPlan.NIL;
        }
        if (ticketDemand(team) > team.getStadiumCapacity() * SOLD_OUT_RATIO && isOpen(team, Project.STADIUM)) {
            return BudgetPlan.STADIUM;
        }
        return edge <= -RECRUITING_GAP ? BudgetPlan.FACILITIES : BudgetPlan.BALANCED;
    }

    private static String nextStepName(Team team, Project project) {
        int next = level(team, project) + 1;
        return switch (project) {
            case FACILITIES -> "facilities Level " + next;
            case NIL -> "NIL Tier " + next;
            case STADIUM -> "stadium Tier " + next;
        };
    }

    /** One line for the UI: what the current plan is working toward and how close it is. */
    public static String outlook(Team team) {
        return outlook(team, team.getBudgetPlan());
    }

    /** {@link #outlook(Team)} for a plan the user is only looking at. */
    public static String outlook(Team team, BudgetPlan plan) {
        Project focus = plan.focus();
        if (focus == null) {
            StringBuilder sb = new StringBuilder("Next:");
            String sep = " ";
            for (Project project : Project.values()) {
                if (!isOpen(team, project)) {
                    continue;
                }
                sb.append(sep).append(nextStepName(team, project)).append(" at ")
                        .append(dollars(nextCost(team, project)));
                sep = ", ";
            }
            return sb.append('.').toString();
        }
        int cost = nextCost(team, focus);
        if (cost <= 0) {
            return "Nothing left to build here. The budget is spent as Balanced.";
        }
        if (!isOpen(team, focus)) {
            return String.format(Locale.ROOT, "%,d fans want in and there are %,d seats: no expansion until demand grows. "
                    + "The budget is spent as Balanced.", ticketDemand(team), team.getStadiumCapacity());
        }
        int budget = team.getTeamBudget();
        String status = budget > cost ? "It will be built this offseason."
                : String.format(Locale.ROOT, "%d%% saved.", (int) (100L * budget / cost));
        return "Next: " + nextStepName(team, focus) + " at " + dollars(cost) + ". " + status;
    }

    /** "Tier 2, 59,000 seats". */
    public static String stadiumLabel(Team team) {
        return String.format(Locale.ROOT, "Tier %d, %,d seats", team.getTeamStadium(), team.getStadiumCapacity());
    }

    private static String dollars(int amount) {
        return String.format(Locale.ROOT, "$%,d", amount);
    }
}
