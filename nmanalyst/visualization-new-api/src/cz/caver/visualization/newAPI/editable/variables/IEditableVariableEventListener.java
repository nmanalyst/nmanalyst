package cz.caver.visualization.newAPI.editable.variables;

import cz.caver.core.events.IGenericEventListener;

/**
 * The interface designed for receiving events that were fired by classes implementing {@link IEditableVariable}
 * interface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IEditableVariableEventListener extends IGenericEventListener {

    /**
     * Invoked when the value stored within a variable is changed.
     *
     * @param variable the variable whose value was changed
     */
    public void onVariableValueChanged(IEditableVariable<?> variable);
}
