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
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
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

    /**
     * Tracks whether the most recent draw() actually rendered chart content.
     * See {@link #hasValidPlotData()} for the full contract.
     */
    private volatile boolean plotHasValidData = false;

    /**
     * True while {@link #draw(Graphics2D, Rectangle2D)} is executing. Used by
     * {@link #getDataItemShape(IDataItem_OLD, Rectangle2D)} to know when cell
     * renders should be counted against the current frame.
     */
    private volatile boolean drawInProgress = false;

    /**
     * Becomes {@code true} the first time {@link #getDataItemShape} is invoked
     * with a non-null item while {@link #drawInProgress} is {@code true}.
     */
    private volatile boolean cellsRenderedThisFrame = false;

    /**
     * [CURSOR-DEBUG] Running count of cells rendered in the current frame.
     * Distinct from {@link #cellsRenderedThisFrame} (boolean) so the
     * final-decision log can report the exact count. Reset alongside
     * {@code cellsRenderedThisFrame} at the start of every draw().
     */
    private volatile int cellsRenderedCount = 0;

    /**
     * [CURSOR-DEBUG] Last logged value of {@code plotHasValidData} at the end
     * of a draw cycle, used to suppress repeated identical "FINAL" logs.
     * {@code null} means nothing has been logged yet, so the first frame always
     * logs.
     */
    private Boolean lastDrawValidLogged = null;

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
            if (nmaController.getRankingForShownSnmvChart(nmaController.getSelectedStructure()) != null) {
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
        // Wall-clock of the whole plot draw, including super.draw's cell loop.
        // Logged only when it is slow enough to matter, so ordinary hover repaints
        // do not flood the log. This is the measurement that settles whether the
        // draw dominates the post-computation wait, or whether the time is going
        // somewhere upstream.
        final long drawStartMillis = System.currentTimeMillis();

        // Declared out here so the finally can report WHICH dataset this draw
        // rendered. That reference is the display indicator's completion signal:
        // the controller ends the indicator only for a draw of the dataset it is
        // waiting for, and a repaint of the outgoing chart must not be mistaken
        // for it. Null until the read below, which is the correct report for an
        // exit that happened before the dataset was even looked up.
        NMADataset datasetNMA = null;

        // === Reset render-state contract for the cursor overlay ===
        plotHasValidData = false;
        cellsRenderedThisFrame = false;
        cellsRenderedCount = 0;
        cursorsPlotArea.setRect(0d, 0d, 0d, 0d);

        // Mark the draw cycle as active so getDataItemShape() knows that
        // cell renders should now count toward cellsRenderedThisFrame.
        drawInProgress = true;
        try {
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

            datasetNMA = nmaController.getDataset(NMADataType.NMA);

            // Tell the controller WHICH dataset this draw will render, so the
            // display indicator's watchdog stands down only for the draw it is
            // waiting for. Reported from here rather than from the panel so it
            // still happens when the parent-panel link is missing.
            nmaController.notifyChartDrawStarted(datasetNMA);

            if (datasetNMA == null || datasetNMA.getDataItems().isEmpty()) {
                drawEmptyDatasetMessage(g2d, area);
                if (parentPanel != null) {
                    parentPanel.notifyRenderingComplete(new Rectangle2D.Double());
                }
                return;
            }

            // ============ FIX: Also check the inherited dataset field used by super.draw() ============
            if (super.dataset == null) {
                LOG.warn("Inherited dataset is null while NMA dataset exists - syncing");
                drawEmptyDatasetMessage(g2d, area);
                if (parentPanel != null) {
                    parentPanel.notifyRenderingComplete(new Rectangle2D.Double());
                }
                return;
            }

            // [CURSOR-DEBUG] Dataset state at entry to the main render path.
            // This is the critical visibility point: if you see this log when
            // the chart is showing "no data" but no cells render, that proves
            // the dataset claims to have items while no actual matrix cells
            // exist -- exactly the case the cell counter is designed to catch.
            LOG.info("[CURSOR-DEBUG] draw() entering main render path: "
                    + "datasetNMA.getDataItems().size()=" + datasetNMA.getDataItems().size()
                    + ", super.dataset!=null=" + (super.dataset != null));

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
                        LOG.warn("Error rebuilding lookup table during rendering - sphere/tunnel mismatch likely: " + ex.getMessage());
                    }
                }
            } catch (RuntimeException ex) {
                LOG.warn("Error checking lookup table validity: " + ex.getMessage());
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
                            double upperBound = range.getUpperBound();
                            if (upperBound >= 0 && !Double.isNaN(upperBound) && !Double.isInfinite(upperBound)) {
                                maxSpheres = upperBound + 1d;
                            } else {
                                LOG.warn("Invalid SPHERE_ID upper bound: " + upperBound + ", using fallback");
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
                LOG.info("[CURSOR-DEBUG] draw() EARLY-RETURN: invalid maxSpheres value: " + maxSpheres);
                drawInvalidDataMessage(g2d, area, "Invalid sphere data - please recompute the chart");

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
                drawPropertyLegendSafely(g2d, legend, datasetNMA);

                double domainLower = area.getX();
                double domainUpper = BLOCK_WIDTH * maxModes + area.getX() - 2;

                double rangeLower = TOP_AXIS_SIZE + 2 * 5 + area.getY();
                double rangeUpper = BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY() - 2;

                if (domainUpper > domainLower) {
                    domainAxis.setRange(domainLower, domainUpper);
                } else {
                    LOG.warn("Invalid domain axis bounds: lower=" + domainLower + ", upper=" + domainUpper);
                    domainAxis.setRange(domainLower, domainLower + 100);
                }

                if (rangeUpper > rangeLower) {
                    rangeAxis.setRange(rangeLower, rangeUpper);
                } else {
                    LOG.warn("Invalid range axis bounds: lower=" + rangeLower + ", upper=" + rangeUpper);
                    rangeAxis.setRange(rangeLower, rangeLower + 100);
                }
            }

            Rectangle2D dataArea = cursorArea;
            cursorsPlotArea.setRect(dataArea);

            super.setIsNormalModeView(true);

            boolean superDrawSucceeded = false;
            try {
                super.draw(g2d, area);
                superDrawSucceeded = true;
            } catch (Exception ex) {
                LOG.warn("[CURSOR-DEBUG] super.draw threw: " + ex.getMessage());
            }

            areaOffsetX = area.getX();
            areaOffsetY = area.getY();

            cursorVertRight.setValue(cursorVertLeft.getValue() + BLOCK_WIDTH);
            cursorHorizontalUp.setValue(cursorHorizontalDown.getValue() + BLOCK_HEIGHT);

            // === Final validity decision ===
            // Valid only when super.draw() did not throw AND at least one
            // matrix cell was actually rendered via getDataItemShape.
            plotHasValidData = superDrawSucceeded && cellsRenderedThisFrame;

            // [CURSOR-DEBUG] Final-decision log. Repeats are suppressed by
            // comparing against lastDrawValidLogged so the log only fires on
            // state transitions plus the first frame.
            if (lastDrawValidLogged == null || lastDrawValidLogged != plotHasValidData) {
                LOG.info("[CURSOR-DEBUG] draw() FINAL: superDrawSucceeded=" + superDrawSucceeded
                        + ", cellsRenderedCount=" + cellsRenderedCount
                        + " -> plotHasValidData=" + plotHasValidData
                        + " (cursorsPlotArea=" + cursorsPlotArea + ")");
                lastDrawValidLogged = plotHasValidData;
            } else {
                LOG.debug("[CURSOR-DEBUG] draw() FINAL (unchanged): plotHasValidData=" + plotHasValidData
                        + ", cellsRenderedCount=" + cellsRenderedCount);
            }

            // === NOTIFY PARENT PANEL THAT RENDERING IS COMPLETE ===
            if (parentPanel != null) {
                parentPanel.notifyRenderingComplete(cursorsPlotArea);
                LOG.debug("Spatial index populated during rendering");
            } else {
                LOG.debug("Parent panel is null at end of draw() - spatial index not populated");
            }
        } finally {
            drawInProgress = false;

            // THE COMPLETION SIGNAL for the display indicator. Here rather than in
            // notifyRenderingComplete because a finally fires however this method
            // exits: normal return, any of the four early returns above, or an
            // exception escaping the body. The last of those is the case that would
            // otherwise strand the indicator, since the draw-started signal has
            // already stood the watchdog down by then. The controller ignores this
            // for any dataset other than the one it is waiting for, so ordinary
            // hover and resize repaints cost one reference comparison.
            nmaController.notifyChartDrawFinished(datasetNMA);

            long drawMillis = System.currentTimeMillis() - drawStartMillis;
            if (drawMillis >= DRAW_TIMING_LOG_THRESHOLD_MS) {
                // Report the item count from getDataItems().size(), a field read.
                // This USED to call getColumnKeys() and getRowKeys() to report the
                // matrix dimensions -- two FULL passes over every visible item, each
                // invoking getPropertyValue per item. Draw timings logged before this
                // change are inflated by two extra dataset traversals that existed
                // only to produce this log line.
                int items = (dataset != null && dataset.getDataItems() != null)
                        ? dataset.getDataItems().size() : -1;
                LOG.info("[DRAW_TIMING] SingleNMAPlot.draw took " + drawMillis + " ms for "
                        + items + " items, " + cellsRenderedCount + " cells rendered");
            }
        }
    }

    /**
     * Only log a draw that took at least this long. A full-chart draw for a large
     * mode range is the case of interest; hover and selection repaints are not.
     */
    private static final long DRAW_TIMING_LOG_THRESHOLD_MS = 150L;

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

        if (item instanceof DefaultStringDataItem && area != null) {
            SingleNMAPanel parentPanel = getParentPanel();
            if (parentPanel != null) {
                try {
                    String sphereIdStr = ((DefaultStringDataItem) item).getName();
                    int sphereIndex = (int) Double.parseDouble(sphereIdStr);

                    parentPanel.notifySphereHeaderRendered(area, (DefaultStringDataItem) item, sphereIndex);
                } catch (NumberFormatException ex) {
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
     */
    @Override
    public SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        if (item == null || area == null) {
            return new SimpleDataItemNMAShape(item, area, Color.GRAY, true);
        }

        // === Record that a real matrix cell is being rendered this frame ===
        if (drawInProgress) {
            cellsRenderedCount++;
            if (!cellsRenderedThisFrame) {
                cellsRenderedThisFrame = true;
                // [CURSOR-DEBUG] Log only the first cell per frame to avoid
                // flooding logs (a normal render may produce thousands of
                // calls here). Includes the item's class so we can tell
                // whether MatrixPlot is dispatching real NMA cell items or
                // some kind of placeholder.
                LOG.info("[CURSOR-DEBUG] getDataItemShape: FIRST cell rendered this frame"
                        + ", item.class=" + item.getClass().getSimpleName()
                        + ", area=" + area);
            }
        }

        Color cellColor = getCachedItemColor(item);

        if (cachedPropertyID == NMAPropertyID.SPHERE_RADIUS_CHANGE) {
            double value = 0;
            try {
                value = item.getPropertyValue(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE)).doubleValue();
            } catch (Exception e) {/*ignore*/
            }
        }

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
            GenericProperty currentZProp = dataset.getZProperty();
            IPropertyID currentZPropID = null;
            if (currentZProp != null) {
                currentZPropID = PropertyController_OLD.getDefault().getIdentifier(currentZProp);
            }

            if (cachedPropertyID == null || cachedRange == null || cachedPropertyID != currentZPropID) {
                LOG.warn("getCachedItemColor: Cache is stale or uninitialized for ZProperty "
                        + (currentZProp != null ? currentZProp.getName() : "null")
                        + ". Forcing cache update. CachedID: " + cachedPropertyID + ", CurrentID: " + currentZPropID);
                updatePropertyCache();
                lastPropertyUpdateTime = System.currentTimeMillis();
            }
            return item.getColor(cachedPropertyID, cachedRange).toColor();
        } catch (Exception ex) {
            LOG.error("Error in getCachedItemColor for item " + item.getDataItemID() + ": " + ex.getMessage(), ex);
            return Color.MAGENTA;
        }
    }

    /**
     * Clears the cached z-property, property id and colour range and zeroes the
     * last-update timestamp, so the next paint re-derives the colour scale
     * deterministically instead of waiting on the 500 ms timer. Mirrors
     * CombineNMAPlot.resetRenderingState. Used by the wall-sway toggle, whose
     * repaint must rescale the SNMV chart immediately even though the z-property
     * object is unchanged.
     */
    public void resetRenderingState() {
        cachedZProperty = null;
        cachedPropertyID = null;
        cachedRange = null;
        lastPropertyUpdateTime = 0;
    }

    /**
     * Updates the property cache - called only when needed
     */
    public void updatePropertyCache() {
        GenericProperty currentZPropertyFromDataset = (dataset != null) ? dataset.getZProperty() : null;

        if (dataset == null) {
            LOG.debug("updatePropertyCache: Dataset is null.");
            if (cachedPropertyID != null || cachedRange != null) {
                cachedZProperty = null;
                cachedPropertyID = null;
                cachedRange = null;
                fireChangeEvent();
            }
            return;
        }

        if (currentZPropertyFromDataset == null) {
            LOG.debug("updatePropertyCache: Current Z property from dataset is null. Defaulting to SPHERE_OVERLAP.");
            currentZPropertyFromDataset = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
        }

        boolean zPropertyChanged = (cachedZProperty != currentZPropertyFromDataset);
        boolean timerElapsed = (System.currentTimeMillis() - lastPropertyUpdateTime > 500);

        if (zPropertyChanged || (timerElapsed && cachedZProperty == currentZPropertyFromDataset)) {
            if (zPropertyChanged) {
                LOG.info("updatePropertyCache: ZProperty changed. Old: " + (cachedZProperty != null ? cachedZProperty.getName() : "null")
                        + ", New: " + currentZPropertyFromDataset.getName() + ". Updating property cache.");
            } else {
                LOG.info("updatePropertyCache: Timer refresh for ZProperty: " + currentZPropertyFromDataset.getName());
            }

            cachedZProperty = currentZPropertyFromDataset;
            cachedPropertyID = getPropIDFromProperty(cachedZProperty);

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

                    if (zPropertyChanged || !newRange.equals(cachedRange)) {
                        cachedRange = newRange;
                        LOG.info("updatePropertyCache: cachedRange updated to: " + cachedRange);
                        if (!zPropertyChanged) {
                            LOG.info("updatePropertyCache: Range changed for " + cachedZProperty.getName() + ". Firing change event.");
                        }
                        fireChangeEvent();
                    } else {
                        LOG.debug("updatePropertyCache: Range for " + cachedZProperty.getName() + " is unchanged: " + cachedRange);
                    }

                } catch (Exception ex) {
                    LOG.error("updatePropertyCache: Exception getting property range for " + cachedZProperty.getName() + ". Defaulting. Error: " + ex.getMessage(), ex);
                    cachedRange = new Range(0, 1);
                    if (zPropertyChanged) {
                        fireChangeEvent();
                    }
                }
            } else {
                LOG.info("updatePropertyCache: ZProperty " + cachedZProperty.getName() + " is not quantitative. Setting default range.");
                cachedRange = new Range(0, 1);
                if (zPropertyChanged) {
                    fireChangeEvent();
                }
            }
            lastPropertyUpdateTime = System.currentTimeMillis();
        }
    }

    private NMAPropertyID getPropIDFromProperty(GenericProperty property) {
        if (property == null) {
            LOG.warn("getPropIDFromProperty: Received null property, defaulting to SPHERE_OVERLAP.");
            return NMAPropertyID.SPHERE_OVERLAP;
        }

        try {
            IPropertyID propID = PropertyController_OLD.getDefault().getIdentifier(property);

            if (propID instanceof NMAPropertyID) {
                return (NMAPropertyID) propID;
            } else {
                LOG.warn("getPropIDFromProperty: Property " + property.getName()
                        + " (ID: " + propID + ") is not a direct NMAPropertyID instance. Falling back to name matching.");
            }
        } catch (IllegalStateException e) {
            LOG.warn("getPropIDFromProperty: Property " + property.getName()
                    + " is not registered in PropertyController. Falling back to name matching. Exception: " + e.getMessage());
        } catch (Exception e) {
            LOG.error("getPropIDFromProperty: Unexpected error getting identifier for " + property.getName()
                    + ". Falling back to name matching. Error: " + e.getMessage(), e);
        }

        String propertyName = property.getName();
        if (propertyName == null) {
            LOG.warn("getPropIDFromProperty: Property name is null after failed ID lookup, defaulting to SPHERE_OVERLAP.");
            return NMAPropertyID.SPHERE_OVERLAP;
        }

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
        return NMAPropertyID.SPHERE_OVERLAP;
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
     * Indicates whether the plot currently holds valid, renderable chart
     * content. Single source of truth for the cursor overlay.
     */
    public boolean hasValidPlotData() {
        return plotHasValidData;
    }

    /**
     * Trims a rectangle to integer coordinates.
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

        if (items != null && !items.isEmpty()) {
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
    }
}
