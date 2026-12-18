package com.graphing.graph;

import com.graphing.math.Point2D;

/**
 * Maps between screen space and mathematical space, and owns pan/zoom state.
 *
 * <p>The view is described by its centre plus a scale per axis, in mathematical units
 * per pixel. Keeping the two scales separate is what lets an explicit axis request such
 * as x in [-10,10], y in [-5,5] be honoured exactly.</p>
 *
 * <p>Previously a single {@code zoomLevel} was applied to both axes while x was
 * normalised by the panel width and y by its height. That silently made one math unit a
 * different number of pixels horizontally and vertically, so x^2+y^2=25 rendered as an
 * ellipse on any non-square panel. {@link #setViewPreservingAspect} now gives genuinely
 * square units, and zooming scales both axes together so the aspect is preserved.</p>
 */
public class Viewport {

    private static final double MIN_SCALE = 1e-12;
    private static final double MAX_SCALE = 1e12;

    private double centerX = 0.0;
    private double centerY = 0.0;
    /** Mathematical units per pixel, horizontally and vertically. */
    private double scaleX;
    private double scaleY;
    private int screenWidth;
    private int screenHeight;

    public Viewport(int screenWidth, int screenHeight) {
        this.screenWidth = Math.max(1, screenWidth);
        this.screenHeight = Math.max(1, screenHeight);
        // Default view: x,y in [-10,10] fitted with square units.
        setViewPreservingAspect(-10, 10, -10, 10);
    }

    /**
     * Convert screen coordinates to mathematical coordinates
     */
    public Point2D screenToMath(int screenX, int screenY) {
        double mathX = centerX + (screenX - screenWidth / 2.0) * scaleX;
        double mathY = centerY - (screenY - screenHeight / 2.0) * scaleY;
        return new Point2D(mathX, mathY);
    }

    /**
     * Convert mathematical coordinates to screen coordinates
     */
    public Point2D mathToScreen(double mathX, double mathY) {
        double screenX = screenWidth / 2.0 + (mathX - centerX) / scaleX;
        double screenY = screenHeight / 2.0 - (mathY - centerY) / scaleY;
        return new Point2D(screenX, screenY);
    }

    /** Horizontal mathematical distance for a pixel distance. */
    public double screenToMathDistanceX(double screenDistance) { return screenDistance * scaleX; }

    /** Vertical mathematical distance for a pixel distance. */
    public double screenToMathDistanceY(double screenDistance) { return screenDistance * scaleY; }

    /** Horizontal pixel distance for a mathematical distance. */
    public double mathToScreenDistanceX(double mathDistance) { return mathDistance / scaleX; }

    /** Vertical pixel distance for a mathematical distance. */
    public double mathToScreenDistanceY(double mathDistance) { return mathDistance / scaleY; }

    /**
     * Convert mathematical distance to screen distance, using the finer of the two axes.
     * Retained for callers that need a single scalar, such as drawing a circle.
     */
    public double mathToScreenDistance(double mathDistance) {
        return mathDistance / Math.max(scaleX, scaleY);
    }

    /** Convert screen distance to mathematical distance using the coarser axis. */
    public double screenToMathDistance(double screenDistance) {
        return screenDistance * Math.max(scaleX, scaleY);
    }

    /**
     * Pan the viewport by the given mathematical distances
     */
    public void pan(double deltaX, double deltaY) {
        centerX += deltaX;
        centerY += deltaY;
    }

    /**
     * Pan the viewport by screen distances
     */
    public void panByScreen(int deltaScreenX, int deltaScreenY) {
        // Screen y grows downward, so a positive screen delta is a negative math delta.
        pan(deltaScreenX * scaleX, -deltaScreenY * scaleY);
    }

    /**
     * Zoom about a mathematical point. A factor above 1 zooms in (shows less).
     * Both axes scale together, so the aspect ratio is preserved.
     */
    public void zoom(double factor, double centerMathX, double centerMathY) {
        if (!(factor > 0) || Double.isInfinite(factor)) return;

        double newScaleX = clampScale(scaleX / factor);
        double newScaleY = clampScale(scaleY / factor);
        // Keep the anchor point fixed on screen.
        double ratioX = newScaleX / scaleX;
        double ratioY = newScaleY / scaleY;
        centerX = centerMathX + (centerX - centerMathX) * ratioX;
        centerY = centerMathY + (centerY - centerMathY) * ratioY;
        scaleX = newScaleX;
        scaleY = newScaleY;
    }

    /**
     * Zoom in/out around the center of the screen
     */
    public void zoom(double factor) {
        zoom(factor, centerX, centerY);
    }

    /**
     * Zoom in/out around a screen point
     */
    public void zoomAtScreenPoint(double factor, int screenX, int screenY) {
        Point2D mathPoint = screenToMath(screenX, screenY);
        zoom(factor, mathPoint.getX(), mathPoint.getY());
    }

    /**
     * Show exactly the requested mathematical range. Axes are scaled independently, so
     * the range is honoured even when it does not match the panel's aspect ratio.
     */
    public void setView(double minX, double maxX, double minY, double maxY) {
        if (!(maxX > minX) || !(maxY > minY)) return;
        centerX = (minX + maxX) / 2.0;
        centerY = (minY + maxY) / 2.0;
        scaleX = clampScale((maxX - minX) / screenWidth);
        scaleY = clampScale((maxY - minY) / screenHeight);
    }

    /**
     * Show at least the requested range, with equal units on both axes so circles look
     * like circles. The tighter axis is widened to fill the panel.
     */
    public void setViewPreservingAspect(double minX, double maxX, double minY, double maxY) {
        if (!(maxX > minX) || !(maxY > minY)) return;
        centerX = (minX + maxX) / 2.0;
        centerY = (minY + maxY) / 2.0;
        double scale = clampScale(Math.max((maxX - minX) / screenWidth, (maxY - minY) / screenHeight));
        scaleX = scale;
        scaleY = scale;
    }

    /** True when one mathematical unit occupies the same number of pixels on both axes. */
    public boolean hasSquareUnits() {
        return Math.abs(scaleX - scaleY) <= 1e-12 * Math.max(scaleX, scaleY);
    }

    /**
     * Reset the viewport to default settings
     */
    public void reset() {
        centerX = 0.0;
        centerY = 0.0;
        setViewPreservingAspect(-10, 10, -10, 10);
    }

    /**
     * Get the current mathematical bounds visible in the viewport,
     * as {minX, maxX, minY, maxY}.
     */
    public double[] getVisibleBounds() {
        double halfWidth = scaleX * screenWidth / 2.0;
        double halfHeight = scaleY * screenHeight / 2.0;
        return new double[] {
            centerX - halfWidth,
            centerX + halfWidth,
            centerY - halfHeight,
            centerY + halfHeight
        };
    }

    /**
     * Check if a mathematical point is visible in the current viewport
     */
    public boolean isPointVisible(double mathX, double mathY) {
        double[] bounds = getVisibleBounds();
        return mathX >= bounds[0] && mathX <= bounds[1]
            && mathY >= bounds[2] && mathY <= bounds[3];
    }

    /**
     * Update the screen dimensions (called when the window is resized).
     * The scales are kept, so resizing reveals more of the plane rather than stretching it.
     */
    public void setScreenDimensions(int width, int height) {
        this.screenWidth = Math.max(1, width);
        this.screenHeight = Math.max(1, height);
    }

    /**
     * Set the viewport size (alias for setScreenDimensions)
     */
    public void setSize(int width, int height) {
        setScreenDimensions(width, height);
    }

    private static double clampScale(double scale) {
        if (Double.isNaN(scale) || scale <= 0) return MIN_SCALE;
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    // Getters and setters
    public double getCenterX() { return centerX; }
    public void setCenterX(double centerX) { this.centerX = centerX; }

    public double getCenterY() { return centerY; }
    public void setCenterY(double centerY) { this.centerY = centerY; }

    /**
     * Legacy scalar zoom: the reciprocal of the visible half-width in math units.
     * Retained so saved viewports keep round-tripping.
     */
    public double getZoomLevel() {
        return 2.0 / (scaleX * screenWidth);
    }

    public void setZoomLevel(double zoomLevel) {
        if (!(zoomLevel > 0) || Double.isInfinite(zoomLevel)) return;
        double aspect = scaleY / scaleX;
        scaleX = clampScale(2.0 / (zoomLevel * screenWidth));
        scaleY = clampScale(scaleX * aspect);
    }

    public double getScaleX() { return scaleX; }
    public double getScaleY() { return scaleY; }

    public int getScreenWidth() { return screenWidth; }
    public int getScreenHeight() { return screenHeight; }

    public double getAspectRatio() { return (double) screenWidth / screenHeight; }

    /**
     * Get the mathematical step size for plotting based on screen resolution
     */
    public double getPlotStepSize() {
        return scaleX; // one pixel, horizontally, in mathematical units
    }
}
