package cz.visitlab.visualization.properties.values;

/**
 * The property value that can represent angular values in radians.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AngularValue extends ScalarValue {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ScalarValue} that represents a specific angle in radians.
     *
     * @param value the angle in radians
     */
    public AngularValue(double value) {
        super(value);
    }

    /**
     * Constructs a new {@link ScalarValue} that represents a specific angle in radians.
     *
     * @param value the angle in radians
     */
    public AngularValue(float value) {
        super(value);
    }

//==============================================================================
// ScalarValue
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public String stringValue() {
        double degrees = Math.toDegrees(doubleValue());
        return String.format("%.2f°", degrees);
    }
}
