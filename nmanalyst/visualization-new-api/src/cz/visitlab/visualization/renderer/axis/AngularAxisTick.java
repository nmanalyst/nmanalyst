package cz.visitlab.visualization.renderer.axis;

import cz.visitlab.visualization.properties.values.ScalarValue;
import lombok.NonNull;

/**
 * The special type of {@link ScalarAxisTick} that represents values along an axis as angles.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AngularAxisTick extends ScalarAxisTick {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AngularAxisTick} with a custom value, location, and number of digits.
     *
     * @param value     the tick value
     * @param location  the location of the tick along an axis it belongs to
     * @param precision the number of digits after the decimal point
     */
    public AngularAxisTick(double value, double location, int precision) {
        this(new ScalarValue(value), location, precision);
    }

    /**
     * Constructs a new {@link AngularAxisTick} with a custom value, location, and number of digits.
     *
     * @param value     the tick value
     * @param location  the location of the tick along an axis it belongs to
     * @param precision the number of digits after the decimal point
     */
    public AngularAxisTick(@NonNull ScalarValue value, double location, int precision) {
        super(value, location, precision);
        this.precision = precision;
    }

//==============================================================================
// AxisTick
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public String getLabel() {
        double degrees = Math.toDegrees(value.doubleValue());

        if (precision == 0) {
            return String.valueOf((int) Math.round(degrees));
        }
        return String.format(" %." + precision + "f", degrees);
    }

}
