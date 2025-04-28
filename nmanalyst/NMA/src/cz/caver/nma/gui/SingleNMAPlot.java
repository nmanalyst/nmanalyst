package cz.caver.nma.gui;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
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
import javax.swing.SwingUtilities;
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
     * Check if a property exists in the dataset and has valid values Enhanced
     * to check registration rather than just property access
     */
    private boolean isPropertyAvailableInDataset(NMADataset dataset, GenericProperty property) {
        if (dataset == null || property == null || dataset.getDataItems().isEmpty()) {
            return false;
        }

        // First check the properties map directly (fast path)
        if (dataset.getDatasetProperties() != null && dataset.getDatasetProperties().containsKey(property)) {
            return true;
        }

        // Then check data items for property registration
        for (int i = 0; i < Math.min(10, dataset.getDataItems().size()); i++) {
            IDataItem_OLD item = dataset.getDataItems().get(i);
            if (item != null && item.getProperties().contains(property)) {
                // Property exists but not in dataset's property map!
                LOG.info("Property " + property.getName() + " found on items but not in dataset properties map - fixing");

                // Force properties update
                dataset.ensureAllItemsHaveRequiredProperties();
                dataset.updateDatasetProperties();
                return true;
            }
        }

        return false;
    }

    public float getLEFT_AXIS_SIZE() {
        return LEFT_AXIS_SIZE;
    }

    public float getTOP_AXIS_SIZE() {
        return TOP_AXIS_SIZE;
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

        if (datasetNMA.getDataItems() != null && !datasetNMA.getDataItems().isEmpty()) {
            // Check if SPHERE_ID property is missing from datasetProperties
            try {
                datasetNMA.getPropertyValuesRange(
                        PropertyController_OLD.getDefault().getQuantitativeProperty(NMAPropertyID.SPHERE_ID), false);
            } catch (IllegalArgumentException ex) {
                // Property missing - force property update
                LOG.info("SPHERE_ID property missing - updating dataset properties");
                datasetNMA.ensureAllItemsHaveRequiredProperties();
                datasetNMA.updateDatasetProperties();
            }
        }

        // ADDED: Check for null lookup table and rebuild if necessary
        if (datasetNMA.isLookupTableRebuildNeeded()) {
            LOG.info("Lookup table needs rebuild in draw() - rebuilding now");
            try {
                datasetNMA.rebuildLookupTables();
            } catch (Exception ex) {
                LOG.error("Error rebuilding lookup table during rendering: " + ex.getMessage(), ex);
            }
        }
        // Update property cache at beginning of draw
        updatePropertyCache();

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

        // At end, draw cursors efficiently
        drawCursors(g2d);
    }

    /**
     * Optimized cursor drawing
     */
    private void drawCursors(Graphics2D g2d) {
        // Set graphics state once
        g2d.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(Color.black);

        // Draw vertical cursors if in range
        if (cursorVertLeft.getValue() < cursorsPlotArea.getWidth()
                && cursorVertRight.getValue() > BLOCK_WIDTH) {

            g2d.draw(new Line2D.Double(
                    cursorVertLeft.getValue(), cursorsPlotArea.getY(),
                    cursorVertLeft.getValue(), cursorsPlotArea.getHeight()));

            g2d.draw(new Line2D.Double(
                    cursorVertRight.getValue(), cursorsPlotArea.getY(),
                    cursorVertRight.getValue(), cursorsPlotArea.getHeight()));
        }

        // Draw horizontal cursors if in range  
        double minY = TOP_AXIS_SIZE + 2 * 5 + areaOffsetY;
        if (cursorHorizontalUp.getValue() >= minY) {
            g2d.draw(new Line2D.Double(
                    cursorsPlotArea.getX(), cursorHorizontalDown.getValue(),
                    cursorsPlotArea.getWidth(), cursorHorizontalDown.getValue()));

            g2d.draw(new Line2D.Double(
                    cursorsPlotArea.getX(), cursorHorizontalUp.getValue(),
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
     * Returns a data item shape with proper border rendering for NMA matrix
     * cells. Optimized for performance with cached property information.
     *
     * @param item The data item to render
     * @param area The area where the shape will be drawn
     * @return A properly configured shape for the data item
     */
    @Override
    public SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        // Use fast path for performance
        if (item == null || area == null) {
            return new SimpleDataItemNMAShape(item, area, Color.GRAY, true);
        }

        // Get the color directly using cached property ID and range
        Color cellColor = getCachedItemColor(item);

        // Create shape only with essential settings
        return new SimpleDataItemNMAShape(item, area, cellColor, true);
    }

// Cache for property information to avoid recalculation
    private NMAPropertyID cachedPropertyID = null;
    private Range cachedRange = null;
    private GenericProperty cachedZProperty = null;
    private long lastPropertyUpdateTime = 0;

    /**
     * Gets cell color using cached property information for performance
     */
    private Color getCachedItemColor(IDataItem_OLD item) {
        try {
            // Only update property info occasionally (every 500ms max)
            long currentTime = System.currentTimeMillis();
            if (cachedPropertyID == null || cachedRange == null
                    || currentTime - lastPropertyUpdateTime > 500) {

                updatePropertyCache();
                lastPropertyUpdateTime = currentTime;
            }

            // Use cached property info for color calculation
            return item.getColor(cachedPropertyID, cachedRange).toColor();
        } catch (Exception ex) {
            // Fast fallback
            return Color.GRAY;
        }
    }

    /**
     * Updates the property cache - called only when needed
     */
    private void updatePropertyCache() {
        if (dataset == null) {
            return;
        }

        // Get current Z property
        GenericProperty zProperty = dataset.getZProperty();
        if (zProperty == null) {
            cachedPropertyID = NMAPropertyID.SPHERE_OVERLAP;
            cachedRange = new Range(0, 1);
            return;
        }

        // Only recalculate if property has changed
        if (zProperty != cachedZProperty) {
            cachedZProperty = zProperty;

            // Convert property to ID (fast path for common properties)
            String propertyName = zProperty.getName();
            if (propertyName.contains("OVERLAP")) {
                cachedPropertyID = NMAPropertyID.SPHERE_OVERLAP;
            } else if (propertyName.contains("RADIUS_CHANGE")) {
                cachedPropertyID = NMAPropertyID.SPHERE_RADIUS_CHANGE;
            } else if (propertyName.contains("RADIUS")) {
                cachedPropertyID = NMAPropertyID.SPHERE_RADIUS;
            } else if (propertyName.contains("FLUCTUATION")) {
                cachedPropertyID = NMAPropertyID.SPHERE_FLUCTUATION;
            } else {
                // Fallback
                cachedPropertyID = NMAPropertyID.SPHERE_OVERLAP;
            }

            // Get range for property
            if (zProperty instanceof QuantitativeProperty_OLD) {
                try {
                    cachedRange = dataset.getPropertyValuesRange((QuantitativeProperty_OLD<?>) zProperty, true);
                    if (cachedRange == null || cachedRange.getLength() == 0) {
                        cachedRange = new Range(0, 1);
                    }
                } catch (Exception ex) {
                    cachedRange = new Range(0, 1);
                }
            } else {
                cachedRange = new Range(0, 1);
            }
        }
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

    public GraphCursor getCursorVertRight() {
        return cursorVertRight;
    }

    public GraphCursor getCursorHorizontalUp() {
        return cursorHorizontalUp;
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

    /**
     * Override onDatasetModified to ensure chart responds to dataset changes
     */
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
        /*LOG.info("Dataset modified notification received with "
        + (items != null ? items.size() : 0) + " items, removed: " + removed);*/

        Structure structure = nmaController.getSelectedStructure() != null ? nmaController.getSelectedStructure()
                : nmaController.getSelectedStructuresFromFirst().iterator().next();

        // Clear any cached data
        if (items != null && !items.isEmpty()) {
            // Force recalculation of ranges
            try {
                GenericProperty selectedProperty = nmaController.getSelGenericPropByStruct(structure);
                if (dataset != null && selectedProperty instanceof QuantitativeProperty_OLD) {
                    QuantitativeProperty_OLD<?> property = (QuantitativeProperty_OLD<?>) selectedProperty;
                    Range range = dataset.getPropertyValuesRange(property, true);
                    /*                    LOG.info("Recalculated range for " + property.getName()
                    + ": " + range.getLowerBound() + " to " + range.getUpperBound());*/
                }
            } catch (Exception ex) {
                LOG.warn("Error recalculating property range: " + ex.getMessage());
            }
        }

        // Force redraw and notify
        SwingUtilities.invokeLater(() -> {
            LOG.info("Forcing redraw after dataset modification");
            fireChangeEvent();
        });
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {

    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }
}
