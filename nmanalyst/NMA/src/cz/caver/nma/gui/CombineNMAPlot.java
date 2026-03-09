package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import cz.caver.visualization.tunnel.aam.gui.GraphCursor;
import cz.visitlab.visualization.properties.IPropertyID;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.Collection;
import javax.swing.SwingUtilities;
import org.jfree.data.Range;
import org.openide.util.Lookup;

/**
 * Enhanced plot for combined normal mode visualization with robust property
 * handling and performance optimization
 *
 * @author Jan Byska
 */
public class CombineNMAPlot extends MatrixPlot implements DatasetEventListener {

    private static final Log LOG = new Log(Functions.class);
    private final NMAController nmaController;

    private Rectangle2D cursorsPlotArea = new Rectangle2D.Double();
    private GraphCursor cursorVertLeft = new GraphCursor();
    protected GraphCursor cursorVertRight = new GraphCursor();
    private GraphCursor cursorHorizontalDown = new GraphCursor();
    protected GraphCursor cursorHorizontalUp = new GraphCursor();
    protected Rectangle2D rightLabelSphereArea = new Rectangle2D.Double();
    private double areaOffsetX = 0d;
    private double areaOffsetY = 0d;
    private boolean firstRender = true;

    // Cache for property information to avoid recalculation
    private NMAPropertyID cachedPropertyID = null;
    private Range cachedRange = null;
    private GenericProperty cachedZProperty = null;
    private long lastPropertyUpdateTime = 0;

    private double maxModes = 0;

    /**
     * Constructs a new combine mode plot
     *
     * @param dataset the dataset to be visualized
     */
    public CombineNMAPlot(IMatrixDataset dataset) {
        super(dataset);
        nmaController = Lookup.getDefault().lookup(NMAController.class);

        // Register as listener to dataset changes
        if (dataset instanceof NMACombinationDataset) {
            dataset.addChangeListener(this);
        }

        maxModes = nmaController.getCombineNMAPlotMaxModes();
    }

    /**
     * Gets a range by sampling items directly (bypassing dataset property map)
     */
    private Range getItemSampledRange(NMADataset datasetNMA, GenericProperty property) {
        if (datasetNMA == null || datasetNMA.getDataItems().isEmpty()) {
            return new Range(0, 1);
        }

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        int validValues = 0;

        // Sample up to 20 items
        int samplesToCheck = Math.min(20, datasetNMA.getDataItems().size());

        for (int i = 0; i < samplesToCheck; i++) {
            try {
                IDataItem_OLD item = datasetNMA.getDataItems().get(i);
                if (item.getProperties().contains(property)) {
                    double value = item.getPropertyValue(property).doubleValue();
                    if (!Double.isNaN(value) && !Double.isInfinite(value)) {
                        min = Math.min(min, value);
                        max = Math.max(max, value);
                        validValues++;
                    }
                }
            } catch (Exception ex) {
                // Skip problematic items
            }
        }

        if (validValues > 0) {
            LOG.info("Created range from " + validValues + " sampled items: " + min + " to " + max);
            return new Range(min, max);
        }

        return new Range(0, 1);
    }

    /**
     * Updates the property cache with enhanced error handling and color mapping
     */
    private void updatePropertyCache() {
        NMADataset datasetNMA = null;
        try {
            if (dataset instanceof NMADataset) {
                datasetNMA = (NMADataset) dataset;
            } else {
                cachedPropertyID = NMAPropertyID.SPHERE_OVERLAP;
                cachedRange = new Range(0, 1);
                return;
            }
        } catch (Exception ex) {
            LOG.warn("Error casting dataset: " + ex.getMessage());
            cachedPropertyID = NMAPropertyID.SPHERE_OVERLAP;
            cachedRange = new Range(0, 1);
            return;
        }

        try {
            GenericProperty zProperty = datasetNMA.getZProperty();
            if (zProperty == null) {
                cachedPropertyID = NMAPropertyID.SPHERE_OVERLAP;
                cachedRange = new Range(0, 1);
                return;
            }

            // ============ FIX: Always recompute — removed "zProperty != cachedZProperty" guard ============
            // The old guard used reference equality: since getZProperty() returns a singleton
            // GenericProperty from PropertyController, the reference never changes even when
            // the underlying dataset (and its data range) is completely different.
            // This caused the range from the FIRST dataset to persist forever, making
            // getCachedItemColor() produce Color.GRAY for values outside the stale range.
            // The method is already throttled to 500ms by the caller, so always recomputing is safe.
            cachedZProperty = zProperty;
            cachedPropertyID = getPropIDFromProperty(zProperty);

            try {
                if (zProperty instanceof QuantitativeProperty_OLD) {
                    Range range = datasetNMA.getPropertyValuesRange((QuantitativeProperty_OLD<?>) zProperty, true);
                    if (range != null && range.getLength() > 0) {
                        cachedRange = range;
                    } else {
                        cachedRange = getItemSampledRange(datasetNMA, zProperty);
                    }
                } else {
                    cachedRange = new Range(0, 1);
                }
            } catch (Exception ex) {
                LOG.debug("Error getting range: " + ex.getMessage());
                cachedRange = getItemSampledRange(datasetNMA, zProperty);
            }

            LOG.info("Updated property cache: " + zProperty.getName()
                    + " -> ID: " + cachedPropertyID
                    + ", Range: " + cachedRange.getLowerBound() + " to " + cachedRange.getUpperBound());

        } catch (Exception ex) {
            LOG.warn("Error updating property cache: " + ex.getMessage());
            cachedPropertyID = NMAPropertyID.SPHERE_OVERLAP;
            cachedRange = new Range(0, 1);
        }
    }

    /**
     * Resets all rendering caches. Call before forceChartRedraw when the
     * underlying dataset has been replaced (not just modified).
     */
    public void resetRenderingState() {
        cachedPropertyID = null;
        cachedRange = null;
        cachedZProperty = null;
        firstRender = true;
        lastPropertyUpdateTime = 0;
        colorErrorCount = 0;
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

    /**
     * Gets cell color with additional fallback mechanisms
     */
    private Color getCachedItemColor(IDataItem_OLD item) {
        if (item == null) {
            return Color.GRAY;
        }

        try {
            // Only update property info occasionally
            long currentTime = System.currentTimeMillis();
            if (cachedPropertyID == null || cachedRange == null
                    || currentTime - lastPropertyUpdateTime > 500) {
                updatePropertyCache();
                lastPropertyUpdateTime = currentTime;
            }

            // Try using cached property
            try {
                return item.getColor(cachedPropertyID, cachedRange).toColor();
            } catch (Exception ex) {
                // If that fails, try direct property access
                if (dataset instanceof NMADataset) {
                    NMADataset datasetNMA = (NMADataset) dataset;
                    GenericProperty zProperty = datasetNMA.getZProperty();
                    if (zProperty != null) {
                        return item.getColor(zProperty, datasetNMA).toColor();
                    }
                }
            }
        } catch (Exception ex) {
            // Log only first few errors to avoid flooding
            if (colorErrorCount++ < 5) {
                LOG.warn("Error getting item color: " + ex.getMessage());
            }
        }

        // Last resort fallback
        return Color.GRAY;
    }

    /**
     * Maps GenericProperty to NMAPropertyID more reliably
     */
    private NMAPropertyID getPropIDFromProperty(GenericProperty property) {
        if (property == null) {
            return NMAPropertyID.SPHERE_OVERLAP;
        }

        try {
            // Try to get ID directly from controller
            IPropertyID propID = PropertyController_OLD.getDefault().getIdentifier(property);

            // Check if it's one of our NMAPropertyIDs
            if (propID == NMAPropertyID.SPHERE_OVERLAP) {
                return NMAPropertyID.SPHERE_OVERLAP;
            }
            if (propID == NMAPropertyID.SPHERE_RADIUS) {
                return NMAPropertyID.SPHERE_RADIUS;
            }
            if (propID == NMAPropertyID.SPHERE_RADIUS_CHANGE) {
                return NMAPropertyID.SPHERE_RADIUS_CHANGE;
            }
            if (propID == NMAPropertyID.SPHERE_FLUCTUATION) {
                return NMAPropertyID.SPHERE_FLUCTUATION;
            }

            // Fallback to string matching as last resort
            String propertyName = property.getName();
            if (propertyName.contains("OVERLAP")) {
                return NMAPropertyID.SPHERE_OVERLAP;
            }
            if (propertyName.contains("RADIUS_CHANGE")) {
                return NMAPropertyID.SPHERE_RADIUS_CHANGE;
            }
            if (propertyName.contains("RADIUS")) {
                return NMAPropertyID.SPHERE_RADIUS;
            }
            if (propertyName.contains("FLUCTUATION")) {
                return NMAPropertyID.SPHERE_FLUCTUATION;
            }
        } catch (Exception ex) {
            LOG.warn("Error mapping property to ID: " + ex.getMessage());
        }

        // Default
        return NMAPropertyID.SPHERE_OVERLAP;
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
        String hintMessage = "Compute combination chart to visualize data";
        int hintWidth = g2d.getFontMetrics().stringWidth(hintMessage);
        float hintX = (float) (area.getX() + (area.getWidth() - hintWidth) / 2);
        float hintY = y + 25;

        g2d.drawString(hintMessage, hintX, hintY);
    }

    /**
     * Enhanced draw method with property validation and caching
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        if (nmaController.getSelectedStructure() == null) {
            drawEmptyDatasetMessage(g2d, area);
            return;
        }

        NMADataset datasetNMA = nmaController.getDataset(NMADataType.COMBINE);
        if (datasetNMA == null || datasetNMA.getDataItems().isEmpty()) {
            drawEmptyDatasetMessage(g2d, area);
            return;
        }

        // ============ FIX: Sync plot's dataset reference with controller's current dataset ============
        // The plot's 'dataset' field (inherited from AbstractVisPlot) is set at construction time.
        // When the controller replaces the dataset (e.g., mode selection change), the plot's field
        // becomes stale. This causes updatePropertyCache() to read ranges from the old (cleared)
        // dataset, and getCachedItemColor() to use wrong ranges → grey cells.
        if (datasetNMA instanceof IMatrixDataset && datasetNMA != this.dataset) {
            LOG.info("CNMV draw: Syncing plot dataset reference (old items="
                    + (this.dataset != null ? this.dataset.getDataItems().size() : "null")
                    + ", new items=" + datasetNMA.getDataItems().size() + ")");

            // Unregister from old dataset
            if (this.dataset instanceof NMACombinationDataset) {
                ((NMACombinationDataset) this.dataset).removeChangeListener(this);
            }

            // Update reference
            this.dataset = (IMatrixDataset) datasetNMA;

            // Register as listener on new dataset
            if (datasetNMA instanceof NMACombinationDataset) {
                ((NMACombinationDataset) datasetNMA).addChangeListener(this);
            }

            // Invalidate all caches — range, property, and firstRender flag
            cachedPropertyID = null;
            cachedRange = null;
            cachedZProperty = null;
            firstRender = true;
            lastPropertyUpdateTime = 0;
            colorErrorCount = 0;
        }

        // Ensure dataset has required properties
        if (datasetNMA instanceof NMACombinationDataset) {

            // Update property cache at beginning of draw
            updatePropertyCache();

            double maxSpheres = 1d;

            // ============ FIX: Update maxModes when dataset changes ============
            // Can't cache at construction time because CNMV may not exist yet,
            // and the column count changes with different mode selections.
            double currentMaxModes = nmaController.getCombineNMAPlotMaxModes();
            if (currentMaxModes != maxModes) {
                maxModes = currentMaxModes;
            }

            try {
                QuantitativeProperty_OLD<IDataItem_OLD> propertySpheres = (QuantitativeProperty_OLD<IDataItem_OLD>) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);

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

            double x = area.getX() + currentMaxModes * BLOCK_WIDTH + 40;
            double LEGEND_WIDTH = area.getWidth() - x;
            Rectangle2D legend = new Rectangle2D.Double(x, 10, LEGEND_WIDTH, 100);

            // Recompute area for cursor drawing
            Rectangle2D cursorArea = new Rectangle2D.Double(area.getX(),
                    TOP_AXIS_SIZE + 2 * 5 + area.getY(),
                    BLOCK_WIDTH * currentMaxModes + area.getX() - 2,
                    BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * 5 + area.getY() - 2);

            rightLabelSphereArea.setRect(cursorArea);

            Rectangle2D dataArea = cursorArea;
            cursorsPlotArea.setRect(dataArea);

            // Try to use standard drawing mechanism
            try {
                super.draw(g2d, area);
            } catch (Exception ex) {
                LOG.warn("Error in super.draw: " + ex.getMessage());
            }

            areaOffsetX = area.getX();
            areaOffsetY = area.getY();

            cursorVertRight.setValue(cursorVertLeft.getValue() + BLOCK_WIDTH);
            cursorHorizontalUp.setValue(cursorHorizontalDown.getValue() + BLOCK_HEIGHT);

            // Draw cursors efficiently
            drawCursors(g2d);
        }
    }

    /**
     * Check if a property exists in the dataset and has valid values
     */
    private boolean isPropertyAvailableInDataset(NMADataset dataset, GenericProperty property) {
        if (dataset == null || property == null || dataset.getDataItems().isEmpty()) {
            return false;
        }

        try {
            // Try to get property values range - this will throw if property isn't in dataset
            dataset.getPropertyValuesRange((QuantitativeProperty_OLD<?>) property, false);
            return true;
        } catch (Exception ex) {
            // Property not available in dataset property map

            // Check if property is registered on individual items
            for (int i = 0; i < Math.min(10, dataset.getDataItems().size()); i++) {
                IDataItem_OLD item = dataset.getDataItems().get(i);
                if (item != null && item.getProperties().contains(property)) {
                    // Property exists on items but not in dataset properties map
                    LOG.info("Property " + property.getName() + " found on items but not in dataset properties map");

                    // Try to rebuild dataset properties
                    if (dataset instanceof NMACombinationDataset) {
                        ((NMACombinationDataset) dataset).updateDatasetProperties();
                        return true;
                    }
                }
            }

            return false;
        }
    }

    /**
     * Optimized cursor drawing
     */
    private void drawCursors(Graphics2D g2d) {
        g2d.setColor(Color.black);

        // Draw vertical cursors if in range
        if (cursorVertLeft.getValue() < cursorsPlotArea.getWidth() && cursorVertRight.getValue() > BLOCK_WIDTH) {
            g2d.draw(new Line2D.Double(
                    cursorVertLeft.getValue(), cursorsPlotArea.getY(),
                    cursorVertLeft.getValue(), cursorsPlotArea.getHeight()));

            g2d.draw(new Line2D.Double(
                    cursorVertRight.getValue(), cursorsPlotArea.getY(),
                    cursorVertRight.getValue(), cursorsPlotArea.getHeight()));
        }

        // Draw horizontal cursors if in range
        if (cursorHorizontalUp.getValue() >= TOP_AXIS_SIZE + 2 * 5 + areaOffsetY) {
            g2d.draw(new Line2D.Double(
                    cursorsPlotArea.getX(), cursorHorizontalDown.getValue(),
                    cursorsPlotArea.getWidth(), cursorHorizontalDown.getValue()));

            g2d.draw(new Line2D.Double(
                    cursorsPlotArea.getX(), cursorHorizontalUp.getValue(),
                    cursorsPlotArea.getWidth(), cursorHorizontalUp.getValue()));
        }
    }

    // Add as a class field
    private static int colorErrorCount = 0;

    @Override
    public void registerDataItemShape(AbstractDataItemShape shape) {
        super.registerDataItemShape(shape);

        if ((nmaController.getCombineStroredBlockHeight() == this.BLOCK_HEIGHT
                || nmaController.getCombineStroredBlockWidth() == this.BLOCK_WIDTH)) {
            if (shape instanceof SimpleDataItemNMAShape || shape instanceof SimpleDataItemSphereLabelShape
                    || shape instanceof SimpleDataItemCombineNMALabelShape) {
                // Store shape in quad tree if needed
            }
        }
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getColumnLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemCombineNMALabelShape(item, area, new Color(224, 236, 244), true);
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getRowLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new SimpleDataItemSphereLabelShape(item, area, new Color(224, 236, 244), true);
    }

    // Getters for UI component access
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

    public GraphCursor getCursorVertRight() {
        return cursorVertRight;
    }

    public GraphCursor getCursorHorizontalUp() {
        return cursorHorizontalUp;
    }

    /**
     * Implement DatasetEventListener interface to respond to dataset changes
     */
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
        // Clear any cached data
        cachedPropertyID = null;
        cachedRange = null;
        cachedZProperty = null;

        // Force redraw
        SwingUtilities.invokeLater(this::fireChangeEvent);
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        // Not needed for this implementation
    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        // Not needed for this implementation
    }
}
