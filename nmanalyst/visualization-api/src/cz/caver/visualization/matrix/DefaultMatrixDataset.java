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

    @Override
    public T getPair(PropertyValue_OLD rowKey, PropertyValue_OLD columnKey) {
        if (lookupTable.containsKey(rowKey)) {
            return lookupTable.get(rowKey).get(columnKey);
        }
        return null;
    }

}
