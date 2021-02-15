package cz.visitlab.visualization.editable.variables;

import cz.visitlab.visualization.editable.ui.SpinnerVariableUI;

/**
 * The editable variable that represents a number.
 *
 * @param <T> the type of the number that can be stored in this editable variable
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class EditableNumber<T extends Number & Comparable> extends AbstractEditableVariable<T> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditableNumber} with a custom name that represents a specific integer value.
     *
     * @param value the numerical value represented by this variable
     * @param name  the variable name
     */
    public EditableNumber(T value, String name) {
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
    public abstract T min();

    /**
     * Returns a maximum value this variable can take.
     *
     * @return the maximum value
     *
     */
    public abstract T max();

    /**
     * Returns a step that will be used by a spinner when modifying this variable in the settings.
     *
     * @return the maximum value
     *
     */
    public abstract T step();

//==============================================================================
// IEditableVariable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The default implementation returns a new instance of {@link SpinnerVariableUI}.
     */
    @Override
    public SpinnerVariableUI<T> generateVariableUI() {
        return new SpinnerVariableUI<>(this);
    }

}
