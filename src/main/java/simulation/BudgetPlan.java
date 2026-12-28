package simulation;

import java.util.Locale;

/**
 * What an athletic department saves for. A focused plan buys its own project
 * first, protects the money set aside for the next step from offseason
 * spending, and only funds other projects from what is left over; a balanced
 * plan buys whatever it can afford. See {@link AthleticDepartment}.
 */
public enum BudgetPlan {
    BALANCED(null),
    FACILITIES(AthleticDepartment.Project.FACILITIES),
    NIL(AthleticDepartment.Project.NIL),
    STADIUM(AthleticDepartment.Project.STADIUM);

    private final AthleticDepartment.Project focus;

    BudgetPlan(AthleticDepartment.Project focus) {
        this.focus = focus;
    }

    /** The project this plan saves for, or null for a balanced plan. */
    public AthleticDepartment.Project focus() {
        return focus;
    }

    public static BudgetPlan fromSave(String raw) {
        if (raw == null || raw.isEmpty()) {
            return BALANCED;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BALANCED;
        }
    }

    public String displayName() {
        return switch (this) {
            case BALANCED -> "Balanced";
            case FACILITIES -> "Training facilities";
            case NIL -> "NIL collective";
            case STADIUM -> "Stadium expansion";
        };
    }

    public String shortDescription() {
        return switch (this) {
            case BALANCED -> "Fund each project as soon as the budget covers it.";
            case FACILITIES -> "Save for facilities first: players develop faster.";
            case NIL -> "Save for the collective first: recruits listen, boosters give more.";
            case STADIUM -> "Save for seats first: bigger gates and, from tier "
                    + AthleticDepartment.LOUD_STADIUM_TIER + ", a louder home crowd.";
        };
    }
}
