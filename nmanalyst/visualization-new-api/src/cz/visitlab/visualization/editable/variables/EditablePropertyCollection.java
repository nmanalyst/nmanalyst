package cz.visitlab.visualization.editable.variables;

import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.properties.IPropertyID;
import java.util.Collection;
import java.util.function.Supplier;
import lombok.NonNull;

/**
 * The editable variable that can represent a collection of properties.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditablePropertyCollection extends AbstractEditableCollection<IPropertyID> {

    /**
     * The available properties supplier used to generate acceptable values.
     */
    protected Supplier<Collection<? extends IPropertyID>> properties;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditablePropertyCollection} with a custom name that represents a specific collection of
     * properties. The list of acceptable values is extracted from a specified data view.
     *
     * @param values   the collection of properties represented by this variable
     * @param name     the variable name
     * @param supplier the available properties supplier
     */
    public EditablePropertyCollection(@NonNull Collection<IPropertyID> values, @NonNull String name, @NonNull Supplier<Collection<? extends IPropertyID>> supplier) {
        super(values, name);
        this.properties = supplier;
    }

//==============================================================================
// AbstractEditableCollection
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked an instance of {@link EditableProperty} will be returned.
     */
    @Override
    protected IEditableVariable<IPropertyID> generateEditableVariable(@NonNull IPropertyID value, @NonNull String name, int index) {
        return new EditableProperty(value, name + " #" + index, properties);
    }

}
