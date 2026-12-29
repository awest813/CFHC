package simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import positions.Player;
import staff.HeadCoach;

/** An upcoming game, scouted: chances, how the teams compare, what to attack and who is hurt. */
public final class MatchupView {

    private final Game game;
    private final Team user;

    /** @param user the user's team, for advice when it plays in this game; may be null */
    public MatchupView(Game game, Team user) {
        this.game = game;
        this.user = game.homeTeam == user || game.awayTeam == user ? user : null;
    }

    public String title() {
        return game.awayTeam.getName() + (game.isNeutralSite() ? " v " : " at ") + game.homeTeam.getName();
    }

    public String note() {
        StringBuilder sb = new StringBuilder(BoxScoreView.kind(game));
        if (game.isNeutralSite()) sb.append(", neutral site");
        if (game.homecomingGame) sb.append(", homecoming");
        if (game.seniorDay) sb.append(", senior day");
        return sb.toString();
    }

    public int homeChance() {
        return WinChance.percent(game, game.homeTeam);
    }

    /** "Clemson 72% to win", for whoever is favored. */
    public String favorite() {
        int home = homeChance();
        return home == 50 ? "Even game" : (home > 50 ? game.homeTeam : game.awayTeam).getName() + " "
                + Math.max(home, 100 - home) + "% to win";
    }

    public boolean isUsers() {
        return user != null;
    }

    /** The two teams side by side: this season's play once both have played, then talent and coaching. */
    public List<BoxScoreView.Compare> teams() {
        Team a = game.awayTeam;
        Team h = game.homeTeam;
        List<BoxScoreView.Compare> out = new ArrayList<>();
        out.add(new BoxScoreView.Compare("Record", record(a), record(h), 0));
        if (a.numGames() > 0 && h.numGames() > 0) {
            per(out, "Points", a.getTeamPoints(), h.getTeamPoints(), a.getRankTeamPoints(), h.getRankTeamPoints());
            per(out, "Points allowed", a.getTeamOppPoints(), h.getTeamOppPoints(), a.getRankTeamOppPoints(), h.getRankTeamOppPoints());
            per(out, "Pass yards", a.getTeamPassYards(), h.getTeamPassYards(), a.getRankTeamPassYards(), h.getRankTeamPassYards());
            per(out, "Rush yards", a.getTeamRushYards(), h.getTeamRushYards(), a.getRankTeamRushYards(), h.getRankTeamRushYards());
            per(out, "Pass yards allowed", a.getTeamOppPassYards(), h.getTeamOppPassYards(), a.getRankTeamOppPassYards(), h.getRankTeamOppPassYards());
            per(out, "Rush yards allowed", a.getTeamOppRushYards(), h.getTeamOppRushYards(), a.getRankTeamOppRushYards(), h.getRankTeamOppRushYards());
        }
        ranked(out, "Offense rating", talent(a.getTeamOffTalent()), talent(h.getTeamOffTalent()), a.getRankTeamOffTalent(), h.getRankTeamOffTalent());
        ranked(out, "Defense rating", talent(a.getTeamDefTalent()), talent(h.getTeamDefTalent()), a.getRankTeamDefTalent(), h.getRankTeamDefTalent());
        out.add(new BoxScoreView.Compare("Head coach", coach(a), coach(h), Integer.compare(rating(h), rating(a))));
        out.add(new BoxScoreView.Compare("Offense", a.getPlaybookOffense().getStratName(), h.getPlaybookOffense().getStratName(), 0));
        out.add(new BoxScoreView.Compare("Defense", a.getPlaybookDefense().getStratName(), h.getPlaybookDefense().getStratName(), 0));
        return out;
    }

    private static String record(Team t) {
        return (t.getRankTeamPollScore() >= 1 && t.getRankTeamPollScore() <= 25 ? "#" + t.getRankTeamPollScore() + ", " : "")
                + t.getWins() + "-" + t.getLosses();
    }

    private static String talent(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static int rating(Team t) {
        HeadCoach hc = t.getHeadCoach();
        return hc == null ? 0 : hc.ratOvr;
    }

    private static String coach(Team t) {
        HeadCoach hc = t.getHeadCoach();
        return hc == null ? "None" : hc.getInitialName() + ", " + hc.ratOvr;
    }

    private void per(List<BoxScoreView.Compare> out, String label, int away, int home, int awayRank, int homeRank) {
        ranked(out, label, BoxScoreView.average(away, game.awayTeam.numGames()), BoxScoreView.average(home, game.homeTeam.numGames()), awayRank, homeRank);
    }

    private static void ranked(List<BoxScoreView.Compare> out, String label, String away, String home, int awayRank, int homeRank) {
        out.add(new BoxScoreView.Compare(label, away + rank(awayRank), home + rank(homeRank), Integer.compare(awayRank, homeRank)));
    }

    private static String rank(int rank) {
        return rank > 0 ? " (" + AwardText.ordinal(rank) + ")" : "";
    }

    /** What the staff would tell the user about this opponent; empty for other teams' games. */
    public List<String> advice() {
        List<String> out = new ArrayList<>();
        if (user == null) return out;
        Team them = game.homeTeam == user ? game.awayTeam : game.homeTeam;
        SchemeRoom room = new SchemeRoom(user, them);
        scheme(out, room, true, them.getPlaybookDefense().getStratName());
        scheme(out, room, false, them.getPlaybookOffense().getStratName());
        if (them.numGames() >= 3 && them.league != null) {
            int teams = them.league.getTeamList().size();
            int pass = them.getRankTeamOppPassYards();
            int rush = them.getRankTeamOppRushYards();
            if (Math.max(pass, rush) > teams / 2) {
                boolean throwIt = pass > rush;
                out.add((throwIt ? "Throw on them. They allow " : "Run on them. They allow ")
                        + BoxScoreView.average(throwIt ? them.getTeamOppPassYards() : them.getTeamOppRushYards(), them.numGames())
                        + (throwIt ? " passing" : " rushing") + " yards a game, " + AwardText.ordinal(Math.max(pass, rush)) + " in the country.");
            }
            int throwing = them.getRankTeamPassYards();
            int running = them.getRankTeamRushYards();
            if (Math.min(throwing, running) <= teams / 5) {
                out.add((throwing < running ? "Defend the pass first: " : "Stop the run first: ") + "their "
                        + (throwing < running ? "passing" : "rushing") + " offense is " + AwardText.ordinal(Math.min(throwing, running)) + ".");
            }
        }
        return out;
    }

    private static void scheme(List<String> out, SchemeRoom room, boolean offense, String theirs) {
        SchemeRoom.Option now = null;
        for (SchemeRoom.Option o : room.options(offense)) if (o.current()) now = o;
        if (now == null) return;
        SchemeRoom.Option better = room.better(offense);
        String line = "Your " + now.name() + " against their " + theirs + " is worth " + now.worthText() + ".";
        if (better != null && better.worth() - now.worth() >= 0.5) line += " " + better.name() + " is worth " + better.worthText() + ".";
        out.add(line);
    }

    /** Who is hurt on one side, the best first: "WR Cole Hart (84): out 3 weeks". */
    public List<String> injuries(boolean home) {
        List<Player> hurt = new InjuryReportView(home ? game.homeTeam : game.awayTeam).players();
        hurt.sort((x, y) -> Integer.compare(y.ratOvr, x.ratOvr));
        List<String> out = new ArrayList<>();
        for (Player p : hurt) {
            out.add(p.position + " " + p.name + " (" + p.ratOvr + "): " + InjuryReportView.status(p).toLowerCase(Locale.ROOT));
        }
        return out;
    }
}
