package simulation;

import positions.Player;

/**
 * Canonical player-facing status labels shared by roster lists, depth charts,
 * and profile dialogs so Android and desktop stay consistent.
 */
public final class PlayerStatusCopy {
    private PlayerStatusCopy() {
    }

    /** Injuries this long or longer read "season". */
    static final int SEASON_WEEKS = 20;

    /** Time left on an injury: "2 wks", or "season". */
    public static String injuryWeeks(Injury injury) {
        return injury.isSeasonEnding() ? "season" : weeksLabel(injury.getDuration());
    }

    public static String weeksLabel(int weeks) {
        return weeks == 1 ? "1 wk" : weeks + " wks";
    }

    /** Short profile/status word used in attribute sheets. */
    public static String profileStatus(Player p) {
        if (p == null) {
            return "Active";
        }
        if (p.isTransfer) {
            return "Transfer";
        }
        if (p.isRedshirt) {
            return "Redshirt";
        }
        if (p.isMedicalRS) {
            return "Medical Redshirt";
        }
        if (p.isInjured) {
            return "Injured";
        }
        if (p.injury != null) {
            return "Playing hurt";
        }
        if (p.isSuspended) {
            return "Suspended";
        }
        return "Active";
    }

    /**
     * Bracket tag appended to roster lines (keeps substrings UI color code depends on:
     * {@code INJ}, {@code RS}, {@code [T]}, {@code Suspended}).
     */
    public static String rosterTag(Player p) {
        if (p == null) {
            return "";
        }
        if (p.isSuspended) {
            return " [Suspended - " + weeksLabel(p.weeksSuspended) + "]";
        }
        if (p.isMedicalRS) {
            return " [Med RS]";
        }
        if (p.isTransfer) {
            return " [T]";
        }
        if (p.isRedshirt) {
            return " [RS]";
        }
        if (p.isInjured && p.injury != null) {
            return " [INJ - " + injuryWeeks(p.injury) + "]";
        }
        if (p.isInjured) {
            return " [INJ]";
        }
        if (p.injury != null) {
            return " [Playing hurt]";
        }
        return "";
    }

    /** Injury detail for depth-chart / one-line displays. */
    public static String injuryDetail(Injury injury, boolean medicalRedshirt) {
        if (injury == null) {
            return "";
        }
        String base = injury.getDescription() + " (" + injuryWeeks(injury) + ")";
        return medicalRedshirt ? base + " Med RS" : base;
    }
}
