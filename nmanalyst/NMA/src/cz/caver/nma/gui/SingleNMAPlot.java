/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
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
import cz.caver.visualization.shapes.RectangularDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import cz.caver.visualization.tunnel.aam.gui.GraphCursor;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.text.DecimalFormat;
import org.jfree.chart.axis.AxisSpace;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.NumberTickUnit;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;

/**
 *
 * @author Jan Byska
 */
public class SingleNMAPlot extends MatrixPlot {

    private final NMAController nmaController;

    /**
     * The domain axis.
     */
    private NumberAxis domainAxis = new NumberAxis();
    //private final Rectangle2D area = new Rectangle2D.Double(0, 0, 800, 800);
    //cursorsPlotArea = integerise(area);
    private Rectangle2D cursorsPlotArea = new Rectangle2D.Double();
    private double areaOffsetX = 0d;
    private double areaOffsetY = 0d;
    /**
     * The range axis.
     */
    private final NumberAxis rangeAxis = new NumberAxis();
    /**
     * The orientation of range axis.
     */
    private final RectangleEdge rangeAxisOrientation = RectangleEdge.RIGHT;
    private final RectangleEdge domainAxisOrientation = RectangleEdge.TOP;
    protected GraphCursor cursorVertLeft = new GraphCursor();
    protected GraphCursor cursorVertRight = new GraphCursor();
    protected GraphCursor cursorHorizontalDown = new GraphCursor();
    protected GraphCursor cursorHorizontalUp = new GraphCursor();
    protected Rectangle2D rightLabelSphereArea = new Rectangle2D.Double();

    public SingleNMAPlot(IMatrixDataset dataset) {
        super(dataset);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    @Override
    protected void registerDataItemShape(AbstractDataItemShape shape) {
        super.registerDataItemShape(shape);

        if ((nmaController.getSingleStroredBlockHeight() == this.BLOCK_HEIGHT
                || nmaController.getSingleStroredBlockWidth() == this.BLOCK_WIDTH)) {
//                && !nmaController.getIsMatrixPlotChanged()) {
            if (shape instanceof SimpleDataItemNMAShape || shape instanceof SimpleDataItemSphereLabelShape
                    || shape instanceof SimpleDataItemNMALabelShape) {
                RectangularDataItemShape nmaShape = null;
                if (shape instanceof SimpleDataItemNMAShape) {
                    nmaShape = (SimpleDataItemNMAShape) shape;
                } else if (shape instanceof SimpleDataItemSphereLabelShape) {
                    nmaShape = (SimpleDataItemSphereLabelShape) shape;
                } else if (shape instanceof SimpleDataItemNMALabelShape) {
                    nmaShape = (SimpleDataItemNMALabelShape) shape;
                }
                int xCenter = (int) nmaShape.getShape().getCenterX();
                int yCenter = (int) nmaShape.getShape().getCenterY();

                nmaController.addToQuadTree(xCenter, yCenter, shape);
            }
        } else if (nmaController.getQuad().getRoot() == null) {
            nmaController.storeSingleMatrixPlotSize(this.BLOCK_HEIGHT, this.BLOCK_WIDTH);
//            nmaController.getQuad().cleanse();
        } else {
            nmaController.getQuad().cleanse();
        }
//        String[] xs = shape.getShapeCoords().split(",");
//        int x = Integer.parseInt(xs[0]);
//        int y = Integer.parseInt(xs[1]);
//        SimpleEntry<Integer, Integer> ent = new SimpleEntry<>(x, y);
//        nmaController.addToShapeLinkedMap(ent, shape);
        // Insert shapes into the tree
//        nmaController.addToQuadTree(x1, y1, shape);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        NMADataset datasetNMA = nmaController.getDataset(NMADataType.NMA);
        QuantitativeProperty_OLD<IDataItem_OLD> propertyModes = (QuantitativeProperty_OLD<IDataItem_OLD>) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.MODE);
        double maxModes = datasetNMA.getPropertyValuesRange((QuantitativeProperty_OLD<IDataItem_OLD>) propertyModes, false).getUpperBound() - 5d;
        QuantitativeProperty_OLD<IDataItem_OLD> propertySpheres = (QuantitativeProperty_OLD<IDataItem_OLD>) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
        double maxSpheres = datasetNMA.getPropertyValuesRange((QuantitativeProperty_OLD<IDataItem_OLD>) propertySpheres, false).getUpperBound() + 1d;

        double x = area.getX() + maxModes * BLOCK_WIDTH + 5;
        double LEGEND_WIDTH = area.getWidth() - x;
        Rectangle2D legend = new Rectangle2D.Double(x, 10, LEGEND_WIDTH, 100);

        double cursorPlotWidth = x - 5;
        double cursorPlotHeight = maxSpheres * BLOCK_HEIGHT;

        rightLabelSphereArea.setRect(area.getX(), area.getY(), cursorPlotWidth + LEFT_AXIS_SIZE + 2 * 5, area.getHeight());

        // Recompute area for cursorVertLeft drawing
        Rectangle2D cursorArea = integerise(new Rectangle2D.Double(area.getX(), area.getY() + TOP_AXIS_SIZE + 2 * 5, cursorPlotWidth, area.getHeight() - TOP_AXIS_SIZE - 2 * 5));

        domainAxis.setRange(0, cursorPlotWidth);
        rangeAxis.setRange(0, cursorPlotHeight);

        DecimalFormat formater = new DecimalFormat();
        formater.setMaximumFractionDigits(1);
        formater.setMinimumFractionDigits(1);
        domainAxis.setNumberFormatOverride(formater);
        rangeAxis.setNumberFormatOverride(formater);

        domainAxis.setTickUnit(new NumberTickUnit(1));
        rangeAxis.setTickUnit(new NumberTickUnit(1));

        if (BLOCK_WIDTH > 0d) {
            propertyModes.drawLegend(g2d, RectangleEdge.TOP, legend, datasetNMA);
        }

        // Reserves space for range axis.
        AxisSpace axisSpace = new AxisSpace();
        axisSpace = domainAxis.reserveSpace(g2d, this, cursorArea, domainAxisOrientation, axisSpace);
        Rectangle2D dataArea = integerise(axisSpace.shrink(cursorArea, null));

        //cursorsPlotArea.setRect(cursorArea);
        cursorsPlotArea.setRect(dataArea);

        super.draw(g2d, area);
        areaOffsetX = area.getX();
        areaOffsetY = area.getY();
        cursorVertRight.setValue(cursorVertLeft.getValue() + BLOCK_WIDTH);
        cursorHorizontalUp.setValue(cursorHorizontalDown.getValue() + BLOCK_HEIGHT);
        double pixelsDown = domainAxis.valueToJava2D(cursorHorizontalDown.getValue(), cursorsPlotArea, RectangleEdge.TOP);
        double pixelsLeft = domainAxis.valueToJava2D(cursorVertLeft.getValue(), cursorsPlotArea, RectangleEdge.TOP);

        double pixelsUp = domainAxis.valueToJava2D(cursorHorizontalUp.getValue(), cursorsPlotArea, RectangleEdge.TOP);
        double pixelsRight = domainAxis.valueToJava2D(cursorVertRight.getValue(), cursorsPlotArea, RectangleEdge.TOP);
        //if (cursorVertLeft.getValue() < cursorsPlotArea.getWidth() && cursorVertRight.getValue() <= cursorsPlotArea.getWidth()
        //        && cursorVertRight.getValue() > BLOCK_WIDTH) {
        g2d.draw(new Line2D.Double(pixelsLeft, TOP_AXIS_SIZE + 2 * 5, pixelsLeft, cursorsPlotArea.getHeight() + TOP_AXIS_SIZE + 2 * 5));
        g2d.draw(new Line2D.Double(pixelsRight, TOP_AXIS_SIZE + 2 * 5, pixelsRight, cursorsPlotArea.getHeight() + TOP_AXIS_SIZE + 2 * 5));
        //}
        //if (/*cursorHorizontalDown.getValue() < cursorArea.getHeight() && cursorHorizontalUp.getValue() <= cursorArea.getHeight()
        //        &&*/cursorHorizontalUp.getValue() > BLOCK_HEIGHT) {
        g2d.draw(new Line2D.Double(0d, pixelsDown, cursorsPlotArea.getWidth() + LEFT_AXIS_SIZE + 2 * 5, pixelsDown));
        g2d.draw(new Line2D.Double(0d, pixelsUp, cursorsPlotArea.getWidth() + LEFT_AXIS_SIZE + 2 * 5, pixelsUp));
        // }
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getColumnLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemNMALabelShape(item, area, new Color(224, 236, 244), true);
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
     *
     * @return
     */
    @Override
    protected SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemNMAShape(item, area, item.getColor(dataset.getZProperty(), dataset).toColor(), true);
    }

    public double getBLOCK_WIDTH() {
        return BLOCK_WIDTH;
    }

    public double getBLOCK_HEIGHT() {
        return BLOCK_HEIGHT;
    }

    /**
     * Returns the area within which all cursors are being drawn.
     */
    public Rectangle2D getCursorsPlotArea() {
        return cursorsPlotArea;
    }

    /**
     * Returns the domain axis.
     *
     * @return the domain axis
     */
    public NumberAxis getDomainAxis() {
        return domainAxis;
    }

    public double getAreaOffsetX() {
        return areaOffsetX;
    }

    public double getAreaOffsetY() {
        return areaOffsetY;
    }

    public Rectangle2D getRightLabelSphereArea() {
        return rightLabelSphereArea;
    }

    /**
     * Trims a rectangle to integer coordinates.
     *
     * @param rect the incoming rectangle.
     *
     * @return A rectangle with integer coordinates.
     */
    @Override
    protected Rectangle integerise(Rectangle2D rect) {
        int x0 = (int) Math.ceil(rect.getMinX());
        int y0 = (int) Math.ceil(rect.getMinY());
        int x1 = (int) Math.floor(rect.getMaxX());
        int y1 = (int) Math.floor(rect.getMaxY());
        return new Rectangle(x0, y0, (x1 - x0), (y1 - y0));
    }
}
