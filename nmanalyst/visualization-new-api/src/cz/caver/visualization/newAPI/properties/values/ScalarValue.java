package cz.caver.visualization.newAPI.properties.values;

/**
 * The property value that can represent scalar values.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ScalarValue extends PropertyValue {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ScalarValue} that represents a specific double value.
     *
     * @param value the value represented by this property value
     */
    public ScalarValue(double value) {
        super(value);
    }

    /**
     * Constructs a new {@link ScalarValue} that represents a specific float value.
     *
     * @param value the value represented by this property value
     */
    public ScalarValue(float value) {
        super(value);
    }

    /**
     * Constructs a new {@link ScalarValue} that represents a specific int value.
     *
     * @param value the value represented by this property value
     */
    public ScalarValue(int value) {
        super(value);
    }

//==============================================================================
// Comparable
//==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The scalar property values are compared based on their double representation.
//     */
//    @Override
//    public int compareTo(PropertyValue o) {
//        return o == null ? 0 : Double.compare(doubleValue(), o.doubleValue());
//    }
}
