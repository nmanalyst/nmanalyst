package cz.caver.visualization.dataitem.interfaces;

import com.caversoft.color.Color;
import cz.caver.core.events.INotificationBroadcaster;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.workspace.IntermediateDataItem;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import org.jfree.data.Range;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.newAPI.properties.IPropertyID;

/**
 * The common super-interface for all data items.
 * <p>
 * All data items are required to support the {@link GenericProperty} mechanism
 * by allowing to ask for a property value and corresponding color.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataItem_OLD extends INotificationBroadcaster {

    /**
     * Returns a unique ID for this data item.
     *
     * @return the unique data item ID
     */
    public String getDataItemID();

    /**
     * Returns a set of properties defining this data item.
     *
     * @return the set of properties defining this data item
     */
    public SortedSet<GenericProperty> getProperties();

    /**
     * Suppresses a property from being used for describing this item. It may be
     * useful when inheriting properties between data items.
     *
     * @param propertyID the property to be removed - the property is identified
     * using its ID
     */
    public void removeProperty(IPropertyID propertyID);

    /**
     * Returns a set of quantitative properties defining this data item.
     *
     * @return the set of properties defining this data item
     */
    public Set<QuantitativeProperty_OLD<IDataItem_OLD>> getQuantitativeProperties();

    /**
     * Returns a set of categorical properties defining this data item.
     *
     * @return the set of properties defining this data item
     */
    public Set<CategoricalProperty_OLD<IDataItem_OLD>> getCategoricalProperties();

    /**
     * Returns a wrapper object with current value of a specified generic
     * property.
     *
     * @param propertyID the ID of a property which value should be returned
     * @return the property value
     */
    public PropertyValue_OLD getPropertyValue(IPropertyID propertyID);

    /**
     * Returns returns a wrapper object with current value of a specified
     * generic property.
     *
     * @param property the property which value should be returned
     * @return the property value
     */
    public PropertyValue_OLD getPropertyValue(GenericProperty property);

    /**
     * Returns a value of a specified quantitative property.
     *
     * @param property the quantitative property which value should be returned
     * @return the property value
     */
    public double getPropertyValue(QuantitativeProperty_OLD<IDataItem_OLD> property);

    /**
     * Returns a value of a specified categorical quantitative property.
     *
     * @param property the categorical property which value should be returned
     * @return the property value
     */
    public String getPropertyValue(CategoricalProperty_OLD<IDataItem_OLD> property);

    /**
     * Sets a new value for a quantitative property that will be cached.
     *
     * @param property the quantitative property
     * @param value the new value that will be cached
     */
    public void setCachedProperty(QuantitativeProperty_OLD<IDataItem_OLD> property, Double value);

    /**
     * Sets a new value for a categorical property that will be cached.
     *
     * @param property the categorical property
     * @param value the new value that will be cached
     */
    public void setCachedProperty(CategoricalProperty_OLD<IDataItem_OLD> property, String value);

    /**
     * Gets value for a quantitative property that is currently cached.
     *
     * @param property the quantitative property
     * @return the currently cached value; can return {@code null} if the
     * property is not cached
     */
    public Double getCachedProperty(QuantitativeProperty_OLD<IDataItem_OLD> property);

    /**
     * Gets value for a categorical property that is currently cached
     *
     * @param property the categorical property
     * @return the currently cached value; can return {@code null} if the
     * property is not cached
     */
    public String getCachedProperty(CategoricalProperty_OLD<IDataItem_OLD> property);

    /**
     * Initializes the cached properties.
     * <p>
     * It is not necessary to call this method but it can be used to improve the
     * performance in some instances. The purpose of this method is to provide a
     * way to evaluate computationally expensive properties during the data item
     * initialization.
     */
    public void initializeCachedProperties();

    /**
     * Returns a color representation of a specified property value. The color
     * scale will be normalized (if possible) to a range of values obtained from
     * a given dataset.
     *
     * @param propertyID the ID of a property which color should be returned
     * @param dataset the dataset used to obtain the range of the underling
     * color scale
     * @return the color representation for the specified property and dataset
     */
    @Deprecated
    public Color getColor(IPropertyID propertyID, IDataset<? extends IDataItem_OLD> dataset);

    /**
     * Returns a color representation of a specified property value. The color
     * scale will be normalized (if possible) to a range of values obtained from
     * a given dataset.
     *
     * @param property the property which color should be returned
     * @param dataset the dataset used to obtain the range of the underling
     * color scale
     * @return the color representation for the specified property and dataset
     *
     * @deprecated use {@link #getColor(IPropertyID, AbstractVisDataset) instead - this method will be removed soon
     */
    @Deprecated
    public Color getColor(GenericProperty property, IDataset<? extends IDataItem_OLD> dataset);

    /**
     * Returns a color representation of a specified property value. The color
     * scale will be normalized (if possible) to a given range of values.
     *
     * @param propertyID the ID of a property which color should be returned
     * @param range the range of values for the underling color scale
     * @return the color representation for the specified property and range
     */
    public Color getColor(IPropertyID propertyID, Range range);

    /**
     * Returns a color representation of a specified property value. The color
     * scale will be normalized (if possible) to a given range of values.
     *
     * @param property the property which color should be returned
     * @param range the range of values for the underling color scale
     * @return the color representation for the specified property and range
     *
     * @deprecated use {@link #getColor(IPropertyID, Range) instead - this method will be removed soon
     */
    @Deprecated
    public Color getColor(GenericProperty property, Range range);

    /**
     * Returns the tool tip text that should be displayed when hovering over the
     * visual representation of this data item.
     *
     * @return the tool tip text
     */
    public String getToolTipText();

    /**
     * Sets a new state of the visibility flag for this data item.
     *
     * @param visible the new state
     * @return {@code true} if the data item visibility flag was modified
     */
    public boolean setVisibility(boolean visible);

    /**
     * Sets a new state of the selected flag for this data item.
     *
     * @param selected the new state
     * @return {@code true} if the data item selected flag was modified
     */
    public boolean setSelection(boolean selected);

    /**
     * Returns a boolean indicating whether this data item is visible or not.
     *
     * @return {@code TRUE} if the dataItem is visible
     */
    public boolean isVisible();

    /**
     * Returns a boolean indicating whether this data item is selected or not.
     *
     * @return {@code TRUE} if the dataItem is selected
     */
    public boolean isSelected();

    /**
     * Toggles between selected and not-selected states.
     */
    public void toggleSelect();

    /**
     * Returns a string containing the values for a given set of properties.
     *
     * @param properties the properties that will be exported
     *
     * @return the string representation
     */
    public String exportAsString(SortedSet<GenericProperty> properties);

    /**
     * Imports the property values from a string.
     *
     * @param string containing the set of values for all properties inside
     * {@code properties}
     * @param properties the properties that will be imported
     */
    public void importFromString(String string, List<GenericProperty> properties);

    /**
     * Restores the data item from the given intermediate representation.
     *
     * @param item the intermediate representation
     */
    public void restoreFromIntermediate(IntermediateDataItem item);
}
