package simulation;

import java.util.ArrayList;
import java.util.List;

import positions.Player;

/**
 * Who gets hurt, and who plays through it.
 *
 * <p>Everybody on the field can be hurt on a snap, linemen included, more often the
 * less durable he is. A player with {@value #MAX_WEEKS_TO_PLAY} games or fewer left
 * on an injury can play hurt: the ratings his injury touches drop for the game, and
 * he may make it worse. The user decides for the user's team from the injury report
 * ({@link #setPlaying}); CPU coaches decide before each game.
 *
 * <p>A player with an injury who is not {@code isInjured} is playing hurt.
 */
public final class Injuries {

    /** Most games left on an injury a player can take the field with. */
    public static final int MAX_WEEKS_TO_PLAY = 2;

    /** Chance per snap and side that somebody has to be looked at. */
    private static final double SCARE_PER_SNAP = 0.0105;
    /** Chance per snap and side that somebody needs a breather for a knock. */
    private static final double KNOCK_PER_SNAP = 0.10;
    /** Rating points a hurt player gives a CPU coach over his backup before he is worth the risk. */
    private static final int CPU_EDGE = 3;
    /** Talent gap beyond which a CPU coach rests his hurt starters. */
    private static final double CPU_SAFE_GAP = 8;

    private static final String[] OFFENSE = {"QB", "RB", "WR", "TE", "OL"};
    private static final String[] DEFENSE = {"DL", "LB", "CB", "S"};

    private Injuries() {
    }

    // ---- getting hurt ---------------------------------------------------------

    /** The player hurt badly enough on this snap to leave the game, or null. */
    static Player rollInjury(Team t, boolean offense, boolean benchStarters) {
        if (SimRandom.nextDouble() >= SCARE_PER_SNAP) return null;
        Player p = onField(t, offense, benchStarters);
        if (p == null || SimRandom.nextDouble() >= fragility(p) || !canLose(t, p)) return null;
        return p;
    }

    /** A player who needs a few snaps off, or null. */
    static Player rollKnock(Team t, boolean offense, boolean benchStarters) {
        if (SimRandom.nextDouble() >= KNOCK_PER_SNAP) return null;
        Player p = onField(t, offense, benchStarters);
        return p != null && SimRandom.nextDouble() < fragility(p) ? p : null;
    }

    /** About 0.6 for an average player, 0.3 for the toughest and 1 for the most fragile. */
    static double fragility(Player p) {
        double f = 1.5 - Math.min(100, p.ratDurability) / 100.0;
        return Math.min(1, f * f);
    }

    /** One of the starters on the field: twelve jobs a side, as the depth chart counts them. */
    private static Player onField(Team t, boolean offense, boolean benchStarters) {
        String[] positions = offense ? OFFENSE : DEFENSE;
        int roll = SimRandom.nextInt(12);
        for (String pos : positions) {
            int starters = t.startersAt(Team.recruitPositionIndex(pos));
            if (roll >= starters) {
                roll -= starters;
                continue;
            }
            List<? extends Player> on = Game.lineup(new ArrayList<Player>(t.getPositionList(pos)), starters,
                    benchStarters ? starters : 0);
            Player p = roll < on.size() ? on.get(roll) : null;
            return Game.canPlay(p) ? p : null;
        }
        return null;
    }

    /** Never hurts a player his position cannot do without. */
    private static boolean canLose(Team t, Player p) {
        int healthy = 0;
        for (Player q : t.getPositionList(p.position)) {
            if (Game.canPlay(q) && !q.isRedshirt && !q.isTransfer) healthy++;
        }
        return healthy > t.startersAt(Team.recruitPositionIndex(p.position));
    }

    // ---- playing hurt ---------------------------------------------------------

    /** Whether he is on the field with an injury. */
    public static boolean isPlayingHurt(Player p) {
        return p.injury != null && !p.isInjured;
    }

    /** Whether he could play this week if his coach asked him to. */
    public static boolean canPlayHurt(Player p) {
        return p.injury != null && !p.isMedicalRS && !p.isSuspended && !p.isTransfer
                && p.injury.getDuration() <= MAX_WEEKS_TO_PLAY && p.injury.area() != Injury.Area.HEAD;
    }

    /** Sends a hurt player out, or sits him down again; false when he cannot play. */
    public static boolean setPlaying(Player p, boolean play) {
        if (p.injury == null || play && !canPlayHurt(p)) return false;
        p.isInjured = !play;
        if (p.team != null) p.team.sortByPosition(p);
        return true;
    }

    /** Points off the four position ratings when he plays hurt. */
    static int[] penalty(Injury injury) {
        int main = 2 + 6 * Math.min(MAX_WEEKS_TO_PLAY, injury.getDuration());
        int rest = main / 3;
        if (injury.area() == Injury.Area.LEGS) return new int[]{rest, rest, main, main};
        if (injury.area() == Injury.Area.UPPER) return new int[]{main, main, rest, rest};
        int even = (main + rest) / 2;
        return new int[]{even, even, even, even};
    }

    /** His overall rating if he plays hurt. */
    public static int ratingHurt(Player p) {
        if (p.injury == null) return p.ratOvr;
        int[] off = applyPenalty(p, penalty(p.injury));
        int ovr = p.getOverall();
        restore(p, off);
        return Math.min(p.ratOvr, ovr);
    }

    /** Chance that a game makes the injury worse. */
    public static double aggravationRisk(Player p) {
        if (p.injury == null) return 0;
        double base = 0.2 * Math.min(MAX_WEEKS_TO_PLAY, Math.max(1, p.injury.getDuration()));
        return base * (1.5 - Math.min(100, p.ratDurability) / 100.0);
    }

    /** Takes the points off, never below zero, and returns what was taken. */
    private static int[] applyPenalty(Player p, int[] off) {
        int[] taken = {Math.min(off[0], p.ratAttr1), Math.min(off[1], p.ratAttr2),
                Math.min(off[2], p.ratAttr3), Math.min(off[3], p.ratAttr4)};
        p.ratAttr1 -= taken[0];
        p.ratAttr2 -= taken[1];
        p.ratAttr3 -= taken[2];
        p.ratAttr4 -= taken[3];
        return taken;
    }

    private static void restore(Player p, int[] taken) {
        p.ratAttr1 += taken[0];
        p.ratAttr2 += taken[1];
        p.ratAttr3 += taken[2];
        p.ratAttr4 += taken[3];
    }

    // ---- around a game --------------------------------------------------------

    /** The players on the field hurt in one game, and the rating points to give back after it. */
    static final class GameToll {
        private final List<Player> players = new ArrayList<>();
        private final List<int[]> taken = new ArrayList<>();
        private final List<Integer> overall = new ArrayList<>();
        private final List<Injury> injuries = new ArrayList<>();

        private void take(Player p) {
            players.add(p);
            overall.add(p.ratOvr);
            injuries.add(p.injury);
            int hurt = ratingHurt(p);
            taken.add(applyPenalty(p, penalty(p.injury)));
            p.ratOvr = hurt;
        }

        /** Gives the ratings back, then finds out who made his injury worse. */
        void settle() {
            for (int i = 0; i < players.size(); i++) {
                Player p = players.get(i);
                restore(p, taken.get(i));
                p.ratOvr = overall.get(i);
                // Hurt again during the game: already on the report.
                if (p.injury != injuries.get(i) || !isPlayingHurt(p)) continue;
                if (p.gameSnaps > 0 && SimRandom.nextDouble() < aggravationRisk(p)) {
                    makeWorse(p);
                } else if (!p.team.isUserControlled()) {
                    p.isInjured = true; // a CPU coach decides again next week
                }
            }
        }
    }

    /** CPU coaches pick who plays hurt; then everybody who does loses his rating points. */
    static GameToll beforeGame(Team home, Team away, boolean postseason) {
        GameToll toll = new GameToll();
        double gap = Math.abs(home.getTeamOffTalent() + home.getTeamDefTalent()
                - away.getTeamOffTalent() - away.getTeamDefTalent());
        for (Team t : List.of(home, away)) {
            boolean matters = postseason || gap <= CPU_SAFE_GAP;
            for (Player p : new ArrayList<>(t.getAllPlayers())) {
                if (p.injury == null) continue;
                if (!t.isUserControlled()) {
                    setPlaying(p, matters && worthPlaying(t, p));
                } else if (isPlayingHurt(p) && !canPlayHurt(p)) {
                    setPlaying(p, false);
                }
                if (isPlayingHurt(p)) toll.take(p);
            }
        }
        return toll;
    }

    /** Whether he beats the healthy player he would replace even hurt. */
    private static boolean worthPlaying(Team t, Player p) {
        if (!canPlayHurt(p)) return false;
        int starters = t.startersAt(Team.recruitPositionIndex(p.position));
        List<Integer> ovrs = new ArrayList<>();
        for (Player q : t.getPositionList(p.position)) {
            if (q != p && Game.canPlay(q) && !q.isRedshirt && !q.isTransfer) ovrs.add(q.ratOvr);
        }
        if (ovrs.size() < starters) return true;
        ovrs.sort(java.util.Collections.reverseOrder());
        return ratingHurt(p) >= ovrs.get(starters - 1) + CPU_EDGE;
    }

    /** The injury got worse: he is out again. */
    static void makeWorse(Player p) {
        p.injury.aggravate(1 + SimRandom.nextInt(3));
        if (p.team.isUserControlled()) {
            p.team.league.addNewsHeadline(p.position + " " + p.name + " aggravated his injury ("
                    + p.injury.getDescription().toLowerCase(java.util.Locale.ROOT) + ") and will miss "
                    + AwardText.count(p.injury.getDuration(), "week") + ".");
        }
        p.team.sortByPosition(p);
    }
}
