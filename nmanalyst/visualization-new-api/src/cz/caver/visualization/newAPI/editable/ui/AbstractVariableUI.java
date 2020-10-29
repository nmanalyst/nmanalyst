package cz.caver.visualization.newAPI.editable.ui;

import javax.swing.JPanel;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariableEventListener;
import lombok.NonNull;

/**
 * The base class for all UI components that can be used to modify instances of {@link IEditableVariable} interface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of editable variable that can be modified via this UI component
 */
public abstract class AbstractVariableUI<T extends IEditableVariable<?>> extends JPanel implements IEditableVariableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The editable variable being modified by this UI component.
     */
    protected final T variable;

//==============================================================================
// Constructors
//==============================================================================    
    /**
     * Constructs a new {@link AbstractVariableUI} for a specific variable.
     *
     * @param variable the editable variable that will be modified via this UI component
     */
    public AbstractVariableUI(@NonNull T variable) {
        this.variable = variable;
        this.variable.registerListener(this);
    }

//==============================================================================
// IEditableVariableEventListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the depicted value will be updated based on the assigned variable.
     */
    @Override
    public void onVariableValueChanged(IEditableVariable<?> variable) {
        updateUIFromVariable();
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Updates the UI components based on the current value of the linked variable.
     */
    protected abstract void updateUIFromVariable();

}
