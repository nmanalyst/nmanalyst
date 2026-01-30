package cz.caver.nma.gui;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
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
import cz.visitlab.visualization.properties.IPropertyID;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Area;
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
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import java.lang.ref.WeakReference;

/**
 * Enhanced SingleNMAPlot with spatial index integration for efficient sphere
 * header detection
 */
public class SingleNMAPlot extends MatrixPlot implements DatasetEventListener {

    private final NMAController nmaController;
    private static final Log LOG = new Log(Functions.class);

    /**
     * The domain axis.
     */
    private NumberAxis domainAxis = new NumberAxis();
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

    // === Add bounds validation for cursor drawing ===
    private Rectangle2D effectiveCursorBounds = null;
    // === Store reference to effective bounds ===
    private Rectangle2D effectivePlotBounds = null;
    private boolean boundsUpdateNeeded = true;

    // Cache for property information to avoid recalculation
    private NMAPropertyID cachedPropertyID = null;
    private Range cachedRange = null;
    private GenericProperty cachedZProperty = null;
    private long lastPropertyUpdateTime = 0;

    // === SPATIAL INDEX INTEGRATION ===
    private WeakReference<SingleNMAPanel> cachedPanelRef = null;

    public SingleNMAPlot(IMatrixDataset dataset) {
        super(dataset);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    /**
     * Set reference to parent panel for spatial index integration This is
     * called from SingleNMAPanel.generatePlot()
     */
    void setParentPanel(SingleNMAPanel panel) {
        this.cachedPanelRef = new WeakReference<>(panel);
    }

    /**
     * Get parent panel through ThreadLocal rendering context with caching
     * fallback This is the most robust approach for rendering pipelines
     */
    private SingleNMAPanel getParentPanel() {
        // First try ThreadLocal
        SingleNMAPanel panel = SingleNMAPanel.getCurrentRenderingPanel();

        if (panel != null) {
            // Cache it for future use
            cachedPanelRef = new WeakReference<>(panel);
            return panel;
        }

        // Fallback to cached reference
        if (cachedPanelRef != null) {
            panel = cachedPanelRef.get();
            if (panel != null) {
                return panel;
            }
        }

        return null;
    }

    // === Method to receive bounds from panel ===
    public void setEffectivePlotBounds(Rectangle2D bounds) {
        this.effectivePlotBounds = bounds;
        this.boundsUpdateNeeded = false;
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
        // ============ FIX: Fill the entire area with background color ============
        g2d.setColor(new Color(250, 250, 250));
        g2d.fill(area);

        // Draw a subtle border
        g2d.setColor(Color.LIGHT_GRAY);
        g2d.draw(area);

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
     * Counts unique sphere IDs in the dataset as a fallback when range is
     * invalid
     */
    private double countUniqueSphereIds(NMADataset dataset) {
        if (dataset == null || dataset.getDataItems().isEmpty()) {
            return 1d;
        }

        java.util.Set<Integer> uniqueIds = new java.util.HashSet<>();
        for (NMADataItem item : dataset.getDataItems()) {
            int sphereId = item.getSphereId();
            if (sphereId >= 0) {
                uniqueIds.add(sphereId);
            }
        }

        if (uniqueIds.isEmpty()) {
            return 1d;
        }

        return uniqueIds.size();
    }

    /**
     * Draws a message when the dataset has invalid data
     */
    private void drawInvalidDataMessage(Graphics2D g2d, Rectangle2D area, String message) {
        // Fill background
        g2d.setColor(new Color(250, 250, 250));
        g2d.fill(area);

        // Draw border
        g2d.setColor(Color.LIGHT_GRAY);
        g2d.draw(area);

        // Draw main message
        g2d.setColor(Color.DARK_GRAY);
        g2d.setFont(new Font("Dialog", Font.BOLD, 16));

        FontMetrics fm = g2d.getFontMetrics();
        int messageWidth = fm.stringWidth(message);

        // Center the message in the area
        float x = (float) (area.getX() + (area.getWidth() - messageWidth) / 2);
        float y = (float) (area.getY() + area.getHeight() / 2);

        g2d.drawString(message, x, y);

        // Add a smaller hint below
        g2d.setFont(new Font("Dialog", Font.PLAIN, 12));
        String hintMessage = "Switch tunnels or recompute to display data";
        int hintWidth = g2d.getFontMetrics().stringWidth(hintMessage);
        float hintX = (float) (area.getX() + (area.getWidth() - hintWidth) / 2);
        float hintY = y + 25;

        g2d.drawString(hintMessage, hintX, hintY);
    }

    /**
     * Overridden draw method with spatial index integration
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        if (nmaController.getSelectedStructure() == null) {
            return;
        }

        // === NOTIFY PARENT PANEL THAT RENDERING IS STARTING ===
        SingleNMAPanel parentPanel = getParentPanel();
        if (parentPanel != null) {
            parentPanel.notifyRenderingStarted();
        } else {
            LOG.debug("Parent panel is null at start of draw() - spatial indexing disabled");
        }

        NMADataset datasetNMA = nmaController.getDataset(NMADataType.NMA);
        if (datasetNMA == null || datasetNMA.getDataItems().isEmpty()) {
            drawEmptyDatasetMessage(g2d, area);
            return;
        }

        // ============ FIX: Also check the inherited dataset field used by super.draw() ============
        if (super.dataset == null) {
            LOG.warn("Inherited dataset is null while NMA dataset exists - syncing");
            // The plot's dataset reference is out of sync, draw empty for now
            drawEmptyDatasetMessage(g2d, area);
            if (parentPanel != null) {
                parentPanel.notifyRenderingComplete(new Rectangle2D.Double());
            }
            return;
        }

        // Mark that bounds need updating
        boundsUpdateNeeded = true;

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
        try {
            if (datasetNMA.isLookupTableRebuildNeeded()) {
                LOG.info("Lookup table needs rebuild in draw() - rebuilding now");
                try {
                    datasetNMA.rebuildLookupTables();
                } catch (RuntimeException ex) {
                    // Handle sphere matching failures gracefully during rendering
                    LOG.warn("Error rebuilding lookup table during rendering - sphere/tunnel mismatch likely: " + ex.getMessage());
                    // Don't propagate - allow rendering to continue
                    // The chart may show incomplete data but won't crash
                }
            }
        } catch (RuntimeException ex) {
            // Even isLookupTableRebuildNeeded() can fail if sphere matching throws
            LOG.warn("Error checking lookup table validity: " + ex.getMessage());
            // Continue with rendering - the chart will render with whatever state it has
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
                        // ============ FIX: Validate the range ============
                        double upperBound = range.getUpperBound();
                        if (upperBound >= 0 && !Double.isNaN(upperBound) && !Double.isInfinite(upperBound)) {
                            maxSpheres = upperBound + 1d;
                        } else {
                            LOG.warn("Invalid SPHERE_ID upper bound: " + upperBound + ", using fallback");
                            // Fallback: try to count unique sphere IDs
                            maxSpheres = countUniqueSphereIds(datasetNMA);
                        }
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

        // ============ FIX: Validate maxSpheres before proceeding ============
        if (maxSpheres <= 0 || Double.isNaN(maxSpheres) || Double.isInfinite(maxSpheres)) {
            LOG.warn("Invalid maxSpheres value: " + maxSpheres + " - drawing empty message");
            drawInvalidDataMessage(g2d, area, "Invalid sphere data - please recompute the chart");

            // Still notify parent panel
            if (parentPanel != null) {
                parentPanel.notifyRenderingComplete(new Rectangle2D.Double());
            }
            return;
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

            // Calculate range bounds with validation
            double domainLower = area.getX();
            double domainUpper = BLOCK_WIDTH * maxModes + area.getX() - 2;

            double rangeLower = TOP_AXIS_SIZE + 2 * 5 + area.getY();
            double rangeUpper = BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY() - 2;

            // Validate domain axis range
            if (domainUpper > domainLower) {
                domainAxis.setRange(domainLower, domainUpper);
            } else {
                LOG.warn("Invalid domain axis bounds: lower=" + domainLower + ", upper=" + domainUpper
                        + ". maxModes=" + maxModes + ", BLOCK_WIDTH=" + BLOCK_WIDTH);
                // Use safe default - at minimum show something
                domainAxis.setRange(domainLower, domainLower + 100);
            }

            // Validate range axis range
            if (rangeUpper > rangeLower) {
                rangeAxis.setRange(rangeLower, rangeUpper);
            } else {
                LOG.warn("Invalid range axis bounds: lower=" + rangeLower + ", upper=" + rangeUpper
                        + ". maxSpheres=" + maxSpheres + ", BLOCK_HEIGHT=" + BLOCK_HEIGHT);
                // Use safe default - at minimum show something
                rangeAxis.setRange(rangeLower, rangeLower + 100);
            }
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

        // === Save the current clip for cursor drawing ===
        Shape originalClip = g2d.getClip();

        // === Create intersection clip with the actual data area ===
        if (cursorsPlotArea != null && !cursorsPlotArea.isEmpty()) {
            Rectangle2D safeDrawingArea = new Rectangle2D.Double(
                    cursorsPlotArea.getX(),
                    cursorsPlotArea.getY(),
                    cursorsPlotArea.getWidth(),
                    cursorsPlotArea.getHeight()
            );

            // If there's an existing clip, intersect with it
            if (originalClip != null) {
                Area clipArea = new Area(originalClip);
                clipArea.intersect(new Area(safeDrawingArea));
                g2d.setClip(clipArea);
            } else {
                g2d.setClip(safeDrawingArea);
            }
        }

        // Draw cursors with the restricted clip
        drawCursors(g2d);

        // === Restore original clip ===
        g2d.setClip(originalClip);

        // === NOTIFY PARENT PANEL THAT RENDERING IS COMPLETE ===
        if (parentPanel != null) {
            parentPanel.notifyRenderingComplete(cursorsPlotArea);
            LOG.debug("Spatial index populated during rendering");
        } else {
            LOG.debug("Parent panel is null at end of draw() - spatial index not populated");
        }
    }

    /**
     * Optimized cursor drawing
     */
    private void drawCursors(Graphics2D g2d) {
        // Don't draw if we don't have valid plot area
        if (cursorsPlotArea == null || cursorsPlotArea.isEmpty()) {
            return;
        }

        // === Get the actual bounds we can draw in ===
        Rectangle2D drawingBounds = cursorsPlotArea;
        Shape currentClip = g2d.getClip();
        if (currentClip != null) {
            // Use intersection of current clip and cursors plot area
            Rectangle2D clipBounds = currentClip.getBounds2D();
            drawingBounds = cursorsPlotArea.createIntersection(clipBounds);
        }

        // Don't proceed if drawing bounds are invalid
        if (drawingBounds.isEmpty() || drawingBounds.getWidth() <= 0 || drawingBounds.getHeight() <= 0) {
            return;
        }

        // Set graphics state
        g2d.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.setColor(Color.black);

        // === Calculate exact boundaries ===
        double minX = drawingBounds.getX();
        double maxX = drawingBounds.getX() + drawingBounds.getWidth();
        double minY = drawingBounds.getY();
        double maxY = drawingBounds.getY() + drawingBounds.getHeight();

        // === CRITICAL: Only draw lines that are completely within bounds ===
        // Vertical cursors
        double leftCursorX = cursorVertLeft.getValue();
        double rightCursorX = cursorVertRight.getValue();

        // Only draw left cursor if it's within bounds
        if (leftCursorX >= minX && leftCursorX <= maxX && leftCursorX > 0) {
            // Ensure line doesn't extend beyond bounds
            double lineTop = Math.max(minY, cursorsPlotArea.getY());
            double lineBottom = Math.min(maxY, cursorsPlotArea.getY() + cursorsPlotArea.getHeight());

            if (lineTop < lineBottom) {
                g2d.draw(new Line2D.Double(leftCursorX, lineTop, leftCursorX, lineBottom));
            }
        }

        // Only draw right cursor if it's within bounds
        if (rightCursorX >= minX && rightCursorX <= maxX && rightCursorX > 0) {
            double lineTop = Math.max(minY, cursorsPlotArea.getY());
            double lineBottom = Math.min(maxY, cursorsPlotArea.getY() + cursorsPlotArea.getHeight());

            if (lineTop < lineBottom) {
                g2d.draw(new Line2D.Double(rightCursorX, lineTop, rightCursorX, lineBottom));
            }
        }

        // Horizontal cursors
        double topCursorY = cursorHorizontalDown.getValue();
        double bottomCursorY = cursorHorizontalUp.getValue();

        // Only draw top cursor if it's within bounds
        if (topCursorY >= minY && topCursorY <= maxY && topCursorY > 0) {
            double lineLeft = Math.max(minX, cursorsPlotArea.getX());
            double lineRight = Math.min(maxX, cursorsPlotArea.getX() + cursorsPlotArea.getWidth());

            if (lineLeft < lineRight) {
                g2d.draw(new Line2D.Double(lineLeft, topCursorY, lineRight, topCursorY));
            }
        }

        // Only draw bottom cursor if it's within bounds
        if (bottomCursorY >= minY && bottomCursorY <= maxY && bottomCursorY > 0) {
            double lineLeft = Math.max(minX, cursorsPlotArea.getX());
            double lineRight = Math.min(maxX, cursorsPlotArea.getX() + cursorsPlotArea.getWidth());

            if (lineLeft < lineRight) {
                g2d.draw(new Line2D.Double(lineLeft, bottomCursorY, lineRight, bottomCursorY));
            }
        }
    }

    // === Method to update rightLabelSphereArea with bounds awareness ===
    public void updateRightLabelSphereArea(Rectangle2D effectiveBounds) {
        if (effectiveBounds != null && !effectiveBounds.isEmpty()) {
            rightLabelSphereArea.setRect(effectiveBounds);

            LOG.info("Updated rightLabelSphereArea to: " + rightLabelSphereArea);
        }
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getColumnLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        SimpleDataItemShape<? extends Shape> shape
                = new SimpleDataItemNMALabelShape(item, area, new Color(224, 236, 244), true);

        // === SPATIAL INDEX INTEGRATION ===
        // Notify the parent panel about this mode header's location
        if (item != null && area != null) {
            SingleNMAPanel parentPanel = getParentPanel();
            if (parentPanel != null) {
                parentPanel.notifyModeHeaderRendered(area, item);
            } else {
                LOG.debug("Parent panel is null in getColumnLabelItemShape - spatial indexing disabled for modes");
            }
        }

        return shape;
    }

    /**
     * Enhanced getRowLabelItemShape that notifies parent panel for spatial
     * indexing
     */
    @Override
    protected SimpleDataItemShape<? extends Shape> getRowLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        SimpleDataItemShape<? extends Shape> shape
                = new SimpleDataItemSphereLabelShape(item, area, new Color(224, 236, 244), true);

        // === SPATIAL INDEX INTEGRATION ===
        // If this is a sphere label (DefaultStringDataItem), notify the parent panel
        if (item instanceof DefaultStringDataItem && area != null) {
            SingleNMAPanel parentPanel = getParentPanel();
            if (parentPanel != null) {
                try {
                    // Extract sphere index from the item
                    String sphereIdStr = ((DefaultStringDataItem) item).getName();
                    int sphereIndex = (int) Double.parseDouble(sphereIdStr);

                    // Notify parent panel about this sphere header's location
                    parentPanel.notifySphereHeaderRendered(area, (DefaultStringDataItem) item, sphereIndex);
                } catch (NumberFormatException ex) {
                    // If not a numeric sphere ID, skip spatial indexing
                    LOG.debug("Non-numeric sphere ID, skipping spatial index: "
                            + ((DefaultStringDataItem) item).getName());
                }
            }
        }

        return shape;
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

        if (cachedPropertyID == NMAPropertyID.SPHERE_RADIUS_CHANGE) {
            double value = 0;
            try {
                value = item.getPropertyValue(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE)).doubleValue();
            } catch (Exception e) {/*ignore*/
            }
        }

        // Create shape only with essential settings
        return new SimpleDataItemNMAShape(item, area, cellColor, true);
    }

    /**
     * Gets cell color using cached property information for performance
     */
    private Color getCachedItemColor(IDataItem_OLD item) {
        if (item == null) {
            return Color.GRAY;
        }
        try {
            // This is the critical point: ensure updatePropertyCache() has been called
            // for the *current* Z property for *this draw cycle*.
            // The call at the start of SingleNMAPlot.draw() should handle this.

            // If, for any reason, cachedPropertyID does not match the current dataset.getZProperty()'s ID,
            // then the cache is stale. This check is more robust.
            GenericProperty currentZProp = dataset.getZProperty();
            IPropertyID currentZPropID = null;
            if (currentZProp != null) {
                currentZPropID = PropertyController_OLD.getDefault().getIdentifier(currentZProp);
            }

            if (cachedPropertyID == null || cachedRange == null || cachedPropertyID != currentZPropID) {
                // Cache is definitively stale or uninitialized for the current Z property.
                // This might happen if draw() was called without updatePropertyCache() running first,
                // or if Z property changed without updatePropertyCache fully refreshing.
                LOG.warn("getCachedItemColor: Cache is stale or uninitialized for ZProperty "
                        + (currentZProp != null ? currentZProp.getName() : "null")
                        + ". Forcing cache update. CachedID: " + cachedPropertyID + ", CurrentID: " + currentZPropID);
                updatePropertyCache(); // Force update based on currentZProp
                lastPropertyUpdateTime = System.currentTimeMillis(); // Mark it as just updated
            }
            // Now, cachedPropertyID and cachedRange *must* be for the currentZProp.
            return item.getColor(cachedPropertyID, cachedRange).toColor();
        } catch (Exception ex) {
            LOG.error("Error in getCachedItemColor for item " + item.getDataItemID() + ": " + ex.getMessage(), ex);
            return Color.MAGENTA; // Make errors visible
        }
    }

    /**
     * Updates the property cache - called only when needed
     */
    public void updatePropertyCache() {
        GenericProperty currentZPropertyFromDataset = (dataset != null) ? dataset.getZProperty() : null;

        if (dataset == null) {
            LOG.debug("updatePropertyCache: Dataset is null.");
            // Optionally reset cache to a default state or do nothing
            if (cachedPropertyID != null || cachedRange != null) { // If cache was previously set
                cachedZProperty = null;
                cachedPropertyID = null;
                cachedRange = null;
                fireChangeEvent(); // Notify that effective Z prop changed to "none"
            }
            return;
        }

        if (currentZPropertyFromDataset == null) {
            LOG.debug("updatePropertyCache: Current Z property from dataset is null. Defaulting to SPHERE_OVERLAP.");
            // Default to SPHERE_OVERLAP if dataset has no Z property set (e.g. initial state)
            currentZPropertyFromDataset = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
            // No, don't set dataset's Z prop here. Just use this as the target for the cache.
        }

        boolean zPropertyChanged = (cachedZProperty != currentZPropertyFromDataset);
        // Also consider range stale if timer elapsed, even if Z prop is same
        boolean timerElapsed = (System.currentTimeMillis() - lastPropertyUpdateTime > 500);

        if (zPropertyChanged || (timerElapsed && cachedZProperty == currentZPropertyFromDataset)) {
            if (zPropertyChanged) {
                LOG.info("updatePropertyCache: ZProperty changed. Old: " + (cachedZProperty != null ? cachedZProperty.getName() : "null")
                        + ", New: " + currentZPropertyFromDataset.getName() + ". Updating property cache.");
            } else {
                LOG.info("updatePropertyCache: Timer refresh for ZProperty: " + currentZPropertyFromDataset.getName());
            }

            cachedZProperty = currentZPropertyFromDataset; // Update the reference to the current Z property
            cachedPropertyID = getPropIDFromProperty(cachedZProperty); // Your helper method

            if (cachedZProperty instanceof QuantitativeProperty_OLD) {
                try {
                    LOG.info("updatePropertyCache: Attempting to get property range for " + cachedZProperty.getName() + " (visibleOnly=true)");
                    Range newRange = dataset.getPropertyValuesRange((QuantitativeProperty_OLD<?>) cachedZProperty, true);

                    if (newRange == null) {
                        LOG.warn("updatePropertyCache: Dataset returned NULL range for " + cachedZProperty.getName() + ". Defaulting to (0,1).");
                        newRange = new Range(0, 1);
                    } else if (newRange.getLength() == 0 || Double.isNaN(newRange.getLength())) {
                        LOG.warn("updatePropertyCache: Property " + cachedZProperty.getName() + " yielded zero/NaN-length range: " + newRange + ". Using (0,1) for color scale.");
                        newRange = new Range(0, 1);
                    } else {
                        LOG.info("updatePropertyCache: Successfully got range for " + cachedZProperty.getName() + ": " + newRange);
                    }

                    // Only fire change event if range actually changed, or if Z property changed
                    if (zPropertyChanged || !newRange.equals(cachedRange)) {
                        cachedRange = newRange;
                        LOG.info("updatePropertyCache: cachedRange updated to: " + cachedRange);
                        if (!zPropertyChanged) { // If only range changed, not the zProp itself
                            LOG.info("updatePropertyCache: Range changed for " + cachedZProperty.getName() + ". Firing change event.");
                        }
                        // This fireChangeEvent() is important if either the Z prop OR its range changes
                        fireChangeEvent();
                    } else {
                        LOG.debug("updatePropertyCache: Range for " + cachedZProperty.getName() + " is unchanged: " + cachedRange);
                    }

                } catch (Exception ex) {
                    LOG.error("updatePropertyCache: Exception getting property range for " + cachedZProperty.getName() + ". Defaulting. Error: " + ex.getMessage(), ex);
                    cachedRange = new Range(0, 1);
                    if (zPropertyChanged) {
                        fireChangeEvent(); // Z prop changed, but range fetch failed
                    }
                }
            } else { // Not a quantitative property
                LOG.info("updatePropertyCache: ZProperty " + cachedZProperty.getName() + " is not quantitative. Setting default range.");
                cachedRange = new Range(0, 1); // Default range for non-quantitative
                if (zPropertyChanged) {
                    fireChangeEvent(); // Z prop changed
                }
            }
            lastPropertyUpdateTime = System.currentTimeMillis();
        } else {
            // LOG.debug("updatePropertyCache: No change to ZProperty and timer not elapsed. Cache is current.");
        }
    }

    private NMAPropertyID getPropIDFromProperty(GenericProperty property) {
        if (property == null) {
            // Default to SPHERE_OVERLAP if property is null, or handle as an error
            LOG.warn("getPropIDFromProperty: Received null property, defaulting to SPHERE_OVERLAP.");
            return NMAPropertyID.SPHERE_OVERLAP;
        }

        try {
            // Attempt to get the IPropertyID using the PropertyController
            // This is the most reliable way if the property is registered.
            IPropertyID propID = PropertyController_OLD.getDefault().getIdentifier(property);

            // Check if the IPropertyID is an instance of your NMAPropertyID enum
            if (propID instanceof NMAPropertyID) {
                return (NMAPropertyID) propID;
            } else {
                // If it's not directly an NMAPropertyID (e.g., it's a more generic PropertyID),
                // fall back to name-based matching. This can happen if properties are
                // sometimes wrapped or if getIdentifier returns a different type.
                LOG.warn("getPropIDFromProperty: Property " + property.getName()
                        + " (ID: " + propID + ") is not a direct NMAPropertyID instance. Falling back to name matching.");
            }
        } catch (IllegalStateException e) {
            // This exception is thrown by PropertyController_OLD.getIdentifier if the property is not registered.
            LOG.warn("getPropIDFromProperty: Property " + property.getName()
                    + " is not registered in PropertyController. Falling back to name matching. Exception: " + e.getMessage());
        } catch (Exception e) {
            // Catch any other unexpected errors during identifier lookup
            LOG.error("getPropIDFromProperty: Unexpected error getting identifier for " + property.getName()
                    + ". Falling back to name matching. Error: " + e.getMessage(), e);
        }

        // Fallback to string matching if the direct IPropertyID lookup fails or isn't an NMAPropertyID
        // This is similar to what was in your original updatePropertyCache
        String propertyName = property.getName();
        if (propertyName == null) {
            LOG.warn("getPropIDFromProperty: Property name is null after failed ID lookup, defaulting to SPHERE_OVERLAP.");
            return NMAPropertyID.SPHERE_OVERLAP; // Should not happen if property itself is not null
        }

        // Direct comparison based on your NMAPropertyID enum values
        if (propertyName.equals(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP).getName())) {
            return NMAPropertyID.SPHERE_OVERLAP;
        }
        if (propertyName.equals(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS).getName())) {
            return NMAPropertyID.SPHERE_RADIUS;
        }
        if (propertyName.equals(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE).getName())) {
            return NMAPropertyID.SPHERE_RADIUS_CHANGE;
        }
        if (propertyName.equals(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION).getName())) {
            return NMAPropertyID.SPHERE_FLUCTUATION;
        }
        if (propertyName.equals(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID).getName())) {
            return NMAPropertyID.SPHERE_ID;
        }

        LOG.warn("getPropIDFromProperty: Could not match property name '" + propertyName + "' to a known NMAPropertyID. Defaulting to SPHERE_OVERLAP.");
        return NMAPropertyID.SPHERE_OVERLAP; // Default if no match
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
     * Gets the cached Z property for external checks
     *
     * @return The currently cached Z property
     */
    public GenericProperty getCachedZProperty() {
        return cachedZProperty;
    }

    /**
     * Override onDatasetModified to ensure chart responds to dataset changes
     */
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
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
        // Implementation if needed
    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        // Implementation if needed
    }
}
