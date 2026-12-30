package simulation;

import java.util.ArrayList;
import java.util.Collections;
import comparator.CompGamePlayerPicker;
import positions.Player;
import positions.PlayerCB;
import positions.PlayerDL;
import positions.PlayerLB;
import positions.PlayerOL;
import positions.PlayerQB;
import positions.PlayerRB;
import positions.PlayerReturner;
import positions.PlayerS;
import positions.PlayerTE;
import positions.PlayerWR;

class GameStatRecorder {

    private final Game game;

    GameStatRecorder(Game game) {
        this.game = game;
    }

    /** Records a run and returns the tackler ("" on a touchdown). */
    String recordRushAttempt(Team offense, PlayerQB selQB, PlayerRB selRB, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS, int yardsGain, boolean gotTD) {
        String defender = "";
        if (selRB.gameSim >= selQB.gameSim) {
            selRB.recordRushAtt(1);
            selRB.recordRushYards(yardsGain);
            selRB.gameRushAttempts++;
            selRB.gameRushYards += yardsGain;
        } else {
            selQB.recordRushAtt(1);
            selQB.recordRushYards(yardsGain);
            selQB.gameRushAttempts++;
            selQB.gameRushYards += yardsGain;
        }

        for (int i = 0; i < Math.min(5, game.teamOLs.size()); i++) {
            game.teamOLs.get(i).recordOLRunYards(yardsGain);
            game.teamOLs.get(i).recordRunSnaps(1);
        }

        // Spread run-stop credit across the defenders on the field. Always
        // crediting the top-ranked LB for every 2-12 yard run gave one
        // linebacker ~19% of his team's tackles (200-240 a season; real
        // leaders post ~130-150).
        double who = SimRandom.nextDouble();
        if (yardsGain < 2 && !gotTD) {
            if (who < 0.60) {
                selDL.gameTackles++;
                selDL.recordTackles(1);
                defender = "DL " + selDL.name;
            } else {
                selLB.gameTackles++;
                selLB.recordTackles(1);
                defender = "LB " + selLB.name;
            }
        } else if (yardsGain >= 2 && yardsGain < 12 && !gotTD) {
            if (who < 0.55) {
                selLB.gameTackles++;
                selLB.recordTackles(1);
                defender = "LB " + selLB.name;
            } else if (who < 0.75) {
                selS.gameTackles++;
                selS.recordTackles(1);
                defender = "S " + selS.name;
            } else if (who < 0.90) {
                selDL.gameTackles++;
                selDL.recordTackles(1);
                defender = "DL " + selDL.name;
            } else {
                selCB.gameTackles++;
                selCB.recordTackles(1);
                defender = "CB " + selCB.name;
            }
        } else if (yardsGain >= 12 && !gotTD) {
            if (selCB.getRatTackle() * SimRandom.nextDouble() * 50 >= selS.getRatTackle() * SimRandom.nextDouble() * 100) {
                selCB.gameTackles++;
                selCB.recordTackles(1);
                defender = "CB " + selCB.name;
            } else {
                selS.gameTackles++;
                selS.recordTackles(1);
                defender = "S " + selS.name;
            }
        }

        offense.addTeamRushYards(yardsGain);

        if (gotTD) {
            if (selRB.gameSim >= selQB.gameSim) {
                selRB.gameRushTDs++;
                selRB.recordRushTDs(1);
                game.tdInfo = offense.getAbbr() + " RB " + selRB.name + " rushed " + Game.yards(yardsGain) + " for a TD.";
            } else {
                selQB.gameRushTDs++;
                selQB.recordRushTDs(1);
                game.tdInfo = offense.getAbbr() + " QB " + selQB.name + " rushed " + Game.yards(yardsGain) + " for a TD.";
            }

            if (game.gamePoss) {
                game.homeScore += 6;
            } else {
                game.awayScore += 6;
            }
        } else {
            if (game.keepsFullLog())
                if (selRB.gameSim >= selQB.gameSim) {
                    game.gameEventLog.append(game.getEventLog()).append(offense.getAbbr()).append(" RB ").append(selRB.name).append(" rushed ").append(Game.runYards(yardsGain)).append(" and was tackled by ").append(defender).append(".");
                } else {
                    game.gameEventLog.append(game.getEventLog()).append(offense.getAbbr()).append(" QB ").append(selQB.name).append(" scrambled ").append(Game.runYards(yardsGain)).append(" and was tackled by ").append(defender).append(".");
                }

        }
        return defender;
    }

    /** Records a lost fumble on a run and returns who recovered it. */
    String recordRushFumble(Team offense, PlayerQB selQB, PlayerRB selRB, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS) {
        String defender;
        ArrayList<Player> def = new ArrayList<>();
        def.add(selDL);
        def.add(selCB);
        def.add(selLB);
        def.add(selS);
        Collections.sort(def, new CompGamePlayerPicker());
        String pos = def.get(0).position;

        if (selRB.gameSim >= selQB.gameSim) {
            selRB.gameFumbles++;
            selRB.recordFumbles(1);
        } else {
            selQB.gameFumbles++;
            selQB.recordFumbles(1);
        }

        if (game.gamePoss) {
            game.homeTurnovers++;
        } else {
            game.awayTurnovers++;
        }

        if (pos.equals("DL")) {
            selDL.gameTackles++;
            selDL.recordTackles(1);
            selDL.gameFumbles++;
            selDL.recordFumblesRec(1);
            defender = ("DL " + selDL.name);
        } else if (pos.equals("CB")) {
            selCB.gameTackles++;
            selCB.recordTackles(1);
            selCB.gameFumbles++;
            selCB.recordFumblesRec(1);
            defender = ("CB " + selCB.name);
        } else if (pos.equals("S")) {
            selS.gameTackles++;
            selS.recordTackles(1);
            selS.gameFumbles++;
            selS.recordFumblesRec(1);
            defender = ("S " + selS.name);
        } else {
            selLB.gameTackles++;
            selLB.recordTackles(1);
            selLB.gameFumbles++;
            selLB.recordFumblesRec(1);
            defender = ("LB " + selLB.name);
        }

        if (selRB.gameSim >= selQB.gameSim) {
            game.gameEventLog.append(game.getEventLog()).append("FUMBLE!\n").append(offense.getAbbr()).append(" RB ").append(selRB.name).append(" fumbled on the run. Recovered by ").append(defender).append(".");
        } else {
            game.gameEventLog.append(game.getEventLog()).append("FUMBLE!\n").append(offense.getAbbr()).append(" QB ").append(selQB.name).append(" fumbled on the run. Recovered by ").append(defender).append(".");
        }
        return defender;
    }

    void recordPassingTD(Team offense, PlayerQB selQB, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, int yardsGain, String pos) {
        if (game.gamePoss) {
            game.homeScore += 6;
        } else {
            game.awayScore += 6;
        }

        // The completion and its yards are recorded by recordPassCompletion; they
        // used to be counted here as well, crediting every TD pass twice.
        selQB.gamePassTDs++;
        selQB.recordPassTD(1);

        if (pos.equals("WR")) {
            selWR.gameRecTDs++;
            selWR.recordRecTDs(1);
            game.tdInfo = offense.getAbbr() + " QB " + selQB.name + " threw " + AwardText.article(yardsGain) + " " + yardsGain + " yard TD to WR " + selWR.name + ".";
        } else if (pos.equals("TE")) {
            selTE.gameRecTDs++;
            selTE.recordRecTDs(1);
            game.tdInfo = offense.getAbbr() + " QB " + selQB.name + " threw " + AwardText.article(yardsGain) + " " + yardsGain + " yard TD to TE " + selTE.name + ".";
        } else {
            selRB.gameRecTDs++;
            selRB.recordRecTDs(1);
            game.tdInfo = offense.getAbbr() + " QB " + selQB.name + " threw " + AwardText.article(yardsGain) + " " + yardsGain + " yard TD to RB " + selRB.name + ".";
        }


    }

    /** Records a completion and returns the tackler ("" on a touchdown). */
    String recordPassCompletion(Team offense, PlayerQB selQB, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, PlayerLB selLB, PlayerCB selCB, PlayerS selS, int yardsGain, String pos, boolean gotTD) {
        String defender = "";
        ArrayList<Player> def = new ArrayList<>();
        def.add(selCB);
        def.add(selLB);
        def.add(selS);
        Collections.sort(def, new CompGamePlayerPicker());
        String tackler = def.get(0).position;

        selQB.recordPassComp(1);
        selQB.recordPassYards(yardsGain);
        selQB.gamePassComplete++;
        selQB.gamePassYards += yardsGain;

        for (int i = 0; i < Math.min(5, game.teamOLs.size()); i++) {
            game.teamOLs.get(i).recordOLPassYards(yardsGain);
        }

        if (pos.equals("WR")) {
            selWR.recordReceptions(1);
            selWR.recordRecYards(yardsGain);
            selWR.gameReceptions++;
            selWR.gameRecYards += yardsGain;
        }
        if (pos.equals("TE")) {
            selTE.recordReceptions(1);
            selTE.recordRecYards(yardsGain);
            selTE.gameReceptions++;
            selTE.gameRecYards += yardsGain;
        }
        if (pos.equals("RB")) {
            selRB.recordReceptions(1);
            selRB.recordRecYards(yardsGain);
            selRB.gameReceptions++;
            selRB.gameRecYards += yardsGain;
        }

        if (!gotTD) {
            if (tackler.equals("CB")) {
                selCB.gameTackles++;
                selCB.recordTackles(1);
                defender = "CB " + selCB.name;
            } else if (tackler.equals("S")) {
                selS.gameTackles++;
                selS.recordTackles(1);
                defender = "S " + selS.name;
            } else {
                selLB.gameTackles++;
                selLB.recordTackles(1);
                defender = "LB " + selLB.name;
            }
        }

        offense.addTeamPassYards(yardsGain);
        return defender;
    }

    void recordPassAttempt(PlayerQB selQB, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, PlayerLB selLB, PlayerCB selCB, String pos) {
        selQB.recordPassAtt(1);
        selQB.gamePassAtempts++;

        for (int i = 0; i < Math.min(5, game.teamOLs.size()); i++) {
            game.teamOLs.get(i).recordPassSnaps(1);
        }

        if (pos.equals("WR")) {
            selWR.recordTargets(1);
            selWR.gameTargets++;
            selCB.recordTargeted(1);
            selCB.gameTargets++;
        }
        if (pos.equals("TE")) {
            selTE.recordTargets(1);
            selTE.gameTargets++;
            selLB.recordTargeted(1);
            selLB.gameTargets++;
        }
        if (pos.equals("RB")) {
            selRB.recordTargets(1);
            selRB.gameTargets++;
        }
    }

    void recordDrop(PlayerRB selRB, PlayerTE selTE, PlayerWR selWR, PlayerCB selCB, PlayerLB selLB, String pos) {
        if (pos.equals("WR")) {
            selWR.gameDrops++;
            selWR.recordDrops(1);
            selCB.recordDefIncompleted(1);
            selCB.gameIncomplete++;
        }
        if (pos.equals("TE")) {
            selTE.gameDrops++;
            selTE.recordDrops(1);
            selLB.recordDefIncompleted(1);
            selLB.gameIncomplete++;
        }
        if (pos.equals("RB")) {
            selRB.gameDrops++;
            selRB.recordDrops(1);
        }
    }

    /** Share of breakups on throws to wideouts and tight ends made by the safety over the top. */
    static final double SAFETY_BREAKUP_SHARE = 0.3;

    void recordDefendedCB(PlayerWR selWR, PlayerCB selCB, PlayerS selS) {

        if ((selCB.getRatJump() * SimRandom.nextDouble() + selCB.getRatCoverage() * SimRandom.nextDouble()) > (selWR.getRatJump() * SimRandom.nextDouble() + selWR.getRatCatch() * SimRandom.nextDouble()) * 2) {
            creditBreakup(selCB, selS);
        }
        selCB.recordDefIncompleted(1);
        selCB.gameIncomplete++;
    }

    void recordDefendedLB(PlayerTE selTE, PlayerLB selLB, PlayerS selS) {

        if ((selLB.getRatSpeed() * SimRandom.nextDouble() + selLB.getRatCoverage() * SimRandom.nextDouble()) > (selTE.getRatSpeed() * SimRandom.nextDouble() + selTE.getRatCatch() * SimRandom.nextDouble()) * 2) {
            creditBreakup(selLB, selS);
        }
        selLB.recordDefIncompleted(1);
        selLB.gameIncomplete++;
    }

    /** The cover man or, about a third of the time, the safety helping over the top (safeties never had one). */
    private static void creditBreakup(Player coverMan, PlayerS selS) {
        Player p = selS != null && SimRandom.nextDouble() < SAFETY_BREAKUP_SHARE ? selS : coverMan;
        p.recordDefended(1);
        p.gameDefended++;
    }

    void recordDefendedLB2(PlayerRB selRB, PlayerLB selLB) {

        if ((selLB.getRatSpeed() * SimRandom.nextDouble() + selLB.getRatCoverage() * SimRandom.nextDouble()) > (selRB.getRatSpeed() * SimRandom.nextDouble() + selRB.getRatCatch() * SimRandom.nextDouble()) * 2) {
            selLB.recordDefended(1);
            selLB.gameDefended++;
        }
    }

    /** Records a pick and returns the defender who made it. */
    Player recordInterception(Team offense, PlayerQB selQB, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS, String position) {
        String defender;
        Player interceptor;
        ArrayList<Player> def = new ArrayList<>();
        def.add(selDL);
        def.add(selCB);
        def.add(selLB);
        def.add(selS);
        Collections.sort(def, new CompGamePlayerPicker());
        String pos = def.get(0).position;

        if(position.equals("RB")) {
            selLB.recordDefIncompleted(1);
            selLB.gameIncomplete++;
        } else if(position.equals("WR")) {
            selCB.recordDefIncompleted(1);
            selCB.gameIncomplete++;
        } else {
            selLB.recordDefIncompleted(1);
            selLB.gameIncomplete++;
        }

        if (pos.equals("DL")) {
            selDL.gameInterceptions++;
            selDL.recordInterceptions(1);
            defender = ("DL " + selDL.name);
            interceptor = selDL;
        } else if (pos.equals("CB")) {
            selCB.gameInterceptions++;
            selCB.recordInterceptions(1);
            defender = ("CB " + selCB.name);
            interceptor = selCB;
        } else if (pos.equals("S")) {
            selS.gameInterceptions++;
            selS.recordInterceptions(1);
            defender = ("S " + selS.name);
            interceptor = selS;
        } else {
            selLB.gameInterceptions++;
            selLB.recordInterceptions(1);
            defender = ("LB " + selLB.name);
            interceptor = selLB;
        }

        if (game.gamePoss) {
            game.homeTurnovers++;
        } else {
            game.awayTurnovers++;
        }

        selQB.recordPassInt(1);
        selQB.gamePassInts++;

        game.gameEventLog.append(game.getEventLog()).append("INTERCEPTED!\n").append(offense.getAbbr()).append(" QB ").append(selQB.name).append(" was intercepted by ").append(defender).append(".");
        return interceptor;
    }

    /** Recorded sack outcome: yards lost and the defender credited (rule engine consumes both). */
    record SackResult(int loss, String defender) {}

    SackResult recordSack(Team offense, Team defense, PlayerQB selQB, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS) {
        String defender = "";
        int sackloss = (3 + (int) (SimRandom.nextDouble() * (((int) defense.getCompositeDLPass()) - ((int) offense.getCompositeOLPass())) / 2));
        if (sackloss < 2) sackloss = 2;

        ArrayList<Player> def = new ArrayList<>();
        def.add(selDL);
        def.add(selCB);
        def.add(selLB);
        def.add(selS);
        Collections.sort(def, new CompGamePlayerPicker());
        String pos = def.get(0).position;

        // College scoring: a sack is a rush for the loss. The QB was charged the
        // yards but not the attempt, and the offense's season rushing total left
        // the loss out while its opponents' totals (from the box score) kept it.
        selQB.recordSacked(1);
        selQB.gameSacks++;
        selQB.recordRushAtt(1);
        selQB.gameRushAttempts++;
        selQB.recordRushYards(-sackloss);
        selQB.gameRushYards -= sackloss;
        offense.addTeamRushYards(-sackloss);


        if (pos.equals("DL")) {
            selDL.gameTackles++;
            selDL.gameSacks++;
            selDL.recordTackles(1);
            selDL.recordSacks(1);
            defender = ("DL " + selDL.name);
            for (int i = 0; i < Math.min(5, game.teamOLs.size()); i++) {
                game.teamOLs.get(i).recordOLSacksAllowed(1);
                game.teamOLs.get(i).recordPassSnaps(1);
            }
        } else if (pos.equals("LB")) {
            selLB.gameTackles++;
            selLB.gameSacks++;
            selLB.recordTackles(1);
            selLB.recordSacks(1);
            defender = ("LB " + selLB.name);
        } else if (pos.equals("CB")) {
            selCB.gameTackles++;
            selCB.gameSacks++;
            selCB.recordTackles(1);
            selCB.recordSacks(1);
            defender = ("CB " + selCB.name);
        } else if (pos.equals("S")) {
            selS.gameTackles++;
            selS.gameSacks++;
            selS.recordTackles(1);
            selS.recordSacks(1);
            defender = ("S " + selS.name);
        }

        if (game.keepsFullLog())
            game.gameEventLog.append(game.getEventLog()).append("SACK!\n").append(offense.getAbbr()).append(" QB ").append(selQB.name).append(
                    " was sacked for a loss of ").append(sackloss).append(" by ").append(defender).append(".");

        return new SackResult(sackloss, defender);
    }

    /** The ball a sacked quarterback lost to the man who hit him. */
    void recordStripSack(Team offense, PlayerQB qb, Player by) {
        qb.gameFumbles++;
        qb.recordFumbles(1);
        if (game.gamePoss) game.homeTurnovers++;
        else game.awayTurnovers++;
        if (by != null) {
            by.gameFumbles++;
            by.recordFumblesRec(1);
        }
        game.gameEventLog.append(game.keepsFullLog() ? " " : game.getEventLog()).append("FUMBLE! ").append(offense.getAbbr()).append(" QB ")
                .append(qb.name).append(" lost the ball. Recovered by ").append(by == null ? "the defense" : by.position + " " + by.name).append(".");
    }

    /** Records a fumble lost after a catch and returns who recovered it. */
    String recordRecFumble(Team offense, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS, String pos) {
        String defender;
        String fumblerName;
        ArrayList<Player> def = new ArrayList<>();
        def.add(selDL);
        def.add(selCB);
        def.add(selLB);
        def.add(selS);
        Collections.sort(def, new CompGamePlayerPicker());
        String player = def.get(0).position;


        if (pos.equals("WR")) {
            selWR.gameFumbles++;
            selWR.recordFumbles(1);
            fumblerName = selWR.name;
        } else if (pos.equals("TE")) {
            selTE.gameFumbles++;
            selTE.recordFumbles(1);
            fumblerName = selTE.name;
        } else if (pos.equals("RB")) {
            selRB.gameFumbles++;
            selRB.recordFumbles(1);
            fumblerName = selRB.name;
        } else {
            offense.getQB(0).gameFumbles++;
            offense.getQB(0).recordFumbles(1);
            fumblerName = offense.getQB(0).name;
        }

        if (player.equals("DL")) {
            selDL.gameTackles++;
            selDL.recordTackles(1);
            selDL.gameFumbles++;
            selDL.recordFumblesRec(1);
            defender = ("DL " + selDL.name);
        } else if (player.equals("CB")) {
            selCB.gameTackles++;
            selCB.recordTackles(1);
            selCB.gameFumbles++;
            selCB.recordFumblesRec(1);
            defender = ("CB " + selCB.name);
        } else if (player.equals("S")) {
            selS.gameTackles++;
            selS.recordTackles(1);
            selS.gameFumbles++;
            selS.recordFumblesRec(1);
            defender = ("S " + selS.name);
        } else {
            selLB.gameTackles++;
            selLB.recordTackles(1);
            selLB.gameFumbles++;
            selLB.recordFumblesRec(1);
            defender = ("LB " + selLB.name);
        }

        game.gameEventLog.append(game.getEventLog()).append("FUMBLE!\n").append(offense.getAbbr()).append(" receiver ").append(fumblerName).append(" fumbled the ball after a catch. It was recovered by ").append(defender).append(".");
        return defender;
    }

    void recordReturnStats() {
        if (game.homeKickReturner != null) {
            recordSideReturnStats(game.homeTeam, game.homeKickReturner);
        }
        if (game.awayKickReturner != null) {
            recordSideReturnStats(game.awayTeam, game.awayKickReturner);
        }
    }

    private void recordSideReturnStats(Team team, PlayerReturner ret) {
        if (team == null || ret == null || ret.position == null) {
            return;
        }
        if ("RB".equals(ret.position)) {
            int limit = Math.min(team.startersRB + team.subRB, team.getTeamRBs().size());
            for (int i = 0; i < limit; i++) {
                if (team.getRB(i).name.equals(ret.name)) {
                    team.getRB(i).recordKORets(ret.kReturns);
                    team.getRB(i).recordKOYards(ret.kYards);
                    team.getRB(i).recordKOTDs(ret.kTD);
                    team.getRB(i).recordPuntRets(ret.pReturns);
                    team.getRB(i).recordPuntYards(ret.pYards);
                    team.getRB(i).recordPuntTDs(ret.pTD);
                }
            }
        } else if ("WR".equals(ret.position)) {
            int limit = Math.min(team.startersWR + team.subWR, team.getTeamWRs().size());
            for (int i = 0; i < limit; i++) {
                if (team.getWR(i).name.equals(ret.name)) {
                    team.getWR(i).recordKORets(ret.kReturns);
                    team.getWR(i).recordKOYards(ret.kYards);
                    team.getWR(i).recordKOTDs(ret.kTD);
                    team.getWR(i).recordPuntRets(ret.pReturns);
                    team.getWR(i).recordPuntYards(ret.pYards);
                    team.getWR(i).recordPuntTDs(ret.pTD);
                }
            }
        } else {
            int limit = Math.min(team.startersCB + team.subCB, team.getTeamCBs().size());
            for (int i = 0; i < limit; i++) {
                if (team.getCB(i).name.equals(ret.name)) {
                    team.getCB(i).recordKORets(ret.kReturns);
                    team.getCB(i).recordKOYards(ret.kYards);
                    team.getCB(i).recordKOTDs(ret.kTD);
                    team.getCB(i).recordPuntRets(ret.pReturns);
                    team.getCB(i).recordPuntYards(ret.pYards);
                    team.getCB(i).recordPuntTDs(ret.pTD);
                }
            }
        }
    }
}
