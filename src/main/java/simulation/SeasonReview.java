package simulation;

import java.util.ArrayList;
import java.util.List;

/**
 * The user's season in review. Built once, at the season-summary step, and kept
 * (see {@link League#getSeasonReview()}): later offseason steps change the
 * coach, the roster and even which team the user runs.
 */
public record SeasonReview(int year, String champion, String team, List<Fact> facts, List<String> notes,
                           StatTable prestige, List<String> records) {

    public record Fact(String label, String value) {
    }

    static SeasonReview of(League league) {
        Team t = league.userTeam;
        String champion = championLine(league.ncg);
        if (t == null || t.prestigePts == null) {
            return new SeasonReview(league.lastSeason(), champion, "", List.of(), List.of(),
                    new StatTable("Prestige", List.of("Points"), List.of()), List.of());
        }
        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact("Record", t.getWins() + "-" + t.getLosses()));
        facts.add(new Fact("Final rank", "#" + t.getRankTeamPollScore()));
        facts.add(new Fact("Projected", "#" + t.projectedPollRank + ", " + t.projectedWins + "-"
                + Math.max(0, League.REGULAR_SEASON_GAMES - t.projectedWins)));
        if (t.getHeadCoach() != null) {
            facts.add(new Fact("Coach grade", t.getHeadCoach().getSeasonGrade()));
        }
        facts.add(new Fact("Discipline", t.teamDisciplineScore + "%"));

        List<String> records = new ArrayList<>();
        if (league.lastSeason() > league.seasonStart) { // everything is a record in a league's first season
            for (String r : league.leagueRecords.brokenRecords(league.lastSeason(), t.getAbbr())) records.add("League: " + r);
            for (String r : t.getTeamRecords().brokenRecords(league.lastSeason(), t.getAbbr())) records.add("School: " + r);
        }
        return new SeasonReview(league.lastSeason(), champion, t.getName(), List.copyOf(facts), notes(t), prestige(t),
                List.copyOf(records));
    }

    private static String championLine(Game ncg) {
        if (ncg == null || !ncg.hasPlayed) return "";
        boolean home = ncg.homeScore > ncg.awayScore;
        Team won = home ? ncg.homeTeam : ncg.awayTeam;
        Team lost = home ? ncg.awayTeam : ncg.homeTeam;
        return won.getName() + " (" + won.getWins() + "-" + won.getLosses() + ") beat " + lost.getName() + " ("
                + lost.getWins() + "-" + lost.getLosses() + ") " + Math.max(ncg.homeScore, ncg.awayScore) + "-"
                + Math.min(ncg.homeScore, ncg.awayScore) + " for the national title.";
    }

    private static List<String> notes(Team t) {
        List<String> notes = new ArrayList<>();
        if ("NCW".equals(t.getNatChampWL())) notes.add("You won the national championship.");
        else if ("NCL".equals(t.getNatChampWL())) notes.add("You lost the national championship game.");
        else if ("SFL".equals(t.getSemiFinalWL())) notes.add("You reached the playoff semifinals.");
        else if ("QTL".equals(t.getQtFinalWL())) notes.add("You reached the playoff quarterfinals.");
        else if ("SRL".equals(t.getSweet16())) notes.add("You made the playoff and lost in the second round.");
        else if ("FRL".equals(t.getSweet16())) notes.add("You made the playoff and lost in the first round.");
        else if ("BW".equals(t.getSemiFinalWL())) notes.add("You won your bowl game.");
        else if ("BL".equals(t.getSemiFinalWL())) notes.add("You lost your bowl game.");
        if ("CC".equals(t.getConfChampion())) notes.add("You won the " + t.getConference() + " championship.");

        if (t.isBowlBan() || t.penalized) {
            notes.add("League penalties cut your recruiting budget and froze your performance points.");
        } else if (t.prestigePts[1] > 0) {
            notes.add("You met or beat expectations.");
        } else if (t.prestigePts[1] < 0) {
            notes.add("You fell short of expectations.");
        } else {
            notes.add("You did about what was expected.");
        }
        notes.add("Your goal was a finish in the top " + SeasonOutlook.goalRank(t) + ".");
        return List.copyOf(notes);
    }

    /** Where the prestige change came from; the rows add up. */
    private static StatTable prestige(Team t) {
        int[] p = t.prestigePts;
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("Before the season", t.teamPrestigeStart + " (#" + t.rankTeamPrestigeStart + ")"));
        rows.add(List.of("Performance", signed(p[1])));
        int counted = p[1];
        String[] names = {"", "", "Conference title", "Playoff", "Players drafted", "Discipline"};
        for (int i = 2; i < names.length; i++) {
            counted += p[i];
            if (p[i] != 0) rows.add(List.of(names[i], signed(p[i])));
        }
        int rest = t.getTeamPrestige() - t.teamPrestigeStart - counted;
        if (rest != 0) rows.add(List.of(t.getTeamPrestige() >= Team.PRESTIGE_SOFT_KNEE ? "Prestige ceiling" : "Other changes", signed(rest)));
        rows.add(List.of("Now", t.getTeamPrestige() + " (#" + t.rankTeamPrestige + ")"));
        return new StatTable("Prestige", List.of("Points"), List.copyOf(rows));
    }

    private static String signed(int n) {
        return n > 0 ? "+" + n : String.valueOf(n);
    }

    /** The review as plain text, for the news page and the desktop's season digest. */
    public String text() {
        StringBuilder sb = new StringBuilder(champion);
        if (team.isEmpty()) return sb.toString();
        sb.append("\n\n").append(team).append('\n');
        for (Fact f : facts) sb.append(f.label()).append(": ").append(f.value()).append('\n');
        sb.append('\n');
        for (String n : notes) sb.append(n).append('\n');
        sb.append("\nPrestige\n");
        for (List<String> r : prestige.rows()) sb.append(r.get(0)).append(": ").append(r.get(1)).append('\n');
        if (!records.isEmpty()) {
            sb.append("\nRecords broken\n");
            for (String r : records) sb.append(r).append('\n');
        }
        return sb.toString().trim();
    }
}
