package simulation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import positions.Player;
import simulation.PlayRecord.Kind;
import simulation.PlayRecord.Result;

/**
 * Collects a game's {@link PlayRecord}s while {@link Game} plays it: {@link #snap} before anything
 * moves, {@link #end} once the play is decided. A tape that is off ignores every call. It must
 * never draw a random number or change the game, so a recorded game plays out like any other.
 */
final class PlayTape {

    private final Game game;
    private boolean on;
    private final List<PlayRecord> plays = new ArrayList<>();

    // The play being recorded.
    private Kind kind;
    private int quarter;
    private String clock;
    private boolean homeBall;
    private int down;
    private int toGo;
    private int ballSpot;
    private int airSpot;
    private int lostSpot;
    private int logStart;
    private List<Player> offense;
    private List<Player> defense;
    private Player passer;
    private Player carrier;
    private Player returner;
    private Player defender;
    private CallMatchup calls = CallMatchup.NONE;

    PlayTape(Game game) {
        this.game = game;
    }

    boolean isOn() {
        return on;
    }

    void turnOn() {
        on = true;
    }

    /** The plays recorded since the last call. */
    List<PlayRecord> take() {
        List<PlayRecord> out = new ArrayList<>(plays);
        plays.clear();
        return out;
    }

    /** A play from scrimmage, at the current down and spot. */
    void snap(Kind what) {
        snap(what, game.gameYardLine);
        if (!on) return;
        down = game.gameDown;
        toGo = game.gameYardsNeed;
    }

    /** A kickoff or a try, which has no down. */
    void snap(Kind what, int spot) {
        if (!on) return;
        kind = what;
        quarter = game.playPeriod();
        clock = game.peekClock();
        homeBall = game.gamePoss;
        down = 0;
        toGo = 0;
        ballSpot = spot;
        airSpot = PlayRecord.UNKNOWN;
        lostSpot = PlayRecord.UNKNOWN;
        logStart = game.gameEventLog.length();
        offense = List.of();
        defense = List.of();
        passer = null;
        carrier = null;
        returner = null;
        defender = null;
        calls = CallMatchup.NONE;
    }

    void calls(CallMatchup matchup) {
        calls = matchup;
    }

    @SafeVarargs
    final void offense(List<? extends Player>... groups) {
        if (on) offense = side(groups);
    }

    @SafeVarargs
    final void defense(List<? extends Player>... groups) {
        if (on) defense = side(groups);
    }

    /** One side's players, each once: a depleted depth chart repeats them. */
    private static List<Player> side(List<? extends Player>[] groups) {
        List<Player> out = new ArrayList<>();
        for (List<? extends Player> group : groups) {
            for (Player p : group) {
                if (p != null && !out.contains(p)) out.add(p);
            }
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * The sim rates each side by its twelve regulars (two backs with three receivers, three corners
     * with three linebackers). A real side is eleven: the last one of these positions with no part
     * in the play sits out.
     */
    private List<Player> eleven(List<Player> side, String first, String second) {
        List<Player> out = new ArrayList<>(side);
        for (String position : new String[]{first, second}) {
            for (int i = out.size() - 1; i >= 0 && out.size() > 11; i--) {
                Player p = out.get(i);
                if (p.position.equals(position) && p != carrier && p != defender) out.remove(i);
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** What started as a throw turned into something else. */
    void becomes(Kind what) {
        kind = what;
    }

    void passer(Player p) {
        passer = p;
    }

    void carrier(Player p) {
        carrier = p;
    }

    void returner(Player p) {
        returner = p;
    }

    void defender(Player p) {
        defender = p;
    }

    /** The one among {@code players} the stat book credited, as "LB Name"; nobody when it is empty. */
    void defender(String credited, Player... players) {
        defender = null;
        for (Player p : players) {
            if (p != null && credited.equals(p.position + " " + p.name)) defender = p;
        }
    }

    void airSpot(int spot) {
        airSpot = spot;
    }

    /** Where the ball came loose. */
    void lostSpot(int spot) {
        lostSpot = spot;
    }

    void end(Result result, int endSpot) {
        end(result, endSpot, false);
    }

    void touchdown(Result result, int endSpot) {
        end(result, endSpot, true);
    }

    private void end(Result result, int endSpot, boolean touchdown) {
        if (!on || kind == null) return;
        // A touchdown's line is only logged with the try after it.
        String text = touchdown ? game.tdInfo : game.gameEventLog.substring(logStart).trim();
        plays.add(new PlayRecord(kind, result, quarter, clock, homeBall, down, toGo, ballSpot, airSpot, lostSpot, endSpot,
                eleven(offense, "RB", "WR"), eleven(defense, "CB", "LB"), passer, carrier, returner, defender, touchdown, game.homeScore, game.awayScore, text,
                calls.offense, calls.defense, calls.edge));
        kind = null;
    }
}
