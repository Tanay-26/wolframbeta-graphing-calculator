package com.graphing.math.parser;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Recursive-descent parser turning plaintext maths into an {@link Expression} tree.
 *
 * <p>Grammar (lowest precedence first):</p>
 * <pre>
 *   expression := term      (('+' | '-') term)*
 *   term       := unary     (('*' | '/') unary)*
 *   unary      := '-' unary | power
 *   power      := primary   ('^' unary)?          // right-associative
 *   primary    := '(' expression ')'
 *               | NUMBER
 *               | NAME '(' expression (',' expression)? ')'
 *               | NAME                            // variable or named constant
 * </pre>
 *
 * <p>Unary minus binds looser than '^', so {@code -x^2} parses as {@code -(x^2)} and
 * {@code 2^3^2} parses as {@code 2^(3^2)}, matching standard mathematical convention.</p>
 *
 * <p>Instances hold cursor state and are not thread-safe; construct one per parse, or
 * use the shared cache in {@link ExpressionEvaluator#compile(String)}.</p>
 */
public class SimpleExpressionParser {

    /** Single-argument functions, longest name first so alternation matching is unambiguous. */
    private static final Map<String, FunctionNode.Kind> UNARY_FUNCTIONS = new LinkedHashMap<>();
    /** Two-argument functions. */
    private static final Map<String, BinaryFunctionNode.Kind> BINARY_FUNCTIONS = new LinkedHashMap<>();
    /** Named constants usable anywhere a number is valid. */
    private static final Map<String, Double> CONSTANTS = new LinkedHashMap<>();

    static {
        UNARY_FUNCTIONS.put("arcsin", FunctionNode.Kind.ASIN);
        UNARY_FUNCTIONS.put("arccos", FunctionNode.Kind.ACOS);
        UNARY_FUNCTIONS.put("arctan", FunctionNode.Kind.ATAN);
        UNARY_FUNCTIONS.put("cosec", FunctionNode.Kind.CSC);
        UNARY_FUNCTIONS.put("floor", FunctionNode.Kind.FLOOR);
        UNARY_FUNCTIONS.put("round", FunctionNode.Kind.ROUND);
        UNARY_FUNCTIONS.put("asin", FunctionNode.Kind.ASIN);
        UNARY_FUNCTIONS.put("acos", FunctionNode.Kind.ACOS);
        UNARY_FUNCTIONS.put("atan", FunctionNode.Kind.ATAN);
        UNARY_FUNCTIONS.put("sinh", FunctionNode.Kind.SINH);
        UNARY_FUNCTIONS.put("cosh", FunctionNode.Kind.COSH);
        UNARY_FUNCTIONS.put("tanh", FunctionNode.Kind.TANH);
        UNARY_FUNCTIONS.put("sqrt", FunctionNode.Kind.SQRT);
        UNARY_FUNCTIONS.put("cbrt", FunctionNode.Kind.CBRT);
        UNARY_FUNCTIONS.put("ceil", FunctionNode.Kind.CEIL);
        UNARY_FUNCTIONS.put("step", FunctionNode.Kind.STEP);
        UNARY_FUNCTIONS.put("sign", FunctionNode.Kind.SIGN);
        UNARY_FUNCTIONS.put("sin", FunctionNode.Kind.SIN);
        UNARY_FUNCTIONS.put("cos", FunctionNode.Kind.COS);
        UNARY_FUNCTIONS.put("tan", FunctionNode.Kind.TAN);
        UNARY_FUNCTIONS.put("cot", FunctionNode.Kind.COT);
        UNARY_FUNCTIONS.put("sec", FunctionNode.Kind.SEC);
        UNARY_FUNCTIONS.put("csc", FunctionNode.Kind.CSC);
        UNARY_FUNCTIONS.put("log", FunctionNode.Kind.LOG);
        UNARY_FUNCTIONS.put("exp", FunctionNode.Kind.EXP);
        UNARY_FUNCTIONS.put("abs", FunctionNode.Kind.ABS);
        UNARY_FUNCTIONS.put("ln", FunctionNode.Kind.LN);

        BINARY_FUNCTIONS.put("atan2", BinaryFunctionNode.Kind.ATAN2);
        BINARY_FUNCTIONS.put("pow", BinaryFunctionNode.Kind.POW);
        BINARY_FUNCTIONS.put("max", BinaryFunctionNode.Kind.MAX);
        BINARY_FUNCTIONS.put("min", BinaryFunctionNode.Kind.MIN);
        BINARY_FUNCTIONS.put("mod", BinaryFunctionNode.Kind.MOD);

        CONSTANTS.put("pi", Math.PI);
        CONSTANTS.put("tau", 2 * Math.PI);
        CONSTANTS.put("inf", Double.POSITIVE_INFINITY);
        CONSTANTS.put("e", Math.E);
    }

    /** Alternation of every function name, longest first, for the implicit-multiplication repair. */
    private static final String FUNCTION_NAME_ALTERNATION = buildFunctionAlternation();

    private String input;
    private int pos;
    private int length;

    /** Names of every function this parser understands (sorted, for help text). */
    public static List<String> getFunctionNames() {
        java.util.List<String> names = new java.util.ArrayList<>(UNARY_FUNCTIONS.keySet());
        names.addAll(BINARY_FUNCTIONS.keySet());
        Collections.sort(names);
        return names;
    }

    /** Names of every constant this parser understands. */
    public static List<String> getConstantNames() {
        java.util.List<String> names = new java.util.ArrayList<>(CONSTANTS.keySet());
        Collections.sort(names);
        return names;
    }

    private static String buildFunctionAlternation() {
        java.util.List<String> names = new java.util.ArrayList<>(UNARY_FUNCTIONS.keySet());
        names.addAll(BINARY_FUNCTIONS.keySet());
        // Longest first so "cos" cannot shadow "cosec" during alternation.
        names.sort((a, b) -> Integer.compare(b.length(), a.length()));
        return String.join("|", names);
    }

    /**
     * Normalise raw user input: strip whitespace, fold case, and map common
     * alternative operator spellings onto the canonical ASCII forms.
     */
    public static String normalize(String s) {
        if (s == null) return "";
        return s.replaceAll("\\s+", "")
                .toLowerCase()
                .replace("**", "^")
                .replace('×', '*')   // ×
                .replace('÷', '/')   // ÷
                .replace('−', '-')   // − (unicode minus)
                .replace('–', '-')   // – (en dash)
                .replace('—', '-');  // — (em dash)
    }

    public Expression parse(String s) {
        if (s == null || s.trim().isEmpty()) {
            throw new IllegalArgumentException("Expression is empty");
        }
        input = preprocess(normalize(s));
        pos = 0;
        length = input.length();
        if (length == 0) {
            throw new IllegalArgumentException("Expression is empty");
        }
        Expression expr = parseExpression();
        if (pos < length) {
            throw new IllegalArgumentException(
                    "Unexpected '" + peek() + "' at position " + pos + " in \"" + input + "\"");
        }
        return expr;
    }

    /** Rewrite |x| as abs(x), then insert explicit '*' for implicit multiplication. */
    private String preprocess(String s) {
        return insertImplicitMultiplication(rewriteAbsoluteValues(s));
    }

    /**
     * Rewrite |x| as abs(x).
     *
     * <p>'|' is its own closing delimiter, so nesting is inherently ambiguous: the first
     * closing '|' wins. Use abs(...) for nested absolute values.</p>
     */
    private String rewriteAbsoluteValues(String s) {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            if (s.charAt(i) == '|') {
                int close = s.indexOf('|', i + 1);
                if (close < 0) {
                    throw new IllegalArgumentException("Unmatched '|' in expression");
                }
                String inside = s.substring(i + 1, close);
                if (inside.isEmpty()) {
                    throw new IllegalArgumentException("Empty absolute value '||'");
                }
                sb.append("abs(").append(rewriteAbsoluteValues(inside)).append(")");
                i = close + 1;
            } else {
                sb.append(s.charAt(i));
                i++;
            }
        }
        return sb.toString();
    }

    /** Applied exactly once, over the whole (already abs-rewritten) string. */
    private String insertImplicitMultiplication(String s) {
        // number followed by a name or '(' :  2x, 2sin(x), 2(x+1)
        // The negative lookahead protects scientific notation, so 1e-5 is one number
        // while 2e is 2*e.
        s = s.replaceAll("(\\d)(?![eE][+-]?\\d)([a-zA-Z(])", "$1*$2");
        // name/number/')' followed by '(' :  x(x+1), )(
        s = s.replaceAll("([a-zA-Z0-9)])(\\()", "$1*$2");
        // ...which also split "sin(" into "sin*(" - put the known function names back together
        s = s.replaceAll("(?<![a-zA-Z0-9])(" + FUNCTION_NAME_ALTERNATION + ")\\*\\(", "$1(");
        // ')' followed by a name or number :  (x+1)2, (x+1)x
        s = s.replaceAll("(\\))([a-zA-Z0-9])", "$1*$2");
        return s;
    }

    /** Lowest precedence: '+' and '-'. */
    private Expression parseExpression() {
        Expression left = parseTerm();
        while (true) {
            if (match('+')) {
                left = new BinaryOperation(BinaryOperation.Operator.ADD, left, parseTerm());
            } else if (match('-')) {
                left = new BinaryOperation(BinaryOperation.Operator.SUBTRACT, left, parseTerm());
            } else {
                break;
            }
        }
        return left;
    }

    /** Next: '*' and '/'. */
    private Expression parseTerm() {
        Expression left = parseUnary();
        while (true) {
            if (match('*')) {
                left = new BinaryOperation(BinaryOperation.Operator.MULTIPLY, left, parseUnary());
            } else if (match('/')) {
                left = new BinaryOperation(BinaryOperation.Operator.DIVIDE, left, parseUnary());
            } else {
                break;
            }
        }
        return left;
    }

    /** Prefix '-'. Binds looser than '^', so -x^2 == -(x^2). */
    private Expression parseUnary() {
        if (match('-')) {
            return new UnaryOperation(UnaryOperation.Operator.NEGATE, parseUnary());
        }
        if (match('+')) {          // tolerate a redundant leading '+'
            return parseUnary();
        }
        return parsePower();
    }

    /** '^', right-associative; the exponent may itself be unary (2^-3). */
    private Expression parsePower() {
        Expression base = parsePrimary();
        if (match('^')) {
            return new BinaryOperation(BinaryOperation.Operator.POWER, base, parseUnary());
        }
        return base;
    }

    /** Parentheses, numbers, function calls, constants, variables. */
    private Expression parsePrimary() {
        if (match('(')) {
            Expression expr = parseExpression();
            expect(')', "Expected ')'");
            return expr;
        }
        if (isDigit(peek()) || peek() == '.') {
            return new Constant(parseNumber());
        }
        if (isLetter(peek())) {
            String name = parseName();

            if (peek() == '(') {
                BinaryFunctionNode.Kind binaryKind = BINARY_FUNCTIONS.get(name);
                if (binaryKind != null) {
                    match('(');
                    Expression a = parseExpression();
                    expect(',', "Function '" + name + "' expects two arguments separated by ','");
                    Expression b = parseExpression();
                    expect(')', "Expected ')' after arguments of '" + name + "'");
                    return new BinaryFunctionNode(binaryKind, a, b);
                }
                FunctionNode.Kind unaryKind = UNARY_FUNCTIONS.get(name);
                if (unaryKind != null) {
                    match('(');
                    Expression arg = parseExpression();
                    expect(')', "Expected ')' after argument of '" + name + "'");
                    return new FunctionNode(unaryKind, arg);
                }
                throw new IllegalArgumentException("Unknown function: " + name
                        + ". Supported: " + String.join(", ", getFunctionNames()));
            }

            Double constant = CONSTANTS.get(name);
            if (constant != null) {
                return new Constant(constant);
            }
            if (UNARY_FUNCTIONS.containsKey(name) || BINARY_FUNCTIONS.containsKey(name)) {
                throw new IllegalArgumentException(
                        "'" + name + "' is a function and needs parentheses, e.g. " + name + "(x)");
            }
            return new Variable(name);
        }
        if (pos >= length) {
            throw new IllegalArgumentException("Unexpected end of expression");
        }
        throw new IllegalArgumentException("Unexpected '" + peek() + "' at position " + pos);
    }

    private void expect(char c, String message) {
        if (!match(c)) {
            throw new IllegalArgumentException(message
                    + " (found " + (pos < length ? "'" + peek() + "'" : "end of input")
                    + " at position " + pos + ")");
        }
    }

    private char peek() {
        return pos < length ? input.charAt(pos) : '\0';
    }

    private boolean match(char c) {
        if (peek() == c) { pos++; return true; }
        return false;
    }

    private boolean isDigit(char c) { return c >= '0' && c <= '9'; }

    private boolean isLetter(char c) { return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'); }

    private double parseNumber() {
        int start = pos;
        while (isDigit(peek())) pos++;
        if (peek() == '.') {
            pos++;
            while (isDigit(peek())) pos++;
        }
        // scientific notation: 1e-5, 2.5E3
        if (peek() == 'e' || peek() == 'E') {
            int save = pos;
            pos++;
            if (peek() == '+' || peek() == '-') pos++;
            if (isDigit(peek())) {
                while (isDigit(peek())) pos++;
            } else {
                pos = save;   // not an exponent, e.g. "2e" meaning 2*e
            }
        }
        String text = input.substring(start, pos);
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Malformed number: " + text);
        }
    }

    private String parseName() {
        int start = pos;
        while (isLetter(peek()) || isDigit(peek())) pos++;
        return input.substring(start, pos);
    }
}
