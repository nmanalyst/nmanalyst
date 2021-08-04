package cz.visitlab.visualization.editable;

import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.util.Collection;
import lombok.NonNull;

/**
 * The interface representing a component which is able to listen and react to events relevant to the instances of
 * {@link IEditableComponent}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IEditableEventListener extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when variables of some {@link IEditableComponent} has been modified.
     *
     * @param editable  the editable class responsible for the event invocation
     * @param variables the variables that were modified
     */
    public void onEditableVariablesModified(IEditableComponent editable, Collection<IEditableVariable<?>> variables);

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners that variables of some {@link IEditableComponent} has been modified. The specified
     * {@code editable} is considered to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the {@code editable} returns {@code true} and
     * {@code variables} is not empty.
     *
     * @param editable  the editable class responsible for the event invocation
     * @param variables the variables that were modified
     */
    public static void fireEditableVariablesModified(@NonNull IEditableComponent editable, @NonNull Collection<IEditableVariable<?>> variables) {
        if (editable.canBroadcast() && !variables.isEmpty()) {
            editable.getSpecificListeners(IEditableEventListener.class)
                    .forEach((listener) -> {
                        listener.onEditableVariablesModified(editable, variables);
                    });
        }
    }
}
