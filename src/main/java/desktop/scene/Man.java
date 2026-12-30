package desktop.scene;

import positions.Player;

/** A player being moved: along a {@link Path} while he has one, by his job otherwise. */
final class Man {

    /** Decides where a man wants to be. */
    interface Job {
        /** Sets {@link Man#toX}, {@link Man#toY} and {@link Man#pace}. */
        void think(Man me, double t);
    }

    final Player player;
    final String position;
    final boolean offense;
    double x;
    double y;
    double vx;
    double vy;
    double wasX;
    double wasY;

    Path path;
    /** Goes back to his job when the path ends, instead of staying there. */
    boolean freeAfter;
    /** A second path, for a man who picks up a fumble, and how far he was from its start when he set off. */
    Path next;
    double offX;
    double offY;
    double offFrom;
    Job job;
    /** A place to be at an exact time, whatever his job is: the tackle, the loose ball. */
    double[] meet; // t, x, y
    /** The next one, once he has made the first. */
    double[] then;

    double toX;
    double toY;
    /** Share of his top speed. */
    double pace;

    float[] xs = new float[0];
    float[] ys = new float[0];

    Man(Player player, String position, boolean offense) {
        this.player = player;
        this.position = position;
        this.offense = offense;
    }

    Man lineUp(double atX, double atY) {
        x = atX;
        y = atY;
        return this;
    }

    double top() {
        return switch (position) {
            case "OL" -> 5.6;
            case "DL" -> 6.4;
            case "K" -> 6.5;
            case "QB" -> 7.4;
            case "TE", "LB" -> 7.9;
            case "RB" -> 8.6;
            default -> 9;
        };
    }

    double distance(double px, double py) {
        return Math.hypot(px - x, py - y);
    }

    void go(double px, double py, double share) {
        toX = px;
        toY = py;
        pace = share;
    }
}
