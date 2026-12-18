# WolframBeta

An advanced graphing calculator written in Java (Swing-based frontend). This tool enables plotting and analysis of mathematical functions with calculus support.

---

## ✨ Features

### 🔹 Graph Plotting

* Draw curves for:

  * Polynomial
  * Trigonometric
  * Algebraic
  * Logarithmic
  * Exponential
  * Step functions
* Plot multiple functions simultaneously with distinct colors
* Parse plaintext functions (optionally LaTeX-style) and plot
* Set manual limits for X and Y axes
* Pan and zoom the graph space
* Click on any curve point to display precise (x, y) values (popup or tooltip)
* Export graph as SVG (vector image)

### 🔹 Calculus and Analysis

* Calculate and display the area under the curve (definite integral)
* Compute derivatives and plot them (with detection for non-differentiable points)
* Find maxima, minima, and inflection points
* Find intersections between curves

### 🔹 Workspace Management

* Save and load workspace (functions, graph settings) as JSON
* Retain current set of functions and graph settings between sessions

---

## 📂 Project Structure

```
WolframBeta/
├── src/main/java/com/graphing/
│   ├── GraphingCalculatorApp.java     # entry point
│   ├── SelfTest.java                  # headless end-to-end regression suite
│   ├── ui/
│   │   ├── MainFrame.java             # window, menus, event dispatch, dialogs
│   │   ├── GraphPanel.java            # canvas, mouse/keyboard, hit testing
│   │   ├── ControlPanel.java          # axis limits + analysis buttons
│   │   ├── FunctionInputPanel.java    # expression entry and function list
│   │   ├── PredefinedFunctionsPanel.java
│   │   ├── Theme.java                 # colours and fonts
│   │   └── components/
│   │       ├── CoordinateTooltip.java
│   │       └── FunctionListRenderer.java
│   ├── math/
│   │   ├── Function.java              # model: expression, colour, type, parsed tree
│   │   ├── FunctionType.java
│   │   ├── Point2D.java
│   │   ├── IntersectionPoint.java
│   │   ├── parser/
│   │   │   ├── Expression.java              # AST node interface + node types
│   │   │   ├── SimpleExpressionParser.java  # recursive-descent parser
│   │   │   ├── ExpressionEvaluator.java     # compile/evaluate facade + cache
│   │   │   ├── FunctionParser.java
│   │   │   └── SimpleExpressionParserTest.java
│   │   ├── calculus/
│   │   │   ├── DerivativeCalculator.java
│   │   │   ├── IntegralCalculator.java
│   │   │   └── CriticalPointFinder.java
│   │   └── analysis/
│   │       ├── IntersectionFinder.java
│   │       └── FunctionAnalyzer.java
│   ├── graph/
│   │   ├── GraphRenderer.java         # render orchestration
│   │   ├── CurveRenderer.java         # sampling, discontinuities, marching squares
│   │   ├── CoordinateSystem.java      # grid, axes, tick labels
│   │   ├── Viewport.java              # screen <-> math transform, pan, zoom
│   │   └── GraphSettings.java
│   ├── io/
│   │   ├── SVGExporter.java
│   │   └── JSONSerializer.java
│   └── utils/
│       ├── ColorManager.java
│       └── MathUtils.java
├── docs/            # separate browser version (GitHub Pages)
├── workspaces/      # saved sessions (JSON)
├── resources/templates/mockup.jpeg
├── lib/flatlaf-3.6.jar
└── sources.txt      # javac @argfile listing every source
```

---

## 🧮 Expression Syntax

| | |
|---|---|
| Operators | `+ - * / ^` (`**` also accepted), unary `-` |
| Precedence | `^` binds tightest and is right-associative; unary minus is looser, so `-x^2` means `-(x^2)` and `2^3^2` is `512` |
| Implicit multiplication | `2x`, `3sin(x)`, `2(x+1)`, `(x+1)x` |
| Absolute value | `|x|` or `abs(x)` (use `abs` for nesting) |
| Constants | `pi`, `tau`, `e`, `inf` |
| Trigonometric | `sin cos tan asin acos atan arcsin arccos arctan` |
| Hyperbolic | `sinh cosh tanh` |
| Reciprocal trig | `cot sec csc cosec` |
| Logarithms | `log` (base 10), `ln` (natural), `exp` |
| Algebraic | `sqrt cbrt abs sign` |
| Rounding | `floor ceil round step` |
| Two-argument | `pow(a,b) max(a,b) min(a,b) atan2(a,b) mod(a,b)` |
| Implicit curves | `x^2+y^2=25` |
| Inequalities | `y > x^2`, `y <= sin(x)` |
| Scientific notation | `1e-5`, `3e5` |

Input is case-insensitive and whitespace is ignored. An expression that cannot be
compiled, or that references a variable other than `x` (and `y` for implicit forms),
is rejected with an explanatory message rather than silently plotting nothing.

---

## 🚀 Getting Started

### ✅ Prerequisites

* A JDK, **17 recommended** (Java 9+ works; `List.of` is used)
* **FlatLaf 3.6** — already vendored at `lib/flatlaf-3.6.jar`

No Maven, Gradle or Ant is required, and there are no other dependencies.

### ✅ Build and run (macOS / Linux)

```bash
javac -cp "lib/flatlaf-3.6.jar" -d out @sources.txt
java  -cp "out:lib/flatlaf-3.6.jar" com.graphing.GraphingCalculatorApp
```

On Windows, replace `:` with `;` in the classpath.

If you add or remove a source file, regenerate the argfile:

```bash
find src/main/java -name "*.java" | sort > sources.txt
```

### ✅ Run the tests

```bash
java -cp "out:lib/flatlaf-3.6.jar" com.graphing.math.parser.SimpleExpressionParserTest
java -cp "out:lib/flatlaf-3.6.jar" com.graphing.SelfTest
```

Both are headless and exit non-zero on failure.

### ✅ Controls

| Action | How |
|---|---|
| Plot | type an expression, then **PLOT**, **Add**, or Enter |
| Pan | drag the canvas |
| Zoom | mouse wheel, Ctrl+drag, or the `+` / `−` buttons |
| Reset view | double-click the canvas, `Ctrl+R`, or **Reset** |
| Auto-fit | `Ctrl+A` |
| Show/hide a curve | click the checkbox in its list row |
| Read a point | click within 5 px of a curve |
| Exact axis limits | bottom spinners, then **Apply** |
| Analysis | **Find Intersections**, **Definite Integral**, **Derivative**, **Find Extrema** |
| Save / load | **Workspace** menu (files live in `workspaces/`) |
| Export | **Export ▸ Export as SVG** |

---

## 🌐 Web Version (GitHub Pages)

This repo includes a Desmos‑style web version in the `docs/` folder.

### ✅ Run Locally (Web)

```bash
cd docs
python3 -m http.server 5173
```

Open `http://localhost:5173` in your browser.

### ✅ Enable GitHub Pages

1. Go to **Settings → Pages**
2. Set **Source** to `Deploy from a branch`
3. Select **Branch** `main` and **Folder** `/docs`
4. Save — GitHub will show the public URL

---

## 🧠 Architecture

See [`PROJECT_DEEP_DIVE_CONTEXT.md`](./PROJECT_DEEP_DIVE_CONTEXT.md) for a
class-by-class breakdown, the design patterns in use, and the algorithm catalogue.

---

## 📸 UI Mockup

> *(Based on initial frontend design in Swing)*

![Mockup](./resources/templates/mockup.jpeg)
