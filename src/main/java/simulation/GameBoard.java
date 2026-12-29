package simulation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import comparator.CompTeamConfWins;
import comparator.CompTeamPoll;

/**
 * Lists of games, grouped the way a fan reads them: the week's scores, the
 * conference title games, and the bowls and playoff. Both shells draw these.
 * Read-only: nothing here changes the league.
 */
public final class GameBoard {

    /** Poll ranks shown next to a name, and what puts a game in the "Top 25" section. */
    static final int RANKED = 25;

    private GameBoard() {
    }

    /** One team in a game. The score is null until the game is played; the record is only known before it. */
    public record Side(int rank, String name, String record, Integer score) {
        /** "#4 Clemson", or just the name outside the Top 25. */
        public String label() {
            return rank > 0 && rank <= RANKED ? "#" + rank + " " + name : name;
        }
    }

    /** One game, visitors first. {@code game} is null when there is no box score to open. */
    public record Line(String label, Side away, Side home, Game game) {
        public boolean played() {
            return away.score() != null && home.score() != null;
        }

        public boolean awayWon() {
            return played() && away.score() > home.score();
        }

        public boolean homeWon() {
            return played() && home.score() > away.score();
        }

        public boolean involves(Team team) {
            return team != null && (team.getName().equals(away.name()) || team.getName().equals(home.name()));
        }
    }

    /** Games under one heading. The note, if any, is a line of plain text under the heading. */
    public record Section(String title, String note, List<Line> games) {
    }

    // ---------------------------------------------------------------- one week

    /**
     * Week 1's page. A week's finals are filed one page after its number, so pages run from here to
     * the national championship; {@link SeasonPresentation#getWeekPageName} names them.
     */
    public static final int FIRST_PAGE = 2;

    /** The last page worth opening: next week's games, or the whole postseason once it is near. */
    public static int lastPage(League league) {
        int last = league.regSeasonWeeks + 4;
        return league.currentWeek + 1 < league.regSeasonWeeks
                ? Math.max(FIRST_PAGE, league.currentWeek + 1) : last;
    }

    /** The page with the latest finals (week 1's games before kickoff). */
    public static int currentPage(League league) {
        return Math.min(Math.max(FIRST_PAGE, league.currentWeek), league.regSeasonWeeks + 4);
    }

    /**
     * The scoreboard page {@code week} (an index into {@link League#getWeeklyScores()}): your game, the
     * Top 25, then each conference. Empty when no game is set for that week.
     */
    public static List<Section> week(League league, int week) {
        List<List<String>> board = league.getWeeklyScores();
        if (board == null || week < 0 || week >= board.size()) return List.of();

        Map<String, Section> sections = new LinkedHashMap<>();
        for (String title : List.of("Your game", "Playoff", "Conference championships", "Bowls", "Top 25")) {
            sections.put(title, new Section(title, "", new ArrayList<>()));
        }
        for (Conference c : league.getConferences()) {
            sections.put(c.confName, new Section(c.confName, "", new ArrayList<>()));
        }
        for (String text : board.get(week)) {
            Line line = parse(league, week, text);
            if (line == null) continue;
            String kind = kind(line.label(), league.findTeam(line.home().name()));
            boolean ranked = Math.min(line.away().rank(), line.home().rank()) <= RANKED;
            String title = line.involves(league.userTeam) ? "Your game"
                    : ranked && !kind.equals("Playoff") && !kind.equals("Bowls") && !kind.equals("Conference championships")
                    ? "Top 25" : kind;
            // A heading that already says it needs no label on every game under it.
            Line shown = new Line(title.equals(kind) ? within(line.label(), kind) : gameLabel(line.label(), kind),
                    line.away(), line.home(), line.game());
            sections.computeIfAbsent(title, t -> new Section(t, "", new ArrayList<>())).games().add(shown);
        }
        List<Section> out = new ArrayList<>();
        for (Section s : sections.values()) {
            if (s.games().isEmpty()) continue;
            s.games().sort(Comparator.comparingInt(l -> Math.min(l.away().rank(), l.home().rank())));
            out.add(s);
        }
        return out;
    }

    /** "ACC Conference>#4 Clemson 31\n#9 Miami 20" or, before kickoff, "...>#4 Clemson (3-0)\n#9 Miami (2-1)". */
    private static Line parse(League league, int week, String text) {
        if (text == null) return null;
        int gt = text.indexOf('>');
        String[] sides = text.substring(gt + 1).trim().split("\n");
        if (sides.length < 2) return null; // "No games this week."
        return new Line(gt < 0 ? "" : text.substring(0, gt).trim(), side(sides[0]), side(sides[1]),
                ScoreboardLookup.findPlayedGame(league, week, text));
    }

    private static final java.util.regex.Pattern SIDE =
            java.util.regex.Pattern.compile("^(?:#(\\d+)\\s+)?(.*?)(?:\\s+\\((\\d+-\\d+)\\)|\\s+(\\d+))?$");

    private static Side side(String text) {
        java.util.regex.Matcher m = SIDE.matcher(text.trim());
        if (!m.matches()) return new Side(999, text.trim(), "", null);
        return new Side(m.group(1) == null ? 999 : Integer.parseInt(m.group(1)), m.group(2),
                m.group(3) == null ? "" : m.group(3), m.group(4) == null ? null : Integer.valueOf(m.group(4)));
    }

    /** The section a game belongs to when it is neither yours nor a Top 25 game. */
    private static String kind(String label, Team home) {
        if (label.endsWith("CCG")) return "Conference championships";
        if (!playoffRound(label).isEmpty()) return "Playoff";
        if (label.equals("OOC")) return "Non-conference";
        if (label.equals("Division") || label.endsWith("Conference")) return home == null ? "Conference" : home.getConference();
        return "Bowls";
    }

    private static String playoffRound(String label) {
        return switch (label) {
            case "First Round" -> "First round";
            case "Second Round" -> "Second round";
            case "Quarterfinal" -> "Quarterfinal";
            case "Semifinal", "Semis, 1v4", "Semis, 2v3" -> "Semifinal";
            case "Championship", "NCG" -> "National championship";
            default -> "";
        };
    }

    /** What a game's own label adds under its section heading. */
    private static String within(String label, String kind) {
        return switch (kind) {
            case "Playoff", "Conference championships", "Bowls" -> gameLabel(label, kind);
            default -> "";
        };
    }

    private static String gameLabel(String label, String kind) {
        return switch (kind) {
            case "Playoff" -> playoffRound(label);
            case "Conference championships" -> label.substring(0, label.length() - 3).trim() + " championship";
            case "Bowls" -> label;
            default -> kind;
        };
    }

    // ---------------------------------------------------------------- the postseason

    /** The heading over {@link #conferenceChampionships}: with 24 playoff teams the standings decide. */
    public static String titleRacesName(League league) {
        return league.playoffFormat.hasTitleGames() ? "Conference Championships" : "Conference Champions";
    }

    /**
     * Every conference title game: projected from the standings, then set, then played. In a season without
     * them, the top two of each conference with their conference records.
     */
    public static List<Section> conferenceChampionships(League league) {
        if (!league.playoffFormat.hasTitleGames()) return titleRaces(league);
        List<Line> projected = new ArrayList<>();
        List<Line> set = new ArrayList<>();
        for (Conference c : league.getConferences()) {
            if (c.confTeams.size() < Math.max(2, c.minConfTeams)) continue;
            if (c.getChampionshipGame() != null) {
                set.add(of(c.getChampionshipGame(), c.confName));
                continue;
            }
            List<Team> byWins = new ArrayList<>(c.confTeams);
            byWins.sort(new CompTeamPoll());
            byWins.sort(new CompTeamConfWins());
            projected.add(projection(c.confName, byWins.get(0), byWins.get(1)));
        }
        List<Section> out = new ArrayList<>();
        if (!set.isEmpty()) out.add(new Section("Conference championships", "", set));
        if (!projected.isEmpty()) out.add(new Section("If the season ended today", "", projected));
        return out;
    }

    private static List<Section> titleRaces(League league) {
        boolean settled = league.currentWeek > league.playoffFormat.selectionWeek(league.regSeasonWeeks);
        List<Line> races = new ArrayList<>();
        for (Conference c : league.getConferences()) {
            if (!c.hasTitleRace()) continue;
            List<Team> order = c.titleStandings();
            if (order.size() > 1) races.add(new Line(c.confName, conferenceSide(order.get(0)), conferenceSide(order.get(1)), null));
        }
        return races.isEmpty() ? List.of() : List.of(new Section(settled ? "Conference champions" : "Conference leaders",
                (settled ? "Each champion, then the runner-up, with conference records."
                        : "First and second place, with conference records.")
                        + " There are no title games with a 24-team playoff.", races));
    }

    private static Side conferenceSide(Team t) {
        return new Side(t.getRankTeamPollScore(), t.getName(), t.getConfWins() + "-" + t.getConfLosses(), null);
    }

    /** The playoff round by round, latest first, then the bowls; projected until the field is set. */
    public static List<Section> bowlsAndPlayoff(League league) {
        if (!league.hasScheduledBowls) {
            return league.playoffFormat == PlayoffFormat.FOUR ? projectedFour(league) : projectedFirstRound(league);
        }
        List<Section> out = new ArrayList<>();
        if (league.ncg != null) {
            out.add(new Section("National championship", "", List.of(of(league.ncg, ""))));
        }
        List<PlayoffFormat.Round> rounds = league.playoffFormat.rounds;
        for (int i = rounds.size() - 1; i >= 0; i--) {
            boolean byesToCome = i == 0 && league.cfpGames[rounds.get(1).from()] == null;
            addRound(out, league, rounds.get(i), byesToCome ? byes(league.playoffTeams, league.playoffFormat) : "");
        }
        if (league.semiG14 != null && league.semiG23 != null) {
            out.add(new Section("Semifinals", "", List.of(of(league.semiG14, "No. 4 v No. 1"), of(league.semiG23, "No. 3 v No. 2"))));
        }
        List<Line> bowls = new ArrayList<>();
        for (int i = 0; i < league.bowlGames.length; i++) {
            if (league.bowlGames[i] != null) bowls.add(of(league.bowlGames[i], league.bowlNames[i]));
        }
        if (!bowls.isEmpty()) out.add(new Section("Bowls", "", bowls));
        return out;
    }

    private static void addRound(List<Section> out, League league, PlayoffFormat.Round round, String note) {
        List<Line> games = new ArrayList<>();
        for (int i = round.from(); i < round.to(); i++) {
            Game g = league.cfpGames[i];
            if (g == null) continue;
            int home = league.playoffTeams.indexOf(g.homeTeam) + 1;
            int away = league.playoffTeams.indexOf(g.awayTeam) + 1;
            games.add(of(g, home > 0 && away > 0 ? seeds(away, home) : ""));
        }
        if (!games.isEmpty()) out.add(new Section(round.title(), note, games));
    }

    private static String seeds(int away, int home) {
        return "No. " + away + " seed v No. " + home + " seed";
    }

    private static String byes(List<Team> field, PlayoffFormat format) {
        StringBuilder sb = new StringBuilder("Byes: ");
        for (int i = 0; i < format.byes && i < field.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(i + 1).append(' ').append(field.get(i).getName());
        }
        return sb.append('.').toString();
    }

    private static List<Section> projectedFirstRound(League league) {
        BowlManager bowls = league.bowlManager;
        List<Team> field = bowls.selectExpPlayoffField(bowls.qualifiedTeamsByCurrentPoll());
        PlayoffFormat format = league.playoffFormat;
        if (field.size() < format.teams) return List.of();
        List<Line> first = new ArrayList<>();
        for (int i = 0; i < format.rounds.get(0).to(); i++) {
            int host = format.firstRoundHost(i);
            int visitor = format.visitorOf(host);
            first.add(projection(seeds(visitor + 1, host + 1), field.get(host), field.get(visitor)));
        }
        return List.of(new Section("If the season ended today", byes(field, format), first));
    }

    private static List<Section> projectedFour(League league) {
        List<Team> byPoll = new ArrayList<>(league.getTeamList());
        CompTeamPoll poll = new CompTeamPoll();
        byPoll.sort((a, b) -> a.isBowlBan() != b.isBowlBan() ? (a.isBowlBan() ? 1 : -1) : poll.compare(a, b));
        if (byPoll.size() < 4) return List.of();
        List<Section> out = new ArrayList<>();
        out.add(new Section("If the season ended today", "", List.of(
                projection("Semifinal", byPoll.get(0), byPoll.get(3)),
                projection("Semifinal", byPoll.get(1), byPoll.get(2)))));
        List<Line> bowls = new ArrayList<>();
        int t = 4;
        for (int g = 0; g < league.bowlNames.length && t + 4 < byPoll.size(); g++) {
            bowls.add(projection(league.bowlNames[g], byPoll.get(t), byPoll.get(t + 4)));
            t++;
            if (t % 8 == 0) t += 8;
        }
        if (!bowls.isEmpty()) out.add(new Section("Projected bowls", "", bowls));
        return Collections.unmodifiableList(out);
    }

    private static Line projection(String label, Team home, Team away) {
        return new Line(label, side(away, null), side(home, null), null);
    }

    static Line of(Game g, String label) {
        boolean played = g.hasPlayed;
        return new Line(label, side(g.awayTeam, played ? g.awayScore : null),
                side(g.homeTeam, played ? g.homeScore : null), played ? g : null);
    }

    private static Side side(Team t, Integer score) {
        return new Side(t.getRankTeamPollScore(), t.getName(), t.getWins() + "-" + t.getLosses(), score);
    }
}
