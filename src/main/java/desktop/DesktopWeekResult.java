package desktop;

import simulation.Game;
import simulation.Team;

import java.util.List;

/**
 * Finds a team's last and next games for the home screen.
 */
final class DesktopWeekResult {

    private DesktopWeekResult() {}

    /**
     * Most recently played non-BYE game on the schedule (dashboard "Recent Outcome").
     */
    static Game findMostRecentPlayed(Team userTeam) {
        if (userTeam == null) {
            return null;
        }
        List<Game> schedule = userTeam.getGameSchedule();
        if (schedule == null || schedule.isEmpty()) {
            return null;
        }
        Game last = null;
        for (Game g : schedule) {
            Game usable = usableResult(g);
            if (usable != null) {
                last = usable;
            }
        }
        return last;
    }

    /**
     * Finds the next unplayed non-BYE game on the schedule (dashboard "Upcoming Matchup").
     */
    static Game findUpcomingGame(Team userTeam) {
        if (userTeam == null) {
            return null;
        }
        List<Game> schedule = userTeam.getGameSchedule();
        if (schedule == null || schedule.isEmpty()) {
            return null;
        }
        for (Game g : schedule) {
            if (!g.hasPlayed && !g.gameName.equals("BYE WEEK")) {
                return g;
            }
        }
        return null;
    }

    static String opponentName(Game g, Team userTeam) {
        if (g == null || userTeam == null) {
            return "Opponent";
        }
        if (g.homeTeam == userTeam) {
            return g.awayTeam != null ? g.awayTeam.getName() : "Opponent";
        }
        return g.homeTeam != null ? g.homeTeam.getName() : "Opponent";
    }

    static boolean userIsHome(Game g, Team userTeam) {
        return g != null && userTeam != null && g.homeTeam == userTeam;
    }

    static int userScore(Game g, Team userTeam) {
        if (g == null || userTeam == null) {
            return 0;
        }
        return userIsHome(g, userTeam) ? g.homeScore : g.awayScore;
    }

    static int opponentScore(Game g, Team userTeam) {
        if (g == null || userTeam == null) {
            return 0;
        }
        return userIsHome(g, userTeam) ? g.awayScore : g.homeScore;
    }

    private static Game usableResult(Game g) {
        if (g == null || !g.hasPlayed || "BYE WEEK".equals(g.gameName)) {
            return null;
        }
        return g;
    }
}
