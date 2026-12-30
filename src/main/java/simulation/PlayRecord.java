package simulation;

import java.util.List;

import positions.Player;

/**
 * What happened on one play, for a screen that draws it. The engine has already decided
 * everything here; nothing reads a record back into the game.
 *
 * <p>Spots are yards from the goal line of the team that snapped or kicked the ball (the
 * {@code homeBall} side), going towards the other: 0 is its own goal line, 100 the opponent's,
 * and more than 100 the opponent's end zone. That holds for returns too: a kickoff from the 35
 * caught at the opponent's 5 and brought back to its 30 has ballSpot 35, airSpot 95, endSpot 70.
 *
 * @param quarter   1 to 4, or 5 for the first overtime, 6 for the second...
 * @param clock     "12:41 Q2", as the play-by-play has it before the play
 * @param homeBall  whether the home team snapped or kicked
 * @param down      0 when there is no down (kickoffs and tries after a touchdown)
 * @param ballSpot  where the play starts
 * @param airSpot   where a throw or kick came down, or {@link #UNKNOWN} when the engine does not say
 * @param lostSpot  where a lost fumble came loose, or {@link #UNKNOWN}
 * @param endSpot   where the play ended, after any return
 * @param offense   the eleven on the side with the ball; empty except on runs and throws, where the engine picks a side
 * @param defense   who lined up against them
 * @param passer    who threw it, or was sacked
 * @param carrier   who ran with it, was thrown to, kicked or punted it
 * @param returner  who ran back a kick; null when nobody did
 * @param defender  who made the tackle, sack, interception or recovery, or covered the man an incomplete pass was meant for
 * @param touchdown whether the play itself scored a touchdown, for either side
 * @param homeScore the score after the play
 * @param text      its lines in the play-by-play
 * @param offenseCall what each side called, in a game the user calls; null when the staff ran its usual offense
 * @param edge      how well the offense's call matched up, in points; below zero the defense had the better call
 */
public record PlayRecord(Kind kind, Result result, int quarter, String clock, boolean homeBall, int down, int toGo,
                         int ballSpot, int airSpot, int lostSpot, int endSpot, List<Player> offense, List<Player> defense,
                         Player passer, Player carrier, Player returner, Player defender,
                         boolean touchdown, int homeScore, int awayScore, String text,
                         OffenseCall offenseCall, DefenseCall defenseCall, double edge) {

    /** A spot the engine never works out, such as how far downfield an incomplete pass went. */
    public static final int UNKNOWN = Integer.MIN_VALUE;

    public enum Kind {
        KICKOFF, ONSIDE_KICK, FREE_KICK, RUN, SCRAMBLE, PASS, PUNT, FAKE_PUNT, FIELD_GOAL, EXTRA_POINT,
        TWO_POINT_RUN, TWO_POINT_PASS, KNEEL, PENALTY
    }

    public enum Result {
        /** The ball carrier or receiver was brought down, or scored. */
        ADVANCED,
        INCOMPLETE, DROPPED, SACKED, INTERCEPTED,
        /** Lost to the defense at lostSpot and maybe run back; the carrier is the quarterback when a sack did it. */
        FUMBLED,
        SAFETY,
        /** A kick or a try that counted, or did not. */
        GOOD, NO_GOOD, BLOCKED,
        RETURNED,
        /** Fair catch, downed or out of bounds. */
        NOT_RETURNED,
        TOUCHBACK,
        /** An onside kick: the kicking team got it, or the other side did. */
        RECOVERED, LOST,
        /** A flag before the snap: the ball only moves. */
        FLAG
    }

    /** Yards from where the play started to where it ended, or to where the ball was fumbled away. */
    public int yards() {
        return (lostSpot != UNKNOWN ? lostSpot : endSpot) - ballSpot;
    }
}
