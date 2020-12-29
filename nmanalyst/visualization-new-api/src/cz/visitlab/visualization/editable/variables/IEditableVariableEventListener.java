package cz.visitlab.visualization.editable.variables;

import cz.visitlab.core.events.IGenericEventListener;
import lombok.NonNull;

/**
 * The interface designed for receiving events that were fired by classes implementing {@link IEditableVariable}
 * interface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IEditableVariableEventListener extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when the value stored within a variable was changed.
     *
     * @param variable the variable whose value was changed
     */
    public void onVariableValueChanged(IEditableVariable<?> variable);

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners that a property value of a data item has changed. The specified {@code item} is considered
     * to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #getNotify()} called on the {@code item} returns {@code true}.
     *
     * @param item     the data items that was modified
     * @param property the property that was modified
     */
//==============================================================================
// Events
//============================================================================== 
    /**
     * Notifies all listeners that the value stored within a variable was changed. The specified {@code variable} is
     * considered to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #getNotify()} called on the {@code variable} returns {@code true}.
     *
     * @param variable the variable that was modified
     */
    public static void fireVariableChanged(@NonNull IEditableVariable<?> variable) {
        if (variable.canBroadcast()) {
            variable.getSpecificListeners(IEditableVariableEventListener.class).forEach((listener) -> {
                listener.onVariableValueChanged(variable);
            });
        }
    }
}
