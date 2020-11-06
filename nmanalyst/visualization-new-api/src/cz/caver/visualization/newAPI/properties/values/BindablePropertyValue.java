package cz.caver.visualization.newAPI.properties.values;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BindablePropertyValue extends PropertyValue {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BindablePropertyValue} with a specific supplier that provides the actual value.
     *
     * @param supplier that will be used to obtain the actual value
     */
    public BindablePropertyValue(Supplier<?> supplier) {
        super(supplier);
    }

//==============================================================================
// PropertyValue
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method extract the value from the supplier before attempting to cast it to double. In case the supplied
     * object is a {@link PropertyValue} its {@link PropertyValue::doubleValue} method is used.
     */
    @Override
    public double doubleValue() {
        Object supplied = ((Supplier<?>) value).get();

        if (supplied instanceof PropertyValue) { // Checks if the supplied object is already a property value.
            return ((PropertyValue) supplied).doubleValue();
        } else if (supplied instanceof Number) { // Checks if the supplied object is a number.
            return ((Number) supplied).doubleValue();
        } else {                                 // Attempts to cast a string representation of the value to double.
            String string = supplied.toString();
            try {
                return Double.parseDouble(string);
            } catch (NumberFormatException ex) {
                throw new UnsupportedOperationException("The property value does not have a scalar representation.");
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method extract the value from the supplier before using {@code toString()} method on the supplied object. In
     * case the supplied object is a {@link PropertyValue} its {@link PropertyValue::stringValue} method is used.
     */
    @Override
    public String stringValue() {
        Object supplied = ((Supplier<?>) value).get();
        return supplied.toString(); // calls stringValue() method for instances of PropertyValue
    }

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two bindable properties are consider to be the same if they return the same string value.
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

        BindablePropertyValue bindablePropertyValue = (BindablePropertyValue) o;
        return Objects.equals(stringValue(), bindablePropertyValue.stringValue());
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hash code of a bindable property is based on the value returned by {@link #stringValue} method.
     */
    @Override
    public int hashCode() {
        return stringValue().hashCode();
    }

}
