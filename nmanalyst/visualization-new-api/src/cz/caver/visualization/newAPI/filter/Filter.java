package cz.caver.visualization.newAPI.filter;

import cz.caver.visualization.newAPI.dataitem.IDataItem;

/**
 * The base class for all filters. The filters are typically used to generate filter data items within a data view.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class Filter {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The filter type.
     */
    protected FilterType type;
    /**
     * The filter operation type that defines the filter behavior.
     */
    protected FilterOperation operation;
    /**
     * The flag determining if the filter will override previously set filters. This can be used for instance in cases
     * the user wants to filter out previously fixed items.
     */
    protected boolean override;
    /**
     * The flag determining if the filter is active.
     */
    protected boolean active;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link Filter} with a specific type and operation.
     *
     * @param type      the filter type
     * @param operation the filter operation type
     */
    public Filter(FilterType type, FilterOperation operation) {
        this.type = type;
        this.operation = operation;
        this.active = true;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the filter type.
     *
     * @return the filter type
     */
    public FilterType getType() {
        return type;
    }

    /**
     * Returns the filter operation.
     *
     * @return the operation
     */
    public FilterOperation getOperation() {
        return operation;
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Checks if a data item is affected by this filter.
     *
     * @param item the data item to check
     *
     * @return {@code true} if the data item is affected; {@code} false otherwise
     */
    public abstract boolean affects(IDataItem item);

    /**
     * Checks if the filter should be ignored on a specified data item.
     *
     * @param item the data item to check
     *
     * @return {@code true} if the filter should be ignored for the data item; {@code} false otherwise
     */
    public abstract boolean ignore(IDataItem item);

//    public boolean isActive() {
//        return active;
//    }
//
//    public void setActive(boolean active) {
//        this.active = active;
//    }
//
//    public boolean isOverride() {
//        return override;
//    }
//
//
//    public Set<T> getFilteredItems() {
//        return filteredItems;
//    }
//
}
