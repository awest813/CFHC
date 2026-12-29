package antdroid.cfbcoach;

import java.util.Locale;

import simulation.League;
import simulation.Team;

public final class SeasonPresentationController {
    private SeasonPresentationController() {
    }

    static String monogram(Team team) {
        if (team == null || team.getAbbr() == null || team.getAbbr().length() < 2) {
            return "CF";
        }
        String abbr = team.getAbbr();
        return abbr.substring(0, Math.min(3, abbr.length())).toUpperCase(Locale.ROOT);
    }

    /** Poll prefix only inside the top 25. Unranked teams otherwise show the full league size. */
    static String pollPrefix(Team team) {
        if (team == null) {
            return "";
        }
        int rank = team.getRankTeamPollScore();
        return rank >= 1 && rank <= 25 ? "#" + rank : "";
    }

    /** Record and conference, e.g. {@code #12  ·  5-2  ·  ACC}. */
    static String recordLine(Team team) {
        if (team == null) {
            return "";
        }
        String conf = team.conference == null ? "" : team.conference.trim();
        String record = team.getWins() + "-" + team.getLosses();
        String poll = pollPrefix(team);
        String head = poll.isEmpty() ? record : poll + "  ·  " + record;
        return conf.isEmpty() ? head : head + "  ·  " + conf;
    }

    /** The toolbar's second line: {@code 5-2 · ACC · Week 8, 2026}. */
    static String toolbarLine(Team team, League league) {
        return (recordLine(team) + " \u00b7 " + simulation.SeasonPresentation.getWhenText(league)).replace("  \u00b7  ", " \u00b7 ");
    }
}
