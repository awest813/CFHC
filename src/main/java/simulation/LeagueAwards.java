package simulation;

import comparator.CompPlayerHeisman;
import positions.Player;
import staff.HeadCoach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * Decides the season's awards and tells the news. {@link League#decideSeasonAwards()} runs it once, after the
 * conference championships; {@link AwardsView} shows the races before that and the results after.
 */
public final class LeagueAwards {

    /** Who gets how many places on an all-star team, in the order they are listed. */
    private static final String[] POSITIONS = {"QB", "RB", "WR", "TE", "OL", "K", "DL", "LB", "CB", "S"};
    private static final int[] PLACES = {1, 2, 3, 1, 5, 1, 4, 3, 3, 2};
    private static final int FINALISTS = 5;

    private LeagueAwards() {}

    // ------------------------------------------------------------------ candidates, best first

    static ArrayList<Player> offense(League league) {
        return ranked(league.teamList, p -> "QB RB WR TE".contains(p.position));
    }

    static ArrayList<Player> defense(League league) {
        return ranked(league.teamList, p -> "DL LB CB".contains(p.position) || p.position.equals("S"));
    }

    /** The blockers' award: a pass rusher has the defensive one to play for. */
    static ArrayList<Player> linemen(League league) {
        return ranked(league.teamList, p -> p.position.equals("OL"));
    }

    /** Kickers and blockers are scored on scales of their own, so they do not stand against the others. */
    static ArrayList<Player> freshmen(League league) {
        return ranked(league.teamList, p -> p.year == 1 && !p.position.equals("OL") && !p.position.equals("K"));
    }

    static ArrayList<Player> ranked(List<Team> teams, Predicate<Player> eligible) {
        ArrayList<Player> out = new ArrayList<>();
        for (Team t : teams) {
            for (Player p : t.getAllPlayers()) {
                if (eligible.test(p)) out.add(p);
            }
        }
        Collections.sort(out, new CompPlayerHeisman());
        return out;
    }

    /** The {@code nth} best team these schools can field; short where they have too few players. */
    static List<Player> pickTeam(List<Team> teams, Predicate<Player> eligible, int nth) {
        List<Player> out = new ArrayList<>();
        for (int i = 0; i < POSITIONS.length; i++) {
            String position = POSITIONS[i];
            List<Player> best = ranked(teams, p -> p.position.equals(position) && eligible.test(p));
            int from = Math.min(best.size(), (nth - 1) * PLACES[i]);
            out.addAll(best.subList(from, Math.min(best.size(), from + PLACES[i])));
        }
        return out;
    }

    // ------------------------------------------------------------------ deciding

    static void decide(League league) {
        if (!league.heismanDecided) {
            league.heismanDecided = true;
            league.heismanCandidates = offense(league);
            league.heisman = playerOfTheYear(league, "Offensive Player of the Year", league.heismanCandidates);
            league.heismanWinnerStrFull = text("Offensive Player of the Year", league.heismanCandidates);
        }
        if (!league.defPOTYDecided) {
            league.defPOTYDecided = true;
            league.defPOTYCandidates = defense(league);
            league.defPOTY = playerOfTheYear(league, "Defensive Player of the Year", league.defPOTYCandidates);
            league.defPOTYWinnerStrFull = text("Defensive Player of the Year", league.defPOTYCandidates);
        }
        if (!league.linemanPOTYDecided) {
            league.linemanPOTYDecided = true;
            league.linemanPOTYCandidates = linemen(league);
            league.linemanPOTY = playerOfTheYear(league, "Lineman of the Year", league.linemanPOTYCandidates);
            league.linemanPOTYWinnerStrFull = text("Lineman of the Year", league.linemanPOTYCandidates);
        }
        if (!league.coachAwardDecided) {
            league.coachAwardDecided = true;
            coachOfTheYear(league);
        }
        if (!league.freshmanDecided) {
            league.freshmanDecided = true;
            league.freshmanCandidates = freshmen(league);
            league.freshman = league.freshmanCandidates.isEmpty() ? null : league.freshmanCandidates.get(0);
            if (league.freshman != null) {
                league.freshman.wonTopFreshman = true;
                league.freshman.team.getHeadCoach().recordTopFreshman(1);
                announce(league, "Freshman Player of the Year", league.freshman);
            }
            league.freshmanWinnerStrFull = text("Freshman Player of the Year", league.freshmanCandidates);
        }
        if (league.allFreshman.isEmpty()) {
            league.allFreshman.addAll(pickTeam(league.teamList, p -> p.year == 1, 1));
            for (Player p : league.allFreshman) {
                p.wonAllFreshman = true;
                p.team.getHeadCoach().recordAllFreshman(1);
            }
        }
        if (league.allAmericans.isEmpty()) {
            league.allAmericans.addAll(pickTeam(league.teamList, p -> true, 1));
            league.allAmericans2.addAll(pickTeam(league.teamList, p -> true, 2));
            for (List<Player> team : List.of(league.allAmericans, league.allAmericans2)) {
                for (Player p : team) {
                    p.wonAllAmerican = true;
                    p.team.getHeadCoach().recordAllAmericans(1);
                }
            }
        }
    }

    /** Counted here, once per award; {@link Player#addSeasonAwards} does not count these again. */
    private static Player playerOfTheYear(League league, String award, List<Player> candidates) {
        if (candidates.isEmpty()) return null;
        Player winner = candidates.get(0);
        winner.wonHeisman = true;
        winner.recordHeismans(1);
        winner.team.getHeadCoach().recordHeismans(1);
        announce(league, award, winner);
        return winner;
    }

    private static void announce(League league, String award, Player winner) {
        league.newsStories.get(league.currentWeek + 1).add(winner.name + " is the " + award + "!>" + congratulate(award, winner));
        league.newsHeadlines.add(winner.team.getName() + " " + winner.position + " " + winner.name + " is the " + award + "!");
    }

    private static void coachOfTheYear(League league) {
        List<HeadCoach> candidates = league.rankHC();
        if (candidates.isEmpty()) {
            league.coachWinnerStrFull = "No Head Coach of the Year candidates this season.";
            return;
        }
        HeadCoach winner = candidates.get(0);
        league.coachWinner = winner;
        winner.recordCOTY(1);
        winner.wonTopHC = true;
        league.newsStories.get(league.currentWeek + 1).add("Head Coach of the Year Announced>This year's top head coach award was given to "
                + winner.name + " of " + winner.team.getName() + ".");
        league.newsHeadlines.add(winner.team.getName() + " " + winner.name + " is the Head Coach of the Year!");
        league.coachWinnerStrFull = "Congratulations to the Head Coach of the Year, " + winner.name + ", who led "
                + winner.team.getName() + AwardText.recordClause(winner.team);
    }

    private static String congratulate(String award, Player p) {
        return "Congratulations to the " + award + ", " + p.team.getName() + " " + p.position + " " + p.name + " [" + p.getYrStr()
                + "]: " + AwardText.seasonLine(p) + ". He led " + p.team.getName() + AwardText.recordClause(p.team);
    }

    private static String text(String award, List<Player> candidates) {
        if (candidates.isEmpty()) return "No " + award + " candidates this season.";
        StringBuilder sb = new StringBuilder(congratulate(award, candidates.get(0))).append("\n\nFinalists:");
        for (int i = 0; i < Math.min(FINALISTS, candidates.size()); i++) {
            Player p = candidates.get(i);
            sb.append('\n').append(i + 1).append(". ").append(p.position).append(' ').append(p.name).append(", ")
                    .append(p.team.getName()).append(": ").append(AwardText.seasonLine(p));
        }
        return sb.toString();
    }
}
