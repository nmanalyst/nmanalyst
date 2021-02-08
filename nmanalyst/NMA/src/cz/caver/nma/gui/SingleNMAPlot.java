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
    protected GraphCursor cursorVertLeft = new GraphCursor();
    protected GraphCursor cursorVertRight = new GraphCursor();
    protected GraphCursor cursorHorizontalDown = new GraphCursor();
    protected GraphCursor cursorHorizontalUp = new GraphCursor();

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

        /*LinkedHashMap<NMA, Double> map = null;
        if (NMAController.getDefault().isColoringByAverageOveralp()) {
            map = NMAController.getDefault().getReturnSortedMap();
        } else {
            map = NMAController.getDefault().getReturnSortedMapSingleMode();
        }

        if (map != null) {
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (NMA nma : map.keySet()) {
                double value = 0;
                if (map.containsKey(nma)) {
                    value = Math.abs(map.get(nma));
                }
                min = Math.min(min, value);
                max = Math.max(max, value);
            }

            

            PropertyHelper.getQuantitativeProperty_OLD(NMAPropertyID.NMA_RANK).drawLegend(g2d, RectangleEdge.TOP, legend, new Range(min, max));
        }*/
        NMADataset datasetNMA = nmaController.getDataset(NMADataType.NMA);
        QuantitativeProperty_OLD<IDataItem_OLD> property = (QuantitativeProperty_OLD<IDataItem_OLD>) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.MODE);
        double max = datasetNMA.getPropertyValuesRange((QuantitativeProperty_OLD<IDataItem_OLD>) property, false).getUpperBound();

        double x = area.getX() + datasetNMA.getColumnKeys().size() * BLOCK_WIDTH + 5;
        Rectangle2D legend = new Rectangle2D.Double(x, 10, area.getWidth() - x, 100);

        double cursorPlotWidth = x - 5;

        // Recompute area for cursorVertLeft drawing
        Rectangle2D cursorArea = new Rectangle2D.Double(0, area.getY(), cursorPlotWidth, area.getHeight());

        //domainAxis.setRange(0, datasetNMA.getPropertyValuesRange(PropertyController_OLD.getDefault().getIdentifier(property), true).getUpperBound());
        domainAxis.setRange(0, cursorPlotWidth);
        //domainAxis = property.getAxis(range);

        DecimalFormat formater = new DecimalFormat();
        formater.setMaximumFractionDigits(0);
        formater.setMinimumFractionDigits(0);
        domainAxis.setNumberFormatOverride(formater);

        domainAxis.setTickUnit(new NumberTickUnit(1));

        property.drawLegend(g2d, RectangleEdge.TOP, legend, datasetNMA);
        //property.drawLegend(g2d, RectangleEdge.TOP, legend, axis);

        // Reserves space for range axis.
        AxisSpace axisSpace = new AxisSpace();
        //axisSpace = rangeAxis.reserveSpace(g2d, this, cursorArea, rangeAxisOrientation, axisSpace);
        Rectangle2D dataArea = integerise(axisSpace.shrink(cursorArea, null));
        cursorsPlotArea.setRect(dataArea);

        super.draw(g2d, area);
        areaOffsetX = area.getX();
        areaOffsetY = area.getY();
        cursorVertRight.setValue(cursorVertLeft.getValue() + BLOCK_WIDTH);
        double pixelsDown = domainAxis.valueToJava2D(cursorHorizontalDown.getValue(), cursorsPlotArea, RectangleEdge.TOP);
        if (cursorVertLeft.getValue() <= cursorArea.getWidth() && cursorVertRight.getValue() <= cursorArea.getWidth()) {
            cursorVertLeft.draw(g2d, domainAxis, cursorsPlotArea);
            cursorVertRight.draw(g2d, domainAxis, cursorsPlotArea);
        }
        if (cursorHorizontalDown.getValue() <= cursorArea.getHeight() && cursorHorizontalUp.getValue() <= cursorArea.getHeight()) {
            g2d.draw(new Line2D.Double(0d, pixelsDown, area.getWidth(), pixelsDown));
            g2d.draw(new Line2D.Double(0d, pixelsDown + BLOCK_HEIGHT, area.getWidth(), pixelsDown + BLOCK_HEIGHT));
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
