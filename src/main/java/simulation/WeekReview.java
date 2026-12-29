package simulation;

import java.util.ArrayList;
import java.util.List;

import positions.Player;

/** The week just played, for the page both apps open after it: the user's result, the poll, news, injuries and the next game. */
public final class WeekReview {

    /** @param move places gained in the poll since last week; 0 for none. {@code entered} when it was unranked. */
    public record Ranked(int rank, Team team, String record, int move, boolean entered) {
    }

    public final String title;
    /** The user's game, or null in a week without one. */
    public final Game game;
    /** "Won 31-17 at Clemson", "Open week", or empty when the season is over for the user. */
    public final String result;
    /** 1 for a win, -1 for a loss, 0 for neither. */
    public final int outcome;
    /** The best passer, rusher, receiver and defender of the user's team. */
    public final List<String> leaders;
    /** The top ten, and the user's team wherever it is. */
    public final List<Ranked> poll;
    public final List<String> headlines;
    public final List<String> injuries;
    /** The user's next game, or null when none is set. */
    public final Game next;

    private WeekReview(League league, int week, Game played) {
        Team user = league.userTeam;
        title = SeasonPresentation.getWeekPageName(week + 1, league.regSeasonWeeks, league.playoffFormat);
        game = played;
        List<String> best = new ArrayList<>();
        if (game != null) {
            boolean home = game.homeTeam == user;
            int us = home ? game.homeScore : game.awayScore;
            int them = home ? game.awayScore : game.homeScore;
            outcome = Integer.compare(us, them);
            result = (outcome > 0 ? "Won " : outcome < 0 ? "Lost " : "Tied ") + us + "-" + them
                    + (game.isNeutralSite() ? " v " : home ? " v " : " at ") + (home ? game.awayTeam : game.homeTeam).getName();
            for (BoxScoreView.Compare c : new BoxScoreView(game).leaders()) {
                String line = home ? c.home() : c.away();
                if (!line.equals("None")) best.add(line.replace("\n", ": "));
            }
        } else {
            outcome = 0;
            Game open = user == null ? null : league.userGameForWeek(week);
            result = open != null && open.isByeWeek() ? "Open week" : "";
        }
        leaders = best;
        poll = poll(league);
        headlines = headlines(league, week + 1);
        injuries = user == null ? List.of() : injuries(user);
        next = user == null ? null : next(user);
    }

    /** The review of {@code week}, in which the user played {@code played} or, when null, no game. Null outside the season. */
    static WeekReview of(League league, int week, Game played) {
        return week < 1 || week > SeasonFlowOrder.nationalChampionshipWeek(league.regSeasonWeeks) ? null
                : new WeekReview(league, week, played);
    }

    private static List<Ranked> poll(League league) {
        List<Team> teams = new ArrayList<>(league.getTeamList());
        teams.sort((a, b) -> Integer.compare(a.getRankTeamPollScore(), b.getRankTeamPollScore()));
        List<Ranked> out = new ArrayList<>();
        for (Team t : teams) {
            int now = t.getRankTeamPollScore();
            if (now < 1 || (now > 10 && t != league.userTeam)) continue;
            int before = t.getPrevRankTeamPollScore();
            out.add(new Ranked(now, t, t.getWins() + "-" + t.getLosses(), before < 1 ? 0 : before - now, before < 1));
        }
        return out;
    }

    private static final int HEADLINES = 6;

    /** The week's biggest news, worded as on the news page and in its order: the user's team first, then the top stories. */
    private static List<String> headlines(League league, int page) {
        List<String> out = new ArrayList<>();
        for (NewsPage.Section section : NewsPage.of(league, page)) {
            boolean yours = league.userTeam != null && section.title().equals(league.userTeam.getName());
            if (!yours && !section.title().equals(NewsPage.TOP)) continue;
            for (NewsPage.Story story : section.stories()) {
                int room = Math.min(3, HEADLINES - out.size());
                if (room <= 0) return out;
                if (story.lines().isEmpty()) out.add(story.title());
                for (NewsPage.Line line : story.lines().subList(0, Math.min(room, story.lines().size()))) out.add(line.text());
            }
        }
        return out;
    }

    private static List<String> injuries(Team user) {
        List<String> out = new ArrayList<>();
        for (Player p : new InjuryReportView(user).players()) {
            out.add(p.position + " " + p.name + ": " + InjuryReportView.injury(p) + ", " + InjuryReportView.status(p).toLowerCase(java.util.Locale.ROOT));
        }
        return out;
    }

    private static Game next(Team user) {
        for (Game g : user.getGameSchedule()) {
            if (!g.hasPlayed) return g.isByeWeek() ? null : g;
        }
        return null;
    }
}
