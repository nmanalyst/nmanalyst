package com.caversoft.graph.renderer;

import java.awt.Color;
import java.awt.Paint;
import org.jfree.chart.renderer.GrayPaintScale;

/**
 * Colored scale for heat plots.
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 */
public class ColorPaintScale extends GrayPaintScale {

    private Color start = Color.RED;
    private Color center = Color.YELLOW;
    private Color end = new Color(0, 128, 0);
    private double minDataBound = 0;

    public ColorPaintScale(double lowerBound, double upperBound) {
        super(0, upperBound);
        minDataBound = lowerBound;
    }

    @Override
    public Paint getPaint(double value) {
        double ub = super.getUpperBound();

        if (value < minDataBound && value >= 0) {
            return Color.WHITE;
        }

        double t = Math.max(value, minDataBound);
        t = Math.min(t, ub);

        double midpoint = ((ub - minDataBound) / 2.0 + minDataBound);

        if (t < midpoint) {
            t = clamp(t, minDataBound, midpoint);
            return getInterpolatedColor(start, center, t);
        } else {
            t = clamp(t, midpoint, ub);
            return getInterpolatedColor(center, end, t);
        }
    }

    private Color getInterpolatedColor(Color start, Color end, double value) {
        return new Color((int) (start.getRed() + (end.getRed() - start.getRed()) * value),
                (int) (start.getGreen() + (end.getGreen() - start.getGreen()) * value),
                (int) (start.getBlue() + (end.getBlue() - start.getBlue()) * value));
    }

    private double clamp(double value, double lower, double upper) {
        return (value - lower) / (upper - lower);
    }

    public void setMinDataBound(double minDataBound) {
        this.minDataBound = minDataBound;
    }

    public double getMinDataBound() {
        return minDataBound;
    }
}
