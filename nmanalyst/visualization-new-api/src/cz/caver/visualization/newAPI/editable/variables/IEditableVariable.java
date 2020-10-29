package cz.caver.visualization.newAPI.editable.variables;

import cz.caver.core.events.INotificationBroadcaster;
import cz.caver.visualization.newAPI.editable.ui.AbstractVariableUI;
import lombok.NonNull;

/**
 * The common interface for variables that can be exposed to UI withing the visualization framework and edited.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of the values that can be stored in this editable variable
 */
public interface IEditableVariable<T> extends INotificationBroadcaster {

    /**
     * Returns the actual value stored in this variable.
     *
     * @return the value
     *
     */
    public T get();

    /**
     * Sets a new value for this variable.
     *
     * @param value the value to be set
     *
     */
    public void set(T value);

    /**
     * Creates a link between this and another variable. The linked variables are updated to the same value when one of
     * them is changed.
     *
     * @param variable the other variable to be linked
     */
    public void link(IEditableVariable<T> variable);

    /**
     * Breaks a link between this and another variable. When the link is broken the variables will no longer be updated
     * to the same value.
     *
     * @param variable the other variable
     */
    public void unlink(IEditableVariable<T> variable);

    /**
     * Breaks links between this and all other variables. When the link is broken the variables will no longer be
     * updated to the same values.
     */
    public void unlinkAll();

    /**
     * Returns a human readable name of this variable that can be depicted in the UI.
     *
     * @return the variable name
     */
    public String getName();

    /**
     * Generates the UI component that can be used to modify this variable.
     *
     * @return the UI component
     */
    public AbstractVariableUI<?> generateVariableUI();

//==============================================================================
// Events
//============================================================================== 
    /**
     * Notifies all listeners that the value of this variable has changed.
     * <p>
     * The notification happens only if the {@link #getNotify()} returns {@code true}.
     *
     * @param variable the variable that was modified
     */
    public default void fireVariableChanged(@NonNull IEditableVariable<?> variable) {
        if (getNotify()) {
            getSpecificListeners(IEditableVariableEventListener.class).forEach((listener) -> {
                listener.onVariableValueChanged(variable);
            });
        }
    }
}
