package cz.caver.visualization.newAPI.renderer.shape.basic;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.renderer.shape.AbstractVisualMark;
import cz.caver.visualization.newAPI.renderer.shape.RenderStyle;
import java.awt.geom.Line2D;
import lombok.NonNull;

/**
 * The render shape that represents data item as simple crosses.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CrossShape extends AbstractVisualMark {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link CrossShape} that will represent a specified data item.
     *
     * @param item the data item to represent
     */
    public CrossShape(@NonNull IDataItem item) {
        super(item);

        registerShape(new Line2D.Float(1, 0, 1, 0), RenderStyle.DRAW);
        registerShape(new Line2D.Float(0, 1, 0, 1), RenderStyle.DRAW);
    }
}
