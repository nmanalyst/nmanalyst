package cz.visitlab.visualization.editable.variables;

import cz.visitlab.core.events.NotificationBroadcasterAdapter;
import java.util.HashSet;
import lombok.NonNull;

/**
 * The default implementation of the {@link IEditableVariable} interface that provides functionality for setting and
 * storing the variable name and value. The generation of UI component is left to the child classes.
 *
 * @param <T> the type of the value that can be stored in this editable variable
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractEditableVariable<T> extends NotificationBroadcasterAdapter implements IEditableVariable<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The actual variable value.
     */
    protected T value;
    /**
     * The human readable name of this value.
     */
    protected final String name;
    /**
     * The set of linked variables that will be updated (to the same value) when this variable is changed.
     */
    protected final HashSet<IEditableVariable<T>> linked = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractExposableVariable} with a specific value and name.
     *
     * @param value the variable value
     * @param name  the variable name
     */
    public AbstractEditableVariable(@NonNull T value, @NonNull String name) {
        this.value = value;
        this.name = name;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Synchronizes the linked variables.
     */
    protected void synchronize() {
        for (IEditableVariable<T> variable : linked) {
            if (!variable.get().equals(value)) { // to break the infinite loop
                variable.set(value);
            }
        }
    }

//==============================================================================
// IEditableVariable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When the value is modified all listeners are notified about this change.
     */
    @Override
    public void set(@NonNull T value) {
        if (!this.value.equals(value)) {
            this.value = value;
            synchronize();
            IEditableVariableEventListener.fireVariableChanged(this);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public T get() {
        return value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void link(IEditableVariable<T> variable) {
        if (!linked.contains(variable)) { // to break the infinite loop
            linked.add(variable);
            variable.link(this);
            synchronize();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void unlink(IEditableVariable<T> variable) {
        if (linked.contains(variable)) { // to break the infinite loop
            linked.remove(variable);
            variable.unlink(this);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void unlinkAll() {
        while (!linked.isEmpty()) {
            unlink(linked.iterator().next());
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================    
    /**
     * Returns a human readable name of this variable.
     *
     * @return the variable name
     */
    @Override
    public String getName() {
        return name;
    }

}
