package cz.visitlab.visualization.renderer.axis;

import cz.visitlab.visualization.properties.values.PropertyValue;
import lombok.NonNull;

/**
 * The base class for all labeled ticks along an axis.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AxisTick {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property value associated with this tick.
     */
    protected PropertyValue value;
    /**
     * The precomputed location of this tick along the axis in Java2D space.
     */
    protected double location;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AxisTick} with a custom value and location.
     *
     * @param value    the tick value
     * @param location the location of the tick along the axis in Java2D space
     */
    public AxisTick(@NonNull PropertyValue value, double location) {
        this.value = value;
        this.location = location;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the tick value.
     *
     * @return the tick value
     */
    public PropertyValue getValue() {
        return value;
    }

    /**
     * Returns a location of the tick along the axis in Java2D space.
     *
     * @return the tick location along the axis
     */
    public double getLocation() {
        return location;
    }

    /**
     * Returns a location of the tick along the axis in Java2D space rounded to the nearest integer.
     *
     * @return the tick location along the axis
     */
    public int getLocationInt() {
        return (int) Math.round(location);
    }

    /**
     * Returns a tick label.
     *
     * @return the tick label
     */
    public String getLabel() {
        return value.toString();
    }

}
