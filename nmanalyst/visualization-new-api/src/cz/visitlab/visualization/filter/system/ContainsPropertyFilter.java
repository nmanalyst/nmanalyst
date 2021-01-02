package cz.visitlab.visualization.filter.system;

import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.filter.Filter;
import cz.visitlab.visualization.filter.FilterOperation;
import cz.visitlab.visualization.filter.FilterType;
import cz.visitlab.visualization.properties.IPropertyID;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import lombok.NonNull;

/**
 * The class filter is a special system type of {@link Filter} that can filter data items based on whether they have
 * specified collection of properties.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ContainsPropertyFilter extends Filter {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The set of properties that an item has to have to be recognized by this filter.
     */
    final HashSet<IPropertyID> properties = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ContainsPropertyFilter} for a collection of properties specified by individual arguments.
     * This constructor uses {@link FilterOperation.REMOVE_COMPLEMENT} as the filter operation.
     *
     * @param properties the collection of properties imposed by this filter
     */
    public ContainsPropertyFilter(@NonNull IPropertyID... properties) {
        this(Arrays.asList(properties), FilterOperation.REMOVE_COMPLEMENT);
    }

    /**
     * Constructs a new {@link ContainsPropertyFilter} for a collection of properties. This constructor uses
     * {@link FilterOperation.REMOVE_COMPLEMENT} as the filter operation.
     *
     * @param properties the collection of properties imposed by this filter
     */
    public ContainsPropertyFilter(@NonNull Collection<IPropertyID> properties) {
        this(properties, FilterOperation.REMOVE_COMPLEMENT);
    }

    /**
     * Constructs a new {@link ContainsPropertyFilter} for a specified collection of properties and corresponding filter
     * operation.
     *
     * @param properties the collection of properties imposed by this filter
     * @param operation  the filter operation type
     */
    public ContainsPropertyFilter(@NonNull Collection<IPropertyID> properties, @NonNull FilterOperation operation) {
        super(FilterType.SYSTEM, operation);
        this.properties.addAll(properties);
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Adds a new property that will be used by this filter.
     *
     * @param property the property to add
     */
    public void addProperty(@NonNull IPropertyID property) {
        properties.add(property);
    }

    /**
     * Adds a new collection of properties that will be used by this filter.
     *
     * @param properties the collection of properties to add
     */
    public void addProperty(@NonNull Collection<IPropertyID> properties) {
        properties.addAll(properties);
    }

    /**
     * Sets a new property that will be used by this filter. Note that the old properties will be replaced and no longer
     * used.
     *
     * @param property the property to be set
     */
    public void setProperty(@NonNull IPropertyID property) {
        properties.clear();
        properties.add(property);
    }

    /**
     * Sets a new collection of properties that will be used by this filter. Note that the old properties will be
     * replaced and no longer used.
     *
     * @param properties the collection of properties to be set
     */
    public void setProperties(@NonNull Collection<IPropertyID> properties) {
        this.properties.clear();
        this.properties.addAll(properties);
    }

//==============================================================================
// Filter
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method tests if the item posses the set of properties defined by this filter.
     */
    @Override
    public boolean affects(@NonNull IDataItem item) {
        return item.hasProperties(properties);
    }

    /**
     * {@inheritDoc}
     * <p>
     * This filter cannot be ignored.
     */
    @Override
    public boolean ignore(IDataItem item) {
        return false;
    }
}
