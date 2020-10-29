package cz.caver.visualization.newAPI.editable.variables;

import cz.caver.visualization.newAPI.editable.ui.AbstractVariableUI;
import cz.caver.visualization.newAPI.editable.ui.LabeledVariableUI;
import cz.caver.visualization.newAPI.editable.ui.SpinnerVariableUI;

/**
 * The editable variable that can represent an integer.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditableInteger extends AbstractEditableVariable<Integer> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ExposableIntegerVariable} with a custom name that represents a specific integer value.
     *
     * @param value the integer value represented by this variable
     * @param name  the variable name
     */
    public EditableInteger(Integer value, String name) {
        super(value, name);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a minimum value this variable can take.
     *
     * @return the minimum value
     *
     */
    public Integer min() {
        return 0;
    }

    /**
     * Returns a maximum value this variable can take.
     *
     * @return the maximum value
     *
     */
    public Integer max() {
        return Integer.MAX_VALUE;
    }

    /**
     * Returns a step that will be used in by a spinner when modifying this variable in the settings.
     *
     * @return the maximum value
     *
     */
    public Integer step() {
        return 1;
    }

//==============================================================================
// IEditableVariable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The default implementation returns a new instance of {@link SpinnerVariableUI}.
     */
    @Override
    public SpinnerVariableUI generateVariableUI() {
        return new SpinnerVariableUI(this);
    }

}
