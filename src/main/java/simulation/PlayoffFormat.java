package simulation;

import java.util.List;

/**
 * How many teams make the playoff, and the rounds that follow from it. The 24-team format is the one the
 * College Football Playoff adopted for the 2027 season: the top eight seeds rest, then host the second
 * round, and conferences crown their champions from the standings, which frees championship week for the
 * first round. The calendar is as long as in the other formats.
 */
public enum PlayoffFormat {
    FOUR(4, 0, "4 teams", "The top four in the poll play two semifinals.", List.of()),
    TWELVE(12, 4, "12 teams",
            "The five best conference champions and seven more. The top four seeds skip the first round.",
            List.of(new Round("First Round", "First round", 0, 4, 0),
                    new Round("Quarterfinal", "Quarterfinals", 4, 8, 1),
                    new Round("Semifinal", "Semifinals", 8, 10, 2))),
    TWENTY_FOUR(24, 8, "24 teams",
            "The four major conference champions, the best team from the other conferences and 19 more. The top eight "
                    + "seeds skip the first round. There are no conference title games: the standings decide.",
            List.of(new Round("First Round", "First round", 0, 8, -1),
                    new Round("Second Round", "Second round", 8, 16, 0),
                    new Round("Quarterfinal", "Quarterfinals", 16, 20, 1),
                    new Round("Semifinal", "Semifinals", 20, 22, 2)));

    /**
     * @param gameName what each of its games is called
     * @param title    the heading over them
     * @param from     its first slot in {@link League#cfpGames}
     * @param to       one past its last slot
     * @param offset   weeks after the first bowl week
     */
    public record Round(String gameName, String title, int from, int to, int offset) {
        /** "Quarterfinals", as a week is named. */
        public String weekName() {
            return gameName.endsWith("Round") ? gameName : title;
        }
    }

    public final int teams;
    public final int byes;
    public final String title;
    public final String detail;
    public final List<Round> rounds;

    PlayoffFormat(int teams, int byes, String title, String detail, List<Round> rounds) {
        this.teams = teams;
        this.byes = byes;
        this.title = title;
        this.detail = detail;
        this.rounds = rounds;
    }

    /** "24-Team Playoff". */
    public String shortName() {
        return teams + "-Team Playoff";
    }

    /** Whether conferences settle their title in a game the week after the regular season. */
    public boolean hasTitleGames() {
        return this != TWENTY_FOUR;
    }

    /** The week whose last game settles the field: championship week, or the last regular week. */
    public int selectionWeek(int regSeasonWeeks) {
        int titleWeek = SeasonFlowOrder.conferenceChampionshipWeek(regSeasonWeeks);
        return hasTitleGames() ? titleWeek : titleWeek - 1;
    }

    /** The round played in {@code week}, or null. The four-team semifinals are part of the last bowl week. */
    public Round roundAt(int week, int regSeasonWeeks) {
        for (Round r : rounds) {
            if (SeasonFlowOrder.bowlWeek1(regSeasonWeeks) + r.offset() == week) return r;
        }
        return null;
    }

    /**
     * Seeds by bracket slot, counted from 0: {@code hosts[i]} waits for the winner of first-round game i, so
     * with 24 teams No. 1 meets the winner of 16 v 17 and could see No. 8 in the quarterfinals.
     */
    int[] byeSeeds() {
        return this == TWENTY_FOUR ? new int[]{0, 7, 3, 4, 2, 5, 1, 6} : new int[]{3, 0, 2, 1};
    }

    /** The host's seed in first-round game {@code i}; its visitor is {@link #visitorOf}. */
    int firstRoundHost(int i) {
        return 2 * byes - 1 - byeSeeds()[i];
    }

    /** The seed a first-round host meets: with 12 teams 5 v 12 to 8 v 9, with 24 teams 9 v 24 to 16 v 17. */
    int visitorOf(int hostSeed) {
        return teams + byes - 1 - hostSeed;
    }

    /** Why the format cannot change right now, or null when it can. */
    public static String lockedReason(League l) {
        return l.currentWeek >= SeasonFlowOrder.conferenceChampionshipWeek(l.regSeasonWeeks)
                ? "Can change again next season." : null;
    }

    static PlayoffFormat ofTeams(int teams, PlayoffFormat fallback) {
        for (PlayoffFormat f : values()) if (f.teams == teams) return f;
        return fallback;
    }

    @Override
    public String toString() {
        return title;
    }
}
