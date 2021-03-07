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
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.text.DecimalFormat;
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
    private GraphCursor cursorVertLeft = new GraphCursor();
    protected GraphCursor cursorVertRight = new GraphCursor();
    private GraphCursor cursorHorizontalDown = new GraphCursor();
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

        // Recompute area for cursorVertLeft drawing
        Rectangle2D columnLabelRectangle = new Rectangle2D.Double(area.getX(), area.getY(), BLOCK_WIDTH * maxModes - 1, TOP_AXIS_SIZE + 2 * 5);
        Rectangle2D rowLabelRectangle = new Rectangle2D.Double(
                area.getX() + BLOCK_WIDTH * maxModes - 1,
                area.getY(),
                area.getWidth() - (area.getX() + BLOCK_WIDTH * maxModes - 2 * 5 + 1),
                BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY());

        Rectangle2D cursorArea = new Rectangle2D.Double(area.getX(),
                TOP_AXIS_SIZE + 2 * 5 + area.getY(),
                BLOCK_WIDTH * maxModes + area.getX() - 2,
                BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY() - 2);

        rightLabelSphereArea.setRect(cursorArea);

        DecimalFormat formater = new DecimalFormat();
        formater.setMaximumFractionDigits(1);
        formater.setMinimumFractionDigits(1);
        domainAxis.setNumberFormatOverride(formater);
        rangeAxis.setNumberFormatOverride(formater);

        domainAxis.setTickUnit(new NumberTickUnit(1));
        rangeAxis.setTickUnit(new NumberTickUnit(1));

        if (BLOCK_WIDTH > 0d) {
            propertyModes.drawLegend(g2d, RectangleEdge.TOP, legend, datasetNMA);
            domainAxis.setRange(area.getX(), BLOCK_WIDTH * maxModes + area.getX() - 2);
            rangeAxis.setRange(TOP_AXIS_SIZE + 2 * 5 + area.getY(), BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY() - 2);
        }

        // Reserves space for range axis.
        //AxisSpace axisSpace = new AxisSpace();
        //axisSpace = domainAxis.reserveSpace(g2d, this, cursorArea, domainAxisOrientation, axisSpace);
        //axisSpace = rangeAxis.reserveSpace(g2d, this, cursorArea, rangeAxisOrientation, axisSpace);
        //Rectangle2D dataArea = integerise(axisSpace.shrink(cursorArea, null));
        Rectangle2D dataArea = cursorArea;

        //cursorsPlotArea.setRect(cursorArea);
        cursorsPlotArea.setRect(dataArea);

        super.setIsNormalModeView(true);
        super.draw(g2d, area);
        areaOffsetX = area.getX();
        areaOffsetY = area.getY();
        cursorVertRight.setValue(cursorVertLeft.getValue() + BLOCK_WIDTH);
        cursorHorizontalUp.setValue(cursorHorizontalDown.getValue() + BLOCK_HEIGHT);
        //double pixelsDown = domainAxis.valueToJava2D(cursorHorizontalDown.getValue(), cursorsPlotArea, RectangleEdge.TOP);
        //double pixelsLeft = domainAxis.valueToJava2D(cursorVertLeft.getValue(), cursorsPlotArea, RectangleEdge.TOP);
        g2d.setStroke(new BasicStroke(1.2f,
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        //double pixelsUp = domainAxis.valueToJava2D(cursorHorizontalUp.getValue(), cursorsPlotArea, RectangleEdge.TOP);
        //double pixelsRight = domainAxis.valueToJava2D(cursorVertRight.getValue(), cursorsPlotArea, RectangleEdge.TOP);

        if (cursorVertLeft.getValue() < cursorsPlotArea.getWidth() && cursorVertRight.getValue() > BLOCK_WIDTH) {
            g2d.draw(new Line2D.Double(cursorVertLeft.getValue(), cursorsPlotArea.getY(), cursorVertLeft.getValue(), cursorsPlotArea.getHeight()));
            g2d.draw(new Line2D.Double(cursorVertRight.getValue(), cursorsPlotArea.getY(), cursorVertRight.getValue(), cursorsPlotArea.getHeight()));
            //g2d.draw(new Line2D.Double(pixelsLeft, cursorsPlotArea.getY(), pixelsLeft, cursorsPlotArea.getHeight()));
            //g2d.draw(new Line2D.Double(pixelsRight, cursorsPlotArea.getY(), pixelsRight, cursorsPlotArea.getHeight()));
        }
        if (/*cursorHorizontalDown.getValue() < cursorArea.getHeight() && cursorHorizontalUp.getValue() <= cursorArea.getHeight()
                &&*/cursorHorizontalUp.getValue() >= TOP_AXIS_SIZE + 2 * 5 + cursorsPlotArea.getY()) {
            g2d.draw(new Line2D.Double(cursorsPlotArea.getX(), cursorHorizontalDown.getValue(), cursorsPlotArea.getWidth(), cursorHorizontalDown.getValue()));
            g2d.draw(new Line2D.Double(cursorsPlotArea.getX(), cursorHorizontalUp.getValue(), cursorsPlotArea.getWidth(), cursorHorizontalUp.getValue()));
            //g2d.draw(new Line2D.Double(cursorsPlotArea.getX(), pixelsUp, cursorsPlotArea.getWidth(), pixelsUp));
        }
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

    public GraphCursor getCursorVertLeft() {
        return cursorVertLeft;
    }

    public GraphCursor getCursorHorizontalDown() {
        return cursorHorizontalDown;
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
