package com.graphing;

import com.graphing.graph.GraphSettings;
import com.graphing.graph.Viewport;
import com.graphing.io.SVGExporter;
import com.graphing.math.Function;
import com.graphing.math.FunctionType;
import com.graphing.math.Point2D;
import com.graphing.math.analysis.FunctionAnalyzer;
import com.graphing.math.analysis.IntersectionFinder;
import com.graphing.math.calculus.CriticalPointFinder;
import com.graphing.math.calculus.DerivativeCalculator;
import com.graphing.math.calculus.IntegralCalculator;
import com.graphing.math.parser.ExpressionEvaluator;

import java.awt.Color;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * End-to-end regression suite covering the maths engine, the solvers, the viewport
 * transform and SVG export. Headless: it never opens a window.
 *
 * <pre>java -cp out:lib/flatlaf-3.6.jar com.graphing.SelfTest</pre>
 */
public class SelfTest {

    private static int passed = 0;
    private static final List<String> failures = new ArrayList<>();
    private static String section = "";

    public static void main(String[] args) {
        expressionEngine();
        derivatives();
        integrals();
        extrema();
        intersections();
        analysis();
        functionModel();
        viewportTransform();
        svgExport();
        report();
    }

    // ---------------------------------------------------------------- engine

    private static void expressionEngine() {
        section = "expression engine";
        // The plotting path and the solver path must agree; they used to disagree on
        // implicit multiplication, unary minus and absolute value.
        near("2x at x=2", 4.0, ExpressionEvaluator.evaluate("2x", 2));
        near("-x at x=3", -3.0, ExpressionEvaluator.evaluate("-x", 3));
        near("|x| at x=-4", 4.0, ExpressionEvaluator.evaluate("|x|", -4));
        near("2^3^2", 512.0, ExpressionEvaluator.evaluate("2^3^2", 0));
        near("-x^2 at x=3", -9.0, ExpressionEvaluator.evaluate("-x^2", 3));

        Function f = new Function("sin(x) + cos(x) + 31.8x + e^(x/2-1)", Color.RED, FunctionType.CUSTOM);
        double viaTree = f.getParsedExpression().evaluate(java.util.Collections.singletonMap("x", 1.0));
        double viaSolvers = ExpressionEvaluator.evaluate(f.getExpression(), 1.0);
        near("plot path and solver path agree", viaTree, viaSolvers);
        near("...and both are correct",
             Math.sin(1) + Math.cos(1) + 31.8 + Math.exp(-0.5), viaSolvers);

        // compiling the same string twice must reuse the cached tree
        is("compile is cached", true,
           ExpressionEvaluator.compile("x^2+1") == ExpressionEvaluator.compile("x^2+1"));
    }

    // ------------------------------------------------------------ derivatives

    private static void derivatives() {
        section = "derivatives";
        near("d/dx x^3 at 2", 12.0, DerivativeCalculator.derivative("x^3", 2), 1e-5);
        near("d/dx sin at 0", 1.0, DerivativeCalculator.derivative("sin(x)", 0), 1e-6);
        // the second derivative was unusable with the old h = 1e-8
        near("d2/dx2 x^3 at 2", 12.0, DerivativeCalculator.secondDerivative("x^3", 2), 1e-3);
        near("d2/dx2 sin at 1", -Math.sin(1), DerivativeCalculator.secondDerivative("sin(x)", 1), 1e-5);
        near("d2/dx2 x^2", 2.0, DerivativeCalculator.secondDerivative("x^2", 5), 1e-4);
        near("d/dx of DERIVATIVE_OF sentinel", 6.0,
             ExpressionEvaluator.evaluate(ExpressionEvaluator.DERIVATIVE_PREFIX + "x^3", Math.sqrt(2)), 1e-4);
    }

    // -------------------------------------------------------------- integrals

    private static void integrals() {
        section = "integrals";
        near("int sin 0..pi", 2.0, IntegralCalculator.definiteIntegral("sin(x)", 0, Math.PI), 1e-8);
        near("int x^2 0..3", 9.0, IntegralCalculator.definiteIntegral("x^2", 0, 3), 1e-8);
        near("int 2x 0..1 (implicit mult)", 1.0, IntegralCalculator.definiteIntegral("2x", 0, 1), 1e-9);
        near("area under sin 0..2pi", 4.0, IntegralCalculator.areaUnderCurve("sin(x)", 0, 2 * Math.PI), 1e-4);
        near("signed sin 0..2pi", 0.0, IntegralCalculator.signedAreaUnderCurve("sin(x)", 0, 2 * Math.PI), 1e-8);
        near("rms of sin", 1 / Math.sqrt(2), IntegralCalculator.rootMeanSquare("sin(x)", 0, 2 * Math.PI), 1e-6);
        // arc length used to freeze f' at the midpoint, giving a straight-line answer
        near("arclength of 3x on 0..1", Math.sqrt(10), IntegralCalculator.arcLength("3x", 0, 1), 1e-6);
        near("volume of revolution of x on 0..1", Math.PI / 3,
             IntegralCalculator.volumeOfRevolution("x", 0, 1), 1e-8);
        near("reversed bounds negate", -2.0, IntegralCalculator.definiteIntegral("sin(x)", Math.PI, 0), 1e-8);
        near("degenerate bounds are zero", 0.0, IntegralCalculator.definiteIntegral("x^2", 1, 1), 1e-12);
    }

    // ---------------------------------------------------------------- extrema

    private static void extrema() {
        section = "extrema";
        // Newton from every grid point used to return hundreds of duplicates.
        is("sin has 2 maxima on [-7,7]", 2, CriticalPointFinder.findLocalMaxima("sin(x)", -7, 7, 500).size());
        is("sin has 2 minima on [-7,7]", 2, CriticalPointFinder.findLocalMinima("sin(x)", -7, 7, 500).size());
        is("x^2 has 1 minimum", 1, CriticalPointFinder.findLocalMinima("x^2", -5, 5, 500).size());
        is("x^2 has 0 maxima", 0, CriticalPointFinder.findLocalMaxima("x^2", -5, 5, 500).size());
        is("x^3-3x has 2 extrema", 2, CriticalPointFinder.findAllExtrema("x^3-3x", -5, 5, 500).size());
        is("x^3 has 1 inflection", 1, CriticalPointFinder.findInflectionPoints("x^3", -5, 5, 500).size());

        List<Point2D> maxima = CriticalPointFinder.findLocalMaxima("sin(x)", -7, 7, 500);
        if (maxima.size() == 2) {
            near("  sin max at -3pi/2", -3 * Math.PI / 2, maxima.get(0).getX(), 1e-6);
            near("  sin max at pi/2", Math.PI / 2, maxima.get(1).getX(), 1e-6);
        }
        is("x^2 global min exists", true, CriticalPointFinder.findGlobalMinimum("x^2", -5, 5, 500) != null);
    }

    // ---------------------------------------------------------- intersections

    private static void intersections() {
        section = "intersections";
        is("x^2 meets x twice", 2, IntersectionFinder.findIntersections("x^2", "x", -5, 5, 500).size());
        is("x^2-4 has 2 roots", 2, IntersectionFinder.findRoots("x^2-4", -5, 5, 500).size());
        is("1/x has no root at its pole", 0, IntersectionFinder.findRoots("1/x", -5, 5, 501).size());

        // tan vs cos used to report poles as intersections, with y around 1e15
        List<Point2D> hits = IntersectionFinder.findIntersections("tan(x)", "cos(x)", -8, 8, 2000);
        boolean anyHuge = false;
        for (Point2D p : hits) if (Math.abs(p.getY()) > 10) anyHuge = true;
        is("tan/cos reports no pole as an intersection", false, anyHuge);
        is("vertical line meets a curve once", 1,
           IntersectionFinder.findVerticalIntersections("x^2", 2, -10, 10, 100).size());
    }

    // --------------------------------------------------------------- analysis

    private static void analysis() {
        section = "analysis";
        is("x^2 is even", true, FunctionAnalyzer.isEvenFunction("x^2"));
        is("x^3-x is odd", true, FunctionAnalyzer.isOddFunction("x^3-x"));
        is("x^3-x is not even", false, FunctionAnalyzer.isEvenFunction("x^3-x"));
        near("period of sin(x)", 2 * Math.PI, FunctionAnalyzer.getPeriod("sin(x)"), 1e-9);
        near("period of sin(3x)", 2 * Math.PI / 3, FunctionAnalyzer.getPeriod("sin(3x)"), 1e-9);
        is("x^2 is not periodic", false, FunctionAnalyzer.isPeriodic("x^2"));
        is("ln(x) has no horizontal asymptote", 0, FunctionAnalyzer.findHorizontalAsymptotes("ln(x)").size());
        is("1/x has a horizontal asymptote", 1, FunctionAnalyzer.findHorizontalAsymptotes("1/x").size());
        is("x^4 has no vertical asymptote", 0, FunctionAnalyzer.findVerticalAsymptotes("x^4", -10, 10, 500).size());
        is("1/x has a vertical asymptote", 1, FunctionAnalyzer.findVerticalAsymptotes("1/x", -5, 5, 501).size());
        is("full report has no error key", false,
           FunctionAnalyzer.analyzeFunction("x^2-1", -5, 5).containsKey("error"));
    }

    // ---------------------------------------------------------- function model

    private static void functionModel() {
        section = "function model";
        is("sin(x) accepted", true, make("sin(x)").isValid());
        is("2x accepted", true, make("2x").isValid());
        is("sinx rejected", false, make("sinx").isValid());
        is("unbalanced parens rejected", false, make("((").isValid());
        is("empty rejected", false, make("").isValid());
        is("stray y rejected in an explicit function", false, make("x+y").isValid());
        is("error message is actionable", true,
           String.valueOf(make("sinx").getParseError()).contains("sin(x)"));

        Function circle = make("x^2+y^2=25");
        is("circle is valid", true, circle.isValid());
        is("circle is IMPLICIT", FunctionType.IMPLICIT, circle.getType());
        is("circle is relational", true, circle.isRelational());
        is("y>x^2 is INEQUALITY", FunctionType.INEQUALITY, make("y>x^2").getType());
        is("'>=' is not split as '>'", ">=", make("y>=x").getOperator());
        is("'<=' is not split as '<'", "<=", make("y<=x").getOperator());

        is("type round-trips from name", FunctionType.ALGEBRAIC,
           FunctionType.fromString("ALGEBRAIC", FunctionType.CUSTOM));
        is("type round-trips from display name", FunctionType.ALGEBRAIC,
           FunctionType.fromString("Algebraic", FunctionType.CUSTOM));
        is("UNKNOWN falls back", FunctionType.CUSTOM,
           FunctionType.fromString("UNKNOWN", FunctionType.CUSTOM));

        Function a = make("x^2");
        Function b = make("x^2");
        is("distinct instances are distinct", false, a == b);
    }

    // ------------------------------------------------------------- viewport

    private static void viewportTransform() {
        section = "viewport";
        Viewport viewport = new Viewport(1200, 800);

        // round-trip
        Point2D math = viewport.screenToMath(600, 400);
        Point2D back = viewport.mathToScreen(math.getX(), math.getY());
        near("screen->math->screen x", 600, back.getX(), 1e-6);
        near("screen->math->screen y", 400, back.getY(), 1e-6);

        // one unit must be the same number of pixels on both axes by default,
        // otherwise x^2+y^2=25 renders as an ellipse
        is("default view has square units", true, viewport.hasSquareUnits());
        double pxPerUnitX = viewport.mathToScreenDistanceX(1);
        double pxPerUnitY = viewport.mathToScreenDistanceY(1);
        near("pixels per unit match", pxPerUnitX, pxPerUnitY, 1e-9);

        // an explicit request is honoured exactly
        viewport.setView(-4, 6, -1, 3);
        double[] bounds = viewport.getVisibleBounds();
        near("setView minX", -4, bounds[0], 1e-9);
        near("setView maxX", 6, bounds[1], 1e-9);
        near("setView minY", -1, bounds[2], 1e-9);
        near("setView maxY", 3, bounds[3], 1e-9);

        // zoom preserves the aspect and is reversible
        viewport.setViewPreservingAspect(-10, 10, -10, 10);
        double[] before = viewport.getVisibleBounds();
        viewport.zoom(1.2);
        viewport.zoom(1 / 1.2);
        double[] after = viewport.getVisibleBounds();
        near("zoom in then out restores minX", before[0], after[0], 1e-6);
        near("zoom in then out restores maxY", before[3], after[3], 1e-6);

        // panning by a screen delta moves by exactly that many pixels
        viewport.setView(-10, 10, -10, 10);
        Point2D beforePan = viewport.mathToScreen(0, 0);
        viewport.panByScreen(100, 50);
        Point2D afterPan = viewport.mathToScreen(0, 0);
        near("pan dx", -100, afterPan.getX() - beforePan.getX(), 1e-6);
        near("pan dy", -50, afterPan.getY() - beforePan.getY(), 1e-6);

        // zooming about a point keeps that point still
        viewport.setViewPreservingAspect(-10, 10, -10, 10);
        Point2D anchorMath = viewport.screenToMath(300, 200);
        viewport.zoomAtScreenPoint(1.5, 300, 200);
        Point2D anchorAfter = viewport.mathToScreen(anchorMath.getX(), anchorMath.getY());
        near("zoom anchor x holds", 300, anchorAfter.getX(), 1e-6);
        near("zoom anchor y holds", 200, anchorAfter.getY(), 1e-6);

        // degenerate input must not corrupt the view
        viewport.setView(5, 5, 0, 1);
        is("degenerate setView ignored", true, viewport.getVisibleBounds()[1] > viewport.getVisibleBounds()[0]);
    }

    // ------------------------------------------------------------ svg export

    private static void svgExport() {
        section = "svg export";
        try {
            List<Function> functions = new ArrayList<>();
            functions.add(make("sin(x)"));
            functions.add(make("x^2/10"));
            functions.add(make("x^2+y^2=25"));
            functions.add(make("tan(x)"));

            GraphSettings settings = new GraphSettings(-10, 10, -10, 10);
            File out = File.createTempFile("wolframbeta-selftest", ".svg");
            out.deleteOnExit();

            boolean ok = SVGExporter.exportToSVG(functions, settings, 800, 600, out.getAbsolutePath(),
                    new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                    functions.get(0), -3.0, 3.0, Color.RED);

            is("export reports success", true, ok);
            is("file is non-empty", true, out.length() > 0);

            String svg = new String(java.nio.file.Files.readAllBytes(out.toPath()),
                                    java.nio.charset.StandardCharsets.UTF_8);
            is("has an svg root", true, svg.contains("<svg") && svg.trim().endsWith("</svg>"));
            is("contains curve paths", true, svg.contains("<path"));
            is("contains no NaN coordinates", false, svg.contains("NaN"));
            is("contains no Infinity coordinates", false, svg.contains("Infinity"));

            // an invalid function must be skipped rather than emit a broken path
            List<Function> withBad = new ArrayList<>();
            withBad.add(make("sinx"));
            File out2 = File.createTempFile("wolframbeta-selftest-bad", ".svg");
            out2.deleteOnExit();
            is("export survives an invalid function", true,
               SVGExporter.exportToSVG(withBad, settings, 400, 300, out2.getAbsolutePath(),
                       new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), null, null, null, null));
        } catch (Exception e) {
            failures.add(section + " / threw " + e);
        }
    }

    // ----------------------------------------------------------------- helpers

    private static Function make(String expression) {
        return new Function(expression, Color.BLUE, FunctionType.CUSTOM, expression);
    }

    private static void near(String label, double expected, double actual) {
        near(label, expected, actual, 1e-9);
    }

    private static void near(String label, double expected, double actual, double tolerance) {
        if (Math.abs(expected - actual) <= tolerance) {
            passed++;
        } else {
            failures.add(section + " / " + label + ": expected " + expected + " but got " + actual);
        }
    }

    private static void is(String label, Object expected, Object actual) {
        if (String.valueOf(expected).equals(String.valueOf(actual))) {
            passed++;
        } else {
            failures.add(section + " / " + label + ": expected " + expected + " but got " + actual);
        }
    }

    private static void report() {
        if (failures.isEmpty()) {
            System.out.println("All " + passed + " self-tests passed.");
            return;
        }
        System.out.println(passed + " passed, " + failures.size() + " FAILED:");
        for (String failure : failures) {
            System.out.println("  " + failure);
        }
        System.exit(1);
    }
}
