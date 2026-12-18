package com.graphing.math.calculus;

import com.graphing.math.Point2D;
import com.graphing.math.parser.ExpressionEvaluator;
import com.graphing.utils.MathUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Computes derivatives numerically using central finite differences.
 *
 * <p>Step sizes are chosen to balance truncation error against floating-point
 * cancellation. For a central first difference the error terms are O(h^2) and
 * O(eps/h), which balance near eps^(1/3); for a second difference they are O(h^2)
 * and O(eps/h^2), which balance near eps^(1/4). Using one tiny step for both (the
 * previous behaviour, h = 1e-8) made second derivatives numerically meaningless:
 * dividing by h^2 = 1e-16 amplified rounding noise to the same order as the answer,
 * which is what made Newton-based extrema and inflection points unreliable.</p>
 */
public class DerivativeCalculator {

    /** ~eps^(1/3); optimal for a central first difference. */
    private static final double FIRST_H = 6e-6;
    /** ~eps^(1/4); optimal for a central second difference. */
    private static final double SECOND_H = 1e-4;

    /** Scale the step with the magnitude of x so large arguments keep their precision. */
    private static double stepFor(double x, double baseH) {
        double magnitude = Math.abs(x);
        return magnitude > 1.0 ? baseH * magnitude : baseH;
    }

    /**
     * Calculate the derivative of a function at a given point using central difference
     */
    public static double derivative(String expression, double x) throws IllegalArgumentException {
        return derivative(expression, x, stepFor(x, FIRST_H));
    }

    /**
     * Calculate the derivative using central difference with custom step size
     */
    public static double derivative(String expression, double x, double h) throws IllegalArgumentException {
        try {
            return derivative(ExpressionEvaluator.asFunction(expression), x, h);
        } catch (Exception e) {
            throw new IllegalArgumentException("Error calculating derivative: " + e.getMessage(), e);
        }
    }

    /** Central first difference of an arbitrary single-variable function. */
    public static double derivative(DoubleUnaryOperator f, double x, double h) {
        return (f.applyAsDouble(x + h) - f.applyAsDouble(x - h)) / (2 * h);
    }

    /**
     * Calculate the derivative function over a range
     */
    public static List<Point2D> derivativeFunction(String expression, double startX, double endX, int points) {
        List<Point2D> derivativePoints = new ArrayList<>();
        if (points < 2) return derivativePoints;

        DoubleUnaryOperator f = ExpressionEvaluator.asFunction(expression);
        double step = (endX - startX) / (points - 1);

        for (int i = 0; i < points; i++) {
            double x = startX + i * step;
            try {
                double derivative = derivative(f, x, stepFor(x, FIRST_H));
                if (MathUtils.isFinite(derivative)) {
                    derivativePoints.add(new Point2D(x, derivative));
                }
            } catch (Exception e) {
                // Skip points where derivative cannot be calculated
            }
        }

        return derivativePoints;
    }

    /**
     * Calculate the second derivative at a point
     */
    public static double secondDerivative(String expression, double x) throws IllegalArgumentException {
        return secondDerivative(expression, x, stepFor(x, SECOND_H));
    }

    /**
     * Calculate the second derivative using central difference
     */
    public static double secondDerivative(String expression, double x, double h) throws IllegalArgumentException {
        try {
            return secondDerivative(ExpressionEvaluator.asFunction(expression), x, h);
        } catch (Exception e) {
            throw new IllegalArgumentException("Error calculating second derivative: " + e.getMessage(), e);
        }
    }

    /** Central second difference of an arbitrary single-variable function. */
    public static double secondDerivative(DoubleUnaryOperator f, double x, double h) {
        double fPlusH = f.applyAsDouble(x + h);
        double fMinusH = f.applyAsDouble(x - h);
        double fX = f.applyAsDouble(x);
        return (fPlusH - 2 * fX + fMinusH) / (h * h);
    }

    /**
     * Check if a function is differentiable at a point
     */
    public static boolean isDifferentiable(String expression, double x) {
        try {
            return MathUtils.isFinite(derivative(expression, x));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Find points where the function is not differentiable
     */
    public static List<Double> findNonDifferentiablePoints(String expression, double startX, double endX, int points) {
        List<Double> nonDifferentiablePoints = new ArrayList<>();
        if (points < 2) return nonDifferentiablePoints;
        double step = (endX - startX) / (points - 1);

        for (int i = 0; i < points; i++) {
            double x = startX + i * step;
            if (!isDifferentiable(expression, x)) {
                nonDifferentiablePoints.add(x);
            }
        }

        return nonDifferentiablePoints;
    }

    /**
     * Calculate the slope of the tangent line at a point
     */
    public static double slopeAtPoint(String expression, double x) throws IllegalArgumentException {
        return derivative(expression, x);
    }

    /**
     * Calculate the equation of the tangent line at a point
     */
    public static String tangentLineEquation(String expression, double x) throws IllegalArgumentException {
        try {
            double y = ExpressionEvaluator.evaluate(expression, x);
            double slope = derivative(expression, x);
            double b = y - slope * x;

            if (MathUtils.approximatelyEqual(b, 0)) {
                return String.format("y = %.4f * x", slope);
            } else if (b > 0) {
                return String.format("y = %.4f * x + %.4f", slope, b);
            } else {
                return String.format("y = %.4f * x - %.4f", slope, Math.abs(b));
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Error calculating tangent line: " + e.getMessage(), e);
        }
    }

    /**
     * Calculates the normal line slope at a point.
     */
    public static double normalSlope(String expression, double x) {
        double derivative = derivative(expression, x);
        if (MathUtils.isZero(derivative)) {
            return Double.POSITIVE_INFINITY; // Vertical line
        }
        return -1.0 / derivative;
    }

}
