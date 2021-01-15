package cz.visitlab.visualization.editable.variables;

import cz.visitlab.visualization.editable.ui.SpinnerVariableUI;

/**
 * The editable variable that can represent a double value.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditableDouble extends EditableNumber<Double> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditableDouble} with a custom name that represents a specific integer value.
     *
     * @param value the double value represented by this variable
     * @param name  the variable name
     */
    public EditableDouble(Double value, String name) {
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
    public Double min() {
        return Double.NEGATIVE_INFINITY;
    }

    /**
     * Returns a maximum value this variable can take.
     *
     * @return the maximum value
     *
     */
    public Double max() {
        return Double.POSITIVE_INFINITY;
    }

    /**
     * Returns a step that will be used in by a spinner when modifying this variable in the settings.
     *
     * @return the maximum value
     *
     */
    public Double step() {
        return 0.1;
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
        return new SpinnerVariableUI<Double>(this);
    }

}
