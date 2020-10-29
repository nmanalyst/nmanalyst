package cz.caver.visualization.newAPI.renderer.channel;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.axis.Axis;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.renderer.shape.AbstractVisualMark;
import java.awt.Graphics2D;
import lombok.NonNull;

/**
 * The implementation of a color channel that can be used to modify the {@link AbstractVisualMark} color.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ColorChannel extends AbstractVisualChannel<Color> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The original color.
     */
    private java.awt.Color originalColor = Color.black;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ColorChannel} linked to a property.
     *
     * @param property the property driving behavior of this visual channel
     */
    public ColorChannel(@NonNull IPropertyID property) {
        super(property);
    }

    /**
     * Constructs a new {@link ColorChannel} with an explicit value.
     *
     * @param value the value that will be used by this visual channel
     */
    public ColorChannel(@NonNull Color value) {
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
        originalColor = g2d.getColor();

        Color color = value;
        if (color == null) {
            if (mark.getDataItem().hasProperty(property)) {
                Axis axis = view.getAxis(property, false);
                color = axis.getColor(mark.getDataItem());
            } else {
                color = Color.DEFAULT_COLOR;
            }
        }
        g2d.setColor(color.toColor());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void revert(@NonNull AbstractVisualMark mark, @NonNull IDataView<IDataItem> view, @NonNull Graphics2D g2d) {
        g2d.setColor(originalColor);
    }
}
