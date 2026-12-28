package simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import positions.Player;

/**
 * Small grammar helpers for award blurbs and news copy, so generated text reads
 * "1 fumble", "an 8-5 record" and doesn't praise a high count with "just".
 */
public final class AwardText {

    private AwardText() {}

    /** "1 fumble", "3 fumbles" (regular plurals only). */
    public static String count(int n, String singular) {
        return n + " " + (n == 1 ? singular : singular + "s");
    }

    /** "1st", "12th", "22nd". */
    public static String ordinal(int n) {
        int last = n % 100 >= 11 && n % 100 <= 13 ? 0 : n % 10;
        return n + (last == 1 ? "st" : last == 2 ? "nd" : last == 3 ? "rd" : "th");
    }

    /** "1 pass", "3 passes" for irregular plurals. */
    public static String count(int n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    /** "61 tackles, 5 sacks and 1 fumble recovery", leaving out what he had none of. */
    public static String defense(int tackles, int sacks, int fumblesRecovered) {
        String out = count(tackles, "tackle");
        String last = fumblesRecovered > 0 ? count(fumblesRecovered, "fumble recovery", "fumble recoveries") : "";
        if (sacks > 0) {
            out += (last.isEmpty() ? " and " : ", ") + count(sacks, "sack");
        }
        return last.isEmpty() ? out : out + " and " + last;
    }

    /** {@link #count}, prefixed with "just" when {@code n} is at most {@code lowMax}. */
    public static String fewCount(int n, int lowMax, String singular) {
        return (n <= lowMax ? "just " : "") + count(n, singular);
    }

    /** "a"/"an" for a number read aloud: an 8, an 11, an 18, an 80. */
    public static String article(int n) {
        String s = String.valueOf(Math.abs(n));
        return s.startsWith("8") || n == 11 || n == 18 ? "an" : "a";
    }

    /** "a 4-0 record", "an 8-2 record" (wins-losses only, for prose). */
    public static String recordOf(Team team) {
        int w = team.getWins();
        return article(w) + " " + w + "-" + team.getLosses() + " record";
    }

    /** " to an 8-5 record and a #12 poll ranking." */
    public static String recordClause(Team team) {
        int w = team.getWins();
        return " to " + article(w) + " " + w + "-" + team.getLosses()
                + " record and a #" + team.getRankTeamPollScore() + " poll ranking.";
    }

    /** "once", "twice", "5 times" (also "0 times"). */
    public static String times(int n) {
        return n == 1 ? "once" : n == 2 ? "twice" : n + " times";
    }

    /** "an Air Raid", "a Spread", "an ankle": the article that fits the next word. */
    public static String withArticle(String word) {
        if (word == null || word.isEmpty()) return "a";
        char c = Character.toLowerCase(word.charAt(0));
        boolean vowel = "aeiou".indexOf(c) >= 0;
        return (vowel ? "an " : "a ") + word;
    }

    /** What he has done this season, in the figures that matter at his position. */
    public static String seasonLine(Player p) {
        List<String> out = new ArrayList<>();
        switch (p.position) {
            case "QB":
                out.add(figure(p.getPassYards()) + " yards");
                out.add(count(p.getPassTD(), "TD"));
                out.add(count(p.getPassInt(), "INT"));
                if (p.getRushYards() >= 200) out.add(figure(p.getRushYards()) + " rushing");
                break;
            case "RB":
                out.add(figure(p.getRushYards()) + " yards");
                out.add(count(p.getRushTDs(), "TD"));
                if (p.getReceptions() > 0) out.add(count(p.getReceptions(), "catch", "catches"));
                break;
            case "WR":
            case "TE":
                out.add(count(p.getReceptions(), "catch", "catches"));
                out.add(figure(p.getRecYards()) + " yards");
                out.add(count(p.getRecTDs(), "TD"));
                break;
            case "OL":
                out.add(count(p.getOLSacksAllowed(), "sack") + " allowed");
                out.add(String.format(Locale.US, "%.1f yards a rush", p.getOLYardsPerRush()));
                break;
            case "K":
                out.add(p.getFGMade() + " of " + count(p.getFGAtt(), "field goal"));
                out.add(p.getXPMade() + " of " + count(p.getXPAtt(), "extra point"));
                break;
            default:
                out.add(count(p.getTackles(), "tackle"));
                if (p.getSacks() > 0) out.add(count(p.getSacks(), "sack"));
                if (p.getInterceptions() > 0) out.add(count(p.getInterceptions(), "INT"));
                if (p.getDefended() > 0) out.add(count(p.getDefended(), "breakup"));
        }
        return String.join(", ", out);
    }

    private static String figure(int n) {
        return String.format(Locale.US, "%,d", n);
    }
}
