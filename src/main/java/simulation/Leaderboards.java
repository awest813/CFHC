package simulation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import positions.Player;
import staff.HeadCoach;

/** This season's league tables: schools by {@link TeamStat} and players by {@link PlayerStat}. Reading them changes nothing. */
public final class Leaderboards {

    /** What a page of player leaders says while it has none. */
    public static String emptyNote(League league) {
        return league.currentWeek > SeasonFlowOrder.nationalChampionshipWeek(league.regSeasonWeeks)
                ? "Last season is closed. New leaders show up after Week 1." : "Nothing yet. It fills in as games are played.";
    }

    private static final int PLAYERS_SHOWN = 100;
    /** Pass attempts a game to be ranked by a rate. */
    private static final int MIN_ATTEMPTS = 10;

    /** Tied rows share a rank. {@code player} and {@code coach} are null where the row is not about one. */
    public record Row(int rank, String name, String detail, String value, boolean yours, Team team, Player player, HeadCoach coach) {
    }

    private Leaderboards() {
    }

    public enum TeamStat {
        POLL("Poll points", true, 1, Team::getTeamPollScore),
        PRESTIGE("Prestige", true, 0, Team::getTeamPrestige),
        RPI("RPI", true, 3, Team::getTeamRPI),
        SCHEDULE("Strength of schedule", true, 3, Team::getTeamSOS),
        WINS("Strength of wins", true, 0, Team::getTeamStrengthOfWins),
        OFFENSE("Offense rating", true, 1, Team::getTeamOffTalent),
        DEFENSE("Defense rating", true, 1, Team::getTeamDefTalent),
        CHEMISTRY("Chemistry", true, 1, Team::getTeamChemistry),
        FRESHMEN("Freshman class", true, 0, t -> Math.round(t.getRecruitingClassRat())),
        DISCIPLINE("Discipline", true, 0, Team::getTeamDisciplineScore),
        BUDGET("Budget", true, 0, Team::getTeamBudget),
        FACILITIES("Facilities", true, 0, Team::getTeamFacilities),
        COACH("Head coach rating", true, 0, t -> t.getHeadCoach() == null ? 0 : t.getHeadCoach().getStaffOverall(t.getHeadCoach().overallWt)),
        COACH_SEASON("Head coach's season", true, 0, t -> t.getHeadCoach() == null ? 0 : t.getHeadCoach().getCoachScore()),
        POINTS("Points a game", Team::getTeamPoints, true),
        POINTS_ALLOWED("Points allowed a game", Team::getTeamOppPoints, false),
        YARDS("Yards a game", Team::getTeamYards, true),
        YARDS_ALLOWED("Yards allowed a game", Team::getTeamOppYards, false),
        PASSING("Passing yards a game", Team::getTeamPassYards, true),
        PASSING_ALLOWED("Passing yards allowed a game", Team::getTeamOppPassYards, false),
        RUSHING("Rushing yards a game", Team::getTeamRushYards, true),
        RUSHING_ALLOWED("Rushing yards allowed a game", Team::getTeamOppRushYards, false),
        TURNOVERS("Turnover margin", true, 0, Team::getTeamTODiff);

        private final String label;
        private final boolean mostFirst;
        private final int decimals;
        private final ToDoubleFunction<Team> value;

        TeamStat(String label, boolean mostFirst, int decimals, ToDoubleFunction<Team> value) {
            this.label = label;
            this.mostFirst = mostFirst;
            this.decimals = decimals;
            this.value = value;
        }

        TeamStat(String label, ToDoubleFunction<Team> total, boolean mostFirst) {
            this(label, mostFirst, 1, t -> total.applyAsDouble(t) / t.numGames());
        }

        /** What happened on the field, as opposed to ratings and standing. */
        public boolean isGameStat() {
            return ordinal() >= POINTS.ordinal();
        }

        private String text(double v) {
            String number = String.format(Locale.US, "%." + decimals + "f", v);
            return switch (this) {
                case BUDGET -> "$" + String.format(Locale.US, "%,.0f", v);
                case FACILITIES -> "Level " + number;
                case DISCIPLINE -> number + "%";
                case TURNOVERS -> v > 0 ? "+" + number : number;
                default -> number;
            };
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum PlayerStat {
        PASS_YARDS("Passing yards", Player::getPassYards),
        PASS_TDS("Passing touchdowns", Player::getPassTD),
        PASS_RATING("Passer rating", 1, Player::getPasserRating, Leaderboards::throwsEnough, p -> p.getPassAtt() + " attempts"),
        COMPLETIONS("Completion percentage", 1, Player::getPassPCT, Leaderboards::throwsEnough,
                p -> p.getPassComp() + " of " + p.getPassAtt()),
        PASS_INTS("Interceptions thrown", Player::getPassInt),
        RUSH_YARDS("Rushing yards", 0, Player::getRushYards, p -> true, p -> p.getRushAtt() + " carries"),
        RUSH_TDS("Rushing touchdowns", Player::getRushTDs),
        RECEPTIONS("Receptions", Player::getReceptions),
        REC_YARDS("Receiving yards", 0, Player::getRecYards, p -> true, p -> p.getReceptions() + " catches"),
        REC_TDS("Receiving touchdowns", Player::getRecTDs),
        TACKLES("Tackles", Player::getTackles),
        SACKS("Sacks", Player::getSacks),
        INTERCEPTIONS("Interceptions", Player::getInterceptions),
        FUMBLES("Fumbles recovered", Player::getFumblesRec),
        FIELD_GOALS("Field goals", 0, Player::getFGMade, p -> true, p -> p.getFGMade() + " of " + p.getFGAtt()),
        FIELD_GOAL_PCT("Field goal percentage", 1, Player::getFGpct, p -> p.getFGAtt() >= Math.max(1, games(p)),
                p -> p.getFGMade() + " of " + p.getFGAtt()),
        KICK_RETURNS("Kickoff return yards", 0, Player::getKOYards, p -> true, p -> p.getKORets() + " returns"),
        KICK_RETURN_TDS("Kickoff return touchdowns", Player::getKOTDs),
        PUNT_RETURNS("Punt return yards", 0, Player::getPuntYards, p -> true, p -> p.getPuntRets() + " returns"),
        PUNT_RETURN_TDS("Punt return touchdowns", Player::getPuntTDs);

        private final String label;
        private final int decimals;
        private final ToDoubleFunction<Player> value;
        private final Predicate<Player> ranked;
        private final Function<Player, String> note;

        PlayerStat(String label, ToDoubleFunction<Player> value) {
            this(label, 0, value, p -> true, p -> "");
        }

        PlayerStat(String label, int decimals, ToDoubleFunction<Player> value, Predicate<Player> ranked, Function<Player, String> note) {
            this.label = label;
            this.decimals = decimals;
            this.value = value;
            this.ranked = ranked;
            this.note = note;
        }

        public boolean isOffense() {
            return ordinal() <= REC_TDS.ordinal();
        }

        /** Whether players at that position are ranked: a receiver's trick pass is no passing season. */
        private boolean covers(String position) {
            if (this == FIELD_GOALS || this == FIELD_GOAL_PCT) return position.equals("K");
            if (ordinal() <= PASS_INTS.ordinal()) return position.equals("QB");
            if (isOffense()) return "QB RB WR TE".contains(position);
            if (ordinal() <= FUMBLES.ordinal()) return "DL LB CB S".contains(position);
            return !position.equals("K");
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Every school, best first. */
    public static List<Row> teams(League league, TeamStat stat) {
        List<Team> teams = new ArrayList<>(league.getTeamList());
        Comparator<Team> order = Comparator.comparingDouble(stat.value);
        teams.sort(stat.mostFirst ? order.reversed() : order);
        java.util.Map<Team, String> classes = new java.util.IdentityHashMap<>();
        if (stat == TeamStat.FRESHMEN) for (RecruitClasses.Row r : RecruitClasses.of(league)) classes.put(r.team(), r.about());
        List<Row> out = new ArrayList<>();
        int rank = 0;
        String last = null;
        for (Team t : teams) {
            String value = stat.text(stat.value.applyAsDouble(t));
            if (!value.equals(last)) rank = out.size() + 1;
            last = value;
            boolean coach = stat == TeamStat.COACH || stat == TeamStat.COACH_SEASON;
            if (coach && t.getHeadCoach() == null) continue;
            int change = t.getTeamPrestige() - t.getTeamPrestigeStart();
            String detail = coach ? t.getHeadCoach().name
                    : stat == TeamStat.FRESHMEN ? classes.get(t)
                    : t.getConference() + ", " + t.getWins() + "-" + t.getLosses()
                    + (stat == TeamStat.PRESTIGE && change != 0 ? String.format(Locale.US, ", %+d this season", change) : "");
            out.add(new Row(rank, t.getName(), detail, value, t == league.userTeam, t, null, coach ? t.getHeadCoach() : null));
        }
        return out;
    }

    /** The hundred best, and every player of the user's below them. Nobody with nothing to show is listed. */
    public static List<Row> players(League league, PlayerStat stat) {
        List<Player> players = new ArrayList<>();
        for (Team t : league.getTeamList()) {
            for (Player p : t.getAllPlayers()) {
                if (stat.covers(p.position) && stat.ranked.test(p) && stat.value.applyAsDouble(p) > 0) players.add(p);
            }
        }
        players.sort(Comparator.comparingDouble(stat.value).reversed());
        List<Row> out = new ArrayList<>();
        int rank = 0;
        String last = null;
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            String value = String.format(Locale.US, "%." + stat.decimals + "f", stat.value.applyAsDouble(p))
                    + (stat == PlayerStat.COMPLETIONS || stat == PlayerStat.FIELD_GOAL_PCT ? "%" : "");
            if (!value.equals(last)) rank = i + 1;
            last = value;
            boolean yours = p.team == league.userTeam;
            if (i >= PLAYERS_SHOWN && !yours) continue;
            String note = stat.note.apply(p);
            out.add(new Row(rank, p.position + " " + p.name, p.team.getName() + (note.isEmpty() ? "" : ", " + note), value, yours,
                    p.team, p, null));
        }
        return out;
    }

    private static int games(Player p) {
        return p.team == null ? 0 : p.team.getWins() + p.team.getLosses();
    }

    private static boolean throwsEnough(Player p) {
        return p.getPassAtt() >= MIN_ATTEMPTS * Math.max(1, games(p));
    }
}
