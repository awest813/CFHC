package desktop.scene;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import desktop.scene.PlayScene.Actor;
import desktop.scene.PlayScene.Cue;
import desktop.scene.PlayScene.Moment;
import positions.Player;
import simulation.DefenseCall;
import simulation.OffenseCall;
import simulation.PlayRecord;

/**
 * Turns a {@link PlayRecord} into a {@link PlayScene}. The record says how the play ends; this makes up
 * the way there. Whoever has the ball follows a path that ends at the engine's spot, the tackler gets
 * there at the same moment, and everybody else reacts to what he sees.
 *
 * <p>What the engine never decides (how far an incomplete pass went, which side a run went to) is drawn
 * from this class's own random numbers, seeded by the play, so a replay looks the same. It must never
 * touch {@code SimRandom}.
 *
 * <p>Here x is yards from the goal line of the team that snaps or kicks, as in the record.
 */
public final class Choreographer {

    private static final double MIDDLE = PlayScene.WIDTH / 2;
    private static final double LEFT_HASH = 20;
    private static final double RIGHT_HASH = PlayScene.WIDTH - 20;
    /** Everybody stands still this long before the snap. */
    private static final double SET = 0.8;
    /** The scene runs on after the whistle. */
    private static final double AFTER = 1.2;
    private static final double GOAL_POST = 110;

    private static final String[] OFFENSE = {"QB", "RB", "WR", "WR", "WR", "TE", "OL", "OL", "OL", "OL", "OL"};
    private static final String[] DEFENSE = {"DL", "DL", "DL", "DL", "LB", "LB", "LB", "CB", "CB", "S", "S"};
    private static final String[] KICKING = {"K", "WR", "WR", "CB", "S", "LB", "LB", "LB", "TE", "TE", "RB"};
    private static final String[] RECEIVING = {"WR", "RB", "CB", "CB", "S", "LB", "LB", "LB", "TE", "TE", "DL"};

    /** From {@code time} on: in a man's hands, on its way somewhere, or lying still. */
    private record Leg(double time, Man holder, double until, Man to, double x, double y, double z, double height) {
        boolean flies() {
            return until > time;
        }
    }

    private final PlayRecord p;
    private final Random random;
    private final double los;
    private final double spotY;
    private final List<Man> men = new ArrayList<>();
    private final List<Leg> ball = new ArrayList<>();
    private final List<Moment> moments = new ArrayList<>();
    private double dead;
    private double endY;
    /** Whom the defense is after, once it knows. */
    private Man carrier;
    private double known = Double.MAX_VALUE;
    /** Who picks up a fumble and runs, and when. */
    private Man next;
    private double nextFrom;
    /** From when the other side has the ball to run back; kicks are blocked for that from the start. */
    private double returned = Double.MAX_VALUE;

    private Choreographer(PlayRecord p, double spotY) {
        this.p = p;
        this.los = p.ballSpot();
        this.spotY = spotY;
        this.endY = spotY;
        this.random = new Random(p.text().hashCode() * 31L + p.ballSpot() * 7L + p.endSpot() + p.clock().hashCode());
    }

    /**
     * @param fieldY where the ball is spotted across the field: {@link PlayScene#nextY} of the play before
     */
    public static PlayScene stage(PlayRecord p, double fieldY) {
        double y = Math.max(LEFT_HASH, Math.min(RIGHT_HASH, p.homeBall() ? PlayScene.WIDTH - fieldY : fieldY));
        boolean middle = p.down() == 0;
        Choreographer c = new Choreographer(p, middle ? MIDDLE : y);
        c.direct();
        return c.film();
    }

    private void direct() {
        switch (p.kind()) {
            case RUN, SCRAMBLE, TWO_POINT_RUN -> run();
            case PASS, TWO_POINT_PASS -> {
                boolean sacked = p.result() == PlayRecord.Result.SACKED || p.result() == PlayRecord.Result.SAFETY && p.carrier() == null
                        || p.result() == PlayRecord.Result.FUMBLED && p.carrier() == p.passer();
                if (sacked) sack();
                else pass();
            }
            case KNEEL -> kneel();
            case PENALTY -> flag();
            case PUNT, FAKE_PUNT -> punt();
            case KICKOFF, FREE_KICK, ONSIDE_KICK -> kickoff();
            case FIELD_GOAL, EXTRA_POINT -> placeKick();
        }
    }

    // Helpers -------------------------------------------------------------------------------------

    private double rnd(double from, double to) {
        return from + (to - from) * random.nextDouble();
    }

    private double side() {
        return random.nextBoolean() ? 1 : -1;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double inBounds(double y) {
        return clamp(y, 2.5, PlayScene.WIDTH - 2.5);
    }

    private void cue(double t, Cue cue) {
        moments.add(new Moment(t, cue));
    }

    private void hold(double t, Man m) {
        ball.add(new Leg(t, m, t, null, 0, 0, 0, 0));
    }

    private void fly(double t, double until, Man to, double x, double y, double z, double height) {
        ball.add(new Leg(t, null, until, to, x, y, z, height));
    }

    private void lie(double t, double x, double y) {
        ball.add(new Leg(t, null, t, null, x, y, 0, 0));
    }

    /** One side: the men named first, then unnamed ones until every place in {@code places} is taken. */
    private List<Man> side(List<Player> named, String[] places, boolean offense, Player... involved) {
        List<Man> out = new ArrayList<>();
        List<String> open = new ArrayList<>(List.of(places));
        List<Player> all = new ArrayList<>(named);
        for (Player q : involved) if (q != null && !all.contains(q)) all.add(q);
        for (Player q : all) {
            if (out.size() == places.length) break;
            out.add(new Man(q, q.position, offense));
            if (!open.remove(q.position) && !open.isEmpty()) open.remove(open.size() - 1);
        }
        for (String place : open) if (out.size() < places.length) out.add(new Man(null, place, offense));
        men.addAll(out);
        return out;
    }

    private static List<Man> at(List<Man> side, String position) {
        List<Man> out = new ArrayList<>();
        for (Man m : side) if (m.position.equals(position)) out.add(m);
        return out;
    }

    private static Man who(List<Man> side, Player player, String otherwise) {
        for (Man m : side) if (player != null && m.player == player) return m;
        List<Man> any = at(side, otherwise);
        return any.isEmpty() ? side.get(0) : any.get(0);
    }

    private static Man nearest(List<Man> from, double x, double y, List<Man> not) {
        Man best = null;
        for (Man m : from) {
            if (not.contains(m)) continue;
            if (best == null || m.distance(x, y) < best.distance(x, y)) best = m;
        }
        return best;
    }

    // Lining up -----------------------------------------------------------------------------------

    private List<Man> lineUpOffense(double qbDepth) {
        List<Man> off = side(p.offense(), OFFENSE, true, p.passer(), p.carrier());
        double strong = side();
        List<Man> line = at(off, "OL");
        for (int i = 0; i < line.size(); i++) line.get(i).lineUp(los - 1, spotY + (i - (line.size() - 1) / 2.0) * 1.7);
        List<Man> ends = at(off, "TE");
        for (int i = 0; i < ends.size(); i++) ends.get(i).lineUp(los - 1, spotY + strong * (5.4 + 1.8 * i));
        List<Man> wide = at(off, "WR");
        double[] spots = {strong > 0 ? PlayScene.WIDTH - 6 : 6, strong > 0 ? 6 : PlayScene.WIDTH - 6,
                spotY - strong * 9.5, spotY + strong * 11, spotY - strong * 6.5};
        for (int i = 0; i < wide.size(); i++) wide.get(i).lineUp(los - (i < 2 ? 0.8 : 1.6), spots[Math.min(i, 4)]);
        List<Man> qbs = at(off, "QB");
        for (int i = 0; i < qbs.size(); i++) qbs.get(i).lineUp(los - qbDepth - 2 * i, spotY);
        List<Man> backs = at(off, "RB");
        for (int i = 0; i < backs.size(); i++) {
            double depth = qbDepth < 3 ? 7 : qbDepth + 0.3;
            backs.get(i).lineUp(los - depth, spotY + (qbDepth < 3 ? i * 2 : (i % 2 == 0 ? 1 : -1) * strong * 2.2));
        }
        return off;
    }

    private List<Man> lineUpDefense(List<Man> off) {
        List<Man> def = side(p.defense(), DEFENSE, false, p.defender());
        DefenseCall call = p.defenseCall() == null ? DefenseCall.BASE : p.defenseCall();
        coverOwnMan(off, def);
        List<Man> line = at(def, "DL");
        for (int i = 0; i < line.size(); i++) line.get(i).lineUp(los + 1, spotY + (i - (line.size() - 1) / 2.0) * 2.7);
        boolean blitz = call == DefenseCall.PASS_BLITZ || call == DefenseCall.RUN_BLITZ;
        List<Man> backers = at(def, "LB");
        for (int i = 0; i < backers.size(); i++) {
            double spread = (i - (backers.size() - 1) / 2.0) * (blitz ? 4 : 5);
            backers.get(i).lineUp(los + (blitz ? 2.6 : call == DefenseCall.PREVENT ? 8 : 4.6), spotY + spread);
        }
        double cushion = switch (call) {
            case PRESS_MAN, PASS_BLITZ -> 1.6;
            case COVER_2 -> 4.5;
            case QUARTERS -> 8;
            case PREVENT -> 14;
            default -> 6;
        };
        List<Man> wide = at(off, "WR");
        List<Man> corners = at(def, "CB");
        for (int i = 0; i < corners.size(); i++) {
            double y = i < wide.size() ? wide.get(i).y : spotY + (i % 2 == 0 ? 8 : -8);
            corners.get(i).lineUp(los + cushion, y + (y < MIDDLE ? 0.8 : -0.8));
        }
        double depth = switch (call) {
            case COVER_2 -> 14;
            case PREVENT -> 24;
            case QUARTERS -> 12;
            default -> 11;
        };
        List<Man> safeties = at(def, "S");
        for (int i = 0; i < safeties.size(); i++) {
            boolean down = i == 1 && (call == DefenseCall.STACK_BOX || call == DefenseCall.RUN_BLITZ);
            double y = i > 1 ? MIDDLE : MIDDLE + (i == 0 ? -1 : 1) * (call == DefenseCall.COVER_2 ? 12 : 8);
            safeties.get(i).lineUp(los + (down ? 5.5 : depth + i % 2), down ? spotY + side() * 7 : y);
        }
        // Near the goal line there is no depth to be had.
        for (Man m : def) if (m.x > 106) m.x = 106 + (m.x - 106) * 0.1;
        return def;
    }

    /** The cornerback in the play is the one across from the receiver in it. */
    private void coverOwnMan(List<Man> off, List<Man> def) {
        List<Man> corners = at(def, "CB");
        int target = -1;
        int own = -1;
        List<Man> wide = at(off, "WR");
        for (int i = 0; i < wide.size(); i++) if (p.carrier() != null && wide.get(i).player == p.carrier()) target = i;
        for (int i = 0; i < corners.size(); i++) if (p.defender() != null && corners.get(i).player == p.defender()) own = i;
        if (target < 0 || own < 0 || target >= corners.size() || target == own) return;
        Collections.swap(def, def.indexOf(corners.get(own)), def.indexOf(corners.get(target)));
    }

    // Jobs ----------------------------------------------------------------------------------------

    /** The line and whoever stays in: each takes the nearest rusher and keeps between him and the ball. */
    private void blockFor(List<Man> blockers, List<Man> rushers, Man guarded) {
        List<Man> taken = new ArrayList<>();
        for (Man b : blockers) {
            Man r = nearest(rushers, b.x, b.y, taken);
            if (r == null) r = nearest(rushers, b.x, b.y, List.of());
            else taken.add(r);
            Man rusher = r;
            b.job = (me, t) -> {
                double dx = guarded.x - rusher.x;
                double dy = guarded.y - rusher.y;
                double d = Math.max(0.5, Math.hypot(dx, dy));
                me.go(rusher.x + dx / d * 0.95, rusher.y + dy / d * 0.95, 0.95);
            };
        }
    }

    private Man.Job rush() {
        return (me, t) -> {
            Man c = carrier;
            if (t < known || c == null) me.go(me.x - 3, me.y, 0.8);
            else me.go(c.x + c.vx * 0.3, c.y + c.vy * 0.3, 1);
        };
    }

    /** Reads the play for a moment, then goes where the ball is going. */
    private Man.Job pursue(double read) {
        double x = rnd(-0.6, 0.6);
        double y = rnd(-1, 1);
        return (me, t) -> {
            Man c = carrier;
            if (c == null || t < known + read) {
                me.go(me.x + x, me.y + y, 0.25);
                return;
            }
            double lead = Math.min(1.4, me.distance(c.x, c.y) / 12);
            me.go(c.x + c.vx * lead, inBounds(c.y + c.vy * lead), 0.95);
        };
    }

    /** With a receiver, a step behind, until the ball is caught. */
    private Man.Job cover(Man receiver, double cushion) {
        Man.Job after = pursue(0.15);
        return (me, t) -> {
            if (t > known) after.think(me, t);
            else me.go(receiver.x + receiver.vx * 0.15 + cushion, receiver.y + (receiver.y < MIDDLE ? 0.7 : -0.7), 1);
        };
    }

    private Man.Job zone(double x, double y) {
        Man.Job after = pursue(0.2);
        return (me, t) -> {
            if (t > known) after.think(me, t);
            else me.go(x, y, 0.7);
        };
    }

    /** Stays behind the deepest receiver on his half. */
    private Man.Job deep(List<Man> receivers, double y) {
        Man.Job after = pursue(0.25);
        return (me, t) -> {
            if (t > known) {
                after.think(me, t);
                return;
            }
            double x = me.x;
            for (Man r : receivers) if (Math.abs(r.y - me.y) < 18) x = Math.max(x, r.x + 4);
            me.go(Math.min(107, x), y, 0.9);
        };
    }

    private Man.Job route(double[]... points) {
        int[] next = {0};
        return (me, t) -> {
            if (next[0] < points.length - 1 && me.distance(points[next[0]][0], points[next[0]][1]) < 1.2) next[0]++;
            double[] to = points[next[0]];
            me.go(to[0], to[1], 0.9);
        };
    }

    private void routes(List<Man> off, Man target, double depth) {
        for (Man m : off) {
            if (m == target || m.job != null || m.position.equals("QB")) continue;
            double in = m.y < MIDDLE ? 1 : -1;
            double d = clamp(depth * rnd(0.6, 1.3), 4, 28);
            double end = Math.min(107.5, los + d);
            double stem = Math.min(107, los + d * 0.55);
            m.job = switch (random.nextInt(4)) {
                case 0 -> route(new double[]{Math.min(107.5, los + d + 14), m.y});
                case 1 -> route(new double[]{stem, m.y}, new double[]{end, inBounds(m.y + in * 14)});
                case 2 -> route(new double[]{end, m.y}, new double[]{end - 1.5, inBounds(m.y - in * 6)});
                default -> route(new double[]{end, m.y}, new double[]{Math.min(107.5, end + 10), inBounds(m.y + in * 9)});
            };
        }
    }

    /** How long a tackler needs from the snap to somewhere. */
    private static double needs(Man tackler, double x, double y) {
        return 0.35 + tackler.distance(x, y) / 7.6;
    }

    /** The same for a man who has been running flat out since the kick. */
    private static double needsAfterKick(Man tackler, double x, double y) {
        return 0.35 + tackler.distance(x, y) / Math.max(7.6, tackler.top() * 0.99);
    }

    /**
     * Be there when the ball carrier goes down. A man too far off to make it lines up nearer, and if
     * that is not enough the play after {@code keep} takes longer.
     */
    private void tackle(Man tackler, Path run, double from, double keep, boolean mayCheat) {
        double late = from + needs(tackler, run.endX(), run.endY()) - run.endTime();
        if (mayCheat && late > 0) {
            double far = tackler.distance(run.endX(), run.endY());
            double part = Math.min(Math.min(7, late * 7.6), far * 0.45) / Math.max(1, far);
            tackler.x = Math.max(Math.min(tackler.x, los + 1.8), tackler.x + (run.endX() - tackler.x) * part);
            tackler.y += (run.endY() - tackler.y) * part;
        }
        boolean kick = p.kind() != PlayRecord.Kind.PASS && !mayCheat;
        run.stretchTo(from + (kick ? needsAfterKick(tackler, run.endX(), run.endY()) : needs(tackler, run.endX(), run.endY())), keep);
        double dx = tackler.x - run.endX();
        double dy = tackler.y - run.endY();
        double d = Math.max(0.5, Math.hypot(dx, dy));
        tackler.meet = new double[]{run.endTime(), run.endX() + dx / d * 0.7, run.endY() + dy / d * 0.7};
    }

    /** Upfield with the ball, weaving a little on the way. */
    private void carry(Path path, double toX, double toY, double speed) {
        double fromX = path.endX();
        double fromY = path.endY();
        double far = Math.abs(toX - fromX);
        int cuts = (int) Math.min(4, far / 12);
        for (int i = 1; i <= cuts; i++) {
            double u = i / (cuts + 1.0);
            path.run(fromX + (toX - fromX) * u, inBounds(fromY + (toY - fromY) * u + rnd(-3, 3)), speed);
        }
        path.run(toX, toY, speed);
    }

    /** The side with the ball scored with it. */
    private boolean scored() {
        return p.touchdown() && p.result() != PlayRecord.Result.FUMBLED || p.result() == PlayRecord.Result.GOOD;
    }

    /** Where a ball carrier stops: the engine's spot, or in the end zone on a score. */
    private double stop() {
        if (p.result() == PlayRecord.Result.FUMBLED) return clamp(p.lostSpot(), 0.5, 99.5);
        boolean good = p.result() == PlayRecord.Result.GOOD;
        if (p.touchdown() || good) return p.endSpot() <= 0 ? -rnd(1.5, 3.5) : 100 + rnd(1.5, 3.5);
        return p.endSpot() <= 0 ? Math.min(-0.5, p.endSpot()) : p.endSpot();
    }

    private void whistle(double t) {
        dead = t;
        cue(t, Cue.WHISTLE);
    }

    /** The end of a play with a man on the ball: down, across the line, or it comes loose. */
    private void bringDown(Man with, Man tackler, double t) {
        double x = with.path.endX();
        double y = with.path.endY();
        endY = y;
        if (tackler != null) cue(t, Cue.HIT);
        if (p.result() == PlayRecord.Result.FUMBLED) {
            double to = inBounds(y + side() * 1.6);
            cue(t, Cue.LOOSE);
            fly(t, t + 0.4, null, x, to, 0, 0.6);
            lie(t + 0.4, x, to);
            if (tackler != null) {
                tackler.then = new double[]{t + 0.9, x, to};
            }
            if (tackler != null && (p.touchdown() || p.endSpot() < p.lostSpot())) fumbleReturn(tackler, with, t + 0.9, x, to);
            else whistle(t + 1);
        } else {
            whistle(t + 0.05);
        }
    }

    /** Whoever picked the ball up goes the other way with it. */
    private void fumbleReturn(Man by, Man fumbler, double from, double x, double y) {
        double stop = p.touchdown() ? -rnd(1.5, 3.5) : p.endSpot();
        Path run = new Path(from, x, y);
        double toY = inBounds(y + side() * Math.min(12, (x - stop) * rnd(0.05, 0.4)));
        carry(run, stop, toY, x - stop < 5 ? 3.5 : 7);
        Man tackler = null;
        for (Man m : men) {
            Man.Job before = m.job;
            if (!m.offense) {
                m.job = (me, t) -> {
                    if (t > from) me.go(me.x - 5, me.y, 0.6);
                    else if (before != null) before.think(me, t);
                };
                continue;
            }
            m.freeAfter = true;
            m.job = (me, t) -> {
                if (t <= from - 0.7) {
                    if (before != null) before.think(me, t);
                    return;
                }
                double lead = Math.min(1.4, me.distance(by.x, by.y) / 12);
                me.go(by.x + by.vx * lead, inBounds(by.y + by.vy * lead), 0.95);
            };
            boolean free = m != fumbler && m.path == null && !m.position.equals("QB");
            if (free && !p.touchdown() && (tackler == null || needsAfterKick(m, stop, toY) < needsAfterKick(tackler, stop, toY))) tackler = m;
        }
        if (tackler != null) tackle(tackler, run, SET, from, false);
        by.next = run;
        next = by;
        nextFrom = returned = from;
        hold(from, by);
        endY = run.endY();
        if (tackler != null) cue(run.endTime(), Cue.HIT);
        whistle(run.endTime() + 0.05);
    }

    // Runs ----------------------------------------------------------------------------------------

    private void run() {
        OffenseCall call = p.offenseCall() == null ? OffenseCall.INSIDE_ZONE : p.offenseCall();
        boolean scramble = p.kind() == PlayRecord.Kind.SCRAMBLE;
        boolean sneak = call == OffenseCall.QB_SNEAK && !scramble;
        List<Man> off = lineUpOffense(sneak ? 1.6 : call == OffenseCall.POWER ? 2 : 5);
        List<Man> def = lineUpDefense(off);
        Man qb = who(off, p.passer(), "QB");
        Man back = who(off, p.carrier(), "RB");
        boolean keeps = back == qb || back.position.equals("QB");
        carrier = back;
        double snap = SET;
        double way = side();
        double gap = switch (call) {
            case OUTSIDE_ZONE -> rnd(9, 14);
            case READ_OPTION -> rnd(6, 10);
            case POWER -> rnd(3, 5);
            case QB_SNEAK -> rnd(0.3, 1);
            default -> rnd(0.6, 4);
        };
        double holeY = clamp(spotY + way * gap, 5, PlayScene.WIDTH - 5);
        double stop = stop();
        double gain = stop - los;

        start(qb, snap, sneak ? 0.15 : 0.35);
        Path path;
        if (keeps) {
            path = new Path(snap + (sneak ? 0.1 : 0.35), back.x, back.y);
            if (scramble) path.run(los - 7, spotY + way * 1.5, 4.5).until(path.endTime() + rnd(0.5, 1));
            else if (!sneak) path.run(back.x + 0.3, back.y + way * 1.5, 3);
            hold(snap + (sneak ? 0.15 : 0.35), back);
            known = path.endTime();
        } else {
            double hand = snap + (call == OffenseCall.DRAW ? 1.25 : 0.75);
            double meetX = Math.min(qb.x, los - 3.4);
            double meetY = qb.y + (back.y < qb.y ? -0.7 : 0.7);
            path = new Path(snap + (call == OffenseCall.DRAW ? 0.6 : 0.15), back.x, back.y).at(hand, meetX, meetY);
            hand = path.endTime();
            qb.path = new Path(snap + 0.3, qb.x, qb.y).at(hand, meetX + 0.3, qb.y).run(meetX - 2, qb.y - way * 4, 3.5);
            hold(hand, back);
            cue(hand, Cue.HANDOFF);
            known = hand;
        }
        double speed = sneak ? 2.6 : 6.6;
        double y;
        if (gain > 1.5) {
            path.run(los + 0.5, holeY, speed - 0.6);
            y = inBounds(holeY + way * Math.min(9, gain * rnd(0, 0.4)) - way * rnd(0, 3));
        } else {
            double part = clamp((stop - path.endX()) / Math.max(1, los - path.endX()), 0.2, 1);
            y = inBounds(path.endY() + (holeY - path.endY()) * part);
        }
        carry(path, stop, y, gain > 20 ? 7.6 : speed);
        back.path = path;

        List<Man> front = at(def, "DL");
        for (Man m : front) m.job = rush();
        for (Man m : def) if (m.job == null) m.job = pursue(m.position.equals("LB") ? 0.25 : m.position.equals("S") ? 0.6 : 0.9);
        List<Man> box = new ArrayList<>(front);
        box.addAll(at(def, "LB"));
        List<Man> blockers = at(off, "OL");
        blockers.addAll(at(off, "TE"));
        blockFor(blockers, box, back);
        List<Man> outside = new ArrayList<>(at(off, "WR"));
        for (Man m : at(off, "RB")) if (m != back) outside.add(m);
        blockFor(outside, def, back);
        if (scramble) {
            for (Man m : at(off, "WR")) m.job = null;
            routes(off, back, 12);
        }
        finishRun(back, def, snap);
    }

    /** The tackle at the end of a run, by the man the engine names; nobody catches a scorer. */
    private void finishRun(Man runner, List<Man> def, double snap) {
        boolean scored = scored();
        Man tackler = null;
        if (!scored) {
            tackler = who(def, p.defender(), "LB");
            tackle(tackler, runner.path, snap, known, true);
        }
        bringDown(runner, tackler, runner.path.endTime());
    }

    private void start(Man qb, double snap, double takes) {
        lie(0, los, spotY);
        cue(snap, Cue.SNAP);
        fly(snap, snap + takes, qb, 0, 0, 1, 0.1);
        hold(snap + takes, qb);
    }

    // Passes --------------------------------------------------------------------------------------

    /** How far downfield a pass went, when the engine does not say. */
    private double madeUpDepth() {
        if (p.offenseCall() == null) return random.nextInt(4) == 0 ? rnd(18, 34) : rnd(3, 16);
        return switch (p.offenseCall()) {
            case QUICK_PASS -> rnd(3, 8);
            case SCREEN -> rnd(-3, 1);
            case DEEP_SHOT -> rnd(24, 42);
            case TE_SEAM -> rnd(10, 20);
            case PLAY_ACTION -> rnd(10, 28);
            default -> rnd(6, 15);
        };
    }

    /** From the snap to the throw: about 2.7 seconds on average, less when the call or a short throw says so. */
    private double throwTime(double depth, boolean toBack) {
        OffenseCall call = p.offenseCall();
        if (call == OffenseCall.QUICK_PASS) return rnd(1.4, 1.9);
        if (call == OffenseCall.SCREEN) return rnd(1.7, 2.2);
        if (toBack) return rnd(2.2, 3.1);
        double usual = depth < 5 ? rnd(1.6, 2.6) : depth < 15 ? rnd(2.2, 3) : rnd(2.6, 3.3);
        return usual + (call == OffenseCall.PLAY_ACTION ? 0.3 : 0);
    }

    private void pass() {
        List<Man> off = lineUpOffense(5);
        List<Man> def = lineUpDefense(off);
        Man qb = who(off, p.passer(), "QB");
        Man target = who(off, p.carrier(), "WR");
        double snap = SET;
        boolean picked = p.result() == PlayRecord.Result.INTERCEPTED;
        boolean miss = p.result() == PlayRecord.Result.INCOMPLETE || p.result() == PlayRecord.Result.DROPPED
                || p.kind() == PlayRecord.Kind.TWO_POINT_PASS && p.result() == PlayRecord.Result.NO_GOOD;
        double airSpot = p.airSpot() != PlayRecord.UNKNOWN ? p.airSpot() : los + madeUpDepth();
        if (p.kind() == PlayRecord.Kind.TWO_POINT_PASS) airSpot = rnd(101, 107);
        // Beyond the back line is still a catch in the end zone to the engine.
        double catchX = clamp(airSpot, los - 8, 107.5);
        double depth = catchX - los;

        // The target's route.
        double in = target.y < MIDDLE ? 1 : -1;
        double catchY;
        boolean back = target.position.equals("RB");
        double wait = throwTime(depth, back);
        // Time to spare on a short throw: he works across the field, or goes past the spot and comes back.
        double spare = back ? 0 : Math.max(0, wait + 0.4 - Math.hypot(catchX - target.x, 4) / 6);
        boolean across = depth < 20 && spare > 0.4 && (p.offenseCall() == OffenseCall.CROSSERS || random.nextInt(2) == 0);
        if (back) catchY = inBounds(spotY + (target.y < spotY ? -1 : 1) * rnd(5, 11));
        else if (depth > 20) catchY = inBounds(target.y + in * rnd(0, 7));
        else catchY = inBounds(target.y + in * (across ? 4 + Math.min(16, spare * 6) : rnd(2, 6 + Math.max(0, depth) * 0.5)));
        // A back helps with the rush before he slips out.
        double leaves = back ? Math.max(0.5, wait + 0.4 - Math.hypot(catchX - target.x, catchY - target.y) / 6) : 0.05;
        Path route = new Path(snap + leaves, target.x, target.y);
        double toX = Math.max(target.x + 2.5, target.x + (catchX - target.x) * 0.62);
        if (!back && !across && depth < 20 && spare > 0.4) toX = Math.max(toX, catchX + Math.min(5, spare * 3));
        if (!back) route.run(Math.min(107, toX), target.y + in * 0.4, 6.2);
        route.run(catchX, catchY, depth > 20 ? 7.6 : 6);
        double flight = 0.25 + Math.hypot(catchX - (los - 6.5), catchY - spotY) / 23;
        double early = snap + wait;

        // Whoever comes down with it instead has to get there too.
        Man picker = picked ? who(def, p.defender(), "CB") : null;
        double meet = Math.max(route.endTime(), early + flight);
        if (picker != null) meet = Math.max(meet, snap + 0.3 + picker.distance(catchX, catchY) / 7.8);
        // A catch without a yard after it needs its tackler there already: the passer waits for that.
        else if (!miss && !scored() && p.defender() != null && Math.abs(stop() - catchX) < 4) {
            meet = Math.max(meet, Math.min(snap + needs(who(def, p.defender(), "LB"), catchX, catchY), early + flight + 1.2));
        }
        route.stretchTo(meet, snap + 0.05);
        meet = route.endTime();
        double thrown = meet - flight;

        start(qb, snap, 0.35);
        Path drop = new Path(snap + 0.35, qb.x, qb.y).run(los - 7, spotY + rnd(-0.8, 0.8), 4);
        qb.path = drop;
        fly(thrown, meet, picked ? picker : target, 0, 0, 1.4, Math.max(0.3, Math.hypot(catchX - los, 6) * 0.09));
        cue(thrown, Cue.THROW);
        carrier = qb;
        known = meet;
        target.path = route;

        protect(off, def, qb, target, depth, thrown);

        double yards = stop() - catchX;
        if (picked) {
            target.path = new Path(snap + 0.05, target.x, target.y).at(meet, catchX - 1.2, inBounds(catchY - 0.8));
            target.freeAfter = true;
            picker.path = new Path(snap + 0.2, picker.x, picker.y).at(meet, catchX, catchY);
            runBack(picker, off, meet, stop(), Cue.CATCH);
        } else if (miss) {
            boolean dropped = p.result() == PlayRecord.Result.DROPPED;
            Man cover = p.defender() == null ? null : who(def, p.defender(), "CB");
            ball.remove(ball.size() - 1);
            double wide = dropped ? 0 : rnd(0.9, 1.8) * side();
            double x = catchX + (dropped ? 0 : rnd(0, 1.2));
            fly(thrown, meet, null, x, catchY + wide, dropped ? 1.2 : 1.6, Math.max(0.3, Math.hypot(catchX - los, 6) * 0.09));
            double landX = x + (dropped ? 0.6 : rnd(1, 3));
            double landY = catchY + wide * 2;
            fly(meet, meet + 0.45, null, landX, landY, 0, 0.2);
            lie(meet + 0.45, landX, landY);
            cue(meet, Cue.DROP);
            if (cover != null) {
                // He cannot always be there: a linebacker is not with a deep receiver.
                if (cover.distance(catchX, catchY) / (meet - snap - 0.3) < 8.5) {
                    cover.meet = new double[]{meet, catchX - 0.3, catchY + (wide > 0 ? 1 : -1) * 0.9};
                }
            }
            whistle(meet + 0.5);
            endY = spotY;
        } else {
            hold(meet, target);
            cue(meet, Cue.CATCH);
            carrier = target;
            boolean scored = scored();
            double y = inBounds(catchY + side() * Math.min(8, Math.abs(yards) * rnd(0, 0.35)));
            if (scored && catchX >= 100) carry(route, clamp(catchX + 1, 101, 108), y, 3);
            else if (Math.abs(yards) < 1) route.run(stop(), y, 2.2);
            else carry(route, stop(), y, yards > 15 ? 7.6 : 6.4);
            finishRun(target, def, snap);
        }
    }

    /** Blocking and coverage on a pass; the deeper it goes the deeper everyone else runs. */
    private void protect(List<Man> off, List<Man> def, Man qb, Man target, double depth, double thrown) {
        DefenseCall call = p.defenseCall() == null ? DefenseCall.BASE : p.defenseCall();
        List<Man> rushers = at(def, "DL");
        List<Man> backers = at(def, "LB");
        boolean blitz = call == DefenseCall.PASS_BLITZ || call == DefenseCall.RUN_BLITZ;
        if (blitz && backers.size() > 1) rushers.addAll(backers.subList(0, backers.size() - 1));
        for (Man m : rushers) {
            Man.Job after = pursue(0.2);
            m.job = (me, t) -> {
                if (t > known) after.think(me, t);
                // Held up at arm's length: he does not get there, or it would be a sack.
                else if (me.distance(qb.x, qb.y) < 2) me.go(me.x, me.y, 0);
                else me.go(qb.x, qb.y, t > thrown ? 0.4 : 1);
            };
        }
        List<Man> line = at(off, "OL");
        for (Man m : at(off, "RB")) if (m != target) line.add(m);
        blockFor(line, rushers, qb);

        List<Man> receivers = new ArrayList<>(at(off, "WR"));
        receivers.addAll(at(off, "TE"));
        routes(off, target, Math.max(8, depth));
        boolean zone = call == DefenseCall.COVER_2 || call == DefenseCall.PREVENT;
        List<Man> wide = at(off, "WR");
        List<Man> corners = at(def, "CB");
        double cushion = call == DefenseCall.PRESS_MAN || call == DefenseCall.PASS_BLITZ ? 0.8 : 1.8;
        for (int i = 0; i < corners.size(); i++) {
            Man m = corners.get(i);
            m.job = zone || i >= wide.size() ? zone(Math.min(107, m.x + 3), m.y) : cover(wide.get(i), cushion);
        }
        List<Man> covered = new ArrayList<>(at(off, "TE"));
        covered.addAll(at(off, "RB"));
        int next = 0;
        for (Man m : backers) {
            if (m.job != null) continue;
            m.job = !zone && next < covered.size() ? cover(covered.get(next++), 1.5)
                    : zone(Math.min(107, los + 7), spotY + (m.y - spotY) * 1.6);
        }
        for (Man m : at(def, "S")) m.job = deep(receivers, m.y);
    }

    /** An interception or a kick, brought back towards the line the other way. */
    private void runBack(Man by, List<Man> chasers, double from, double stop, Cue cue) {
        returned = p.kind() == PlayRecord.Kind.PASS ? from : 0;
        carrier = by;
        known = from;
        hold(from, by);
        cue(from, cue);
        double far = Math.abs(stop - by.path.endX());
        double y = inBounds(by.path.endY() + side() * Math.min(12, far * rnd(0.05, 0.4)));
        if (far < 1) by.path.run(stop, inBounds(by.path.endY() + 0.4), 2);
        else carry(by.path, stop, y, 7);
        for (Man m : chasers) {
            Man.Job before = m.job;
            Man.Job after = pursue(0.1);
            m.job = (me, t) -> {
                if (t > from) after.think(me, t);
                else if (before != null) before.think(me, t);
                else me.go(me.x, me.y, 0);
            };
            m.freeAfter = true;
        }
        Man tackler = null;
        if (!p.touchdown()) {
            // Not where he lined up but where he will be when the ball is caught.
            for (Man m : chasers) {
                if (m.position.equals("K") || m.position.equals("QB")) continue;
                if (tackler == null || needsAfterKick(m, stop, y) < needsAfterKick(tackler, stop, y)) tackler = m;
            }
            if (tackler != null) {
                tackler.path = null;
                tackle(tackler, by.path, SET, from, false);
            }
        }
        bringDown(by, tackler, by.path.endTime());
    }

    private void sack() {
        List<Man> off = lineUpOffense(5);
        List<Man> def = lineUpDefense(off);
        Man qb = who(off, p.passer(), "QB");
        Man sacker = who(def, p.defender(), "DL");
        double snap = SET;
        start(qb, snap, 0.35);
        double stop = stop();
        double back = Math.min(los - 6.5, stop + 1);
        Path path = new Path(snap + 0.35, qb.x, qb.y).run(Math.max(-9, back), spotY + rnd(-1, 1), 4);
        double set = path.endTime();
        path.until(set + rnd(0.3, 0.9));
        path.run(stop, inBounds(path.endY() + rnd(-2, 2)), 2.6);
        qb.path = path;
        carrier = qb;
        known = Double.MAX_VALUE;
        protect(off, def, qb, null, 12, Double.MAX_VALUE);
        tackle(sacker, path, snap, set, true);
        bringDown(qb, sacker, path.endTime());
    }

    // No play at all ------------------------------------------------------------------------------

    private void kneel() {
        List<Man> off = lineUpOffense(1.6);
        lineUpDefense(off);
        Man qb = who(off, p.passer(), "QB");
        start(qb, SET, 0.15);
        qb.path = new Path(SET + 0.2, qb.x, qb.y).run(clamp(p.endSpot(), -8, 99), spotY, 2);
        whistle(qb.path.endTime() + 0.2);
    }

    private void flag() {
        List<Man> off = lineUpOffense(5);
        List<Man> def = lineUpDefense(off);
        lie(0, los, spotY);
        boolean onOffense = p.endSpot() < los;
        List<Man> guilty = onOffense ? at(off, "OL") : at(def, "DL");
        Man m = guilty.get(random.nextInt(guilty.size()));
        m.path = new Path(SET, m.x, m.y).run(m.x + (onOffense ? 1.2 : -1.6), m.y, 3);
        double t = SET + 0.7;
        whistle(t);
        // The officials walk it off.
        double walked = t + 0.4 + Math.abs(p.endSpot() - los) / 9;
        fly(t + 0.4, walked, null, p.endSpot(), spotY, 0, 0);
        lie(walked, p.endSpot(), spotY);
        dead = Math.max(dead, walked);
    }

    // Kicks ---------------------------------------------------------------------------------------

    private void punt() {
        List<Man> off = side(List.of(), KICKING, true, p.carrier());
        List<Man> def = side(List.of(), RECEIVING, false, p.returner());
        Man punter = who(off, p.carrier(), "K");
        List<Man> cover = new ArrayList<>(off);
        cover.remove(punter);
        for (int i = 0; i < cover.size(); i++) {
            if (i < 2) cover.get(i).lineUp(los - 0.8, i == 0 ? 7 : PlayScene.WIDTH - 7);
            else if (i == 2) cover.get(i).lineUp(los - 5, spotY + 1.5);
            else cover.get(i).lineUp(los - 1, spotY + (i - 6) * 1.8);
        }
        punter.lineUp(Math.max(-9, los - 13), spotY);
        Man returner = who(def, p.returner(), "WR");
        List<Man> front = new ArrayList<>(def);
        front.remove(returner);
        for (int i = 0; i < front.size(); i++) {
            if (i < 2) front.get(i).lineUp(los + 1.5, i == 0 ? 7.5 : PlayScene.WIDTH - 7.5);
            else front.get(i).lineUp(los + 1 + (i > 7 ? 4 : 0), spotY + (i > 7 ? (i - 8.5) * 6 : (i - 4.5) * 2.2));
        }
        double landX = p.airSpot() == PlayRecord.UNKNOWN ? los + 40 : Math.min(113, p.airSpot());
        double landY = inBounds(MIDDLE + rnd(-14, 14));
        returner.lineUp(clamp(landX + rnd(-5, 5), los + 12, 106), clamp(landY + rnd(-6, 6), 6, PlayScene.WIDTH - 6));

        double snap = SET;
        start(punter, snap, 0.65);
        double away = snap + 1.9;
        if (p.kind() == PlayRecord.Kind.FAKE_PUNT) {
            for (Man m : front) m.job = pursue(0.3);
            returner.job = pursue(0.6);
            blockFor(cover, front, punter);
            carrier = punter;
            known = snap + 1.4;
            punter.path = new Path(snap + 0.8, punter.x, punter.y).run(los - 4, spotY + side() * 9, 6);
            carry(punter.path, stop(), punter.path.endY(), 6.6);
            finishRun(punter, def, snap);
            return;
        }
        punter.path = new Path(snap + 0.8, punter.x, punter.y).at(away, punter.x + 2, punter.y);
        List<Man> rushers = front.subList(2, front.size());
        for (Man m : rushers) m.job = (me, t) -> me.go(punter.x + 1, punter.y, t > away ? 0.3 : 0.9);
        blockFor(cover.subList(2, cover.size()), rushers, punter);
        if (p.result() == PlayRecord.Result.BLOCKED) {
            Man blocker = rushers.get(rushers.size() / 2);
            blocker.meet = new double[]{away + 0.2, punter.x + 4, punter.y};
            blocked(away, p.endSpot(), def, blocker);
            return;
        }
        for (Man m : cover) {
            Man.Job before = m.job;
            m.job = (me, t) -> {
                if (before != null && t < away) before.think(me, t);
                else me.go(Math.min(landX, returner.x) - 2, returner.y, 0.92);
            };
        }
        kickTo(returner, front, cover, away, 2.4 + (landX - los) / 28, landX, landY);
    }

    private void kickoff() {
        List<Man> off = side(List.of(), KICKING, true, p.carrier());
        List<Man> def = side(List.of(), RECEIVING, false, p.returner());
        Man kicker = who(off, p.carrier(), "K");
        List<Man> cover = new ArrayList<>(off);
        cover.remove(kicker);
        for (int i = 0; i < cover.size(); i++) cover.get(i).lineUp(los - 1, 4 + i * (PlayScene.WIDTH - 8) / 9);
        kicker.lineUp(los - 8, MIDDLE - 1.5);
        Man returner = who(def, p.returner(), "WR");
        List<Man> front = new ArrayList<>(def);
        front.remove(returner);
        boolean onside = p.kind() == PlayRecord.Kind.ONSIDE_KICK;
        for (int i = 0; i < front.size(); i++) {
            boolean first = i < 5 || onside;
            double y = onside ? 5 + i * (PlayScene.WIDTH - 10) / 9 : first ? 8 + i * (PlayScene.WIDTH - 16) / 4 : 8 + (i - 5) * (PlayScene.WIDTH - 16) / 4;
            front.get(i).lineUp(los + (first ? 11 : 28), y);
        }
        double away = SET + 1.2;
        lie(0, los, MIDDLE);
        kicker.path = new Path(SET, kicker.x, kicker.y).at(away, los - 0.5, MIDDLE - 0.3);
        kicker.freeAfter = true;
        kicker.job = (me, t) -> me.go(los + 8, MIDDLE, 0.5);
        for (Man m : cover) m.path = new Path(SET + 0.7, m.x - 4, m.y).at(away, m.x, m.y);
        for (Man m : cover) {
            m.x -= 4;
            m.freeAfter = true;
        }
        if (onside) {
            double x = p.endSpot();
            double y = inBounds(MIDDLE + side() * rnd(10, 18));
            double t = away + 1.4;
            boolean kept = p.result() == PlayRecord.Result.RECOVERED;
            cue(away, Cue.KICK);
            fly(away, away + 0.6, null, los + (x - los) * 0.5, (MIDDLE + y) / 2, 0, 0.7);
            fly(away + 0.6, t, null, x, y, 0, 1.6);
            lie(t, x, y);
            for (Man m : men) if (m != kicker) m.job = (me, at) -> me.go(x, y, at < away ? 0 : me.offense ? 0.8 : 0.4);
            returner.lineUp(los + 30, MIDDLE);
            List<Man> side = kept ? cover : front;
            Man by = nearest(side, x, y, List.of());
            double there = Math.max(t, away + 0.3 + by.distance(x, y) / 7);
            by.meet = new double[]{there, x + (kept ? -0.4 : 0.4), y};
            whistle(there + 0.4);
            endY = y;
            return;
        }
        double landX = Math.min(113, p.airSpot());
        double landY = inBounds(MIDDLE + rnd(-10, 10));
        returner.lineUp(clamp(landX + rnd(-3, 3), los + 20, 106), clamp(landY + rnd(-5, 5), 6, PlayScene.WIDTH - 6));
        for (Man m : cover) {
            double lane = m.y;
            m.job = (me, t) -> me.go(returner.x - 2, me.distance(returner.x, returner.y) > 25 ? lane : returner.y, 0.92);
        }
        kickTo(returner, front, cover, away, 3 + (landX - los) / 60, landX, landY);
    }

    /** A punt or kickoff on its way down to the returner. */
    private void kickTo(Man returner, List<Man> front, List<Man> cover, double away, double hang, double landX, double landY) {
        cue(away, Cue.KICK);
        double land = away + hang;
        List<Man> marks = new ArrayList<>(cover);
        for (Man m : front) {
            Man mark = nearest(marks.isEmpty() ? cover : marks, m.x, m.y, List.of());
            marks.remove(mark);
            m.job = (me, t) -> {
                if (t < away + 0.3) return;
                double dx = returner.x - mark.x;
                double dy = returner.y - mark.y;
                double d = Math.max(0.5, Math.hypot(dx, dy));
                me.go(mark.x + dx / d, mark.y + dy / d, 0.85);
            };
        }
        boolean caught = p.result() == PlayRecord.Result.RETURNED
                || p.result() == PlayRecord.Result.NOT_RETURNED && landX <= (p.kind() == PlayRecord.Kind.PUNT ? 92 : 100);
        if (!caught) {
            // Let go: into the end zone, or downed by the kicking team.
            returner.job = (me, t) -> me.go(Math.min(106, landX - 1), landY + (me.y < landY ? -4 : 4), 0.5);
            fly(away, land, null, landX, landY, 0, hang * hang * 1.35);
            lie(land, landX, landY);
            double t = land + 0.5;
            if (landX < 100) {
                Man by = nearest(cover, landX, landY, List.of());
                t = Math.max(t, away + 0.3 + by.distance(landX, landY) / 7.6);
                by.meet = new double[]{t, landX + 0.3, landY};
            }
            whistle(t);
            endY = landY;
            return;
        }
        returner.path = new Path(away + 0.5, returner.x, returner.y).at(land, landX, landY);
        land = returner.path.endTime();
        fly(away, land, returner, 0, 0, 1.2, hang * hang * 1.35);
        if (p.result() == PlayRecord.Result.NOT_RETURNED) {
            hold(land, returner);
            cue(land, Cue.CATCH);
            // A fair catch: they pull up short of him.
            whistle(land + 0.2);
            endY = landY;
            return;
        }
        runBack(returner, cover, land, stop(), Cue.CATCH);
    }

    private void blocked(double away, double endX, List<Man> def, Man blocker) {
        cue(away, Cue.KICK);
        double y = inBounds(spotY + side() * rnd(1, 5));
        fly(away, away + 0.2, null, blocker.meet[1], blocker.meet[2], 1.8, 0);
        cue(away + 0.2, Cue.LOOSE);
        fly(away + 0.2, away + 1.3, null, endX, y, 0, 1.5);
        lie(away + 1.3, endX, y);
        Man by = nearest(def, endX, y, List.of(blocker));
        double there = Math.max(away + 1.5, SET + 0.3 + by.distance(endX, y) / 6.6);
        by.meet = new double[]{there, endX + 0.4, y};
        whistle(there + 0.2);
        endY = y;
    }

    private void placeKick() {
        List<Man> off = side(List.of(), new String[]{"K", "QB", "OL", "OL", "OL", "OL", "OL", "TE", "TE", "TE", "TE"}, true, p.carrier());
        List<Man> def = side(List.of(), DEFENSE, false);
        Man kicker = who(off, p.carrier(), "K");
        Man holder = who(off, null, "QB");
        List<Man> line = new ArrayList<>(off);
        line.remove(kicker);
        line.remove(holder);
        for (int i = 0; i < line.size(); i++) line.get(i).lineUp(los - 1, spotY + (i - 4) * 1.5);
        holder.lineUp(los - 7, spotY);
        kicker.lineUp(los - 9.4, spotY - 2);
        for (int i = 0; i < def.size(); i++) {
            if (i < 9) def.get(i).lineUp(los + 1, spotY + (i - 4) * 1.7);
            else def.get(i).lineUp(Math.min(107, los + 9), spotY + (i == 9 ? -5 : 5));
        }
        double snap = SET;
        start(holder, snap, 0.45);
        double away = snap + 1.3;
        cue(away, Cue.KICK);
        kicker.path = new Path(snap + 0.45, kicker.x, kicker.y).at(away, los - 7.3, spotY - 0.4).run(los - 5.8, spotY + 0.6, 2.5);
        lie(snap + 0.75, los - 7, spotY + 0.1);
        List<Man> rushers = def.subList(0, 9);
        for (Man m : rushers) m.job = (me, t) -> me.go(los - 6, spotY, t > away + 0.2 ? 0.1 : 0.9);
        blockFor(line, rushers, holder);
        if (p.result() == PlayRecord.Result.BLOCKED) {
            Man blocker = rushers.get(4);
            blocker.meet = new double[]{away + 0.2, los - 1.6, spotY + 0.4};
            blocked(away, p.endSpot(), def, blocker);
            return;
        }
        double far = GOAL_POST - (los - 7);
        double flight = 0.9 + far / 26;
        boolean good = p.result() == PlayRecord.Result.GOOD;
        double y = MIDDLE + (good ? rnd(-2, 2) : side() * rnd(4.2, 8));
        double over = good ? rnd(4.2, 7) : rnd(3, 6);
        double t = away + flight;
        fly(away, t, null, GOAL_POST, y, over, far * 0.17);
        fly(t, t + 0.7, null, GOAL_POST + 5, y + (y - MIDDLE) * 0.1, 0, 0.3);
        lie(t + 0.7, GOAL_POST + 5, y + (y - MIDDLE) * 0.1);
        whistle(t);
    }

    // Filming -------------------------------------------------------------------------------------

    private PlayScene film() {
        double end = dead + AFTER;
        int frames = (int) Math.ceil(end / PlayScene.STEP) + 1;
        float[] bx = new float[frames];
        float[] by = new float[frames];
        float[] bz = new float[frames];
        int[] holder = new int[frames];
        for (Man m : men) {
            m.xs = new float[frames];
            m.ys = new float[frames];
        }
        double[] from = {los, spotY, 0};
        double[] now = {los, spotY, 0};
        int leg = -1;
        for (int f = 0; f < frames; f++) {
            double t = f * PlayScene.STEP;
            if (f > 0) step(t);
            while (leg + 1 < ball.size() && ball.get(leg + 1).time() <= t + 1e-6) {
                leg++;
                from = now.clone();
            }
            Leg l = ball.get(Math.max(0, leg));
            holder[f] = -1;
            if (l.holder() != null) {
                now = new double[]{l.holder().x, l.holder().y, 1};
                holder[f] = men.indexOf(l.holder());
            } else if (l.flies()) {
                double u = clamp((t - l.time()) / (l.until() - l.time()), 0, 1);
                double x = l.to() == null ? l.x() : l.to().path == null ? l.to().x : l.to().path.pos(l.until())[0];
                double y = l.to() == null ? l.y() : l.to().path == null ? l.to().y : l.to().path.pos(l.until())[1];
                now = new double[]{from[0] + (x - from[0]) * u, from[1] + (y - from[1]) * u,
                        from[2] + (l.z() - from[2]) * u + 4 * l.height() * u * (1 - u)};
            } else {
                now = new double[]{l.x(), l.y(), l.z()};
            }
            bx[f] = (float) fieldX(now[0]);
            by[f] = (float) fieldY(now[1]);
            bz[f] = (float) now[2];
            for (Man m : men) {
                m.xs[f] = (float) fieldX(m.x);
                m.ys[f] = (float) fieldY(m.y);
            }
        }
        List<Actor> actors = new ArrayList<>();
        for (Man m : men) actors.add(new Actor(m.player, m.position, m.offense == p.homeBall(), m.xs, m.ys));
        moments.sort((a, b) -> Double.compare(a.time(), b.time()));
        return new PlayScene(p, actors, bx, by, bz, holder, moments, fieldY(clamp(endY, LEFT_HASH, RIGHT_HASH)));
    }

    private double fieldX(double x) {
        return p.homeBall() ? 100 - x : x;
    }

    private double fieldY(double y) {
        return p.homeBall() ? PlayScene.WIDTH - y : y;
    }

    /** Moves everybody on by one frame. */
    private void step(double t) {
        double dt = PlayScene.STEP;
        boolean over = t > dead;
        if (next != null && t >= nextFrom) {
            // He is close to where his run starts; the rest of the way goes over a few steps.
            next.offX = next.x - next.next.pos(t)[0];
            next.offY = next.y - next.next.pos(t)[1];
            next.offFrom = t;
            next.path = next.next;
            next.freeAfter = false;
            next.meet = null;
            carrier = next;
            next = null;
        }
        for (Man m : men) {
            m.wasX = m.x;
            m.wasY = m.y;
            if (onPath(m, t)) {
                double[] to = m.path.pos(t);
                double off = Math.max(0, 1 - (t - m.offFrom) / 0.6);
                to[0] += m.offX * off;
                to[1] += m.offY * off;
                m.vx = (to[0] - m.x) / dt;
                m.vy = (to[1] - m.y) / dt;
                m.x = to[0];
                m.y = to[1];
                continue;
            }
            if (m.then != null && t > m.meet[0] + 0.05) {
                m.meet = m.then;
                m.then = null;
            }
            double wantX = 0;
            double wantY = 0;
            double push = 14;
            if (t > SET && !over) {
                double left = m.meet == null ? 0 : m.meet[0] - t + dt;
                double far = m.meet == null ? 0 : m.distance(m.meet[1], m.meet[2]);
                boolean due = m.meet != null && (left <= dt || far / left > 6.2);
                if (due) {
                    double d = Math.max(left, dt);
                    wantX = (m.meet[1] - m.x) / d;
                    wantY = (m.meet[2] - m.y) / d;
                    push = 60;
                } else if (m.job != null) {
                    m.pace = 0;
                    m.job.think(m, t);
                    double dx = m.toX - m.x;
                    double dy = m.toY - m.y;
                    double d = Math.hypot(dx, dy);
                    double speed = Math.min(m.top() * m.pace * held(m, t), d * 4);
                    if (d > 0.05) {
                        wantX = dx / d * speed;
                        wantY = dy / d * speed;
                    }
                    if (chases(m, t) && m.distance(carrier.x, carrier.y) < 1.7) {
                        wantX = carrier.vx * 0.35 + (m.x - carrier.x);
                        wantY = carrier.vy * 0.35 + (m.y - carrier.y);
                    }
                }
            }
            double ax = wantX - m.vx;
            double ay = wantY - m.vy;
            double a = Math.hypot(ax, ay);
            double most = push * dt;
            if (a > most) {
                ax *= most / a;
                ay *= most / a;
            }
            m.vx += ax;
            m.vy += ay;
            m.x += m.vx * dt;
            m.y += m.vy * dt;
        }
        if (t > SET) separate(t);
        for (Man m : men) {
            if (onPath(m, t)) continue;
            // However hard he is pushed.
            double moved = m.distance(m.wasX, m.wasY);
            double most = 10.5 * dt;
            if (moved > most) {
                m.x = m.wasX + (m.x - m.wasX) * most / moved;
                m.y = m.wasY + (m.y - m.wasY) * most / moved;
            }
            m.x = clamp(m.x, -9.8, 109.8);
            m.y = clamp(m.y, -1, PlayScene.WIDTH + 1);
        }
    }

    /** After the ball without being the one who gets there: he comes close and misses. */
    private boolean chases(Man m, double t) {
        return carrier != null && carrier != m && (t >= returned ? m.offense != carrier.offense : !m.offense);
    }

    /** A man with a blocker on him gets nowhere fast. */
    private double held(Man m, double t) {
        boolean blockable = t >= returned ? carrier != null && m.offense != carrier.offense : !m.offense;
        if (!blockable) return 1;
        for (Man b : men) {
            if (b.offense != m.offense && b != carrier && !b.position.equals("QB") && b.distance(m.x, m.y) < 1.25) return 0.3;
        }
        return 1;
    }

    /** Nobody stands in anybody. */
    private void separate(double t) {
        for (int i = 0; i < men.size(); i++) {
            for (int j = i + 1; j < men.size(); j++) {
                Man a = men.get(i);
                Man b = men.get(j);
                double dx = b.x - a.x;
                double dy = b.y - a.y;
                double d = Math.hypot(dx, dy);
                // A tackle that is not going to be made stays out of reach.
                double room = t > known && t < dead - 0.3 && (a == carrier && chases(b, t) || b == carrier && chases(a, t)) ? 1.25 : 0.9;
                if (d >= room) continue;
                boolean aFixed = fixed(a, t);
                boolean bFixed = fixed(b, t);
                if (aFixed && bFixed) continue;
                if (d < 0.01) {
                    dx = 0;
                    dy = 1;
                    d = 1;
                }
                double push = (room - Math.min(d, room)) * 0.5;
                double nx = dx / d * push;
                double ny = dy / d * push;
                if (!aFixed) {
                    a.x -= nx * (bFixed ? 1 : 0.5);
                    a.y -= ny * (bFixed ? 1 : 0.5);
                }
                if (!bFixed) {
                    b.x += nx * (aFixed ? 1 : 0.5);
                    b.y += ny * (aFixed ? 1 : 0.5);
                }
            }
        }
    }

    private static boolean onPath(Man m, double t) {
        return m.path != null && (t <= m.path.endTime() + 1e-6 || !m.freeAfter);
    }

    private boolean fixed(Man m, double t) {
        return onPath(m, t) || m.meet != null && m.meet[0] - t < 0.4;
    }
}
