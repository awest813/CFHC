package simulation;

import java.util.ArrayList;
import java.util.List;

/**
 * What is expected of the user's team: the preseason projection, the goal his season is measured against and
 * anything that hangs over it. Reads the projections the engine made; never works them out again.
 *
 * @param conference such as "4th in the ACC"
 * @param goal       the finish that keeps the program's prestige where it is
 */
public record SeasonOutlook(int year, int rank, String record, String conference, String goal, List<String> notes) {

    public static SeasonOutlook of(League league) {
        Team team = league.userTeam;
        int games = 0;
        for (Game g : team.getGameSchedule()) if (g.isRegularSeasonSlot() && !g.isByeWeek()) games++;
        int place = 1;
        for (Conference c : league.getConferences()) {
            if (!c.confName.equals(team.getConference())) continue;
            for (Team t : c.confTeams) if (t != team && t.projectedPollRank < team.projectedPollRank) place++;
        }
        List<String> notes = new ArrayList<>();
        if (team.isBowlBan()) notes.add("A bowl ban keeps you out of the postseason this year.");
        else if (team.penalized) notes.add("An infraction last year cost the program some prestige.");
        if (team.facilityUpgrade) notes.add("Your training facilities are now level " + team.getTeamFacilities() + ".");
        if (league.isCareerMode() && team.getHeadCoach() != null) {
            int left = team.getHeadCoach().contractLength - team.getHeadCoach().contractYear;
            notes.add(left <= 1 ? "Your contract is up after this season." : "Your contract has " + left + " years left.");
        }
        notes.add(league.playoffFormat == PlayoffFormat.FOUR ? "Only the top four teams make the playoff."
                : league.playoffFormat.title + " make the playoff.");
        return new SeasonOutlook(league.getYear(), team.projectedPollRank,
                team.projectedWins + "-" + Math.max(0, games - team.projectedWins),
                AwardText.ordinal(place) + " in the " + team.getConference(),
                "Finish in the top " + goalRank(team), notes);
    }

    /** The final rank a team is measured against: its projection, within reach of the best and the worst. */
    static int goalRank(Team team) {
        int teams = team.league.getTeamList().size();
        int top = Math.max(1, (int) (teams * .125));
        int floor = Math.max(1, (int) (teams * .875));
        return Math.max(top, Math.min(floor, team.projectedPollRank));
    }

    /** The story in the preseason news. */
    String story(String school) {
        return year + " Outlook>" + school + " is projected to go " + record + ", finish " + conference + " and rank #" + rank
                + ". The goal is to " + Character.toLowerCase(goal.charAt(0)) + goal.substring(1) + ". " + String.join(" ", notes);
    }
}
