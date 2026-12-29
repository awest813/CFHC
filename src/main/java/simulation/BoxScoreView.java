package simulation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import positions.PlayerReturner;

/** A played game, arranged for reading: score by quarter, team and player stats, scoring and the play-by-play. */
public final class BoxScoreView {

    /** One line of a two-team comparison; {@code better} is -1 for the away side, 1 for the home side, 0 for neither. */
    public record Compare(String label, String away, String home, int better) {
    }

    /** One score: who, how, and the score after it. */
    public record Score(String clock, String team, String text, int away, int home) {
    }

    /** One entry of the play-by-play. {@code situation} is "3rd and 7, own 28" or empty; {@code score} is set after points. */
    public record Play(String clock, String situation, String text, String score) {
    }

    public record Period(String title, List<Play> plays) {
    }

    private final Game game;

    public BoxScoreView(Game game) {
        this.game = game;
    }

    /** "Clemson 38, California 31", the winner first. */
    public String headline() {
        boolean homeWon = game.homeScore > game.awayScore;
        Team first = homeWon ? game.homeTeam : game.awayTeam;
        Team second = homeWon ? game.awayTeam : game.homeTeam;
        return first.getName() + " " + Math.max(game.homeScore, game.awayScore) + ", "
                + second.getName() + " " + Math.min(game.homeScore, game.awayScore);
    }

    /** "Conference game, rain, 2 overtimes". */
    public String note() {
        StringBuilder sb = new StringBuilder(kind(game));
        sb.append(", ").append(game.weather.label().toLowerCase(Locale.ROOT));
        if (game.numOT > 0) sb.append(", ").append(game.numOT == 1 ? "overtime" : game.numOT + " overtimes");
        return sb.toString();
    }

    /** What kind of game it is, in words. */
    static String kind(Game g) {
        String name = g.gameName == null ? "" : g.gameName;
        if (g.rivalryGame) {
            String trophy = g.homeTeam.getRivalryTrophyName();
            return trophy == null || trophy.isEmpty() ? "Rivalry game" : "Rivalry game for the " + trophy;
        }
        return switch (name) {
            case "", "Game" -> "Regular season game";
            case "Conference" -> "Conference game";
            case "Division" -> "Division game";
            case "OOC" -> "Non-conference game";
            default -> name;
        };
    }

    /** Points by quarter, away team first. */
    public StatTable score() {
        List<String> columns = new ArrayList<>(List.of("1", "2", "3", "4"));
        if (game.numOT > 0) columns.add("OT");
        columns.add("Total");
        return new StatTable("", columns, List.of(
                quarters(game.awayTeam, game.awayQScore, game.awayScore), quarters(game.homeTeam, game.homeQScore, game.homeScore)));
    }

    private List<String> quarters(Team team, int[] byQuarter, int total) {
        List<String> row = new ArrayList<>();
        row.add(team.getName());
        int regulation = 0;
        for (int q = 0; q < 4; q++) {
            row.add(String.valueOf(byQuarter[q]));
            regulation += byQuarter[q];
        }
        if (game.numOT > 0) row.add(String.valueOf(total - regulation));
        row.add(String.valueOf(total));
        return row;
    }

    public List<Compare> teams() {
        List<Compare> out = new ArrayList<>();
        out.add(more("Total yards", game.awayYards, game.homeYards));
        out.add(more("Passing yards", game.awayPassYards, game.homePassYards));
        out.add(more("Rushing yards", game.awayRushYards, game.homeRushYards));
        out.add(fewer("Turnovers", game.awayTurnovers, game.homeTurnovers));
        out.add(new Compare("Penalties", game.awayPenalties + " for " + game.awayPenaltyYards, game.homePenalties + " for " + game.homePenaltyYards,
                Integer.compare(game.awayPenaltyYards, game.homePenaltyYards)));
        out.add(new Compare("Offense", scheme(game.awayTeam, "Off"), scheme(game.homeTeam, "Off"), 0));
        out.add(new Compare("Defense", scheme(game.awayTeam, "Def"), scheme(game.homeTeam, "Def"), 0));
        return out;
    }

    private static Compare more(String label, int away, int home) {
        return new Compare(label, String.valueOf(away), String.valueOf(home), Integer.compare(home, away));
    }

    private static Compare fewer(String label, int away, int home) {
        return new Compare(label, String.valueOf(away), String.valueOf(home), Integer.compare(away, home));
    }

    /** The book a team opened with, which is in the log; the team itself may run another by now. */
    private String scheme(Team team, String side) {
        Matcher m = Pattern.compile("(?m)^" + Pattern.quote(team.getAbbr() + " " + side + " Strategy: ") + "(.*)$").matcher(game.gameEventLog);
        if (m.find()) return m.group(1).trim();
        return side.equals("Off") ? team.getPlaybookOffense().getStratName() : team.getPlaybookDefense().getStratName();
    }

    // ---- players -------------------------------------------------------------------

    /** The best passer, rusher, receiver and defender of each side. */
    public List<Compare> leaders() {
        List<Compare> out = new ArrayList<>();
        out.add(leader("Passing", game.awayPassingStats, game.homePassingStats, 3, s -> s[4] + "/" + s[5] + ", " + s[3] + " yds" + touchdowns(s[6])));
        out.add(leader("Rushing", game.awayRushingStats, game.homeRushingStats, 3, s -> s[4] + " for " + s[3] + touchdowns(s[5])));
        out.add(leader("Receiving", game.awayReceivingStats, game.homeReceivingStats, 3, s -> s[4] + " for " + s[3] + touchdowns(s[6])));
        out.add(leader("Defense", game.awayDefenseStats, game.homeDefenseStats, -1, BoxScoreView::defense));
        return out;
    }

    private static String touchdowns(String n) {
        return n.equals("0") ? "" : ", " + n + " TD";
    }

    private static String defense(String[] s) {
        StringBuilder sb = new StringBuilder(s[3]).append(" tkl");
        if (!s[4].equals("0")) sb.append(", ").append(s[4]).append(" sack").append(s[4].equals("1") ? "" : "s");
        if (!s[6].equals("0")) sb.append(", ").append(s[6]).append(" INT");
        return sb.toString();
    }

    private static Compare leader(String label, List<String> away, List<String> home, int by, java.util.function.Function<String[], String> line) {
        return new Compare(label, best(away, by, line), best(home, by, line), 0);
    }

    private static String best(List<String> lines, int by, java.util.function.Function<String[], String> line) {
        List<String[]> rows = sorted(lines, by);
        return rows.isEmpty() ? "None" : rows.get(0)[0] + "\n" + line.apply(rows.get(0));
    }

    /** Stat lines best first: by column {@code by}, or defenders by the plays they made. */
    private static List<String[]> sorted(List<String> lines, int by) {
        List<String[]> rows = new ArrayList<>();
        for (String line : lines) rows.add(line.split(","));
        rows.sort(Comparator.comparingInt((String[] s) -> by >= 0 ? n(s[by])
                : n(s[3]) + 4 * n(s[4]) + 5 * n(s[5]) + 6 * n(s[6]) + 2 * n(s[8])).reversed());
        return rows;
    }

    private static int n(String s) {
        return Integer.parseInt(s);
    }

    /** Every stat table of one team; a part nobody took is left out. */
    public List<StatTable> players(boolean home) {
        List<StatTable> out = new ArrayList<>();
        add(out, "Passing", "C/A Yds TD INT Sck Rtg", sorted(home ? game.homePassingStats : game.awayPassingStats, 3),
                s -> List.of(s[4] + "/" + s[5], s[3], s[6], s[7], s[8], String.valueOf(rating(n(s[3]), n(s[6]), n(s[4]), n(s[5]), n(s[7])))));
        add(out, "Rushing", "Att Yds Avg TD Fum", sorted(home ? game.homeRushingStats : game.awayRushingStats, 3),
                s -> List.of(s[4], s[3], average(n(s[3]), n(s[4])), s[5], s[6]));
        add(out, "Receiving", "Rec Tgt Yds Avg TD Drp", sorted(home ? game.homeReceivingStats : game.awayReceivingStats, 3),
                s -> List.of(s[4], s[5], s[3], average(n(s[3]), n(s[4])), s[6], s[7]));
        add(out, "Defense", "Tkl Sck INT FR PD", sorted(home ? game.homeDefenseStats : game.awayDefenseStats, -1),
                s -> List.of(s[3], s[4], s[6], s[5], s[8]));
        add(out, "Kicking", "FG XP", sorted(home ? game.homeKickingStats : game.awayKickingStats, 3),
                s -> List.of(s[3] + "/" + s[4], s[5] + "/" + s[6]));
        PlayerReturner r = home ? game.homeKickReturner : game.awayKickReturner;
        if (r != null && r.kReturns + r.pReturns > 0) {
            List<List<String>> rows = new ArrayList<>();
            if (r.kReturns > 0) rows.add(List.of(initial(r.name) + ", kicks", "" + r.kReturns, "" + r.kYards, average(r.kYards, r.kReturns), "" + r.kTD));
            if (r.pReturns > 0) rows.add(List.of(initial(r.name) + ", punts", "" + r.pReturns, "" + r.pYards, average(r.pYards, r.pReturns), "" + r.pTD));
            out.add(new StatTable("Returns", List.of("No", "Yds", "Avg", "TD"), rows));
        }
        return out;
    }

    private static String initial(String name) {
        int space = name.indexOf(' ');
        return space > 0 ? name.charAt(0) + "." + name.substring(space) : name;
    }

    private static void add(List<StatTable> out, String title, String columns, List<String[]> rows,
                            java.util.function.Function<String[], List<String>> cells) {
        if (rows.isEmpty()) return;
        List<List<String>> table = new ArrayList<>();
        for (String[] s : rows) {
            List<String> row = new ArrayList<>();
            row.add(s[0] + ", " + s[2]);
            row.addAll(cells.apply(s));
            table.add(row);
        }
        out.add(new StatTable(title, List.of(columns.split(" ")), table));
    }

    static String average(int total, int times) {
        return times < 1 ? "0.0" : String.format(Locale.US, "%.1f", (double) total / times);
    }

    /** As {@link positions.Player#getPasserRating}, for one game. */
    static int rating(int yards, int td, int comp, int att, int ints) {
        return att < 1 ? 0 : (int) ((8.4 * yards + 300 * td + 100 * comp - 200 * ints) / att);
    }

    // ---- the log ---------------------------------------------------------------------

    private static final Pattern SCORE = Pattern.compile("\\[ (.+?) (\\d+) - (\\d+) (.+?) ]\\s*(.*)", Pattern.DOTALL);
    private static final Pattern CLOCK = Pattern.compile("(?:(\\d+:\\d\\d) Q\\d|(TOP|BOT) OT(\\d+)) +(.*)", Pattern.DOTALL);
    private static final Pattern DOWN = Pattern.compile("(.+?) (\\d) and (Goal|\\d+) at (-?\\d+) yard line\\.\\s*(.*)", Pattern.DOTALL);

    /** Every score in order. Empty for a game loaded from a save without its log. */
    public List<Score> scoring() {
        List<Score> out = new ArrayList<>();
        int away = 0;
        int home = 0;
        String quarter = "1st";
        for (String block : blocks()) {
            if (block.startsWith("-- ")) quarter = block.substring(3).split(" ")[0];
            Matcher m = SCORE.matcher(block);
            if (!m.matches()) continue;
            int h = n(m.group(2));
            int a = n(m.group(3));
            String[] timed = clock(m.group(5));
            Team team = h > home ? game.homeTeam : game.awayTeam;
            if (h != home || a != away) {
                out.add(new Score(timed[0].startsWith("OT") ? timed[0] : (timed[0] + " " + quarter).trim(), team.getAbbr(), sentence(timed[1], team), a, h));
            }
            away = a;
            home = h;
        }
        return out;
    }

    /** The play-by-play, a list for each quarter and one for overtime. */
    public List<Period> plays() {
        List<Period> out = new ArrayList<>();
        List<Play> plays = new ArrayList<>();
        for (String block : blocks()) {
            if (block.startsWith("LOG:") || block.startsWith("-----") || block.startsWith("Weather: ")) {
                int toss = block.indexOf(" wins the coin toss");
                if (toss >= 0) plays.add(new Play("", "", block.substring(block.lastIndexOf('\n', toss) + 1), ""));
                continue;
            }
            if (block.startsWith("-- ")) {
                plays = new ArrayList<>();
                out.add(new Period(block.substring(3).split(" ")[0] + " quarter", plays));
                int rest = block.indexOf('\n');
                if (rest > 0) for (String line : block.substring(rest + 1).split("\n")) plays.add(new Play("", "", line.trim(), ""));
                continue;
            }
            String score = "";
            Matcher m = SCORE.matcher(block);
            if (m.matches()) {
                score = game.awayTeam.getAbbr() + " " + m.group(3) + ", " + game.homeTeam.getAbbr() + " " + m.group(2);
                block = m.group(5);
            }
            if (block.contains("OVERTIME!")) {
                plays = new ArrayList<>();
                out.add(new Period("Overtime", plays));
                continue;
            }
            String[] timed = clock(block);
            Matcher down = DOWN.matcher(timed[1]);
            if (down.matches()) {
                plays.add(new Play(timed[0], situation(down), flat(down.group(5)), score));
            } else {
                plays.add(new Play(timed[0], "", flat(timed[1]), score));
            }
        }
        out.removeIf(p -> p.plays().isEmpty());
        return out;
    }

    private List<String> blocks() {
        List<String> out = new ArrayList<>();
        for (String block : game.gameEventLog.toString().split("\n\\s*\n")) if (!block.isBlank()) out.add(block.trim());
        return out;
    }

    /** The clock ("6:50", "OT1", or empty) and the rest. */
    private static String[] clock(String text) {
        Matcher m = CLOCK.matcher(text);
        if (!m.matches()) return new String[]{"", text};
        return new String[]{m.group(1) != null ? m.group(1) : "OT" + m.group(3), m.group(4)};
    }

    /** "CAL 3rd and 7, own 28". The log counts yards from the offense's own goal line. */
    private static String situation(Matcher down) {
        int line = n(down.group(4));
        String where = line == 50 ? "midfield" : line < 50 ? "own " + line : "opponent's " + (100 - line);
        return down.group(1) + " " + AwardText.ordinal(n(down.group(2))) + " and "
                + down.group(3).toLowerCase(Locale.ROOT) + ", " + where;
    }

    private static final Pattern SHOUT = Pattern.compile("\\b([A-Z]{4,}(?: [A-Z]{2,})*)!");

    /** One paragraph, without the shouting. */
    private static String flat(String text) {
        String line = text.replaceAll("\\s*\n\\s*", " ").trim().replaceFirst("^(INTERCEPTED|FUMBLE|SACK|TOUCHDOWN)! ", ""); // the sentence says it
        Matcher m = SHOUT.matcher(line);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String word = m.group(1).toLowerCase(Locale.ROOT);
            boolean starts = m.start() == 0 || ".!?".indexOf(line.charAt(Math.max(0, m.start() - 2))) >= 0;
            m.appendReplacement(sb, Matcher.quoteReplacement((starts ? Character.toUpperCase(word.charAt(0)) + word.substring(1) : word) + "."));
        }
        return m.appendTail(sb).toString();
    }

    /** A score without the team in front of the player: "RB Moises Sloan rushed 5 yards for a TD." */
    private static String sentence(String text, Team team) {
        String s = flat(text);
        return s.startsWith(team.getAbbr() + " ") ? s.substring(team.getAbbr().length() + 1) : s;
    }
}
