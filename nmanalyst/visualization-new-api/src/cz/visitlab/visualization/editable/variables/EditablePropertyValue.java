package cz.visitlab.visualization.editable.variables;

import cz.visitlab.visualization.editable.ui.CheckBoxVariableUI;
import cz.visitlab.visualization.editable.ui.PropertyValueVariableUI;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Supplier;

/**
 * The editable variable that can represent a property value.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditablePropertyValue extends AbstractEditableVariable<PropertyValue> {

    /**
     * The supplier for the acceptable values (can be {@code null}).
     */
    protected Supplier<Collection<PropertyValue>> supplier;
    /**
     * The predefined collection of acceptable values.
     */
    protected Collection<PropertyValue> acceptableValues = Collections.EMPTY_SET;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditablePropertyValue} with a custom name that represents a specific property value.
     *
     * @param value            the property value represented by this variable
     * @param name             the variable name
     * @param acceptableValues the acceptable values
     */
    public EditablePropertyValue(PropertyValue value, String name, Collection<PropertyValue> acceptableValues) {
        super(value, name);
        this.acceptableValues = acceptableValues;
    }

    /**
     * Constructs a new {@link EditablePropertyValue} with a custom name that represents a specific property value.
     *
     * @param value    the property value represented by this variable
     * @param name     the variable name
     * @param supplier the supplier for the acceptable values
     */
    public EditablePropertyValue(PropertyValue value, String name, Supplier<Collection<PropertyValue>> supplier) {
        super(value, name);
        this.supplier = supplier;
    }

//==============================================================================
// IEditableVariable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The default implementation returns a new instance of {@link CheckBoxVariableUI}.
     */
    @Override
    public PropertyValueVariableUI generateVariableUI() {
        return new PropertyValueVariableUI(this);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a collection of acceptable values for this variable.
     *
     * @return the collection of acceptable values
     */
    public Collection<PropertyValue> getAcceptableValues() {
        if (supplier == null) {
            return acceptableValues;
        }
        return supplier.get();
    }

}
