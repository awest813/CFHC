package desktop.scene;

import java.util.List;

import positions.Player;
import simulation.PlayRecord;

/**
 * One play acted out: where 22 players and the ball are at every moment. Made by
 * {@link Choreographer}, drawn by a view that decides nothing.
 *
 * <p>Positions are yards on the real field: x from the away team's goal line (the left end; end zones
 * are below 0 and above 100) and y from the top sideline. Heights are yards above the grass.
 */
public final class PlayScene {

    /** Seconds between two frames. */
    public static final double STEP = 0.05;
    /** Yards from sideline to sideline. */
    public static final double WIDTH = 160 / 3.0;

    /** One player: {@code player} is null for a man the engine does not name, such as a blocker on a punt. */
    public record Actor(Player player, String position, boolean home, float[] x, float[] y) {
    }

    /** What happens when, for sounds and animations. */
    public enum Cue { SNAP, HANDOFF, THROW, CATCH, DROP, KICK, HIT, LOOSE, WHISTLE }

    public record Moment(double time, Cue cue) {
    }

    private final PlayRecord play;
    private final List<Actor> actors;
    private final float[] ballX;
    private final float[] ballY;
    private final float[] ballZ;
    /** Index of the actor with the ball, or -1. */
    private final int[] holder;
    private final List<Moment> moments;
    private final double nextY;

    PlayScene(PlayRecord play, List<Actor> actors, float[] ballX, float[] ballY, float[] ballZ, int[] holder,
              List<Moment> moments, double nextY) {
        this.play = play;
        this.actors = List.copyOf(actors);
        this.ballX = ballX;
        this.ballY = ballY;
        this.ballZ = ballZ;
        this.holder = holder;
        this.moments = List.copyOf(moments);
        this.nextY = nextY;
    }

    public PlayRecord play() {
        return play;
    }

    public List<Actor> actors() {
        return actors;
    }

    public List<Moment> moments() {
        return moments;
    }

    /** When the play is dead; the scene runs on for a moment. */
    public double whistle() {
        for (Moment m : moments) if (m.cue() == Cue.WHISTLE) return m.time();
        return seconds();
    }

    public int frames() {
        return ballX.length;
    }

    public double seconds() {
        return (frames() - 1) * STEP;
    }

    public double x(Actor a, double time) {
        return at(a.x(), time);
    }

    public double y(Actor a, double time) {
        return at(a.y(), time);
    }

    public double ballX(double time) {
        return at(ballX, time);
    }

    public double ballY(double time) {
        return at(ballY, time);
    }

    public double ballZ(double time) {
        return at(ballZ, time);
    }

    /** Who has the ball, or null while it is on the ground or in the air. */
    public Actor holder(double time) {
        int i = holder[frame(time)];
        return i < 0 ? null : actors.get(i);
    }

    /** Where the ball is spotted across the field for the next play: between the hash marks. */
    public double nextY() {
        return nextY;
    }

    /** A record's spot (from the goal line of the team that snapped or kicked it) on this field. */
    public static double fieldX(PlayRecord play, double spot) {
        return play.homeBall() ? 100 - spot : spot;
    }

    private int frame(double time) {
        return Math.max(0, Math.min(frames() - 1, (int) (time / STEP)));
    }

    private double at(float[] track, double time) {
        int i = frame(time);
        if (i == track.length - 1) return track[i];
        double part = Math.max(0, Math.min(1, time / STEP - i));
        return track[i] + (track[i + 1] - track[i]) * part;
    }
}
