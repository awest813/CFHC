package simulation;

import java.util.ArrayList;

import positions.Player;
import positions.PlayerCB;
import positions.PlayerDL;
import positions.PlayerK;
import positions.PlayerLB;
import positions.PlayerOL;
import positions.PlayerQB;
import positions.PlayerRB;
import positions.PlayerS;
import positions.PlayerTE;
import positions.PlayerWR;

/**
 * Manages team roster operations: player lists, sorting, injuries,
 * redshirts, and transfers. Decoupled from Team via the Team reference
 * passed at construction.
 */
public class RosterManager {

    private final Team team;

    RosterManager(Team team) {
        this.team = team;
    }

    public ArrayList<Player> getAllPlayers() {
        ArrayList<Player> allPlayersList = new ArrayList<>();
        allPlayersList.addAll(team.teamQBs);
        allPlayersList.addAll(team.teamRBs);
        allPlayersList.addAll(team.teamWRs);
        allPlayersList.addAll(team.teamTEs);
        allPlayersList.addAll(team.teamOLs);
        allPlayersList.addAll(team.teamKs);
        allPlayersList.addAll(team.teamDLs);
        allPlayersList.addAll(team.teamLBs);
        allPlayersList.addAll(team.teamCBs);
        allPlayersList.addAll(team.teamSs);
        return allPlayersList;
    }

    public void sortPlayers() {
        for (String position : Team.RECRUIT_POSITIONS) DepthChart.sort(team.getPositionList(position));
    }

    public void healInjury(int weeks) {
        ArrayList<Player> teamPlayers = getAllPlayers();
        for (Player z : teamPlayers) {
            if (z.injury != null) {
                z.injury.advanceGame(weeks);
                if (z.injury == null) {
                    team.removePlayerInjured(z);
                    sortByPosition(z);
                }
            }
        }
    }

    public void curePlayers() {
        curePlayersPosition(team.teamQBs);
        curePlayersPosition(team.teamRBs);
        curePlayersPosition(team.teamWRs);
        curePlayersPosition(team.teamTEs);
        curePlayersPosition(team.teamOLs);
        curePlayersPosition(team.teamKs);
        curePlayersPosition(team.teamDLs);
        curePlayersPosition(team.teamLBs);
        curePlayersPosition(team.teamCBs);
        curePlayersPosition(team.teamSs);
        team.clearPlayersInjured();
        sortPlayers();
    }

    public void curePlayersPosition(ArrayList<? extends Player> players) {
        for (Player p : players) {
            p.injury = null;
            p.isInjured = false;
        }
    }

    public java.util.List<Player> getPlayersInjured() {
        return team.getPlayersInjured();
    }

    public java.util.List<Player> getPlayersLeaving() {
        return team.getPlayersLeaving();
    }

    public java.util.List<Player> getPlayersTransferring() {
        return team.getTransferringPlayers();
    }

    public java.util.List<String> getRedshirtList() {
        return team.getRedshirtList();
    }

    public int getTeamSize() {
        int size = team.teamQBs.size() + team.teamRBs.size() + team.teamWRs.size() + team.teamTEs.size() + team.teamOLs.size() + team.teamKs.size() + team.teamDLs.size() + team.teamLBs.size() + team.teamCBs.size() + team.teamSs.size();
        return size;
    }

    public void sortByPosition(Player p) {
        java.util.List<? extends Player> players = team.getPositionList(p.position);
        if (players != null) DepthChart.sort(players);
    }

    public void addPlayer(Player p) {
        if (p.position.equals("QB")) team.teamQBs.add(new PlayerQB(p, team));
        else if (p.position.equals("RB")) team.teamRBs.add(new PlayerRB(p, team));
        else if (p.position.equals("WR")) team.teamWRs.add(new PlayerWR(p, team));
        else if (p.position.equals("TE")) team.teamTEs.add(new PlayerTE(p, team));
        else if (p.position.equals("OL")) team.teamOLs.add(new PlayerOL(p, team));
        else if (p.position.equals("K")) team.teamKs.add(new PlayerK(p, team));
        else if (p.position.equals("DL")) team.teamDLs.add(new PlayerDL(p, team));
        else if (p.position.equals("LB")) team.teamLBs.add(new PlayerLB(p, team));
        else if (p.position.equals("CB")) team.teamCBs.add(new PlayerCB(p, team));
        else if (p.position.equals("S")) team.teamSs.add(new PlayerS(p, team));
    }
}
