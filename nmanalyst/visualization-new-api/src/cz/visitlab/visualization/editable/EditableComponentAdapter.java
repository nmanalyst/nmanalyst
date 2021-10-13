package cz.visitlab.visualization.editable;

import cz.visitlab.core.events.NotificationBroadcasterAdapter;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import cz.visitlab.visualization.editable.variables.IEditableVariableEventListener;
import lombok.NonNull;

/**
 * The default implementation of {@link IEditableComponent} interface that can be used as a base for all components that
 * can expose editable variables.
 * <p>
 * This implementation provides means to define and change the name that will be used for this editable component. It
 * allows to expose (or remove already exposed) variables and register listeners (typically instances of
 * {@link IEditableEventListener}) that will be notified when any of the exposed variables is modified.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditableComponentAdapter extends NotificationBroadcasterAdapter implements IEditableComponent, IEditableVariableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The human readable name of this editable.
     */
    private String name;
    /**
     * The set of exposed variables. The order of the variables defines their appearance in the settings panel (assuming
     * the default implementation).
     */
    protected final LinkedHashSet<IEditableVariable<?>> variables = new LinkedHashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditableClassAdapter} with a specific name.
     *
     * @param name the editable name
     */
    public EditableComponentAdapter(@NonNull String name) {
        this.name = name;
    }

//==============================================================================
// IEditableClass
//==============================================================================    
    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return name;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setName(@NonNull String name) {
        this.name = name;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<IEditableVariable<?>> getExposedVariables() {
        return variables;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Exposes a new variable for a user to modify.
     *
     * @param variable the variable to be exposed
     */
    public void exposeVariable(@NonNull IEditableVariable<?> variable) {
        variables.add(variable);
        variable.registerListener(this);
    }

    /**
     * Removes previously exposed variable.
     *
     * @param variable the variable to be removed
     */
    public void removeVariable(@NonNull IEditableVariable<?> variable) {
        variables.remove(variable);
        variable.removeListener(this);
    }

//==============================================================================
// IEditableVariableEventListener
//==============================================================================    
    /**
     * {@inheritDoc}
     * <p>
     * Notifies all listeners that a variable registered with this adapter was modified.
     */
    @Override
    public void onVariableValueChanged(IEditableVariable<?> variable) {
        IEditableEventListener.fireEditableVariablesModified(this, Arrays.asList(variable));
    }
}
