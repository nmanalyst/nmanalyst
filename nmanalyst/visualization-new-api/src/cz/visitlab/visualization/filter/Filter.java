package cz.visitlab.visualization.filter;

import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.dataitem.IDataItem;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 * The base class for all filters. The filters are typically used to generate filter data items within a data view.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class Filter {

//==============================================================================
// Default Fitler
//==============================================================================
    /**
     * The default filter that does not affect anything.
     */
    public static Filter NO_FILTER = new Filter(FilterType.SYSTEM, FilterOperation.FIX) {
        /**
         * {@inheritDoc}
         */
        @Override
        public boolean affects(IDataItem item) {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean ignore(IDataItem item) {
            return true;
        }
    };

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
    //protected boolean override;
    /**
     * The flag determining if the filter is active.
     */
    //protected boolean active;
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
        //this.active = true;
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
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two filters are considered to be the same if they have the same {@link #type} and {@link #operation}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            Filter rhs = (Filter) obj;
            return new EqualsBuilder()
                    .append(this.type, rhs.type)
                    .append(this.operation, this.operation);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link #type} and {@link #operation}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .append(this.type)
                .append(this.operation)
                .toHashCode();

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
}
