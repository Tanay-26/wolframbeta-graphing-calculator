package com.graphing.math.analysis;

import com.graphing.math.Point2D;
import com.graphing.math.calculus.DerivativeCalculator;
import com.graphing.math.parser.ExpressionEvaluator;
import com.graphing.utils.MathUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Computes intersections between functions, and roots of a single function.
 *
 * <p>Candidates are found by bracketing sign changes and refined by bisection, then
 * <em>verified</em>: the difference of the two functions must actually be near zero at
 * the refined point. Without that check a pole is indistinguishable from a crossing,
 * because f1 - f2 flips sign across a vertical asymptote just as it does across a real
 * intersection. That is how tan(x) against cos(x) previously produced "intersections"
 * at odd multiples of pi/2 with y values around 1e15.</p>
 */
public class IntersectionFinder {

    private static final double DEFAULT_TOLERANCE = 1e-9;
    private static final int BISECTION_ITERATIONS = 80;
    /** Above this fraction of exactly-zero samples the curves are treated as coincident. */
    private static final double COINCIDENCE_FRACTION = 0.25;

    /**
     * Find intersections between two functions in a given range
     */
    public static List<Point2D> findIntersections(String f1, String f2, double startX, double endX, int points) {
        DoubleUnaryOperator a = compile(f1);
        DoubleUnaryOperator b = compile(f2);
        List<Double> xs = bracketAndRefine(x -> a.applyAsDouble(x) - b.applyAsDouble(x), startX, endX, points);

        List<Point2D> intersections = new ArrayList<>();
        for (double x : xs) {
            double y1 = safe(a, x);
            double y2 = safe(b, x);
            if (!MathUtils.isFinite(y1) || !MathUtils.isFinite(y2)) continue;
            // Verify the curves really meet here rather than passing through a pole.
            double scale = Math.max(1.0, Math.max(Math.abs(y1), Math.abs(y2)));
            if (Math.abs(y1 - y2) > 1e-6 * scale) continue;
            intersections.add(new Point2D(x, (y1 + y2) / 2.0));
        }
        return intersections;
    }

    /**
     * Find intersections between a function and the x-axis (roots)
     */
    public static List<Point2D> findRoots(String expression, double startX, double endX, int points) {
        DoubleUnaryOperator f = compile(expression);
        List<Double> xs = bracketAndRefine(f, startX, endX, points);

        List<Point2D> roots = new ArrayList<>();
        for (double x : xs) {
            double y = safe(f, x);
            if (!MathUtils.isFinite(y)) continue;
            // A root of 1/x at zero is a pole, not a root: require |f| to be genuinely small.
            double slope = Math.abs(DerivativeCalculator.derivative(f, x, 1e-6));
            double scale = Math.max(1.0, slope);
            if (Math.abs(y) > 1e-6 * scale) continue;
            roots.add(new Point2D(x, 0));
        }
        return roots;
    }

    /**
     * Find intersections between a function and a horizontal line
     */
    public static List<Point2D> findHorizontalIntersections(String expression, double y,
                                                            double startX, double endX, int points) {
        DoubleUnaryOperator f = compile(expression);
        List<Double> xs = bracketAndRefine(x -> f.applyAsDouble(x) - y, startX, endX, points);

        List<Point2D> intersections = new ArrayList<>();
        for (double x : xs) {
            double fx = safe(f, x);
            if (!MathUtils.isFinite(fx)) continue;
            if (Math.abs(fx - y) > 1e-6 * Math.max(1.0, Math.abs(y))) continue;
            intersections.add(new Point2D(x, y));
        }
        return intersections;
    }

    /**
     * Find where a function meets the vertical line x = c.
     *
     * <p>A vertical line meets y = f(x) in at most one point, namely (c, f(c)). The
     * previous implementation swept y over a range and compared f(c) to each y with an
     * absolute epsilon of 1e-10, so it practically never returned anything.</p>
     */
    public static List<Point2D> findVerticalIntersections(String expression, double x,
                                                          double startY, double endY, int points) {
        List<Point2D> intersections = new ArrayList<>();
        try {
            double y = ExpressionEvaluator.evaluate(expression, x);
            if (MathUtils.isFinite(y) && y >= Math.min(startY, endY) && y <= Math.max(startY, endY)) {
                intersections.add(new Point2D(x, y));
            }
        } catch (Exception e) {
            // function undefined at x; no intersection
        }
        return intersections;
    }

    /**
     * Find all intersections between multiple functions
     */
    public static List<Point2D> findAllIntersections(List<String> functions, double startX, double endX, int points) {
        List<Point2D> allIntersections = new ArrayList<>();
        for (int i = 0; i < functions.size(); i++) {
            for (int j = i + 1; j < functions.size(); j++) {
                allIntersections.addAll(
                        findIntersections(functions.get(i), functions.get(j), startX, endX, points));
            }
        }
        return allIntersections;
    }

    /**
     * Check if two functions intersect at a given point
     */
    public static boolean functionsIntersectAt(String f1, String f2, double x) {
        try {
            double y1 = ExpressionEvaluator.evaluate(f1, x);
            double y2 = ExpressionEvaluator.evaluate(f2, x);
            if (!MathUtils.isFinite(y1) || !MathUtils.isFinite(y2)) return false;
            double scale = Math.max(1.0, Math.max(Math.abs(y1), Math.abs(y2)));
            return Math.abs(y1 - y2) < 1e-6 * scale;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * True when two functions are indistinguishable across the range, in which case
     * "where do they intersect" has no useful pointwise answer.
     */
    public static boolean areCoincident(String f1, String f2, double startX, double endX, int points) {
        if (points < 2 || !(endX > startX)) return false;
        try {
            DoubleUnaryOperator a = compile(f1);
            DoubleUnaryOperator b = compile(f2);
            double step = (endX - startX) / (points - 1);
            int agreeing = 0;
            int compared = 0;
            for (int i = 0; i < points; i++) {
                double x = startX + i * step;
                double y1 = safe(a, x);
                double y2 = safe(b, x);
                if (!MathUtils.isFinite(y1) || !MathUtils.isFinite(y2)) continue;
                compared++;
                if (Math.abs(y1 - y2) <= 1e-9 * Math.max(1.0, Math.abs(y1))) agreeing++;
            }
            return compared > 0 && agreeing > compared * (1 - COINCIDENCE_FRACTION);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Find the number of intersections between two functions in a range
     */
    public static int countIntersections(String f1, String f2, double startX, double endX, int points) {
        return findIntersections(f1, f2, startX, endX, points).size();
    }

    /**
     * Grid-scan for sign changes, bisect each bracket, de-duplicate the results.
     *
     * <p>Returns nothing when the two curves coincide over a large part of the range.
     * Plotting sin(x) twice and asking for intersections otherwise produced one dot per
     * grid sample - hundreds of them - which is noise rather than an answer.</p>
     */
    private static List<Double> bracketAndRefine(DoubleUnaryOperator g, double startX, double endX, int points) {
        List<Double> roots = new ArrayList<>();
        if (points < 2 || !(endX > startX)) return roots;

        double step = (endX - startX) / (points - 1);
        double previousX = startX;
        double previousValue = safe(g, startX);
        int zeroSamples = 0;
        int finiteSamples = 0;

        for (int i = 1; i < points; i++) {
            double x = startX + i * step;
            double value = safe(g, x);
            if (MathUtils.isFinite(value)) finiteSamples++;

            if (MathUtils.isZero(value)) {
                zeroSamples++;
                roots.add(x);
            } else if (MathUtils.isFinite(previousValue) && MathUtils.isFinite(value)
                    && previousValue != 0.0
                    && Math.signum(previousValue) != Math.signum(value)) {
                double root = bisect(g, previousX, x);
                if (!Double.isNaN(root)) roots.add(root);
            }
            previousX = x;
            previousValue = value;
        }

        // Coincident curves (or an identically-zero function): every sample is a "root".
        if (finiteSamples > 0 && zeroSamples > finiteSamples * COINCIDENCE_FRACTION) {
            return new ArrayList<>();
        }
        return dedupe(roots, Math.max(1e-9, Math.abs(endX - startX) * 1e-7));
    }

    private static double bisect(DoubleUnaryOperator g, double a, double b) {
        double fa = safe(g, a);
        if (!MathUtils.isFinite(fa)) return Double.NaN;

        for (int i = 0; i < BISECTION_ITERATIONS; i++) {
            double c = (a + b) / 2;
            double fc = safe(g, c);
            if (!MathUtils.isFinite(fc)) return Double.NaN;
            if (fc == 0.0 || (b - a) / 2 < DEFAULT_TOLERANCE) return c;
            if (Math.signum(fc) == Math.signum(fa)) {
                a = c;
                fa = fc;
            } else {
                b = c;
            }
        }
        return (a + b) / 2;
    }

    private static double safe(DoubleUnaryOperator g, double x) {
        try {
            return g.applyAsDouble(x);
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    private static List<Double> dedupe(List<Double> values, double tolerance) {
        List<Double> sorted = new ArrayList<>(values);
        sorted.sort(Comparator.naturalOrder());
        List<Double> result = new ArrayList<>();
        for (double v : sorted) {
            if (result.isEmpty() || Math.abs(v - result.get(result.size() - 1)) > tolerance) {
                result.add(v);
            }
        }
        return result;
    }

    private static DoubleUnaryOperator compile(String expression) {
        return ExpressionEvaluator.asFunction(expression);
    }
}
