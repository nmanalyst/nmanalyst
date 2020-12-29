package cz.visitlab.visualization.editable;

import cz.visitlab.core.events.INotificationBroadcaster;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.util.Collection;
import lombok.NonNull;

/**
 * The common interface for all classes that can expose variables which can be modified by a user. The classes
 * implementing this interface can also register listeners (typically instances of {@link IEditableEventListener}) that
 * will be notified when any of the exposed variables is modified.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IEditableClass extends INotificationBroadcaster {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Returns a human readable name of this editable.
     *
     * @return the name of this editable
     */
    public String getName();

    /**
     * Returns a collection of exposed variables that can be modified by a user.
     *
     * @return the collection of exposed variables
     */
    public Collection<IEditableVariable<?>> getExposedVariables();
}
