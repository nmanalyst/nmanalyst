package cz.caver.visualization.matrix;

import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.collections.NestedHashMap;
import java.util.logging.Level;

/**
 * The default implementation of the {@link IMatixDataset}
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items stored in this dataset
 */
public abstract class DefaultMatrixDataset<T extends IDataItem_OLD> extends DefaultDataset<T> implements IMatrixDataset<T> {

    /**
     * The lookup table for the data items using the pair of keys (order of
     * keys: row, colum).
     */
    private NestedHashMap<PropertyValue_OLD, PropertyValue_OLD, T> lookupTable;

    /**
     * Constructs a new dataset from the specified collection of data items.
     *
     * @param data the collection of data items that will be stored in this
     * dataset
     *
     * @throws IllegalArgumentException if {@code data} is {@code null}
     */
    public DefaultMatrixDataset(Collection<T> data) throws IllegalArgumentException {
        super(Assert.nonNullArgument(data, "data"));
    }

    public NestedHashMap<PropertyValue_OLD, PropertyValue_OLD, T> getLookupTable() {
        return lookupTable;
    }

    public void setLookupTable(NestedHashMap<PropertyValue_OLD, PropertyValue_OLD, T> lookupTable) {
        this.lookupTable = lookupTable;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This implementation is called from addDataItems so it solves the lookup
     * table also when adding all data items.
     */
    @Override
    public boolean addDataItem(T item, boolean updateAndNotify) {
        boolean result = super.addDataItem(item, updateAndNotify);

        if (lookupTable == null) {
            lookupTable = new NestedHashMap<>();
        }

        lookupTable.put(getRowKey(item), getColumnKey(item), item);
        return result;
    }

    /**
     * Overrides the parent's bulk add method to ensure the matrix-specific
     * lookup table is built after the parent has populated the main data list.
     * This is the definitive fix for the null lookupTable issue during
     * construction.
     *
     * @param items The collection of items to add.
     */
    @Override
    public void addDataItems(Collection<? extends T> items) {
        super.addDataItems(items);
        buildLookupTable();
    }

    /**
     * Builds the matrix-specific lookup table. This is the performance-critical
     * part.
     */
    private void buildLookupTable() {
        if (this.data == null || this.data.isEmpty()) {
            this.lookupTable = new NestedHashMap<>();
            return;
        }

        LOG.log(Level.INFO, "Building matrix lookup table for dataset with {0} items.", this.data.size());

        // Use the new, performance-oriented constructor we added to NestedHashMap.
        // We explicitly provide the generic types to avoid any compiler inference issues.
        this.lookupTable = new NestedHashMap<PropertyValue_OLD, PropertyValue_OLD, T>(this.data.size());

        for (T item : this.data) {
            if (item != null) {
                PropertyValue_OLD rowKey = getRowKey(item);
                PropertyValue_OLD columnKey = getColumnKey(item);
                if (rowKey != null && columnKey != null) {
                    this.lookupTable.put(rowKey, columnKey, item);
                }
            }
        }
        LOG.info("Matrix lookup table build complete.");
    }

    @Override
    public void removeDataItems() {
        super.removeDataItems();
        lookupTable.clear();
    }

    @Override
    public void removeDataItem(T item) {
        super.removeDataItem(item);
        lookupTable.removeKeys(getRowKey(item), getColumnKey(item));
    }

    @Override
    public List<PropertyValue_OLD> getRowKeys() {
        Set<PropertyValue_OLD> values = new HashSet<>();
        for (T item : getVisibleItems()) {
            values.add(getRowKey(item));
        }
        List<PropertyValue_OLD> result = new ArrayList(values);
        result.sort(Comparator.<PropertyValue_OLD>naturalOrder());
        return result;
    }

    @Override
    public PropertyValue_OLD getRowKey(T item) {
        return item.getPropertyValue(getYProperty());
    }

    @Override
    public IDataItem_OLD getRowKeyDataItem(PropertyValue_OLD value) {
        return new DefaultStringDataItem(value.stringValue());
    }

    @Override
    public List<PropertyValue_OLD> getColumnKeys() {
        Set<PropertyValue_OLD> values = new HashSet<>();
        for (T item : getVisibleItems()) {
            values.add(getColumnKey(item));
        }
        ArrayList<PropertyValue_OLD> result = new ArrayList(values);
        result.sort(Comparator.<PropertyValue_OLD>naturalOrder());
        return result;
    }

    @Override
    public PropertyValue_OLD getColumnKey(T item) {
        return item.getPropertyValue(getXProperty());
    }

    @Override
    public IDataItem_OLD getColumnKeyDataItem(PropertyValue_OLD value) {
        return new DefaultStringDataItem(value.stringValue());
    }

// Add this method to DefaultMatrixDataset class
    /**
     * Ensures lookup table exists and is properly initialized
     *
     * @return true if lookup table was created, false if it already existed
     */
    public boolean ensureLookupTableExists() {
        if (lookupTable == null) {
            lookupTable = new NestedHashMap<>();
            LOG.info("Created new lookup table for dataset with " + data.size() + " items");
            return true;
        }
        return false;
    }

    @Override
    public T getPair(PropertyValue_OLD rowKey, PropertyValue_OLD columnKey) {
        // Fast-fail path with minimal overhead
        if (lookupTable == null) {
            // Only log at warning level once (use a static flag to track)
            LOG.severe("Lookup table is null in getPair() - this will impact rendering performance");
            lookupTable = new NestedHashMap<>();

            // Don't rebuild here - it's too expensive in the render path
            // Just return null this time, the SingleNMAPlot.draw() will handle rebuild
            return null;
        }

        if (lookupTable.containsKey(rowKey)) {
            return lookupTable.get(rowKey).get(columnKey);
        }
        return null;
    }

}
