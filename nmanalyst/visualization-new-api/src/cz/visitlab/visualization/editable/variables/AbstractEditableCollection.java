package cz.visitlab.visualization.editable.variables;

import cz.visitlab.visualization.editable.ui.AbstractVariableUI;
import cz.visitlab.visualization.editable.ui.CollectionVariableUI;
import cz.visitlab.visualization.properties.IPropertyID;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import lombok.NonNull;

/**
 * The base implementation of the {@link IEditableVariable} interface allowing to store multiple different values at the
 * same time.
 *
 * @param <T> the type of the value that can be stored in this editable variable
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractEditableCollection<T> extends AbstractEditableVariable<Collection<T>> implements IEditableVariableEventListener {

    /**
     * The list of variables for each of the values within the collection.
     */
    List<IEditableVariable<T>> variables = new ArrayList<>();
    /**
     * The supplier used to generate the acceptable values.
     */
    protected Supplier<Collection<? extends IPropertyID>> properties;

    /**
     * Constructs a new {@link AbstractEditableCollection} for a specific collection of values. This constructor allows
     * to set a custom name for the variable. The constructor automatically generates additional variables for each
     * value in the collection by calling {@link #generateVariables()} method.
     *
     * @param values the the collection of values represented by this variable
     * @param name   the variable name
     */
    public AbstractEditableCollection(@NonNull Collection<T> values, @NonNull String name) {
        super(values, name);
        generateVariables();
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Generates the variables forming this collection.
     */
    protected void generateVariables() {
        variables.clear();
        int index = 0;
        for (T value : get()) {
            IEditableVariable<T> editable = generateEditableVariable(value, name, ++index);
            editable.registerListener(this);
            variables.add(editable);
        }
    }

//==============================================================================
// AbstractEditableVariable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The default implementation returns a new instance of {@link CollectionVariableUI}.
     */
    @Override
    public AbstractVariableUI<?> generateVariableUI() {
        return new CollectionVariableUI(this);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Additionally it also generates additional variables for each value in the collection by calling
     * {@link #generateVariables()} method.
     */
    @Override
    public void set(@NonNull Collection<T> value) {
        this.disableBroadcast(); // suspend notifications - the notification will be fired later
        super.set(value);
        this.restoreBroadcast(); // restore notifications
        generateVariables();
        IEditableVariableEventListener.fireVariableChanged(this);
    }
//==============================================================================
// IEditableVariableEventListener
//==============================================================================

    /**
     * {@inheritDoc}
     * <p>
     * The method is invoked when some of the generated variables is modified. When invoked the values withing this
     * variable are updated.
     */
    @Override
    public void onVariableValueChanged(IEditableVariable<?> variable) {
        Collection<T> collection = new ArrayList<>(); // TODO make the whole thing array list?
        for (IEditableVariable<T> var : variables) {
            collection.add(var.get());
        }
        // we cannot use set method as we do not wan to regenerate the variables at this moment 
        this.value = collection;
        synchronize();
        IEditableVariableEventListener.fireVariableChanged(this);
    }
//==============================================================================
// Getters & Setters
//==============================================================================

    /**
     * Returns variables for the collection of values stored within this variables.
     *
     * @return the generated variables
     */
    public Collection<IEditableVariable<T>> getVariables() {
        return variables;
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Generates a custom variable for a particular value. By default the method receives the name of this collection
     * variable and the index of the value within the collection.
     *
     * @param value the value for which a variable should be generated
     * @param name  the name of this collection variable
     * @param index the index of the value within the collection
     *
     * @return the generated variable
     */
    protected abstract IEditableVariable<T> generateEditableVariable(T value, String name, int index);

}
