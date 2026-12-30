package simulation;

import java.util.ArrayList;
import java.util.List;

import positions.Player;
import staff.HeadCoach;

/**
 * What is waiting for the user's decision right now, most urgent first. Both
 * home screens list it and open the screen each item names. Reading it never
 * changes the league.
 */
public final class CoachAgenda {

    /** The screen that deals with an item. */
    public enum Target { INJURIES, PORTAL, REDSHIRTS, DEPTH_CHART, RECRUITING, PRACTICE, SCHEMES, PROGRAM, COACH }

    /** One thing to do: a short instruction, and why. */
    public record Item(String title, String detail, Target target) {}

    /** Points a game a better scheme must gain before the list mentions it. */
    private static final double SCHEME_GAIN = 3;

    private CoachAgenda() {}

    public static List<Item> of(League league) {
        List<Item> items = new ArrayList<>();
        Team team = league != null ? league.userTeam : null;
        if (team == null) return items;

        portal(league, items);
        if (SeasonFlowOrder.isRecruitingGate(league.currentWeek, league.regSeasonWeeks) && league.recruitingPhaseActive) {
            items.add(new Item("Finish your signing class", "Recruiting is open.", Target.RECRUITING));
        }
        if (hasGameLeft(team)) {
            injuries(team, items);
            shortHanded(team, items);
            schemes(team, items);
        }
        if (SeasonFlowOrder.isRedshirtWindow(league.currentWeek)) {
            items.add(new Item("Decide who redshirts", "The window closes when Week 1 kicks off.", Target.REDSHIRTS));
            if (team.practiceFocus == null || team.practiceFocus == PracticeFocus.BALANCED) {
                items.add(new Item("Pick a practice focus", "Practice is balanced right now.", Target.PRACTICE));
            }
        }
        coach(team, items);
        return items;
    }

    /** Lineup questions only matter while there is a game to play. */
    private static boolean hasGameLeft(Team team) {
        for (Game g : team.getGameSchedule()) {
            if (!g.hasPlayed && !g.isByeWeek()) return true;
        }
        return team.league.bowlManager.byeNote(team) != null;
    }

    private static void portal(League league, List<Item> items) {
        List<Player> asking = new ArrayList<>();
        for (Player p : TransferPortal.players(league)) {
            if (TransferPortal.isWaiting(league, p)) asking.add(p);
        }
        if (!asking.isEmpty()) {
            items.add(new Item("Answer " + AwardText.count(asking.size(), "transfer request"), names(asking), Target.PORTAL));
        }
        int left = TransferPortal.isOpen(league) ? TransferPortal.offersLeft(league) : 0;
        if (left > 0) {
            items.add(new Item("Make transfer offers", AwardText.count(left, "offer") + " left. The portal closes this week.",
                    Target.PORTAL));
        }
    }

    private static void injuries(Team team, List<Item> items) {
        List<Player> waiting = new ArrayList<>();
        for (Player p : new InjuryReportView(team).players()) {
            if (Injuries.canPlayHurt(p) && !Injuries.isPlayingHurt(p)) waiting.add(p);
        }
        if (!waiting.isEmpty()) {
            items.add(new Item(waiting.size() == 1 ? "Play or sit a hurt player"
                    : "Play or sit " + waiting.size() + " hurt players", names(waiting), Target.INJURIES));
        }
    }

    /** Positions without enough available players to fill the starting spots. */
    private static void shortHanded(Team team, List<Item> items) {
        for (int i = 0; i < Team.RECRUIT_POSITIONS.length; i++) {
            int able = 0;
            for (Player p : team.getPositionList(Team.RECRUIT_POSITIONS[i])) {
                if (Game.canPlay(p) && !p.isRedshirt && !p.isTransfer) able++;
            }
            int spots = team.startersAt(i);
            if (able < spots) {
                items.add(new Item("Short at " + Team.RECRUIT_POSITIONS[i],
                        able + " available for " + AwardText.count(spots, "starting spot") + ".", Target.DEPTH_CHART));
            }
        }
    }

    /** The side of the ball where another scheme would help most against the next opponent. */
    private static void schemes(Team team, List<Item> items) {
        SchemeRoom room = new SchemeRoom(team);
        if (room.staffChooses()) return;
        String title = null;
        String detail = null;
        double most = SCHEME_GAIN;
        for (boolean offense : new boolean[] {true, false}) {
            SchemeRoom.Option better = room.better(offense);
            if (better == null) continue;
            double now = room.options(offense).get(offense ? team.getPlaybookOffNum() : team.getPlaybookDefNum()).worth();
            if (better.worth() - now >= most) {
                most = better.worth() - now;
                title = offense ? "Look at your offensive scheme" : "Look at your defensive scheme";
                detail = better.name() + " is worth " + SchemeRoom.points(most).substring(1) + " more against "
                        + SchemeRoom.nextOpponent(team).getName() + ".";
            }
        }
        if (title != null) items.add(new Item(title, detail, Target.SCHEMES));
    }

    private static void coach(Team team, List<Item> items) {
        HeadCoach hc = team.getHeadCoach();
        if (hc == null) return;
        JobSecurity job = JobSecurity.of(team);
        if (job == JobSecurity.HOT_SEAT || job == JobSecurity.UNEASY) {
            items.add(new Item(job == JobSecurity.HOT_SEAT ? "You are on the hot seat" : "Your job is not safe",
                    job.note(), Target.COACH));
        }
        for (int b = 0; b < CoachSkills.BRANCH_COUNT; b++) {
            int rank = CoachSkills.getRank(hc.coachSkillRanksBits, b);
            if (rank < CoachSkills.MAX_RANK && hc.coachSkillXp >= CoachSkills.costForNextRank(rank)) {
                items.add(new Item("Upgrade a coaching skill", hc.coachSkillXp + " XP to spend.", Target.PROGRAM));
                return;
            }
        }
    }

    /** "QB Cole Hart, OL Dre Boyd and 2 more". */
    private static String names(List<Player> players) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(2, players.size()); i++) {
            if (i > 0) sb.append(", ");
            sb.append(players.get(i).position).append(' ').append(players.get(i).name);
        }
        if (players.size() > 2) sb.append(" and ").append(players.size() - 2).append(" more");
        return sb.toString();
    }
}
