package com.graphing.math.parser;

import com.graphing.utils.MathUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Interpreter pattern: every node of a parsed expression tree implements this.
 *
 * <p>The evaluation context is a name->value map rather than a bare double, which is what
 * lets the same tree serve single-variable plots (x), implicit curves and inequalities
 * (x and y), and lets callers discover which variables a tree actually references.</p>
 */
public interface Expression {

    /** Evaluate this node against the supplied variable bindings. */
    double evaluate(Map<String, Double> variables);

    /**
     * Add every variable name referenced anywhere in this subtree to {@code out}.
     * Used to reject expressions like "sinx" (a typo for "sin(x)") that parse
     * cleanly but reference variables no caller will ever bind.
     */
    default void collectVariables(Set<String> out) { }
}

/** A literal numeric value. */
class Constant implements Expression {
    private final double value;

    public Constant(double value) { this.value = value; }

    public double evaluate(Map<String, Double> variables) { return value; }
}

/** A named variable, resolved from the evaluation context. */
class Variable implements Expression {
    private final String name;

    public Variable(String name) { this.name = name; }

    public double evaluate(Map<String, Double> variables) {
        Double value = variables.get(name);
        if (value == null) {
            throw new IllegalArgumentException("Variable '" + name + "' not provided");
        }
        return value;
    }

    public void collectVariables(Set<String> out) { out.add(name); }
}

/** Arithmetic on two operands. */
class BinaryOperation implements Expression {
    public enum Operator { ADD, SUBTRACT, MULTIPLY, DIVIDE, POWER }

    private final Operator op;
    private final Expression left, right;

    public BinaryOperation(Operator op, Expression left, Expression right) {
        this.op = op; this.left = left; this.right = right;
    }

    public double evaluate(Map<String, Double> variables) {
        double l = left.evaluate(variables);
        double r = right.evaluate(variables);
        switch (op) {
            case ADD: return l + r;
            case SUBTRACT: return l - r;
            case MULTIPLY: return l * r;
            // NaN rather than +/-Infinity so renderers break the polyline at a pole
            // instead of drawing a spike to the edge of the viewport.
            case DIVIDE: return MathUtils.isZero(r) ? Double.NaN : l / r;
            case POWER: return Math.pow(l, r);
            default: throw new IllegalStateException("Unknown operator");
        }
    }

    public void collectVariables(Set<String> out) {
        left.collectVariables(out);
        right.collectVariables(out);
    }
}

/** Prefix negation. */
class UnaryOperation implements Expression {
    public enum Operator { NEGATE }

    private final Operator op;
    private final Expression expr;

    public UnaryOperation(Operator op, Expression expr) {
        this.op = op; this.expr = expr;
    }

    public double evaluate(Map<String, Double> variables) {
        double v = expr.evaluate(variables);
        switch (op) {
            case NEGATE: return -v;
            default: throw new IllegalStateException("Unknown unary operator");
        }
    }

    public void collectVariables(Set<String> out) { expr.collectVariables(out); }
}

/** A single-argument built-in function call. */
class FunctionNode implements Expression {
    public enum Kind {
        SIN, COS, TAN,
        ASIN, ACOS, ATAN,
        SINH, COSH, TANH,
        COT, SEC, CSC,
        LOG, LN, SQRT, EXP,
        ABS, FLOOR, CEIL, ROUND, STEP,
        SIGN, CBRT
    }

    private final Kind kind;
    private final Expression argument;

    public FunctionNode(Kind kind, Expression argument) {
        this.kind = kind;
        this.argument = argument;
    }

    public double evaluate(Map<String, Double> variables) {
        double arg = argument.evaluate(variables);
        switch (kind) {
            case SIN: return Math.sin(arg);
            case COS: return Math.cos(arg);
            case TAN: return Math.tan(arg);
            case ASIN: return Math.asin(arg);
            case ACOS: return Math.acos(arg);
            case ATAN: return Math.atan(arg);
            case SINH: return Math.sinh(arg);
            case COSH: return Math.cosh(arg);
            case TANH: return Math.tanh(arg);
            case COT: return reciprocal(Math.tan(arg));
            case SEC: return reciprocal(Math.cos(arg));
            case CSC: return reciprocal(Math.sin(arg));
            case LOG: return Math.log10(arg);
            case LN: return Math.log(arg);
            case SQRT: return Math.sqrt(arg);
            case EXP: return Math.exp(arg);
            case ABS: return Math.abs(arg);
            case FLOOR: return Math.floor(arg);
            case CEIL: return Math.ceil(arg);
            case ROUND: return Math.round(arg);
            case STEP: return Math.ceil(arg);
            case SIGN: return Math.signum(arg);
            case CBRT: return Math.cbrt(arg);
            default: throw new IllegalStateException("Unknown function");
        }
    }

    /** Reciprocal that yields NaN at poles so curves break instead of spiking. */
    private static double reciprocal(double v) {
        return MathUtils.isZero(v) ? Double.NaN : 1.0 / v;
    }

    public void collectVariables(Set<String> out) { argument.collectVariables(out); }
}

/** A two-argument built-in function call, e.g. pow(x, 2) or max(x, 0). */
class BinaryFunctionNode implements Expression {
    public enum Kind { POW, MAX, MIN, ATAN2, MOD }

    private final Kind kind;
    private final Expression first, second;

    public BinaryFunctionNode(Kind kind, Expression first, Expression second) {
        this.kind = kind; this.first = first; this.second = second;
    }

    public double evaluate(Map<String, Double> variables) {
        double a = first.evaluate(variables);
        double b = second.evaluate(variables);
        switch (kind) {
            case POW: return Math.pow(a, b);
            case MAX: return Math.max(a, b);
            case MIN: return Math.min(a, b);
            case ATAN2: return Math.atan2(a, b);
            case MOD: return MathUtils.isZero(b) ? Double.NaN : a % b;
            default: throw new IllegalStateException("Unknown binary function");
        }
    }

    public void collectVariables(Set<String> out) {
        first.collectVariables(out);
        second.collectVariables(out);
    }
}

/**
 * Numerical derivative of a subtree with respect to one variable, using a central
 * difference. Backs the "DERIVATIVE_OF:" expressions produced for non-polynomials,
 * so derivative curves evaluate through the same tree as everything else.
 */
class NumericDerivative implements Expression {
    private static final double H = 1e-5;

    private final Expression base;
    private final String variable;

    public NumericDerivative(Expression base, String variable) {
        this.base = base;
        this.variable = variable;
    }

    public double evaluate(Map<String, Double> variables) {
        Double centre = variables.get(variable);
        if (centre == null) {
            throw new IllegalArgumentException("Variable '" + variable + "' not provided");
        }
        Map<String, Double> shifted = new HashMap<>(variables);
        shifted.put(variable, centre + H);
        double forward = base.evaluate(shifted);
        shifted.put(variable, centre - H);
        double backward = base.evaluate(shifted);
        return (forward - backward) / (2 * H);
    }

    public void collectVariables(Set<String> out) { base.collectVariables(out); }
}
