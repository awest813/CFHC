package simulation;

import positions.Player;
import staff.HeadCoach;
import staff.Staff;

import java.util.ArrayList;
import java.util.List;

/** The awards screen: how the races stand until the conference championships are played, the winners from then on. */
public record AwardsView(boolean decided, String note, List<Race> races, List<HonorTeam> teams) {

    private static final int FINALISTS = 5;
    private static final int LEADERS = 10;

    /**
     * @param line   what he has done this season
     * @param player null for a coach, as {@code coach} is for a player
     */
    public record Candidate(int rank, String name, String position, String line, boolean yours, Team team,
                            Player player, Staff coach) {
        /** "Clemson, 11-2". */
        public String school() {
            return team == null ? "" : team.getName() + ", " + team.getWins() + "-" + team.getLosses();
        }
    }

    public record Race(String title, List<Candidate> candidates) {
    }

    public record HonorTeam(String title, List<Candidate> members) {
    }

    public static AwardsView of(League league) {
        league.ensureSeasonAwardsForRead();
        boolean decided = league.seasonAwardsDecided;
        int shown = decided ? FINALISTS : LEADERS;
        List<Race> races = new ArrayList<>();
        race(races, "Offensive Player of the Year", decided ? league.heismanCandidates : LeagueAwards.offense(league), shown, league);
        race(races, "Defensive Player of the Year", decided ? league.defPOTYCandidates : LeagueAwards.defense(league), shown, league);
        race(races, "Lineman of the Year", decided ? league.linemanPOTYCandidates : LeagueAwards.linemen(league), shown, league);
        race(races, "Freshman of the Year", decided ? league.freshmanCandidates : LeagueAwards.freshmen(league), shown, league);
        List<HeadCoach> coaches = new ArrayList<>(league.rankHC());
        if (decided && league.coachWinner != null && coaches.remove(league.coachWinner)) coaches.add(0, league.coachWinner);
        List<Candidate> bench = new ArrayList<>();
        for (int i = 0; i < Math.min(shown, coaches.size()); i++) {
            HeadCoach c = coaches.get(i);
            bench.add(new Candidate(i + 1, c.name, "HC", "#" + c.team.getRankTeamPollScore() + " in the poll",
                    c.team == league.userTeam, c.team, null, c));
        }
        races.add(new Race("Coach of the Year", bench));

        List<HonorTeam> teams = new ArrayList<>();
        if (decided) {
            team(teams, "All-America first team", league.allAmericans, league);
            team(teams, "All-America second team", league.allAmericans2, league);
            team(teams, "All-freshman team", league.allFreshman, league);
            // The user's own conference first.
            List<Conference> conferences = new ArrayList<>(league.getConferences());
            if (league.userTeam != null) {
                conferences.sort((a, b) -> Boolean.compare(b.confTeams.contains(league.userTeam), a.confTeams.contains(league.userTeam)));
            }
            for (Conference c : conferences) team(teams, "All-" + c.confName, c.allConfPlayers, league);
        }
        return new AwardsView(decided, note(league, decided), races, teams);
    }

    private static String note(League league, boolean decided) {
        if (decided) {
            int yours = 0;
            for (List<Player> honored : List.of(league.allAmericans, league.allAmericans2)) {
                for (Player p : honored) if (p.team == league.userTeam) yours++;
            }
            return yours == 0 || league.userTeam == null ? "This season's winners."
                    : "This season's winners. " + league.userTeam.getName() + " has " + AwardText.count(yours, "All-American") + ".";
        }
        return league.currentWeek < 1 ? "The races start when the season does." : "How the races stand. Winners are named after the conference championships.";
    }

    private static void race(List<Race> races, String title, List<Player> ranked, int shown, League league) {
        List<Candidate> out = new ArrayList<>();
        for (int i = 0; ranked != null && i < Math.min(shown, ranked.size()); i++) {
            Player p = ranked.get(i);
            if (p.team == null) continue;
            out.add(candidate(i + 1, p, league));
        }
        races.add(new Race(title, out));
    }

    private static void team(List<HonorTeam> teams, String title, List<Player> members, League league) {
        if (members == null || members.isEmpty()) return;
        List<Candidate> out = new ArrayList<>();
        for (Player p : members) out.add(candidate(0, p, league));
        teams.add(new HonorTeam(title, out));
    }

    private static Candidate candidate(int rank, Player p, League league) {
        return new Candidate(rank, p.name, p.position, AwardText.seasonLine(p), p.team == league.userTeam, p.team, p, null);
    }
}
