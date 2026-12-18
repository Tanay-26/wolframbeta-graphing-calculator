package com.graphing.math.calculus;

import com.graphing.math.parser.ExpressionEvaluator;
import com.graphing.utils.MathUtils;
import java.util.function.DoubleUnaryOperator;

/**
 * Computes definite integrals numerically.
 *
 * <p>Every rule is expressed over a {@link DoubleUnaryOperator} and the string-based
 * entry points compile once and reuse the tree. The previous implementation built
 * integrands by string concatenation ("abs(" + expr + ")") and re-parsed them at each
 * of the 1000+ sample points, which was both the dominant cost of every analysis
 * feature and a correctness hazard for derived quantities.</p>
 */
public class IntegralCalculator {

    private static final int DEFAULT_PARTITIONS = 1000;

    /** Composite Simpson's rule over an arbitrary function. Partitions are forced even. */
    public static double simpson(DoubleUnaryOperator f, double a, double b, int n) {
        if (n < 2) n = 2;
        if (n % 2 != 0) n++;
        if (MathUtils.approximatelyEqual(a, b)) return 0.0;

        double h = (b - a) / n;
        double sum = f.applyAsDouble(a) + f.applyAsDouble(b);
        for (int i = 1; i < n; i++) {
            sum += (i % 2 == 0 ? 2 : 4) * f.applyAsDouble(a + i * h);
        }
        return (h / 3.0) * sum;
    }

    /**
     * Calculate definite integral using Simpson's rule
     */
    public static double definiteIntegral(String expression, double a, double b) throws IllegalArgumentException {
        return definiteIntegral(expression, a, b, DEFAULT_PARTITIONS);
    }

    /**
     * Calculate definite integral using Simpson's rule with custom partitions
     */
    public static double definiteIntegral(String expression, double a, double b, int n) throws IllegalArgumentException {
        try {
            return simpson(compile(expression), a, b, n);
        } catch (Exception e) {
            throw new IllegalArgumentException("Error calculating integral: " + e.getMessage(), e);
        }
    }

    /**
     * Calculate definite integral using trapezoidal rule
     */
    public static double trapezoidalIntegral(String expression, double a, double b, int n) throws IllegalArgumentException {
        try {
            if (n < 1) n = 1;
            DoubleUnaryOperator f = compile(expression);
            double h = (b - a) / n;
            double sum = (f.applyAsDouble(a) + f.applyAsDouble(b)) / 2.0;
            for (int i = 1; i < n; i++) {
                sum += f.applyAsDouble(a + i * h);
            }
            return h * sum;
        } catch (Exception e) {
            throw new IllegalArgumentException("Error calculating trapezoidal integral: " + e.getMessage(), e);
        }
    }

    /**
     * Calculate definite integral using midpoint rule
     */
    public static double midpointIntegral(String expression, double a, double b, int n) throws IllegalArgumentException {
        try {
            if (n < 1) n = 1;
            DoubleUnaryOperator f = compile(expression);
            double h = (b - a) / n;
            double sum = 0.0;
            for (int i = 0; i < n; i++) {
                sum += f.applyAsDouble(a + (i + 0.5) * h);
            }
            return h * sum;
        } catch (Exception e) {
            throw new IllegalArgumentException("Error calculating midpoint integral: " + e.getMessage(), e);
        }
    }

    /**
     * Calculate the area between two functions over an interval
     */
    public static double areaBetweenFunctions(String f1, String f2, double a, double b) throws IllegalArgumentException {
        DoubleUnaryOperator g1 = compile(f1);
        DoubleUnaryOperator g2 = compile(f2);
        return simpson(x -> Math.abs(g1.applyAsDouble(x) - g2.applyAsDouble(x)), a, b, DEFAULT_PARTITIONS);
    }

    /**
     * Calculate the area under a curve (absolute value to handle negative areas)
     */
    public static double areaUnderCurve(String expression, double a, double b) throws IllegalArgumentException {
        DoubleUnaryOperator f = compile(expression);
        return simpson(x -> Math.abs(f.applyAsDouble(x)), a, b, DEFAULT_PARTITIONS);
    }

    /**
     * Calculate the signed area under a curve
     */
    public static double signedAreaUnderCurve(String expression, double a, double b) throws IllegalArgumentException {
        return definiteIntegral(expression, a, b);
    }

    /**
     * Calculate the average value of a function over an interval
     */
    public static double averageValue(String expression, double a, double b) throws IllegalArgumentException {
        if (MathUtils.approximatelyEqual(a, b)) {
            return ExpressionEvaluator.evaluate(expression, a);
        }
        return definiteIntegral(expression, a, b) / (b - a);
    }

    /**
     * Calculate the root mean square (RMS) value of a function over an interval
     */
    public static double rootMeanSquare(String expression, double a, double b) throws IllegalArgumentException {
        DoubleUnaryOperator f = compile(expression);
        if (MathUtils.approximatelyEqual(a, b)) {
            return Math.abs(f.applyAsDouble(a));
        }
        double integral = simpson(x -> {
            double y = f.applyAsDouble(x);
            return y * y;
        }, a, b, DEFAULT_PARTITIONS);
        return Math.sqrt(Math.abs(integral) / Math.abs(b - a));
    }

    /**
     * Check if an integral converges (for improper integrals)
     */
    public static boolean isConvergent(String expression, double a, double b) {
        try {
            return MathUtils.isFinite(definiteIntegral(expression, a, b));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Calculate the arc length of a function over an interval:  integral of sqrt(1 + f'(x)^2).
     *
     * <p>The derivative is recomputed at every sample. The previous implementation
     * evaluated f' once at the interval midpoint and spliced that constant into the
     * integrand, which returned the length of a straight line rather than of the curve.</p>
     */
    public static double arcLength(String expression, double a, double b) throws IllegalArgumentException {
        DoubleUnaryOperator f = compile(expression);
        return simpson(x -> {
            double slope = DerivativeCalculator.derivative(f, x, 1e-6);
            return Math.sqrt(1 + slope * slope);
        }, a, b, DEFAULT_PARTITIONS);
    }

    /**
     * Calculate the surface area of revolution around x-axis:  2*pi * integral of f(x)*sqrt(1 + f'(x)^2).
     */
    public static double surfaceAreaOfRevolution(String expression, double a, double b) throws IllegalArgumentException {
        DoubleUnaryOperator f = compile(expression);
        return 2 * Math.PI * simpson(x -> {
            double slope = DerivativeCalculator.derivative(f, x, 1e-6);
            return Math.abs(f.applyAsDouble(x)) * Math.sqrt(1 + slope * slope);
        }, a, b, DEFAULT_PARTITIONS);
    }

    /**
     * Calculate the volume of revolution around x-axis:  pi * integral of f(x)^2.
     */
    public static double volumeOfRevolution(String expression, double a, double b) throws IllegalArgumentException {
        DoubleUnaryOperator f = compile(expression);
        return Math.PI * simpson(x -> {
            double y = f.applyAsDouble(x);
            return y * y;
        }, a, b, DEFAULT_PARTITIONS);
    }

    private static DoubleUnaryOperator compile(String expression) {
        return ExpressionEvaluator.asFunction(expression);
    }
}
