package cz.caver.visualization.dataset;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import org.jfree.data.DomainOrder;
import org.jfree.data.xy.XYDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.collections.CollectionUtils;

/**
 * An abstract base class that can be used to create new datasets that are compatible with JFreeChart {@link org.jfree.data.xy.XYDataset}.
 * <p>
 * The mapping is based on properties defined by stored data items. It requires to specify one of the properties as the domain and all other
 * properties will be mapped to different series.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data item stored in this dataset
 */
public class DefaultXYDataset<T extends IDataItem_OLD> extends DefaultDataset<T> implements XYDataset {

    /**
     * The domain property, i.e., the property that should be depicted on the domain axis of the XYPlot.
     */
    protected final QuantitativeProperty_OLD<IDataItem_OLD> domainProperty;
    /**
     * The lookup table for data items based on the property.
     */
    public final Map<QuantitativeProperty_OLD<IDataItem_OLD>, ArrayList<T>> propertyLookupTable = new HashMap<>();

    /**
     * Constructs an empty dataset with a specific domain property that will be used as 'X' axis.
     *
     * @param property the domain property that is presented in all data items
     *
     * @throws IllegalArgumentException if {@code property} is {@code null}
     */
    public DefaultXYDataset(QuantitativeProperty_OLD<IDataItem_OLD> property) throws IllegalArgumentException {
        this(property, new ArrayList<>());
    }

    /**
     * Constructs a new dataset from a specified collection of data items. It also allows to specify a domain property that will be used as 'X' axis.
     *
     * @param domainProperty the domain property that is presented in all data items
     * @param data the collection of data items that will be stored in this dataset
     *
     * @throws IllegalArgumentException if {@code property} is {@code null}
     */
    public DefaultXYDataset(QuantitativeProperty_OLD<IDataItem_OLD> domainProperty, Collection<T> data) throws IllegalArgumentException {
        super(data);
        this.domainProperty =  Assert.nonNullArgument(domainProperty, "domainProperty");

        // if data collection is not empty we will create the lookup table
        if (!data.isEmpty()) {
            data.forEach((item) -> {
                item.getQuantitativeProperties().stream().forEach(property -> {
                    CollectionUtils.addToMapOfArrayLists(propertyLookupTable, property, item);
                });
            });
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * In addition is updates the property lookup table.
     */
    @Override
    public boolean addDataItem(T item, boolean updateAndNotify) {
        boolean result = super.addDataItem(item, updateAndNotify);

        // this method can be called from the supper class and at that point the lookup table is not yet initialized
        if (propertyLookupTable != null) {
            item.getQuantitativeProperties().stream().forEach(property -> {
                CollectionUtils.addToMapOfArrayLists(propertyLookupTable, property, item);
            });
        }
        
        return result;
    }

    /**
     * {@inheritDoc}
     * <p>
     * In addition is updates the property lookup table.
     */
    @Override
    public void addDataItems(Collection<? extends T> items) {
        super.addDataItems(items);

        // this method can be called from the supper class and at that point the lookup table is not yet initialized
        if (propertyLookupTable != null) {
            items.forEach((item) -> {
                item.getQuantitativeProperties().stream().forEach(property -> {
                    CollectionUtils.addToMapOfArrayLists(propertyLookupTable, property, item);
                });
            });
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * In addition is updates the property lookup table.
     */
    @Override
    public void removeDataItem(T item) {
        super.removeDataItem(item);
        propertyLookupTable.values().forEach(collection -> {
            collection.remove(item);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * In addition is updates the property lookup table.
     */
    @Override
    public void removeDataItems() {
        super.removeDataItems();
        propertyLookupTable.clear();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The domain order is based on the current domain property.
     */
    @Override
    public DomainOrder getDomainOrder() {
        //if (domainProperty.isAscending()) {
            return DomainOrder.ASCENDING;
        //} else {
        //    return DomainOrder.DESCENDING;
        //}
        // TODO DomainOrder.NONE????
    }

    /**
     * {@inheritDoc}
     * <p>
     * The number of series corresponds to the number of quantitative properties used to described data items stored in this dataset minus one (i.e.,
     * the domain property).
     */
    @Override
    public int getSeriesCount() {
        int count = 0;
        Iterator<QuantitativeProperty_OLD<IDataItem_OLD>> it = getVisibleProperties().iterator();
        while (it.hasNext()) {
            QuantitativeProperty_OLD<IDataItem_OLD> property = it.next();
            if (!property.equals(domainProperty)) {
                count++;
            }
        }
        return count;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Each series corresponds to a quantitative property therefore the series key is simply the property itself.
     */
    @Override
    public Comparable getSeriesKey(int series) {
        int i = 0;
        Iterator<QuantitativeProperty_OLD<IDataItem_OLD>> it = getVisibleProperties().iterator();
        while (it.hasNext()) {
            QuantitativeProperty_OLD<IDataItem_OLD> property = it.next();
            if (!property.equals(domainProperty)) {
                if (i == series) {
                    return property;
                }
                i++;
            }
        }
        return -1;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Each series corresponds to a quantitative property, therefore, the index of a series is defined as an index in the sorted set of all
     * quantitative properties.
     */
    @Override
    public int indexOf(Comparable seriesKey) {
        int i = 0;
        Iterator<QuantitativeProperty_OLD<IDataItem_OLD>> it = getVisibleProperties().iterator();
        while (it.hasNext()) {
            QuantitativeProperty_OLD<IDataItem_OLD> property = it.next();
            if (!property.equals(domainProperty)) {
                if (seriesKey.equals(property)) {
                    return i;
                }
                i++;
            }
        }
        return -1;
    }

    /**
     * Returns a sorted set of properties that should be depicted in XYPlot.
     * <p>
     * By default this method returns all properties present in the dataset by calling {@link #getDataItemsProperties()}
     *
     * @return the set of properties that should be depicted in XYPlot
     */
    protected SortedSet<QuantitativeProperty_OLD<IDataItem_OLD>> getVisibleProperties() {
        SortedSet<QuantitativeProperty_OLD<IDataItem_OLD>> set = new TreeSet<>();
        for (GenericProperty property : getDataItemsProperties()) {
            if (property instanceof QuantitativeProperty_OLD) {
                set.add((QuantitativeProperty_OLD<IDataItem_OLD>) property);
            }
        }
        return set;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getItemCount(int series) {
        QuantitativeProperty_OLD<IDataItem_OLD> property = (QuantitativeProperty_OLD<IDataItem_OLD>) getSeriesKey(series);
        if (!propertyLookupTable.containsKey(property)) {
            return 0;
        }
        return propertyLookupTable.get(property).size();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Number getX(int series, int item) {
        return getXValue(series, item);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Number getY(int series, int item) {
        return getYValue(series, item);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getXValue(int series, int item) {
        return getDataItem(series, item).getPropertyValue(domainProperty);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getYValue(int series, int item) {
        return getDataItem(series, item).getPropertyValue((QuantitativeProperty_OLD<IDataItem_OLD>) getSeriesKey(series));
    }

    /**
     * Returns a data item associated with a particular series (i.e., a property) and item index.
     *
     * @param series the series number
     * @param item the item index
     *
     * @return the data item associated with the given series and item index
     */
    public T getDataItem(int series, int item) {
        QuantitativeProperty_OLD<IDataItem_OLD> property = (QuantitativeProperty_OLD<IDataItem_OLD>) getSeriesKey(series);
        if (!propertyLookupTable.containsKey(property) || item > propertyLookupTable.get(property).size() - 1) {
            return null;
        }
        return propertyLookupTable.get(property).get(item);

//        for (T dataItem : getDataItems()) { // TODO we need to store the dataitems per property to speed up the rendering
//            if (dataItem.getProperties().contains(property)) {
//                index++;
//                if (index == item) {
//                    return dataItem;
//                }
//            }
//        }
//        return null;
    }
}
