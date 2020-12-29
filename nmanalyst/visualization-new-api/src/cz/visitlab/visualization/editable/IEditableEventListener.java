package cz.visitlab.visualization.editable;

import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.util.Collection;
import lombok.NonNull;

/**
 * The interface representing a component which is able to listen and react to events relevant to the instances of
 * {@link IEditableClass}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IEditableEventListener extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when variables of some {@link IEditableClass} has been modified.
     *
     * @param editable  the editable class responsible for the event invocation
     * @param variables the collection of variables that were modified
     */
    public void onEditableVariablesModified(IEditableClass editable, Collection<IEditableVariable<?>> variables);

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners that variables of some {@link IEditableClass} has been modified. The specified
     * {@code editable} is considered to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #getNotify()} called on the {@code editable} returns {@code true} and
     * {@code variables} is not empty.
     *
     * @param editable  the editable class responsible for the event invocation
     * @param variables the collection of variables that were modified
     */
    public static void fireEditableVariablesModified(@NonNull IEditableClass editable, @NonNull Collection<IEditableVariable<?>> variables) {
        if (editable.getNotify() && !variables.isEmpty()) {
            editable.getSpecificListeners(IEditableEventListener.class)
                    .forEach((listener) -> {
                        listener.onEditableVariablesModified(editable, variables);
                    });
        }
    }
}
