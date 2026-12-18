package com.graphing.math.parser;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Facade for turning expression strings into numbers.
 *
 * <p>This used to be a second, independent shunting-yard engine that disagreed with the
 * {@link Expression} tree used for plotting (it silently dropped implicit multiplication,
 * rejected unary minus, and had no absolute value). It now compiles to the same tree, so
 * a curve and its derivative, integral, extrema and intersections all describe the same
 * function.</p>
 *
 * <p>Compiled trees are cached by source string. Solvers call this thousands of times per
 * operation (Simpson's rule alone is 1001 evaluations), so re-parsing per sample was also
 * the dominant cost of every analysis feature.</p>
 */
public class ExpressionEvaluator {

    /** Prefix marking an expression whose derivative should be taken numerically. */
    public static final String DERIVATIVE_PREFIX = "DERIVATIVE_OF:";

    private static final int MAX_CACHE_ENTRIES = 512;
    private static final Map<String, CacheEntry> CACHE = new ConcurrentHashMap<>();

    private ExpressionEvaluator() { }

    /** Either a compiled tree or the failure produced when compiling it. */
    private static final class CacheEntry {
        final Expression expression;
        final String error;

        CacheEntry(Expression expression, String error) {
            this.expression = expression;
            this.error = error;
        }
    }

    /**
     * Compile an expression to a reusable tree, honouring the {@value #DERIVATIVE_PREFIX}
     * sentinel. Results (including failures) are cached by source string.
     *
     * @throws IllegalArgumentException if the expression cannot be parsed
     */
    public static Expression compile(String expression) {
        if (expression == null) {
            throw new IllegalArgumentException("Expression is null");
        }
        CacheEntry entry = CACHE.get(expression);
        if (entry == null) {
            entry = build(expression);
            if (CACHE.size() >= MAX_CACHE_ENTRIES) {
                CACHE.clear();
            }
            CACHE.put(expression, entry);
        }
        if (entry.expression == null) {
            throw new IllegalArgumentException(entry.error);
        }
        return entry.expression;
    }

    private static CacheEntry build(String expression) {
        try {
            String trimmed = expression.trim();
            if (trimmed.startsWith(DERIVATIVE_PREFIX)) {
                String base = trimmed.substring(DERIVATIVE_PREFIX.length());
                Expression baseTree = new SimpleExpressionParser().parse(base);
                return new CacheEntry(new NumericDerivative(baseTree, "x"), null);
            }
            return new CacheEntry(new SimpleExpressionParser().parse(trimmed), null);
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.toString() : e.getMessage();
            return new CacheEntry(null, "Invalid expression \"" + expression + "\": " + message);
        }
    }

    /** True if the expression compiles and references no variable outside {@code allowed}. */
    public static boolean isValid(String expression, Set<String> allowed) {
        try {
            Set<String> used = new TreeSet<>();
            compile(expression).collectVariables(used);
            return allowed.containsAll(used);
        } catch (Exception e) {
            return false;
        }
    }

    /** Every variable name referenced by an expression, or an empty set if it will not compile. */
    public static Set<String> variablesOf(String expression) {
        Set<String> used = new TreeSet<>();
        try {
            compile(expression).collectVariables(used);
        } catch (Exception ignored) {
            // caller treats "does not compile" as "no variables"
        }
        return used;
    }

    /**
     * Evaluate an expression at a given x.
     *
     * @throws IllegalArgumentException if the expression cannot be parsed or references
     *         a variable other than x
     */
    public static double evaluate(String expression, double x) throws IllegalArgumentException {
        return compile(expression).evaluate(Collections.singletonMap("x", x));
    }

    /** Evaluate an expression against arbitrary variable bindings (used for implicit curves). */
    public static double evaluate(String expression, Map<String, Double> variables) {
        return compile(expression).evaluate(variables);
    }

    /** Evaluate at a point in the plane, binding both x and y. */
    public static double evaluate(String expression, double x, double y) {
        Map<String, Double> vars = new HashMap<>(4);
        vars.put("x", x);
        vars.put("y", y);
        return compile(expression).evaluate(vars);
    }

    /**
     * Compile an expression into a plain x -&gt; y function.
     *
     * <p>Solvers should use this once and then sample the result, rather than calling
     * {@link #evaluate(String, double)} in a loop.</p>
     */
    public static java.util.function.DoubleUnaryOperator asFunction(String expression) {
        Expression tree = compile(expression);
        return x -> tree.evaluate(Collections.singletonMap("x", x));
    }

    /** Sorted names of every supported function. */
    public static List<String> getSupportedFunctionNames() {
        return SimpleExpressionParser.getFunctionNames();
    }

    /** Sorted names of every supported constant. */
    public static List<String> getSupportedConstantNames() {
        return SimpleExpressionParser.getConstantNames();
    }

    /** Drop every cached tree. Exposed for tests. */
    public static void clearCache() {
        CACHE.clear();
    }
}
