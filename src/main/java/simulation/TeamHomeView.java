package simulation;

import java.util.List;

import positions.Player;

/** The words on a team's home page. Reading it never changes the league. */
public final class TeamHomeView {

    private final Team team;

    public TeamHomeView(Team team) {
        this.team = team;
    }

    /** The first game not yet played, or null once the season is over. */
    public Game nextGame() {
        for (Game g : team.getGameSchedule()) {
            if (!g.hasPlayed && !g.isByeWeek()) return g;
        }
        return null;
    }

    /** What to say when there is no next game: a playoff bye, or a schedule that is played out. */
    public String noGameNote() {
        String bye = team.league.bowlManager.byeNote(team);
        return bye != null ? bye : "No games left on the schedule.";
    }

    /** The latest game played, or null before the first. */
    public Game lastGame() {
        List<Game> games = team.getGameSchedule();
        for (int i = games.size() - 1; i >= 0; i--) {
            if (games.get(i).hasPlayed && !games.get(i).isByeWeek()) return games.get(i);
        }
        return null;
    }

    public int week(Game game) {
        return game.week > 0 ? game.week : team.getGameSchedule().indexOf(game) + 1;
    }

    public Team opponent(Game game) {
        return game.homeTeam == team ? game.awayTeam : game.homeTeam;
    }

    /** "beat Clemson 31-21", or null before the first game. */
    public String lastResult() {
        Game g = lastGame();
        if (g == null) return null;
        int us = g.homeTeam == team ? g.homeScore : g.awayScore;
        int them = g.homeTeam == team ? g.awayScore : g.homeScore;
        return (us > them ? "beat " : "lost to ") + opponent(g).getName() + " " + Math.max(us, them) + "-" + Math.min(us, them);
    }

    /** One line per player who is out or playing hurt. */
    public String injuries() {
        StringBuilder sb = new StringBuilder();
        for (Player p : new InjuryReportView(team).players()) {
            line(sb, p, p.injury.isSeasonEnding() ? "season" : p.injury.duration + " wk");
        }
        return sb.length() == 0 ? "None" : sb.toString();
    }

    public String suspensions() {
        StringBuilder sb = new StringBuilder();
        for (Player p : team.getAllPlayers()) {
            if (p.isSuspended) line(sb, p, p.weeksSuspended + " wk");
        }
        return sb.length() == 0 ? "None" : sb.toString();
    }

    private static void line(StringBuilder sb, Player p, String howLong) {
        if (sb.length() > 0) sb.append('\n');
        sb.append(p.position).append(' ').append(p.name).append(", ").append(howLong);
    }

    /** The newest league headlines, one per line. */
    public String headlines(int most) {
        List<String> all = team.league.getNewsHeadlines();
        StringBuilder sb = new StringBuilder();
        for (String h : all.subList(0, Math.min(most, all.size()))) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(h.split(">", 2)[0].trim());
        }
        return sb.toString();
    }
}
