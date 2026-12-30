package desktop.scene;

import java.util.ArrayList;
import java.util.List;

/**
 * A route run to the second: points with times, joined by a curve that never overshoots one of them.
 * Built leg by leg; a leg too quick for a man to run is given more time.
 */
final class Path {

    /** Yards a second no leg may go over. */
    static final double TOP = 9.6;

    private final List<double[]> points = new ArrayList<>(); // t, x, y

    Path(double t, double x, double y) {
        points.add(new double[]{t, x, y});
    }

    double endTime() {
        return points.get(points.size() - 1)[0];
    }

    double endX() {
        return points.get(points.size() - 1)[1];
    }

    double endY() {
        return points.get(points.size() - 1)[2];
    }

    /** Stands still until {@code t}. */
    Path until(double t) {
        if (t > endTime() + 0.01) points.add(new double[]{t, endX(), endY()});
        return this;
    }

    /** Runs to a point at about {@code speed} yards a second. */
    Path run(double x, double y, double speed) {
        return at(endTime() + Math.max(0.15, Math.hypot(x - endX(), y - endY()) / speed), x, y);
    }

    /** Gets to a point at time {@code t}, or as soon after it as legs allow. */
    Path at(double t, double x, double y) {
        double from = endTime();
        double[] to = {Math.max(t, from + 0.1), x, y};
        points.add(to);
        for (int i = 0; i < 40 && peak(from) > TOP; i++) to[0] += (to[0] - from) * 0.08;
        return this;
    }

    /** Puts off the end by slowing everything after {@code keep}, so that no single leg crawls. */
    void stretchTo(double t, double keep) {
        double end = endTime();
        if (t <= end) return;
        double from = Math.min(keep, points.get(points.size() - 2)[0]);
        double by = (t - from) / (end - from);
        for (double[] p : points) if (p[0] > from) p[0] = from + (p[0] - from) * by;
    }

    private double peak(double from) {
        double top = 0;
        for (double t = from; t < endTime(); t += 0.05) {
            double[] a = pos(t);
            double[] b = pos(t + 0.05);
            top = Math.max(top, Math.hypot(b[0] - a[0], b[1] - a[1]) / 0.05);
        }
        return top;
    }

    double[] pos(double t) {
        if (t <= points.get(0)[0]) return new double[]{points.get(0)[1], points.get(0)[2]};
        for (int i = 1; i < points.size(); i++) {
            double[] b = points.get(i);
            if (t > b[0]) continue;
            double[] a = points.get(i - 1);
            double span = b[0] - a[0];
            double u = (t - a[0]) / span;
            double[] out = new double[2];
            for (int axis = 1; axis <= 2; axis++) {
                double ma = slope(i - 1, axis) * span;
                double mb = slope(i, axis) * span;
                double u2 = u * u;
                double u3 = u2 * u;
                out[axis - 1] = (2 * u3 - 3 * u2 + 1) * a[axis] + (u3 - 2 * u2 + u) * ma + (3 * u2 - 2 * u3) * b[axis] + (u3 - u2) * mb;
            }
            return out;
        }
        return new double[]{endX(), endY()};
    }

    /** Speed along an axis at a point: none where he starts or turns back, full tilt at the end. */
    private double slope(int i, int axis) {
        if (i == 0) return 0;
        double before = secant(i, axis);
        if (i == points.size() - 1) return before;
        double after = secant(i + 1, axis);
        if (before * after <= 0) return 0;
        return 2 * before * after / (before + after);
    }

    private double secant(int i, int axis) {
        double[] a = points.get(i - 1);
        double[] b = points.get(i);
        return (b[axis] - a[axis]) / (b[0] - a[0]);
    }
}
