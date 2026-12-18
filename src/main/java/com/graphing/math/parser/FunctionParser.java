package com.graphing.math.parser;

import com.graphing.math.Function;
import com.graphing.math.FunctionType;
import com.graphing.utils.ColorManager;
import java.awt.Color;
import java.util.regex.Pattern;

/**
 * Parses string input into Function objects
 */
public class FunctionParser {
    
    private static final Pattern POLYNOMIAL_PATTERN = Pattern.compile(
        "^[\\d\\s\\+\\-\\*\\^x\\(\\)]+$"
    );
    
    private static final Pattern TRIGONOMETRIC_PATTERN = Pattern.compile(
        ".*(sin|cos|tan|asin|acos|atan|sinh|cosh|tanh).*"
    );
    
    private static final Pattern EXPONENTIAL_PATTERN = Pattern.compile(
        ".*(exp|e\\^).*"
    );
    
    private static final Pattern LOGARITHMIC_PATTERN = Pattern.compile(
        ".*(log|ln).*"
    );
    
    private static final Pattern STEP_PATTERN = Pattern.compile(
        ".*(floor|ceil|round).*"
    );
    
    private final ColorManager colorManager;
    
    public FunctionParser() {
        this.colorManager = new ColorManager();
    }
    
    /**
     * Parse a string expression into a Function object
     */
    public Function parse(String expression) throws IllegalArgumentException {
        if (expression == null || expression.trim().isEmpty()) {
            throw new IllegalArgumentException("Expression cannot be null or empty");
        }
        
        String cleanedExpression = cleanExpression(expression);
        FunctionType type = determineFunctionType(cleanedExpression);
        Color color = colorManager.getNextColor();
        
        return new Function(cleanedExpression, color, type);
    }
    
    /**
     * Parse a string expression with custom name
     */
    public Function parse(String expression, String name) throws IllegalArgumentException {
        if (expression == null || expression.trim().isEmpty()) {
            throw new IllegalArgumentException("Expression cannot be null or empty");
        }
        
        String cleanedExpression = cleanExpression(expression);
        FunctionType type = determineFunctionType(cleanedExpression);
        Color color = colorManager.getNextColor();
        
        return new Function(cleanedExpression, color, type, name);
    }
    
    /**
     * Clean the expression by removing extra whitespace and standardizing format
     */
    private String cleanExpression(String expression) {
        return expression.trim()
                        .replaceAll("\\s+", "")
                        .replace("**", "^")
                        .replace("×", "*")
                        .replace("÷", "/");
    }
    
    /**
     * Determine the function type based on the expression content
     */
    public FunctionType determineFunctionType(String expression) {
        String lowerExpression = expression.toLowerCase();
        
        if (TRIGONOMETRIC_PATTERN.matcher(lowerExpression).matches()) {
            return FunctionType.TRIGONOMETRIC;
        } else if (EXPONENTIAL_PATTERN.matcher(lowerExpression).matches()) {
            return FunctionType.EXPONENTIAL;
        } else if (LOGARITHMIC_PATTERN.matcher(lowerExpression).matches()) {
            return FunctionType.LOGARITHMIC;
        } else if (STEP_PATTERN.matcher(lowerExpression).matches()) {
            return FunctionType.STEP;
        } else if (POLYNOMIAL_PATTERN.matcher(lowerExpression).matches()) {
            return FunctionType.POLYNOMIAL;
        } else {
            return FunctionType.CUSTOM;
        }
    }
    
    /**
     * Validate if an expression is syntactically correct
     */
    public boolean isValidExpression(String expression) {
        // Structural check: compiles, and mentions no variable other than x.
        // Sampling at a few points wrongly rejected functions that are simply
        // undefined there, such as ln(x) at x = -1 and x = 0.
        return ExpressionEvaluator.isValid(expression, java.util.Set.of("x"));
    }
    
    /**
     * Get a list of supported mathematical functions
     */
    public static String[] getSupportedFunctions() {
        // Derived from the parser so this list cannot drift out of date.
        java.util.List<String> names = ExpressionEvaluator.getSupportedFunctionNames();
        String[] result = new String[names.size()];
        for (int i = 0; i < names.size(); i++) {
            result[i] = names.get(i) + "(x)";
        }
        return result;
    }
    
    /**
     * Get examples of valid expressions
     */
    public static String[] getExpressionExamples() {
        return new String[] {
            "x^2 + 2*x + 1",
            "sin(x)",
            "cos(x) * exp(-x)",
            "log(x) / sqrt(x)",
            "abs(x - 3)",
            "x^3 - 6*x^2 + 11*x - 6"
        };
    }
} 