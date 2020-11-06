package cz.caver.visualization.newAPI.editable.variables;

import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.properties.IPropertyID;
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
     * The data view supplier.
     */
    protected Supplier<IDataContainer<? extends IDataItem>> view;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditablePropertyCollection} with a custom name that represents a specific collection of
     * properties. The list of acceptable values is extracted from a specified data view.
     *
     * @param values   the collection of properties represented by this variable
     * @param supplier the data view supplier
     * @param name     the variable name
     */
    public EditablePropertyCollection(@NonNull Collection<IPropertyID> values, @NonNull String name, @NonNull Supplier<IDataContainer<? extends IDataItem>> supplier) {
        super(values, name);
        this.view = supplier;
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
        return new EditableProperty(value, name + " #" + index, view);
    }

}
