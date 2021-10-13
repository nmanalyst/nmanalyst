package cz.visitlab.visualization.properties.values;

import cz.visitlab.core.util.CodeUtils;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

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
//==============================================================================
// Objects
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The scalar values are considered to be the same if their double representation is the same.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            ScalarValue rhs = (ScalarValue) obj;
            return new EqualsBuilder()
                    .append(this.doubleValue(), rhs.doubleValue());
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the double representation of the scalar value.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .append(this.doubleValue())
                .toHashCode();
    }

}
