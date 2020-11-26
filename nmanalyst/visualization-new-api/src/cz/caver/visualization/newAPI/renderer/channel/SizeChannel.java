package cz.caver.visualization.newAPI.renderer.channel;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.newAPI.renderer.shape.AbstractVisualMark;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import javax.vecmath.Vector2f;
import lombok.NonNull;

/**
 * The implementation of a size channel that can be used to modify size of visual marks.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SizeChannel extends AbstractVisualChannel<Vector2f> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The original transformation of the mark.
     */
    AffineTransform transform;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SizeChannel} linked to a property.
     *
     * @param property the property driving behavior of this visual channel
     */
    public SizeChannel(@NonNull IPropertyID property) {
        super(property);
    }

    /**
     * Constructs a new {@link SizeChannel} with an explicit value.
     *
     * @param value the value that will be used by this visual channel
     */
    public SizeChannel(@NonNull Vector2f value) {
        super(value);
    }

//==============================================================================
// AbstractVisualChannel
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void apply(@NonNull AbstractVisualMark mark, @NonNull IDataView<IDataItem> view, @NonNull Graphics2D g2d) {
        // Obtains the scale factor.
        Vector2f scale = getScalingFactor(mark);
        // Stores the original transformation.
        transform = mark.getTransform();
        // Applies scaling.
        mark.scale(scale.x, scale.y);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void revert(@NonNull AbstractVisualMark mark, @NonNull IDataView<IDataItem> view, @NonNull Graphics2D g2d) {
        if (transform != null) {
            mark.setTransform(transform); // TODO: this only resets the state before applying this channel
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a current scaling factor for a specified visual mark.
     *
     * @return the scaling factor
     */
    public Vector2f getScalingFactor(@NonNull AbstractVisualMark mark) {
        Vector2f scale = value;
        if (scale == null) {
            if (mark.getDataItem().hasProperty(property)) {
                PropertyValue value = mark.getDataItem().getPropertyValue(property);
                if (value.isNumber()) {
                    int scaling = (int) Math.max(0, value.doubleValue()); // TODO: use some predefined range
                    scale = new Vector2f(scaling, scaling);
                } else {
                    // no scaling
                    scale = new Vector2f(1, 1);
                }
            } else {
                // no scaling
                scale = new Vector2f(1, 1);
            }
        }
        return scale;
    }
}
