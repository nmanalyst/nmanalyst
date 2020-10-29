package cz.caver.visualization.newAPI.editable.variables;

import cz.caver.visualization.newAPI.editable.ui.AbstractVariableUI;
import cz.caver.visualization.newAPI.editable.ui.LabeledVariableUI;
import cz.caver.visualization.newAPI.editable.ui.CheckBoxVariableUI;

/**
 * The editable variable that can represent an integer.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditableBoolean extends AbstractEditableVariable<Boolean> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ExposableIntegerVariable} with a custom name that represents a specific boolean value.
     *
     * @param value the boolean value represented by this variable
     * @param name  the variable name
     */
    public EditableBoolean(boolean value, String name) {
        super(value, name);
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
    public CheckBoxVariableUI generateVariableUI() {
        return new CheckBoxVariableUI(this);
    }

}
