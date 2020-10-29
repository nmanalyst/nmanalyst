package cz.caver.visualization.newAPI.renderer.axis;

import cz.caver.visualization.newAPI.properties.values.ScalarValue;
import lombok.NonNull;

/**
 * The special type of {@link AxisTick} that represents values along an axis as numbers.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ScalarAxisTick extends AxisTick {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The number of digits after the decimal point that will be used in the label.
     */
    private int precision = 2;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ScalarAxisTick} with a custom value, location, and number of digits.
     *
     * @param value     the tick value
     * @param location  the location of the tick along an axis it belongs to
     * @param precision the number of digits after the decimal point
     */
    public ScalarAxisTick(double value, double location, int precision) {
        this(new ScalarValue(value), location, precision);
    }

    /**
     * Constructs a new {@link ScalarAxisTick} with a custom value, location, and number of digits.
     *
     * @param value     the tick value
     * @param location  the location of the tick along an axis it belongs to
     * @param precision the number of digits after the decimal point
     */
    public ScalarAxisTick(@NonNull ScalarValue value, double location, int precision) {
        super(value, location);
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
        if (precision == 0) {
            return String.valueOf(value.intValue());
        }
        return String.format(" %." + precision + "f", value.doubleValue());
    }

}
