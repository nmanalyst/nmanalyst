package cz.visitlab.visualization.editable.variables;

import cz.visitlab.core.events.INotificationBroadcaster;
import cz.visitlab.visualization.editable.ui.AbstractVariableUI;

/**
 * The common interface for variables that can be exposed to UI withing the visualization framework and edited.
 *
 * @param <T> the type of the values that can be stored in this editable variable
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IEditableVariable<T> extends INotificationBroadcaster {

//==============================================================================
// Interface Methods
//==============================================================================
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
     * Creates a link between this and another variable. The linked variables are updated to the same values when one of
     * them is changed.
     *
     * @param variable the other variable to be linked
     */
    public void link(IEditableVariable<T> variable);

    /**
     * Breaks a link between this and another variable. When the link is broken the variables will no longer be updated
     * to the same values.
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
     * Returns the human readable name of this variable that can be depicted in the UI.
     *
     * @return the variable name
     */
    public String getName();

    /**
     * Sets a new human readable name for this variable that can be depicted in the UI.
     *
     * @param name the variable name
     */
    public void setName(String name);

    /**
     * Generates the UI component that can be used to modify this variable.
     *
     * @return the UI component
     */
    public AbstractVariableUI<?> generateVariableUI();
}
