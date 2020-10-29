package cz.caver.visualization.newAPI.axis;

import cz.caver.visualization.newAPI.dataitem.Interval;

/**
 * This class represents a range of values on a {@link ScalarAxis}. The class is just an alias for
 * {@link Interval<Double>}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AxisRange extends Interval<Double> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new axis range with {@code start} and {@code end} points.
     *
     * @param start the start point of the axis range
     * @param end   the end point of the axis range
     */
    public AxisRange(double start, double end) {
        super(start, end);
    }

}
