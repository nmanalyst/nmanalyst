package cz.caver.visualization.newAPI.filter.system;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.filter.Filter;
import cz.caver.visualization.newAPI.filter.FilterOperation;
import cz.caver.visualization.newAPI.filter.FilterType;
import lombok.NonNull;

/**
 * The class filter is a special system type of {@link Filter} that can filter data items based on their actual Java
 * class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ClassFilter extends Filter {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The class that should be used by this filter
     */
    final Class<? extends IDataItem> clazz;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ClassFilter} for a specified class. This constructor uses
     * {@link FilterOperation.REMOVE_COMPLEMENT} as the filter operation.
     *
     * @param clazz     the item class
     * @param operation the filter operation type
     */
    public ClassFilter(@NonNull Class<? extends IDataItem> clazz) {
        super(FilterType.SYSTEM, FilterOperation.REMOVE_COMPLEMENT);
        this.clazz = clazz;
    }

    /**
     * Constructs a new {@link ClassFilter} for a specified class and corresponding filter operation.
     *
     * @param clazz     the item class
     * @param operation the filter operation type
     */
    public ClassFilter(@NonNull Class<? extends IDataItem> clazz, @NonNull FilterOperation operation) {
        super(FilterType.SYSTEM, operation);
        this.clazz = clazz;
    }

//==============================================================================
// Filter
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method tests if the filter class is either the same as, or is a superclass of, the item class.
     */
    @Override
    public boolean affects(@NonNull IDataItem item) {
        return clazz.isAssignableFrom(item.getClass());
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
