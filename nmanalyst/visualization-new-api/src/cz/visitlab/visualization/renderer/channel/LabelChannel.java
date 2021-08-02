package cz.visitlab.visualization.renderer.channel;

import com.caversoft.color.Color;
import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.renderer.axis.AxisRenderer;
import org.jfree.text.TextUtilities;
import org.jfree.ui.TextAnchor;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import lombok.NonNull;

/**
 * The implementation of a label channel that can be used to render labels on top of visual marks.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class LabelChannel extends AbstractVisualChannel<String> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link LabelChannel} linked to a property.
     *
     * @param property the property driving behavior of this visual channel
     */
    public LabelChannel(@NonNull IPropertyID property) {
        super(property);
    }

    /**
     * Constructs a new {@link LabelChannel} with an explicit value.
     *
     * @param value the value that will be used by this visual channel
     */
    public LabelChannel(@NonNull String value) {
        super(value);
    }

//==============================================================================
// AbstractVisualChannel
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void apply(@NonNull AbstractVisualMark mark, @NonNull IDataView<? extends IDataItem> view, @NonNull Graphics2D g2d) {
        String label = value;
        if (label == null) {
            if (mark.getDataItem().hasProperty(property)) {
                label = mark.getDataItem().getPropertyValue(property).stringValue();
            } else {
                label = "N/A";
            }

        }

        if (!label.isEmpty()) {
            g2d.setFont(AxisRenderer.DEFAULT_TICK_LABEL_FONT);
            g2d.setColor(Color.black);

            Point2D location = mark.getLabelLocation();
            TextUtilities.drawAlignedString(label, g2d, (int) location.getX(), (int) location.getY(), TextAnchor.CENTER);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void revert(@NonNull AbstractVisualMark mark, @NonNull IDataView<? extends IDataItem> view, @NonNull Graphics2D g2d) {
    }
}
