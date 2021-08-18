package cz.visitlab.visualization.properties.values;

import cz.visitlab.core.util.CodeUtils;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * The base class for all types of property values. Using a common base allows an easy storage of different values for
 * individual properties inside a data item.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class PropertyValue implements Comparable<PropertyValue> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The actual property value stored in this wrapper.
     */
    protected Object value;
    /**
     * The flag determining if the stored value is numerical.
     */
    protected boolean number;
    /**
     * The string representation of this value cached to improve performance.
     */
    //protected String string;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link PropertyValue} with a custom value.
     *
     * @param value the property value
     */
    public PropertyValue(@NonNull Object value) {
        this.value = value;
        this.number = NumberUtils.isNumber(value.toString());
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns the property value as an integer. The method internally calls {@link #doubleValue()} and casts the
     * result.
     *
     * @return the property value after conversion to integer
     */
    public int intValue() {
        return (int) doubleValue();
    }

    /**
     * Returns the property value as a float. The method internally calls {@link #doubleValue()} and casts the result.
     *
     * @return the property value after conversion to float
     */
    public float floatValue() {
        return (float) doubleValue();
    }

    /**
     * Returns the property value as a double. The method first test if the value is instance of {@link Number} - if not
     * the property value is converted to string and parsed. In case the value cannot be parsed an exception is thrown.
     *
     * @return the property value after conversion to double
     *
     * @throw UnsupportedOperationException if the property value does not have a scalar representation
     */
    public double doubleValue() {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        } else {
            try {
                return Double.parseDouble(value.toString());
            } catch (NumberFormatException ex) {
                throw new UnsupportedOperationException("The property value does not have a scalar representation.");
            }
        }
    }

    /**
     * Returns the property value as a string.
     *
     * @return the property value after conversion to string
     */
    public String stringValue() {
        return value.toString();
    }
    
    /**
     * Checks if the property is a number.
     *
     * @return {@code true} if the property is a number; {@code false} otherwise
     */
    public boolean isNumber() {
        return number;
    }

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method calls {@link #stringValue()} to obtain the string representation.
     */
    @Override
    public String toString() {
        return stringValue();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The two property values are considered to be the same if they have the same {@link #value}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            PropertyValue rhs = (PropertyValue) obj;
            return new EqualsBuilder()
                    .append(this.value, rhs.value);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link #value}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .append(this.value)
                .toHashCode();

    }

//==============================================================================
// Comparable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The scalar property values are compared based on their double representation.
     */
    @Override
    public int compareTo(PropertyValue o) {
        if (o == null) {
            return 0;
        }
        if (isNumber() && o.isNumber()) {
            return Double.compare(doubleValue(), o.doubleValue());
        } else {
            return stringValue().compareTo(o.stringValue());
        }
    }
}
