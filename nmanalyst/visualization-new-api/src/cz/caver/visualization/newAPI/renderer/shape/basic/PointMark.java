package cz.caver.visualization.newAPI.renderer.shape.basic;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.renderer.shape.AbstractVisualMark;
import cz.caver.visualization.newAPI.renderer.shape.RenderStyle;
import java.awt.geom.Ellipse2D;
import lombok.NonNull;

/**
 * The render shape that represents data items as points.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PointMark extends AbstractVisualMark {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The point width.
     */
    private int width = 6;
    /**
     * The point height.
     */
    private int height = 6;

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
        registerShape(new Ellipse2D.Double((int) (-width / 2.f), (int) (-height / 2.f), width, height), RenderStyle.FILL);
        labelLocation.setLocation(0, -10);
    }
}
