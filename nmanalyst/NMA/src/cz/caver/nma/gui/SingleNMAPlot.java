package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import cz.caver.visualization.tunnel.aam.gui.GraphCursor;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.text.DecimalFormat;
import java.util.Collection;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.NumberTickUnit;
import org.jfree.data.Range;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;

/**
 *
 * @author Jan Byska
 */
public class SingleNMAPlot extends MatrixPlot implements DatasetEventListener {

    private final NMAController nmaController;

    private static final Log LOG = new Log(Functions.class);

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

    /**
     * Check if a property exists in the dataset and has valid values
     */
    private boolean isPropertyAvailableInDataset(NMADataset dataset, GenericProperty property) {
        if (dataset == null || property == null || dataset.getDataItems().isEmpty()) {
            return false;
        }

        return dataset.getDataItems().stream()
                .anyMatch(item -> {
                    return item.getProperties().contains(property);
                });
    }

    /**
     * Draws a message when the dataset is empty
     */
    private void drawEmptyDatasetMessage(Graphics2D g2d, Rectangle2D area) {
        // Use a slightly larger, bold font for better visibility
        g2d.setColor(Color.DARK_GRAY);
        g2d.setFont(new Font("Dialog", Font.BOLD, 16));

        String message = "No chart data available";
        FontMetrics fm = g2d.getFontMetrics();
        int messageWidth = fm.stringWidth(message);

        // Center the message in the area
        float x = (float) (area.getX() + (area.getWidth() - messageWidth) / 2);
        float y = (float) (area.getY() + area.getHeight() / 2);

        g2d.drawString(message, x, y);

        // Add a smaller hint below
        g2d.setFont(new Font("Dialog", Font.PLAIN, 12));
        String hintMessage = "Compute sphere chart to visualize data";
        int hintWidth = g2d.getFontMetrics().stringWidth(hintMessage);
        float hintX = (float) (area.getX() + (area.getWidth() - hintWidth) / 2);
        float hintY = y + 25;

        g2d.drawString(hintMessage, hintX, hintY);
    }

    /**
     * Safely draws property legends with error handling
     */
    private void drawPropertyLegendSafely(Graphics2D g2d, Rectangle2D legend, NMADataset datasetNMA) {
        try {
            if (nmaController.getReturnSortedMapByStruct(nmaController.getSelectedStructure()) != null) {
                QuantitativeProperty_OLD<IDataItem_OLD> property
                        = (QuantitativeProperty_OLD<IDataItem_OLD>) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.NMA_RANK);

                if (isPropertyAvailableInDataset(datasetNMA, property)) {
                    Range range = new Range(0, 1);
                    NumberAxis axis = property.getAxis(range);

                    DecimalFormat formater = new DecimalFormat();
                    formater.setMaximumFractionDigits(0);
                    formater.setMinimumFractionDigits(0);
                    axis.setNumberFormatOverride(formater);
                    axis.setTickUnit(new NumberTickUnit(0));

                    property.drawLegend(g2d, RectangleEdge.TOP, legend, axis.getRange());
                } else {
                    // Draw placeholder legend
                    drawPlaceholderLegend(g2d, legend, "Legend unavailable");
                }
            }
        } catch (Exception ex) {
            LOG.warn("Error drawing property legend: " + ex.getMessage());
            drawPlaceholderLegend(g2d, legend, "Legend unavailable");
        }
    }

    /**
     * Draw a placeholder legend when the real one can't be drawn
     */
    private void drawPlaceholderLegend(Graphics2D g2d, Rectangle2D area, String message) {
        g2d.setColor(new Color(240, 240, 240));
        g2d.fill(area);
        g2d.setColor(Color.GRAY);
        g2d.draw(area);

        g2d.setColor(Color.DARK_GRAY);
        g2d.setFont(new Font("Dialog", Font.PLAIN, 11));
        float x = (float) (area.getX() + 5);
        float y = (float) (area.getY() + area.getHeight() / 2);
        g2d.drawString(message, x, y);
    }

    /**
     * Overridden draw method with robust property checking
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        if (nmaController.getSelectedStructure() == null) {
            return;
        }

        NMADataset datasetNMA = nmaController.getDataset(NMADataType.NMA);
        if (datasetNMA == null || datasetNMA.getDataItems().isEmpty()) {
            drawEmptyDatasetMessage(g2d, area);
            return;
        }

        double maxSpheres = 1d;
        double maxModes = nmaController.getSingleNMAPlotMaxModes();

        try {
            QuantitativeProperty_OLD<IDataItem_OLD> propertySpheres
                    = (QuantitativeProperty_OLD<IDataItem_OLD>) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);

            if (isPropertyAvailableInDataset(datasetNMA, propertySpheres)) {
                try {
                    Range range = datasetNMA.getPropertyValuesRange(propertySpheres, false);
                    if (range != null) {
                        maxSpheres = range.getUpperBound() + 1d;
                    }
                } catch (Exception ex) {
                    LOG.debug("Error getting sphere range: " + ex.getMessage());
                }
            } else {
                LOG.debug("No items with SPHERE_ID property found, using default value");
            }
        } catch (Exception ex) {
            LOG.warn("Error getting property ranges: " + ex.getMessage());
        }

        double x = area.getX() + maxModes * BLOCK_WIDTH + 40;
        double LEGEND_WIDTH = area.getWidth() - x;
        Rectangle2D legend = new Rectangle2D.Double(x, 10, LEGEND_WIDTH, 100);

        // Recompute area for cursor drawing
        Rectangle2D cursorArea = new Rectangle2D.Double(area.getX(),
                TOP_AXIS_SIZE + 2 * 5 + area.getY(),
                BLOCK_WIDTH * maxModes + area.getX() - 2,
                BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY() - 2);

        rightLabelSphereArea.setRect(cursorArea);

        DecimalFormat formater = new DecimalFormat();
        formater.setMaximumFractionDigits(0);
        formater.setMinimumFractionDigits(0);
        domainAxis.setNumberFormatOverride(formater);
        rangeAxis.setNumberFormatOverride(formater);

        domainAxis.setTickUnit(new NumberTickUnit(0));
        rangeAxis.setTickUnit(new NumberTickUnit(0));

        if (BLOCK_WIDTH > 0d) {
            // Draw property legend safely
            drawPropertyLegendSafely(g2d, legend, datasetNMA);

            domainAxis.setRange(area.getX(), BLOCK_WIDTH * maxModes + area.getX() - 2);
            rangeAxis.setRange(TOP_AXIS_SIZE + 2 * 5 + area.getY(), BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY() - 2);
        }

        Rectangle2D dataArea = cursorArea;
        cursorsPlotArea.setRect(dataArea);

        super.setIsNormalModeView(true);

        try {
            super.draw(g2d, area);
        } catch (Exception ex) {
            LOG.warn("Error in super.draw: " + ex.getMessage());
        }

        areaOffsetX = area.getX();
        areaOffsetY = area.getY();

        cursorVertRight.setValue(cursorVertLeft.getValue() + BLOCK_WIDTH);
        cursorHorizontalUp.setValue(cursorHorizontalDown.getValue() + BLOCK_HEIGHT);

        g2d.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(Color.black);

        // Draw cursors
        if (cursorVertLeft.getValue() < cursorsPlotArea.getWidth() && cursorVertRight.getValue() > BLOCK_WIDTH) {
            g2d.draw(new Line2D.Double(cursorVertLeft.getValue(), cursorsPlotArea.getY(),
                    cursorVertLeft.getValue(), cursorsPlotArea.getHeight()));
            g2d.draw(new Line2D.Double(cursorVertRight.getValue(), cursorsPlotArea.getY(),
                    cursorVertRight.getValue(), cursorsPlotArea.getHeight()));
        }

        if (cursorHorizontalUp.getValue() >= TOP_AXIS_SIZE + 2 * 5 + area.getY()) {
            g2d.draw(new Line2D.Double(cursorsPlotArea.getX(), cursorHorizontalDown.getValue(),
                    cursorsPlotArea.getWidth(), cursorHorizontalDown.getValue()));
            g2d.draw(new Line2D.Double(cursorsPlotArea.getX(), cursorHorizontalUp.getValue(),
                    cursorsPlotArea.getWidth(), cursorHorizontalUp.getValue()));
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
    public SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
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

    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {

    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }
}
