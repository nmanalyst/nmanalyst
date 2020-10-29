package cz.caver.visualization.newAPI.renderer.shape.basic;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.renderer.shape.AbstractVisualMark;
import cz.caver.visualization.newAPI.renderer.shape.RenderStyle;
import java.awt.geom.Rectangle2D;
import lombok.NonNull;

/**
 * The render shape that represents a data item as a bar.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BarMark extends AbstractVisualMark {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BarMark} that will represent a specified data item.
     *
     * @param item the data item to represent
     */
    public BarMark(@NonNull IDataItem item) {
        super(item);
        registerShape(new Rectangle2D.Double(-0.5, 0, 1, 1), RenderStyle.FILL);
        labelLocation.setLocation(0, -10);
    }
    
    
    
}
