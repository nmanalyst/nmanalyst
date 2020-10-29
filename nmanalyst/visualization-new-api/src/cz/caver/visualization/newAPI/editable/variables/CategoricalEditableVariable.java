package cz.caver.visualization.newAPI.editable.variables;

import cz.caver.visualization.newAPI.editable.ui.AbstractVariableUI;
import cz.caver.visualization.newAPI.editable.ui.LabeledVariableUI;
import cz.caver.visualization.newAPI.editable.ui.ComboBoxVariableUI;
import java.util.Collection;
import lombok.NonNull;

/**
 * The editable variable representing values that can take one of the predefined values. This variable are represented
 * by {@link ComboBoxVariableUI} component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of the value that can be stored in this editable variable
 */
public abstract class CategoricalEditableVariable<T> extends AbstractEditableVariable<T> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractEditableVariable} with a specific value and name.
     *
     * @param value the variable value
     * @param name  the variable name
     */
    public CategoricalEditableVariable(@NonNull T value, @NonNull String name) {
        super(value, name);
    }

//==============================================================================
// AbstractEditableVariable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The implementation returns an instance of {@link ComboBoxVariableUI} component.
     */
    @Override
    public ComboBoxVariableUI<T> generateVariableUI() {
        return new ComboBoxVariableUI<T>(this);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a collection of acceptable values for this variable.
     *
     * @return the collection of acceptable values
     */
    public abstract Collection<T> getAcceptableValues();
}
