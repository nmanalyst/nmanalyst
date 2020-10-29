package cz.caver.visualization.properties;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.Objects;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.data.Range;
import org.jfree.ui.RectangleEdge;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The abstract representation of the biochemical or any other measurable
 * property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class GenericProperty implements Comparable<GenericProperty> {

    /**
     * The flag determining whether the property value should be cached in data
     * item after being computed for the first time.
     */
    private final boolean cacheable;
    /**
     * The priority of the property used when comparing (sorting) multiple
     * properties. The higher value the better.
     */
    protected int priority = 0;

    /**
     * Constructs a new {@link GenericProperty} instance.
     *
     * @param cacheable the flag determining whether the property value should
     * be cached in data item after the first access
     */
    public GenericProperty(boolean cacheable) throws IllegalArgumentException {
        this.cacheable = cacheable;
    }

    /**
     * Returns {@code true} if the property is cacheable. The cacheable property is stored in the data item after being
     * computed for the first time.
     *
     * @return the current value of the cacheable flag
     */
    public boolean isCacheable() {
        return cacheable;
    }

    /**
     * Returns the comparator that should be used when sorting based on this
     * property.
     * <p>
     * By default an instance of the default {@link PropertyValueComparator} is
     * returned.
     *
     * @return the comparator for sorting based on this property
     */
//    public Comparator<T> getComparator() {
//        return new PropertyValueComparator();
//    }
    /**
     * Returns the axis for this property scaled w.r.t. a given range.
     *
     * @param range the range of values on the axis
     * @return the scaled axis
     */
    @Deprecated
    public NumberAxis getAxis(Range range) {
        NumberAxis axis = new NumberAxis(getName());
        axis.setRange(range);
        return axis;
    }

    /**
     * Returns the name of this property.
     *
     * @return the name
     */
    public String getName() {
        return PropertyController_OLD.getDefault().getIdentifier(this).toString().replace('_', ' ');
    }

    /**
     * Sets a new priority for the property.
     *
     * @param priority the new priority to be set
     */
    public void setPriority(int priority) {
        this.priority = priority;
    }

    /**
     * Draws a legend for this property in a specified {@code Graphics2D}
     * context and inside a specified area. The legend color scale is compute
     * w.r.t. a specified range and the position is identified using
     * {@link RectangleEdge}.
     *
     * @param g2d the Graphics2D context into which the legend should be
     * rendered
     * @param direction the direction of drawing the legend
     * @param area the area where to render the legend
     * @param dataset used to obtain the axis range
     */
    public abstract void drawLegend(Graphics2D g2d, RectangleEdge direction, Rectangle2D area, IDataset<? extends IDataItem_OLD> dataset);

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        int hash = 5;
        return hash + getName().hashCode();
    }

    /**
     * Indicates whether some other object is "equal to" this property.
     * <p>
     * The two properties are considered to be equal if they have the same
     * names.
     *
     * @param object the object which will be compared with this property
     * @return {@code true} if this property is the same as the specified
     * {@code object}; {@code false} otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (object == null) {
            return false;
        }
        if (getClass() != object.getClass()) {
            return false;
        }
        final GenericProperty other = (GenericProperty) object;
        return Objects.equals(this.getName(), other.getName());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return getName();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The properties are compared based on their priorities and names.
     */
    @Override
    public int compareTo(GenericProperty o) {
        // Compares the priorities.
        int priorities = Integer.compare(priority, o.priority) * -1; // -1 because the higher priority the better
        if (priorities != 0) {
            return priorities;
        }

        // If the properties have the same priority then we use their names.
        return getName().compareTo(o.getName());
    }
}
