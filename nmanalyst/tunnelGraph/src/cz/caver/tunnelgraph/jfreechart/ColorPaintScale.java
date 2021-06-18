package cz.caver.tunnelgraph.jfreechart;

import java.awt.Color;
import java.awt.Paint;
import org.jfree.chart.renderer.GrayPaintScale;

/**
 * Colored scale for heat plots.
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ColorPaintScale extends GrayPaintScale {

    private Color start = new Color(240, 59, 32);
    private Color center = new Color(254, 178, 76);
    private Color end = new Color(44, 162, 95);
    private double minDataBound = 0;

    public ColorPaintScale(double lowerBound, double upperBound) {
        super(0, upperBound);
        minDataBound = lowerBound;
    }

    public ColorPaintScale(double lowerBound, double upperBound, Color start, Color center, Color end) {
        super(0, upperBound);
        minDataBound = lowerBound;
        this.start = start;
        this.center = center;
        this.end = end;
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
