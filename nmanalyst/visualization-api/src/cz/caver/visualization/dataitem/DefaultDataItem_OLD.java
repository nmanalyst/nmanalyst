package cz.caver.visualization.dataitem;

import com.caversoft.color.Color;
import cz.visitlab.core.events.NotificationBroadcasterAdapter;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.workspace.IntermediateDataItem;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import org.jfree.data.Range;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;

/**
 * The implementation of {@link IDataItem_OLD} interface that can be used as a
 * base class for all data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultDataItem_OLD extends NotificationBroadcasterAdapter implements IDataItem_OLD {

    /**
     * The set of quantitative properties describing this data item together
     * with cached values if requested.
     */
    protected final Map<QuantitativeProperty_OLD<IDataItem_OLD>, Double> quantitativeProperties = new HashMap<>();
    /**
     * The set of categorical properties describing this data item together with
     * cached values if requested.
     */
    protected final Map<CategoricalProperty_OLD<IDataItem_OLD>, String> categoricalProperties = new HashMap<>();
    /**
     * The flag that controls whether or not this data item should be drawn in a
     * visualization.
     */
    protected boolean visible = true;
    /**
     * The flag determining whether this {@code AbstractDataItemShape} is
     * selected or not.
     */
    private boolean selected = false;
    /**
     * The numbers the data items' ids are made of: each item takes one, the first time its id is asked for.
     */
    private static final AtomicLong NEXT_ID = new AtomicLong();
    /**
     * This item's id, given on first use: its class's simple name and a number no other item of the session holds.
     * An identity hash repeats among a few thousand items now and then, and a dataset refuses an item whose id it
     * already holds. Not stored with the item, and it never changes.
     */
    private transient volatile String dataItemID;

    /**
     * The default constructor for serialization.
     */
    public DefaultDataItem_OLD() {
        this(SpecialPropertyID.ID);
    }

    /**
     * Constructs a new data item that will be described by specified collection
     * of properties.
     *
     * @param propertyIDs the collection of properties describing this data item
     *
     * @throws IllegalArgumentException if the any of the {@code propertyIDs} is
     * {@code null}
     */
    public DefaultDataItem_OLD(IPropertyID... propertyIDs) throws IllegalArgumentException {
        // Obtains the specified properties from property controller.
        PropertyController_OLD propertyController = PropertyController_OLD.getDefault();

        // Adds the ID property and filters out the possible duplicates.
        Set<IPropertyID> finalIDs = new HashSet<>();
        Collections.addAll(finalIDs, propertyIDs);
        finalIDs.add(SpecialPropertyID.ID);

        for (IPropertyID propertyID : finalIDs) {
            if (propertyID == null) {
                throw new IllegalArgumentException("At least one of the property IDs was null.");
            }

            GenericProperty property = propertyController.getProperty(propertyID);

            if (property instanceof QuantitativeProperty_OLD) {
                QuantitativeProperty_OLD<IDataItem_OLD> quantitativeProperty = (QuantitativeProperty_OLD<IDataItem_OLD>) property;
                quantitativeProperties.put(quantitativeProperty, /*quantitativeProperty.computeValue(this)*/ null);
            } else if (property instanceof CategoricalProperty_OLD) {
                CategoricalProperty_OLD<IDataItem_OLD> categoricalProperty = (CategoricalProperty_OLD<IDataItem_OLD>) property;
                categoricalProperties.put(categoricalProperty, /*categoricalProperty.computeValue(this)*/ null);
            }

        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDataItemID() {
        String id = dataItemID;
        if (id == null) {
            synchronized (NEXT_ID) {
                id = dataItemID;
                if (id == null) {
                    id = getClass().getSimpleName() + "_" + NEXT_ID.incrementAndGet();
                    dataItemID = id;
                }
            }
        }
        return id;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getToolTipText() {
        StringBuilder string = new StringBuilder();

        getProperties().forEach((property) -> {

            int VALUE_LIMIT = 50;
            String propertyValue = getPropertyValue(property).stringValue();

            string.append("<i>").append(property.getName()).append(": ");

            if (propertyValue.length() > VALUE_LIMIT) {
                string.append(propertyValue.substring(0, VALUE_LIMIT)).append("...[update settings to see more]"); // TODO actually put VALUE_LIMIT to settings
            } else {
                string.append(getPropertyValue(property).stringValue());
            }

            string.append("</i><BR>");
        });

        return string.toString();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeProperty(IPropertyID propertyID) {
        GenericProperty property = PropertyController_OLD.getDefault().getProperty(propertyID);

        if (property instanceof QuantitativeProperty_OLD) {
            quantitativeProperties.remove((QuantitativeProperty_OLD<IDataItem_OLD>) property);
        } else if (property instanceof CategoricalProperty_OLD) {
            categoricalProperties.remove((CategoricalProperty_OLD<IDataItem_OLD>) property);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SortedSet<GenericProperty> getProperties() {
        SortedSet<GenericProperty> set = new TreeSet<>();

        set.addAll(quantitativeProperties.keySet());
        set.addAll(categoricalProperties.keySet());

        return set;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<QuantitativeProperty_OLD<IDataItem_OLD>> getQuantitativeProperties() {
        return quantitativeProperties.keySet();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<CategoricalProperty_OLD<IDataItem_OLD>> getCategoricalProperties() {
        return categoricalProperties.keySet();
    }

    /**
     * The local method for checking the consistency when setting and obtaining
     * property values. This method throws all necessary exceptions.
     *
     * @throws IllegalArgumentException if {@code property} is {@code null} or
     * the property was not defined via constructor as the one describing this
     * item
     * @throws UnsupportedOperationException if (@code property) is not instance
     * of either {@link QuantitativeProperty_OLD} or
     * {@link CategoricalProperty_OLD}
     */
    private void checkConsistency(GenericProperty property) throws IllegalArgumentException, UnsupportedOperationException {
        Assert.nonNullArgument(property, "property");

        String message = "The data item (" + getClass().getSimpleName() + ") does not posses the specified property (" + property.getName() + ").";
        if (property instanceof QuantitativeProperty_OLD) {
            if (!quantitativeProperties.containsKey((QuantitativeProperty_OLD) property)) {
                // The exception is important otherwise the set of properties defining this data item could be modified.
                throw new IllegalArgumentException(message);
            }
        } else if (property instanceof CategoricalProperty_OLD) {
            if (!categoricalProperties.containsKey((CategoricalProperty_OLD) property)) {
                // The exception is important otherwise the set of properties defining this data item could be modified.
                throw new IllegalArgumentException(message);
            }
        } else {
            throw new UnsupportedOperationException("The property class (" + property.getClass().getSimpleName() + " is not yet supported).");
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException see
     * {@link #checkConsistency(GenericProperty)}
     * @throws UnsupportedOperationException see
     * {@link #checkConsistency(GenericProperty)}
     */
    @Override
    public void setCachedProperty(QuantitativeProperty_OLD<IDataItem_OLD> property, Double value) throws IllegalArgumentException, UnsupportedOperationException {
        checkConsistency(property);
        quantitativeProperties.put(property, value);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException for details see
     * {@link #checkConsistency(GenericProperty)}
     * @throws UnsupportedOperationException for details see
     * {@link #checkConsistency(GenericProperty)}
     */
    @Override
    public void setCachedProperty(CategoricalProperty_OLD<IDataItem_OLD> property, String value) throws IllegalArgumentException, UnsupportedOperationException {
        checkConsistency(property);
        categoricalProperties.put(property, value);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException for details see
     * {@link #checkConsistency(GenericProperty)}
     * @throws UnsupportedOperationException for details see
     * {@link #checkConsistency(GenericProperty)}
     */
    @Override
    public Double getCachedProperty(QuantitativeProperty_OLD<IDataItem_OLD> property) throws IllegalArgumentException, UnsupportedOperationException {
        checkConsistency(property);
        return quantitativeProperties.get(property);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException for details see
     * {@link #checkConsistency(GenericProperty)}
     * @throws UnsupportedOperationException for details see
     * {@link #checkConsistency(GenericProperty)}
     */
    @Override
    public String getCachedProperty(CategoricalProperty_OLD<IDataItem_OLD> property) throws IllegalArgumentException, UnsupportedOperationException {
        checkConsistency(property);
        return categoricalProperties.get(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void initializeCachedProperties() {
        // Note that the calls are split to avoid creation of the sorted tree set by calling getProperties() 

        getQuantitativeProperties().stream()
                .filter((property) -> (property.isCacheable()))
                .forEach((property) -> {
                    // this call will automatically cache the property value
                    getPropertyValue(property);
                });

        getCategoricalProperties().stream()
                .filter((property) -> (property.isCacheable()))
                .forEach((property) -> {
                    // this call will automatically cache the property value
                    getPropertyValue(property);
                });
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method internally calls {@link #getPropertyValue(GenericProperty)}.
     *
     * @throws IllegalArgumentException if {@code propertyID} is {@code null}
     */
    @Override
    public PropertyValue_OLD getPropertyValue(IPropertyID propertyID) throws IllegalArgumentException {
        Assert.nonNullArgument(propertyID, "propertyID");
        return getPropertyValue(PropertyController_OLD.getDefault().getProperty(propertyID));
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException for details see
     * {@link #checkConsistency(GenericProperty)}
     * @throws UnsupportedOperationException for details see
     * {@link #checkConsistency(GenericProperty)}
     */
    @Override
    public PropertyValue_OLD getPropertyValue(GenericProperty property) throws IllegalArgumentException, UnsupportedOperationException {
        checkConsistency(property);

        if (property instanceof QuantitativeProperty_OLD) {
            QuantitativeProperty_OLD<IDataItem_OLD> quantitativeProperty = (QuantitativeProperty_OLD) property;
            return new PropertyValue_OLD(getPropertyValue(quantitativeProperty));
        } else if (property instanceof CategoricalProperty_OLD) {
            CategoricalProperty_OLD<IDataItem_OLD> categoricalProperty = (CategoricalProperty_OLD) property;
            return new PropertyValue_OLD(getPropertyValue(categoricalProperty));
        }
        throw new UnsupportedOperationException("The property class (" + property.getClass().getSimpleName() + " is not yet supported).");
    }

    /**
     * {@inheritDoc}
     * <p>
     * If the property is cacheable this method will return the cached value or
     * make sure it will be cached next time.
     *
     * @throws IllegalArgumentException for details see
     * {@link #checkConsistency(GenericProperty)}
     * @throws UnsupportedOperationException for details see
     * {@link #checkConsistency(GenericProperty)}
     */
    @Override
    public double getPropertyValue(QuantitativeProperty_OLD<IDataItem_OLD> property) throws IllegalArgumentException, UnsupportedOperationException {
        checkConsistency(property);

        if (property.isCacheable()) {
            if (quantitativeProperties.get(property) == null) {
                quantitativeProperties.put(property, property.computeValue(this));
            }
            return quantitativeProperties.get(property);
        } else {
            return property.computeValue(this);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * If the property is cacheable this method will return the cached value or
     * make sure it will be cached next time.
     *
     * @throws IllegalArgumentException for details see
     * {@link #checkConsistency(GenericProperty)}
     * @throws UnsupportedOperationException for details see
     * {@link #checkConsistency(GenericProperty)}
     */
    @Override
    public String getPropertyValue(CategoricalProperty_OLD<IDataItem_OLD> property) throws IllegalArgumentException, UnsupportedOperationException {
        checkConsistency(property);

        if (property.isCacheable()) {
            if (categoricalProperties.get(property) == null) {
                categoricalProperties.put(property, property.computeValue(this));
            }
            return categoricalProperties.get(property);
        } else {
            return property.computeValue(this);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method internally calls {@link #getColor(GenericProperty, Range)}
     *
     * @throws IllegalArgumentException if {@code propertyID} or {@code dataset}
     * is {@code null}
     */
    @Override
    public Color getColor(IPropertyID propertyID, IDataset<? extends IDataItem_OLD> dataset) throws IllegalArgumentException {
        Assert.nonNullArgument(propertyID, "propertyID");
        Assert.nonNullArgument(dataset, "dataset");

        // Throws exception if the property ID is not registerd.
        GenericProperty property = PropertyController_OLD.getDefault().getDefault().getProperty(propertyID);

        Range range = new Range(0, 0);
        if (property instanceof QuantitativeProperty_OLD) {
            range = dataset.getPropertyValuesRange(PropertyController_OLD.getDefault().getDefault().getIdentifier(property), true);
        }

        return getColor(property, range);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} or {@code dataset}
     * is {@code null}
     *
     * @deprecated use {@link #getColor(IPropertyID, AbstractVisDataset) instead - this method will be removed soon
     */
    @Deprecated
    @Override
    public Color getColor(GenericProperty property, IDataset<? extends IDataItem_OLD> dataset) throws IllegalArgumentException {
        Assert.nonNullArgument(property, "property");
        Assert.nonNullArgument(dataset, "dataset");

        return getColor(PropertyController_OLD.getDefault().getDefault().getIdentifier(property), dataset);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code propertyID} or {@code range}
     * is {@code null}
     * @throws UnsupportedOperationException if (@code property) is not instance
     * of either {@link QuantitativeProperty_OLD} or
     * {@link CategoricalProperty_OLD}
     */
    @Override
    public Color getColor(IPropertyID propertyID, Range range) throws IllegalArgumentException, UnsupportedOperationException {
        Assert.nonNullArgument(propertyID, "propertyID");
        Assert.nonNullArgument(range, "range");

        // Throws exception if the property ID is not registerd.
        GenericProperty property = PropertyController_OLD.getDefault().getDefault().getProperty(propertyID);

        if (property instanceof QuantitativeProperty_OLD) {
            QuantitativeProperty_OLD<IDataItem_OLD> quantitativeProperty = (QuantitativeProperty_OLD<IDataItem_OLD>) property;
            return new Color((java.awt.Color) quantitativeProperty.getColor(getPropertyValue(quantitativeProperty), range));
        } else if (property instanceof CategoricalProperty_OLD) {
            CategoricalProperty_OLD<IDataItem_OLD> categoricalProperty = (CategoricalProperty_OLD<IDataItem_OLD>) property;
            return new Color((java.awt.Color) categoricalProperty.getColor(getPropertyValue(categoricalProperty)));
        }

        throw new UnsupportedOperationException("The property class (" + property.getClass().getSimpleName() + " is not yet supported).");
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} or {@code range} is
     * {@code null}
     * @throws UnsupportedOperationException if (@code property) is not instance
     * of either {@link QuantitativeProperty_OLD} or
     * {@link CategoricalProperty_OLD}
     *
     * @deprecated use {@link #getColor(IPropertyID, Range) instead - this method will be removed soon
     */
    @Deprecated
    @Override
    public Color getColor(GenericProperty property, Range range) throws IllegalArgumentException, UnsupportedOperationException {
        Assert.nonNullArgument(property, "property");
        Assert.nonNullArgument(range, "range");

        return getColor(PropertyController_OLD.getDefault().getDefault().getIdentifier(property), range);

    }

    /**
     * Notifies all registered listeners that visibility of this data item has
     * changed.
     * <p>
     * It also fires the onDataItemChanged event by calling
     * {@link #fireDataItemChangedEvent()}
     */
    protected void fireDataItemVisibilityChangedEvent() {
        if (canBroadcast()) {
            for (DataItemEventListener listener : getSpecificListeners(DataItemEventListener.class)) {
                listener.onDataItemVisibilityChanged(this);

            }
        }
    }

    /**
     * Notifies all registered listeners that the selection flag of this data
     * item has changed.
     * <p>
     * It also fires the onDataItemChanged event by calling
     * {@link #fireDataItemChangedEvent()}
     */
    protected void fireDataItemSelectionChangedEvent() {
        if (canBroadcast()) {
            getSpecificListeners(DataItemEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataItemSelectionChanged(this);
                    });
        }
    }

    /**
     * Notifies all registered listeners that a property of data item was
     * modified.
     * <p>
     * It also fires the onDataItemChanged event by calling
     * {@link #fireDataItemChangedEvent()}
     */
    public void fireDataItemPropertyChanged() {
        if (canBroadcast()) {
            getSpecificListeners(DataItemEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataItemPropertyChanged(this);
                    });
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isVisible() {
        return visible;
    }

    /**
     * {@inheritDoc}
     * <p>
     * All registered listeners will be notified in case that the visibility was
     * indeed changed.
     */
    @Override
    public boolean setVisibility(boolean visible) {
        if (this.visible != visible) {
            this.visible = visible;
            fireDataItemVisibilityChangedEvent();
            return true;
        }
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isSelected() {
        return selected;
    }

    /**
     * {@inheritDoc}
     * <p>
     * All registered listeners will be notified in case that the selection
     * state was indeed changed.
     * <p>
     * Internally calls {@link #setSelected(boolean, boolean)}.
     *
     */
    @Override
    public boolean setSelection(boolean selected) {
        return setSelected(selected, false);
    }

    /**
     * {@inheritDoc}
     * <p>
     * All registered listeners will be notified in case that the selection
     * state was indeed changed.
     */
    public boolean setSelected(boolean selected, boolean suppressSelectionEvents) {
        if (this.selected != selected) {
            this.selected = selected;
            fireDataItemSelectionChangedEvent();
            if (!suppressSelectionEvents) {
                onSelectionChanged();
            }
            return true;
        }
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void toggleSelect() {
        this.selected = !selected;
        fireDataItemSelectionChangedEvent();
        onSelectionChanged();
    }

    /**
     * Invoked when selection status is changed.
     * <p>
     * By default there is no reaction to this event.
     *
     */
    protected void onSelectionChanged() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        StringBuilder sm = new StringBuilder(getClass().getSimpleName());

        sm.append("[");
        sm.append(exportAsString(getProperties()));
        sm.append("]");
        return sm.toString();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String exportAsString(SortedSet<GenericProperty> properties) {
        String prefix = "";
        StringBuilder sb = new StringBuilder();
        for (GenericProperty property : getProperties()) {
            sb.append(prefix);
            prefix = DefaultDataset.EXPORT_DELIMETER;
            if (getProperties().contains(property)) {
                sb.append(getPropertyValue(property).stringValue());
            } else {
                sb.append("NULL");
            }
        }
        return sb.toString();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The implementation assumes the same order of properties in the string as
     * in the given list.
     */
    @Override
    public void importFromString(String string, List<GenericProperty> properties) {
        String[] values = string.split(DefaultDataset.EXPORT_DELIMETER);
        int i = 0;
        for (GenericProperty property : properties) {
            String value = values[i];
            if (getProperties().contains(property)) {
                if (property instanceof QuantitativeProperty_OLD) {
                    setCachedProperty((QuantitativeProperty_OLD) property, Double.parseDouble(value));
                } else if (property instanceof CategoricalProperty_OLD) {
                    setCachedProperty((CategoricalProperty_OLD) property, value);
                }
            }
            i++;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void restoreFromIntermediate(IntermediateDataItem item) {
        for (GenericProperty property : item.properties.keySet()) {
            restorePropertyValue(property, item.properties.get(property));
        }

        // Tries the extra filed as well - fix for TimeSeries module where some properties are registered later.
        for (String extra : item.extra.keySet()) {
            GenericProperty property = PropertyController_OLD.getDefault().getDefault().findProperty(extra);
            if (property != null) {
                restorePropertyValue(property, item.extra.get(extra));
            }
        }
    }

    /**
     * The helper function to restore the property value.
     *
     * @param property the property of interest
     * @param value the value to restore
     */
    private void restorePropertyValue(GenericProperty property, String value) {
        if (getProperties().contains(property)) {
            if (property instanceof QuantitativeProperty_OLD) {
                setCachedProperty((QuantitativeProperty_OLD) property, Double.parseDouble(value));
            } else if (property instanceof CategoricalProperty_OLD) {
                setCachedProperty((CategoricalProperty_OLD) property, value);
            }
        }
    }

    /**
     * Pre-computes and caches all cacheable properties in bulk.
     */
    public void precacheAllProperties() {
        try {
            // Process all quantitative properties
            for (QuantitativeProperty_OLD<IDataItem_OLD> property : getQuantitativeProperties()) {
                try {
                    if (property.isCacheable() && getCachedProperty(property) == null) {
                        double value = property.computeValue(this);
                        setCachedProperty(property, value);
                    }
                } catch (Exception ex) {
                    // Skip this property on error
                }
            }

            // Process all categorical properties
            for (CategoricalProperty_OLD<IDataItem_OLD> property : getCategoricalProperties()) {
                try {
                    if (property.isCacheable() && getCachedProperty(property) == null) {
                        String value = property.computeValue(this);
                        setCachedProperty(property, value);
                    }
                } catch (Exception ex) {
                    // Skip this property on error
                }
            }
        } catch (Exception ex) {
            // Ensure any exception is caught
        }
    }
}
