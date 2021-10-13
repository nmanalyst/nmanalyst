package cz.visitlab.visualization.editable.variables;

import cz.visitlab.visualization.editable.ui.SpinnerVariableUI;
import java.util.HashSet;

/**
 * The editable variable that represents a number.
 *
 * @param <T> the type of the number that can be stored in this editable variable
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class EditableNumber<T extends Number & Comparable> extends AbstractEditableVariable<T> implements IEditableVariableEventListener {
//==============================================================================
// Variables
//==============================================================================
    protected final HashSet<IEditableVariable<T>> linkedAsSum = new HashSet<>();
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

    /**
     * Links a specified variables such that when some of them is updated this variable will be a sum of all of them.
     *
     * @param variables the variables to link
     */
    public void linkAsSum(IEditableVariable<T>... variables) {
        for (IEditableVariable<T> variable : variables) {
            linkedAsSum.add(variable);
            variable.registerListener(this);
        }
    }

    /**
     * Computes a sum of all variables that were linked to this variable using {@link linkAsSum} method.
     *
     * @return the sum of linked variables
     */
    protected abstract T getLinkedSum();

//==============================================================================
// IEditableVariableEventListener
//==============================================================================
    @Override
    public void onVariableValueChanged(IEditableVariable<?> variable) {
        if (linkedAsSum.contains(variable)) {
            set(getLinkedSum());
        }
    }

}
