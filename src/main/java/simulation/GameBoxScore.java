package simulation;

import java.util.ArrayList;
import java.util.List;

import positions.Player;

class GameBoxScore {

    private final Game game;

    GameBoxScore(Game game) {
        this.game = game;
    }

    void buildStatistics() {
        Player player;
        game.homePassingStats = new ArrayList<>();
        game.awayPassingStats = new ArrayList<>();
        game.homeRushingStats = new ArrayList<>();
        game.awayRushingStats = new ArrayList<>();
        game.homeReceivingStats = new ArrayList<>();
        game.awayReceivingStats = new ArrayList<>();
        game.homeKickingStats = new ArrayList<>();
        game.awayKickingStats = new ArrayList<>();
        game.homeDefenseStats = new ArrayList<>();
        game.awayDefenseStats = new ArrayList<>();

        List<Player> allHomePlayers = game.homeTeam.getAllPlayers();
        List<Player> allAwayPlayers = game.awayTeam.getAllPlayers();

        for (int i = 0; i < allHomePlayers.size(); ++i) {
            if (allHomePlayers.get(i).gamePassAtempts > 0) {
                player = allHomePlayers.get(i);
                game.homePassingStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gamePassYards + "," + player.gamePassComplete + "," + player.gamePassAtempts + "," + player.gamePassTDs + "," + player.gamePassInts + "," + player.gameSacks);
            }
        }

        for (int i = 0; i < allAwayPlayers.size(); ++i) {
            if (allAwayPlayers.get(i).gamePassAtempts > 0) {
                player = allAwayPlayers.get(i);
                game.awayPassingStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gamePassYards + "," + player.gamePassComplete + "," + player.gamePassAtempts + "," + player.gamePassTDs + "," + player.gamePassInts + "," + player.gameSacks);
            }
        }

        for (int i = 0; i < allHomePlayers.size(); ++i) {
            if (allHomePlayers.get(i).gameRushAttempts > 0) {
                player = allHomePlayers.get(i);
                game.homeRushingStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gameRushYards + "," + player.gameRushAttempts + "," + player.gameRushTDs + "," + player.gameFumbles);
            }
        }

        for (int i = 0; i < allAwayPlayers.size(); ++i) {
            if (allAwayPlayers.get(i).gameRushAttempts > 0) {
                player = allAwayPlayers.get(i);
                game.awayRushingStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gameRushYards + "," + player.gameRushAttempts + "," + player.gameRushTDs + "," + player.gameFumbles);
            }
        }

        for (int i = 0; i < allHomePlayers.size(); ++i) {
            if (allHomePlayers.get(i).gameReceptions > 0) {
                player = allHomePlayers.get(i);
                game.homeReceivingStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gameRecYards + "," + player.gameReceptions + "," + player.gameTargets + "," + player.gameRecTDs + "," + player.gameDrops);
            }
        }

        for (int i = 0; i < allAwayPlayers.size(); ++i) {
            if (allAwayPlayers.get(i).gameReceptions > 0) {
                player = allAwayPlayers.get(i);
                game.awayReceivingStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gameRecYards + "," + player.gameReceptions + "," + player.gameTargets + "," + player.gameRecTDs + "," + player.gameDrops);
            }
        }

        player = game.homeTeam.getK(0);
        if (player != null) {
            game.homeKickingStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gameFGMade + "," + player.gameFGAttempts + "," + player.gameXPMade + "," + player.gameXPAttempts);
        }
        player = game.awayTeam.getK(0);
        if (player != null) {
            game.awayKickingStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gameFGMade + "," + player.gameFGAttempts + "," + player.gameXPMade + "," + player.gameXPAttempts);
        }

        for (int i = 0; i < allHomePlayers.size(); ++i) {
            if (madeADefensivePlay(allHomePlayers.get(i))) {
                player = allHomePlayers.get(i);
                game.homeDefenseStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gameTackles + "," + player.gameSacks + "," + player.gameFumbles + "," + player.gameInterceptions + "," + player.gameTargets + "," + player.gameDefended);
            }

        }

        for (int i = 0; i < allAwayPlayers.size(); ++i) {
            if (madeADefensivePlay(allAwayPlayers.get(i))) {
                player = allAwayPlayers.get(i);
                game.awayDefenseStats.add(player.getInitialName() + "," + player.team.getName() + "," + player.position + "," + player.gameTackles + "," + player.gameSacks + "," + player.gameFumbles + "," + player.gameInterceptions + "," + player.gameTargets + "," + player.gameDefended);
            }
        }

        if (game.homeKickReturner != null && game.homeKickReturner.kReturns > 0)
            game.hkReturnAvg = (double) game.homeKickReturner.kYards / game.homeKickReturner.kReturns;
        if (game.awayKickReturner != null && game.awayKickReturner.kReturns > 0)
            game.akReturnAvg = (double) game.awayKickReturner.kYards / game.awayKickReturner.kReturns;

        if (game.homeKickReturner != null && game.homeKickReturner.pReturns > 0)
            game.hpReturnAvg = (double) game.homeKickReturner.pYards / game.homeKickReturner.pReturns;
        if (game.awayKickReturner != null && game.awayKickReturner.pReturns > 0)
            game.apReturnAvg = (double) game.awayKickReturner.pYards / game.awayKickReturner.pReturns;

        game.recordReturnStats();

    }

    public String getPlayByPlayLog() {
        if (game.gameEventLog.length() == 0) {
            return "No play-by-play data available for this game.";
        }
        return "GAME PLAY-BY-PLAY LOG\n" + game.gameEventLog.toString();
    }

    /**
     * Defenders with a tackle, sack, pick, recovery or breakup. Only tacklers were
     * listed, so a corner whose one play was an interception (about 1 pick in 20)
     * was missing from the box score.
     */
    private static boolean madeADefensivePlay(Player p) {
        if (!Player.defensePos.contains(p.position)) return p.gameTackles > 0;
        return p.gameTackles > 0 || p.gameSacks > 0 || p.gameInterceptions > 0
                || p.gameFumbles > 0 || p.gameDefended > 0;
    }

}
