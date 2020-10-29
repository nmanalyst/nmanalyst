package cz.caver.visualization.shapes;

import com.caversoft.core.utilities.CodeUtils;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * An extension of rectangular shape that denotes the selected blocks with
 * crosses.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RectangularCrossDataItemShape extends SimpleDataItemShape<Rectangle2D> {

    /**
     * Constructs a new rectangular shape with given values.
     *
     * @param dataItem the corresponding data item
     * @param shape the shape representing the data item
     * @param paint the paint that should be used to render the shape
     * @param displayToolTip if {@code true} the data item shape will display
     * tool tip text on mouse hover
     *
     * @throws IllegalArgumentException if {@code dataItem} is {@code null}
     * @throws IllegalArgumentException if {@code shape} is {@code null}
     * @throws IllegalArgumentException if {@code paint} is {@code null}
     */
    public RectangularCrossDataItemShape(IDataItem_OLD dataItem, Rectangle2D shape, Paint paint, boolean displayToolTip) {
        super(
                CodeUtils.requireNonNull(dataItem, "dataItem"),
                CodeUtils.requireNonNull(shape, "shape"),
                CodeUtils.requireNonNull(paint, "paint"),
                displayToolTip
        );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void draw(Graphics2D g2d) {
        super.draw(g2d);

        if (getDataItem().isSelected()) {
            // Stores the current paint and transformation.
            Paint storedPaint = g2d.getPaint();
            AffineTransform storedTransformation = g2d.getTransform();

            // Applies the shape transformation.
            g2d.setTransform(transformation);

            // Draws a selection cross.
            g2d.setPaint(Color.BLACK);
            g2d.drawLine(
                    (int) shape.getMinX(),
                    (int) shape.getMinY(),
                    (int) shape.getMaxX(),
                    (int) shape.getMaxY());
            g2d.drawLine(
                    (int) shape.getMinX(),
                    (int) shape.getMaxY(),
                    (int) shape.getMaxX(),
                    (int) shape.getMinY());

            // Restores the previous paint and transformation.
            g2d.setPaint(storedPaint);
            g2d.setTransform(storedTransformation);
        }
    }
}
