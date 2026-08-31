package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import cz.caver.visualization.tunnel.aam.gui.GraphCursor;
import cz.visitlab.visualization.properties.IPropertyID;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.SwingUtilities;
import org.jfree.chart.entity.EntityCollection;
import org.jfree.data.Range;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;

/**
 * Enhanced plot for combined normal mode visualization with robust property
 * handling and performance optimization
 *
 * @author Jan Byska
 */
public class CombineNMAPlot extends MatrixPlot implements DatasetEventListener {

    private static final Log LOG = new Log(CombineNMAPlot.class);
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

    private final Map<NMACombination, Rectangle2D> columnHeaderBounds
            = Collections.synchronizedMap(new LinkedHashMap<>());

    private final Map<DefaultStringDataItem, Rectangle2D> rowHeaderBounds
            = Collections.synchronizedMap(new LinkedHashMap<>());

    private NMACombination hoveredCombination = null;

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

    // ========================================================================
    // Compact-headers toggle
    // ========================================================================
    private boolean detailedHeaders = false;

    public boolean isDetailedHeaders() {
        return detailedHeaders;
    }

    public void setDetailedHeaders(boolean detailedHeaders) {
        if (this.detailedHeaders != detailedHeaders) {
            this.detailedHeaders = detailedHeaders;
            fireChangeEvent();
        }
    }

    // ========================================================================
    // Gate-annotation toggle
    // ========================================================================
    /** Preference key backing {@link #isGateAnnotationsVisible()}. */
    private static final String PREF_GATE_ANNOTATIONS = "cnmvGateAnnotations";

    /**
     * Whether the gate layer draws its three annotations — the window-edge cap,
     * the out-of-lining dot and the no-clean-peak hatch. The rank spectrum, the
     * gate-row box and the rank legend ignore this flag: they say what the
     * ranking IS, while the annotations say how far to trust it, and hiding the
     * caveats must never hide the measurement.
     *
     * <p><b>WHY STATIC.</b> {@code CombineNMAPanel.generatePlot} builds a new
     * plot every time the dataset is rebuilt, so an instance field would revert
     * to its default on the next chart compute while the menu item still showed
     * the user's choice. The toggle lives on the menu, so its state has to
     * outlive any one plot.</p>
     */
    private static volatile boolean gateAnnotationsVisible
            = NbPreferences.forModule(CombineNMAPlot.class)
                    .getBoolean(PREF_GATE_ANNOTATIONS, true);

    public static boolean isGateAnnotationsVisible() {
        return gateAnnotationsVisible;
    }

    /**
     * Sets the annotation flag, remembers it, and redraws the open chart.
     *
     * <p>Repaints through the COMBINE dataset rather than the plot: the caller
     * is a menu action with no plot in hand, and the dataset's change event
     * re-runs {@code draw()}, which is what a draw-only flag needs. Does
     * nothing beyond storing the flag when no chart is open.</p>
     *
     * @param visible {@code true} to draw the annotations
     */
    public static void setGateAnnotationsVisible(boolean visible) {
        gateAnnotationsVisible = visible;
        NbPreferences.forModule(CombineNMAPlot.class)
                .putBoolean(PREF_GATE_ANNOTATIONS, visible);

        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller == null) {
            return;
        }
        IDataset<? extends IDataItem_OLD> combine = controller.getDataset(NMADataType.COMBINE);
        if (combine != null) {
            combine.repaintJFreeChart();
        }
    }

    // ========================================================================
    // Hover tracking — used by CombineNMAPanel to feed the above-chart readout
    // ========================================================================
    /**
     * Returns a live, synchronized map from combination to its last-drawn
     * header bounds. Callers should synchronize on the map when iterating
     * (standard {@link Collections#synchronizedMap} contract).
     * <p>
     * Bounds are in the same coordinate space as the {@code MouseEvent}s
     * received by the owning panel — screen coordinates relative to the chart
     * panel's origin.
     *
     * @return column-header bounds keyed by combination
     */
    public Map<NMACombination, Rectangle2D> getColumnHeaderBounds() {
        return columnHeaderBounds;
    }

    /**
     * Returns a live, synchronized map from sphere row-header item to its
     * last-drawn header bounds, in the same screen-coordinate space as the
     * column-header map. Used by {@link CombineNMAPanel} to hit-test Ctrl+click
     * sphere selections on the y-axis. Callers must synchronize on the map when
     * iterating.
     *
     * @return row-header bounds keyed by sphere data item
     */
    public Map<DefaultStringDataItem, Rectangle2D> getRowHeaderBounds() {
        return rowHeaderBounds;
    }

    /**
     * @return the combination currently hovered in the header row, or
     * {@code null} if none
     */
    public NMACombination getHoveredCombination() {
        return hoveredCombination;
    }

    /**
     * Sets the hovered combination. The plot stores this so that the owning
     * panel can compute its readout label from a single consistent source; no
     * visual effect on the plot itself.
     *
     * @param hoveredCombination the combination under the mouse, or
     * {@code null}
     */
    public void setHoveredCombination(NMACombination hoveredCombination) {
        this.hoveredCombination = hoveredCombination;
    }

    /**
     * @return the list of modes in the combination set (in insertion order), or
     * an empty list if no combination is available. Used by the plot itself to
     * draw the mode-label strip in compact mode, and by the panel if it ever
     * needs to render mode names.
     */
    public List<NMA> getModeOrder() {
        if (!(dataset instanceof NMACombinationDataset)) {
            return Collections.emptyList();
        }
        // Any column's NMACombination carries the mode set — they all share
        // the same one within a single chart.
        List<PropertyValue_OLD> keys = dataset.getColumnKeys();
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        IDataItem_OLD first = dataset.getColumnKeyDataItem(keys.get(0));
        if (first instanceof NMACombination) {
            NMACombination c = (NMACombination) first;
            if (c.getNmaSet() != null) {
                return new java.util.ArrayList<>(c.getNmaSet());
            }
        }
        return Collections.emptyList();
    }

    /**
     * Finds the currently-selected combination by scanning the dataset's column
     * keys. Returns {@code null} if nothing is selected or the dataset is
     * unavailable.
     * <p>
     * Scanning is cheap (at most 64 keys for 6 modes); no need to cache.
     */
    public NMACombination findSelectedCombination() {
        NMACombinationDataset ds = (NMACombinationDataset) nmaController.getDataset(NMADataType.COMBINE);
        if (ds == null) {
            return null;
        }
        for (cz.caver.visualization.properties.PropertyValue_OLD key : ds.getColumnKeys()) {
            IDataItem_OLD item = ds.getColumnKeyDataItem(key);
            if (item instanceof NMACombination && item.isSelected()) {
                return (NMACombination) item;
            }
        }
        return null;
    }

    /**
     * Formats a combination as {@code [13, -14, 15]} — signed mode numbers,
     * comma-separated, bracketed. Matches the existing column-label string form
     * so users can correlate readout and column header at a glance.
     */
    public String formatCombination(NMACombination combo) {
        if (combo == null || combo.getNmaSet() == null || combo.getPhases() == null) {
            return "—";
        }
        StringBuilder sb = new StringBuilder("[");
        Iterator<NMA> modes = combo.getNmaSet().iterator();
        Iterator<Float> phases = combo.getPhases().iterator();
        boolean first = true;
        while (modes.hasNext() && phases.hasNext()) {
            if (!first) {
                sb.append(", ");
            }
            int modeNumber = modes.next().getNumber() + 1;
            Float phase = phases.next();
            boolean neg = phase != null && !Float.isNaN(phase) && phase < 0f;
            sb.append(neg ? "-" : "").append(modeNumber);
            first = false;
        }
        sb.append("]");
        return sb.toString();
    }

    // ========================================================================
    // Shape factory — the only hook we need to inject compact-mode rendering;
    // MatrixPlot.draw() calls this per column and we return a shape that
    // knows how to draw itself in either mode.
    // ========================================================================
    @Override
    protected SimpleDataItemShape<? extends Shape> getColumnLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        // Record the header's bounds for hover hit-testing. We only record
        // combinations — other key types (shouldn't occur here, but defensive)
        // are ignored.
        if (item instanceof NMACombination) {
            columnHeaderBounds.put((NMACombination) item, (Rectangle2D) area.clone());
        }
        return new SimpleDataItemCombineNMALabelShape(item, area,
                new Color(224, 236, 244), true /*false*/, !detailedHeaders);
    }

    @Override
    protected SimpleDataItemShape<? extends Shape> getRowLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        // Record the row header's bounds for Ctrl+click hit-testing (mirrors
        // the column-header bookkeeping in getColumnLabelItemShape).
        if (item instanceof DefaultStringDataItem && area != null) {
            rowHeaderBounds.put((DefaultStringDataItem) item, (Rectangle2D) area.clone());
        }
        return new SimpleDataItemSphereLabelShape(item, area, new Color(224, 236, 244), true);
    }

    // ========================================================================
    // Data-cell rendering (unchanged except for the header-bounds reset at
    // the top of each draw; see below).
    // ========================================================================
    private Range getItemSampledRange(NMADataset datasetNMA, GenericProperty property) {
        if (datasetNMA == null || datasetNMA.getDataItems().isEmpty()) {
            return new Range(0, 1);
        }

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        int validValues = 0;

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

    private void updatePropertyCache() {
        NMADataset datasetNMA;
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

    public void resetRenderingState() {
        cachedPropertyID = null;
        cachedRange = null;
        cachedZProperty = null;
        firstRender = true;
        lastPropertyUpdateTime = 0;
        colorErrorCount = 0;
    }

    @Override
    public SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        if (item == null || area == null) {
            return new SimpleDataItemNMAShape(item, area, Color.GRAY, true);
        }
        Color cellColor = getCachedItemColor(item);
        return new SimpleDataItemNMAShape(item, area, cellColor, true);
    }

    private Color getCachedItemColor(IDataItem_OLD item) {
        if (item == null) {
            return Color.GRAY;
        }

        try {
            long currentTime = System.currentTimeMillis();
            if (cachedPropertyID == null || cachedRange == null
                    || currentTime - lastPropertyUpdateTime > 500) {
                updatePropertyCache();
                lastPropertyUpdateTime = currentTime;
            }

            try {
                return item.getColor(cachedPropertyID, cachedRange).toColor();
            } catch (Exception ex) {
                if (dataset instanceof NMADataset) {
                    NMADataset datasetNMA = (NMADataset) dataset;
                    GenericProperty zProperty = datasetNMA.getZProperty();
                    if (zProperty != null) {
                        return item.getColor(zProperty, datasetNMA).toColor();
                    }
                }
            }
        } catch (Exception ex) {
            if (colorErrorCount++ < 5) {
                LOG.warn("Error getting item color: " + ex.getMessage());
            }
        }
        return Color.GRAY;
    }

    private NMAPropertyID getPropIDFromProperty(GenericProperty property) {
        if (property == null) {
            return NMAPropertyID.SPHERE_OVERLAP;
        }

        try {
            IPropertyID propID = PropertyController_OLD.getDefault().getIdentifier(property);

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
        return NMAPropertyID.SPHERE_OVERLAP;
    }

    private void drawEmptyDatasetMessage(Graphics2D g2d, Rectangle2D area) {
        g2d.setColor(Color.DARK_GRAY);
        g2d.setFont(new Font("Dialog", Font.BOLD, 16));

        String message = "No chart data available";
        FontMetrics fm = g2d.getFontMetrics();
        int messageWidth = fm.stringWidth(message);

        float x = (float) (area.getX() + (area.getWidth() - messageWidth) / 2);
        float y = (float) (area.getY() + area.getHeight() / 2);
        g2d.drawString(message, x, y);

        g2d.setFont(new Font("Dialog", Font.PLAIN, 12));
        String hintMessage = "Compute combination chart to visualize data";
        int hintWidth = g2d.getFontMetrics().stringWidth(hintMessage);
        float hintX = (float) (area.getX() + (area.getWidth() - hintWidth) / 2);
        float hintY = y + 25;
        g2d.drawString(hintMessage, hintX, hintY);
    }

    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        // Reset bounds caches at the start of each frame — entries will be
        // repopulated by getColumnLabelItemShape()/getRowLabelItemShape() as
        // columns and rows are drawn.
        columnHeaderBounds.clear();
        rowHeaderBounds.clear();
        // Dropped with the bounds caches: every early return below leaves no
        // matrix on screen, so a layout retained from the last good frame would
        // let the overlay resolve a column that is no longer drawn.
        lastColumnLayout = null;

        if (nmaController.getSelectedStructure() == null) {
            drawEmptyDatasetMessage(g2d, area);
            return;
        }

        NMADataset datasetNMA = nmaController.getDataset(NMADataType.COMBINE);
        if (datasetNMA == null || datasetNMA.getDataItems().isEmpty()) {
            drawEmptyDatasetMessage(g2d, area);
            return;
        }

        // Sync plot's dataset reference with controller's current dataset
        // (see original comment block for full rationale — bug fix for stale
        // dataset references after mode selection change).
        if (datasetNMA instanceof IMatrixDataset && datasetNMA != this.dataset) {
            LOG.info("CNMV draw: Syncing plot dataset reference (old items="
                    + (this.dataset != null ? this.dataset.getDataItems().size() : "null")
                    + ", new items=" + datasetNMA.getDataItems().size() + ")");

            if (this.dataset instanceof NMACombinationDataset) {
                ((NMACombinationDataset) this.dataset).removeChangeListener(this);
            }
            this.dataset = (IMatrixDataset) datasetNMA;
            if (datasetNMA instanceof NMACombinationDataset) {
                ((NMACombinationDataset) datasetNMA).addChangeListener(this);
            }

            cachedPropertyID = null;
            cachedRange = null;
            cachedZProperty = null;
            firstRender = true;
            lastPropertyUpdateTime = 0;
            colorErrorCount = 0;
        }

        if (datasetNMA instanceof NMACombinationDataset) {
            updatePropertyCache();

            double maxSpheres = 1d;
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
                }
            } catch (Exception ex) {
                LOG.warn("Error getting property ranges: " + ex.getMessage());
            }

            // =============================================================
            // Option P1: full override of MatrixPlot.draw() for this plot.
            //
            // We inline the drawing loop so that (a) in compact mode the
            // top-axis area is sized to the mini-matrix height rather than
            // the rotated-text width, and (b) the mode-label strip can be
            // drawn once on the left edge of the header row.
            //
            // The data-cell loop is identical to MatrixPlot's; we kept it
            // here rather than calling super.draw() because the header sizing
            // change ripples into MATRIX_HEIGHT / BLOCK_HEIGHT and we need
            // all three values consistent within a single frame.
            // =============================================================
            drawCombinedMatrix(g2d, area, currentMaxModes, maxSpheres);
        }
    }

    /**
     * Full matrix drawing loop for the combined view. Replaces
     * {@link MatrixPlot#draw(Graphics2D, Rectangle2D)} with compact-mode
     * awareness.
     */
    private void drawCombinedMatrix(Graphics2D g2d, Rectangle2D area,
            double currentMaxModes, double maxSpheres) {

        List<PropertyValue_OLD> rowKeys = dataset.getRowKeys();
        List<PropertyValue_OLD> columnKeys = dataset.getColumnKeys();
        if (rowKeys == null || rowKeys.isEmpty() || columnKeys == null || columnKeys.isEmpty()) {
            g2d.setColor(new Color(250, 250, 250));
            g2d.fill(area);
            return;
        }

        // Legend (copied from MatrixPlot.draw() verbatim)
        int LEGEND_HEIGHT = 200;
        int LEGEND_WIDHT = 100;
        int LEGEND_TOP_PADDING = (int) (area.getHeight() - LEGEND_HEIGHT) / 2;
        Rectangle2D legend = new Rectangle2D.Double(
                area.getWidth() - LEGEND_WIDHT, LEGEND_TOP_PADDING, LEGEND_WIDHT, LEGEND_HEIGHT);
        drawLegendSafely(g2d, org.jfree.ui.RectangleEdge.LEFT, legend);

        // The rank legend's strip: the decoration column ABOVE the colour bar,
        // flush with the top of the plot area so it sits beside the column
        // header band rather than trailing off the bottom of the chart.
        //
        // The x and the lower bound are taken from the colour bar's own rect
        // rather than re-derived, so the two stay in one column whatever the
        // origin turns out to be — the inherited legend geometry ignores
        // area.getX()/getY(), and a second derivation could disagree with it.
        //
        // Captured HERE because the shrink on the next line removes the
        // decoration column from `area` and the strip would be unrecoverable.
        Rectangle2D rankLegendArea = new Rectangle2D.Double(
                legend.getX(), area.getY(), LEGEND_WIDHT,
                legend.getY() - area.getY() - RANK_LEGEND_GAP);

        area.setFrame(area.getX(), area.getY(), area.getWidth() - LEGEND_WIDHT, area.getHeight());

        // Row-axis sizing (same as MatrixPlot)
        LEFT_AXIS_SIZE = 0;
        for (PropertyValue_OLD rowKey : rowKeys) {
            LEFT_AXIS_SIZE = Math.max(g2d.getFontMetrics().stringWidth(rowKey.stringValue()), LEFT_AXIS_SIZE);
        }

        // ---- Top-axis sizing: mode-dependent ----
        // In compact mode, header height = number of modes * per-mode band
        // height + a small margin for the mode-label strip text above.
        // In full mode, header height = longest label's rendered width
        // (the strings will be rotated 90°, so width becomes height).
        // ---- The gate ranking, resolved ONCE by the comparator ----
        // Read here and threaded through: the cap, the marks and the gate box
        // all use THIS object, positionally against the columnKeys just
        // fetched, so none of them can describe a different column from the one
        // it is drawn over. Null means ranking off, no table, or a provenance
        // mismatch — in all three the chart must look exactly as it did before.
        NMACombinationDataset.GateOrdering ordering
                = (dataset instanceof NMACombinationDataset)
                        ? ((NMACombinationDataset) dataset).getGateOrdering() : null;
        if (ordering != null && ordering.columns.size() != columnKeys.size()) {
            // Belt and braces: a size mismatch means the two came from different
            // sorts. Draw nothing rather than mislabel a column.
            ordering = null;
        }
        final int CAP_STRIP_HEIGHT = ordering == null ? 0 : 12;

        TOP_AXIS_SIZE = 0;
        int modeLabelStripWidth = 0;
        if (!detailedHeaders) {
            List<NMA> modeOrder = getModeOrder();
            int perModeHeight = 8;
            TOP_AXIS_SIZE = Math.max(24, modeOrder.size() * perModeHeight + 4);
            // Mode-label strip: widest mode number rendered horizontally
            FontMetrics fm = g2d.getFontMetrics();
            for (NMA m : modeOrder) {
                modeLabelStripWidth = Math.max(modeLabelStripWidth,
                        fm.stringWidth(String.valueOf(m.getNumber() + 1)));
            }
            modeLabelStripWidth += 6; // padding
        } else {
            for (PropertyValue_OLD columnKey : columnKeys) {
                TOP_AXIS_SIZE = Math.max(g2d.getFontMetrics().stringWidth(columnKey.stringValue()), TOP_AXIS_SIZE);
            }
        }

        // The rank strip is reserved at the very top of the header, so the
        // phase tree keeps its own height and simply sits below it.
        TOP_AXIS_SIZE += CAP_STRIP_HEIGHT;

        int INNER_AXIS_OFFSET = 5;

        // In compact mode, reserve modeLabelStripWidth on the left of the
        // header-row area for the mode-number labels; the actual data cells
        // shift right by the same amount so the column headers align with
        // their data columns below.
        double headerLeftPad = !detailedHeaders ? modeLabelStripWidth : 0;

        float MATRIX_WIDTH = (float) (area.getWidth() - LEFT_AXIS_SIZE - 2 * INNER_AXIS_OFFSET - headerLeftPad);
        float MATRIX_HEIGHT = (float) (area.getHeight() - TOP_AXIS_SIZE - 2 * INNER_AXIS_OFFSET);
        BLOCK_WIDTH = MATRIX_WIDTH / (float) columnKeys.size();
        BLOCK_HEIGHT = MATRIX_HEIGHT / (float) rowKeys.size();

        // Draw the mode-label strip once (compact mode only), to the left of
        // the column header row.
        if (!detailedHeaders && modeLabelStripWidth > 0) {
            drawModeLabelStrip(g2d,
                    area.getX(),
                    area.getY() + CAP_STRIP_HEIGHT,
                    modeLabelStripWidth,
                    TOP_AXIS_SIZE + 2 * INNER_AXIS_OFFSET - CAP_STRIP_HEIGHT);
        }

        // Column loop
        int i = 0;
        for (PropertyValue_OLD columnKey : columnKeys) {
            double colX = area.getX() + headerLeftPad + i * BLOCK_WIDTH;

            Rectangle2D columnLabelRectangle = new Rectangle2D.Double(
                    colX, area.getY() + CAP_STRIP_HEIGHT, BLOCK_WIDTH - 1,
                    TOP_AXIS_SIZE + 2 * INNER_AXIS_OFFSET - CAP_STRIP_HEIGHT);
            SimpleDataItemShape<? extends Shape> columnLabelShape
                    = getColumnLabelItemShape(dataset.getColumnKeyDataItem(columnKey), columnLabelRectangle);
            registerDataItemShape(columnLabelShape);
            columnLabelShape.setRenderingStyle(true, false);
            columnLabelShape.draw(g2d);

            // Draw rotated phase-list text only in full mode.
            if (detailedHeaders && BLOCK_WIDTH > 10) {
                AffineTransform oldTransform = g2d.getTransform();
                g2d.setColor(Color.BLACK);
                float strX = (float) (colX + BLOCK_WIDTH / 2.f) + 3;
                float strY = (float) (area.getY() + TOP_AXIS_SIZE + INNER_AXIS_OFFSET);
                g2d.rotate(Math.toRadians(-90), strX, strY);
                g2d.drawString(columnKey.stringValue(), strX, strY);
                g2d.setTransform(oldTransform);
            }

            // Row loop — identical to MatrixPlot, but with headerLeftPad
            // applied to data-cell X positions.
            int j = 0;
            for (PropertyValue_OLD rowKey : rowKeys) {
                if (i == 0) {
                    g2d.setColor(Color.BLACK);
                    Rectangle2D rowLabelRectangle = new Rectangle2D.Double(
                            area.getX() + headerLeftPad + MATRIX_WIDTH,
                            TOP_AXIS_SIZE + area.getY() + j * BLOCK_HEIGHT + 2 * INNER_AXIS_OFFSET,
                            LEFT_AXIS_SIZE + 2 * INNER_AXIS_OFFSET, BLOCK_HEIGHT - 1);
                    SimpleDataItemShape<? extends Shape> rowLabelShape
                            = getRowLabelItemShape(dataset.getRowKeyDataItem(rowKey), rowLabelRectangle);
                    registerDataItemShape(rowLabelShape);
                    rowLabelShape.setRenderingStyle(true, false);
                    rowLabelShape.draw(g2d);

                    if (BLOCK_HEIGHT > 10) {
                        g2d.drawString(rowKey.stringValue(),
                                (float) (INNER_AXIS_OFFSET + headerLeftPad + MATRIX_WIDTH + INNER_AXIS_OFFSET + area.getX()),
                                (float) (TOP_AXIS_SIZE + area.getY() + j * BLOCK_HEIGHT + 2 * INNER_AXIS_OFFSET + BLOCK_HEIGHT / 2 + g2d.getFont().getSize() / 2 - 1));
                    }
                }

                IDataItem_OLD pair = dataset.getPair(rowKey, columnKey);
                Rectangle2D itemArea = new Rectangle2D.Double(
                        colX,
                        TOP_AXIS_SIZE + 2 * INNER_AXIS_OFFSET + area.getY() + j * BLOCK_HEIGHT,
                        BLOCK_WIDTH - 1, BLOCK_HEIGHT - 1);
                if (pair != null && pair.isVisible()) {
                    SimpleDataItemShape<? extends Shape> itemShape = getDataItemShape(pair, itemArea);
                    registerDataItemShape(itemShape);
                    itemShape.setRenderingStyle(true, true);
                    itemShape.draw(g2d);
                } else {
                    g2d.setColor(new Color(230, 230, 230));
                    g2d.fill(itemArea);
                }
                j++;
            }
            i++;
        }

        // The gate layer, over the finished matrix.
        drawGateLayer(g2d, area, ordering, rowKeys, columnKeys.size(),
                headerLeftPad, CAP_STRIP_HEIGHT, INNER_AXIS_OFFSET);

        // The key to the cap strip's gradient, in the decoration column. Reads
        // the same `ordering`, so it cannot describe a spectrum the caps did
        // not draw, and draws nothing on exactly the frames the caps skip.
        drawRankLegend(g2d, rankLegendArea, ordering);

        // Publish what this frame put on screen, for the cursor overlay. Built
        // from the same columnKeys list the loop above consumed, so entry i is
        // the column at x = matrixArea.x + i * BLOCK_WIDTH by construction —
        // the overlay resolves a column by arithmetic on this, never by calling
        // getColumnKeys(), which would re-sort 64 columns and reassign the
        // ordering on every mouse move.
        List<NMACombination> drawnColumns = new ArrayList<>(columnKeys.size());
        for (PropertyValue_OLD columnKey : columnKeys) {
            IDataItem_OLD item = dataset.getColumnKeyDataItem(columnKey);
            drawnColumns.add(item instanceof NMACombination ? (NMACombination) item : null);
        }
        lastColumnLayout = new ColumnLayout(drawnColumns,
                new Rectangle2D.Double(area.getX() + headerLeftPad,
                        TOP_AXIS_SIZE + 2 * INNER_AXIS_OFFSET + area.getY(),
                        BLOCK_WIDTH * columnKeys.size(), BLOCK_HEIGHT * rowKeys.size()),
                BLOCK_WIDTH);

        // Update cursor/interaction bookkeeping (copied from the original
        // draw() method's tail).
        Rectangle2D cursorArea = new Rectangle2D.Double(area.getX() + headerLeftPad,
                TOP_AXIS_SIZE + 2 * INNER_AXIS_OFFSET + area.getY(),
                BLOCK_WIDTH * currentMaxModes + area.getX() - 2,
                BLOCK_HEIGHT * maxSpheres + TOP_AXIS_SIZE + 2 * INNER_AXIS_OFFSET + area.getY() - 2);
        rightLabelSphereArea.setRect(cursorArea);
        cursorsPlotArea.setRect(cursorArea);
        areaOffsetX = area.getX() + headerLeftPad;
        areaOffsetY = area.getY();

        cursorVertRight.setValue(cursorVertLeft.getValue() + BLOCK_WIDTH);
        cursorHorizontalUp.setValue(cursorHorizontalDown.getValue() + BLOCK_HEIGHT);

        //drawCursors(g2d);
    }

    /**
     * The gate layer: the rank spectrum cap, the two honesty marks, the
     * no-clean hatch, and the gate-row box.
     *
     * <p>ONE SOURCE, BY CONSTRUCTION. Everything here reads {@code ordering},
     * which the comparator produced in the same pass that ordered
     * {@code columnKeys}. Column {@code i} of the matrix and entry {@code i} of
     * {@code ordering.columns} are the same combination because they came out of
     * one sort — there is no second lookup that could resolve differently, and
     * no key rebuilt here that could drift from the one the comparator used.</p>
     *
     * <p>Draws nothing when {@code ordering} is null, which is the same
     * condition under which the comparator left the binary-phase order alone. An
     * unranked chart is byte-for-byte the chart that existed before Stage 2.</p>
     *
     * <p>Base-layer work on the plot's own {@code Graphics2D}, so it is not
     * subject to the clip {@code CombineNMACursorOverlay.paintOverlay} sets on
     * its private copy; the cap can sit above the matrix without being cut.</p>
     */
    private void drawGateLayer(Graphics2D g2d, Rectangle2D area,
            NMACombinationDataset.GateOrdering ordering, List<PropertyValue_OLD> rowKeys,
            int columnCount, double headerLeftPad, int capStripHeight, int innerAxisOffset) {

        if (ordering == null || columnCount == 0) {
            return;
        }

        // Read the toggle once: the menu action can flip it from the EDT
        // between columns, and a frame with the marks on half its columns
        // would read as data rather than as a race.
        final boolean annotations = gateAnnotationsVisible;

        Object oldHint = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Stroke oldStroke = g2d.getStroke();
        try {
            double matrixTop = TOP_AXIS_SIZE + 2 * innerAxisOffset + area.getY();
            double matrixHeight = rowKeys.size() * BLOCK_HEIGHT;

            // The gate row, located by VALUE not by position: row keys are
            // sphere-id property values and nothing guarantees row j is sphere j.
            int gateRowIndex = -1;
            for (int r = 0; r < rowKeys.size(); r++) {
                PropertyValue_OLD key = rowKeys.get(r);
                if (key != null && key.doubleValue() != null
                        && Math.abs(key.doubleValue() - ordering.gateSphereIndex) < 0.5) {
                    gateRowIndex = r;
                    break;
                }
            }

            for (int i = 0; i < columnCount; i++) {
                NMACombinationDataset.GateColumn column = ordering.columns.get(i);
                double colX = area.getX() + headerLeftPad + i * BLOCK_WIDTH;

                // 3a — rank spectrum cap
                Rectangle2D cap = new Rectangle2D.Double(
                        colX, area.getY(), Math.max(1.0, BLOCK_WIDTH - 1), capStripHeight - 2);
                g2d.setColor(capColor(ordering.normalisedOpening(column)));
                g2d.fill(cap);

                // 3b/3c/3d — the honesty marks, suppressible together from the
                // NMA menu. Only these three: the spectrum above and the gate
                // box below still draw, so hiding the caveats never hides the
                // measurement they qualify.
                if (annotations) {
                    // 3b — window-edge mark: the peak sits at the edge of the
                    // harmonic window, so the value is a floor, not a maximum.
                    if (column.row != null && Boolean.TRUE.equals(column.row.windowEdge)) {
                        g2d.setColor(Color.BLACK);
                        g2d.fill(new Rectangle2D.Double(colX, area.getY(),
                                Math.max(1.0, BLOCK_WIDTH - 1), 3));
                    }

                    // 3d — hatch a column with no clean in-window peak, over its
                    // whole height, so it reads as "not measured" rather than "zero".
                    if (!column.hasCleanPeak()) {
                        hatch(g2d, new Rectangle2D.Double(colX, matrixTop,
                                Math.max(1.0, BLOCK_WIDTH - 1), matrixHeight));
                    }

                    // 3c — out-of-lining dot on the gate-row cell: the constraining
                    // atom is not a tunnel-lining atom, so the number is real but
                    // the chemistry is not the lining story.
                    if (gateRowIndex >= 0 && column.row != null
                            && Boolean.FALSE.equals(column.row.inLining)) {
                        double cx = colX + BLOCK_WIDTH / 2.0;
                        double cy = matrixTop + gateRowIndex * BLOCK_HEIGHT + BLOCK_HEIGHT / 2.0;
                        double d = Math.max(2.0, Math.min(5.0, BLOCK_HEIGHT * 0.45));
                        g2d.setColor(Color.BLACK);
                        g2d.fill(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
                    }
                }
            }

            // 3e — the gate row itself, at the sphere index the TABLE measured.
            if (gateRowIndex >= 0) {
                g2d.setColor(Color.BLACK);
                g2d.setStroke(new BasicStroke(2f));
                g2d.draw(new Rectangle2D.Double(
                        area.getX() + headerLeftPad,
                        matrixTop + gateRowIndex * BLOCK_HEIGHT,
                        BLOCK_WIDTH * columnCount - 1,
                        Math.max(2.0, BLOCK_HEIGHT - 1)));
            }
        } finally {
            g2d.setStroke(oldStroke);
            if (oldHint != null) {
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldHint);
            }
        }
    }

    /**
     * The rank spectrum: pale to deep orange with opening, grey for a column
     * with no clean in-window peak (NaN). Grey rather than white so the cap
     * stays a continuous strip and a missing measurement is visible as such.
     */
    private static Color capColor(double normalised) {
        if (Double.isNaN(normalised)) {
            return new Color(205, 205, 205);
        }
        double t = Math.max(0.0, Math.min(1.0, normalised));
        int r = (int) Math.round(255 + t * (217 - 255));
        int g = (int) Math.round(237 + t * (95 - 237));
        int b = (int) Math.round(210 + t * (14 - 210));
        return new Color(r, g, b);
    }

    /** Clearance between the rank legend and the sphere-radius colour bar below it. */
    private static final int RANK_LEGEND_GAP = 10;

    /**
     * Below this the strip cannot hold a title, a bar and two label rows, so
     * the legend is omitted rather than drawn overlapping itself. The strip
     * runs from the top of the plot area to the colour bar, i.e.
     * (chart height / 2 - 110) tall, so this is reached at about 310px.
     */
    private static final int RANK_LEGEND_MIN_HEIGHT = 46;

    /**
     * The key to the rank spectrum: what the orange-to-pale cap gradient means,
     * in gate-opening percent.
     *
     * <p>THE RAMP IS SAMPLED FROM {@link #capColor}, not re-specified as a
     * {@code GradientPaint} between two endpoint colours. A gradient paint
     * interpolates in its own space and would drift from the caps it claims to
     * explain; sampling the same function per pixel cannot. 88 samples per
     * frame is not worth optimising.</p>
     *
     * <p>ORIENTATION follows the chart, not the number line: deepest orange on
     * the LEFT, because the columns are sorted best-first left to right and a
     * key that ran the other way would have the reader tracking two directions
     * at once.</p>
     *
     * <p>Draws nothing when {@code ordering} is null — the same condition under
     * which no cap is drawn — so the legend cannot appear over a chart in
     * mode-number order, or one whose table failed its provenance check.</p>
     */
    private void drawRankLegend(Graphics2D g2d, Rectangle2D strip,
            NMACombinationDataset.GateOrdering ordering) {
        if (ordering == null || strip == null
                || strip.getHeight() < RANK_LEGEND_MIN_HEIGHT || strip.getWidth() < 40) {
            return;
        }
        final double max = ordering.maxOpening;
        final double min = ordering.minOpening;
        // Both are seeded to infinity and only moved by a clean in-window row,
        // so an untouched pair means the scan measured nothing cleanly. The cap
        // strip is all grey in that case and there is no spectrum to explain.
        if (Double.isInfinite(max) || Double.isInfinite(min)
                || Double.isNaN(max) || Double.isNaN(min)) {
            return;
        }

        Font oldFont = g2d.getFont();
        Object oldHint = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        try {
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setFont(oldFont.deriveFont(9f));
            FontMetrics fm = g2d.getFontMetrics();

            final double pad = 6;
            final double barX = strip.getX() + pad;
            final double barW = strip.getWidth() - 2 * pad;
            final double barH = 10;
            double y = strip.getY() + fm.getAscent();

            g2d.setColor(Color.DARK_GRAY);
            g2d.drawString("Gate opening", (float) barX, (float) y);
            y += 3;

            // A degenerate span (one clean column, or all of them equal) has no
            // ramp to show. Drawing one anyway would invent a spread the data
            // does not have, so show the single value against a single swatch.
            if (!(max > min)) {
                double barY = y + fm.getHeight();
                g2d.setColor(capColor(1.0));
                g2d.fill(new Rectangle2D.Double(barX, barY, barW, barH));
                g2d.setColor(new Color(150, 150, 150));
                g2d.draw(new Rectangle2D.Double(barX, barY, barW, barH));
                g2d.setColor(Color.BLACK);
                String only = formatPercent(max);
                g2d.drawString(only,
                        (float) (barX + (barW - fm.stringWidth(only)) / 2),
                        (float) (barY + barH + fm.getAscent() + 2));
                return;
            }

            // The zero crossing, placed on the reversed axis: fraction from the
            // left is (max - 0) / (max - min) because the left end is `max`.
            // Only meaningful when zero is actually inside the measured span.
            final boolean showZero = min < 0.0 && max > 0.0;
            final double zeroX = barX + barW * (max / (max - min));

            double barY = y + (showZero ? fm.getHeight() : 0);
            if (showZero) {
                g2d.setColor(Color.BLACK);
                String zero = "0%";
                float zx = (float) Math.max(barX,
                        Math.min(zeroX - fm.stringWidth(zero) / 2.0,
                                barX + barW - fm.stringWidth(zero)));
                g2d.drawString(zero, zx, (float) (barY - 2));
            }

            // The ramp, sampled from capColor so it matches the caps exactly.
            for (int px = 0; px < (int) barW; px++) {
                double t = 1.0 - (px / Math.max(1.0, barW - 1.0));
                g2d.setColor(capColor(t));
                g2d.fill(new Rectangle2D.Double(barX + px, barY, 1.0, barH));
            }
            g2d.setColor(new Color(150, 150, 150));
            g2d.draw(new Rectangle2D.Double(barX, barY, barW, barH));

            if (showZero) {
                g2d.setColor(Color.BLACK);
                g2d.draw(new Line2D.Double(zeroX, barY - 1, zeroX, barY + barH + 1));
            }

            // The two extremes, at the ends they describe. Dropped a point when
            // they would collide, rather than overlapping into an unreadable
            // smear at a narrow chart width.
            String hi = formatPercent(max);
            String lo = formatPercent(min);
            if (fm.stringWidth(hi) + fm.stringWidth(lo) + 6 > barW) {
                g2d.setFont(oldFont.deriveFont(8f));
                fm = g2d.getFontMetrics();
            }
            g2d.setColor(Color.BLACK);
            float labelY = (float) (barY + barH + fm.getAscent() + 2);
            g2d.drawString(hi, (float) barX, labelY);
            g2d.drawString(lo, (float) (barX + barW - fm.stringWidth(lo)), labelY);
        } finally {
            g2d.setFont(oldFont);
            if (oldHint != null) {
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldHint);
            }
        }
    }

    /**
     * A gate opening as the chart and the log both write it: signed, one
     * decimal, US locale so a decimal point does not become a comma on a
     * European desktop and stop matching the {@code GATESCAN_} log lines.
     */
    static String formatPercent(double value) {
        return String.format(Locale.US, "%+.1f%%", value);
    }

    // ========================================================================
    // Per-draw column layout — the overlay's read model
    // ========================================================================
    /**
     * What the last completed draw put on screen, as the cursor overlay and the
     * tooltip suppression both need to read it.
     *
     * <p>WHY A SNAPSHOT RATHER THAN A LIVE QUERY. The obvious way to ask "which
     * column is at this x" is {@code dataset.getColumnKeys()}, but that method
     * re-sorts every column and REASSIGNS {@code gateOrdering} on each call. At
     * mouse-move rate that is 64 columns re-sorted per frame and the base
     * layer's ordering mutated underneath it. Publishing the result of the sort
     * that actually drew, once per frame, costs one list build and removes the
     * hazard entirely.</p>
     *
     * <p>Null until the first successful matrix draw, and cleared whenever the
     * dataset changes, so a stale layout can never resolve a column.</p>
     */
    private volatile ColumnLayout lastColumnLayout = null;

    /**
     * @return the last drawn column layout, or null if the matrix has not been
     * drawn since the dataset last changed
     */
    public ColumnLayout getLastColumnLayout() {
        return lastColumnLayout;
    }

    /** Immutable snapshot of one frame's column geometry. */
    public static final class ColumnLayout {

        private final List<NMACombination> columns;
        private final Rectangle2D matrixArea;
        private final double blockWidth;

        ColumnLayout(List<NMACombination> columns, Rectangle2D matrixArea, double blockWidth) {
            this.columns = Collections.unmodifiableList(columns);
            this.matrixArea = matrixArea;
            this.blockWidth = blockWidth;
        }

        /**
         * The data cells' rectangle — NOT {@link
         * CombineNMAPlot#getCursorsPlotArea()}, whose
         * height is a bottom coordinate and so extends below the matrix.
         *
         * @return the matrix bounds in chart-panel coordinates
         */
        public Rectangle2D getMatrixArea() {
            return (Rectangle2D) matrixArea.clone();
        }

        /**
         * @param x a chart-panel x coordinate
         * @return the column index under it, or -1 when outside the matrix
         */
        public int indexAt(double x) {
            if (blockWidth <= 0 || columns.isEmpty()) {
                return -1;
            }
            int index = (int) Math.floor((x - matrixArea.getX()) / blockWidth);
            return index < 0 || index >= columns.size() ? -1 : index;
        }

        /**
         * @param x a chart-panel x coordinate
         * @return the combination in that column, or null
         */
        public NMACombination combinationAt(double x) {
            int index = indexAt(x);
            return index < 0 ? null : columns.get(index);
        }

        /**
         * The single definition of "this point is inside a selected column",
         * shared by the overlay that draws the gate tooltip and the panel that
         * suppresses the per-cell one. Two tests could disagree at a boundary
         * pixel and show both tooltips, or neither.
         *
         * @param x chart-panel x
         * @param y chart-panel y
         * @return true when the point is on a data cell of a selected column
         */
        public boolean isInSelectedColumn(double x, double y) {
            if (!matrixArea.contains(x, y)) {
                return false;
            }
            NMACombination combo = combinationAt(x);
            return combo != null && combo.isSelected();
        }
    }

    /** Diagonal grey hatch, for a column the scan could not measure cleanly. */
    private static void hatch(Graphics2D g2d, Rectangle2D r) {
        Shape oldClip = g2d.getClip();
        Stroke oldStroke = g2d.getStroke();
        g2d.clip(r);
        g2d.setColor(new Color(120, 120, 120, 90));
        g2d.setStroke(new BasicStroke(1f));
        double step = 5;
        for (double x = r.getX() - r.getHeight(); x < r.getMaxX(); x += step) {
            g2d.draw(new Line2D.Double(x, r.getMaxY(), x + r.getHeight(), r.getY()));
        }
        g2d.setStroke(oldStroke);
        g2d.setClip(oldClip);
    }

    /**
     * Draws the vertical strip of mode-number labels on the left edge of the
     * top-axis area (compact mode only). Each label sits beside the row of
     * phase cells for that mode across all columns.
     */
    private void drawModeLabelStrip(Graphics2D g2d, double stripX, double stripY,
            double stripWidth, double stripHeight) {
        List<NMA> modeOrder = getModeOrder();
        if (modeOrder.isEmpty()) {
            return;
        }

        g2d.setColor(Color.BLACK);
        Font oldFont = g2d.getFont();
        g2d.setFont(oldFont.deriveFont(9f));
        FontMetrics fm = g2d.getFontMetrics();

        double perModeHeight = stripHeight / modeOrder.size();
        int idx = 0;
        for (NMA mode : modeOrder) {
            String label = String.valueOf(mode.getNumber() + 1);
            float tx = (float) (stripX + stripWidth - fm.stringWidth(label) - 2);
            float ty = (float) (stripY + idx * perModeHeight + perModeHeight / 2 + fm.getAscent() / 2f - 1);
            g2d.drawString(label, tx, ty);
            idx++;
        }
        g2d.setFont(oldFont);
    }

    private boolean isPropertyAvailableInDataset(NMADataset dataset, GenericProperty property) {
        if (dataset == null || property == null || dataset.getDataItems().isEmpty()) {
            return false;
        }
        try {
            dataset.getPropertyValuesRange((QuantitativeProperty_OLD<?>) property, false);
            return true;
        } catch (Exception ex) {
            for (int i = 0; i < Math.min(10, dataset.getDataItems().size()); i++) {
                IDataItem_OLD item = dataset.getDataItems().get(i);
                if (item != null && item.getProperties().contains(property)) {
                    LOG.info("Property " + property.getName() + " found on items but not in dataset properties map");
                    if (dataset instanceof NMACombinationDataset) {
                        ((NMACombinationDataset) dataset).updateDatasetProperties();
                        return true;
                    }
                }
            }
            return false;
        }
    }

    /*    private void drawCursors(Graphics2D g2d) {
    g2d.setColor(Color.black);
    
    if (cursorVertLeft.getValue() < cursorsPlotArea.getWidth() && cursorVertRight.getValue() > BLOCK_WIDTH) {
    g2d.draw(new Line2D.Double(
    cursorVertLeft.getValue(), cursorsPlotArea.getY(),
    cursorVertLeft.getValue(), cursorsPlotArea.getHeight()));
    g2d.draw(new Line2D.Double(
    cursorVertRight.getValue(), cursorsPlotArea.getY(),
    cursorVertRight.getValue(), cursorsPlotArea.getHeight()));
    }
    
    if (cursorHorizontalUp.getValue() >= TOP_AXIS_SIZE + 2 * 5 + areaOffsetY) {
    g2d.draw(new Line2D.Double(
    cursorsPlotArea.getX(), cursorHorizontalDown.getValue(),
    cursorsPlotArea.getWidth(), cursorHorizontalDown.getValue()));
    g2d.draw(new Line2D.Double(
    cursorsPlotArea.getX(), cursorHorizontalUp.getValue(),
    cursorsPlotArea.getWidth(), cursorHorizontalUp.getValue()));
    }
    }*/
    private static int colorErrorCount = 0;

    @Override
    public void registerDataItemShape(AbstractDataItemShape shape) {
        if (info == null || info.getOwner() == null) {
            LOG.debug("registerDataItemShape: info or owner NULL");
            super.registerDataItemShape(shape);
            return;
        }
        EntityCollection entities = info.getOwner().getEntityCollection();
        if (entities == null) {
            LOG.debug("registerDataItemShape: entityCollection NULL");
        }

        super.registerDataItemShape(shape);

        if (shape instanceof SimpleDataItemCombineNMALabelShape) {
            LOG.debug("registerDataItemShape in combineNMAPlot: registered header entity, area=" + shape.getArea());
        }

        if ((nmaController.getCombineStroredBlockHeight() == this.BLOCK_HEIGHT
                || nmaController.getCombineStroredBlockWidth() == this.BLOCK_WIDTH)) {
            if (shape instanceof SimpleDataItemNMAShape || shape instanceof SimpleDataItemSphereLabelShape
                    || shape instanceof SimpleDataItemCombineNMALabelShape) {
                // Store shape in quad tree if needed
            }
        }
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

    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
        cachedPropertyID = null;
        cachedRange = null;
        cachedZProperty = null;
        // Clear hover bookkeeping — combinations from the old dataset are
        // about to be replaced; any cached reference would be stale.
        hoveredCombination = null;
        columnHeaderBounds.clear();
        rowHeaderBounds.clear();
        lastColumnLayout = null;
        SwingUtilities.invokeLater(this::fireChangeEvent);
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        // Not needed for this implementation
    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        // Fire a change event so the panel's readout refreshes to show the
        // newly selected combination's phase list. The plot itself doesn't
        // need to redraw for selection changes (the selection stripe is
        // already drawn based on the data item's state on the next paint),
        // but the readout listener does.
        SwingUtilities.invokeLater(this::fireChangeEvent);
    }
}
