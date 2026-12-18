package com.graphing.math.analysis;

import com.graphing.math.Point2D;
import com.graphing.math.calculus.CriticalPointFinder;
import com.graphing.math.calculus.DerivativeCalculator;
import com.graphing.math.calculus.IntegralCalculator;
import com.graphing.math.parser.ExpressionEvaluator;
import com.graphing.utils.MathUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * General analysis utilities for mathematical functions.
 * Provides comprehensive analysis including domain, range, behavior, and properties.
 */
public class FunctionAnalyzer {
    
    private static final int DEFAULT_POINTS = 1000;
    
    /**
     * Analyze a function and return comprehensive information
     */
    public static Map<String, Object> analyzeFunction(String expression, double startX, double endX) {
        Map<String, Object> analysis = new HashMap<>();
        
        try {
            // Basic function properties
            analysis.put("expression", expression);
            analysis.put("domain", new double[]{startX, endX});
            
            // Critical points
            List<Point2D> criticalPoints = CriticalPointFinder.findCriticalPoints(expression, startX, endX, DEFAULT_POINTS);
            analysis.put("criticalPoints", criticalPoints);
            
            // Extrema
            List<Point2D> maxima = CriticalPointFinder.findLocalMaxima(expression, startX, endX, DEFAULT_POINTS);
            List<Point2D> minima = CriticalPointFinder.findLocalMinima(expression, startX, endX, DEFAULT_POINTS);
            analysis.put("localMaxima", maxima);
            analysis.put("localMinima", minima);
            
            // Global extrema
            Point2D globalMax = CriticalPointFinder.findGlobalMaximum(expression, startX, endX, DEFAULT_POINTS);
            Point2D globalMin = CriticalPointFinder.findGlobalMinimum(expression, startX, endX, DEFAULT_POINTS);
            analysis.put("globalMaximum", globalMax);
            analysis.put("globalMinimum", globalMin);
            
            // Inflection points
            List<Point2D> inflectionPoints = CriticalPointFinder.findInflectionPoints(expression, startX, endX, DEFAULT_POINTS);
            analysis.put("inflectionPoints", inflectionPoints);
            
            // Roots
            List<Point2D> roots = IntersectionFinder.findRoots(expression, startX, endX, DEFAULT_POINTS);
            analysis.put("roots", roots);
            
            // Y-intercept
            Point2D yIntercept = findYIntercept(expression);
            analysis.put("yIntercept", yIntercept);
            
            // Function behavior
            analysis.put("isContinuous", isContinuous(expression, startX, endX, DEFAULT_POINTS));
            analysis.put("isDifferentiable", isDifferentiable(expression, startX, endX, DEFAULT_POINTS));
            
            // Calculus properties
            analysis.put("averageValue", IntegralCalculator.averageValue(expression, startX, endX));
            analysis.put("rootMeanSquare", IntegralCalculator.rootMeanSquare(expression, startX, endX));
            
            // Symmetry
            analysis.put("isEven", isEvenFunction(expression));
            analysis.put("isOdd", isOddFunction(expression));
            
            // Asymptotes
            analysis.put("verticalAsymptotes", findVerticalAsymptotes(expression, startX, endX, DEFAULT_POINTS));
            analysis.put("horizontalAsymptotes", findHorizontalAsymptotes(expression));
            
        } catch (Exception e) {
            analysis.put("error", e.getMessage());
        }
        
        return analysis;
    }
    
    /**
     * Find the y-intercept of a function
     */
    public static Point2D findYIntercept(String expression) {
        try {
            double y = ExpressionEvaluator.evaluate(expression, 0);
            if (!Double.isNaN(y) && !Double.isInfinite(y)) {
                return new Point2D(0, y);
            }
        } catch (Exception e) {
            // Function evaluation failed
        }
        return null;
    }
    
    /**
     * Check if a function is continuous over a range
     */
    public static boolean isContinuous(String expression, double startX, double endX, int points) {
        double step = (endX - startX) / (points - 1);
        
        for (int i = 0; i < points; i++) {
            double x = startX + i * step;
            try {
                double y = ExpressionEvaluator.evaluate(expression, x);
                if (Double.isNaN(y) || Double.isInfinite(y)) {
                    return false;
                }
            } catch (Exception e) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * Check if a function is differentiable over a range
     */
    public static boolean isDifferentiable(String expression, double startX, double endX, int points) {
        double step = (endX - startX) / (points - 1);
        
        for (int i = 0; i < points; i++) {
            double x = startX + i * step;
            if (!DerivativeCalculator.isDifferentiable(expression, x)) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * Check if a function is even (f(-x) = f(x)).
     *
     * <p>Tested over several sample points. Testing only x = 1 (the previous behaviour)
     * misclassified odd functions such as x^3 - x, which happen to satisfy
     * f(1) = f(-1) = 0 at that single point.</p>
     */
    public static boolean isEvenFunction(String expression) {
        return hasSymmetry(expression, true);
    }

    /**
     * Check if a function is odd (f(-x) = -f(x)), tested over several sample points.
     */
    public static boolean isOddFunction(String expression) {
        return hasSymmetry(expression, false);
    }

    private static final double[] SYMMETRY_SAMPLES = {0.37, 0.9, 1.0, 1.7, 2.6, 4.1, 7.3};

    private static boolean hasSymmetry(String expression, boolean even) {
        try {
            java.util.function.DoubleUnaryOperator f = ExpressionEvaluator.asFunction(expression);
            int comparisons = 0;
            for (double x : SYMMETRY_SAMPLES) {
                double positive = f.applyAsDouble(x);
                double negative = f.applyAsDouble(-x);
                if (!MathUtils.isFinite(positive) || !MathUtils.isFinite(negative)) continue;
                double expected = even ? positive : -positive;
                double tolerance = 1e-9 * Math.max(1.0, Math.abs(positive));
                if (Math.abs(negative - expected) > tolerance) return false;
                comparisons++;
            }
            return comparisons >= 3;   // need real evidence, not one lucky point
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Find vertical asymptotes in a range.
     *
     * <p>An interval qualifies when the function stops being finite there and its
     * magnitude grows without bound as the interval is narrowed. The previous test -
     * any jump greater than 1000 between adjacent samples - also fired on steep but
     * perfectly continuous curves such as x^4 over a wide view.</p>
     */
    public static List<Double> findVerticalAsymptotes(String expression, double startX, double endX, int points) {
        List<Double> asymptotes = new ArrayList<>();
        if (points < 2) return asymptotes;

        java.util.function.DoubleUnaryOperator f;
        try {
            f = ExpressionEvaluator.asFunction(expression);
        } catch (Exception e) {
            return asymptotes;
        }

        double step = (endX - startX) / (points - 1);
        double previous = sample(f, startX);

        for (int i = 1; i < points; i++) {
            double x = startX + i * step;
            double current = sample(f, x);
            boolean suspicious = !MathUtils.isFinite(previous) || !MathUtils.isFinite(current)
                    || Math.signum(previous) != Math.signum(current);
            if (suspicious) {
                double location = locatePole(f, x - step, x);
                if (isPole(f, location, step)
                        && (asymptotes.isEmpty()
                            || Math.abs(location - asymptotes.get(asymptotes.size() - 1)) > step)) {
                    asymptotes.add(location);
                }
            }
            previous = current;
        }
        return asymptotes;
    }

    /**
     * Confirm a pole by probing immediately either side of the candidate: |f| must be
     * enormous there. This is what separates a genuine pole (1/x, tan) from an ordinary
     * sign change (x, x^3) or a steep-but-continuous curve (x^4).
     */
    private static boolean isPole(java.util.function.DoubleUnaryOperator f, double location, double step) {
        if (Double.isNaN(location)) return false;
        double delta = Math.max(Math.abs(step) * 1e-6, 1e-12);
        double left = Math.abs(sample(f, location - delta));
        double right = Math.abs(sample(f, location + delta));
        double magnitude = Math.max(Double.isNaN(left) ? 0 : left, Double.isNaN(right) ? 0 : right);
        return Double.isInfinite(magnitude) || magnitude > 1e6;
    }

    /** Narrow a bracket towards the point of largest magnitude. */
    private static double locatePole(java.util.function.DoubleUnaryOperator f, double a, double b) {
        for (int i = 0; i < 60; i++) {
            double mid = (a + b) / 2;
            double left = Math.abs(sample(f, (a + mid) / 2));
            double right = Math.abs(sample(f, (mid + b) / 2));
            if (Double.isNaN(left) || left > right) {
                b = mid;
            } else {
                a = mid;
            }
        }
        return (a + b) / 2;
    }

    private static double sample(java.util.function.DoubleUnaryOperator f, double x) {
        try {
            return f.applyAsDouble(x);
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    /**
     * Find horizontal asymptotes.
     *
     * <p>A limit is accepted only if the value has settled: it must agree across
     * progressively larger arguments. The previous version evaluated at x = +/-1e6 and
     * reported whatever finite number came back, so it claimed a horizontal asymptote
     * for functions like ln(x) that have none.</p>
     */
    public static List<Double> findHorizontalAsymptotes(String expression) {
        List<Double> asymptotes = new ArrayList<>();
        try {
            java.util.function.DoubleUnaryOperator f = ExpressionEvaluator.asFunction(expression);
            Double positive = tailLimit(f, 1.0);
            Double negative = tailLimit(f, -1.0);
            if (positive != null) asymptotes.add(positive);
            if (negative != null
                    && (positive == null || !MathUtils.approximatelyEqual(positive, negative, 1e-6))) {
                asymptotes.add(negative);
            }
        } catch (Exception e) {
            // Limit calculation failed
        }
        return asymptotes;
    }

    /** Value the function settles on as x -> +/-infinity, or null if it never settles. */
    private static Double tailLimit(java.util.function.DoubleUnaryOperator f, double direction) {
        double previous = Double.NaN;
        double settled = Double.NaN;
        int agreements = 0;
        for (double magnitude = 1e3; magnitude <= 1e9; magnitude *= 10) {
            double value = sample(f, direction * magnitude);
            if (!MathUtils.isFinite(value)) return null;
            if (MathUtils.isFinite(previous)) {
                double tolerance = 1e-6 * Math.max(1.0, Math.abs(value));
                if (Math.abs(value - previous) <= tolerance) {
                    agreements++;
                    settled = value;
                } else {
                    agreements = 0;
                }
            }
            previous = value;
        }
        return agreements >= 3 ? settled : null;
    }

    /**
     * Estimate the period of a periodic function, or NaN if none is detected.
     *
     * <p>Candidate periods are tested numerically against sample points. The previous
     * implementation returned 2*pi for any expression whose text merely contained "sin"
     * or "cos", so sin(3x) was reported with period 2*pi rather than 2*pi/3.</p>
     */
    public static double getPeriod(String expression) {
        try {
            java.util.function.DoubleUnaryOperator f = ExpressionEvaluator.asFunction(expression);
            // Smallest candidate first: 2*pi is a period of sin(3x), but 2*pi/3 is the period.
            List<Double> candidates = new ArrayList<>();
            for (int multiple = 1; multiple <= 12; multiple++) {
                candidates.add(2 * Math.PI / multiple);
            }
            candidates.addAll(java.util.Arrays.asList(0.5, 1.0, 2.0));
            java.util.Collections.sort(candidates);
            for (double candidate : candidates) {
                if (repeatsWithPeriod(f, candidate)) return candidate;
            }
        } catch (Exception e) {
            // not periodic, or not evaluable
        }
        return Double.NaN;
    }

    private static boolean repeatsWithPeriod(java.util.function.DoubleUnaryOperator f, double period) {
        if (!(period > 0)) return false;
        int comparisons = 0;
        for (double x = -3.3; x <= 3.3; x += 0.41) {
            double base = sample(f, x);
            double shifted = sample(f, x + period);
            if (!MathUtils.isFinite(base) || !MathUtils.isFinite(shifted)) continue;
            if (Math.abs(base - shifted) > 1e-7 * Math.max(1.0, Math.abs(base))) return false;
            comparisons++;
        }
        return comparisons >= 8;
    }

    /**
     * Check if a function is periodic
     */
    public static boolean isPeriodic(String expression) {
        return !Double.isNaN(getPeriod(expression));
    }
    
    /**
     * Get the range of a function over a domain
     */
    public static double[] getRange(String expression, double startX, double endX, int points) {
        Point2D globalMax = CriticalPointFinder.findGlobalMaximum(expression, startX, endX, points);
        Point2D globalMin = CriticalPointFinder.findGlobalMinimum(expression, startX, endX, points);
        
        if (globalMax != null && globalMin != null) {
            return new double[]{globalMin.getY(), globalMax.getY()};
        }
        
        return new double[]{Double.NaN, Double.NaN};
    }
} 