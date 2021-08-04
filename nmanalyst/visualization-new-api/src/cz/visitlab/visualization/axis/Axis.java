package cz.visitlab.visualization.axis;

import com.caversoft.color.Color;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.IDataContainerEventListener;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.renderer.axis.AxisTick;
import java.awt.Graphics2D;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import lombok.NonNull;

/**
 * The default representation of an axis. The axis aggregates information about property values of data items from a
 * data container.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class Axis implements IDataContainerEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property associated with this axis.
     */
    protected IPropertyID property;
    /**
     * The data container storing the data items used to generate this axis.
     */
    protected IDataContainer<? extends IDataItem> container;

//==============================================================================
// Constructors
//==============================================================================  
    /**
     * Constructs a new {@link Axis} associated with a custom property and particular data container.
     *
     * @param property  the property associated with the axis
     * @param container the data container storing the actual data items
     */
    public Axis(@NonNull IPropertyID property, @NonNull IDataContainer<? extends IDataItem> container) {
        this.property = property;
        this.container = container;
        this.container.registerListener(this);
        update();
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Converts a property value to a coordinate in Java2D space. The method internally calls
     * {@link #valueToJava2D(PropertyValue, RenderArea, AxisType, IPropertyID)} method while using the property
     * associated with this axis and extracts the value from the provided data item.
     *
     * @param item the data item whose property value will be used
     * @param area the available area for the visualization
     * @param type the axis type
     *
     * @return the Java2D coordinate along the associated axis
     */
    public double valueToJava2D(@NonNull IDataItem item, @NonNull RenderArea area, @NonNull AxisType type) {
        return valueToJava2D(item.getPropertyValue(property), area, type, property);
    }

    /**
     * Converts a property value to a coordinate in Java2D space. The method internally calls
     * {@link #valueToJava2D(IDataItem, RenderArea, AxisType)} and rounds the value to the closest integer value.
     *
     * @param item the data item whose property value will be used
     * @param area the available area for the visualization
     * @param type the axis type
     *
     * @return the Java2D coordinate along the associated axis
     */
    public int valueToJava2DInt(@NonNull IDataItem item, @NonNull RenderArea area, @NonNull AxisType type) {
        return (int) Math.round(valueToJava2D(item, area, type));
    }

    /**
     * Converts a property value to a coordinate in Java2D space. The method internally calls
     * {@link #valueToJava2D(PropertyValue, RenderArea, AxisType, IPropertyID)} method while using the property
     * associated with this axis for sorting the values.
     *
     * @param value the property value
     * @param area  the available area for the visualization
     * @param type  the axis type
     *
     * @return the Java2D coordinate along the associated axis
     */
    public double valueToJava2D(@NonNull PropertyValue value, @NonNull RenderArea area, @NonNull AxisType type) {
        return valueToJava2D(value, area, type, property);
    }

    /**
     * Calculates the ticks and their positions along the axis in Java2D space. The method internally calls
     * {@link #computeTicks(Graphics2D, RenderArea, AxisType, IPropertyID)} method while using the property associated
     * with this axis for sorting the values.
     *
     * @param g2d  the graphics device
     * @param area the area in which the plot should be drawn
     * @param type the axis type
     *
     * @return a list of axis ticks
     */
    public List<AxisTick> computeTicks(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull AxisType type) {
        return computeTicks(g2d, area, type, property);
    }

    /**
     * Returns the color for a data item using the property associated with this axis. The method internally calls
     * {@link #getColor(PropertyValue)} method using a value extracted from a specified item.
     *
     * @param item the data item for which the color is requested
     *
     * @return the color associated with the item
     */
    public Color getColor(@NonNull IDataItem item) {
        return getColor(item.getPropertyValue(property));
    }

    /**
     * Returns the default color for this axis. The method returns the default color of the associated property.
     *
     * @return the default color for this axis
     */
    public Color getDefaultColor() {
        return PropertyController.getDefault().getProperty(property).getDefaultColor();
    }

//==============================================================================
// IDataContainerEventListener
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void onDataContainerModified(IDataContainer<? extends IDataItem> container, Collection<? extends IDataItem> added, Collection<? extends IDataItem> removed) {
        update();
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the property associated with this axis.
     *
     * @return the associated property
     */
    public IPropertyID getProperty() {
        return property;
    }

    /**
     * Returns all unsorted property values along this axis. The values are extracted directly from the associated data
     * container.
     *
     * @return the property values
     */
    public Set<PropertyValue> getUnsortedValues() {
        return container.getUniqueValues(property);
    }
    
    /**
     * Returns all sorted property values along this axis. The values are extracted directly from the associated data
     * container.
     *
     * @return the property values
     */
    public List<PropertyValue> getSortedValues() {
        return container.getSortedUniqueValues(property, SortingOrder.ASCENDING);
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Converts a data value to a coordinate in Java2D space.
     * <p>
     * The values along the axis can be ordered based on a specified {@code sortBy} property.
     * <p>
     * For axes with ascending order, values increase from left to right for horizontal axis, bottom to top for vertical
     * axis, and clock-wise for circular axis. When the axis has descending order, the values increase in the opposite
     * direction.
     * <p>
     * The implementation is left to child classes to handle different types of axes.
     *
     * @param value  the property value
     * @param area   the available area for the visualization
     * @param type   the axis type
     * @param sortBy the property used to sort the values along the axis
     *
     * @return the Java2D coordinate along the given axis for horizontal and vertical axes, or angle for circular axis
     */
    public abstract double valueToJava2D(PropertyValue value, RenderArea area, AxisType type, IPropertyID sortBy);

    /**
     * Calculates axis ticks and their positions along the axis in Java2D space.
     * <p>
     * The implementation is left to child classes to handle different types of axes.
     *
     * @param g2d    the graphics device
     * @param area   the area in which the plot should be drawn
     * @param type   the axis type
     * @param sortBy the property used to sort the values along the axis
     *
     * @return the list of axis ticks
     */
    public abstract List<AxisTick> computeTicks(Graphics2D g2d, RenderArea area, AxisType type, IPropertyID sortBy);

    /**
     * Returns the color associated with a specified property value.
     * <p>
     * The implementation is left to child classes to handle different types of axes.
     *
     * @param value the property value for which the color is requested
     *
     * @return the color associated with the specified property
     */
    public abstract Color getColor(PropertyValue value);

    /**
     * Updates the axis from the associated container.
     * <p>
     * The implementation is left to child classes to handle different types of axes.
     */
    protected abstract void update();
}
