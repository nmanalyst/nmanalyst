package cz.caver.nma.gui;

import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import cz.caver.visualization.tunnel.aam.gui.GraphCursor;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import org.openide.util.Lookup;

/**
 *
 * @author Jan Byska
 */
public class CombineNMAPlot extends MatrixPlot {

    private final NMAController nmaController;

    private Rectangle2D cursorsPlotArea = new Rectangle2D.Double();

    private GraphCursor cursorVertLeft = new GraphCursor();
    protected GraphCursor cursorVertRight = new GraphCursor();
    private GraphCursor cursorHorizontalDown = new GraphCursor();
    protected GraphCursor cursorHorizontalUp = new GraphCursor();

    protected Rectangle2D rightLabelSphereArea = new Rectangle2D.Double();

    private double areaOffsetX = 0d;

    public CombineNMAPlot(IMatrixDataset dataset) {
        super(dataset);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        super.draw(g2d, area);

        NMADataset datasetNMA = nmaController.getDataset(NMADataType.COMBINE);

        double maxModes = nmaController.getCombineNMAPlotMaxModes();
        QuantitativeProperty_OLD<IDataItem_OLD> propertySpheres = (QuantitativeProperty_OLD<IDataItem_OLD>) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
        double maxSpheres = datasetNMA.getPropertyValuesRange((QuantitativeProperty_OLD<IDataItem_OLD>) propertySpheres, false).getUpperBound() + 1d;

        // Recompute area for cursorVertLeft drawing
        Rectangle2D cursorArea = new Rectangle2D.Double(area.getX(),
                TOP_AXIS_SIZE + 2 * 5 + area.getY(),
                BLOCK_WIDTH * maxModes + area.getX() - 2,
                BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY() - 2);

        rightLabelSphereArea.setRect(cursorArea);

        Rectangle2D dataArea = cursorArea;

        cursorsPlotArea.setRect(dataArea);

        cursorVertRight.setValue(cursorVertLeft.getValue() + BLOCK_WIDTH);
        cursorHorizontalUp.setValue(cursorHorizontalDown.getValue() + BLOCK_HEIGHT);

        areaOffsetX = area.getX();

        g2d.setColor(Color.black);
        if (cursorVertLeft.getValue() < cursorsPlotArea.getWidth() && cursorVertRight.getValue() > BLOCK_WIDTH) {
            g2d.draw(new Line2D.Double(cursorVertLeft.getValue(), cursorsPlotArea.getY(), cursorVertLeft.getValue(), cursorsPlotArea.getHeight()));
            g2d.draw(new Line2D.Double(cursorVertRight.getValue(), cursorsPlotArea.getY(), cursorVertRight.getValue(), cursorsPlotArea.getHeight()));
            //g2d.draw(new Line2D.Double(pixelsLeft, cursorsPlotArea.getY(), pixelsLeft, cursorsPlotArea.getHeight()));
            //g2d.draw(new Line2D.Double(pixelsRight, cursorsPlotArea.getY(), pixelsRight, cursorsPlotArea.getHeight()));
        }
        if (/*cursorHorizontalDown.getValue() < cursorArea.getHeight() && cursorHorizontalUp.getValue() <= cursorArea.getHeight()
                &&*/cursorHorizontalUp.getValue() >= TOP_AXIS_SIZE + 2 * 5 + area.getY()) {
            g2d.draw(new Line2D.Double(cursorsPlotArea.getX(), cursorHorizontalDown.getValue(), cursorsPlotArea.getWidth(), cursorHorizontalDown.getValue()));
            g2d.draw(new Line2D.Double(cursorsPlotArea.getX(), cursorHorizontalUp.getValue(), cursorsPlotArea.getWidth(), cursorHorizontalUp.getValue()));
            //g2d.draw(new Line2D.Double(cursorsPlotArea.getX(), pixelsUp, cursorsPlotArea.getWidth(), pixelsUp));
        }
    }

    @Override
    public void registerDataItemShape(AbstractDataItemShape shape) {
        super.registerDataItemShape(shape);

        if ((nmaController.getCombineStroredBlockHeight() == this.BLOCK_HEIGHT
                || nmaController.getCombineStroredBlockWidth() == this.BLOCK_WIDTH)) {
            if (shape instanceof SimpleDataItemNMAShape || shape instanceof SimpleDataItemSphereLabelShape
                    || shape instanceof SimpleDataItemCombineNMALabelShape) {
//                RectangularDataItemShape nmaShape = null;
//                if (shape instanceof SimpleDataItemNMAShape) {
//                    nmaShape = (SimpleDataItemNMAShape) shape;
//                } else if (shape instanceof SimpleDataItemSphereLabelShape) {
//                    nmaShape = (SimpleDataItemSphereLabelShape) shape;
//                } else if (shape instanceof SimpleDataItemCombineNMALabelShape) {
//                    nmaShape = (SimpleDataItemCombineNMALabelShape) shape;
//                }
//                int xCenter = (int) nmaShape.getShape().getCenterX();
//                int yCenter = (int) nmaShape.getShape().getCenterY();
//                nmaController.addToQuadTree(xCenter, yCenter, shape);
            }
        }
    }

    /**
     * Returns the area within which all cursors are being drawn.
     */
    public Rectangle2D getCursorsPlotArea() {
        return cursorsPlotArea;
    }

    public GraphCursor getCursorVertLeft() {
        return cursorVertLeft;
    }

    public GraphCursor getCursorHorizontalDown() {
        return cursorHorizontalDown;
    }

    public Rectangle2D getRightLabelSphereArea() {
        return rightLabelSphereArea;
    }

    public double getBLOCK_WIDTH() {
        return BLOCK_WIDTH;
    }

    public double getBLOCK_HEIGHT() {
        return BLOCK_HEIGHT;
    }

    public double getAreaOffsetX() {
        return areaOffsetX;
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getColumnLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemCombineNMALabelShape(item, area, new Color(224, 236, 244), true);
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getRowLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemSphereLabelShape(item, area, new Color(224, 236, 244), true);
    }

    /**
     * Returns the shape that will be used to render the actual data items.
     *
     * @param item the data item for which the shape is requested
     * @param area the allocated area for the shape in the plot
     * @return
     */
    @Override
    public SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemNMAShape(item, area, item.getColor(dataset.getZProperty(), dataset).toColor(), true);
    }

}
