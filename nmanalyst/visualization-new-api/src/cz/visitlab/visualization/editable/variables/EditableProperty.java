package cz.visitlab.visualization.editable.variables;

import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.Property;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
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
     * The supplier of available properties used to generate acceptable values at runtime (can be {@code null}).
     */
    protected Supplier<Collection<? extends IPropertyID>> supplier = null;
    /**
     * The predefined collection of available properties (can be {@code null}).
     */
    protected Collection<IPropertyID> properties = Collections.EMPTY_SET;
    /**
     * Required class of the property values.
     */
    protected Class<? extends Property> clazz = Property.class;
    /**
     * if {@code true} the variable can be also {@link SpecialPropertyID#NONE}.
     */
    protected boolean nullable = false;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditableProperty} with a custom name that represents a specific property. This
     * constructors explicitly defines the acceptable properties.
     *
     * @param value      the property represented by this variable
     * @param name       the variable name
     * @param properties the predefined collection of available properties
     *
     */
    public EditableProperty(@NonNull IPropertyID value, @NonNull String name, @NonNull Collection<IPropertyID> properties) {
        super(value, name);
        this.properties = properties;
    }

    /**
     * Constructs a new {@link EditableProperty} with a custom name that represents a specific property. The acceptable
     * property values are extracted from a provided supplier.
     *
     * @param value    the property represented by this variable
     * @param name     the variable name
     * @param supplier the supplier of available properties
     */
    public EditableProperty(@NonNull IPropertyID value, @NonNull String name, @NonNull Supplier<Collection<? extends IPropertyID>> supplier) {
        this(value, name, supplier, Property.class, false);
    }

    /**
     * Constructs a new {@link EditableProperty} with a custom name that represents a specific property. The acceptable
     * properties are extracted from a provided supplier. Additionally, it is possible to specify whether the variable
     * accepts {@link SpecialPropertyID#NONE} property.
     *
     * @param value    the property represented by this variable
     * @param name     the variable name
     * @param supplier the supplier of available properties
     * @param nullable if {@code true} the variable can be also null
     */
    public EditableProperty(@NonNull IPropertyID value, @NonNull String name, @NonNull Supplier<Collection<? extends IPropertyID>> supplier, boolean nullable) {
        this(value, name, supplier, Property.class, nullable);
    }

    /**
     * Constructs a new {@link EditableProperty} with a custom name that represents a specific property. The acceptable
     * properties are extracted from a provided supplier at runtime. This constructor also allows to specify the type of
     * the properties that are allowed among the acceptable values. Additionally, it is possible to specify whether the
     * variable accepts {@link SpecialPropertyID#NONE} property.
     *
     * @param value    the property represented by this variable
     * @param name     the variable name
     * @param supplier the available properties supplier
     * @param clazz    the class of properties that are acceptable among the values
     * @param nullable if {@code true} the variable can be also SpecialPropertyID.NONE
     *
     * @throws IllegalArgumentException if the property assigned to {@code value} is not an instance of {@code clazz}
     * @throws IllegalArgumentException if the {@code value} is {@link SpecialPropertyID#NONE} but the {@code nullable}
     *                                  is {@code false}
     */
    public EditableProperty(
            @NonNull IPropertyID value,
            @NonNull String name,
            @NonNull Supplier<Collection<? extends IPropertyID>> supplier,
            @NonNull Class<? extends Property> clazz,
            boolean nullable) {
        super(PropertyController.getDefault().requireSpecificProperty(value, clazz), name);

        if (!nullable && value == SpecialPropertyID.NONE) {
            throw new IllegalArgumentException("The NONE property is not allowed on non-nullable variables.");
        }
        this.properties = null;
        this.supplier = supplier;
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
        if (supplier != null) {
            List<IPropertyID> values = new ArrayList<>();
            if (nullable) {
                values.add(SpecialPropertyID.NONE);
            }
            for (IPropertyID property : supplier.get()) {
                if (clazz.isInstance(PropertyController.getDefault().getProperty(property))) {
                    values.add(property);
                }
            }
            return values;
        } else {
            return properties;
        }
    }
}
