package cz.caver.visualization.newAPI.filter.system;

import cz.caver.visualization.newAPI.dataitem.ComposedDataItem;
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
     * @param clazz the item class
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
     * The method tests if the filter class is either the same as, or is a superclass of, the item class. Note that if
     * the item is composed of other items, also the source data items are considered. Such {@link ComposedDataItem} is
     * considered to be affected if any of the source data items is of the specified class.
     */
    @Override
    public boolean affects(@NonNull IDataItem item) {
        /*if (item instanceof ComposedDataItem) {
            for (IDataItem source : ((ComposedDataItem) item).getSrouces()) {
                if (affects(source)) {
                    return true;
                }
            }
            return false;
        } else {
            return clazz.isAssignableFrom(item.getClass());
        }*/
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

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Returns a class being used by this filter.
     *
     * @return the class being used by this filter
     */
    public Class<? extends IDataItem> getClazz() {
        return clazz;
    }

}
