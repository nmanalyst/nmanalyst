package cz.caver.visualization.newAPI.editable.variables;

import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.Property;
import cz.caver.visualization.newAPI.properties.PropertyController;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import lombok.NonNull;

/**
 * The editable variable that can represent a property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditableProperty extends CategoricalEditableVariable<IPropertyID> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The data container supplier. The container is used to generate the acceptable values.
     */
    protected Supplier<IDataContainer<? extends IDataItem>> container;
    /**
     * Required class of the property values.
     */
    protected Class<? extends Property> clazz;
    /**
     * *
     * if {@code true} the variable can be also null
     */
    protected boolean nullable = false;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditableProperty} with a custom name that represents a specific property. The list of
     * acceptable values is extracted from a data container provided by a supplier.
     *
     * @param value    the property represented by this variable
     * @param name     the variable name
     * @param supplier the data container supplier
     */
    public EditableProperty(@NonNull IPropertyID value, @NonNull String name, @NonNull Supplier<IDataContainer<? extends IDataItem>> supplier) {
        this(value, name, supplier, Property.class, false);
    }

    /**
     * Constructs a new {@link EditableProperty} with a custom name that represents a specific property. The list of
     * acceptable values is extracted from a data container provided by a supplier. Additionally it is possible to specify
     * whether the variable accepts {@link SpecialPropertyID.NONE} property.
     *
     * @param value    the property represented by this variable
     * @param name     the variable name
     * @param supplier the data container supplier
     * @param nullable if {@code true} the variable can be also null
     */
    public EditableProperty(@NonNull IPropertyID value, @NonNull String name, @NonNull Supplier<IDataContainer<? extends IDataItem>> supplier, boolean nullable) {
        this(value, name, supplier, Property.class, nullable);
    }

    /**
     * Constructs a new {@link EditableProperty} with a custom name that represents a specific property. The list of
     * acceptable values is extracted from a data container provided by a supplier. This constructor also allows to specify
     * the type of the properties that are allowed among the acceptable values. Additionally it is possible to specify
     * whether the variable accepts {@link SpecialPropertyID.NONE} property.
     *
     * @param value    the property represented by this variable
     * @param name     the variable name
     * @param supplier the data container supplier
     * @param clazz    the class of properties that are acceptable among the values
     * @param nullable if {@code true} the variable can be also SpecialPropertyID.NONE
     *
     * @throws IllegalArgumentException if the property assigned to {@code value} is not an instance of {@code clazz}
     * @throws IllegalArgumentException if the {@code value} is {@link SpecialPropertyID.NONE} but the {@code nullable}
     *                                  is {@code false}
     */
    public EditableProperty(
            @NonNull IPropertyID value,
            @NonNull String name,
            @NonNull Supplier<IDataContainer<? extends IDataItem>> supplier,
            @NonNull Class<? extends Property> clazz,
            boolean nullable) {
        super(PropertyController.getDefault().requireSpecificProperty(value, clazz), name);

        if (!nullable && value == SpecialPropertyID.NONE) {
            throw new IllegalArgumentException("The NONE property is not allowed on non-nullable variables.");
        }
        this.container = supplier;
        this.clazz = clazz;
        this.nullable = nullable;
    }
//==============================================================================
// CategoricalEditableVariable
//==============================================================================

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<IPropertyID> getAcceptableValues() {
        List<IPropertyID> values = new ArrayList<>();

        if (nullable) {
            values.add(SpecialPropertyID.NONE);
        }
        for (IPropertyID property : container.get().getDataItemsProperties()) {
            if (clazz.isInstance(PropertyController.getDefault().getProperty(property))) {
                values.add(property);
            }
        }
        return values;
    }
}
