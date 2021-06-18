package cz.visitlab.visualization.editable.variables;

import cz.visitlab.visualization.editable.ui.CheckBoxVariableUI;
import cz.visitlab.visualization.editable.ui.PropertyValueVariableUI;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Supplier;

/**
 * The editable variable that can represent an integer.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditablePropertyValue extends AbstractEditableVariable<PropertyValue> {

    /**
     * The supplier for the acceptable values.
     */
    protected Supplier<Collection<PropertyValue>> accetableValues;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ExposableIntegerVariable} with a custom name that represents a specific boolean value.
     *
     * @param value the property value represented by this variable
     * @param name  the variable name
     */
    public EditablePropertyValue(PropertyValue value, String name) {
        super(value, name);
    }

    /**
     * Constructs a new {@link ExposableIntegerVariable} with a custom name that represents a specific boolean value.
     *
     * @param value           the property value represented by this variable
     * @param name            the variable name
     * @param accetableValues the supplier for the acceptable values
     */
    public EditablePropertyValue(PropertyValue value, String name, Supplier<Collection<PropertyValue>> accetableValues) {
        super(value, name);
        this.accetableValues = accetableValues;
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
        if (accetableValues == null) {
            return Collections.EMPTY_LIST;
        }
        return accetableValues.get();
    }

}
