package cz.visitlab.visualization.properties.values;

import cz.visitlab.core.util.CodeUtils;
import java.util.function.Supplier;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 * The special type of a property value that allows to define a custom {@link Supplier} that provides the actual value
 * in runtime. Note that the supplier is expected to return constant value otherwise the programmer has to take care of
 * the synchronization.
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
        super(supplier.get());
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
        return super.doubleValue();
        /*Object supplied = ((Supplier<?>) value).get();

        if (supplied instanceof PropertyValue) { // Checks if the supplied object is already a property value.
            return ((PropertyValue) supplied).doubleValue();
        } else if (supplied instanceof Number) { // Checks if the supplied object is a number.
            return ((Number) supplied).doubleValue();
        } else { // Attempts to cast a string representation of the value to double.
            String string = supplied.toString();
            try {
                return Double.parseDouble(string);
            } catch (NumberFormatException ex) {
                throw new UnsupportedOperationException("The property value does not have a scalar representation.");
            }
        }*/
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method extract the value from the supplier before using {@code toString()} method on the supplied object. In
     * case the supplied object is a {@link PropertyValue} its {@link PropertyValue::stringValue} method is used.
     */
    @Override
    public String stringValue() {
        /*Object supplied = ((Supplier<?>) value).get();
        return supplied.toString(); // calls stringValue() method for instances of PropertyValue*/
        return super.stringValue();
    }

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two bindable property values are considered to be the same if they return the same {@link #stringValue}.
     */
    @Override
    public boolean equals(Object obj) {
        return super.equals(obj);
        /*return CodeUtils.equalsBuilder(this, obj, () -> {
            PropertyValue rhs = (PropertyValue) obj;
            return new EqualsBuilder()
                    .append(this.stringValue(), rhs.stringValue());
        });*/
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the value returned from {@link #stringValue}.
     */
    @Override
    public int hashCode() {
        return super.hashCode();
        /*return new HashCodeBuilder()
                .append(this.stringValue())
                .toHashCode();*/

    }

}
