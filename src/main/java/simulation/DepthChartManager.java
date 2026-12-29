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
import staff.HeadCoach;

public class DepthChartManager {

    private final Team team;

    DepthChartManager(Team team) {
        this.team = team;
    }

    public java.util.List<? extends Player> getPositionList(String pos) {
        return switch (pos) {
            case "QB" -> team.teamQBs;
            case "RB" -> team.teamRBs;
            case "WR" -> team.teamWRs;
            case "TE" -> team.teamTEs;
            case "OL" -> team.teamOLs;
            case "K"  -> team.teamKs;
            case "DL" -> team.teamDLs;
            case "LB" -> team.teamLBs;
            case "CB" -> team.teamCBs;
            case "S"  -> team.teamSs;
            default   -> null;
        };
    }

    public HeadCoach getHC() {
        return team.HC;
    }

    public PlayerQB getQB(int depth) {
        if (team.teamQBs.isEmpty()) return null;
        if (depth >= team.teamQBs.size()) depth = 0;
        return team.teamQBs.get(depth);
    }

    public PlayerRB getRB(int depth) {
        if (team.teamRBs.isEmpty()) return null;
        if (depth >= team.teamRBs.size()) depth = 0;
        return team.teamRBs.get(depth);
    }

    public PlayerWR getWR(int depth) {
        if (team.teamWRs.isEmpty()) return null;
        if (depth >= team.teamWRs.size()) depth = 0;
        return team.teamWRs.get(depth);
    }

    public PlayerTE getTE(int depth) {
        if (team.teamTEs.isEmpty()) return null;
        if (depth >= team.teamTEs.size()) depth = 0;
        return team.teamTEs.get(depth);
    }

    public PlayerK getK(int depth) {
        if (team.teamKs.isEmpty()) return null;
        if (depth >= team.teamKs.size()) depth = 0;
        return team.teamKs.get(depth);
    }

    public PlayerOL getOL(int depth) {
        if (team.teamOLs.isEmpty()) return null;
        if (depth >= team.teamOLs.size()) depth = 0;
        return team.teamOLs.get(depth);
    }

    public PlayerDL getDL(int depth) {
        if (team.teamDLs.isEmpty()) return null;
        if (depth >= team.teamDLs.size()) depth = 0;
        return team.teamDLs.get(depth);
    }

    public PlayerLB getLB(int depth) {
        if (team.teamLBs.isEmpty()) return null;
        if (depth >= team.teamLBs.size()) depth = 0;
        return team.teamLBs.get(depth);
    }

    public PlayerCB getCB(int depth) {
        if (team.teamCBs.isEmpty()) return null;
        if (depth >= team.teamCBs.size()) depth = 0;
        return team.teamCBs.get(depth);
    }

    public PlayerS getS(int depth) {
        if (team.teamSs.isEmpty()) return null;
        if (depth >= team.teamSs.size()) depth = 0;
        return team.teamSs.get(depth);
    }

    public void addGamePlayedPlayers() {
        java.util.List<Player> allPlayers = team.getAllPlayers();
        for (int i = 0; i < allPlayers.size(); ++i) {
            if (allPlayers.get(i).gameSnaps > 0) allPlayers.get(i).recordGame(1);
        }
    }

    public void addGamesStartedPlayers() {
        addGamePlayedList(team.teamQBs, team.startersQB);
        addGamePlayedList(team.teamRBs, team.startersRB);
        addGamePlayedList(team.teamWRs, team.startersWR);
        addGamePlayedList(team.teamTEs, team.startersTE);
        addGamePlayedList(team.teamOLs, team.startersOL);
        addGamePlayedList(team.teamKs, team.startersK);
        addGamePlayedList(team.teamDLs, team.startersDL);
        addGamePlayedList(team.teamLBs, team.startersLB);
        addGamePlayedList(team.teamCBs, team.startersCB);
        addGamePlayedList(team.teamSs, team.startersS);
    }

    public void addGamePlayedList(ArrayList<? extends Player> playerList, int starters) {
        int started = 0;
        for (Player p : playerList) {
            if (started == starters) break;
            if (!Game.canPlay(p)) continue;
            p.recordGameStarted(1);
            p.gameSnaps++; // a start is a game played, even for a kicker who never kicks
            started++;
        }
    }

}
