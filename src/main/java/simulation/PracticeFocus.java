package simulation;

import java.util.Locale;

public enum PracticeFocus {
    BALANCED,
    FOOTBALL_IQ,
    FUNDAMENTALS,
    ATHLETICISM,
    PHYSICAL;

    public static PracticeFocus fromSave(String raw) {
        if (raw == null || raw.isEmpty()) {
            return BALANCED;
        }
        try {
            return PracticeFocus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BALANCED;
        }
    }

    public String toSave() {
        return name();
    }

    public String displayName() {
        return switch (this) {
            case BALANCED -> "Balanced";
            case FOOTBALL_IQ -> "Football IQ and film";
            case FUNDAMENTALS -> "Position fundamentals";
            case ATHLETICISM -> "Physical skills";
            case PHYSICAL -> "Durability";
        };
    }

    public String shortDescription() {
        return switch (this) {
            case BALANCED -> "Every rating grows at its usual rate.";
            case FOOTBALL_IQ -> "Football IQ grows faster. Overall ratings grow a little slower.";
            case FUNDAMENTALS -> "Each position's two main skills grow faster, so overall ratings climb the most. Football IQ and durability slip.";
            case ATHLETICISM -> "Each position's supporting skills, such as speed, strength or vision, grow faster. Football IQ and durability slip.";
            case PHYSICAL -> "Players hold up better, so fewer get hurt. Overall ratings grow a little slower.";
        };
    }

    public enum PositionGroup {
        ALL,
        QB,
        RB,
        WR,
        TE,
        OL,
        DL,
        LB,
        CB,
        S,
        K;

        public static PositionGroup fromSave(String raw) {
            if (raw == null || raw.isEmpty()) return ALL;
            try {
                return PositionGroup.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return ALL;
            }
        }

        public String toSave() {
            return name();
        }

        public String displayName() {
            return switch (this) {
                case ALL -> "All positions";
                case QB -> "QB";
                case RB -> "RB";
                case WR -> "WR";
                case TE -> "TE";
                case OL -> "OL";
                case DL -> "DL";
                case LB -> "LB";
                case CB -> "CB";
                case S -> "S";
                case K -> "K";
            };
        }

        /**
         * How much of the practice focus a position gets. Work on one group comes out of
         * everyone else's time; the group used to get no more than a whole-team practice
         * gives it, so picking one only cost the others.
         */
        public double share(String position) {
            if (this == ALL) return 1.0;
            return name().equals(position) ? 1.5 : 2.0 / 3.0;
        }
    }

    public enum FocusIntensity {
        NORMAL,
        INTENSE;

        public static FocusIntensity fromSave(String raw) {
            if (raw == null || raw.isEmpty()) return NORMAL;
            try {
                return FocusIntensity.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return NORMAL;
            }
        }

        public String toSave() {
            return name();
        }

        public String displayName() {
            return switch (this) {
                case NORMAL -> "Normal";
                case INTENSE -> "Intense";
            };
        }

        public String shortDescription() {
            return switch (this) {
                case NORMAL -> "Nobody gets hurt in practice.";
                case INTENSE -> "The focus works half again as well, but about one player in a hundred gets hurt in practice each week.";
            };
        }

        /** Scales the practice-focus growth (weekly, midseason and offseason focus bonuses). */
        public double growthMultiplier() {
            return switch (this) {
                case NORMAL -> 1.0;
                case INTENSE -> 1.5;
            };
        }

        /**
         * Weekly chance each player is hurt in practice. Intense used to hurt 10% of
         * the roster every week (about ten players out at a time, nine times a
         * normal week) for a growth edge too small to measure.
         */
        public double injuryModifier() {
            return switch (this) {
                case NORMAL -> 0.0;
                case INTENSE -> 0.01;
            };
        }
    }
}
