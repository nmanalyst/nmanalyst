package cz.caver.visualization.newAPI.dataitem;

import cz.caver.core.events.INotificationBroadcaster;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import java.util.Collection;
import java.util.Set;

/**
 * The common super-interface for all data items. A data item is represented by a set of properties defined using
 * {@link IPropertyID} instances and corresponding values.
 *
 * Additionally each data item can register listeners that will be notified when the data item is modified.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataItem extends INotificationBroadcaster {

    /**
     * Returns a set of properties defining this data item.
     *
     * @return the set of properties
     */
    public Set<IPropertyID> getProperties();

    /**
     * Checks if the data item has the specified property.
     *
     * @param property the property to check
     *
     * @return {@code true} if the data item contains the specified property; {@code false} otherwise
     */
    public boolean hasProperty(IPropertyID property);

    /**
     * Checks if the data item has all the specified properties.
     *
     * @param property the collection of properties to check
     *
     * @return {@code true} if the data item contains all specified properties; {@code false} otherwise
     */
    public boolean hasProperties(Collection<IPropertyID> properties);

    /**
     * Returns the value of a property associated with this data item.
     *
     * @param property the property for which the value is requested
     *
     * @return the property value
     */
    public PropertyValue getPropertyValue(IPropertyID property);

    /**
     * Sets a new value for a property associated with this data item.
     *
     * @param property the property which value should be set
     * @param value    the new value to be set
     */
    public void setPropertyValue(IPropertyID property, PropertyValue value);

    /**
     * Returns a tool tip text that should be displayed when hovering over the visual representation of this data item.
     *
     * @return the tool tip text
     */
    public String getToolTipText();

//==============================================================================
// Events
//==============================================================================
    /**
     * Notifies all listeners that a property value of a data item has changed.
     * <p>
     * The notification happens only if the {@link #getNotify()} returns {@code true}.
     *
     *
     * @param item     the data items that was modified
     * @param property the property that was modified
     *
     * @throws NullPointerException if {@code items} is {@code null}
     */
    @SuppressWarnings("unchecked")
    public default void fireDataItemPropertyChanged(IDataItem item, IPropertyID property) {
        if (getNotify()) {
            getSpecificListeners(IDataItemEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataItemPropertyChanged(item, property);
                    });
        }
    }

}
