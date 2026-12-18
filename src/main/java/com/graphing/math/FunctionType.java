package com.graphing.math;

/**
 * Enumeration of mathematical function types.
 * Used for categorization and specialized handling of different function types.
 */
public enum FunctionType {
    POLYNOMIAL("Polynomial"),
    TRIGONOMETRIC("Trigonometric"),
    EXPONENTIAL("Exponential"),
    LOGARITHMIC("Logarithmic"),
    ALGEBRAIC("Algebraic"),
    STEP("Step"),
    CUSTOM("Custom"),
    IMPLICIT("Implicit"),
    INEQUALITY("Inequality");
    
    private final String displayName;
    
    FunctionType(String displayName) {
        this.displayName = displayName;
    }
    
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Resolve a type from either its constant name ("ALGEBRAIC") or its display name
     * ("Algebraic"), falling back to {@code fallback} for null, empty or unknown input.
     *
     * <p>{@link #toString()} returns the display name while {@code valueOf} requires the
     * constant name, so a saved workspace could never be read back: every function threw
     * on load and was silently dropped or downgraded. Serialization now writes
     * {@link #name()} and reading accepts both spellings so existing files still load.</p>
     */
    public static FunctionType fromString(String value, FunctionType fallback) {
        if (value == null) return fallback;
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("UNKNOWN")) return fallback;
        for (FunctionType type : values()) {
            if (type.name().equalsIgnoreCase(trimmed) || type.displayName.equalsIgnoreCase(trimmed)) {
                return type;
            }
        }
        return fallback;
    }

    @Override
    public String toString() {
        return displayName;
    }
} 