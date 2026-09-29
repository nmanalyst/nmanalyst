package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.gui.AbstractVisPlot;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.ChartRenderingInfo;
import org.jfree.chart.plot.Plot;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Enhanced SingleNMAPanel with spatial index for efficient sphere header
 * detection
 */
public class SingleNMAPanel extends MatrixPanel<NMADataset, NMAController> {

    private final NMAController nmaController;

    // Custom cursor state management
    private CursorOverlay cursorOverlay;
    private boolean processedInitialLayout = false;

    // For efficient rendering
    private long lastRepaintTime = 0;

    /**
     * ThreadLocal for passing rendering context to the plot
     */
    private static final ThreadLocal<SingleNMAPanel> RENDERING_PANEL = new ThreadLocal<>();

    /**
     * Enum representing the possible cursor states
     */
    private enum CursorState {
        NORMAL, // Normal cursor movement
        CLICKED, // Just clicked, freezing input
        RESETTING, // Resetting cursor state
        COOLDOWN     // Brief cooldown period after reset
    }

    // === Bounds Management Fields ===
    private final Object boundsCacheLock = new Object();
    private Rectangle2D cachedEffectivePlotArea = null;
    private boolean boundsValid = false;
    private Dimension lastComponentSize = null;
    private boolean lastFilterPanelState = false;
    private Timer resizeDebounceTimer = null;
    private static final int RESIZE_DEBOUNCE_DELAY = 50; // milliseconds

    // === Track the actual chart drawing area ===
    private Rectangle2D actualChartArea = null;
    private boolean chartAreaValid = false;

    // State management
    private CursorState cursorState = CursorState.NORMAL;
    private long stateChangeTime = 0;
    private Point lastMousePosition = new Point();
    private Timer cursorStateTimer = null;
    private static final int RESET_DELAY = 150;      // Longer reset delay
    private static final int COOLDOWN_PERIOD = 100;  // Period after reset where events are throttled

    private static final Log LOG_NMA = new Log(Functions.class);

    // === Track tooltip state ===
    private boolean tooltipVisible = false;
    private Rectangle2D lastTooltipBounds = null;

    // === SPATIAL INDEX FOR SPHERE HEADERS ===
    private final SphereHeaderSpatialIndex sphereHeaderIndex = new SphereHeaderSpatialIndex();

    // === SPATIAL INDEX FOR MODE HEADERS ===
    private final ModeHeaderSpatialIndex modeHeaderIndex = new ModeHeaderSpatialIndex();

    // === Cursor enable/disable control ===
    private boolean cursorsEnabled = true;
    private boolean cursorsPreviouslyVisible = false;

    /**
     * [CURSOR-DEBUG] Last value reported by the post-super-paintComponent
     * cleanup hook, used to suppress repeated identical "cleared stale" logs.
     */
    private Boolean lastPanelPaintRenderableLogged = null;

    /**
     * Temporarily disables cursor rendering
     */
    public boolean disableCursors() {
        boolean wasVisible = cursorsEnabled;
        cursorsEnabled = false;

        if (cursorOverlay != null) {
            cursorsPreviouslyVisible = cursorOverlay.cursorVisible;
            cursorOverlay.cursorVisible = false;
            cursorOverlay.repaint();
        }

        clearCursorArtifacts();

        return wasVisible;
    }

    /**
     * Re-enables cursor rendering
     */
    public void enableCursors(boolean restoreVisibility) {
        cursorsEnabled = true;

        if (restoreVisibility && cursorsPreviouslyVisible && cursorOverlay != null) {
            Point mousePos = getMousePosition();
            if (mousePos != null) {
                cursorOverlay.updateCursorFromPoint(mousePos.x, mousePos.y);
            }
        }

        repaint();
    }

    public void enableCursors() {
        enableCursors(false);
    }

    public boolean areCursorsEnabled() {
        return cursorsEnabled;
    }

    /**
     * Spatial index for efficient mode header hit testing
     */
    private class ModeHeaderSpatialIndex {

        private final CopyOnWriteArrayList<ModeHeaderEntry> entries = new CopyOnWriteArrayList<>();
        private volatile long generation = 0;
        private volatile long lastValidGeneration = -1;
        private volatile boolean cacheValid = false;
        private volatile Rectangle2D lastPlotArea = null;

        private class ModeHeaderEntry implements Comparable<ModeHeaderEntry> {

            final double xStart;
            final double xEnd;
            final IDataItem_OLD item;
            final Rectangle2D bounds;

            ModeHeaderEntry(double xStart, double xEnd, IDataItem_OLD item, Rectangle2D bounds) {
                this.xStart = xStart;
                this.xEnd = xEnd;
                this.item = item;
                this.bounds = new Rectangle2D.Double(bounds.getX(), bounds.getY(),
                        bounds.getWidth(), bounds.getHeight());
            }

            @Override
            public int compareTo(ModeHeaderEntry other) {
                return Double.compare(this.xStart, other.xStart);
            }

            boolean containsX(double x) {
                return x >= xStart && x <= xEnd;
            }
        }

        synchronized void clear() {
            entries.clear();
            cacheValid = false;
            generation++;
            LOG_NMA.debug("Mode header spatial index cleared (generation: " + generation + ")");
        }

        synchronized void addHeader(Rectangle2D bounds, IDataItem_OLD item) {
            if (bounds == null || item == null) {
                return;
            }

            ModeHeaderEntry entry = new ModeHeaderEntry(
                    bounds.getX(),
                    bounds.getX() + bounds.getWidth(),
                    item,
                    bounds
            );

            entries.add(entry);
        }

        synchronized void finalizeIndex(Rectangle2D plotArea) {
            if (entries.isEmpty()) {
                LOG_NMA.debug("No mode headers to index");
                return;
            }

            Collections.sort(entries);

            cacheValid = true;
            lastValidGeneration = generation;
            lastPlotArea = plotArea == null ? null
                    : new Rectangle2D.Double(plotArea.getX(), plotArea.getY(),
                            plotArea.getWidth(), plotArea.getHeight());

            LOG_NMA.debug("Mode header index finalized with " + entries.size()
                    + " entries (generation: " + generation + ")");
        }

        IDataItem_OLD findHeaderAt(double screenX, double screenY) {
            if (!cacheValid || entries.isEmpty()) {
                return null;
            }

            int low = 0;
            int high = entries.size() - 1;

            while (low <= high) {
                int mid = (low + high) >>> 1;
                ModeHeaderEntry entry = entries.get(mid);

                if (screenX < entry.xStart) {
                    high = mid - 1;
                } else if (screenX > entry.xEnd) {
                    low = mid + 1;
                } else {
                    if (screenY >= entry.bounds.getY()
                            && screenY <= entry.bounds.getY() + entry.bounds.getHeight()) {
                        return entry.item;
                    }
                    return null;
                }
            }

            return null;
        }

        String getDebugInfo() {
            return String.format("ModeHeaderIndex[valid=%b, entries=%d, gen=%d/%d]",
                    cacheValid, entries.size(), generation, lastValidGeneration);
        }
    }

    /**
     * Spatial index for efficient sphere header hit testing
     */
    private class SphereHeaderSpatialIndex {

        /**
         * Extra pixels of x acceptance to the RIGHT of the row-label strip.
         * See findHeaderAt for why this is right-only.
         */
        private static final double X_ACCEPT_PAD_RIGHT = 16d;

        private final CopyOnWriteArrayList<SphereHeaderEntry> entries = new CopyOnWriteArrayList<>();
        private volatile long generation = 0;
        private volatile long lastValidGeneration = -1;
        private volatile boolean cacheValid = false;
        private volatile Rectangle2D lastPlotArea = null;

        private class SphereHeaderEntry implements Comparable<SphereHeaderEntry> {

            final double yStart;
            final double yEnd;
            final DefaultStringDataItem item;
            final int sphereIndex;
            final Rectangle2D bounds;

            SphereHeaderEntry(double yStart, double yEnd, DefaultStringDataItem item,
                    int sphereIndex, Rectangle2D bounds) {
                this.yStart = yStart;
                this.yEnd = yEnd;
                this.item = item;
                this.sphereIndex = sphereIndex;
                this.bounds = new Rectangle2D.Double(bounds.getX(), bounds.getY(),
                        bounds.getWidth(), bounds.getHeight());
            }

            @Override
            public int compareTo(SphereHeaderEntry other) {
                return Double.compare(this.yStart, other.yStart);
            }

            /**
             * HALF-OPEN band: [yStart, yEnd). yEnd is the next row's yStart, so
             * the boundary pixel resolves by rule rather than by whichever entry
             * the binary search happened to visit first.
             * <p>
             * This closes a 1 px dead gap per row. MatrixPlot draws each row label
             * with height BLOCK_HEIGHT - 1 while the next row begins a full
             * BLOCK_HEIGHT lower, so the old closed band [y, y + height] left one
             * unclickable pixel between every pair of rows. At the ~4.7 px pitch a
             * 64-sphere tunnel produces, that was over a fifth of the axis.
             */
            boolean containsY(double y) {
                return y >= yStart && y < yEnd;
            }
        }

        synchronized void clear() {
            entries.clear();
            cacheValid = false;
            generation++;
            LOG_NMA.debug("Sphere header spatial index cleared (generation: " + generation + ")");
        }

        synchronized void addHeader(Rectangle2D bounds, DefaultStringDataItem item, int sphereIndex) {
            if (bounds == null || item == null) {
                return;
            }

            // yEnd is bounds height PLUS ONE, which is exactly the next row's yStart:
            // MatrixPlot draws the label rectangle one pixel shorter than the row
            // pitch (BLOCK_HEIGHT - 1), so adding that pixel back makes the bands
            // contiguous. Combined with the half-open containsY, every pixel of the
            // axis belongs to exactly one row. The DRAWN rectangle is untouched; this
            // only changes the index's notion of where a row's clickable band ends.
            SphereHeaderEntry entry = new SphereHeaderEntry(
                    bounds.getY(),
                    bounds.getY() + bounds.getHeight() + 1,
                    item,
                    sphereIndex,
                    bounds
            );

            entries.add(entry);
        }

        synchronized void finalizeIndex(Rectangle2D plotArea) {
            if (entries.isEmpty()) {
                LOG_NMA.debug("No sphere headers to index");
                return;
            }

            Collections.sort(entries);

            cacheValid = true;
            lastValidGeneration = generation;
            lastPlotArea = plotArea == null ? null
                    : new Rectangle2D.Double(plotArea.getX(), plotArea.getY(),
                            plotArea.getWidth(), plotArea.getHeight());

            LOG_NMA.debug("Sphere header index finalized with " + entries.size()
                    + " entries (generation: " + generation + ")");
        }

        DefaultStringDataItem findHeaderAt(double screenX, double screenY) {
            if (!cacheValid || entries.isEmpty()) {
                return null;
            }

            int low = 0;
            int high = entries.size() - 1;

            while (low <= high) {
                int mid = (low + high) >>> 1;
                SphereHeaderEntry entry = entries.get(mid);

                // Half-open comparison, matching SphereHeaderEntry.containsY.
                if (screenY < entry.yStart) {
                    high = mid - 1;
                } else if (screenY >= entry.yEnd) {
                    low = mid + 1;
                } else {
                    // X acceptance is widened to the RIGHT ONLY, by X_ACCEPT_PAD_RIGHT.
                    // The label strip already ends at the plot area's right edge, so the
                    // padding reaches into the legend gutter, which carries no other
                    // row-header click handler. Widening LEFT is deliberately NOT done:
                    // the matrix cells end exactly where bounds.getX() begins, so any
                    // leftward padding would steal clicks from the last column. Every
                    // matrix cell lies strictly left of bounds.getX(), so this padding
                    // cannot take a cell click.
                    if (screenX >= entry.bounds.getX()
                            && screenX <= entry.bounds.getX() + entry.bounds.getWidth()
                            + X_ACCEPT_PAD_RIGHT) {
                        return entry.item;
                    }
                    return null;
                }
            }

            return null;
        }

        /**
         * Linear scan for a row-header item by name. At most one entry per
         * sphere, so this is cheap next to the EntityCollection walk it replaces.
         */
        DefaultStringDataItem findByName(String name) {
            if (name == null) {
                return null;
            }
            for (SphereHeaderEntry entry : entries) {
                if (entry.item != null && name.equals(entry.item.getName())) {
                    return entry.item;
                }
            }
            return null;
        }

        boolean needsInvalidation(Rectangle2D currentPlotArea) {
            if (!cacheValid || lastPlotArea == null || currentPlotArea == null) {
                return true;
            }

            return Math.abs(lastPlotArea.getX() - currentPlotArea.getX()) > 1
                    || Math.abs(lastPlotArea.getY() - currentPlotArea.getY()) > 1
                    || Math.abs(lastPlotArea.getWidth() - currentPlotArea.getWidth()) > 1
                    || Math.abs(lastPlotArea.getHeight() - currentPlotArea.getHeight()) > 1;
        }

        String getDebugInfo() {
            return String.format("SphereHeaderIndex[valid=%b, entries=%d, gen=%d/%d]",
                    cacheValid, entries.size(), generation, lastValidGeneration);
        }
    }

    public SingleNMAPanel() {
        super(NMADataType.NMA, NMAController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);

        this.useShapeStreamingForSelection = false;

        addHierarchyListener(new HierarchyListener() {
            @Override
            public void hierarchyChanged(HierarchyEvent e) {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0
                        && isShowing() && !processedInitialLayout
                        && !java.beans.Beans.isDesignTime()
                        && nmaController != null) {
                    setupCursorOverlay();
                    processedInitialLayout = true;
                }
            }
        });

        resizeDebounceTimer = new Timer(RESIZE_DEBOUNCE_DELAY, e -> {
            SwingUtilities.invokeLater(() -> {
                invalidateBoundsCache("Resize debounce triggered");
                sphereHeaderIndex.clear();
                forceChartRedraw();
            });
        });
        resizeDebounceTimer.setRepeats(false);
    }

    static SingleNMAPanel getCurrentRenderingPanel() {
        return RENDERING_PANEL.get();
    }

    /**
     * Live check of whether the chart currently has data worth drawing cursors
     * over.
     *
     * <p>
     * Called at every overlay paint and every mouse-update so that, when the
     * application clears or replaces the active NMA dataset (typical when the
     * user selects a tunnel that has not been computed yet, or when
     * {@code Setting dataset for type: NMA (null)} fires from the controller),
     * cursors disappear immediately -- even though the underlying chart has NOT
     * been redrawn via {@code SingleNMAPlot.draw()}.</p>
     *
     * <p>
     * This is the critical primitive: any flag cached at chart-draw time goes
     * stale across context switches. The cursor overlay paints on a fully
     * independent cadence from the chart panel -- a mouseMoved event fires
     * {@code cursorOverlay.repaint()} but does not invoke
     * {@code SingleNMAPlot.draw()} -- so a cached "is the chart valid" value
     * will still be the previous context's value the next time the overlay
     * paints. The fix is to ask the controller directly each time, not to read
     * a flag.</p>
     *
     * <p>
     * Diagnostic confirmation from the [CURSOR-DEBUG] logs: when the user
     * switched to an uncomputed tunnel, the controller logged
     * {@code Setting dataset for type: NMA (null)} but no
     * {@code [CURSOR-DEBUG] draw() FINAL} line appeared -- the only
     * spatial-index clear in the window was sphere-only (from
     * {@code invalidateBoundsCache}), not the sphere+mode pair that
     * {@code notifyRenderingStarted()} would produce at the top of
     * {@code SingleNMAPlot.draw()}. The chart simply was not repainted.</p>
     *
     * @return {@code true} if the controller's NMA dataset is non-null and has
     * at least one data item; {@code false} otherwise (in which case the cursor
     * overlay must not draw)
     */
    private boolean isChartDataCurrentlyRenderable() {
        if (nmaController == null) {
            return false;
        }
        NMADataset ds = nmaController.getDataset(NMADataType.NMA);
        if (ds == null) {
            return false;
        }
        return ds.getDataItems() != null && !ds.getDataItems().isEmpty();
    }

    public void notifySphereHeaderRendered(Rectangle2D bounds, DefaultStringDataItem item, int sphereIndex) {
        sphereHeaderIndex.addHeader(bounds, item, sphereIndex);
    }

    /**
     * Returns this chart's sphere row-header item with the given name, or
     * {@code null} if there is none.
     * <p>
     * Exists so CombineNMAPanel's cross-chart sync does not have to call
     * AbstractVisPlot.getShapes(), which allocates a HashSet over the whole
     * JFreeChart EntityCollection. This scans at most one entry per sphere.
     * Returns null when the SNMV has never been drawn, matching the previous
     * behaviour of an empty EntityCollection.
     */
    public DefaultStringDataItem findSphereHeaderByName(String name) {
        return sphereHeaderIndex.findByName(name);
    }

    /**
     * Guard for the coalesced cross-chart repaint.
     */
    private final AtomicBoolean crossChartRepaintPending = new AtomicBoolean(false);

    /**
     * Requests one repaint of the other chart's dataset, collapsing a burst of
     * clicks into a single redraw.
     * <p>
     * A cross-chart repaint is a full-matrix pass on the other chart, so
     * repainting synchronously per click made a run of sphere selections cost one
     * such pass each. Mirrors the AtomicBoolean-plus-invokeLater idiom that
     * RenderingRefresher already uses for the 3D view.
     */
    private void scheduleCrossChartRepaint(NMADataType type) {
        if (crossChartRepaintPending.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(() -> {
                crossChartRepaintPending.set(false);
                NMADataset target = nmaController.getDataset(type);
                if (target != null) {
                    target.repaintJFreeChart();
                }
            });
        }
    }

    public void notifyModeHeaderRendered(Rectangle2D bounds, IDataItem_OLD item) {
        modeHeaderIndex.addHeader(bounds, item);
    }

    // Both of these used to drive the chart display indicator as well as the
    // header indices. They no longer do. The indicator needs to know WHICH dataset
    // a draw started and finished on -- ending on the first draw to complete was
    // ending it on a repaint of the OUTGOING chart -- and neither method is given
    // that. Both signals now come straight from SingleNMAPlot.draw, which has the
    // dataset in hand: notifyChartDrawStarted after the dataset read, and
    // notifyChartDrawFinished in the draw's finally block.

    public void notifyRenderingStarted() {
        sphereHeaderIndex.clear();
        modeHeaderIndex.clear();
    }

    public void notifyRenderingComplete(Rectangle2D plotArea) {
        sphereHeaderIndex.finalizeIndex(plotArea);
        modeHeaderIndex.finalizeIndex(plotArea);
    }

    @Override
    public void paint(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();

        RENDERING_PANEL.set(this);
        try {

            Rectangle bounds = new Rectangle(0, 0, getWidth(), getHeight());

            if (getChart() != null && getChart().getPlot() instanceof SingleNMAPlot) {
                SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
                Rectangle2D plotArea = plot.getCursorsPlotArea();

                if (plotArea != null && !plotArea.isEmpty()) {
                    bounds.height = (int) Math.min(bounds.height,
                            plotArea.getY() + plotArea.getHeight() + 5);
                }
            }

            g2d.setClip(bounds);

            try {
                super.paint(g2d);
            } finally {
                g2d.dispose();
            }
        } finally {
            RENDERING_PANEL.remove();
        }
    }

    private void invalidateBoundsCache(String reason) {
        synchronized (boundsCacheLock) {
            boundsValid = false;
            cachedEffectivePlotArea = null;
            sphereHeaderIndex.clear();
        }
    }

    private Rectangle2D calculateEffectivePlotArea() {
        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
        if (plot == null) {
            return new Rectangle2D.Double();
        }

        Rectangle2D basePlotArea = plot.getCursorsPlotArea();
        if (basePlotArea == null || basePlotArea.isEmpty()) {
            return new Rectangle2D.Double();
        }

        double effectiveWidth = basePlotArea.getWidth();
        double effectiveX = basePlotArea.getX();

        if (isFilterPanelVisible()) {
            int filterWidth = getFilterPanelWidth();
            effectiveWidth = Math.max(0, effectiveWidth - filterWidth);
        }

        double safetyMargin = 2.0;
        effectiveWidth = Math.max(0, effectiveWidth - safetyMargin);

        Rectangle2D effectiveArea = new Rectangle2D.Double(
                effectiveX,
                basePlotArea.getY(),
                effectiveWidth,
                basePlotArea.getHeight()
        );

        return effectiveArea;
    }

    public Rectangle2D getEffectivePlotArea() {
        synchronized (boundsCacheLock) {
            Dimension currentSize = getSize();
            boolean filterVisible = isFilterPanelVisible();

            boolean sizeChanged = lastComponentSize == null
                    || !lastComponentSize.equals(currentSize);
            boolean filterStateChanged = lastFilterPanelState != filterVisible;

            if (!boundsValid || sizeChanged || filterStateChanged || cachedEffectivePlotArea == null) {
                cachedEffectivePlotArea = calculateEffectivePlotArea();
                boundsValid = true;
                lastComponentSize = new Dimension(currentSize);
                lastFilterPanelState = filterVisible;
            }

            return new Rectangle2D.Double(
                    cachedEffectivePlotArea.getX(),
                    cachedEffectivePlotArea.getY(),
                    cachedEffectivePlotArea.getWidth(),
                    cachedEffectivePlotArea.getHeight()
            );
        }
    }

    private void setupCursorOverlay() {
        try {
            cursorOverlay = new CursorOverlay();
            cursorOverlay.setOpaque(false);

            Container parent = getParent();
            if (parent == null) {
                return;
            }

            parent.add(cursorOverlay);
            parent.setComponentZOrder(cursorOverlay, parent.getComponentZOrder(this));

            Rectangle bounds = getBounds();
            cursorOverlay.setBounds(bounds);

            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    if (cursorOverlay != null) {
                        cursorOverlay.setBounds(getBounds());
                        cursorOverlay.revalidate();

                        resizeDebounceTimer.restart();
                    }
                }

                @Override
                public void componentMoved(ComponentEvent e) {
                    if (cursorOverlay != null) {
                        cursorOverlay.setBounds(getBounds());
                        cursorOverlay.revalidate();
                    }
                }
            });

            LOG_NMA.info("Successfully created cursor overlay with bounds management");
        } catch (Exception ex) {
            LOG_NMA.error("Error creating cursor overlay: " + ex.getMessage());
        }
    }

    /**
     * Override to ensure ThreadLocal context is set during entire chart
     * rendering
     */
    @Override
    public void paintComponent(Graphics g) {
        RENDERING_PANEL.set(this);
        try {
            if (getChart() != null && getChart().getPlot() instanceof SingleNMAPlot) {
                ChartRenderingInfo info = getChartRenderingInfo();
                if (info != null && info.getPlotInfo() != null) {
                    actualChartArea = info.getPlotInfo().getDataArea();
                    chartAreaValid = true;
                }
            }

            super.paintComponent(g);

            // === Clear stale cursors when the chart has no data right now ===
            // Live check against the controller -- NOT against a flag cached
            // during the plot's last draw(). The chart panel may repaint
            // without the dataset state having changed since the last frame,
            // but conversely, the dataset state can change without a chart
            // repaint (e.g. controller calls setDataset(null) on tunnel
            // switch). Reading the dataset directly here means we react
            // correctly to both flows.
            boolean renderable = isChartDataCurrentlyRenderable();
            boolean overlayThinksVisible = cursorOverlay != null && cursorOverlay.cursorVisible;

            // [CURSOR-DEBUG] Edge-triggered log so the high-frequency paint
            // path doesn't flood the log.
            if (lastPanelPaintRenderableLogged == null
                    || lastPanelPaintRenderableLogged != renderable) {
                lastPanelPaintRenderableLogged = renderable;
            }

            if (!renderable && overlayThinksVisible) {
                cursorOverlay.cursorVisible = false;
                cursorOverlay.repaint();
            }
        } finally {
            RENDERING_PANEL.remove();
        }
    }

    @Override
    protected void hideFilterPanel() {
        super.hideFilterPanel();
        invalidateBoundsCache("Filter panel hidden");
        SwingUtilities.invokeLater(this::forceChartRedraw);
    }

    private boolean isFilterPanelVisible() {
        return filterPanel != null && filterPanel.isVisible() && filterPanel.getParent() != null;
    }

    private int getFilterPanelWidth() {
        if (isFilterPanelVisible()) {
            return filterPanel.getWidth() > 0 ? filterPanel.getWidth() : PropertyFilterPanel.WIDTH;
        }
        return 0;
    }

    public void setSphereSelectionFromNmaPanel(DefaultStringDataItem tempItem) {
        tempItem.toggleSelect();

        if (tempItem.isSelected()) {
            nmaController.addActiveSphereId(Double.parseDouble(tempItem.getName()));
        } else {
            nmaController.removeActiveSphereId(Double.parseDouble(tempItem.getName()));
        }

        // Cross-sync into the CNMV's matching sphere row.
        //
        // NO RE-ENTRANCY LOOP IS POSSIBLE HERE, but only for three specific reasons,
        // none of which is enforced by anything in this class:
        //
        //   1. DefaultStringDataItem does not override onSelectionChanged, and the
        //      base implementation in DefaultDataItem_OLD is EMPTY. setSelection
        //      below therefore dead-ends. Contrast NMACombination, which DOES
        //      override it and launches a trajectory computation.
        //   2. SingleNMAPlot.onDatasetItemsSelectionModified is empty.
        //   3. CombineNMAPlot.onDatasetItemsSelectionModified is empty.
        //
        // IMPLEMENTING ANY OF THOSE THREE REOPENS THE QUESTION. If a future change
        // gives DefaultStringDataItem an onSelectionChanged body, or gives either
        // plot a real onDatasetItemsSelectionModified, this sync and its mirror in
        // CombineNMAPanel.setSphereSelectionFromCombinePanel can feed each other
        // and must be re-analysed before that change lands.
        if (nmaController.getDataset(NMADataType.COMBINE) != null) {
            WindowManager wm = Lookup.getDefault().lookup(WindowManager.class);
            CombineNMATopComponent tc = (CombineNMATopComponent) wm.findTopComponent("CombineNMATopComponent");
            if (tc != null && tc.getCombineNMAPanel1() != null) {
                CombineNMAPlot combPlot = (CombineNMAPlot) tc.getCombineNMAPanel1().getChart().getPlot();
                // Row-header bounds instead of getShapes(). getShapes() allocates a
                // fresh HashSet and walks the ENTIRE JFreeChart EntityCollection, one
                // entry per rendered matrix cell, so it was O(combinations x spheres)
                // per click. This map is keyed by exactly the row-header items, at most
                // one per sphere. Its javadoc requires callers to synchronize while
                // iterating.
                //
                // Behaviour on a never-drawn CNMV is unchanged: the map is empty, just
                // as the EntityCollection was.
                Map<DefaultStringDataItem, Rectangle2D> combRows = combPlot.getRowHeaderBounds();
                synchronized (combRows) {
                    for (DefaultStringDataItem tempCombItem : combRows.keySet()) {
                        if (tempCombItem.getName().equals(tempItem.getName())) {
                            tempCombItem.setSelection(tempItem.isSelected());
                        }
                    }
                }
                scheduleCrossChartRepaint(NMADataType.COMBINE);
            }
        }
    }

    public void setModeSelectionFromNmaPanel(IDataItem_OLD modeItem) {
        modeItem.toggleSelect();

        if (modeItem instanceof NMA) {
            NMA nma = (NMA) modeItem;
            LOG_NMA.debug("Mode header clicked: " + nma.getName() + " (selected: " + nma.isSelected() + ")");

            if (nmaController.getDataset(NMADataType.NMA) != null) {
                nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
            }
        } else {
            LOG_NMA.debug("Non-NMA mode header clicked: " + modeItem.getClass().getSimpleName());
        }
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        super.actionPerformed(event);

        if (SHOW_FILTERS.equals(event.getActionCommand())) {
            SwingUtilities.invokeLater(() -> {
                invalidateBoundsCache("Filter panel toggled");
                forceChartRedraw();
            });
        }
    }

    private Rectangle2D adjustPlotAreaForFilterPanel(Rectangle2D plotArea) {
        if (plotArea == null) {
            return new Rectangle2D.Double();
        }

        double x = plotArea.getX();
        double y = plotArea.getY();
        double width = plotArea.getWidth();
        double height = plotArea.getHeight();

        if (isFilterPanelVisible()) {
            int filterWidth = getFilterPanelWidth();

            double panelWidth = getWidth();
            double maxPlotRight = panelWidth - filterWidth - 10;

            if (x + width > maxPlotRight) {
                width = Math.max(0, maxPlotRight - x);
            }
        }

        return new Rectangle2D.Double(x, y, width, height);
    }

    private void clearCursorArtifacts() {
        if (cursorOverlay != null) {
            cursorOverlay.cursorVisible = false;
            cursorOverlay.repaint();
        }

        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
        if (plot != null) {
            clearAllJFreeChartCursors(plot);
            fireChartChangeEvent();
        }

        repaint();

        if (getParent() != null) {
            getParent().repaint();
        }
    }

    @Override
    public void mouseClicked(MouseEvent event) {
        lastMousePosition.setLocation(event.getPoint());

        clearCursorArtifacts();

        int modifiers = event.getModifiers();
        boolean isSelectionClick = (modifiers & selectionMask) == selectionMask;
        boolean handledBySpatialIndex = false;

        if (isSelectionClick) {
            DefaultStringDataItem sphereHeader = sphereHeaderIndex.findHeaderAt(
                    lastMousePosition.x, lastMousePosition.y);

            if (sphereHeader != null) {
                LOG_NMA.debug("Sphere header found via spatial index: " + sphereHeader.getName());
                setSphereSelectionFromNmaPanel(sphereHeader);
                handledBySpatialIndex = true;
            } else {
                IDataItem_OLD modeHeader = modeHeaderIndex.findHeaderAt(
                        lastMousePosition.x, lastMousePosition.y);

                if (modeHeader != null) {
                    LOG_NMA.debug("Mode header found via spatial index: "
                            + (modeHeader instanceof NMA ? ((NMA) modeHeader).getName() : modeHeader.getClass().getSimpleName()));
                    setModeSelectionFromNmaPanel(modeHeader);
                    handledBySpatialIndex = true;
                } else {
                    LOG_NMA.debug("No header found via spatial index at ("
                            + lastMousePosition.x + ", " + lastMousePosition.y + ")");
                    // A selection click that hit neither a sphere row nor a mode column
                    // used to fail in total silence. At a ~4.7 px row pitch that is a
                    // hard target, and the row labels being on the RIGHT of the matrix
                    // is not discoverable. Say so.
                    // The modifier name is platform-derived: it is Option on
                    // macOS, and naming Ctrl there sends the user to a gesture
                    // the OS turns into a popup trigger.
                    StatusDisplayer.getDefault().setStatusText(
                            "No sphere row at this position. The sphere labels are to the"
                            + " right of the chart; " + SelectionGesture.gesture()
                            + " one of those to select a row.");
                }
            }
        } else if (modeHeaderIndex.findHeaderAt(lastMousePosition.x, lastMousePosition.y) != null) {
            // A click on a column header WITHOUT the selection modifier changes nothing, and used to
            // say nothing. Say which gesture adds or removes a mode, as the CNMV panel does
            // (CombineNMAPanel), and where one mode alone is kept.
            LOG_NMA.debug("SNMV click on a column header WITHOUT the selection modifier (held: "
                    + SelectionGesture.describeModifiers(modifiers)
                    + ", required: " + SelectionGesture.modifierName()
                    + "); the active modes are unchanged");
            StatusDisplayer.getDefault().setStatusText(
                    "Use " + SelectionGesture.gesture() + " on a column header to add or remove"
                    + " that mode from the active modes. To keep one mode only, click it in the"
                    + " Mode Selection list.");
        }

        if (!isSelectionClick || !handledBySpatialIndex) {
            super.mouseClicked(event);
        }

        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();

        if (cursorState == CursorState.NORMAL || cursorState == CursorState.COOLDOWN) {
            if (cursorStateTimer != null && cursorStateTimer.isRunning()) {
                cursorStateTimer.stop();
            }

            cursorState = CursorState.CLICKED;
            stateChangeTime = System.currentTimeMillis();
            updateCursorOverlayVisibility();

            if (plot != null) {
                clearAllJFreeChartCursors(plot);
            }

            repaint();

            cursorStateTimer = new Timer(RESET_DELAY, e -> {
                cursorState = CursorState.RESETTING;
                stateChangeTime = System.currentTimeMillis();
                updateCursorOverlayVisibility();

                if (cursorOverlay != null) {
                    cursorOverlay.updateCursorFromPoint(lastMousePosition.x, lastMousePosition.y);
                    cursorOverlay.repaint();
                }

                cursorStateTimer = new Timer(COOLDOWN_PERIOD, e2 -> {
                    cursorState = CursorState.COOLDOWN;
                    stateChangeTime = System.currentTimeMillis();
                    updateCursorOverlayVisibility();

                    cursorStateTimer = new Timer(COOLDOWN_PERIOD, e3 -> {
                        cursorState = CursorState.NORMAL;
                        stateChangeTime = System.currentTimeMillis();
                        updateCursorOverlayVisibility();
                    });
                    cursorStateTimer.setRepeats(false);
                    cursorStateTimer.start();
                });
                cursorStateTimer.setRepeats(false);
                cursorStateTimer.start();
            });
            cursorStateTimer.setRepeats(false);
            cursorStateTimer.start();
        }
    }

    public SingleNMAPlot getSingleNMAPlot() {
        if (getChart() != null && getChart().getPlot() instanceof SingleNMAPlot) {
            return (SingleNMAPlot) getChart().getPlot();
        }
        return null;
    }

    /**
     * Transparent overlay panel that draws only the cursors
     */
    private class CursorOverlay extends JPanel {

        private boolean cursorVisible = false;
        private Rectangle cursorCell = new Rectangle();
        private long lastRepaintTime = 0;
        private static final long REPAINT_THROTTLE_MS = 30;

        /**
         * [CURSOR-DEBUG] state-transition logging guards so the high-frequency
         * paint / mouse-update paths don't flood the log.
         */
        private Boolean lastEnabledLogged = null;
        private Boolean lastRenderableLogged = null;
        private Boolean lastUpdateGateLogged = null;

        public CursorOverlay() {
            setOpaque(false);
            setLayout(null);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (!cursorsEnabled) {
                if (lastEnabledLogged == null || lastEnabledLogged) {
                    lastEnabledLogged = Boolean.FALSE;
                }
                super.paintComponent(g);
                return;
            }
            if (lastEnabledLogged == null || !lastEnabledLogged) {
                lastEnabledLogged = Boolean.TRUE;
            }

            // === LIVE data check ===
            // The fundamental gate. Replaces the previous
            // plot.hasValidPlotData() approach, which read a flag cached at
            // the chart's last draw() -- a value that goes stale whenever
            // the dataset is cleared between chart draws (e.g. tunnel
            // switch sets the dataset to null with no accompanying chart
            // repaint). Reading the dataset directly here means cursors
            // disappear on the very next overlay paint after the dataset
            // becomes null, regardless of whether the chart has been
            // redrawn.
            boolean renderable = isChartDataCurrentlyRenderable();

            if (lastRenderableLogged == null || lastRenderableLogged != renderable) {
                lastRenderableLogged = renderable;
            }

            if (!renderable) {
                // Also force the visibility flag down so that, when the
                // dataset comes back, the overlay does not paint a stale
                // cursorCell before the next mouseMoved updates it. The
                // overlay paints only when mouseMoved sets cursorVisible
                // anyway, but belt-and-suspenders is cheap here.
                if (cursorVisible) {
                    cursorVisible = false;
                }
                super.paintComponent(g);
                return;
            }

            Graphics2D g2d = (Graphics2D) g.create();

            try {
                super.paintComponent(g2d);

                if (!cursorVisible || cursorCell == null || cursorCell.isEmpty()) {
                    return;
                }

                SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
                if (plot == null) {
                    return;
                }

                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                Rectangle2D plotArea = plot.getCursorsPlotArea();
                if (plotArea == null || plotArea.isEmpty()) {
                    return;
                }

                Rectangle2D effectivePlotArea = adjustPlotAreaForFilterPanel(plotArea);

                Shape existingClip = g2d.getClip();

                Rectangle2D clipBounds = new Rectangle2D.Double(
                        effectivePlotArea.getX(),
                        effectivePlotArea.getY(),
                        effectivePlotArea.getWidth(),
                        effectivePlotArea.getHeight()
                );

                if (existingClip != null) {
                    Area clipArea = new Area(existingClip);
                    clipArea.intersect(new Area(clipBounds));
                    g2d.setClip(clipArea);
                } else {
                    g2d.setClip(clipBounds);
                }

                if (!effectivePlotArea.contains(cursorCell)) {
                    Rectangle2D intersection = effectivePlotArea.createIntersection(cursorCell);
                    if (intersection.isEmpty()) {
                        return;
                    }
                }

                g2d.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2d.setColor(Color.BLACK);

                double leftX = Math.max(cursorCell.x, effectivePlotArea.getX());
                double rightX = Math.min(cursorCell.x + cursorCell.width,
                        effectivePlotArea.getX() + effectivePlotArea.getWidth());
                double topY = Math.max(cursorCell.y, effectivePlotArea.getY());
                double bottomY = Math.min(cursorCell.y + cursorCell.height,
                        effectivePlotArea.getY() + effectivePlotArea.getHeight());

                if (leftX >= effectivePlotArea.getX()
                        && leftX <= effectivePlotArea.getX() + effectivePlotArea.getWidth()) {
                    g2d.draw(new Line2D.Double(leftX, effectivePlotArea.getY(),
                            leftX, effectivePlotArea.getY() + effectivePlotArea.getHeight()));
                }

                if (rightX >= effectivePlotArea.getX()
                        && rightX <= effectivePlotArea.getX() + effectivePlotArea.getWidth()) {
                    g2d.draw(new Line2D.Double(rightX, effectivePlotArea.getY(),
                            rightX, effectivePlotArea.getY() + effectivePlotArea.getHeight()));
                }

                if (topY >= effectivePlotArea.getY()
                        && topY <= effectivePlotArea.getY() + effectivePlotArea.getHeight()) {
                    g2d.draw(new Line2D.Double(effectivePlotArea.getX(), topY,
                            effectivePlotArea.getX() + effectivePlotArea.getWidth(), topY));
                }

                if (bottomY >= effectivePlotArea.getY()
                        && bottomY <= effectivePlotArea.getY() + effectivePlotArea.getHeight()) {
                    g2d.draw(new Line2D.Double(effectivePlotArea.getX(), bottomY,
                            effectivePlotArea.getX() + effectivePlotArea.getWidth(), bottomY));
                }
            } finally {
                g2d.dispose();
            }
        }

        /**
         * Update cursor position with filter panel awareness
         */
        public void updateCursorFromPoint(double x, double y) {
            if (!cursorsEnabled) {
                cursorVisible = false;
                repaint();
                return;
            }

            // === LIVE data check, same primitive as paintComponent ===
            // mouseMoved is the dominant entry into this method, so this
            // is where the bug from the [CURSOR-DEBUG] logs manifests most
            // visibly: in the no-data context, mouseMoved fires, this
            // method runs, and a previously-cached flag would have said
            // "still valid, go ahead and place the cursor". The live check
            // closes that path immediately.
            boolean renderable = isChartDataCurrentlyRenderable();

            if (lastUpdateGateLogged == null || lastUpdateGateLogged != renderable) {
                LOG_NMA.info("[CURSOR-DEBUG] overlay.updateCursorFromPoint gate: "
                        + "isChartDataCurrentlyRenderable=" + renderable
                        + " (at point " + x + "," + y + ")");
                lastUpdateGateLogged = renderable;
            }

            if (!renderable) {
                cursorVisible = false;
                repaint();
                return;
            }

            SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
            if (plot == null) {
                cursorVisible = false;
                repaint();
                return;
            }

            Rectangle2D plotArea = plot.getCursorsPlotArea();
            if (plotArea == null || plotArea.isEmpty()) {
                cursorVisible = false;
                repaint();
                return;
            }

            Rectangle2D effectivePlotArea = adjustPlotAreaForFilterPanel(plotArea);

            if (effectivePlotArea.contains(x, y)) {
                cursorVisible = true;

                double cellWidth = plot.getBLOCK_WIDTH();
                double cellHeight = plot.getBLOCK_HEIGHT();

                double relativeX = x - effectivePlotArea.getX();
                double relativeY = y - effectivePlotArea.getY();

                int cellXIndex = (int) Math.floor(relativeX / cellWidth);
                int cellYIndex = (int) Math.floor(relativeY / cellHeight);

                int maxXCells = (int) Math.floor(effectivePlotArea.getWidth() / cellWidth);
                int maxYCells = (int) Math.floor(effectivePlotArea.getHeight() / cellHeight);

                cellXIndex = Math.max(0, Math.min(cellXIndex, maxXCells - 1));
                cellYIndex = Math.max(0, Math.min(cellYIndex, maxYCells - 1));

                double cellX = effectivePlotArea.getX() + cellXIndex * cellWidth;
                double cellY = effectivePlotArea.getY() + cellYIndex * cellHeight;

                cursorCell.setRect(cellX, cellY, cellWidth, cellHeight);

                long currentTime = System.currentTimeMillis();
                if (currentTime - lastRepaintTime > REPAINT_THROTTLE_MS) {
                    repaint();
                    lastRepaintTime = currentTime;
                }
            } else {
                if (cursorVisible) {
                    cursorVisible = false;
                    repaint();
                }
            }
        }
    }

    public void forceChartRedraw() {
        RENDERING_PANEL.set(this);
        try {
            super.fireChartChangeEvent();
            repaint();
            if (cursorOverlay != null) {
                cursorOverlay.repaint();
            }
        } finally {
            RENDERING_PANEL.remove();
        }
    }

    @Override
    protected Plot generatePlot(IMatrixDataset dataset) {
        SingleNMAPlot plot = new SingleNMAPlot(dataset);
        plot.setParentPanel(this);
        return plot;
    }

    @Override
    public void mouseExited(MouseEvent e) {
        super.mouseExited(e);

        if (cursorOverlay != null) {
            cursorOverlay.cursorVisible = false;
            cursorOverlay.repaint();
        }

        clearCursorArtifacts();
    }

    private boolean cursorResetInProgress = false;
    private Timer cursorRestorationTimer = null;

    private void clearAllJFreeChartCursors(SingleNMAPlot plot) {
        try {
            plot.getCursorVertLeft().setValue(-9999);
            plot.getCursorHorizontalDown().setValue(-9999);

            try {
                plot.getCursorVertRight().setValue(-9999);
                plot.getCursorHorizontalUp().setValue(-9999);
            } catch (Exception ex) {
            }
        } catch (Exception ex) {
            LOG_NMA.warn("Error clearing JFreeChart cursors: " + ex.getMessage());
        }
    }

    @Override
    public void fireChartChangeEvent() {
        boolean isFromMouse = false;
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        for (int i = 0; i < Math.min(8, stackTrace.length); i++) {
            String methodName = stackTrace[i].getMethodName();
            if (methodName.contains("mouse") || methodName.contains("Mouse")) {
                isFromMouse = true;
                break;
            }
        }

        if (isFromMouse) {
            if (cursorOverlay != null) {
                cursorOverlay.repaint();
            }
            return;
        }

        RENDERING_PANEL.set(this);
        try {
            super.fireChartChangeEvent();
        } finally {
            RENDERING_PANEL.remove();
        }
    }

    @Override
    public void mouseMoved(MouseEvent event) {
        lastMousePosition.setLocation(event.getPoint());

        super.mouseMoved(event);

        if (!cursorsEnabled) {
            return;
        }

        switch (cursorState) {
            case NORMAL:
                if (cursorOverlay != null) {
                    cursorOverlay.updateCursorFromPoint(event.getX(), event.getY());
                    cursorOverlay.repaint();
                }
                break;

            case CLICKED:
                break;

            case RESETTING:
                break;

            case COOLDOWN:
                long timeSinceStateChange = System.currentTimeMillis() - stateChangeTime;
                if (timeSinceStateChange > COOLDOWN_PERIOD / 2) {
                    if (cursorOverlay != null) {
                        cursorOverlay.updateCursorFromPoint(event.getX(), event.getY());
                        cursorOverlay.repaint();
                    }
                }
                break;
        }
    }

    private void updateCursorOverlayVisibility() {
        if (cursorOverlay == null) {
            return;
        }

        cursorOverlay.setVisible(cursorState != CursorState.CLICKED);
        cursorOverlay.repaint();
    }

    private class MyJMenuItem extends JMenuItem {

        public MyJMenuItem(String text) {
            super(text);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            Graphics2D g2d = (Graphics2D) g;

            if (!NMAController.getDefault().getNmaCombinationMapByStruct(nmaController.getSelectedStructure()).isEmpty()) {
                String s1 = this.getText();
                String replace = s1.replace("[", "");
                String replace1 = replace.replace("]", "");
                List<NMA> myList = new ArrayList<>(Arrays.asList(Arrays.stream(replace1.split(","))
                        .map(String::trim).toArray(String[]::new))).stream()
                        .map(x -> NMA.getModeByNameByStruct(nmaController.getSelectedStructure(), x)).collect(Collectors.toList());
                NMAController.getDefault().getNmaCombinationMapByStruct(nmaController.getSelectedStructure()).entrySet().stream().filter((entry) -> (entry.getKey().getNmaSet().containsAll(myList) && entry.getKey().getNmaSet().size() == myList.size())).map((entry) -> {
                    g2d.setPaint(entry.getKey().getColor());
                    return entry;
                }).map((_item) -> {
                    g2d.drawRect(10, 10, 10, 10);
                    return _item;
                }).forEachOrdered((_item) -> {
                    g2d.fillRect(10, 10, 10, 10);
                });
            }
        }
    }

    @Override
    protected void updateDataSpecificMenuItems(double x, double y) {
        super.updateDataSpecificMenuItems(x, y);
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                if (getChart().getPlot() instanceof AbstractVisPlot) {
                    AbstractVisPlot<IDataset<IDataItem_OLD>> plot = (AbstractVisPlot<IDataset<IDataItem_OLD>>) getChart().getPlot();
                    for (final AbstractDataItemShape shape : plot.getShapes()) {
                        if (shape.contains(x, y)) {
                            if (shape.getDataItem() instanceof NMA) {
                                dataSpecificMenuItems = new ArrayList<>();
                                NMA nma = (NMA) shape.getDataItem();
                                if (NMAController.getDefault().getNmaCombinationMapByStruct(nma.getStructure()) != null
                                        && !NMAController.getDefault().getNmaCombinationMapByStruct(nma.getStructure()).isEmpty()) {
                                    getPopupMenu().add(new JPopupMenu.Separator(), 0);
                                    for (Entry<NMACombination, Double> comb : NMAController.getDefault().getNmaCombinationMapByStruct(nma.getStructure()).entrySet()) {
                                        if (comb.getKey().getNmaSet().contains(nma)) {
                                            MyJMenuItem menuItem = new MyJMenuItem(comb.getKey().getNmaSet().toString());
                                            menuItem.addActionListener(new ActionListener() {
                                                @Override
                                                public void actionPerformed(ActionEvent e) {
                                                    NMAController.getDefault().setActiveCombinationByStruct(nma.getNmas().getNMAResult().getStructure(), comb.getKey(), true, false);
                                                }
                                            });
                                            dataSpecificMenuItems.add(menuItem);
                                            getPopupMenu().add(menuItem, 0);
                                        }
                                    }
                                }
                                break;
                            }
                        }
                    }
                }
            }
        });
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        ((ChartPanel) this).setDismissDelay(3000);
        ((ChartPanel) this).setReshowDelay(1000);

        String tooltipText = super.getToolTipText(event);

        tooltipVisible = (tooltipText != null && !tooltipText.isEmpty());

        if (tooltipVisible && cursorOverlay != null) {
            SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
            if (plot != null) {
                Rectangle2D plotArea = plot.getCursorsPlotArea();
                if (plotArea != null && !plotArea.contains(event.getX(), event.getY())) {
                    cursorOverlay.cursorVisible = false;
                    cursorOverlay.repaint();
                }
            }
        }

        return tooltipText;
    }

    @Override
    public void mouseDragged(MouseEvent event) {
        if (tooltipVisible) {
            SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
            if (plot != null) {
                Rectangle2D plotArea = plot.getCursorsPlotArea();
                if (plotArea != null && !plotArea.contains(event.getX(), event.getY())) {
                    if (cursorOverlay != null) {
                        cursorOverlay.cursorVisible = false;
                        cursorOverlay.repaint();
                    }
                    super.mouseDragged(event);
                    return;
                }
            }
        }

        super.mouseDragged(event);
    }

    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        if (controller.getDataset(NMADataType.NMA) != null) {
            NMADataset nmaDataset = nmaController.getDataset(NMADataType.NMA);
            nmaDataset.registerListener((SingleNMAPlot) getChart().getPlot());
            return new PropertyFilterPanel(nmaDataset, NMAPropertyID.MODE, NMAPropertyID.SPHERE_RADIUS, NMAPropertyID.SPHERE_RADIUS_CHANGE,
                    NMAPropertyID.SPHERE_OVERLAP, NMAPropertyID.SPHERE_FLUCTUATION, NMAPropertyID.SPHERE_ID);
        }
        return null;
    }

    public void debugSpatialIndex() {
        LOG_NMA.info("Sphere " + sphereHeaderIndex.getDebugInfo());
        LOG_NMA.info("Mode " + modeHeaderIndex.getDebugInfo());
        LOG_NMA.info("Current rendering panel in ThreadLocal: " + (RENDERING_PANEL.get() != null ? "Set" : "Null"));
    }
}
