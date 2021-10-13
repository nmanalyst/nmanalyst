package cz.visitlab.visualization.editable;

import cz.visitlab.core.events.INotificationBroadcaster;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.util.Collection;

/**
 * The common interface for all classes that can expose variables which can be modified by a user.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IEditableComponent extends INotificationBroadcaster {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Returns a human readable name of this editable component.
     *
     * @return the name
     */
    public String getName();

    /**
     * Sets a new human readable name for this editable component.
     *
     * @param name the name to set
     */
    public void setName(String name);

    /**
     * Returns exposed variables that can be modified by a user.
     *
     * @return the exposed variables
     */
    public Collection<IEditableVariable<?>> getExposedVariables();
}
