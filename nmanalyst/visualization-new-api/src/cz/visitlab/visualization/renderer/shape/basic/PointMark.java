package cz.visitlab.visualization.renderer.shape.basic;

import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;
import cz.visitlab.visualization.renderer.shape.RenderStyle;
import java.awt.geom.Ellipse2D;
import lombok.NonNull;

/**
 * The render shape that represents data items as points.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PointMark extends AbstractVisualMark {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link PointShape} that will represent a specified data item.
     *
     * @param item the data item to represent
     */
    public PointMark(@NonNull IDataItem item) {
        super(item);
        registerShape(new Ellipse2D.Double(-0.5, -0.5, 1, 1), RenderStyle.FILL);
        labelLocation.setLocation(0, -10);
    }
}
