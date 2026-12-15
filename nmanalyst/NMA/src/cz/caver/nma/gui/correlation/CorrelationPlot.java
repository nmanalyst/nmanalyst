package cz.caver.nma.gui.correlation;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NetworkNodes;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.shapes.RectangularCrossDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.data.Range;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;

public class CorrelationPlot extends MatrixPlot implements DatasetEventListener, NMAListener, RenderCompletionListener, NMACorrelationListener {

    SelectionController sc = SelectionController.getDefault();
    static NMAController nmaController = NMAController.getDefault();
    SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
    private final NumberAxis axis = new NumberAxis();
    Rectangle2D dataArea;
    Rectangle2D dataAreaMatrix;
    public Map<Structure, Image> precomputedBuffersByStruct = new HashMap();
    public Map<Structure, Boolean> isBuffferComnputingByStruct = new HashMap();
    private static final Log log = new Log(Functions.class);

    // Various legend settings.
    public int LEGEND_HEIGHT = 200;
    public int LEGEND_WIDTH = 80;
    public int insets = 10;
    public int axis_offset = 30;

    int CHAIN_OFFSET = 2 * insets + axis_offset;
    int CHAIN_VERTICAL_OFFSET = (axis_offset / 2);

    int minDistanceBetweenLabelsX = 50; // 50 pixels between each label on the x-axis
    int minDistanceBetweenLabelsY = 50; // 50 pixels between each label on the y-axis
    int originalFontSize = 18;

    private double lastXAxisY = 0;  // Track where X-axis was drawn
    private double lastYAxisX = 0;  // Track where Y-axis was drawn

    private List<Residue> allResidues = new ArrayList<>();

    private List<Chain> allChainsFiltered = new ArrayList<>();

    // Here you can get initial size
    private boolean isWindowWidthInitialized = false;
    private boolean isWindowHeightInitialized = false;

    private int originalWindowWidth = 0;
    private int originalWindowHeight = 0;

    private static final Logger LOG = Logger.getLogger(CorrelationPlot.class.getName());

    private final CorrelationRenderingManager renderingManager = new CorrelationRenderingManager();

    @Override
    public void onCorrelationThresholdChanged() {
        //(throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onCorrelationSticksChanged(Structure structure) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    private static final class ResidueKey {

        final int structureId;
        final String chainId;
        final int seq;
        final char ins;

        ResidueKey(Residue r) {
            Structure s = r.getStructure();
            this.structureId = System.identityHashCode(s);
            this.chainId = r.getChain().getIdentifier();
            this.seq = r.getSequenceNumber();
            char ic = r.getInsertionCode();
            this.ins = (ic == 0 || ic == '\0') ? '\0' : ic;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ResidueKey)) {
                return false;
            }
            ResidueKey that = (ResidueKey) o;
            return structureId == that.structureId
                    && seq == that.seq
                    && ins == that.ins
                    && java.util.Objects.equals(chainId, that.chainId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(structureId, chainId, seq, ins);
        }
    }

    /**
     * Return residues of this selection that truly belong to the given
     * structure AND are within the currently computed chains.
     *
     * CRITICAL: This filters out residues from chains that are not currently
     * displayed on the heatmap. Without this filter, residues from chain B
     * would be incorrectly mapped to chain A coordinates when viewing a
     * single-chain heatmap.
     */
    private Set<Residue> getStructureResidues(GlobalSelection sel, Structure structure) {
        if (sel == null || structure == null) {
            return Collections.emptySet();
        }

        Map<Structure, Set<Residue>> byStruct = sel.getResiduesStructureAwareByStructure();
        Set<Residue> raw = (byStruct != null) ? byStruct.get(structure) : null;
        if (raw == null || raw.isEmpty()) {
            return Collections.emptySet();
        }

        // ========== FIX: Get currently displayed chains ==========
        List<String> displayedChains = matrixChains(structure);
        if (displayedChains == null || displayedChains.isEmpty()) {
            LOG.fine("getStructureResidues: No displayed chains for " + structure.getName());
            return Collections.emptySet();
        }

        Set<String> displayedChainSet = new HashSet<>(displayedChains);

        LinkedHashSet<Residue> out = new LinkedHashSet<>();
        for (Residue r : raw) {
            if (NetworkNodes.isPolymerResidueWithCa(r)) {
                // ========== FIX: Only include residues from displayed chains ==========
                String residueChain = r.getChain().getIdentifier();
                if (displayedChainSet.contains(residueChain)) {
                    out.add(r);
                } else {
                    LOG.info("getStructureResidues: Excluding residue " + r.getSequenceNumber()
                            + " from chain " + residueChain
                            + " (not in displayed chains: " + displayedChains + ")");
                }
            }
        }

        return out;
    }

    public CorrelationPlot(CorrelationDataset dataset) {
        super(dataset);

        init();
    }

    private void init() {
        nmaController.registerListener(this);
        // FIX: Register this plot as a listener to its own rendering manager.
        // This is where the connection is made.
        this.renderingManager.addListener(this);

        LOG.info("CorrelationPlot initialized and registered as listener");
    }

    /**
     * Public method to trigger plot refresh. Wraps the protected
     * fireChangeEvent() method.
     */
    public void refreshPlot() {
        LOG.info("Refreshing correlation plot");
        fireChangeEvent();
    }

    /** The hover text names the key the matrix's selection gesture uses on this host (Option on macOS, Ctrl elsewhere). */
    @Override
    protected String getToolTipText() {
        return "Selection: " + cz.caver.nma.gui.SelectionGesture.modifierName() + " + Left Mouse Button";
    }

    @Override
    public void setDataset(IMatrixDataset dataset) {
        if (this.dataset != null) {
            this.dataset.removeListener(this);
        }
        if (dataset != null) {
            dataset.registerListener(this);
        }
        super.setDataset(dataset);
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
// Remove any cached buffers for this structure
        StructureRenderingState state = renderingManager.getState(e.getStructure());
        if (state != null) {
            state.cancelRendering();
            state.setBuffer(null);
        }

        nmaController.setDataset(NMADataType.CORRELATION, null);
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
    }

    @Override
    public void activeNMASetsChanged() {
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
    }

    @Override
    public IDataType getDataType() {
        return NMADataType.CORRELATION;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
    }

    @Override
    public void nmaBatchProcessingComplete() {
    }

    /**
     * FIX: Implementation of the RenderCompletionListener interface. This
     * method will be called on the EDT when a render finishes.
     *
     * @param completedStructure The structure that just finished rendering.
     */
    @Override
    public void onRenderCompleted(Structure completedStructure) {
        Structure activeStructure = nmaController.getSelectedStructure();

        // We only care if the completed render is for the structure currently visible.
        if (completedStructure != null && completedStructure.equals(activeStructure)) {
            LOG.info("Render completion event received for active structure (" + activeStructure.getName() + "). Firing chart change event to repaint.");
            // fireChangeEvent() is the standard JFreeChart method to trigger a full repaint of the chart panel.
            fireChangeEvent();
        } else {
            LOG.info("Render completion event received for an INACTIVE structure ("
                    + (completedStructure != null ? completedStructure.getName() : "null")
                    + "). No repaint triggered.");
        }
    }

    private class ResidueSequence {

        public int start;
        public int end;

        public ResidueSequence(int start, int end) {
            this.start = start;
            this.end = end;
        }

        @Override
        public int hashCode() {
            int hash = this.start * 31 + this.end * 17;
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final ResidueSequence other = (ResidueSequence) obj;
            if (this.start != other.start) {
                return false;
            }
            if (this.end != other.end) {
                return false;
            }
            return true;
        }

    }

    /**
     * REFACTORED: The main draw method now acts as a router, deciding whether
     * to use the high-performance buffered rendering path or the dynamic
     * filtered rendering path.
     */
    public void setSelectionShapeQuietly(AbstractSelectionShape selectionShape) {
        this.selectionShape = selectionShape;
        // DON'T call fireChangeEvent() - this is the key to avoiding full redraws
    }

    private boolean isFilteringActiveForStructure(Structure structure) {
        if (structure == null) {
            return false;
        }
        Map<Structure, Boolean> filterMap = nmaController.getIsCorrelationMatrixFilteredMapByStruct();
        return filterMap != null && Boolean.TRUE.equals(filterMap.get(structure));
    }

    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        try {
            drawContent(g2d, area);
        } catch (RuntimeException e) {
            // A paint that throws does not just lose one frame. The exception
            // escapes to the platform error handler, which opens a MODAL
            // ExceptionDialog, and that dialog's nested event loop repaints this
            // very plot — straight back into the same failure. Measured: one
            // NullPointerException from the render buffer arrived already inside
            // ExceptionDialog.setVisible, re-entered through
            // RepaintManager.paintDirtyRegions, and kept refilling the dialog's
            // error list until the view was closed.
            //
            // So a failure is contained here: reported, drawn where the user can
            // see it, and never allowed to drive that loop.
            reportDrawFailure(e);
            try {
                drawFailureMessage(g2d, area);
            } catch (RuntimeException ignored) {
                // The message is a courtesy; never let it throw from the handler.
            }
        }
    }

    /**
     * Draws the failure notice, directly rather than through the
     * {@code drawNoDataMessage(Graphics2D, String)} helper.
     *
     * <p>That helper swaps the plot's no-data message, draws, and swaps back, so a
     * throw inside it would leave this error text installed as the plot's
     * permanent no-data message. Nothing on an error path may mutate shared
     * state.</p>
     */
    private void drawFailureMessage(Graphics2D g2d, Rectangle2D area) {
        g2d.setColor(java.awt.Color.WHITE);
        g2d.fillRect((int) area.getX(), (int) area.getY(),
                (int) area.getWidth(), (int) area.getHeight());

        g2d.setColor(java.awt.Color.DARK_GRAY);
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 14));
        String message = "Correlation matrix could not be drawn - see the log";
        int msgWidth = g2d.getFontMetrics().stringWidth(message);
        g2d.drawString(message,
                (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2));
    }

    static final String SEVERAL_ACTIVE_TEXT = "The correlation matrix shows one structure. Make one structure the only active one to see its matrix. The Correlations button works for all active structures.";

    /** The actual draw, routed by whether filtering is active. See {@link #draw}. */
    private void drawContent(Graphics2D g2d, Rectangle2D area) {
        Structure structure = nmaController.getSelectedStructure();
        if (structure == null) {
            java.util.Set<Structure> active = nmaController.getSelectedStructuresFromFirst(); // several active: the matrix shows one
            if (active != null && active.size() > 1) drawNoDataMessage(g2d, SEVERAL_ACTIVE_TEXT); else drawNoDataMessage(g2d, area);
            return;
        }

        // FIX: Only attempt filtered drawing if filtering is actually active
        // for the current structure. This prevents the paint cycle from entering
        // filter-dependent code paths during transitional states.
        if (isFilteringActiveForStructure(structure)) {
            drawFilteredView(g2d, area, structure);
        } else {
            drawBufferedView(g2d, area, structure);
        }

        // Then draw selection overlay on top if it exists
        if (this.selectionShape != null) {
            drawSelectionOverlayOnly(g2d, area);
        }
    }

    /** When the last draw failure was reported, for {@link #reportDrawFailure}. */
    private long lastDrawFailureReportMs = 0L;

    /** How often a repeating draw failure is repeated into the log. */
    private static final long DRAW_FAILURE_REPORT_INTERVAL_MS = 10_000L;

    /**
     * Reports a failed draw, rate-limited. A broken plot is repainted as fast as
     * the event queue allows, so reporting every frame buries the log in copies of
     * one message; staying silent after the first hides that it is still failing.
     */
    private void reportDrawFailure(RuntimeException e) {
        long now = System.currentTimeMillis();
        if (CorrelationBufferPolicy.shouldReport(now, lastDrawFailureReportMs,
                DRAW_FAILURE_REPORT_INTERVAL_MS)) {
            lastDrawFailureReportMs = now;
            LOG.log(Level.WARNING,
                    "Correlation matrix draw failed; the plot is showing a message instead."
                    + " Further identical failures are reported at most every "
                    + (DRAW_FAILURE_REPORT_INTERVAL_MS / 1000) + " s.", e);
        }
    }

    // Method for drawing ONLY the selection overlay
    private void drawSelectionOverlayOnly(Graphics2D g2d, Rectangle2D area) {
        if (this.selectionShape != null) {
            Graphics2D g2dOverlay = (Graphics2D) g2d.create();

            // Make it VERY visible for debugging
            g2dOverlay.setStroke(new BasicStroke(4.0f));
            g2dOverlay.setColor(java.awt.Color.MAGENTA); // Bright color for visibility
            Shape shape = selectionShape.getShape();
            g2dOverlay.draw(shape);

            // Fill with semi-transparent yellow for high visibility
            g2dOverlay.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.4f));
            g2dOverlay.setColor(java.awt.Color.YELLOW);
            g2dOverlay.fill(shape);

            // Draw size info for debugging
            Rectangle2D bounds = shape.getBounds2D();
            g2dOverlay.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
            g2dOverlay.setColor(java.awt.Color.BLACK);
            g2dOverlay.setFont(new Font("Arial", Font.BOLD, 12));
            String sizeText = String.format("%.0fx%.0f", bounds.getWidth(), bounds.getHeight());
            g2dOverlay.drawString(sizeText, (float) bounds.getCenterX() - 20, (float) bounds.getCenterY());

            g2dOverlay.dispose();

            LOG.info("Drew selection overlay: " + bounds);
        }
    }

    /** The filtered view's keys and what they were read from (the dataset, the filter's set). */
    private Object filteredKeysDataset, filteredKeysSet, filteredCellsKeys;
    private List<PropertyValue_OLD> filteredRowKeys, filteredColumnKeys;
    /** The filtered view's cells as drawn for filteredCellsKeys, in filteredCellsArea at filteredCellsScale. */
    private java.awt.image.BufferedImage filteredCells;
    private Rectangle2D filteredCellsArea;
    private java.awt.geom.Point2D filteredCellsScale;

    private void drawFilteredView(Graphics2D g2d, Rectangle2D area, Structure structure) {
        // the structure's own matrix, as drawBufferedView reads it, not the field (whichever structure published last)
        CorrelationDataset dataset = nmaController.getOwnCorrelationDataset(structure);
        // Draw the basic plot background
        drawBackground(g2d, area);
        drawOutline(g2d, area);

        // Check if there's anything to draw
        if (dataset == null || !dataset.hasVisibleItems()) {
            drawNoDataMessage(g2d, "No residues in the current selection match the correlation data.");
            return;
        }

        // Get the filtered keys and residues, ascending from the bottom left as the axis labels are written (the
        // dataset keeps its keys descending, the order the full view's batches use)
        // kept while the dataset and the filter's set are the same: each lookup scans every item, and a selection
        // dragged in the matrix repaints the view at every move
        Object filterSet = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);
        if (filteredKeysDataset != dataset || filteredKeysSet != filterSet) {
            filteredRowKeys = new ArrayList<>(dataset.getRowKeys());
            Collections.reverse(filteredRowKeys);
            filteredColumnKeys = new ArrayList<>(dataset.getColumnKeys());
            Collections.reverse(filteredColumnKeys);
            filteredKeysDataset = dataset;
            filteredKeysSet = filterSet;
        }
        List<PropertyValue_OLD> rowKeys = filteredRowKeys, columnKeys = filteredColumnKeys;

        if (rowKeys.isEmpty() || columnKeys.isEmpty()) {
            drawNoDataMessage(g2d, "No residues in the current selection match the correlation data.");
            return;
        }

        // Get the filtered residues list for axis labels
        List<Residue> filteredResiduesFiltered = getFilteredResiduesFiltered(structure);

        if (filteredResiduesFiltered == null || filteredResiduesFiltered.isEmpty()) {
            LOG.warning("No filtered residues available for " + structure.getName()
                    + " - cannot draw filtered view");
            drawNoDataMessage(g2d, "No valid residues available for filtering. "
                    + "Please check your selection and computed chains.");
            return;
        }

        LOG.info("Drawing filtered view with " + filteredResiduesFiltered.size() + " residues");

        // Define legend dimensions (EXACTLY matching drawBufferAndLegend)
        int LEGEND_HEIGHT = 200;
        int LEGEND_WIDTH = 100;
        int LEGEND_INTERNAL_LEFT_PADDING = 35;
        int COLOR_BAR_WIDTH = 20;
        int LEGEND_LABELS_WIDTH = 45;
        int LEGEND_VISIBLE_WIDTH = COLOR_BAR_WIDTH + LEGEND_LABELS_WIDTH;
        int DESIRED_VISUAL_GAP = 10;
        int LEGEND_TOP_PADDING = (int) (area.getHeight() - LEGEND_HEIGHT) / 2;

        // Calculate margins
        int leftMargin = 80;
        int topMargin = 20;
        int bottomMargin = 70;
        int rightMargin = DESIRED_VISUAL_GAP + LEGEND_VISIBLE_WIDTH + 20;

        // Calculate data area
        dataArea = new Rectangle2D.Double(
                area.getX() + leftMargin,
                area.getY() + topMargin,
                area.getWidth() - leftMargin - rightMargin,
                area.getHeight() - topMargin - bottomMargin
        );

        // Update axis positions
        lastYAxisX = dataArea.getX() - 1;
        lastXAxisY = dataArea.getMaxY() + 1;

        // Position legend
        double legendX = dataArea.getMaxX() + DESIRED_VISUAL_GAP - LEGEND_INTERNAL_LEFT_PADDING;
        double maxLegendX = area.getMaxX() - LEGEND_WIDTH;
        if (legendX > maxLegendX) {
            LOG.warning("Legend would extend beyond bounds! Adjusting position.");
            legendX = maxLegendX;
        }

        Rectangle2D legend = new Rectangle2D.Double(
                legendX,
                area.getY() + LEGEND_TOP_PADDING,
                LEGEND_WIDTH,
                LEGEND_HEIGHT
        );

        // Draw legend
        if (dataset != null && dataset.getZProperty() != null) {
            QuantitativeProperty_OLD datasetZProperty = (QuantitativeProperty_OLD) dataset.getZProperty();
            Shape savedClip = g2d.getClip();
            g2d.setClip(area);
            datasetZProperty.drawLegend(g2d, RectangleEdge.LEFT, legend, new Range(-1d, 1d));
            g2d.setClip(savedClip);
        }

        // Calculate cell dimensions for the filtered view
        double blockWidth = dataArea.getWidth() / (double) columnKeys.size();
        double blockHeight = dataArea.getHeight() / (double) rowKeys.size();

        // Draw each visible cell WITHOUT using getDataItemShape (which creates crosshatch), once into an image for these
        // keys, this data area and the drawing's own scale (the screen's, a picture's), with the drawing's hints on the
        // plot's background: a repaint for a selection only copies the image, pixel for pixel what fills here would give
        AffineTransform dt = g2d.getTransform();
        double sx = dt.getScaleX() > 0 ? dt.getScaleX() : 1d, sy = dt.getScaleY() > 0 ? dt.getScaleY() : 1d;
        java.awt.geom.Point2D cellsScale = new java.awt.geom.Point2D.Double(sx, sy);
        double ox = Math.floor(dataArea.getX()), oy = Math.floor(dataArea.getY());
        int iw = Math.max(1, (int) Math.ceil((dataArea.getMaxX() - ox) * sx)), ih = Math.max(1, (int) Math.ceil((dataArea.getMaxY() - oy) * sy));
        boolean redraw = filteredCells == null || filteredCellsKeys != rowKeys
                || !dataArea.equals(filteredCellsArea) || !cellsScale.equals(filteredCellsScale);
        Graphics2D target = g2d;
        if (redraw) {
            filteredCells = new java.awt.image.BufferedImage(iw, ih, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            filteredCellsKeys = rowKeys;
            filteredCellsArea = (Rectangle2D) dataArea.clone();
            filteredCellsScale = cellsScale;
            target = filteredCells.createGraphics();
            target.setRenderingHints(g2d.getRenderingHints());
            target.scale(sx, sy);
            target.translate(-ox, -oy);
            target.setClip(dataArea);
            drawBackground(target, area);
        }
        Shape savedClip = g2d.getClip();
        g2d.setClip(dataArea);

        for (int i = 0; redraw && i < columnKeys.size(); i++) {
            PropertyValue_OLD columnKey = columnKeys.get(i);
            for (int j = 0; j < rowKeys.size(); j++) {
                PropertyValue_OLD rowKey = rowKeys.get(j);

                IDataItem_OLD pair = dataset.getPair(rowKey, columnKey);

                if (pair != null && pair.isVisible()) {
                    Rectangle2D itemArea = new Rectangle2D.Double(
                            dataArea.getX() + i * blockWidth,
                            dataArea.getMaxY() - (j + 1) * blockHeight,
                            blockWidth,
                            blockHeight
                    );

                    // Directly get and draw the correlation color WITHOUT crosshatch
                    java.awt.Color fillColor = java.awt.Color.GRAY;

                    if (pair instanceof CorrelationDataItem) {
                        CorrelationDataItem corrItem = (CorrelationDataItem) pair;
                        float corrValue = corrItem.getCorrelation();

                        // Use the Z property to get the proper color
                        QuantitativeProperty_OLD zProperty = (QuantitativeProperty_OLD) dataset.getZProperty();
                        if (zProperty != null) {
                            Color color = pair.getColor(zProperty, new Range(-1d, 1d));
                            if (color != null) {
                                fillColor = color.toColor();
                            }
                        }
                    }

                    // Simply fill the rectangle with the correlation color - NO border, NO crosshatch
                    target.setColor(fillColor);
                    target.fill(itemArea);
                }
            }
        }
        if (redraw) {
            target.dispose();
        }
        g2d.drawImage(filteredCells, new AffineTransform(1 / sx, 0, 0, 1 / sy, ox, oy), null);

        g2d.setClip(savedClip);

        // Draw rotated residue labels on axes
        drawFilteredAxisLabels(g2d, dataArea, filteredResiduesFiltered);

        // Draw the descriptive text overlay
        LinkedHashSet<Residue> filteredResidues = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);
        if (filteredResidues != null && !filteredResidues.isEmpty()) {
            String overlayText = "Filtered by selection (" + filteredResidues.size() + " residues)";
            g2d.setFont(new Font("SansSerif", Font.BOLD, 16));
            g2d.setColor(new java.awt.Color(0, 0, 0, 150));
            int textWidth = g2d.getFontMetrics().stringWidth(overlayText);
            g2d.drawString(overlayText, (int) (dataArea.getX() + (dataArea.getWidth() - textWidth) / 2), (int) dataArea.getY() + 25);
        }

        // Draw selections on top
        try {
            drawSelections(g2d, area, structure);
        } catch (Exception e) {
            LOG.warning("Error drawing selections on filtered view: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Draws rotated residue labels for the filtered correlation matrix axes
     */
    private void drawFilteredAxisLabels(Graphics2D g2d, Rectangle2D dataArea, List<Residue> filteredResidues) {
        if (filteredResidues == null || filteredResidues.isEmpty()) {
            return;
        }

        // Save original transform and font
        AffineTransform originalTransform = g2d.getTransform();
        Font originalFont = g2d.getFont();

        // Calculate scale for positioning
        double scaleX = dataArea.getWidth() / filteredResidues.size();
        double scaleY = dataArea.getHeight() / filteredResidues.size();

        // INCREASED FONT SIZE for better readability
        int baseFontSize = 18;  // Increased from 12
        int minFontSize = 14;    // Increased from 8
        int maxFontSize = 22;    // Increased from 14

        // Calculate adaptive font size based on density of labels
        double spacingFactor = Math.min(scaleX, scaleY);
        int fontSize = (int) Math.max(minFontSize, Math.min(maxFontSize, spacingFactor / 1.5)); // Changed divisor from 2 to 1.5

        // Use BOLD font for better visibility
        Font labelFont = new Font("SansSerif", Font.BOLD, fontSize);
        g2d.setFont(labelFont);
        FontMetrics fm = g2d.getFontMetrics();

        // Calculate label skip factor to avoid overcrowding
        int minDistanceBetweenLabels = 40; // Increased from 30
        int skipFactorX = Math.max(1, (int) Math.ceil(minDistanceBetweenLabels / scaleX));
        int skipFactorY = Math.max(1, (int) Math.ceil(minDistanceBetweenLabels / scaleY));

        // SIGNIFICANTLY INCREASED offset for label positioning
        int xAxisLabelOffset = 15;  // Distance from matrix bottom edge
        int yAxisLabelOffset = 15;  // Distance from matrix left edge

        g2d.setColor(java.awt.Color.BLACK);

        // Draw axis lines FIRST (before labels)
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.drawLine((int) dataArea.getX(), (int) dataArea.getMaxY(),
                (int) dataArea.getMaxX(), (int) dataArea.getMaxY()); // X-axis
        g2d.drawLine((int) dataArea.getX(), (int) dataArea.getY(),
                (int) dataArea.getX(), (int) dataArea.getMaxY()); // Y-axis

        // Draw tick marks for labeled residues
        g2d.setStroke(new BasicStroke(1.0f));

        // With more than one chain shown, a label names its chain as the residue's own identifier does (A:33)
        boolean severalChains = filteredResidues.stream().map(Residue::getChain).distinct().count() > 1;

        // Draw X-axis labels (bottom)
        for (int i = 0; i < filteredResidues.size(); i++) {
            if (i % skipFactorX == 0) { // Skip labels to avoid overcrowding
                Residue residue = filteredResidues.get(i);
                String label = severalChains ? residue.getChainSequenceIdef() : String.valueOf(residue.getSequenceNumber());

                // Calculate position - CENTER of cell
                double xPos = dataArea.getX() + (i + 0.5) * scaleX;
                double yPos = dataArea.getMaxY() + xAxisLabelOffset;

                // Draw tick mark
                g2d.drawLine((int) xPos, (int) dataArea.getMaxY(),
                        (int) xPos, (int) (dataArea.getMaxY() + 5));

                // Save current transform
                AffineTransform saved = g2d.getTransform();

                // Translate to label position and rotate -45 degrees
                g2d.translate(xPos, yPos);
                g2d.rotate(Math.toRadians(-45));

                // Draw the label - adjusted positioning for better alignment
                g2d.drawString(label, 0, fm.getAscent());

                // Restore transform
                g2d.setTransform(saved);
            }
        }

        // Draw Y-axis labels (left)
        for (int i = 0; i < filteredResidues.size(); i++) {
            if (i % skipFactorY == 0) { // Skip labels to avoid overcrowding
                Residue residue = filteredResidues.get(i);
                String label = severalChains ? residue.getChainSequenceIdef() : String.valueOf(residue.getSequenceNumber());

                // Calculate position (Y-axis is inverted in the matrix display)
                double xPos = dataArea.getX() - yAxisLabelOffset;
                double yPos = dataArea.getMaxY() - (i + 0.5) * scaleY; // Center of cell, from bottom

                // Draw tick mark
                g2d.drawLine((int) (dataArea.getX() - 5), (int) yPos,
                        (int) dataArea.getX(), (int) yPos);

                // Save current transform
                AffineTransform saved = g2d.getTransform();

                // Translate to label position and rotate -45 degrees
                g2d.translate(xPos, yPos);
                g2d.rotate(Math.toRadians(-45));

                // Draw the label with better positioning
                int labelWidth = fm.stringWidth(label);
                g2d.drawString(label, -labelWidth - 3, fm.getAscent() / 2);

                // Restore transform
                g2d.setTransform(saved);
            }
        }

        // Draw minor tick marks for unlabeled residues (optional, thinner)
        g2d.setStroke(new BasicStroke(0.5f));
        g2d.setColor(new java.awt.Color(150, 150, 150));

        // X-axis minor ticks
        for (int i = 0; i < filteredResidues.size(); i++) {
            if (i % skipFactorX != 0) { // Only for unlabeled positions
                double xPos = dataArea.getX() + (i + 0.5) * scaleX;
                g2d.drawLine((int) xPos, (int) dataArea.getMaxY(),
                        (int) xPos, (int) (dataArea.getMaxY() + 2));
            }
        }

        // Y-axis minor ticks
        for (int i = 0; i < filteredResidues.size(); i++) {
            if (i % skipFactorY != 0) { // Only for unlabeled positions
                double yPos = dataArea.getMaxY() - (i + 0.5) * scaleY;
                g2d.drawLine((int) (dataArea.getX() - 2), (int) yPos,
                        (int) dataArea.getX(), (int) yPos);
            }
        }

        // Restore original font and transform
        g2d.setFont(originalFont);
        g2d.setTransform(originalTransform);
    }

    // You can add a convenience override for drawNoDataMessage
    private void drawNoDataMessage(Graphics2D g2d, String message) {
        String originalMessage = getNoDataMessage();
        setNoDataMessage(message);
        drawNoDataMessage(g2d, getDataArea());
        setNoDataMessage(originalMessage);
    }

    /**
     * Handles the rendering logic for the default, high-performance, buffered
     * view. This method contains the state management logic we previously
     * implemented.
     */
    private void drawBufferedView(Graphics2D g2d, Rectangle2D area, Structure structure) {
        StructureRenderingState state = renderingManager.getState(structure);
        // the kept picture is painted only when it was drawn from the dataset held now for the present modes and chains
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        CorrelationDataset datasetToRender = !nmaResult.isPresent() ? null : nmaController.getPrecomputedCorrelationDatasetByStruct(
                nmaResult.get().getNMAs(), structure, nmaController.getComputedChainsForStructure(structure));
        String fingerprint = state.wantedFingerprint = StructureRenderingState.fingerprintOf(datasetToRender);

        boolean bufferReady = false;  // Track whether buffer is ready for selection overlay

        if (fingerprint != null && fingerprint.equals(state.bufferFingerprint) && state.hasCompletedBuffer()) {
            drawBufferAndLegend(g2d, area, structure, datasetToRender);
            bufferReady = true;
        } else if (state.isRendering()) {
            drawRenderingInProgress(g2d, area, structure);
            // bufferReady remains false - don't draw selections on loading screen
        } else {
            if (state.loadBufferFromDisk()) {
                drawBufferAndLegend(g2d, area, structure, datasetToRender);
                bufferReady = true;
            } else {
                if (nmaResult.isPresent()) {
                    if (datasetToRender != null && !datasetToRender.isEmpty()) {
                        // Hand over the configuration of the Graphics2D being painted
                        // into: during a real paint it cannot be null, and it names the
                        // device the matrix is actually drawn on. The window lookup this
                        // replaces returned null whenever the NMA tab was closed.
                        nmaController.requestCorrelationRender(structure, datasetToRender,
                                renderingManager, g2d.getDeviceConfiguration());
                        drawRenderingInProgress(g2d, area, structure);
                        // bufferReady remains false
                    } else {
                        drawNoDataMessage(g2d, area);
                    }
                } else {
                    drawNoDataMessage(g2d, area);
                }
            }
        }

        // ========== FIX: Only draw selections when buffer is ready ==========
        if (bufferReady) {
            try {
                drawSelections(g2d, area, structure);
            } catch (Exception e) {
                LOG.warning("Error drawing selections on buffered view: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    /**
     * Draws a rendering in progress message.
     */
    private void drawRenderingInProgress(Graphics2D g2d, Rectangle2D area, Structure structure) {
        g2d.setColor(java.awt.Color.WHITE);
        g2d.fillRect((int) area.getX(), (int) area.getY(),
                (int) area.getWidth(), (int) area.getHeight());

        g2d.setColor(java.awt.Color.DARK_GRAY);
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 14));
        String message = "Rendering correlation matrix for " + structure.getName() + "...";
        int msgWidth = g2d.getFontMetrics().stringWidth(message);
        g2d.drawString(message,
                (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2));

        // Display progress if available
        StructureRenderingState state = renderingManager.getState(structure);
        if (state != null) {
            int progress = state.getCompletionPercentage();
            String progressMsg = progress + "% complete";
            int progWidth = g2d.getFontMetrics().stringWidth(progressMsg);
            g2d.drawString(progressMsg,
                    (int) (area.getX() + (area.getWidth() - progWidth) / 2),
                    (int) (area.getY() + area.getHeight() / 2) + 20);
        }
    }

    /**
     * Draws a message when rendering was cancelled.
     */
    private void drawRenderingCancelled(Graphics2D g2d, Rectangle2D area, Structure structure) {
        g2d.setColor(java.awt.Color.WHITE);
        g2d.fillRect((int) area.getX(), (int) area.getY(),
                (int) area.getWidth(), (int) area.getHeight());

        g2d.setColor(java.awt.Color.DARK_GRAY);
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 14));
        String message = "Rendering was cancelled for " + structure.getName();
        String instructionMsg = "The visualization will restart automatically";

        int msgWidth = g2d.getFontMetrics().stringWidth(message);
        int instructWidth = g2d.getFontMetrics().stringWidth(instructionMsg);

        g2d.drawString(message,
                (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2));

        g2d.drawString(instructionMsg,
                (int) (area.getX() + (area.getWidth() - instructWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2) + 20);
    }

    /**
     * Draws an error message when rendering failed.
     */
    private void drawRenderingError(Graphics2D g2d, Rectangle2D area, Structure structure, Exception error) {
        g2d.setColor(java.awt.Color.WHITE);
        g2d.fillRect((int) area.getX(), (int) area.getY(),
                (int) area.getWidth(), (int) area.getHeight());

        g2d.setColor(java.awt.Color.RED);
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 14));
        String message = "Error rendering correlation matrix for " + structure.getName();
        String errorMsg = (error != null) ? error.getMessage() : "Unknown error";

        int msgWidth = g2d.getFontMetrics().stringWidth(message);
        int errorWidth = g2d.getFontMetrics().stringWidth(errorMsg);

        g2d.drawString(message,
                (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2));

        g2d.drawString(errorMsg,
                (int) (area.getX() + (area.getWidth() - errorWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2) + 20);
    }

    /**
     * Fixed drawBufferAndLegend method with proper bounds checking
     */
    protected void drawBufferAndLegend(Graphics2D g2d, Rectangle2D area, Structure structure) {
        drawBufferAndLegend(g2d, area, structure, nmaController.getOwnCorrelationDataset(structure));
    }

    /** The same, its legend read from the structure's own matrix (drawBufferedView's, given to save a lookup). */
    private void drawBufferAndLegend(Graphics2D g2d, Rectangle2D area, Structure structure, CorrelationDataset dataset) {
        LOG.info("=== START drawBufferAndLegend ===");
        LOG.info("Total drawable area: x=" + area.getX() + ", y=" + area.getY()
                + ", width=" + area.getWidth() + ", height=" + area.getHeight());
        LOG.info("Area right edge at: " + area.getMaxX());

        AffineTransform originalTransform = g2d.getTransform();
        Shape originalClip = g2d.getClip();

        // 1) Build chain list and flatten residues (unchanged)
        AtomicReference<List<String>> tempComputedChains = new AtomicReference<>();
        // the drawn matrix's own chains: its buffer's, else the matrix last drawn to its end, else the live list
        List<String> shownChains = renderingManager.getState(structure).getComputedChains();
        if (shownChains == null || shownChains.isEmpty()) {
            shownChains = nmaController.getShownCorrelationChains(structure);
        }
        tempComputedChains.set(shownChains != null && !shownChains.isEmpty() ? shownChains
                : nmaController.getTempComputedForChainListByStruct(structure));
        if (tempComputedChains.get() == null) {
            tempComputedChains.set(Collections.emptyList());
        }
        allChainsFiltered = structure.getChains().stream()
                .filter(c -> tempComputedChains.get().contains(c.getIdentifier()))
                .collect(Collectors.toList());
        if (allChainsFiltered.isEmpty()) {
            LOG.warning("No chains available for axis rendering: " + structure.getName());
            return;
        }
        allResidues = new ArrayList<>();
        for (Chain chain : allChainsFiltered) {
            allResidues.addAll(chain.getResidues().stream()
                    .filter(r -> NetworkNodes.isPolymerResidueWithCa(r))
                    .collect(Collectors.toList()));
        }

        // 2) Legend geometry (unchanged)
        int LEGEND_HEIGHT = 200;
        int LEGEND_WIDTH = 100;
        int LEGEND_INTERNAL_LEFT_PADDING = 35;
        int COLOR_BAR_WIDTH = 20;
        int LEGEND_LABELS_WIDTH = 45;
        int LEGEND_VISIBLE_WIDTH = COLOR_BAR_WIDTH + LEGEND_LABELS_WIDTH;
        int DESIRED_VISUAL_GAP = 10;
        int LEGEND_TOP_PADDING = (int) (area.getHeight() - LEGEND_HEIGHT) / 2;

        // 3) Margins (unchanged)
        int leftMargin = 50;
        int topMargin = 20;
        int bottomMargin = 40;
        int rightMargin = DESIRED_VISUAL_GAP + LEGEND_VISIBLE_WIDTH + 20;

        // 4) Data area
        dataArea = new Rectangle2D.Double(
                area.getX() + leftMargin,
                area.getY() + topMargin,
                area.getWidth() - leftMargin - rightMargin,
                area.getHeight() - topMargin - bottomMargin
        );

        // 5) Legend placement
        double legendX = dataArea.getMaxX() + DESIRED_VISUAL_GAP - LEGEND_INTERNAL_LEFT_PADDING;
        double maxLegendX = area.getMaxX() - LEGEND_WIDTH;
        if (legendX > maxLegendX) {
            LOG.warning("Legend would extend beyond bounds! Adjusting position.");
            legendX = maxLegendX;
        }
        Rectangle2D legend = new Rectangle2D.Double(
                legendX,
                area.getY() + LEGEND_TOP_PADDING,
                LEGEND_WIDTH,
                LEGEND_HEIGHT
        );

        // Draw legend (unchanged)
        if (dataset != null && dataset.getZProperty() != null) {
            QuantitativeProperty_OLD zprop = (QuantitativeProperty_OLD) dataset.getZProperty();
            Shape savedClip = g2d.getClip();
            g2d.setClip(area);
            zprop.drawLegend(g2d, RectangleEdge.LEFT, legend, new Range(-1d, 1d));
            g2d.setClip(savedClip);
        }

        // 6) Draw the precomputed buffer with Y-flip (the actual fix)
        StructureRenderingState renderingState = renderingManager.getState(structure);
        Image buffer = renderingState != null ? renderingState.getBuffer() : null;

        if (buffer != null) {
            LOG.info("Drawing buffer");

            AffineTransform savedTx = g2d.getTransform();
            Shape savedClip = g2d.getClip();

            int bufferWidth = buffer.getWidth(null);
            int bufferHeight = buffer.getHeight(null);

            double scaleX = dataArea.getWidth() / bufferWidth;
            double scaleY = dataArea.getHeight() / bufferHeight;

            AffineTransform bufferTx = new AffineTransform();
            // translate to bottom-left of dataArea, then flip Y
            bufferTx.translate(dataArea.getX(), dataArea.getMaxY());
            bufferTx.scale(scaleX, -scaleY);

            g2d.setClip(dataArea);
            g2d.setTransform(bufferTx);
            g2d.drawImage(buffer, 0, 0, null);

            g2d.setTransform(savedTx);
            g2d.setClip(savedClip);
        }

        // 6.1) Chain boundaries on top of buffer
        if (allChainsFiltered.size() > 1) {
            drawChainBoundariesInDataArea(g2d, dataArea, allResidues);
        }

        // 7) Axes (unchanged; positions already consistent with dataArea)
        if (!allResidues.isEmpty()) {
            Rectangle2D xAxisRect = new Rectangle2D.Double(
                    dataArea.getX(),
                    dataArea.getMaxY(),
                    dataArea.getWidth(),
                    bottomMargin
            );
            drawHorizontalAxis(g2d, xAxisRect, allResidues);
            lastXAxisY = dataArea.getMaxY();

            Rectangle2D yAxisRect = new Rectangle2D.Double(
                    area.getX(),
                    dataArea.getY(),
                    leftMargin,
                    dataArea.getHeight()
            );
            drawVerticalAxis(g2d, yAxisRect, allResidues);
            lastYAxisX = dataArea.getX() - 1;
        }

        g2d.setTransform(originalTransform);
        g2d.setClip(originalClip);
        LOG.info("=== END drawBufferAndLegend ===");
    }

    /**
     * Rounds a step value up to a "nice" number suitable for axis tick
     * intervals: 1, 2, 5, 10, 20, 50, 100, 200, 500, 1000, ... This keeps label
     * spacing predictable and human-friendly across any window size.
     *
     * @param n minimum required step (in residue indices)
     * @return the smallest nice number >= n, clamped to >= 1
     */
    private static int niceStep(int n) {
        if (n <= 1) {
            return 1;
        }
        if (n <= 2) {
            return 2;
        }
        if (n <= 5) {
            return 5;
        }
        int magnitude = 10;
        while (true) {
            if (n <= magnitude) {
                return magnitude;
            }
            if (n <= 2 * magnitude) {
                return 2 * magnitude;
            }
            if (n <= 5 * magnitude) {
                return 5 * magnitude;
            }
            magnitude *= 10;
            // Safety bound: residue counts are bounded in practice; this prevents
            // any pathological infinite loop on unexpected input.
            if (magnitude > 1_000_000) {
                return magnitude;
            }
        }
    }

    /**
     * Enhanced drawHorizontalAxis with consistent styling and fixed separators
     */
    protected void drawHorizontalAxis(Graphics2D g2d, Rectangle2D axisArea, List<Residue> residues) {
        LOG.info("=== DRAWING HORIZONTAL AXIS ===");

        // Save graphics state
        AffineTransform savedTransform = g2d.getTransform();
        Font savedFont = g2d.getFont();
        Shape savedClip = g2d.getClip();
        Stroke savedStroke = g2d.getStroke();

        // Draw axis line at TOP of axis area
        g2d.setColor(java.awt.Color.BLACK);
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.drawLine((int) axisArea.getMinX(), (int) axisArea.getMinY(),
                (int) axisArea.getMaxX(), (int) axisArea.getMinY());

        // FIXED: Use consistent font size with Y-axis (12 instead of 10)
        Font labelFont = new Font("SansSerif", Font.PLAIN, 12);
        g2d.setFont(labelFont);
        FontMetrics fm = g2d.getFontMetrics();

        // Calculate label spacing
        int totalResidues = residues.size();
        double spacePerResidue = axisArea.getWidth() / Math.max(1, totalResidues);

        // Determine label frequency from actual label widths so labels never overlap.
        // X-axis labels are stacked horizontally, so the widest label is the constraint.
        int maxLabelWidthPx = 0;
        for (Residue r : residues) {
            int w = fm.stringWidth(String.valueOf(r.getSequenceNumber()));
            if (w > maxLabelWidthPx) {
                maxLabelWidthPx = w;
            }
        }
        // Fallback if residues were empty (defensive — totalResidues > 0 here, but keep safe).
        if (maxLabelWidthPx <= 0) {
            maxLabelWidthPx = fm.stringWidth("000");
        }
        int labelPaddingPx = 6; // minimum gap between adjacent labels
        int minPixelsPerLabel = maxLabelWidthPx + labelPaddingPx;
        // Guard only against zero/negative space (fully collapsed chart). A 1.0 floor
        // would clamp small-but-valid values up to 1, defeating the downsampling at
        // high compression. We want any positive spacePerResidue to flow through.
        int minStep;
        if (spacePerResidue <= 0) {
            minStep = totalResidues + 1; // effectively: render only the first label
        } else {
            minStep = (int) Math.ceil(minPixelsPerLabel / spacePerResidue);
        }
        int labelFrequency = niceStep(minStep);

        // Calculate chain boundaries FIRST
        Map<Chain, Integer> chainStartIndices = new LinkedHashMap<>();
        Map<Chain, Integer> chainEndIndices = new LinkedHashMap<>();

        int currentIndex = 0;
        for (Chain chain : allChainsFiltered) {
            chainStartIndices.put(chain, currentIndex);
            int chainResidueCount = (int) residues.stream()
                    .filter(r -> r.getChain().equals(chain))
                    .count();
            chainEndIndices.put(chain, currentIndex + chainResidueCount - 1);
            currentIndex += chainResidueCount;
        }

        // Draw chain backgrounds FIRST (before labels)
        /*for (int i = 0; i < allChainsFiltered.size(); i++) {
        Chain chain = allChainsFiltered.get(i);
        
        int startIdx = chainStartIndices.get(chain);
        int endIdx = chainEndIndices.get(chain);
        
        double chainStartX = axisArea.getX() + startIdx * spacePerResidue;
        double chainEndX = axisArea.getX() + (endIdx + 1) * spacePerResidue;
        
        // Draw subtle background for chain region
        if (i % 2 == 0) {
        g2d.setColor(new java.awt.Color(240, 240, 240, 100));
        } else {
        g2d.setColor(new java.awt.Color(250, 250, 250, 100));
        }
        g2d.fillRect((int) chainStartX, (int) axisArea.getMinY(),
        (int) (chainEndX - chainStartX), (int) axisArea.getHeight());
        }*/
        // Draw labels and ticks (FIXED: consistent black color and spacing)
        g2d.setColor(java.awt.Color.BLACK);  // Ensure BLACK color for all labels
        g2d.setStroke(new BasicStroke(1.0f));

        for (int i = 0; i < totalResidues; i++) {
            double x = axisArea.getX() + i * spacePerResidue + spacePerResidue / 2;

            if (i % labelFrequency == 0) {
                // Draw tick mark
                g2d.drawLine((int) x, (int) axisArea.getMinY(),
                        (int) x, (int) axisArea.getMinY() + 5);

                Residue residue = residues.get(i);
                String label = String.valueOf(residue.getSequenceNumber());

                int labelWidth = fm.stringWidth(label);

                // FIXED: Increased spacing from axis (was 13, now 18)
                g2d.drawString(label, (float) (x - labelWidth / 2),
                        (float) (axisArea.getMinY() + 18));
            }
        }

        // Draw chain separators as small ticks straddling the axis line.
        // Keeping them short prevents overlap with the residue-number labels and
        // the chain name boxes drawn below. The dashed line inside the data area
        // (drawChainBoundariesInDataArea) already conveys boundary continuity.
        g2d.setStroke(new BasicStroke(2.0f));
        g2d.setColor(new java.awt.Color(100, 100, 100));
        final int sepHalfLengthX = 6;
        for (int i = 1; i < allChainsFiltered.size(); i++) {  // Start from 1 to skip first chain
            Chain chain = allChainsFiltered.get(i);
            int startIdx = chainStartIndices.get(chain);
            double chainStartX = axisArea.getX() + startIdx * spacePerResidue;

            g2d.drawLine((int) chainStartX, (int) axisArea.getMinY() - sepHalfLengthX,
                    (int) chainStartX, (int) axisArea.getMinY() + sepHalfLengthX);
        }

        // Draw chain labels with backgrounds
        g2d.setFont(new Font("SansSerif", Font.BOLD, 12));
        for (Chain chain : allChainsFiltered) {
            String chainLabel = "Chain " + chain.getIdentifier();
            FontMetrics fmBold = g2d.getFontMetrics();
            int labelWidth = fmBold.stringWidth(chainLabel);
            int labelHeight = fmBold.getHeight();

            int startIdx = chainStartIndices.get(chain);
            int endIdx = chainEndIndices.get(chain);

            double chainStartX = axisArea.getX() + startIdx * spacePerResidue;
            double chainEndX = axisArea.getX() + (endIdx + 1) * spacePerResidue;
            float labelX = (float) ((chainStartX + chainEndX - labelWidth) / 2);
            float labelY = (float) (axisArea.getMinY() + 35);  // Adjusted position

            // Draw label background
            g2d.setColor(new java.awt.Color(255, 255, 255, 200));
            g2d.fillRoundRect((int) labelX - 3, (int) labelY - labelHeight + 3,
                    labelWidth + 6, labelHeight, 5, 5);

            // Draw label border
            g2d.setColor(new java.awt.Color(100, 100, 100));
            g2d.setStroke(new BasicStroke(1.0f));
            g2d.drawRoundRect((int) labelX - 3, (int) labelY - labelHeight + 3,
                    labelWidth + 6, labelHeight, 5, 5);

            // Draw label text in BLACK
            g2d.setColor(java.awt.Color.BLACK);
            g2d.drawString(chainLabel, labelX, labelY);
        }

        // Restore graphics state
        g2d.setTransform(savedTransform);
        g2d.setFont(savedFont);
        g2d.setClip(savedClip);
        g2d.setStroke(savedStroke);

        LOG.info("=== HORIZONTAL AXIS COMPLETE ===");
    }

    /**
     * Enhanced drawVerticalAxis with fixed separator overlap
     */
    protected void drawVerticalAxis(Graphics2D g2d, Rectangle2D axisArea, List<Residue> residues) {
        LOG.info("=== DRAWING VERTICAL AXIS ===");

        // Save graphics state
        AffineTransform savedTransform = g2d.getTransform();
        Font savedFont = g2d.getFont();
        Stroke savedStroke = g2d.getStroke();

        // Draw axis line at the right edge of axis area
        double axisLineX = axisArea.getMaxX();
        g2d.setColor(java.awt.Color.BLACK);
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.drawLine((int) axisLineX, (int) axisArea.getMinY(),
                (int) axisLineX, (int) axisArea.getMaxY());

        // Setup for labels - CONSISTENT with X-axis
        Font labelFont = new Font("SansSerif", Font.PLAIN, 12);  // Increased from 10 to 12
        g2d.setFont(labelFont);
        FontMetrics fm = g2d.getFontMetrics();

        // Calculate label spacing
        int totalResidues = residues.size();
        double spacePerResidue = axisArea.getHeight() / Math.max(1, totalResidues);

        // Determine label frequency from actual label height so labels never overlap.
        // Y-axis labels are stacked vertically, so the line height is the constraint
        // (not the text width as on the X-axis).
        int labelHeightPx = fm.getHeight();
        int labelPaddingPx = 4; // minimum vertical gap between adjacent labels
        int minPixelsPerLabel = labelHeightPx + labelPaddingPx;
        // Guard only against zero/negative space (fully collapsed chart). A 1.0 floor
        // would clamp small-but-valid values up to 1, defeating the downsampling at
        // high compression — which is exactly the failure mode the y-axis hits when
        // the window is squeezed vertically.
        int minStep;
        if (spacePerResidue <= 0) {
            minStep = totalResidues + 1; // effectively: render only the first label
        } else {
            minStep = (int) Math.ceil(minPixelsPerLabel / spacePerResidue);
        }
        int labelFrequency = niceStep(minStep);

        // Calculate chain boundaries
        Map<Chain, Integer> chainStartIndices = new LinkedHashMap<>();
        Map<Chain, Integer> chainEndIndices = new LinkedHashMap<>();

        int currentIndex = 0;
        for (Chain chain : allChainsFiltered) {
            chainStartIndices.put(chain, currentIndex);
            int chainResidueCount = (int) residues.stream()
                    .filter(r -> r.getChain().equals(chain))
                    .count();
            chainEndIndices.put(chain, currentIndex + chainResidueCount - 1);
            currentIndex += chainResidueCount;
        }

        // Draw chain backgrounds FIRST
        /*for (int i = 0; i < allChainsFiltered.size(); i++) {
        Chain chain = allChainsFiltered.get(i);
        
        int startIdx = chainStartIndices.get(chain);
        int endIdx = chainEndIndices.get(chain);
        
        double chainStartY = axisArea.getMaxY() - startIdx * spacePerResidue;
        double chainEndY = axisArea.getMaxY() - (endIdx + 1) * spacePerResidue;
        
        // Draw subtle background for chain region
        if (i % 2 == 0) {
        g2d.setColor(new java.awt.Color(240, 240, 240, 100));
        } else {
        g2d.setColor(new java.awt.Color(250, 250, 250, 100));
        }
        g2d.fillRect((int) axisArea.getX(), (int) chainEndY,
        (int) axisArea.getWidth(), (int) (chainStartY - chainEndY));
        }*/
        // Draw labels and ticks SECOND
        g2d.setColor(java.awt.Color.BLACK);
        g2d.setStroke(new BasicStroke(1.0f));

        for (int i = 0; i < totalResidues; i++) {
            double y = axisArea.getMaxY() - i * spacePerResidue - spacePerResidue / 2;

            if (i % labelFrequency == 0) {
                g2d.drawLine((int) axisLineX - 5, (int) y,
                        (int) axisLineX, (int) y);

                Residue residue = residues.get(i);
                String label = String.valueOf(residue.getSequenceNumber());

                int labelWidth = fm.stringWidth(label);
                float labelX = (float) (axisLineX - 10 - labelWidth);
                float labelY = (float) (y + fm.getAscent() / 2 - 2);

                if (labelX >= axisArea.getX()) {
                    g2d.drawString(label, labelX, labelY);
                }
            }
        }

        // Draw chain separators as small ticks straddling the axis line.
        // Keeping them short prevents overlap with residue-number labels (e.g. the "2"
        // of Chain B which previously sat right under the long horizontal separator).
        // The dashed line inside the data area (drawChainBoundariesInDataArea) already
        // conveys boundary continuity across the matrix.
        g2d.setStroke(new BasicStroke(2.0f));
        g2d.setColor(new java.awt.Color(100, 100, 100));
        final int sepHalfLengthY = 6;
        for (int i = 1; i < allChainsFiltered.size(); i++) {  // Start from 1
            Chain chain = allChainsFiltered.get(i);
            int startIdx = chainStartIndices.get(chain);
            double chainStartY = axisArea.getMaxY() - startIdx * spacePerResidue;

            g2d.drawLine((int) axisLineX - sepHalfLengthY, (int) chainStartY,
                    (int) axisLineX + sepHalfLengthY, (int) chainStartY);
        }

        // Update Y-axis position
        lastYAxisX = axisArea.getMaxX();

        // Restore graphics state
        g2d.setTransform(savedTransform);
        g2d.setFont(savedFont);
        g2d.setStroke(savedStroke);

        LOG.info("=== VERTICAL AXIS COMPLETE ===");
    }

    /**
     * Map an arbitrary residue set (possibly from multiple structures) to the
     * residues of the target structure, using correlation sequence indices.
     * Works in both unfiltered and filtered modes.
     *
     * ENHANCED: Filters residues to only include those from currently displayed
     * chains.
     */
    private Set<Residue> mapResiduesToStructure(Set<Residue> input,
            Structure target,
            boolean filtered) {
        Set<Residue> out = new LinkedHashSet<>();
        if (input == null || input.isEmpty() || target == null) {
            return out;
        }

        // Build chain list used by correlation for the target
        List<String> chainIds = matrixChains(target);
        if (chainIds == null || chainIds.isEmpty()) {
            return out;
        }

        Set<String> displayedChainSet = new HashSet<>(chainIds);

        List<Chain> compChains = new ArrayList<>();
        for (String id : chainIds) {
            Chain ch = target.getChain(id);
            if (ch != null) {
                compChains.add(ch);
            }
        }
        if (compChains.isEmpty()) {
            return out;
        }

        // ========== FIX: Pre-filter input to only include displayed chains ==========
        Set<Residue> filteredInput = input.stream()
                .filter(r -> r != null && r.isAminoAcid() && !r.isSolvent())
                .filter(r -> displayedChainSet.contains(r.getChain().getIdentifier()))
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // Convert each residue to its correlation sequence index,
        // dedupe on the integer index, then map to the target's residue
        Set<Integer> seqs = filteredInput.stream()
                .map(this::resolveResidueSequence)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        for (Integer seq : seqs) {
            if (seq == null) {
                continue;
            }
            if (filtered) {
                mapFilteredResidueToResidue(seq).ifPresent(out::add);
            } else {
                Residue r = resolveUniqueResidue(target, compChains, seq);
                if (r != null && r.isAminoAcid() && !r.isSolvent()) {
                    out.add(r);
                }
            }
        }
        return out;
    }

    /**
     * Fixed drawSelection method with perfect highlight bar alignment and
     * comprehensive null safety for all potential NPE sources.
     */
    private void drawSelection(Graphics2D g2d, ResidueSequence sequence1, ResidueSequence sequence2,
            Color color1, Color color2, double spaceX, double spaceY) {

        // ========== DEFENSIVE: Validate structure ==========
        Structure structure = nmaController.getSelectedStructure();
        if (structure == null) {
            LOG.fine("drawSelection: No structure selected");
            return;
        }

        if (dataArea == null) {
            LOG.warning("DataArea is null in drawSelection!");
            return;
        }

        // ========== DEFENSIVE: Use getOrDefault to avoid NPE from autoboxing null ==========
        Boolean filterValue = nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure);
        boolean isFiltered = (filterValue != null) ? filterValue : false;

        if (!isFiltered) {
            // ========== DEFENSIVE: Check if chain list is available ==========
            List<String> chainIds = matrixChains(structure);
            if (chainIds == null || chainIds.isEmpty()) {
                LOG.fine("drawSelection: No computed chain list available for " + structure.getName()
                        + " - skipping selection drawing");
                return;
            }

            // ========== DEFENSIVE: Safely create chain list ==========
            List<Chain> testChainList;
            try {
                testChainList = new ArrayList<>(structure.getChains(new HashSet<>(chainIds)));
            } catch (Exception e) {
                LOG.warning("drawSelection: Failed to get chains for " + structure.getName()
                        + ": " + e.getMessage());
                return;
            }

            if (testChainList.isEmpty()) {
                LOG.fine("drawSelection: Chain list is empty for " + structure.getName()
                        + " - skipping selection drawing");
                return;
            }

            // ========== DEFENSIVE: Resolve residues with null checks ==========
            Residue residueSequence1Start = resolveUniqueResidue(structure, testChainList, sequence1.start);
            Residue residueSequence2Start = resolveUniqueResidue(structure, testChainList, sequence2.start);
            Residue residueSequence1End = resolveUniqueResidue(structure, testChainList, sequence1.end);
            Residue residueSequence2End = resolveUniqueResidue(structure, testChainList, sequence2.end);

            if ((residueSequence1Start == null && residueSequence1End == null)
                    || (residueSequence2Start == null && residueSequence2End == null)) {
                LOG.fine("drawSelection: Could not resolve residues for selection on " + structure.getName());
                return;
            }

            // ========== Get all residues with defensive null check ==========
            List<Residue> allResidues = new ArrayList<>();
            for (Chain chain : testChainList) {
                if (chain != null) {
                    allResidues.addAll(chain.getResidues().stream()
                            .filter(r -> NetworkNodes.isPolymerResidueWithCa(r))
                            .collect(Collectors.toList()));
                }
            }

            if (allResidues.isEmpty()) {
                LOG.fine("drawSelection: No residues found in chains for " + structure.getName());
                return;
            }

            // Find indices
            int index1Start = -1, index1End = -1, index2Start = -1, index2End = -1;
            for (int i = 0; i < allResidues.size(); i++) {
                Residue r = allResidues.get(i);
                if (r.equals(residueSequence1Start)) {
                    index1Start = i;
                }
                if (r.equals(residueSequence1End)) {
                    index1End = i;
                }
                if (r.equals(residueSequence2Start)) {
                    index2Start = i;
                }
                if (r.equals(residueSequence2End)) {
                    index2End = i;
                }
            }

            if (index1Start == -1 || index1End == -1 || index2Start == -1 || index2End == -1) {
                LOG.log(Level.WARNING, "Could not find residue indices for selection on {0}", structure.getName());
                return;
            }

            // ========== All validation passed - proceed with drawing ==========
            // Calculate positions with proper alignment
            double x1 = dataArea.getX() + (index1Start * spaceX);
            double x2 = dataArea.getX() + ((index1End + 1) * spaceX);
            double y1 = dataArea.getMaxY() - (index2Start * spaceY);
            double y2 = dataArea.getMaxY() - ((index2End + 1) * spaceY);

            double minX = Math.min(x1, x2);
            double maxX = Math.max(x1, x2);
            double minY = Math.min(y1, y2);
            double maxY = Math.max(y1, y2);

            // Draw selection rectangle
            g2d.setColor(color1.toColor());
            g2d.setStroke(new BasicStroke(1.0f));
            g2d.drawLine((int) minX, (int) minY, (int) maxX, (int) minY);
            g2d.drawLine((int) minX, (int) maxY, (int) maxX, (int) maxY);

            // X-axis highlight bar
            g2d.setStroke(new BasicStroke(2.0f));
            g2d.setColor(color1.toColor());
            int xAxisY = (int) lastXAxisY;

            g2d.drawLine((int) minX, xAxisY, (int) maxX, xAxisY);
            g2d.drawLine((int) minX, xAxisY - 3, (int) minX, xAxisY + 3);
            g2d.drawLine((int) maxX, xAxisY - 3, (int) maxX, xAxisY + 3);

            // Vertical lines of selection rectangle
            g2d.setColor(color2.toColor());
            g2d.setStroke(new BasicStroke(1.0f));
            g2d.drawLine((int) minX, (int) minY, (int) minX, (int) maxY);
            g2d.drawLine((int) maxX, (int) minY, (int) maxX, (int) maxY);

            // Y-axis highlight bar
            g2d.setStroke(new BasicStroke(2.0f));
            g2d.setColor(color2.toColor());
            int yAxisX = (int) lastYAxisX;

            g2d.drawLine(yAxisX, (int) minY, yAxisX, (int) maxY);
            g2d.drawLine(yAxisX - 3, (int) minY, yAxisX + 3, (int) minY);
            g2d.drawLine(yAxisX - 3, (int) maxY, yAxisX + 3, (int) maxY);

            g2d.setStroke(new BasicStroke(1.0f));
        }
        // Note: filtered mode selection drawing is handled by drawFilteredSelection()
    }

    /**
     * Optional: Add chain boundary lines to the data area itself
     */
    private void drawChainBoundariesInDataArea(Graphics2D g2d, Rectangle2D dataArea, List<Residue> residues) {
        if (allChainsFiltered.size() <= 1) {
            return; // No boundaries needed for single chain
        }

        g2d.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10.0f, new float[]{5.0f, 5.0f}, 0.0f));
        g2d.setColor(new java.awt.Color(150, 150, 150, 150));

        double spacePerResidue = dataArea.getWidth() / residues.size();

        int currentIndex = 0;
        for (int i = 0; i < allChainsFiltered.size() - 1; i++) {
            Chain chain = allChainsFiltered.get(i);
            int chainResidueCount = (int) residues.stream()
                    .filter(r -> r.getChain().equals(chain))
                    .count();
            currentIndex += chainResidueCount;

            double boundaryX = dataArea.getX() + currentIndex * spacePerResidue;
            double boundaryY = dataArea.getMaxY() - currentIndex * (dataArea.getHeight() / residues.size());

            // Vertical line
            g2d.drawLine((int) boundaryX, (int) dataArea.getY(),
                    (int) boundaryX, (int) dataArea.getMaxY());

            // Horizontal line
            g2d.drawLine((int) dataArea.getX(), (int) boundaryY,
                    (int) dataArea.getMaxX(), (int) boundaryY);
        }
    }

    // Add this method to CorrelationPlot to test coordinate alignment
    public void testCoordinateSystem(Graphics2D g2d) {
        if (dataArea == null || allResidues == null || allResidues.isEmpty()) {
            LOG.warning("Cannot test coordinate system - dataArea or residues not initialized");
            return;
        }

        LOG.info("=== COORDINATE SYSTEM TEST ===");
        LOG.info("DataArea: " + dataArea);
        LOG.info("Total residues: " + allResidues.size());

        // Calculate space per residue
        double spaceX = dataArea.getWidth() / allResidues.size();
        double spaceY = dataArea.getHeight() / allResidues.size();
        LOG.info("Space per residue: X=" + spaceX + ", Y=" + spaceY);

        // Test specific residue positions
        int[] testIndices = {0, 29, 49, allResidues.size() - 1}; // First, 30th, 50th, and last

        g2d.setFont(new Font("SansSerif", Font.BOLD, 10));

        for (int index : testIndices) {
            if (index >= allResidues.size()) {
                continue;
            }

            Residue res = allResidues.get(index);

            // Calculate pixel position for this residue
            double pixelX = dataArea.getX() + (index * spaceX);
            double pixelY = dataArea.getY() + dataArea.getHeight() - ((index + 1) * spaceY);

            // Draw marker
            g2d.setColor(java.awt.Color.RED);
            g2d.fillOval((int) pixelX - 3, (int) pixelY - 3, 6, 6);

            // Draw label
            String label = res.getIdentifier() + res.getSequenceNumber() + " [" + index + "]";
            g2d.drawString(label, (int) pixelX + 5, (int) pixelY - 5);

            LOG.info("Residue " + label + " at pixel (" + (int) pixelX + ", " + (int) pixelY + ")");
        }

        // Test axis value conversion
        NumberAxis axis = this.axis;
        if (axis != null) {
            // Test conversion at key points
            double[] testX = {dataArea.getX(), dataArea.getCenterX(), dataArea.getMaxX()};

            for (double x : testX) {
                double axisValue = axis.java2DToValue(x, dataArea, RectangleEdge.TOP);
                LOG.info("X=" + x + " -> axis value=" + axisValue);

                // Draw marker
                /*g2d.setColor(java.awt.Color.GREEN);
                g2d.drawLine((int) x, (int) dataArea.getY(), (int) x, (int) (dataArea.getY() + 10));
                g2d.drawString(String.format("%.1f", axisValue), (int) x - 10, (int) dataArea.getY() - 2);*/
            }
        }

        LOG.info("=== END COORDINATE SYSTEM TEST ===");
    }

    public void setSelectionShapeWithoutRedraw(AbstractSelectionShape selectionShape) {
        this.selectionShape = selectionShape;
        // DON'T call fireChangeEvent() here
    }

    /**
     * Handles rendering errors in a scientifically appropriate manner without
     * attempting to display partial or synthetic data.
     */
    private void handleRenderingError(Structure structure, Graphics2D g2d, Rectangle2D area) {
        LOG.warning("Rendering error occurred for structure: " + structure.getName());

        // Get the rendering state
        StructureRenderingState state = renderingManager.getState(structure);

        // Reset the error state
        state.setStatus(StructureRenderingState.RenderingStatus.IDLE);

        try {
            // Clear the visualization area completely
            g2d.setColor(Color.WHITE.toColor());
            g2d.fill(area);

            // Display a scientifically appropriate error message
            g2d.setColor(Color.BLACK.toColor());
            g2d.setFont(new Font("Arial", Font.BOLD, 14));

            String[] message = {
                "Error: Correlation matrix rendering failed for " + structure.getName(),
                "The visualization cannot be displayed due to computational errors.",
                "Please verify your correlation data and parameters.",
                "You may need to recompute the correlation matrix for this structure."
            };

            int lineHeight = g2d.getFontMetrics().getHeight();
            int startY = (int) (area.getY() + area.getHeight() / 3);

            for (int i = 0; i < message.length; i++) {
                int msgWidth = g2d.getFontMetrics().stringWidth(message[i]);
                g2d.drawString(message[i],
                        (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                        startY + i * lineHeight);
            }

            // Log detailed diagnostic information
            LOG.severe("Diagnostic information for failed rendering of " + structure.getName() + ":");
            Runtime runtime = Runtime.getRuntime();
            LOG.severe(String.format("Memory: %d MB max, %d MB used",
                    runtime.maxMemory() / (1024 * 1024),
                    (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)));
            LOG.severe("Dataset size: " + (dataset != null ? dataset.size() + " items" : "null"));

            // Invalidate any potentially corrupted cached data
            nmaController.getIsCorrelationResetMapByStruct().put(structure, true);

        } catch (Exception e) {
            LOG.severe("Error handling also failed: " + e.getMessage());
        }
    }

    /**
     * Checks if a structure has a newly completed buffer available when
     * switching to it. This ensures we show the correct visualization state
     * after background renders complete.
     */
    private void checkForCompletedBackgroundRenders(Structure structure) {
        StructureRenderingState state = renderingManager.getState(structure);
        if (state != null && state.hasCompletedBuffer()) {
            //LOG.info("Found completed background render for structure: " + structure.getName());
            // Force a redraw to show the completed buffer
            fireChangeEvent();
        }
    }

    private Set<ResidueSequence> getSequences(Set<Residue> residues) {
        List<Residue> orderedResidues = new ArrayList<>(residues);
        Collections.sort(orderedResidues, new Comparator<Residue>() {
            @Override
            public int compare(Residue o1, Residue o2) {
                // Change to int for the method
                return Integer.compare(resolveResidueSequence(o1), resolveResidueSequence(o2));
            }
        });

        int i = 0;
        Set<ResidueSequence> sequences = new HashSet<>();
        if (!orderedResidues.isEmpty() && orderedResidues.stream().allMatch(res -> res.isAminoAcid())) {
            while (i < orderedResidues.size() && (!orderedResidues.get(i).isAminoAcid() || orderedResidues.get(i).isSolvent())) {
                i++;
            }

            int startSeq = resolveResidueSequence(orderedResidues.get(i));
            int currentSeq = resolveResidueSequence(orderedResidues.get(i));

            for (i = i + 1; i < orderedResidues.size(); i++) {
                if (orderedResidues.get(i).isAminoAcid() && !orderedResidues.get(i).isSolvent()) {

                    int prevSeq = resolveResidueSequence(orderedResidues.get(i - 1));
                    currentSeq = resolveResidueSequence(orderedResidues.get(i));
                    if (currentSeq - prevSeq != 1) {
                        sequences.add(new ResidueSequence(startSeq, prevSeq));
                        startSeq = currentSeq;
                    }
                }
            }
            sequences.add(new ResidueSequence(startSeq, currentSeq));
        }
        return sequences;
    }

    /**
     * Draws selection rectangles for all active selections. This method works
     * for both buffered and filtered views.
     */
    private void drawSelections(Graphics2D g2d, Rectangle2D area, Structure structure) {
        if (structure == null || dataArea == null) {
            LOG.warning("Cannot draw selections: structure or dataArea is null");
            return;
        }

        ColoringStrategy uniform = scc.getColoringStrategy(
                SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                SelectionUniformColoringStrategy.NAME);

        boolean isFiltered = nmaController.getIsCorrelationMatrixFilteredMapByStruct()
                .getOrDefault(structure, false);

        // Compute per-residue pixel span for the current matrix
        double spaceX = 0.0;
        double spaceY = 0.0;
        if (!isFiltered) {
            List<Residue> residuesAll = new ArrayList<>();
            List<String> chainLetters = matrixChains(structure);
            if (chainLetters == null) {
                chainLetters = Collections.emptyList();
            }
            for (String c : chainLetters) {
                Chain ch = structure.getChain(c);
                if (ch != null) {
                    for (Residue r : ch.getResidues()) {
                        if (NetworkNodes.isPolymerResidueWithCa(r)) {
                            residuesAll.add(r);
                        }
                    }
                }
            }
            if (!residuesAll.isEmpty()) {
                spaceX = dataArea.getWidth() / residuesAll.size();
                spaceY = dataArea.getHeight() / residuesAll.size();
            }
        } else {
            LinkedHashSet<Residue> filtered = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);
            if (filtered != null && !filtered.isEmpty()) {
                int n = filtered.size();
                spaceX = dataArea.getWidth() / n;
                spaceY = dataArea.getHeight() / n;
            }
        }

        g2d.setStroke(new BasicStroke(4f));

        // Collect all active selections and their colors
        List<GlobalSelection> activeSelections = new ArrayList<>(sc.getActiveSelections());
        Map<GlobalSelection, Color> selectionColors = new HashMap<>();
        Map<GlobalSelection, Set<ResidueSequence>> selectionSequences = new HashMap<>();

        // First pass: collect all sequences and colors for each selection
        for (GlobalSelection sel : activeSelections) {
            if (sel == null || sel.isEmpty()) {
                continue;
            }

            Set<Residue> rset = getStructureResidues(sel, structure);
            if (rset.isEmpty()) {
                continue;
            }

            ColorProfile profile = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, sel);
            Color color = uniform.getColor(sel.getId(), profile);
            selectionColors.put(sel, color);

            Set<ResidueSequence> sequences = isFiltered ? getSequencesFiltered(rset) : getSequences(rset);
            selectionSequences.put(sel, sequences);
        }

        // Handle multiple active selections with combined coloring
        if (activeSelections.size() > 1) {
            // Draw combined rectangles with multi-colored edges
            drawCombinedSelectionsWithMultiColoredEdges(g2d, selectionSequences, selectionColors, spaceX, spaceY, isFiltered);
        } else if (activeSelections.size() == 1) {
            // Single selection - use existing logic
            GlobalSelection sel = activeSelections.get(0);
            Set<ResidueSequence> sequences = selectionSequences.get(sel);
            Color color = selectionColors.get(sel);

            if (sequences != null && color != null) {
                if (sequences.size() == 1) {
                    // Single continuous sequence - render diagonal
                    for (ResidueSequence seq : sequences) {
                        if (!isFiltered) {
                            drawSelection(g2d, seq, seq, color, color, spaceX, spaceY);
                        } else {
                            drawFilteredSelection(g2d, seq, seq);
                        }
                    }
                } else if (sequences.size() > 1) {
                    // Multiple sequences - render cross-correlations only
                    for (ResidueSequence a : sequences) {
                        for (ResidueSequence b : sequences) {
                            if (!a.equals(b)) {
                                if (!isFiltered) {
                                    drawSelection(g2d, a, b, color, color, spaceX, spaceY);
                                } else {
                                    drawFilteredSelection(g2d, a, b);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Method for drawing combined selections with multi-colored edges
    private void drawCombinedSelectionsWithMultiColoredEdges(Graphics2D g2d,
            Map<GlobalSelection, Set<ResidueSequence>> selectionSequences,
            Map<GlobalSelection, Color> selectionColors,
            double spaceX, double spaceY, boolean isFiltered) {

        Structure structure = nmaController.getSelectedStructure();
        if (structure == null) {
            return;
        }

        // Process each pair of selections
        for (GlobalSelection sel1 : selectionSequences.keySet()) {
            Color color1 = selectionColors.get(sel1);
            Set<ResidueSequence> seqs1 = selectionSequences.get(sel1);

            for (GlobalSelection sel2 : selectionSequences.keySet()) {
                Color color2 = selectionColors.get(sel2);
                Set<ResidueSequence> seqs2 = selectionSequences.get(sel2);

                // Draw rectangles for all combinations, using appropriate edge colors
                for (ResidueSequence seq1 : seqs1) {
                    for (ResidueSequence seq2 : seqs2) {
                        // Skip self-correlation on diagonal unless it's the only thing
                        if (sel1 == sel2 && seq1.equals(seq2) && seqs1.size() > 1) {
                            continue;
                        }

                        if (!isFiltered) {
                            // Draw with multi-colored edges:
                            // - Horizontal edges (top/bottom) use color from first selection
                            // - Vertical edges (left/right) use color from second selection
                            drawSelectionWithColors(g2d, seq1, seq2, color1, color2, spaceX, spaceY);
                        } else {
                            drawFilteredSelectionWithColors(g2d, seq1, seq2, color1, color2);
                        }
                    }
                }
            }
        }
    }

    // Update the drawSelection method to handle colored edges properly
    private void drawSelectionWithColors(Graphics2D g2d, ResidueSequence sequence1, ResidueSequence sequence2,
            Color color1, Color color2, double spaceX, double spaceY) {

        Structure structure = nmaController.getSelectedStructure();
        if (structure == null || dataArea == null) {
            LOG.fine("drawSelectionWithColors: structure or dataArea is null");
            return;
        }

        // ========== DEFENSIVE: Check if chain list is available ==========
        List<String> chainIds = matrixChains(structure);
        if (chainIds == null || chainIds.isEmpty()) {
            LOG.fine("drawSelectionWithColors: No computed chain list available for " + structure.getName());
            return;
        }

        List<Chain> testChainList;
        try {
            testChainList = new ArrayList<>(structure.getChains(new HashSet<>(chainIds)));
        } catch (Exception e) {
            LOG.warning("drawSelectionWithColors: Failed to get chains: " + e.getMessage());
            return;
        }

        if (testChainList.isEmpty()) {
            LOG.fine("drawSelectionWithColors: Chain list is empty for " + structure.getName());
            return;
        }

        // ========== Rest of method with defensive residue resolution ==========
        Residue residueSequence1Start = resolveUniqueResidue(structure, testChainList, sequence1.start);
        Residue residueSequence2Start = resolveUniqueResidue(structure, testChainList, sequence2.start);
        Residue residueSequence1End = resolveUniqueResidue(structure, testChainList, sequence1.end);
        Residue residueSequence2End = resolveUniqueResidue(structure, testChainList, sequence2.end);

        if ((residueSequence1Start == null && residueSequence1End == null)
                || (residueSequence2Start == null && residueSequence2End == null)) {
            LOG.fine("drawSelectionWithColors: Could not resolve residues");
            return;
        }

        // Get all residues for index calculation
        List<Residue> allResidues = new ArrayList<>();
        for (Chain chain : testChainList) {
            allResidues.addAll(chain.getResidues().stream()
                    .filter(r -> NetworkNodes.isPolymerResidueWithCa(r))
                    .collect(Collectors.toList()));
        }

        // Find indices
        int index1Start = -1, index1End = -1, index2Start = -1, index2End = -1;
        for (int i = 0; i < allResidues.size(); i++) {
            Residue r = allResidues.get(i);
            if (r.equals(residueSequence1Start)) {
                index1Start = i;
            }
            if (r.equals(residueSequence1End)) {
                index1End = i;
            }
            if (r.equals(residueSequence2Start)) {
                index2Start = i;
            }
            if (r.equals(residueSequence2End)) {
                index2End = i;
            }
        }

        if (index1Start == -1 || index1End == -1 || index2Start == -1 || index2End == -1) {
            return;
        }

        // Calculate positions
        double x1 = dataArea.getX() + (index1Start * spaceX);
        double x2 = dataArea.getX() + ((index1End + 1) * spaceX);
        double y1 = dataArea.getMaxY() - (index2Start * spaceY);
        double y2 = dataArea.getMaxY() - ((index2End + 1) * spaceY);

        double minX = Math.min(x1, x2);
        double maxX = Math.max(x1, x2);
        double minY = Math.min(y1, y2);
        double maxY = Math.max(y1, y2);

        // Draw horizontal edges with color1
        g2d.setStroke(new BasicStroke(1.0f));
        g2d.setColor(color1.toColor());
        g2d.drawLine((int) minX, (int) minY, (int) maxX, (int) minY); // Bottom edge
        g2d.drawLine((int) minX, (int) maxY, (int) maxX, (int) maxY); // Top edge

        // Draw X-axis highlight with color1
        g2d.setStroke(new BasicStroke(2.0f));
        int xAxisY = (int) lastXAxisY;
        if (xAxisY > 0) {
            g2d.drawLine((int) minX, xAxisY, (int) maxX, xAxisY);
            g2d.drawLine((int) minX, xAxisY - 3, (int) minX, xAxisY + 3);
            g2d.drawLine((int) maxX, xAxisY - 3, (int) maxX, xAxisY + 3);
        }

        // Draw vertical edges with color2
        g2d.setStroke(new BasicStroke(1.0f));
        g2d.setColor(color2.toColor());
        g2d.drawLine((int) minX, (int) minY, (int) minX, (int) maxY); // Left edge
        g2d.drawLine((int) maxX, (int) minY, (int) maxX, (int) maxY); // Right edge

        // Draw Y-axis highlight with color2
        g2d.setStroke(new BasicStroke(2.0f)); // the axis mark keeps its 2 px after the 1 px edges
        int yAxisX = (int) lastYAxisX;
        if (yAxisX > 0) {
            g2d.drawLine(yAxisX, (int) minY, yAxisX, (int) maxY);
            g2d.drawLine(yAxisX - 3, (int) minY, yAxisX + 3, (int) minY);
            g2d.drawLine(yAxisX - 3, (int) maxY, yAxisX + 3, (int) maxY);
        }
    }

    // Add colored version for filtered selection
    private void drawFilteredSelectionWithColors(Graphics2D g2d, ResidueSequence sequence1,
            ResidueSequence sequence2, Color color1, Color color2) {
        Structure structure = nmaController.getSelectedStructure();

        if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
            return;
        }

        List<Residue> filteredResiduesFiltered = getFilteredResiduesFiltered(structure);

        int startResidueSequence1 = sequence1.start;
        int endResidueSequence1 = sequence1.end;
        int startResidueSequence2 = sequence2.start;
        int endResidueSequence2 = sequence2.end;

        if ((startResidueSequence1 == -1 && endResidueSequence1 == -1)
                || (startResidueSequence2 == -1 && endResidueSequence2 == -1)) {
            return;
        }

        double scaleX = dataArea.getWidth() / filteredResiduesFiltered.size();
        double scaleY = dataArea.getHeight() / filteredResiduesFiltered.size();

        int x1 = (int) (dataArea.getMinX() + (startResidueSequence1 * scaleX));
        int x2 = (int) (dataArea.getMinX() + ((endResidueSequence1 + 1) * scaleX));
        int y1 = (int) (dataArea.getMaxY() - (startResidueSequence2 * scaleY));
        int y2 = (int) (dataArea.getMaxY() - ((endResidueSequence2 + 1) * scaleY));

        int minX = Math.min(x1, x2);
        int minY = Math.min(y1, y2);
        int maxX = Math.max(x1, x2);
        int maxY = Math.max(y1, y2);

        // Draw horizontal edges with color1
        g2d.setColor(color1.toColor());
        g2d.drawLine(minX, minY, maxX, minY);
        g2d.drawLine(minX, maxY, maxX, maxY);

        // Draw vertical edges with color2
        g2d.setColor(color2.toColor());
        g2d.drawLine(minX, minY, minX, maxY);
        g2d.drawLine(maxX, minY, maxX, maxY);
    }

    /**
     * Gets the filtered residues list with comprehensive chain-aware
     * validation.
     *
     * This method implements Layer 2 (Recovery) of the defensive architecture:
     * - Validates cache against current chains - Rebuilds from selection on
     * cache miss or staleness - Applies final filtering for amino acids and
     * chain membership
     *
     * @param structure The structure to get filtered residues for
     * @return List of valid filtered residues for display
     */
    public List<Residue> getFilteredResiduesFiltered(Structure structure) {
        if (structure == null) {
            LOG.warning("Cannot get filtered residues - structure is null");
            return Collections.emptyList();
        }

        // FIX: Null-guard the map itself before calling .get()
        Map<Structure, LinkedHashSet<Residue>> filterResiduesMap
                = nmaController.getFilteredResiduesCorrMatrixByStructMap();
        if (filterResiduesMap == null) {
            LOG.warning("Filter residues map is null - returning empty list");
            return Collections.emptyList();
        }

        LinkedHashSet<Residue> filteredResidues = filterResiduesMap.get(structure);

        // Get currently computed chains for validation
        List<String> computedChains = matrixChains(structure);

        if (computedChains == null || computedChains.isEmpty()) {
            // FIX: Downgrade from SEVERE to WARNING — this is an expected transient
            // state during recomputation, not a system error.
            LOG.warning("No computed chains found for " + structure.getName()
                    + " - cannot validate filter cache (likely mid-recomputation)");
            return Collections.emptyList();
        }

        // ========== LAYER 2: CACHE VALIDATION & RECOVERY ==========
        if (filteredResidues != null) {
            // Cache exists - validate it matches current chains
            boolean cacheValid = true;
            int invalidCount = 0;
            List<String> invalidChains = new ArrayList<>();

            for (Residue r : filteredResidues) {
                if (r == null) {
                    continue;
                }

                String residueChain = r.getChain().getIdentifier();
                if (!computedChains.contains(residueChain)) {
                    cacheValid = false;
                    invalidCount++;
                    if (!invalidChains.contains(residueChain)) {
                        invalidChains.add(residueChain);
                    }
                }
            }

            if (!cacheValid) {
                LOG.warning("Cached filter residues are stale (" + invalidCount
                        + " residues from chains: " + invalidChains + "). "
                        + "Current computed chains: " + computedChains + " - rebuilding from selection");
                filteredResidues = null;  // Force rebuild
            } else {
                LOG.info("Filter cache validated for " + structure.getName()
                        + " with chains: " + computedChains
                        + " (" + filteredResidues.size() + " residues)");
            }
        }

        // ========== Cache Miss or Validation Failed - Rebuild ==========
        if (filteredResidues == null) {
            LOG.info("Filter state cache is null for " + structure.getName()
                    + " (likely after recomputation) - rebuilding from current selection");

            filteredResidues = rebuildFilteredResiduesFromSelection(structure);

            if (filteredResidues == null || filteredResidues.isEmpty()) {
                LOG.warning("No valid residues available for filtering " + structure.getName());
                return Collections.emptyList();  // Graceful degradation
            }
        }

        // ========== Apply Final Filtering ==========
        // Filter to: nodes of the computed chains
        List<Residue> filteredResiduesFiltered = filteredResidues.stream()
                .filter(r -> NetworkNodes.isNode(r, computedChains))
                .collect(Collectors.toList());

        LOG.info("Returning " + filteredResiduesFiltered.size() + " filtered residues for display "
                + "(chains: " + computedChains + ")");

        return filteredResiduesFiltered;
    }

    /**
     * Rebuilds the filter residue cache from current active selections with
     * chain-aware filtering.
     *
     * This is called when: 1. Cache is null (cleared after NMA recomputation)
     * 2. Cache is stale (residues from wrong chains)
     *
     * CRITICAL: Only includes residues from currently computed chains.
     *
     * @param structure The structure to rebuild filter state for
     * @return Set of valid residues from current selection, or null if no
     * selection
     */
    private LinkedHashSet<Residue> rebuildFilteredResiduesFromSelection(Structure structure) {
        if (structure == null) {
            LOG.warning("Cannot rebuild filter state - structure is null");
            return null;
        }

        SelectionController sc = SelectionController.getDefault();

        if (sc.getActiveSelectionCount() == 0) {
            LOG.warning("No active selection to rebuild filter state for " + structure.getName());
            return null;
        }

        // ========== CRITICAL: Get currently computed chains ==========
        List<String> computedChains = matrixChains(structure);

        if (computedChains == null || computedChains.isEmpty()) {
            LOG.severe("No computed chains found for " + structure.getName()
                    + " - cannot rebuild filter state");
            return null;
        }

        LOG.info("Rebuilding filter state for " + structure.getName()
                + " with computed chains: " + computedChains);

        // Collect residues from all active selections
        LinkedHashSet<Residue> candidateResidues = new LinkedHashSet<>();

        for (GlobalSelection selection : sc.getActiveSelections()) {
            // Use existing structure-aware method to get residues
            Set<Residue> structureResidues = getStructureResidues(selection, structure);
            candidateResidues.addAll(structureResidues);
        }

        LOG.info("Found " + candidateResidues.size() + " candidate residues from active selections");

        // ========== CRITICAL: Chain-Aware Filtering ==========
        // Only keep residues that belong to currently computed chains
        LinkedHashSet<Residue> validResidues = new LinkedHashSet<>();
        int skippedCount = 0;
        Map<String, Integer> chainCounts = new HashMap<>();

        for (Residue r : candidateResidues) {
            if (r == null) {
                continue;
            }

            String residueChain = r.getChain().getIdentifier();

            // Check if residue's chain is in computed chains
            if (computedChains.contains(residueChain)) {
                validResidues.add(r);
                chainCounts.put(residueChain, chainCounts.getOrDefault(residueChain, 0) + 1);
            } else {
                skippedCount++;
            }
        }

        // Detailed logging about chain filtering results
        if (skippedCount > 0) {
            LOG.warning("Filtered out " + skippedCount + " residues from chains not in correlation data. "
                    + "Valid residues: " + validResidues.size()
                    + " (from chains: " + chainCounts.keySet() + ")");
        }

        // Log per-chain breakdown
        for (Map.Entry<String, Integer> entry : chainCounts.entrySet()) {
            LOG.info("Chain " + entry.getKey() + ": " + entry.getValue() + " residues");
        }

        // ========== Handle Edge Cases ==========
        if (validResidues.isEmpty() && !candidateResidues.isEmpty()) {
            // Selection exists but no residues match computed chains
            LOG.warning("Selection contains " + candidateResidues.size()
                    + " residues, but none match computed chains: " + computedChains);

            // This will cause filter to fail gracefully with user feedback
            return new LinkedHashSet<>();  // Empty but not null
        }

        if (!validResidues.isEmpty()) {
            // Update cache for future use
            nmaController.setFilteredResiduesCorrMatrixByStructMap(structure, validResidues);

            LOG.info("Successfully rebuilt filter state with " + validResidues.size()
                    + " residues from chains: " + computedChains);
        } else {
            LOG.info("No valid residues found in selection for computed chains: " + computedChains);
        }

        return validResidues;
    }

    public void drawFilteredSelection(Graphics2D g2d, ResidueSequence sequence1, ResidueSequence sequence2) {
        Structure structure = nmaController.getSelectedStructure();

        // FIX: Use Boolean.TRUE.equals() to safely handle null map entries.
        // After NMA recomputation, the filter state map may not contain an entry
        // for this structure, causing .get() to return null. Auto-unboxing null
        // Boolean to boolean throws NPE during the paint cycle.
        Map<Structure, Boolean> filterMap = nmaController.getIsCorrelationMatrixFilteredMapByStruct();
        if (filterMap == null || !Boolean.TRUE.equals(filterMap.get(structure))) {
            return;
        }

        List<Residue> filteredResiduesFiltered = getFilteredResiduesFiltered(structure);

        // FIX: Guard against empty/null filtered residues to prevent
        // IndexOutOfBoundsException or division by zero in scale calculations
        if (filteredResiduesFiltered == null || filteredResiduesFiltered.isEmpty()) {
            return;
        }

        int startResidueSequence1 = sequence1.start;
        int endResidueSequence1 = sequence1.end;
        int startResidueSequence2 = sequence2.start;
        int endResidueSequence2 = sequence2.end;

        if ((startResidueSequence1 == -1 && endResidueSequence1 == -1)
                || (startResidueSequence2 == -1 && endResidueSequence2 == -1)) {
            return;
        }

        // Renders the precomputed matrix.
        double scaleX = dataArea.getWidth() / filteredResiduesFiltered.size();
        double scaleY = dataArea.getHeight() / filteredResiduesFiltered.size();

        int x1 = (int) ((dataArea.getMinX() + (startResidueSequence1) * scaleX));
        int x2 = (int) ((dataArea.getMinX() + (endResidueSequence1 + 1) * scaleX));
        int y1 = (int) ((dataArea.getMaxY() - (startResidueSequence2) * scaleY));
        int y2 = (int) ((dataArea.getMaxY() - (endResidueSequence2 + 1) * scaleY));

        int minX = Math.min(x1, x2);
        int minY = Math.min(y1, y2);
        int maxX = Math.max(x1, x2);
        int maxY = Math.max(y1, y2);

        // Draw the selection rectangle
        g2d.setColor(java.awt.Color.BLACK);
        g2d.setStroke(new BasicStroke(2.0f));
        g2d.drawLine(minX, minY, maxX, minY);
        g2d.drawLine(minX, maxY, maxX, maxY);
        g2d.drawLine(minX, minY, minX, maxY);
        g2d.drawLine(maxX, minY, maxX, maxY);

        // Get the residues for labeling
        Residue xStartResidue = filteredResiduesFiltered.get(startResidueSequence1);
        Residue xEndResidue = filteredResiduesFiltered.get(endResidueSequence1);
        Residue yStartResidue = filteredResiduesFiltered.get(startResidueSequence2);
        Residue yEndResidue = filteredResiduesFiltered.get(endResidueSequence2);

        // Format the residue range strings
        String xAxisRange = formatResidueRange(xStartResidue, xEndResidue);
        String yAxisRange = formatResidueRange(yStartResidue, yEndResidue);

        // Setup font for labels
        g2d.setColor(java.awt.Color.BLACK);
        g2d.setFont(new Font("SansSerif", Font.BOLD, 14));
        FontMetrics fm = g2d.getFontMetrics();

        // Check if this is a diagonal or off-diagonal selection
        boolean isDiagonal = (sequence1.equals(sequence2));

        if (isDiagonal) {
            // For diagonal selections, show simple corner labels (unchanged)
            String startLabel = xStartResidue.getIdentifier() + " " + xStartResidue.getSequenceNumber();
            String endLabel = xEndResidue.getIdentifier() + " " + xEndResidue.getSequenceNumber();

            // Bottom-left label
            g2d.drawString(startLabel, minX + 5, maxY - 5);

            // Top-right label
            int endLabelWidth = fm.stringWidth(endLabel);
            g2d.drawString(endLabel, maxX - endLabelWidth - 5, minY + fm.getHeight());
        } else {
            // For off-diagonal selections, position labels to avoid overlap

            // Calculate dimensions to determine if selection is "thin"
            int selectionWidth = maxX - minX;
            int selectionHeight = maxY - minY;

            // Prepare labels
            String xLabel = "X: " + xAxisRange;
            String yLabel = "Y: " + yAxisRange;
            int xLabelWidth = fm.stringWidth(xLabel);
            int yLabelWidth = fm.stringWidth(yLabel);
            int labelHeight = fm.getHeight();

            // Determine if labels would overlap
            boolean labelsFitHorizontally = selectionWidth > xLabelWidth + 20;
            boolean labelsFitVertically = selectionHeight > yLabelWidth + 20;

            // Draw X-axis label BELOW the rectangle (outside)
            int xLabelX, xLabelY;
            if (labelsFitHorizontally) {
                // Center the label horizontally
                xLabelX = minX + (selectionWidth - xLabelWidth) / 2;
            } else {
                // Position at the right edge if too narrow
                xLabelX = maxX + 5;
            }
            xLabelY = maxY + labelHeight + 3; // Below the rectangle

            // Draw background for X label
            g2d.setColor(new java.awt.Color(255, 255, 255, 200));
            g2d.fillRect(xLabelX - 2, xLabelY - labelHeight + 2, xLabelWidth + 4, labelHeight + 2);

            g2d.setColor(java.awt.Color.BLACK);
            g2d.drawString(xLabel, xLabelX, xLabelY);

            // Draw Y-axis label to the LEFT of the rectangle (outside)
            int yLabelX, yLabelY;

            if (labelsFitVertically) {
                // Center the label vertically
                yLabelX = minX - yLabelWidth - 10; // Further left to avoid overlap
                yLabelY = minY + (selectionHeight + yLabelWidth) / 2;
            } else {
                // Position above the rectangle if too thin
                yLabelX = minX - yLabelWidth - 10;
                yLabelY = minY - 5;
            }

            // Save current transform
            AffineTransform savedTransform = g2d.getTransform();

            // For vertical label positioning
            if (labelsFitVertically) {
                // Draw rotated Y label on the left
                g2d.translate(yLabelX + yLabelWidth, yLabelY);
                g2d.rotate(-Math.PI / 2);

                g2d.setColor(new java.awt.Color(255, 255, 255, 200));
                g2d.fillRect(-2, -labelHeight + 2, yLabelWidth + 4, labelHeight + 2);

                g2d.setColor(java.awt.Color.BLACK);
                g2d.drawString(yLabel, 0, 0);
            } else {
                // Draw horizontal Y label above if selection is too thin
                g2d.setColor(new java.awt.Color(255, 255, 255, 200));
                g2d.fillRect(minX - 2, yLabelY - labelHeight + 2, yLabelWidth + 4, labelHeight + 2);

                g2d.setColor(java.awt.Color.BLACK);
                g2d.drawString(yLabel, minX, yLabelY);
            }

            // Restore transform
            g2d.setTransform(savedTransform);
        }
    }

    // Helper method to format residue ranges:
    private String formatResidueRange(Residue start, Residue end) {
        if (start.equals(end)) {
            return start.getIdentifier() + " " + start.getSequenceNumber();
        } else {
            // For ranges, show compact format
            if (start.getIdentifier().equals(end.getIdentifier())) {
                // Same residue type
                return start.getIdentifier() + " " + start.getSequenceNumber() + "-" + end.getSequenceNumber();
            } else {
                // Different residue types
                return start.getIdentifier() + " " + start.getSequenceNumber() + " - "
                        + end.getIdentifier() + " " + end.getSequenceNumber();
            }
        }
    }

    private int resolveFilteredResidueSequence(Residue residue) {
        Structure structure = residue.getStructure();
        LinkedHashSet<Residue> filteredResidues = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);

        List<Residue> residuesList = new ArrayList<>(filteredResidues);
        int index = residuesList.indexOf(residue);
        return index;
    }

    private Optional<Residue> mapFilteredResidueToResidue(int residueSeq) {
        Structure structure = nmaController.getSelectedStructure();
        LinkedHashSet<Residue> filteredResidues = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);
        List<Residue> residuesList = new ArrayList<>(filteredResidues);

        List<Chain> testChainList = new ArrayList<>(structure.getChains(new HashSet(matrixChains(structure))));
        Residue selRes = resolveUniqueResidue(structure, testChainList, residueSeq);

        // If selRes is not in the filtered list, return empty
        if (!residuesList.contains(selRes)) {
            return Optional.empty();
        } else {
            return Optional.of(selRes);
        }
    }

    private Set<ResidueSequence> getSequencesFiltered(Set<Residue> selection) {
        Structure structure = nmaController.getSelectedStructure();
        LinkedHashSet<Residue> filteredResidues = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);
        Set<ResidueSequence> sequences = new HashSet<>();
        if (filteredResidues != null) {
            List<Residue> residuesList = filteredResidues.stream()
                    .filter(r -> NetworkNodes.isNode(r, matrixChains(structure)))
                    .collect(Collectors.toList());

            // Ordered selection residues list
            List<Residue> orderedSelection = new ArrayList<>(selection);

            Collections.sort(orderedSelection, (Residue o1, Residue o2)
                    -> Integer.compare(resolveResidueSequence(o1), resolveResidueSequence(o2))
            );

            // Filter residue onnly for computed chain?
            List<Residue> orderedSelectionFiltered = orderedSelection.stream().filter(r -> r.isBase20AminoAcid() && !r.isSolvent() && !r.isLigand()
                    && matrixChains(structure).contains(r.getChain().getIdentifier())
            )
                    .collect(Collectors.toList());

            Residue startRes = null, endRes = null;

            for (Residue selRes : orderedSelectionFiltered) {
                int selIndex = residuesList.indexOf(selRes);
                if (selIndex != -1) {
                    if (startRes == null) {
                        startRes = selRes;
                    } else {
                        int prevIndex = residuesList.indexOf(endRes);
                        if (selIndex - prevIndex > 1) {
                            // Gap detected, store the previous sequence and start a new one
                            int start = residuesList.indexOf(startRes);
                            int end = prevIndex;
                            sequences.add(new ResidueSequence(start, end));
                            startRes = selRes;
                        }
                    }
                    endRes = selRes;
                }
            }

            // Add the last sequence if there is any
            if (startRes != null && endRes != null) {
                int start = residuesList.indexOf(startRes);
                int end = residuesList.indexOf(endRes);
                sequences.add(new ResidueSequence(start, end));
            }
        }

        return sequences;
    }

    /**
     * The chains of the structure's matrix: those of the matrix drawn to its end (as its axes name them), else the
     * modes' computed-for list. A chain set taken back after the matrix was drawn leaves its indices on its own chains.
     */
    static List<String> matrixChains(Structure structure) {
        List<String> shown = nmaController.getShownCorrelationChains(structure);
        return shown != null && !shown.isEmpty() ? shown : nmaController.getTempComputedForChainListByStruct(structure);
    }

    /** Each chain's first and last index (its first and last amino acid's id plus one), as the controller's map holds them. */
    private static Map<Chain, List<Integer>> indexRanges(Collection<Chain> chains) {
        Map<Chain, List<Integer>> ranges = new HashMap<>();
        for (Chain ch : chains) {
            List<Residue> resList = ch.getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent())
                    .collect(Collectors.toList());
            if (!resList.isEmpty()) {
                ranges.put(ch, java.util.Arrays.asList(resList.get(0).getId() + 1, resList.get(resList.size() - 1).getId() + 1));
            }
        }
        return ranges;
    }

    public int resolveResidueSequence(Residue residue) {
        Structure s = residue.getStructure();
        int offset = 0;
        List<String> tempCompForChain = matrixChains(s);
        if (tempCompForChain != null && tempCompForChain.size() > 1) {
            for (Chain otherChain : s.getChains()) {
                if (residue.getChain() != otherChain) {
                    offset += otherChain.getAminoAcidResidues().size();
                } else {
                    return offset + residue.getSequenceNumber() - residue.getChain().getAminoAcidResidues().get(0).getSequenceNumber() + 1;
                }
            }
        } else {
            return residue.getSequenceNumber() - residue.getChain().getAminoAcidResidues().get(0).getSequenceNumber() + 1;
        }
        throw new IllegalArgumentException("The chain was not found in the structure for given residue.");
    }

    public static Residue resolveResidue(List<Chain> compForChainList, int i) {

        List<Residue> res = new ArrayList<>();
        for (Chain chain : compForChainList) {
            for (Residue r : chain.getResidues()) {
                if (r.isAminoAcid() && r.isBase20AminoAcid() && !r.isSolvent()) {
                    res.add(r);
                }
            }
        }
        Residue r = res.get(i - 1);

        return r;
    }

    public static List<Residue> resolveUniqueResiduesFromChainList(Set<Structure> structList, int i) {
        List<Residue> residues = new ArrayList<>();

        for (Structure structure : structList) {
            String chIndex = null;
            Residue r = null;

            List<String> ids = matrixChains(structure);
            for (Map.Entry ent : indexRanges(ids == null ? Collections.<Chain>emptyList()
                    : structure.getChains(new HashSet<>(ids))).entrySet()) {
                List<Integer> listInt = (List<Integer>) ent.getValue();
                if ((listInt.get(0) <= i) && (i <= listInt.get(1))) {
                    Chain ch = (Chain) ent.getKey();
                    chIndex = ch.getIdentifier();
                }
            }

            if (chIndex != null) {
                try {
                    List<Residue> resList = structure.getChain(chIndex).getAminoAcidResidues();
                    r = structure.findResidue(chIndex + ":" + String.valueOf(i + resList.get(0).getSequenceNumber() - 1));
                    residues.add(r);
                } catch (java.lang.NumberFormatException e) {
                    log.error("Finding unique Residue from Correlation chart failed", e);
                    continue;
                }
            }

        }

        if (residues.isEmpty()) {
            return null;
        }

        return residues;
    }

    public static Residue resolveUniqueResidue(Structure structure, List<Chain> compForChainList, int i) {
        // ========== DEFENSIVE: Validate inputs ==========
        if (structure == null || compForChainList == null || compForChainList.isEmpty()) {
            LOG.fine("resolveUniqueResidue: Invalid inputs - structure=" + structure
                    + ", chainListSize=" + (compForChainList != null ? compForChainList.size() : "null"));
            return null;
        }

        Chain firstChain = compForChainList.get(0);
        if (firstChain == null || firstChain.getStructure() == null) {
            LOG.fine("resolveUniqueResidue: First chain or its structure is null");
            return null;
        }

        // the index map of the given chains (the matrix's: a chain set taken back after it was drawn leaves its indices on
        // its own chains), as the controller builds it for its computed-for list
        Map<Chain, List<Integer>> seqIdMap = indexRanges(compForChainList);

        String chIndex = null;
        Residue r = null;

        for (Map.Entry ent : seqIdMap.entrySet()) {
            List<Integer> listInt = (List<Integer>) ent.getValue();
            if ((listInt.get(0) <= i) && (i <= listInt.get(1))) {
                Chain ch = (Chain) ent.getKey();
                chIndex = ch.getIdentifier();
            }
        }

        final String finalChIndex = chIndex;
        boolean chainIndexInComputed = compForChainList.stream().anyMatch(c -> c.getIdentifier().equals(finalChIndex));

        final AtomicInteger atomici = new AtomicInteger(i);
        boolean chainType = compForChainList.stream().allMatch(c -> {
            List<Residue> resList = c.getAminoAcidResidues();
            if ((resList.get(0).getSequenceNumber() <= atomici.get() + resList.get(0).getSequenceNumber() - 1)
                    && (atomici.get() <= resList.get(resList.size() - 1).getSequenceNumber())
                    && resList.get(0).getChain().equals(c)) {
                return true;
            } else {
                return false;
            }
        });
        List<String> computedChains = compForChainList.stream().map(Chain::getIdentifier).collect(Collectors.toList());
        if (chIndex != null && computedChains != null && computedChains.size() > 1) {
            // several chains computed: the index counts the amino acids of the structure's chains before this one, then
            // the sequence number from the chain's first amino acid (resolveResidueSequence); its inverse
            r = residueOfIndex(structure, structure.getChain(chIndex), i);
        } else if (chIndex != null && chainIndexInComputed && computedChains != null && computedChains.size() == 1) {
            // one chain computed: the index counts from the chain's first amino acid (resolveResidueSequence), so its
            // inverse counts no chain before it; the chain's last amino acid included
            r = residueOfIndex(structure, structure.getChain(chIndex), i, false);
        } else if (chIndex != null && chainType) {
            try {
                List<Residue> resList = structure.getChain(chIndex).getAminoAcidResidues();
                r = structure.findResidue(chIndex + ":" + String.valueOf(i + resList.get(0).getSequenceNumber() - 1));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
        } else if (chIndex != null && chainIndexInComputed) {
            try {
                r = structure.findResidueUniqueChain(String.valueOf(i));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
        } else {
            Set<Residue> resis = null;
            try {
                // The key counts from the chain's first amino acid (resolveResidueSequence): inverted in the chosen chain
                List<Residue> resList = compForChainList.get(0).getAminoAcidResidues();
                resis = structure.findResidues(compForChainList.get(0).getIdentifier() + ":"
                        + String.valueOf(i + resList.get(0).getSequenceNumber() - 1));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
            if (resis.size() >= 1) {
                Optional<Residue> rOpt = resis.stream().filter(res -> res.getChain().getIdentifier().equals(compForChainList.get(0).getIdentifier())).findFirst();
                if (rOpt.isPresent()) {
                    r = rOpt.get();
                }
            }
        }
        return r;
    }

    /**
     * The residue of a chain whose index, as resolveResidueSequence gives it for several chains computed, is i: the
     * amino acids of the structure's chains before it counted first. Null when there is none.
     */
    static Residue residueOfIndex(Structure structure, Chain chain, int i) {
        return residueOfIndex(structure, chain, i, true);
    }

    /**
     * The residue of a chain whose index is i, as resolveResidueSequence gives it: counting the amino acids of the
     * structure's chains before it first when several chains are computed (countChainsBefore), from the chain's first
     * amino acid when one is. Null when there is none.
     */
    static Residue residueOfIndex(Structure structure, Chain chain, int i, boolean countChainsBefore) {
        if (structure == null || chain == null || chain.getAminoAcidResidues().isEmpty()) {
            return null;
        }
        int offset = 0;
        for (Chain other : structure.getChains()) {
            if (other == chain) {
                int sequenceNumber = i - (countChainsBefore ? offset : 0) + chain.getAminoAcidResidues().get(0).getSequenceNumber() - 1;
                try {
                    return structure.findResidue(chain.getIdentifier() + ":" + sequenceNumber);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            offset += other.getAminoAcidResidues().size();
        }
        return null;
    }

    public List<Residue> getAllResidues() {
        return allResidues;
    }

    public List<Chain> getAllChainsFiltered() {
        return allChainsFiltered;
    }

    /**
     * Called when correlation computation completes for a structure. Ensures
     * the plot is repainted to show the new correlation data.
     *
     * CRITICAL: This method ensures the plot updates without requiring manual
     * window resize.
     */
    @Override
    public void onCorrelationsComputed(Structure structure) {
        if (structure == null) {
            return;
        }

        Structure activeStructure = nmaController.getSelectedStructure();

        // Only update if this is for the currently active structure
        if (!structure.equals(activeStructure)) {
            LOG.info("Correlation completed for structure " + structure.getName()
                    + " but it's not the active structure. No repaint needed.");
            return;
        }

        LOG.info("Correlation computation completed for active structure: " + structure.getName()
                + ". Triggering plot refresh.");

        // Clear any cached buffers for this structure to force re-render
        StructureRenderingState state = renderingManager.getState(structure);
        if (state != null) {
            state.setBuffer(null);
            LOG.info("Cleared rendering buffer for structure: " + structure.getName());
        }

        // Fire change event on EDT to trigger JFreeChart repaint
        if (SwingUtilities.isEventDispatchThread()) {
            fireChangeEvent();
            LOG.info("Fired chart change event on EDT");
        } else {
            SwingUtilities.invokeLater(() -> {
                fireChangeEvent();
                LOG.info("Fired chart change event via invokeLater");
            });
        }
    }

//==============================================================================
// DatasetEventListener
//==============================================================================
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        precomputedBuffersByStruct.keySet().removeIf(k -> k.equals(nmaController.getSelectedStructure())); // this should be in the panel
        //nmaController.getDataset(NMADataType.CORRELATION).repaintJFreeChart();
        //OR 
        this.fireChangeEvent();
        // Warning: notifies all registered listeners that the plot has been modified, triggering a redraw.
    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
    }

    @Override
    public SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        try {
            // Check for null parameters
            if (item == null) {
                log.warn("getDataItemShape called with null item");
                return new RectangularCrossDataItemShape(null, area, java.awt.Color.GRAY, true);
            }

            if (area == null) {
                log.warn("getDataItemShape called with null area");
                area = new Rectangle2D.Double(0, 0, 1, 1); // Default small rectangle
            }

            // The plot's 'dataset' field is the only source of truth for rendering.
            // The complex and error-prone lookup logic has been removed.
            /*IMatrixDataset currentDataset = this.dataset;
            java.awt.Color finalColor = java.awt.Color.GRAY; // Default fallback color

            if (currentDataset != null) {
                try {
                    // The Z property contains the coloring information (the correlation value).
                    QuantitativeProperty_OLD zProperty = (QuantitativeProperty_OLD) currentDataset.getZProperty();
                    if (zProperty != null) {
                        // Get the color for the item based on its Z value within the scientific range of [-1, 1].
                        Color color = item.getColor(zProperty, new Range(-1d, 1d));
                        if (color != null) {
                            finalColor = color.toColor();
                        }
                    }
                } catch (Exception e) {
                    // This is where the 'Lookup table is null' error would have been caught.
                    // We log it for diagnostics but allow the rendering to continue with the default color.
                    log.warn("Error getting color from dataset for item. This may be the source of the 'grey chart' issue. Error: " + e.getMessage());
                }
            }
             */
            // Determine structure from the item if it's a CorrelationDataItem
            Structure itemStructure = null;
            if (item instanceof CorrelationDataItem) {
                CorrelationDataItem corrItem = (CorrelationDataItem) item;
                // Extract structure from the residue data
                itemStructure = corrItem.getRowResidue().getResidue().getStructure();
            }

            // Find appropriate dataset for this item
            IMatrixDataset correctDataset = null;

            // Try to get the correct dataset using item structure
            if (itemStructure != null) {
                // Check if current dataset matches item structure
                if (dataset != null) {
                    // Try to find the dataset in the existing map
                    for (Map.Entry<CorrelationDataset, NMAResult> entry
                            : nmaController.getDatasetCorrelationNMAResultMap().entrySet()) {
                        if (entry.getValue().getStructure().equals(itemStructure)) {
                            correctDataset = entry.getKey();
                            break;
                        }
                    }
                }

                // If not found, try to get from precomputed datasets
                if (correctDataset == null) {
                    Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(itemStructure);
                    if (nmaResult.isPresent()) {
                        correctDataset = nmaController.getPrecomputedCorrelationDatasetByStruct(
                                nmaResult.get().getNMAs(), itemStructure, nmaController.getComputedChainsForStructure(itemStructure));
                    }
                }
            }

            // Use current dataset as fallback if we couldn't find a more specific one
            if (correctDataset == null) {
                correctDataset = dataset;
            }

            // Use the determined dataset to get the color
            java.awt.Color finalColor = java.awt.Color.GRAY; // Default fallback

            if (correctDataset != null) {
                try {
                    QuantitativeProperty_OLD zProperty = (QuantitativeProperty_OLD) correctDataset.getZProperty();
                    if (zProperty != null) {
                        Color color = item.getColor(zProperty, new Range(-1d, 1d));
                        finalColor = color.toColor();
                    }
                } catch (Exception e) {
                    log.warn("Error getting color from dataset: " + e.getMessage());
                    // Fall through to direct extraction fallback
                }
            }

            // Direct extraction fallback for CorrelationDataItems
            if (finalColor.equals(java.awt.Color.GRAY) && item instanceof CorrelationDataItem) {
                CorrelationDataItem corrItem = (CorrelationDataItem) item;
                float corrValue = corrItem.getCorrelation();

                if (corrValue > 0) {
                    int intensity = (int) (Math.min(1.0f, corrValue) * 255);
                    finalColor = new java.awt.Color(intensity, 0, 0);  // Red for positive
                } else {
                    int intensity = (int) (Math.min(1.0f, -corrValue) * 255);
                    finalColor = new java.awt.Color(0, 0, intensity);  // Blue for negative
                }
            }

            // Create and return the shape with final color
            return new RectangularCrossDataItemShape(item, area, finalColor, true);
        } catch (Exception e) {
            // Catch all other unexpected exceptions
            log.error("Unexpected error in getDataItemShape: " + e.getMessage(), e);
            return new RectangularCrossDataItemShape(item, area, java.awt.Color.RED, true);
        }
    }

    public NumberAxis getAxis() {
        return axis;
    }

    public Rectangle2D getDataArea() {
        if (dataArea == null) {
            return new Rectangle2D.Float();
        }
        return dataArea;
    }

    public double getBLOCK_WIDTH() {
        return BLOCK_WIDTH;
    }

    public double getBLOCK_HEIGHT() {
        return BLOCK_HEIGHT;
    }

    public Map<Structure, Image> getPrecomputedBuffersByStruct() {
        return precomputedBuffersByStruct;
    }

    public CorrelationRenderingManager getRenderingManager() {
        return renderingManager;
    }
}
