package cz.visitlab.visualization.renderer.channel;

import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;
import java.awt.Graphics2D;
import lombok.NonNull;

/**
 * The base class for all visual channels describing the appearance of {@link AbstractVisualMark} instances.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of values represented by this channel
 */
public abstract class AbstractVisualChannel<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property that will be mapped to this channel.
     */
    protected IPropertyID property;
    /**
     * The flag determining if this channel is active.
     */
    // protected boolean active;
    /**
     * The override value (can be null).
     */
    protected T value = null;

//==============================================================================
// Constructors
//==============================================================================   
    /**
     * Constructs a new {@link AbstractVisualChannel} linked to a property.
     *
     * @param property the property driving behavior of this visual channel
     */
    public AbstractVisualChannel(@NonNull IPropertyID property) {
        this.property = property;
    }

    /**
     * Constructs a new {@link AbstractVisualChannel} with an explicit value.
     *
     * @param value the value that will be used by this visual channel
     */
    public AbstractVisualChannel(@NonNull T value) {
        this.value = value;
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Applies this visual channel to a mark.
     *
     * @param mark the visual mark which this channel should be applied to
     * @param view the data view containing all data
     * @param g2d  the graphics context in which the mark should be rendered
     */
    public abstract void apply(@NonNull AbstractVisualMark mark, @NonNull IDataView<? extends IDataItem> view, @NonNull Graphics2D g2d);

    /**
     * Reverts this visual channel influence on the mark.
     *
     * @param mark the visual mark which this channel should be applied to
     * @param view the data view containing all data
     * @param g2d  the graphics context in which the mark should be rendered
     */
    public abstract void revert(@NonNull AbstractVisualMark mark, @NonNull IDataView<? extends IDataItem> view, @NonNull Graphics2D g2d);

}
