package cz.visitlab.visualization.renderer.shape.basic;

import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;
import cz.visitlab.visualization.renderer.shape.RenderStyle;
import java.awt.geom.Rectangle2D;
import lombok.NonNull;

/**
 * The render shape that represents data item as a block.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BlockMark extends AbstractVisualMark {
//==============================================================================
// Variables
//==============================================================================

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BlockShape} that will represent a specified data item.
     *
     * @param item the data item to represent
     */
    public BlockMark(@NonNull IDataItem item) {
        super(item);
        registerShape(new Rectangle2D.Double(-0.5, -0.5, 1, 1), RenderStyle.FILL);
    }
}
