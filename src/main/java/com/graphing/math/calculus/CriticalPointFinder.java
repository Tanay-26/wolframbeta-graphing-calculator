package com.graphing.math.calculus;

import com.graphing.math.Point2D;
import com.graphing.math.parser.ExpressionEvaluator;
import com.graphing.utils.MathUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Finds maxima, minima, and inflection points of functions.
 *
 * <p>Critical points are located by bracketing sign changes of f' on a grid and
 * refining with bisection, then classified with the second-derivative test. The
 * previous implementation ran Newton's method from every one of the grid points and
 * returned each result, so a single maximum was reported hundreds of times (every
 * start point in its basin of attraction converged to it). It also tested
 * {@code |f'(x)| < 1e-10} at raw grid points, a condition that essentially never
 * held. Results are now de-duplicated and each extremum is reported once.</p>
 */
public class CriticalPointFinder {

    private static final double DEFAULT_TOLERANCE = 1e-9;
    private static final int BISECTION_ITERATIONS = 80;

    /**
     * Find all critical points (where the first derivative changes sign)
     */
    public static List<Point2D> findCriticalPoints(String expression, double startX, double endX, int points) {
        DoubleUnaryOperator f = compile(expression);
        List<Double> roots = bracketAndRefine(x -> firstDerivative(f, x), startX, endX, points);
        return toPoints(f, roots, startX, endX);
    }

    /**
     * Find local maxima (critical points where the second derivative is negative)
     */
    public static List<Point2D> findLocalMaxima(String expression, double startX, double endX, int points) {
        return findExtrema(expression, startX, endX, points, true);
    }

    /**
     * Find local minima (critical points where the second derivative is positive)
     */
    public static List<Point2D> findLocalMinima(String expression, double startX, double endX, int points) {
        return findExtrema(expression, startX, endX, points, false);
    }

    private static List<Point2D> findExtrema(String expression, double startX, double endX,
                                             int points, boolean wantMaxima) {
        DoubleUnaryOperator f = compile(expression);
        List<Double> criticalX = bracketAndRefine(x -> firstDerivative(f, x), startX, endX, points);

        List<Point2D> result = new ArrayList<>();
        for (double x : criticalX) {
            double second = DerivativeCalculator.secondDerivative(f, x, 1e-4);
            if (!MathUtils.isFinite(second) || MathUtils.isZero(second)) {
                // Inconclusive second-derivative test; fall back to comparing neighbours.
                double probe = Math.max(1e-6, Math.abs(endX - startX) * 1e-5);
                double y = f.applyAsDouble(x);
                double left = f.applyAsDouble(x - probe);
                double right = f.applyAsDouble(x + probe);
                if (!MathUtils.isFinite(y) || !MathUtils.isFinite(left) || !MathUtils.isFinite(right)) continue;
                boolean isMax = y > left && y > right;
                boolean isMin = y < left && y < right;
                if (wantMaxima ? isMax : isMin) result.add(new Point2D(x, y));
                continue;
            }
            boolean isMax = second < 0;
            if (wantMaxima == isMax) {
                double y = f.applyAsDouble(x);
                if (MathUtils.isFinite(y)) result.add(new Point2D(x, y));
            }
        }
        return result;
    }

    /**
     * Find inflection points (where the second derivative changes sign)
     */
    public static List<Point2D> findInflectionPoints(String expression, double startX, double endX, int points) {
        DoubleUnaryOperator f = compile(expression);
        List<Double> roots = bracketAndRefine(x -> DerivativeCalculator.secondDerivative(f, x, 1e-4),
                                              startX, endX, points);
        // A sign change of f'' is necessary but confirm concavity really flips.
        List<Double> confirmed = new ArrayList<>();
        double probe = Math.max(1e-4, Math.abs(endX - startX) * 1e-4);
        for (double x : roots) {
            double before = DerivativeCalculator.secondDerivative(f, x - probe, 1e-4);
            double after = DerivativeCalculator.secondDerivative(f, x + probe, 1e-4);
            if (MathUtils.isFinite(before) && MathUtils.isFinite(after)
                    && Math.signum(before) != Math.signum(after)) {
                confirmed.add(x);
            }
        }
        return toPoints(f, confirmed, startX, endX);
    }

    /**
     * Find global maximum in a range
     */
    public static Point2D findGlobalMaximum(String expression, double startX, double endX, int points) {
        return findGlobalExtremum(expression, startX, endX, points, true);
    }

    /**
     * Find global minimum in a range
     */
    public static Point2D findGlobalMinimum(String expression, double startX, double endX, int points) {
        return findGlobalExtremum(expression, startX, endX, points, false);
    }

    private static Point2D findGlobalExtremum(String expression, double startX, double endX,
                                              int points, boolean wantMaximum) {
        if (points < 2) return null;
        DoubleUnaryOperator f = compile(expression);
        Point2D best = null;
        double bestValue = wantMaximum ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        double step = (endX - startX) / (points - 1);

        for (int i = 0; i < points; i++) {
            double x = startX + i * step;
            try {
                double y = f.applyAsDouble(x);
                if (!MathUtils.isFinite(y)) continue;
                if (wantMaximum ? y > bestValue : y < bestValue) {
                    bestValue = y;
                    best = new Point2D(x, y);
                }
            } catch (Exception e) {
                // Skip invalid points
            }
        }
        return best;
    }

    /**
     * Classify a critical point (maximum, minimum, or saddle point)
     */
    public static String classifyCriticalPoint(String expression, double x) {
        try {
            double second = DerivativeCalculator.secondDerivative(expression, x);
            if (second > 0) return "Local Minimum";
            if (second < 0) return "Local Maximum";
            return "Saddle Point or Inflection Point";
        } catch (Exception e) {
            return "Undefined";
        }
    }

    /**
     * Find all extrema (maxima and minima) in a range
     */
    public static List<Point2D> findAllExtrema(String expression, double startX, double endX, int points) {
        List<Point2D> extrema = new ArrayList<>();
        extrema.addAll(findLocalMaxima(expression, startX, endX, points));
        extrema.addAll(findLocalMinima(expression, startX, endX, points));
        extrema.sort(Comparator.comparingDouble(Point2D::getX));
        return extrema;
    }

    /**
     * Check if a point is a critical point
     */
    public static boolean isCriticalPoint(String expression, double x) {
        try {
            double d = DerivativeCalculator.derivative(expression, x);
            // Compare against the local scale of the function, not an absolute epsilon.
            double scale = Math.max(1.0, Math.abs(ExpressionEvaluator.evaluate(expression, x)));
            return Math.abs(d) < 1e-6 * scale;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Scan a grid for sign changes of {@code g} and bisect each bracket. Brackets whose
     * endpoints are not finite, or that span a pole (the value blows up rather than
     * crossing zero), are discarded.
     */
    private static List<Double> bracketAndRefine(DoubleUnaryOperator g, double startX, double endX, int points) {
        List<Double> roots = new ArrayList<>();
        if (points < 2 || !(endX > startX)) return roots;

        double step = (endX - startX) / (points - 1);
        double previousX = startX;
        double previousValue = safe(g, startX);

        for (int i = 1; i < points; i++) {
            double x = startX + i * step;
            double value = safe(g, x);

            if (MathUtils.isFinite(previousValue) && MathUtils.isFinite(value)
                    && previousValue != 0.0 && value != 0.0
                    && Math.signum(previousValue) != Math.signum(value)) {
                double root = bisect(g, previousX, x);
                if (!Double.isNaN(root) && isGenuineCrossing(g, root, step)) {
                    roots.add(root);
                }
            }
            previousX = x;
            previousValue = value;
        }
        return dedupe(roots, Math.max(1e-9, Math.abs(endX - startX) * 1e-6));
    }

    /**
     * Rejects poles masquerading as roots: across a genuine zero crossing the magnitude
     * near the crossing is small relative to the magnitudes a step away.
     */
    private static boolean isGenuineCrossing(DoubleUnaryOperator g, double root, double step) {
        double atRoot = Math.abs(safe(g, root));
        if (!MathUtils.isFinite(atRoot)) return false;
        double neighbourhood = Math.max(Math.abs(safe(g, root - step * 0.5)),
                                        Math.abs(safe(g, root + step * 0.5)));
        if (!MathUtils.isFinite(neighbourhood)) return false;
        if (neighbourhood == 0.0) return true;
        return atRoot <= neighbourhood;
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

    private static double firstDerivative(DoubleUnaryOperator f, double x) {
        double h = Math.abs(x) > 1.0 ? 6e-6 * Math.abs(x) : 6e-6;
        return DerivativeCalculator.derivative(f, x, h);
    }

    /** Collapse values that are the same point found from adjacent brackets. */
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

    private static List<Point2D> toPoints(DoubleUnaryOperator f, List<Double> xs, double startX, double endX) {
        List<Point2D> points = new ArrayList<>();
        for (double x : xs) {
            if (x < startX || x > endX) continue;
            double y = safe(f, x);
            if (MathUtils.isFinite(y)) points.add(new Point2D(x, y));
        }
        return points;
    }

    private static DoubleUnaryOperator compile(String expression) {
        return ExpressionEvaluator.asFunction(expression);
    }
}
