package cz.caver.visualization.newAPI.properties.values;

import java.util.Objects;
import lombok.NonNull;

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
     * The flag determining if this value is a scalar value.
     */
    protected boolean number;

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

        // Tests if the value is a number trying to convert it to double and testing if an exception is thrown.        
        this.number = true;
        try {
            doubleValue();
        } catch (Exception ex) {
            this.number = false;
        }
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
            String string = value.toString();
            try {
                return Double.parseDouble(string);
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
     * {@inheritdoc}
     * <p>
     * The property values are considered to be the same if their values are the same.
     */
    @Override
    public boolean equals(Object o) {
        // self check (for performance)
        if (this == o) {
            return true;
        }
        // null check
        if (o == null) {
            return false;
        }
        // type check
        if (getClass() != o.getClass()) {
            return false;
        }
        PropertyValue propertyValue = (PropertyValue) o;
        return Objects.equals(this.value, propertyValue.value);
    }

    /**
     * {@inheritdoc}
     * <p>
     * The hashcode is computed from the actual stored value.
     */
    @Override
    public int hashCode() {
        return this.value.hashCode();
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
        if (isNumber() && o.isNumber()) {
            return o == null ? 0 : Double.compare(doubleValue(), o.doubleValue());
        } else {
            return o == null ? 0 : stringValue().compareTo(o.stringValue());
        }
    }
}
