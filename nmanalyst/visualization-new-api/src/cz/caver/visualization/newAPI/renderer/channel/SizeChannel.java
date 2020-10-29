package cz.caver.visualization.newAPI.renderer.channel;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.renderer.shape.AbstractVisualMark;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import lombok.NonNull;

/**
 * The implementation of a size channel that can be used to modify size of visual marks.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SizeChannel extends AbstractVisualChannel<Dimension> {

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
    public SizeChannel(@NonNull Dimension value) {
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
        Dimension scale = value;
        if (scale != null) {
            transform = mark.getTransform();
            mark.scale(scale.width, scale.height);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void revert(@NonNull AbstractVisualMark mark, @NonNull IDataView<IDataItem> view, @NonNull Graphics2D g2d) {
        if (transform != null) {
            mark.setTransform(transform);
        }
    }
}
