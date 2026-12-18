package com.graphing.math;

import java.awt.Color;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import com.graphing.math.parser.Expression;
import com.graphing.math.parser.ExpressionEvaluator;

/**
 * Represents a mathematical function with expression, color, and type.
 *
 * <p>Three shapes are supported, decided at construction time:</p>
 * <ul>
 *   <li>explicit  {@code y = f(x)} - {@link #getParsedExpression()} is non-null</li>
 *   <li>implicit  {@code f(x,y) = g(x,y)} - left/right trees plus operator "="</li>
 *   <li>inequality {@code f(x,y) &lt; g(x,y)} - left/right trees plus a comparison operator</li>
 * </ul>
 *
 * <p>If the expression cannot be compiled, or references variables that will never be
 * bound (the classic "sinx" typo for "sin(x)"), the function is marked invalid and
 * {@link #getParseError()} explains why. Callers should reject invalid functions rather
 * than adding a curve that silently draws nothing.</p>
 */
public class Function {

    private static final Set<String> EXPLICIT_VARIABLES = Set.of("x");
    private static final Set<String> IMPLICIT_VARIABLES = Set.of("x", "y");
    /** Longest operators first so ">=" is not mistaken for ">" or "=". */
    private static final String[] RELATIONAL_OPERATORS = {">=", "<=", "=", ">", "<"};

    private static final AtomicInteger NAME_COUNTER = new AtomicInteger(1);

    private String expression;
    private Color color;
    private FunctionType type;
    private boolean visible;
    private String name;
    private Expression parsedExpression;
    // For implicit/inequality
    private Expression leftExpression;
    private Expression rightExpression;
    private String operator; // =, <, >, <=, >=
    private String parseError;

    public Function(String expression, Color color, FunctionType type) {
        this(expression, color, type, null);
    }

    public Function(String expression, Color color, FunctionType type, String name) {
        this.expression = expression == null ? "" : expression.trim();
        this.color = color;
        this.type = type;
        this.visible = true;
        this.name = (name == null || name.trim().isEmpty()) ? generateName() : name;
        parseForImplicitOrInequality();
    }

    private String generateName() {
        return "f" + NAME_COUNTER.getAndIncrement();
    }

    private void parseForImplicitOrInequality() {
        parsedExpression = null;
        leftExpression = null;
        rightExpression = null;
        operator = null;
        parseError = null;

        if (expression.isEmpty()) {
            parseError = "Expression is empty";
            return;
        }

        for (String op : RELATIONAL_OPERATORS) {
            int idx = expression.indexOf(op);
            if (idx > 0) {
                String left = expression.substring(0, idx).trim();
                String right = expression.substring(idx + op.length()).trim();
                if (left.isEmpty() || right.isEmpty()) {
                    parseError = "Both sides of '" + op + "' must be non-empty";
                    return;
                }
                try {
                    leftExpression = ExpressionEvaluator.compile(left);
                    rightExpression = ExpressionEvaluator.compile(right);
                } catch (Exception e) {
                    parseError = e.getMessage();
                    leftExpression = null;
                    rightExpression = null;
                    return;
                }
                operator = op;
                this.type = op.equals("=") ? FunctionType.IMPLICIT : FunctionType.INEQUALITY;

                Set<String> used = new TreeSet<>();
                leftExpression.collectVariables(used);
                rightExpression.collectVariables(used);
                parseError = describeUnknownVariables(used, IMPLICIT_VARIABLES);
                if (parseError != null) {
                    leftExpression = null;
                    rightExpression = null;
                }
                return;
            }
        }

        // Otherwise, treat as explicit y = f(x)
        try {
            parsedExpression = ExpressionEvaluator.compile(expression);
        } catch (Exception e) {
            parseError = e.getMessage();
            return;
        }

        Set<String> used = new TreeSet<>();
        parsedExpression.collectVariables(used);
        parseError = describeUnknownVariables(used, EXPLICIT_VARIABLES);
        if (parseError != null) {
            parsedExpression = null;
        }
    }

    /**
     * Returns null if every used variable is allowed, otherwise a message naming the
     * offenders. "sinx" is by far the most common cause, so it gets a targeted hint.
     */
    private static String describeUnknownVariables(Set<String> used, Set<String> allowed) {
        Set<String> unknown = new TreeSet<>(used);
        unknown.removeAll(allowed);
        if (unknown.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder("Unknown variable");
        sb.append(unknown.size() > 1 ? "s: " : ": ");
        sb.append(String.join(", ", unknown));
        for (String name : unknown) {
            for (String fn : ExpressionEvaluator.getSupportedFunctionNames()) {
                if (name.startsWith(fn) && name.length() > fn.length()) {
                    sb.append(". Did you mean ").append(fn).append('(')
                      .append(name.substring(fn.length())).append(")?");
                    return sb.toString();
                }
            }
        }
        sb.append(". Allowed: ").append(String.join(", ", new TreeSet<>(allowed)));
        return sb.toString();
    }

    /** True if this function compiled cleanly and can be evaluated. */
    public boolean isValid() {
        return parseError == null;
    }

    /** Human-readable reason this function could not be compiled, or null if it is valid. */
    public String getParseError() {
        return parseError;
    }

    /** True for implicit equations and inequalities, which are drawn as contours. */
    public boolean isRelational() {
        return operator != null;
    }

    public String getExpression() {
        return expression;
    }

    public void setExpression(String expression) {
        this.expression = expression == null ? "" : expression.trim();
        parseForImplicitOrInequality();
    }

    public Color getColor() {
        return color;
    }

    public void setColor(Color color) {
        this.color = color;
    }

    public FunctionType getType() {
        return type;
    }

    public void setType(FunctionType type) {
        this.type = type;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Expression getParsedExpression() {
        return parsedExpression;
    }

    public Expression getLeftExpression() { return leftExpression; }

    public Expression getRightExpression() { return rightExpression; }

    public String getOperator() { return operator; }

    @Override
    public String toString() {
        return name + ": " + expression;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Function function = (Function) obj;
        return expression.equals(function.expression)
                && java.util.Objects.equals(color, function.color)
                && type == function.type
                && java.util.Objects.equals(name, function.name);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(expression, color, type, name);
    }
}
