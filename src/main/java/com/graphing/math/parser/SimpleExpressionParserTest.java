package com.graphing.math.parser;

import java.util.*;

/**
 * Parser regression tests. Run with:
 * <pre>java -cp out:lib/flatlaf-3.6.jar com.graphing.math.parser.SimpleExpressionParserTest</pre>
 */
public class SimpleExpressionParserTest {

    private static int passed = 0;
    private static final List<String> failures = new ArrayList<>();

    public static void main(String[] args) {
        SimpleExpressionParser parser = new SimpleExpressionParser();
        Map<String, Double> vars = new HashMap<>();
        vars.put("x", 2.0);
        vars.put("y", 3.0);

        // literals and variables
        check("5", 5.0, parser, vars);
        check("-3", -3.0, parser, vars);
        check("x", 2.0, parser, vars);
        check("y", 3.0, parser, vars);

        // arithmetic
        check("2+3", 5.0, parser, vars);
        check("2-3", -1.0, parser, vars);
        check("2*3", 6.0, parser, vars);
        check("2/3", 2.0 / 3.0, parser, vars);
        check("2^3", 8.0, parser, vars);

        // grouping and precedence
        check("2*(3+2)", 10.0, parser, vars);
        check("2+3*2", 8.0, parser, vars);
        check("(2+3)*2", 10.0, parser, vars);
        check("-(2+3)", -5.0, parser, vars);
        check("2*x+3", 7.0, parser, vars);
        check("2*x+y*2", 10.0, parser, vars);
        check("2*(x+(y*2)) + 3", 19.0, parser, vars);
        check("(2+3*2)^2", Math.pow(8, 2), parser, vars);
        check("--5", 5.0, parser, vars);
        check("2-3-4", -5.0, parser, vars);      // '-' is left-associative
        check("8/4/2", 1.0, parser, vars);       // '/' is left-associative

        // '^' is right-associative and binds tighter than unary minus
        check("2^3^2", 512.0, parser, vars);
        check("-x^2", -4.0, parser, vars);
        check("(-x)^2", 4.0, parser, vars);
        check("2^-3", 0.125, parser, vars);

        // unbound variables are an error, not a silent zero
        expectFailure("z+1", parser, vars);

        // built-in functions
        check("sin(x)", Math.sin(2.0), parser, vars);
        check("cos(x)", Math.cos(2.0), parser, vars);
        check("tan(x)", Math.tan(2.0), parser, vars);
        check("log(y)", Math.log10(3.0), parser, vars);
        check("ln(x)", Math.log(2.0), parser, vars);
        check("sqrt(y)", Math.sqrt(3.0), parser, vars);
        check("exp(x)", Math.exp(2.0), parser, vars);
        check("abs(-x)", 2.0, parser, vars);
        check("floor(2.7)", 2.0, parser, vars);
        check("ceil(2.1)", 3.0, parser, vars);
        check("round(2.5)", 3.0, parser, vars);
        check("asin(0.5)", Math.asin(0.5), parser, vars);
        check("acos(0.5)", Math.acos(0.5), parser, vars);
        check("atan(1)", Math.atan(1), parser, vars);
        check("sinh(1)", Math.sinh(1), parser, vars);
        check("cosh(1)", Math.cosh(1), parser, vars);
        check("tanh(1)", Math.tanh(1), parser, vars);
        check("cot(1)", 1 / Math.tan(1), parser, vars);
        check("sec(1)", 1 / Math.cos(1), parser, vars);
        check("csc(1)", 1 / Math.sin(1), parser, vars);
        check("cosec(1)", 1 / Math.sin(1), parser, vars);
        check("sin(x+y)", Math.sin(5.0), parser, vars);
        check("log(x*y+1)", Math.log10(7.0), parser, vars);

        // two-argument functions
        check("pow(2,10)", 1024.0, parser, vars);
        check("max(3,7)", 7.0, parser, vars);
        check("min(3,7)", 3.0, parser, vars);
        expectFailure("pow(2)", parser, vars);

        // constants
        check("pi", Math.PI, parser, vars);
        check("e", Math.E, parser, vars);
        check("2pi", 2 * Math.PI, parser, vars);
        check("e^2", Math.E * Math.E, parser, vars);

        // implicit multiplication
        check("2x", 4.0, parser, vars);
        check("2(x+2)", 8.0, parser, vars);
        check("x(x+3)", 10.0, parser, vars);
        check("(x+2)2", 8.0, parser, vars);
        check("(x+2)x", 8.0, parser, vars);      // was asserted as 10.0; (2+2)*2 is 8
        check("x^2+2x+1", 9.0, parser, vars);
        check("x^3", 8.0, parser, vars);
        check("3x^2", 12.0, parser, vars);

        // absolute value
        check("|x|", 2.0, parser, vars);
        check("|x+y|", 5.0, parser, vars);
        check("2|x|", 4.0, parser, vars);

        // scientific notation must survive implicit multiplication
        check("1e-5", 1e-5, parser, vars);
        check("3e5", 300000.0, parser, vars);
        check("2e", 2 * Math.E, parser, vars);

        // normalisation
        check("SIN(X)", Math.sin(2.0), parser, vars);
        check(" x  +  1 ", 3.0, parser, vars);
        check("2**3", 8.0, parser, vars);

        // poles evaluate to NaN so renderers can break the curve
        checkNaN("1/0", parser, vars);
        checkNaN("cot(0)", parser, vars);

        // malformed input must be rejected
        expectFailure("sinx", parser, vars);      // the classic sin(x) typo
        expectFailure("sni(x)", parser, vars);
        expectFailure("2+", parser, vars);
        expectFailure("(2+3", parser, vars);
        expectFailure("2)", parser, vars);
        expectFailure("", parser, vars);
        expectFailure("|x", parser, vars);
        expectFailure("sin", parser, vars);

        report();
    }

    private static void check(String expression, double expected,
                              SimpleExpressionParser parser, Map<String, Double> vars) {
        try {
            double actual = parser.parse(expression).evaluate(vars);
            if (Math.abs(expected - actual) > 1e-9) {
                failures.add(expression + ": expected " + expected + " but got " + actual);
            } else {
                passed++;
            }
        } catch (Exception e) {
            failures.add(expression + ": expected " + expected + " but threw " + e.getMessage());
        }
    }

    private static void checkNaN(String expression,
                                 SimpleExpressionParser parser, Map<String, Double> vars) {
        try {
            double actual = parser.parse(expression).evaluate(vars);
            if (Double.isNaN(actual)) {
                passed++;
            } else {
                failures.add(expression + ": expected NaN but got " + actual);
            }
        } catch (Exception e) {
            failures.add(expression + ": expected NaN but threw " + e.getMessage());
        }
    }

    private static void expectFailure(String expression,
                                      SimpleExpressionParser parser, Map<String, Double> vars) {
        try {
            parser.parse(expression).evaluate(vars);
            failures.add(expression + ": expected an error but it was accepted");
        } catch (Exception expected) {
            passed++;
        }
    }

    private static void report() {
        if (failures.isEmpty()) {
            System.out.println("All " + passed + " parser tests passed.");
            return;
        }
        System.out.println(passed + " passed, " + failures.size() + " FAILED:");
        for (String failure : failures) {
            System.out.println("  " + failure);
        }
        System.exit(1);
    }
}
