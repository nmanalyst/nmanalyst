package cz.caver.visualization.dataitem;

import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.properties.DatasetPropertyValues;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jfree.data.Range;
import org.jfree.data.general.DatasetChangeListener;
import org.jfree.data.general.DatasetGroup;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.visualization.properties.IPropertyID;
import java.util.HashSet;

/**
 * An extension of {@link DefaultDataItem_OLD} that also implements {@link IDataset}
 * interfaces.
 * <p>
 * The resulting object can behave as both data item and dataset. Effectively
 * allowing to store dataset inside another dataset or create data items that
 * consists of other data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 *
 * @param <T> the type of data items that can be stored inside the dataset part
 * of this data item
 */
public class DatasetDataItem<T extends IDataItem_OLD> extends DefaultDataItem_OLD implements IDataset<T>, DatasetEventListener {

    /**
     * The default implementation of a dataset functionality.
     */
    public final DefaultDataset<T> datasetAdapter;

    /**
     * Constructs a new data item that can consists of other data items.
     *
     * @param propertyIDs the collection of properties describing this data item
     */
    public DatasetDataItem(IPropertyID... propertyIDs) {
        super(propertyIDs);
        datasetAdapter = new DefaultDataset();
        datasetAdapter.registerListener(this);
    }

    /**
     * Constructs a new data item that can consists of other data items.
     *
     * @param data the collection of data items that will be stored in this
     * dataset data item
     * @param propertyIDs the collection of properties describing this data item
     */
    public DatasetDataItem(Collection<T> data, IPropertyID... propertyIDs) {
        super(propertyIDs);
        datasetAdapter = new DefaultDataset(data);
    }

    /**
     * Recursively deselects all data items.
     *
     * @return {@code true} if the dataset was anyhow modified {@code false}
     * otherwise
     * <p>
     * TODO: Check if this works.
     */
    public boolean deselectAllDataItemsRecursively() {
        // Suppresses the notifications on the dataset.
        disableBroadcast();

        ArrayList<IDataItem_OLD> modified = new ArrayList<>();
        for (T item : datasetAdapter.getDataItems()) {
            if (item.setSelection(false)) {
                modified.add(item);
            }
            if (item instanceof DatasetDataItem) {
                ((DatasetDataItem) item).deselectAllDataItemsRecursively();
            }
        }

        // Allows notifications on the dataset and fires dataset items modified event if needed.
        restoreBroadcast();
        if (!modified.isEmpty()) {
            datasetAdapter.fireDatasetItemsVisibilityModifiedEvent(modified);
        }

        return !modified.isEmpty();
    }

    ////////////////////////////////////////////////////////////////////////////
    ////////////// Dataset (JFreeChart) Interface Implementation ///////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     */
    @Override
    public void addChangeListener(DatasetChangeListener listener) {
        datasetAdapter.addChangeListener(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeChangeListener(DatasetChangeListener listener) {
        datasetAdapter.removeChangeListener(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DatasetGroup getGroup() {
        return datasetAdapter.getGroup();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setGroup(DatasetGroup group) {
        datasetAdapter.setGroup(group);
    }

    ////////////////////////////////////////////////////////////////////////////
    ///////////// DataItemEventListener Interface Implementation ///////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     */
    @Override
    public void onDataItemVisibilityChanged(IDataItem_OLD item) {
        datasetAdapter.onDataItemVisibilityChanged(item);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void onDataItemSelectionChanged(IDataItem_OLD item) {
        datasetAdapter.onDataItemSelectionChanged(item);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void onDataItemPropertyChanged(IDataItem_OLD item) {
        datasetAdapter.onDataItemPropertyChanged(item);
    }

    ////////////////////////////////////////////////////////////////////////////
    ////////////// DatasetEventListener Interface Implementation ///////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the event will be forwarded up in the hierarchy.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} returns
     * {@code true}) and the {@code items} was not empty. The method also fires
     * the {@code JFreeChart} "dataset changed event" to ensure that registered
     * plots will be repainted.
     */
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
         Assert.nonNullArgument(items, "items");
        if (canBroadcast() && !items.isEmpty()) {
            getSpecificListeners(DatasetEventListener.class).forEach((listener) -> {
                listener.onDatasetModified(this, items, removed);
            });
            repaintJFreeChart();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the event will be forwarded up in the hierarchy.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} returns
     * {@code true}) and the {@code items} was not empty. The method also fires
     * the {@code JFreeChart} "dataset changed event" to ensure that registered
     * plots will be repainted.
     */
    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
         Assert.nonNullArgument(items, "items");
        if (canBroadcast() && !items.isEmpty()) {
            getSpecificListeners(DatasetEventListener.class).forEach((listener) -> {
                listener.onDatasetItemsVisibilityModified(this, items);
            });
            repaintJFreeChart();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the event will be forwarded up in the hierarchy.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} returns
     * {@code true}) and the {@code items} was not empty. The method also fires
     * the {@code JFreeChart} "dataset changed event" to ensure that registered
     * plots will be repainted.
     */
    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
         Assert.nonNullArgument(items, "items");
        if (canBroadcast() && !items.isEmpty()) {
            getSpecificListeners(DatasetEventListener.class).forEach((listener) -> {
                listener.onDatasetItemsSelectionModified(this, items);
            });
            repaintJFreeChart();
        }
    }

    ////////////////////////////////////////////////////////////////////////////
    //////////////////// IDataset Interface Implementation /////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     */    @Override
    public CopyOnWriteArrayList<T> getDataItems() {
        return datasetAdapter.getDataItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public T getDataItem(int index) {
        return datasetAdapter.getDataItem(index);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public T getDataItem(String uniqueID) {
        return datasetAdapter.getDataItem(uniqueID);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<T> getSelectedItems() {
        return datasetAdapter.getSelectedItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<T> getVisibleItems() {
        return datasetAdapter.getVisibleItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean addDataItem(T item, boolean updateAndNotify) {
        return datasetAdapter.addDataItem(item, updateAndNotify);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addDataItems(Collection<? extends T> items) {
        datasetAdapter.addDataItems(items);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeDataItem(T item) {
        datasetAdapter.removeDataItem(item);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeDataItems() {
        datasetAdapter.removeDataItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isEmpty() {
        return datasetAdapter.isEmpty();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean contains(T item) {
        return datasetAdapter.contains(item);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int size() {
        return datasetAdapter.size();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getVisibleSize() {
        return datasetAdapter.getVisibleSize();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasVisibleItems() {
        return datasetAdapter.hasVisibleItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasSelectedItems() {
        return datasetAdapter.hasSelectedItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean showDataItems() {
        return datasetAdapter.showDataItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hideDataItems() {
        return datasetAdapter.hideDataItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean selectDataItems() {
        return datasetAdapter.selectDataItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deselectDataItems() {
        return datasetAdapter.deselectDataItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean selectDataItems(GenericProperty property, PropertyValue_OLD value) {
        return datasetAdapter.selectDataItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deselectDataItems(GenericProperty property, PropertyValue_OLD value) {
        return datasetAdapter.deselectDataItems();
    }

    @Override
    public boolean showSelectedItems() {
        return datasetAdapter.showSelectedItems();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void sort(GenericProperty property) {
        datasetAdapter.sort(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void sort(SortedSet<GenericProperty> properties) {
        datasetAdapter.sort(properties);
    }

    @Override
    public Map<PropertyValue_OLD, HashSet<T>> getLookupTable(GenericProperty property) {
        return datasetAdapter.getLookupTable(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SortedSet<GenericProperty> getDataItemsProperties() {
        return datasetAdapter.getDataItemsProperties();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean containsDataItemsWithProperty(GenericProperty property) {
        return datasetAdapter.containsDataItemsWithProperty(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DatasetPropertyValues getDatasetPropertyValues(GenericProperty property) {
        return datasetAdapter.getDatasetPropertyValues(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SortedSet<GenericProperty> getSortProperties() {
        return datasetAdapter.getSortProperties();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getNormalizedPropertyValue(QuantitativeProperty_OLD<IDataItem_OLD> property, IDataItem_OLD item) {
        return datasetAdapter.getNormalizedPropertyValue(property, item);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Range getPropertyValuesRange(QuantitativeProperty_OLD<? extends IDataItem_OLD> property, boolean visibleOnly) {
        return datasetAdapter.getPropertyValuesRange(property, visibleOnly);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Range getPropertyValuesRange(IPropertyID propertyID, boolean visibleOnly) {
        return datasetAdapter.getPropertyValuesRange(propertyID, visibleOnly);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> getPropertyCategoricalValues(CategoricalProperty_OLD<IDataItem_OLD> property, boolean visibleOnly) {
        return datasetAdapter.getPropertyCategoricalValues(property, visibleOnly);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> getPropertyCategoricalValues(IPropertyID propertyID, boolean visibleOnly) {
        return datasetAdapter.getPropertyCategoricalValues(propertyID, visibleOnly);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Range getRangeFilter(GenericProperty property) {
        return datasetAdapter.getRangeFilter(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setRangeFilter(GenericProperty property, Range range) {
        datasetAdapter.setRangeFilter(property, range);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> getCategoricalFilter(CategoricalProperty_OLD<? extends IDataItem_OLD> property) {
        return datasetAdapter.getCategoricalFilter(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setCategoricalFilter(CategoricalProperty_OLD<? extends IDataItem_OLD> property, String value, boolean valid) {
        datasetAdapter.setCategoricalFilter(property, value, valid);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invertFilterRange(GenericProperty property) {
        datasetAdapter.invertFilterRange(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasInvertedFilterRange(GenericProperty property) {
        return datasetAdapter.hasInvertedFilterRange(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void fireDatasetModifiedEvent(Collection<? extends IDataItem_OLD> items, boolean removed) {
        datasetAdapter.fireDatasetModifiedEvent(items, removed);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void fireDatasetItemsVisibilityModifiedEvent(Collection<? extends IDataItem_OLD> items) {
        datasetAdapter.fireDatasetItemsVisibilityModifiedEvent(items);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void fireDatasetItemsSelectionModifiedEvent(Collection<? extends IDataItem_OLD> items) {
        datasetAdapter.fireDatasetItemsSelectionModifiedEvent(items);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void repaintJFreeChart() {
        datasetAdapter.repaintJFreeChart();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public File exportCSV(File file) {
        return datasetAdapter.exportCSV(file);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void importCSV(File file) {
        datasetAdapter.importCSV(file);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void synchronize(DefaultDataset<? extends IDataItem_OLD> dataset, GenericProperty property) {
        datasetAdapter.synchronize(dataset, property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Iterator<T> iterator() {
        return datasetAdapter.iterator();
    }
    
    @Override
    public boolean setVisibility(boolean visible) {
        if (this.visible != visible) {
            this.visible = visible;
            fireDataItemVisibilityChangedEvent();
            getDataItems().forEach((item)->{
                item.setVisibility(visible);
            });
            return true;
        }
        return false;
    }

}
