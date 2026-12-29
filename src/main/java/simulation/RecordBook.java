package simulation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import positions.Player;
import staff.HeadCoach;
import staff.Staff;

/**
 * The league's history: records, past seasons, all-time leaders and the Hall of Fame. The engine enters new
 * records here at season's end, and both platforms draw the lists as they come.
 */
public final class RecordBook {

    /** Career passing records need this many starts, so one good half does not set the completion record. */
    private static final int MIN_STARTS = 7;
    /** A winning percentage counts from here. */
    private static final int MIN_COACHED_GAMES = 24;
    private static final int LEADERS_SHOWN = 100;

    private RecordBook() {
    }

    // ------------------------------------------------------------------ what is kept

    /** A stat with a single-season and a career record, kept for the positions named. */
    private record Stat(String season, String career, String label, String positions,
                        ToDoubleFunction<Player> ofSeason, ToDoubleFunction<Player> ofCareer) {
        boolean counts(Player p) {
            return positions.contains(" " + p.position + " ");
        }
    }

    private static final List<Stat> OFFENSE = List.of(
            new Stat("Pass Yards", "Career Pass Yards", "Passing yards", " QB ", Player::getPassYards, Player::getCareerPassYards),
            new Stat("Pass TDs", "Career Pass TDs", "Passing touchdowns", " QB ", Player::getPassTD, Player::getCareerPassTD),
            new Stat("Comp Percent", "Career Comp PCT", "Completion percentage", " QB ", Player::getPassPCT, Player::getCareerPassPCT),
            new Stat("QB Rating", "Career QB Rating", "Passer rating", " QB ", Player::getPasserRating, Player::getCareerPasserRating),
            new Stat("Ints Thrown", "Career Ints Thrown", "Interceptions thrown", " QB ", Player::getPassInt, Player::getCareerPassInt),
            new Stat("Rush Yards", "Career Rush Yards", "Rushing yards", " QB RB ", Player::getRushYards, Player::getCareerRushYards),
            new Stat("Rush TDs", "Career Rush TDs", "Rushing touchdowns", " QB RB ", Player::getRushTDs, Player::getCareerRushTDs),
            new Stat("Fumbles Lost", "Career Fumbles Lost", "Fumbles lost", " QB RB ", Player::getFumbles, Player::getCareerFumbles),
            new Stat("Receptions", "Career Receptions", "Catches", " WR TE ", Player::getReceptions, Player::getCareerReceptions),
            new Stat("Rec Yards", "Career Rec Yards", "Receiving yards", " WR TE ", Player::getRecYards, Player::getCareerRecYards),
            new Stat("Rec TDs", "Career Rec TDs", "Receiving touchdowns", " WR TE ", Player::getRecTDs, Player::getCareerRecTDs));
    private static final List<Stat> DEFENSE = List.of(
            new Stat("Tackles", "Career Tackles", "Tackles", " DL LB CB S ", Player::getTackles, Player::getCareerTackles),
            new Stat("Sacks", "Career Sacks", "Sacks", " DL LB CB S ", Player::getSacks, Player::getCareerSacks),
            new Stat("Interceptions", "Career Interceptions", "Interceptions", " DL LB CB S ", Player::getInterceptions, Player::getCareerInterceptions),
            new Stat("Fumbles Recovered", "Career Fumbles Rec", "Fumbles recovered", " DL LB CB S ", Player::getFumblesRec, Player::getCareerFumblesRec),
            new Stat("Passes Defended", "Career Defended", "Passes defended", " CB ", Player::getDefended, Player::getCareerDefended));
    private static final List<Stat> SPECIAL = List.of(
            new Stat("Field Goals", "Career Field Goals", "Field goals", " K ", Player::getFGMade, Player::getCareerFGMade),
            new Stat("Kick Ret Yards", "Career KR Yards", "Kick return yards", " RB WR CB ", Player::getKOYards, Player::getCareerKOYards),
            new Stat("Kick Ret TDs", "Career KR TDs", "Kick return touchdowns", " RB WR CB ", Player::getKOTDs, Player::getCareerKOTDs),
            new Stat("Punt Ret Yards", "Career PR Yards", "Punt return yards", " RB WR CB ", Player::getPuntYards, Player::getCareerPuntYards),
            new Stat("Punt Ret TDs", "Career PR TDs", "Punt return touchdowns", " RB WR CB ", Player::getPuntTDs, Player::getCareerPuntTDs));

    /** Section title, then record key to label. */
    private static final Map<String, Map<String, String>> SECTIONS = new LinkedHashMap<>();
    private static final Map<String, String> LABELS = new LinkedHashMap<>();
    private static final String TEAM = "Team season";
    private static final String COACHING = "Coaching careers";

    static {
        section(TEAM, "Team PPG", "Points per game", "Team Opp PPG", "Fewest points allowed per game", "Team YPG", "Yards per game",
                "Team Opp YPG", "Fewest yards allowed per game", "Team TO Diff", "Turnover margin");
        section("Season: offense", false, OFFENSE);
        section("Season: defense", false, DEFENSE);
        section("Season: special teams", false, SPECIAL);
        section("Career: offense", true, OFFENSE);
        section("Career: defense", true, DEFENSE);
        section("Career: special teams", true, SPECIAL);
        section(COACHING, "Wins", "Wins", "National Championships", "National titles", "Conf Championships", "Conference titles",
                "Bowl Wins", "Bowl wins", "Bowl Appearances", "Bowl games", "Coach Awards", "Coach of the Year awards",
                "All-Americans", "All-Americans coached", "All-Conferences", "All-conference players coached");
    }

    private static void section(String title, String... keysAndLabels) {
        Map<String, String> rows = new LinkedHashMap<>();
        for (int i = 0; i < keysAndLabels.length; i += 2) rows.put(keysAndLabels[i], keysAndLabels[i + 1]);
        SECTIONS.put(title, rows);
        LABELS.putAll(rows);
    }

    private static void section(String title, boolean career, List<Stat> stats) {
        Map<String, String> rows = new LinkedHashMap<>();
        for (Stat s : stats) rows.put(career ? s.career() : s.season(), s.label());
        SECTIONS.put(title, rows);
        for (Map.Entry<String, String> e : rows.entrySet()) {
            LABELS.put(e.getKey(), career ? "Career " + e.getValue().toLowerCase(Locale.ROOT) : e.getValue());
        }
    }

    static Collection<String> keys() {
        return LABELS.keySet();
    }

    static boolean lowerIsBetter(String key) {
        return key.equals("Team Opp PPG") || key.equals("Team Opp YPG");
    }

    /** What a record is called when it stands on its own. */
    static String label(String key) {
        return LABELS.getOrDefault(key, key);
    }

    // ------------------------------------------------------------------ entering records

    /** The season just played: this team's marks and its players'. */
    static void enterSeason(Team t, int year, RecordTable... tables) {
        for (RecordTable table : tables) {
            String school = t.getName() + "%" + t.getAbbr();
            float games = t.numGames();
            table.checkRecord("Team PPG", t.teamPoints / games, school, year);
            table.checkRecord("Team Opp PPG", t.teamOppPoints / games, school, year);
            table.checkRecord("Team YPG", t.teamYards / games, school, year);
            table.checkRecord("Team Opp YPG", t.teamOppYards / games, school, year);
            table.checkRecord("Team TO Diff", t.teamTODiff, school, year);
            for (Player p : t.getAllPlayers()) {
                enter(table, p, t, false, year);
            }
        }
    }

    /** The careers of everyone who is leaving. */
    static void enterCareers(Team t, List<Player> leaving, int year, RecordTable... tables) {
        for (RecordTable table : tables) {
            for (Player p : leaving) enter(table, p, t, true, year);
        }
    }

    private static void enter(RecordTable table, Player p, Team t, boolean career, int year) {
        if (p.position.equals("QB") && (career ? p.getCareerGamesStarted() : p.getGamesStarted()) < MIN_STARTS) return;
        for (List<Stat> group : List.of(OFFENSE, DEFENSE, SPECIAL)) {
            for (Stat s : group) {
                if (s.counts(p)) {
                    table.checkRecord(career ? s.career() : s.season(),
                            (float) (career ? s.ofCareer() : s.ofSeason()).applyAsDouble(p), p.name + "%" + t.getAbbr(), year);
                }
            }
        }
    }

    static void enterCoach(HeadCoach hc, Team t, int year, RecordTable... tables) {
        String holder = hc.name + "%" + t.getAbbr();
        for (RecordTable table : tables) {
            table.checkRecord("Wins", hc.getWins(), holder, year);
            table.checkRecord("National Championships", hc.getNCWins(), holder, year);
            table.checkRecord("Conf Championships", hc.getConfWins(), holder, year);
            table.checkRecord("Bowl Wins", hc.getBowlWins(), holder, year);
            table.checkRecord("Bowl Appearances", hc.getBowlWins() + hc.getBowlLosses(), holder, year);
            table.checkRecord("Coach Awards", hc.getCOTY(), holder, year);
            table.checkRecord("All-Americans", hc.getAllAmericans(), holder, year);
            table.checkRecord("All-Conferences", hc.getAllConference(), holder, year);
        }
    }

    // ------------------------------------------------------------------ records on screen

    /** @param team the school the record was set at, "" when that needs no saying */
    public record Entry(String label, String value, String holder, String team, String year, boolean yours) {
    }

    public record Section(String title, List<Entry> entries) {
    }

    /** The league's records, the longest winning streaks among them. */
    public static List<Section> league(League league) {
        List<Section> out = sections(league.leagueRecords, league);
        List<Entry> streaks = new ArrayList<>();
        streak(streaks, "Longest winning streak", league.longestWinStreak, league);
        streak(streaks, "Longest active winning streak", league.longestActiveWinStreak, league);
        if (!streaks.isEmpty()) out.add(Math.min(1, out.size()), new Section("Winning streaks", streaks));
        return out;
    }

    /** One school's records; the school is not named on every line. */
    public static List<Section> school(Team team) {
        List<Section> out = new ArrayList<>();
        for (Section s : sections(team.getTeamRecords(), team.league)) {
            List<Entry> entries = new ArrayList<>();
            for (Entry e : s.entries()) {
                entries.add(new Entry(e.label(), e.value(), e.holder().equals(team.getName()) ? "" : e.holder(), "", e.year(), false));
            }
            out.add(new Section(s.title(), entries));
        }
        return out;
    }

    private static List<Section> sections(RecordTable table, League league) {
        List<Section> out = new ArrayList<>();
        String user = league != null && league.userTeam != null ? league.userTeam.getAbbr() : null;
        for (Map.Entry<String, Map<String, String>> section : SECTIONS.entrySet()) {
            List<Entry> entries = new ArrayList<>();
            for (Map.Entry<String, String> row : section.getValue().entrySet()) {
                DataRecord r = table.get(row.getKey());
                if (r == null) continue;
                String abbr = r.holder().substring(r.holder().lastIndexOf('%') + 1).trim();
                entries.add(new Entry(row.getValue(), format(r.value()), holderName(r),
                        section.getKey().equals(TEAM) ? "" : schoolName(league, abbr), String.valueOf(r.year()), abbr.equals(user)));
            }
            if (!entries.isEmpty()) out.add(new Section(section.getKey(), entries));
        }
        return out;
    }

    private static void streak(List<Entry> out, String label, TeamStreak s, League league) {
        if (s == null || s.getStreakLength() < 2) return;
        String years = s.getStartYear() == s.getEndYear() ? String.valueOf(s.getEndYear()) : s.getStartYear() + "\u2013" + s.getEndYear();
        String school = schoolName(league, s.getTeam());
        out.add(new Entry(label, s.getStreakLength() + " games", school, "", years,
                league.userTeam != null && school.equals(league.userTeam.getName())));
    }

    private static String schoolName(League league, String abbr) {
        if (league != null) {
            for (Team t : league.getTeamList()) {
                if (t.getAbbr() != null && t.getAbbr().equals(abbr)) return t.getName();
            }
        }
        return abbr;
    }

    static String holderName(DataRecord r) {
        int at = r.holder().lastIndexOf('%');
        return at < 0 ? r.holder() : r.holder().substring(0, at);
    }

    /** "6,354" or "52.8". */
    static String format(float value) {
        return value == Math.rint(value) ? String.format(Locale.US, "%,d", (long) value) : String.format(Locale.US, "%,.1f", value);
    }

    // ------------------------------------------------------------------ past seasons

    /** @param top25 the final poll, best first; each entry is the school and its record */
    public record Season(int year, String champion, String championRecord, String offense, String defense, List<Ranked> top25) {
    }

    public record Ranked(int rank, String team, String record, boolean yours) {
    }

    /** Every finished season, the latest first. */
    public static List<Season> seasons(League league) {
        List<Season> out = new ArrayList<>();
        String user = league.userTeam != null ? league.userTeam.getName() : "";
        for (int i = league.leagueHistory.size() - 1; i >= 0; i--) {
            List<Ranked> poll = new ArrayList<>();
            for (String line : league.leagueHistory.get(i)) {
                if (line == null || line.equals("-")) continue;
                int at = line.lastIndexOf(" (");
                String name = at < 0 ? line : line.substring(0, at);
                poll.add(new Ranked(poll.size() + 1, name, at < 0 ? "" : line.substring(at + 2).replace(")", ""), name.equals(user)));
            }
            String[] best = i < league.heismanHistory.size() ? league.heismanHistory.get(i).split(">") : new String[]{""};
            Ranked champion = poll.isEmpty() ? new Ranked(1, "", "", false) : poll.get(0);
            out.add(new Season(league.seasonStart + i, champion.team(), champion.record(), best[0].trim(),
                    best.length > 1 ? best[1].trim() : "", poll));
        }
        return out;
    }

    // ------------------------------------------------------------------ one school's or coach's years

    /**
     * One season of a school or of a coach.
     *
     * @param role  the job a coach held, "" for a school
     * @param honor "National champions", or "" when nothing was won
     * @param games the postseason games, and who coached a school
     */
    public record Campaign(int year, String role, String team, String record, int rank, String honor, int prestige,
                           int change, List<String> games) {
    }

    private static final Pattern CAMPAIGN = Pattern.compile(
            "(\\d+): (?:\\[(\\w+)\\] )?#(\\d+) (.+?) \\((\\d+-\\d+)\\)(.*?)(?: Prs: (-?\\d+) \\(\\+?(-?\\d+)\\))?");

    public static List<Campaign> campaigns(Team team) {
        List<String> lines = new ArrayList<>();
        for (TeamHistoryRecord r : team.getTeamHistory()) lines.add(r.summary());
        return campaigns(lines);
    }

    public static List<Campaign> campaigns(Staff coach) {
        return campaigns(coach.history);
    }

    /** Reads the lines {@link Team#updateTeamHistory} and {@link Team#updateCoachHistory} write, the latest first. */
    static List<Campaign> campaigns(List<String> lines) {
        List<Campaign> out = new ArrayList<>();
        for (String line : lines) {
            if (line == null) continue;
            String[] parts = line.split(">");
            Matcher m = CAMPAIGN.matcher(parts[0].trim());
            if (!m.matches()) continue; // a blank placeholder
            List<String> games = new ArrayList<>();
            for (int i = 1; i < parts.length; i++) games.add(parts[i].trim());
            out.add(new Campaign(Integer.parseInt(m.group(1)), m.group(2) == null ? "" : m.group(2), m.group(4), m.group(5),
                    Integer.parseInt(m.group(3)), honor(" " + m.group(6) + " "), m.group(7) == null ? 0 : Integer.parseInt(m.group(7)),
                    m.group(8) == null ? 0 : Integer.parseInt(m.group(8)), games));
        }
        Collections.reverse(out);
        return out;
    }

    private static String honor(String tags) {
        List<String> out = new ArrayList<>();
        if (tags.contains("NCW ")) out.add("National champions");
        else if (tags.contains("NCL ")) out.add("Lost the title game");
        else if (tags.contains("SFL ")) out.add("Playoff semifinal");
        else if (tags.contains("QTL ")) out.add("Playoff quarterfinal");
        else if (tags.contains("SRL ") || tags.contains("FRL ")) out.add("Made the playoff");
        if (tags.contains(" CC ")) out.add(out.isEmpty() ? "Conference champions" : "conference champions");
        if (out.isEmpty() && tags.contains("BW ")) out.add("Won their bowl");
        return String.join(", ", out);
    }

    // ------------------------------------------------------------------ all-time leaders

    /** One row of a leaderboard; tied rows share a rank. {@code coach} is null for a school and {@code team} for a coach without one. */
    public record Leader(int rank, String name, String detail, String value, boolean yours, Team team, Staff coach) {
    }

    public enum SchoolStat {
        NATIONAL_TITLES("National titles", Team::getTotalNCs),
        CONFERENCE_TITLES("Conference titles", Team::getTotalCCs),
        BOWL_WINS("Bowl wins", Team::getTotalBowls),
        WINS("Wins", t -> t.getTotalWins() + t.getWins()),
        HALL_OF_FAME("Hall of Famers", Team::getHoFCount);

        private final String label;
        private final ToDoubleFunction<Team> value;

        SchoolStat(String label, ToDoubleFunction<Team> value) {
            this.label = label;
            this.value = value;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum CoachStat {
        WINS("Wins", Staff::getWins),
        WIN_PCT("Winning percentage", c -> c.getWins() + c.getLosses() < MIN_COACHED_GAMES ? 0 : c.getWinPCT()),
        NATIONAL_TITLES("National titles", Staff::getNCWins),
        CONFERENCE_TITLES("Conference titles", Staff::getConfWins),
        BOWL_WINS("Bowl wins", Staff::getBowlWins),
        COACH_OF_THE_YEAR("Coach of the Year awards", Staff::getCOTY),
        CONFERENCE_COACH_OF_THE_YEAR("Conference Coach of the Year awards", Staff::getConfCOTY),
        ALL_AMERICANS("All-Americans coached", Staff::getAllAmericans),
        ALL_CONFERENCE("All-conference players coached", Staff::getAllConference);

        private final String label;
        private final ToDoubleFunction<Staff> value;

        CoachStat(String label, ToDoubleFunction<Staff> value) {
            this.label = label;
            this.value = value;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Schools with any of it, best first. */
    public static List<Leader> schools(League league, SchoolStat stat) {
        return leaders(league.getTeamList(), stat.value, (rank, t, v) -> new Leader(rank, t.getName(), t.getConference(),
                format((float) v), t == league.userTeam, t, null));
    }

    /** Coaches with any of it, best first: the ones at work, between jobs and retired. */
    public static List<Leader> coaches(League league, CoachStat stat) {
        return leaders(league.getCoachDatabase(), stat.value, (rank, c, v) -> new Leader(rank, c.name, where(c),
                stat == CoachStat.WIN_PCT ? String.format(Locale.US, "%.1f%%", v) : format((float) v), c.user, c.retired ? null : c.team, c));
    }

    private static String where(Staff c) {
        String record = c.getWins() + "-" + c.getLosses();
        return (c.retired ? "Retired" : c.team == null ? "Between jobs" : c.team.getName()) + ", " + record;
    }

    private interface Row<T> {
        Leader of(int rank, T item, double value);
    }

    private static <T> List<Leader> leaders(List<T> all, ToDoubleFunction<T> stat, Row<T> row) {
        List<T> sorted = new ArrayList<>();
        for (T item : all) {
            if (stat.applyAsDouble(item) > 0) sorted.add(item);
        }
        sorted.sort(Comparator.comparingDouble(stat).reversed());
        List<Leader> out = new ArrayList<>();
        int rank = 0;
        double last = -1;
        for (int i = 0; i < sorted.size() && i < LEADERS_SHOWN; i++) {
            double v = stat.applyAsDouble(sorted.get(i));
            if (v != last) rank = i + 1;
            last = v;
            out.add(row.of(rank, sorted.get(i), v));
        }
        return out;
    }

    // ------------------------------------------------------------------ Hall of Fame

    /** @param player his card as he left, with his whole career */
    public record Famer(String name, String position, String school, String honors, boolean yours, PlayerRecord player) {
        /** The player himself, for his card. He is on no roster. */
        public Player card(League league) {
            Team at = null;
            for (Team t : league.getTeamList()) {
                if (t.getName().equals(school)) at = t;
            }
            return Player.fromRecord(player, at);
        }
    }

    /** Inductees, the latest first. */
    public static List<Famer> hallOfFame(League league, List<PlayerRecord> inducted) {
        List<Famer> out = new ArrayList<>();
        for (PlayerRecord p : inducted) {
            out.add(new Famer(p.name(), p.position(), p.teamName(), honors(p.awards()),
                    league.userTeam != null && p.teamName().equals(league.userTeam.getName()), p));
        }
        Collections.reverse(out);
        return out;
    }

    /** Award counts as {@link Player#awards} keeps them. */
    private static String honors(int[] awards) {
        String[] names = {"Player of the Year", "All-American", "All-Conference", "Top Freshman", "All-Freshman"};
        List<String> out = new ArrayList<>();
        for (int i = 0; awards != null && i < awards.length && i < names.length; i++) {
            if (awards[i] > 0) out.add(awards[i] > 1 ? awards[i] + "\u00d7 " + names[i] : names[i]);
        }
        return out.isEmpty() ? "Career production" : String.join(", ", out);
    }
}
