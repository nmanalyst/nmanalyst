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
import java.util.Map.Entry;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.ChartRenderingInfo;
import org.jfree.chart.plot.Plot;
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

    // === NEW: Cursor enable/disable control ===
    private boolean cursorsEnabled = true;
    private boolean cursorsPreviouslyVisible = false;

    /**
     * Temporarily disables cursor rendering
     *
     * @return true if cursors were visible before disabling (for restoration)
     */
    public boolean disableCursors() {
        boolean wasVisible = cursorsEnabled;
        cursorsEnabled = false;

        // Hide cursor overlay immediately
        if (cursorOverlay != null) {
            cursorsPreviouslyVisible = cursorOverlay.cursorVisible;
            cursorOverlay.cursorVisible = false;
            cursorOverlay.repaint();
        }

        // Clear any existing cursor artifacts
        clearCursorArtifacts();

        return wasVisible;
    }

    /**
     * Re-enables cursor rendering
     *
     * @param restoreVisibility if true, restores previous cursor visibility
     * state
     */
    public void enableCursors(boolean restoreVisibility) {
        cursorsEnabled = true;

        // Optionally restore previous visibility
        if (restoreVisibility && cursorsPreviouslyVisible && cursorOverlay != null) {
            // Update cursor position if mouse is over chart
            Point mousePos = getMousePosition();
            if (mousePos != null) {
                cursorOverlay.updateCursorFromPoint(mousePos.x, mousePos.y);
            }
        }

        repaint();
    }

    /**
     * Simple enable cursors without restoration
     */
    public void enableCursors() {
        enableCursors(false);
    }

    /**
     * Check if cursors are currently enabled
     */
    public boolean areCursorsEnabled() {
        return cursorsEnabled;
    }

    /**
     * Spatial index for efficient mode header hit testing
     */
    private class ModeHeaderSpatialIndex {

        // Thread-safe list of header entries sorted by X position
        private final CopyOnWriteArrayList<ModeHeaderEntry> entries = new CopyOnWriteArrayList<>();

        // Generation counter to detect stale cache
        private volatile long generation = 0;
        private volatile long lastValidGeneration = -1;

        // Cache validity flags
        private volatile boolean cacheValid = false;
        private volatile Rectangle2D lastPlotArea = null;

        /**
         * Entry representing a mode header's spatial bounds
         */
        private class ModeHeaderEntry implements Comparable<ModeHeaderEntry> {

            final double xStart;
            final double xEnd;
            final IDataItem_OLD item;  // Can be NMA or other mode representation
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

        /**
         * Clear the spatial index
         */
        synchronized void clear() {
            entries.clear();
            cacheValid = false;
            generation++;
            LOG_NMA.debug("Mode header spatial index cleared (generation: " + generation + ")");
        }

        /**
         * Add a mode header to the index
         */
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

        /**
         * Finalize the index after all headers are added
         */
        synchronized void finalizeIndex(Rectangle2D plotArea) {
            if (entries.isEmpty()) {
                LOG_NMA.debug("No mode headers to index");
                return;
            }

            // Sort entries by X position for binary search
            Collections.sort(entries);

            cacheValid = true;
            lastValidGeneration = generation;
            lastPlotArea = plotArea == null ? null
                    : new Rectangle2D.Double(plotArea.getX(), plotArea.getY(),
                            plotArea.getWidth(), plotArea.getHeight());

            LOG_NMA.debug("Mode header index finalized with " + entries.size()
                    + " entries (generation: " + generation + ")");
        }

        /**
         * Find mode header at given screen coordinates
         */
        IDataItem_OLD findHeaderAt(double screenX, double screenY) {
            if (!cacheValid || entries.isEmpty()) {
                return null;
            }

            // Binary search for the entry containing this X coordinate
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
                    // X is within range, now check Y
                    if (screenY >= entry.bounds.getY()
                            && screenY <= entry.bounds.getY() + entry.bounds.getHeight()) {
                        return entry.item;
                    }
                    // X matches but Y doesn't - no hit
                    return null;
                }
            }

            return null;
        }

        /**
         * Get debug information about the index
         */
        String getDebugInfo() {
            return String.format("ModeHeaderIndex[valid=%b, entries=%d, gen=%d/%d]",
                    cacheValid, entries.size(), generation, lastValidGeneration);
        }
    }

    /**
     * Spatial index for efficient sphere header hit testing
     */
    private class SphereHeaderSpatialIndex {

        // Thread-safe list of header entries sorted by Y position
        private final CopyOnWriteArrayList<SphereHeaderEntry> entries = new CopyOnWriteArrayList<>();

        // Generation counter to detect stale cache
        private volatile long generation = 0;
        private volatile long lastValidGeneration = -1;

        // Cache validity flags
        private volatile boolean cacheValid = false;
        private volatile Rectangle2D lastPlotArea = null;

        /**
         * Entry representing a sphere header's spatial bounds
         */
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

            boolean containsY(double y) {
                return y >= yStart && y <= yEnd;
            }
        }

        /**
         * Clear the spatial index
         */
        synchronized void clear() {
            entries.clear();
            cacheValid = false;
            generation++;
            LOG_NMA.debug("Sphere header spatial index cleared (generation: " + generation + ")");
        }

        /**
         * Add a sphere header to the index
         */
        synchronized void addHeader(Rectangle2D bounds, DefaultStringDataItem item, int sphereIndex) {
            if (bounds == null || item == null) {
                return;
            }

            SphereHeaderEntry entry = new SphereHeaderEntry(
                    bounds.getY(),
                    bounds.getY() + bounds.getHeight(),
                    item,
                    sphereIndex,
                    bounds
            );

            entries.add(entry);
        }

        /**
         * Finalize the index after all headers are added
         */
        synchronized void finalizeIndex(Rectangle2D plotArea) {
            if (entries.isEmpty()) {
                LOG_NMA.debug("No sphere headers to index");
                return;
            }

            // Sort entries by Y position for binary search
            Collections.sort(entries);

            cacheValid = true;
            lastValidGeneration = generation;
            lastPlotArea = plotArea == null ? null
                    : new Rectangle2D.Double(plotArea.getX(), plotArea.getY(),
                            plotArea.getWidth(), plotArea.getHeight());

            LOG_NMA.debug("Sphere header index finalized with " + entries.size()
                    + " entries (generation: " + generation + ")");
        }

        /**
         * Find sphere header at given screen coordinates
         */
        DefaultStringDataItem findHeaderAt(double screenX, double screenY) {
            if (!cacheValid || entries.isEmpty()) {
                return null;
            }

            // Binary search for the entry containing this Y coordinate
            int low = 0;
            int high = entries.size() - 1;

            while (low <= high) {
                int mid = (low + high) >>> 1;
                SphereHeaderEntry entry = entries.get(mid);

                if (screenY < entry.yStart) {
                    high = mid - 1;
                } else if (screenY > entry.yEnd) {
                    low = mid + 1;
                } else {
                    // Y is within range, now check X
                    if (screenX >= entry.bounds.getX()
                            && screenX <= entry.bounds.getX() + entry.bounds.getWidth()) {
                        return entry.item;
                    }
                    // Y matches but X doesn't - no hit
                    return null;
                }
            }

            return null;
        }

        /**
         * Check if cache needs invalidation
         */
        boolean needsInvalidation(Rectangle2D currentPlotArea) {
            if (!cacheValid || lastPlotArea == null || currentPlotArea == null) {
                return true;
            }

            // Check if plot area has changed significantly (> 1 pixel difference)
            return Math.abs(lastPlotArea.getX() - currentPlotArea.getX()) > 1
                    || Math.abs(lastPlotArea.getY() - currentPlotArea.getY()) > 1
                    || Math.abs(lastPlotArea.getWidth() - currentPlotArea.getWidth()) > 1
                    || Math.abs(lastPlotArea.getHeight() - currentPlotArea.getHeight()) > 1;
        }

        /**
         * Get debug information about the index
         */
        String getDebugInfo() {
            return String.format("SphereHeaderIndex[valid=%b, entries=%d, gen=%d/%d]",
                    cacheValid, entries.size(), generation, lastValidGeneration);
        }
    }

    public SingleNMAPanel() {
        super(NMADataType.NMA, NMAController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);

        this.useShapeStreamingForSelection = false;

        // Setup components after initial layout
        addHierarchyListener(new HierarchyListener() {
            @Override
            public void hierarchyChanged(HierarchyEvent e) {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0
                        && isShowing() && !processedInitialLayout) {
                    setupCursorOverlay();
                    processedInitialLayout = true;
                }
            }
        });

        // === Initialize resize debounce timer ===
        resizeDebounceTimer = new Timer(RESIZE_DEBOUNCE_DELAY, e -> {
            SwingUtilities.invokeLater(() -> {
                invalidateBoundsCache("Resize debounce triggered");
                sphereHeaderIndex.clear(); // Clear spatial index on resize
                forceChartRedraw();
            });
        });
        resizeDebounceTimer.setRepeats(false);
    }

    /**
     * Get the current rendering panel from ThreadLocal context Used by
     * SingleNMAPlot during rendering
     */
    static SingleNMAPanel getCurrentRenderingPanel() {
        return RENDERING_PANEL.get();
    }

    /**
     * Notify the panel that sphere headers are being rendered This method
     * should be called by SingleNMAPlot during rendering
     */
    public void notifySphereHeaderRendered(Rectangle2D bounds, DefaultStringDataItem item, int sphereIndex) {
        sphereHeaderIndex.addHeader(bounds, item, sphereIndex);
    }

    /**
     * Notify the panel that mode headers are being rendered This method should
     * be called by SingleNMAPlot during rendering
     */
    public void notifyModeHeaderRendered(Rectangle2D bounds, IDataItem_OLD item) {
        modeHeaderIndex.addHeader(bounds, item);
    }

    /**
     * Notify the panel that rendering is starting
     */
    public void notifyRenderingStarted() {
        sphereHeaderIndex.clear();
        modeHeaderIndex.clear();
    }

    /**
     * Notify the panel that rendering is complete
     */
    public void notifyRenderingComplete(Rectangle2D plotArea) {
        sphereHeaderIndex.finalizeIndex(plotArea);
        modeHeaderIndex.finalizeIndex(plotArea);
    }

    @Override
    public void paint(Graphics g) {
        // === Ensure tooltip rendering doesn't affect cursor clipping ===
        Graphics2D g2d = (Graphics2D) g.create();

        // === Set rendering context for spatial index ===
        RENDERING_PANEL.set(this);
        try {

            // Get the actual bounds we should draw in
            Rectangle bounds = new Rectangle(0, 0, getWidth(), getHeight());

            // Get the chart area bounds
            if (getChart() != null && getChart().getPlot() instanceof SingleNMAPlot) {
                SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
                Rectangle2D plotArea = plot.getCursorsPlotArea();

                if (plotArea != null && !plotArea.isEmpty()) {
                    // Ensure nothing can draw below the plot area
                    bounds.height = (int) Math.min(bounds.height,
                            plotArea.getY() + plotArea.getHeight() + 5);
                }
            }

            // Set the clip
            g2d.setClip(bounds);

            try {
                // Do the actual painting with clipped graphics
                super.paint(g2d);
            } finally {
                g2d.dispose();
            }
        } finally {
            // === Clear rendering context ===
            RENDERING_PANEL.remove();
        }
    }

    // === Bounds invalidation method ===
    private void invalidateBoundsCache(String reason) {
        synchronized (boundsCacheLock) {
            boundsValid = false;
            cachedEffectivePlotArea = null;
            // Also invalidate sphere header cache
            sphereHeaderIndex.clear();
        }
    }

    // === Calculate effective plot area considering all constraints ===
    private Rectangle2D calculateEffectivePlotArea() {
        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
        if (plot == null) {
            return new Rectangle2D.Double();
        }

        // Get the base plot area
        Rectangle2D basePlotArea = plot.getCursorsPlotArea();
        if (basePlotArea == null || basePlotArea.isEmpty()) {
            return new Rectangle2D.Double();
        }

        // Calculate available width considering filter panel
        double effectiveWidth = basePlotArea.getWidth();
        double effectiveX = basePlotArea.getX();

        // Check if filter panel is visible and adjust
        if (isFilterPanelVisible()) {
            int filterWidth = getFilterPanelWidth();
            effectiveWidth = Math.max(0, effectiveWidth - filterWidth);
        }

        // Apply safety margins to prevent edge overflow
        double safetyMargin = 2.0; // pixels
        effectiveWidth = Math.max(0, effectiveWidth - safetyMargin);

        Rectangle2D effectiveArea = new Rectangle2D.Double(
                effectiveX,
                basePlotArea.getY(),
                effectiveWidth,
                basePlotArea.getHeight()
        );

        return effectiveArea;
    }

    // === Get cached or recalculated effective plot area ===
    public Rectangle2D getEffectivePlotArea() {
        synchronized (boundsCacheLock) {
            // Check if cache is valid
            Dimension currentSize = getSize();
            boolean filterVisible = isFilterPanelVisible();

            boolean sizeChanged = lastComponentSize == null
                    || !lastComponentSize.equals(currentSize);
            boolean filterStateChanged = lastFilterPanelState != filterVisible;

            if (!boundsValid || sizeChanged || filterStateChanged || cachedEffectivePlotArea == null) {
                // Recalculate bounds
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
            // Create overlay panel
            cursorOverlay = new CursorOverlay();
            cursorOverlay.setOpaque(false);

            // Get our parent container
            Container parent = getParent();
            if (parent == null) {
                return;
            }

            // Add the overlay to the same parent, positioned on top of this panel
            parent.add(cursorOverlay);
            parent.setComponentZOrder(cursorOverlay, parent.getComponentZOrder(this));

            // Position overlay to match this panel
            Rectangle bounds = getBounds();
            cursorOverlay.setBounds(bounds);

            // === Enhanced component listener ===
            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    if (cursorOverlay != null) {
                        cursorOverlay.setBounds(getBounds());
                        cursorOverlay.revalidate();

                        // === Trigger bounds recalculation with debounce ===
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
        // === Set rendering context for spatial index ===
        RENDERING_PANEL.set(this);
        try {
            // Capture the actual chart area before painting
            if (getChart() != null && getChart().getPlot() instanceof SingleNMAPlot) {
                ChartRenderingInfo info = getChartRenderingInfo();
                if (info != null && info.getPlotInfo() != null) {
                    actualChartArea = info.getPlotInfo().getDataArea();
                    chartAreaValid = true;
                }
            }

            super.paintComponent(g);
        } finally {
            // === Clear rendering context ===
            RENDERING_PANEL.remove();
        }
    }

    // === Override hideFilterPanel to invalidate bounds ===
    @Override
    protected void hideFilterPanel() {
        super.hideFilterPanel();
        invalidateBoundsCache("Filter panel hidden");
        // Allow layout update before redrawing
        SwingUtilities.invokeLater(this::forceChartRedraw);
    }

    // === Helper methods for filter panel state ===
    private boolean isFilterPanelVisible() {
        return filterPanel != null && filterPanel.isVisible() && filterPanel.getParent() != null;
    }

    private int getFilterPanelWidth() {
        if (isFilterPanelVisible()) {
            // Use actual width if available, otherwise use default
            return filterPanel.getWidth() > 0 ? filterPanel.getWidth() : PropertyFilterPanel.WIDTH;
        }
        return 0;
    }

    /**
     * Add a hook for cursor reset on cell selection
     */
    public void setSphereSelectionFromNmaPanel(DefaultStringDataItem tempItem) {
        // Toggle the selection state first
        tempItem.toggleSelect();

        // Now proceed with the logic based on the new state
        if (tempItem.isSelected()) {
            nmaController.addActiveSphereId(Double.parseDouble(tempItem.getName()));
        } else {
            nmaController.removeActiveSphereId(Double.parseDouble(tempItem.getName()));
        }

        // Update COMBINE view if needed
        if (nmaController.getDataset(NMADataType.COMBINE) != null) {
            WindowManager wm = Lookup.getDefault().lookup(WindowManager.class);
            CombineNMATopComponent tc = (CombineNMATopComponent) wm.findTopComponent("CombineNMATopComponent");
            if (tc != null && tc.getCombineNMAPanel1() != null) {
                CombineNMAPlot combPlot = (CombineNMAPlot) tc.getCombineNMAPanel1().getChart().getPlot();
                combPlot.getShapes().stream().forEach((AbstractDataItemShape combShape) -> {
                    if (combShape.getDataItem() instanceof DefaultStringDataItem) {
                        DefaultStringDataItem tempCombItem = (DefaultStringDataItem) combShape.getDataItem();
                        if (tempCombItem.getName().equals(tempItem.getName())) {
                            // Sync the selection state
                            tempCombItem.setSelection(tempItem.isSelected());
                        }
                    }
                });
                nmaController.getDataset(NMADataType.COMBINE).repaintJFreeChart();
            }
        }
    }

    /**
     * Handle mode (column) header selection
     */
    public void setModeSelectionFromNmaPanel(IDataItem_OLD modeItem) {
        // Toggle the selection state first
        modeItem.toggleSelect();

        // Handle mode-specific logic based on the item type
        if (modeItem instanceof NMA) {
            NMA nma = (NMA) modeItem;
            LOG_NMA.debug("Mode header clicked: " + nma.getName() + " (selected: " + nma.isSelected() + ")");

            // TODO: Add your mode selection logic here
            // For example:
            // - Update active mode in controller
            // - Synchronize with other views
            // - Trigger mode-specific visualizations
            // Force chart repaint to show selection change
            if (nmaController.getDataset(NMADataType.NMA) != null) {
                nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
            }
        } else {
            LOG_NMA.debug("Non-NMA mode header clicked: " + modeItem.getClass().getSimpleName());
        }
    }

    // === Override actionPerformed to catch filter panel events ===
    @Override
    public void actionPerformed(ActionEvent event) {
        // Let parent handle the action first
        super.actionPerformed(event);

        // Check if this was a filter panel toggle
        if (SHOW_FILTERS.equals(event.getActionCommand())) {
            // Schedule bounds invalidation after filter panel layout
            SwingUtilities.invokeLater(() -> {
                invalidateBoundsCache("Filter panel toggled");
                forceChartRedraw();
            });
        }
    }

    // === Helper method to adjust plot area for filter panel ===
    private Rectangle2D adjustPlotAreaForFilterPanel(Rectangle2D plotArea) {
        if (plotArea == null) {
            return new Rectangle2D.Double();
        }

        // Start with original area
        double x = plotArea.getX();
        double y = plotArea.getY();
        double width = plotArea.getWidth();
        double height = plotArea.getHeight();

        // Adjust for filter panel if visible
        if (isFilterPanelVisible()) {
            // The filter panel reduces the available width
            // We need to clip the plot area to not extend under the filter
            int filterWidth = getFilterPanelWidth();

            // Calculate the maximum x-coordinate considering panel bounds
            double panelWidth = getWidth();
            double maxPlotRight = panelWidth - filterWidth - 10; // 10px safety margin

            // If plot extends beyond available area, reduce its width
            if (x + width > maxPlotRight) {
                width = Math.max(0, maxPlotRight - x);
            }
        }

        return new Rectangle2D.Double(x, y, width, height);
    }

    // === Clear cursor artifacts on state changes ===
    private void clearCursorArtifacts() {
        // Clear any lingering cursor drawings
        if (cursorOverlay != null) {
            cursorOverlay.cursorVisible = false;
            cursorOverlay.repaint();
        }

        // Force clear the plot cursors too
        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
        if (plot != null) {
            clearAllJFreeChartCursors(plot);
            fireChartChangeEvent();
        }

        // Force full component repaint to clear artifacts
        repaint();

        // Repaint parent to clear any overflow
        if (getParent() != null) {
            getParent().repaint();
        }
    }

    /**
     * Enhanced mouseClicked using spatial index for sphere headers
     */
    @Override
    public void mouseClicked(MouseEvent event) {
        // Store mouse position
        lastMousePosition.setLocation(event.getPoint());

        // Clear any existing artifacts before processing
        clearCursorArtifacts();

        // Check if this is a CTRL+click (selection)
        int modifiers = event.getModifiers();
        boolean isSelectionClick = (modifiers & selectionMask) == selectionMask;
        boolean handledBySpatialIndex = false;

        if (isSelectionClick) {
            // First try sphere header (Y-axis)
            DefaultStringDataItem sphereHeader = sphereHeaderIndex.findHeaderAt(
                    lastMousePosition.x, lastMousePosition.y);

            if (sphereHeader != null) {
                // Found a sphere header efficiently!
                LOG_NMA.debug("Sphere header found via spatial index: " + sphereHeader.getName());
                setSphereSelectionFromNmaPanel(sphereHeader);
                handledBySpatialIndex = true;
            } else {
                // Try mode header (X-axis)
                IDataItem_OLD modeHeader = modeHeaderIndex.findHeaderAt(
                        lastMousePosition.x, lastMousePosition.y);

                if (modeHeader != null) {
                    // Found a mode header efficiently!
                    LOG_NMA.debug("Mode header found via spatial index: "
                            + (modeHeader instanceof NMA ? ((NMA) modeHeader).getName() : modeHeader.getClass().getSimpleName()));
                    setModeSelectionFromNmaPanel(modeHeader);
                    handledBySpatialIndex = true;
                } else {
                    LOG_NMA.debug("No header found via spatial index at ("
                            + lastMousePosition.x + ", " + lastMousePosition.y + ")");
                }
            }
        }

        // Only call super.mouseClicked() if:
        // 1. It's not a selection click, OR
        // 2. It's a selection click but not on any header
        if (!isSelectionClick || !handledBySpatialIndex) {
            // For non-selection clicks, always call super
            // For selection clicks NOT on headers, call super (but this will be expensive)
            super.mouseClicked(event);
        }

        // Apply state machine logic for cursor management
        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();

        if (cursorState == CursorState.NORMAL || cursorState == CursorState.COOLDOWN) {
            // Cancel any pending timers
            if (cursorStateTimer != null && cursorStateTimer.isRunning()) {
                cursorStateTimer.stop();
            }

            // Transition to CLICKED state
            cursorState = CursorState.CLICKED;
            stateChangeTime = System.currentTimeMillis();
            updateCursorOverlayVisibility();

            // Clear JFreeChart cursors immediately
            if (plot != null) {
                clearAllJFreeChartCursors(plot);
            }

            // Force immediate repaints to clear artifacts
            repaint();

            // Schedule transition to RESETTING state
            cursorStateTimer = new Timer(RESET_DELAY, e -> {
                // Transition to RESETTING state
                cursorState = CursorState.RESETTING;
                stateChangeTime = System.currentTimeMillis();
                updateCursorOverlayVisibility();

                // Restore cursor overlay
                if (cursorOverlay != null) {
                    cursorOverlay.updateCursorFromPoint(lastMousePosition.x, lastMousePosition.y);
                    cursorOverlay.repaint();
                }

                // Schedule transition to COOLDOWN state
                cursorStateTimer = new Timer(COOLDOWN_PERIOD, e2 -> {
                    cursorState = CursorState.COOLDOWN;
                    stateChangeTime = System.currentTimeMillis();
                    updateCursorOverlayVisibility();

                    // Schedule transition back to NORMAL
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

    /**
     * Get plot instance for spatial index integration
     */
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

        public CursorOverlay() {
            setOpaque(false);
            setLayout(null);
        }

        @Override
        protected void paintComponent(Graphics g) {
            // === NEW: Don't draw if cursors are disabled ===
            if (!cursorsEnabled) {
                super.paintComponent(g);
                return;
            }

            // === Create a defensive copy of graphics to ensure isolation ===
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

                // === CRITICAL: Get the ACTUAL plot area, not just cursorsPlotArea ===
                Rectangle2D plotArea = plot.getCursorsPlotArea();
                if (plotArea == null || plotArea.isEmpty()) {
                    return;
                }

                // === Adjust plot area for filter panel ===
                Rectangle2D effectivePlotArea = adjustPlotAreaForFilterPanel(plotArea);

                // === CRITICAL: Set strict clipping to prevent artifacts ===
                Shape existingClip = g2d.getClip();

                // Create intersection of current clip and effective plot area
                Rectangle2D clipBounds = new Rectangle2D.Double(
                        effectivePlotArea.getX(),
                        effectivePlotArea.getY(),
                        effectivePlotArea.getWidth(),
                        effectivePlotArea.getHeight()
                );

                // If there's an existing clip, intersect with it
                if (existingClip != null) {
                    Area clipArea = new Area(existingClip);
                    clipArea.intersect(new Area(clipBounds));
                    g2d.setClip(clipArea);
                } else {
                    g2d.setClip(clipBounds);
                }

                // === NEW: Additional safety check - don't draw if cursor extends beyond bounds ===
                if (!effectivePlotArea.contains(cursorCell)) {
                    // Check if at least part of cursor is in bounds
                    Rectangle2D intersection = effectivePlotArea.createIntersection(cursorCell);
                    if (intersection.isEmpty()) {
                        return; // Cursor completely outside bounds
                    }
                }

                // Draw cursor lines with strict bounds checking
                g2d.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2d.setColor(Color.BLACK);

                // Draw only the parts within bounds
                double leftX = Math.max(cursorCell.x, effectivePlotArea.getX());
                double rightX = Math.min(cursorCell.x + cursorCell.width,
                        effectivePlotArea.getX() + effectivePlotArea.getWidth());
                double topY = Math.max(cursorCell.y, effectivePlotArea.getY());
                double bottomY = Math.min(cursorCell.y + cursorCell.height,
                        effectivePlotArea.getY() + effectivePlotArea.getHeight());

                // Vertical lines - ensure they don't extend beyond bounds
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

                // Horizontal lines - ensure they don't extend beyond bounds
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
                // === CRITICAL: Always dispose of the graphics copy ===
                g2d.dispose();
            }
        }

        /**
         * Update cursor position with filter panel awareness
         */
        public void updateCursorFromPoint(double x, double y) {
            // === NEW: Don't update if cursors are disabled ===
            if (!cursorsEnabled) {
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

            // === Adjust for filter panel ===
            Rectangle2D effectivePlotArea = adjustPlotAreaForFilterPanel(plotArea);

            // Check if point is in valid chart area
            if (effectivePlotArea.contains(x, y)) {
                cursorVisible = true;

                // Calculate cell coordinates
                double cellWidth = plot.getBLOCK_WIDTH();
                double cellHeight = plot.getBLOCK_HEIGHT();

                // Calculate position relative to effective area
                double relativeX = x - effectivePlotArea.getX();
                double relativeY = y - effectivePlotArea.getY();

                // Calculate cell indices
                int cellXIndex = (int) Math.floor(relativeX / cellWidth);
                int cellYIndex = (int) Math.floor(relativeY / cellHeight);

                // Clamp indices to valid range
                int maxXCells = (int) Math.floor(effectivePlotArea.getWidth() / cellWidth);
                int maxYCells = (int) Math.floor(effectivePlotArea.getHeight() / cellHeight);

                cellXIndex = Math.max(0, Math.min(cellXIndex, maxXCells - 1));
                cellYIndex = Math.max(0, Math.min(cellYIndex, maxYCells - 1));

                // Calculate actual cell position
                double cellX = effectivePlotArea.getX() + cellXIndex * cellWidth;
                double cellY = effectivePlotArea.getY() + cellYIndex * cellHeight;

                // Update cursor cell
                cursorCell.setRect(cellX, cellY, cellWidth, cellHeight);

                // Throttle repaints
                long currentTime = System.currentTimeMillis();
                if (currentTime - lastRepaintTime > REPAINT_THROTTLE_MS) {
                    repaint();
                    lastRepaintTime = currentTime;
                }
            } else {
                // Hide cursors when mouse exits chart area
                if (cursorVisible) {
                    cursorVisible = false;
                    repaint();
                }
            }
        }
    }

    /**
     * Forces a full chart redraw
     */
    public void forceChartRedraw() {
        // Set ThreadLocal context for redraws triggered outside paint cycle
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

    /**
     * {@inheritDoc}
     */
    @Override
    protected Plot generatePlot(IMatrixDataset dataset) {
        SingleNMAPlot plot = new SingleNMAPlot(dataset);
        // Establish reference for spatial index integration
        plot.setParentPanel(this);
        return plot;
    }

    // === Override mouseExited to clear cursors when leaving panel ===
    @Override
    public void mouseExited(MouseEvent e) {
        super.mouseExited(e);

        // Hide cursor overlay
        if (cursorOverlay != null) {
            cursorOverlay.cursorVisible = false;
            cursorOverlay.repaint();
        }

        // Clear any artifacts
        clearCursorArtifacts();
    }

    // Add these fields to track cursor reset state
    private boolean cursorResetInProgress = false;
    private Timer cursorRestorationTimer = null;

    /**
     * Helper method to clear all JFreeChart cursors
     */
    private void clearAllJFreeChartCursors(SingleNMAPlot plot) {
        try {
            // Move cursors way off-screen
            plot.getCursorVertLeft().setValue(-9999);
            plot.getCursorHorizontalDown().setValue(-9999);

            // Try to access and clear other cursors if available
            try {
                plot.getCursorVertRight().setValue(-9999);
                plot.getCursorHorizontalUp().setValue(-9999);
            } catch (Exception ex) {
                // Ignore if these methods aren't available
            }
        } catch (Exception ex) {
            LOG_NMA.warn("Error clearing JFreeChart cursors: " + ex.getMessage());
        }
    }

    /**
     * Override to prevent chart redraws during cursor movements
     */
    @Override
    public void fireChartChangeEvent() {
        // Check if this is called from mouse movement methods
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
            // For mouse movements, update cursor overlay but skip chart redraw
            if (cursorOverlay != null) {
                cursorOverlay.repaint();
            }
            return;
        }

        // For all other events, set ThreadLocal and proceed with normal chart change
        RENDERING_PANEL.set(this);
        try {
            super.fireChartChangeEvent();
        } finally {
            RENDERING_PANEL.remove();
        }
    }

    /**
     * State-aware mouseMoved implementation
     */
    @Override
    public void mouseMoved(MouseEvent event) {
        // Always track position
        lastMousePosition.setLocation(event.getPoint());

        // Call super for other behavior
        super.mouseMoved(event);

        // Only update cursors if enabled
        if (!cursorsEnabled) {
            return;
        }

        // Apply state machine logic for cursor updates
        switch (cursorState) {
            case NORMAL:
                // Normal cursor behavior
                if (cursorOverlay != null) {
                    cursorOverlay.updateCursorFromPoint(event.getX(), event.getY());
                    cursorOverlay.repaint();
                }
                break;

            case CLICKED:
                // Block cursor updates when clicked
                break;

            case RESETTING:
                // Block cursor updates during reset
                break;

            case COOLDOWN:
                // Throttled cursor updates during cooldown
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

    /**
     * Update CursorOverlay visibility based on state
     */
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
                                                    //NMAController.getDefault().computeCompositionChart_Auto(nma.getNmas().getNMAResult().getStructure());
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
                } else {
                    // JFreeChart not supported yet
                }
            }
        });
    }

// === MODIFIED: Override getToolTipText to track tooltip state ===
    @Override
    public String getToolTipText(MouseEvent event) {
        ((ChartPanel) this).setDismissDelay(3000);
        ((ChartPanel) this).setReshowDelay(1000);

        String tooltipText = super.getToolTipText(event);

        // Track tooltip visibility
        tooltipVisible = (tooltipText != null && !tooltipText.isEmpty());

        // If tooltip is visible but mouse is outside chart area, suppress cursor updates
        if (tooltipVisible && cursorOverlay != null) {
            SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
            if (plot != null) {
                Rectangle2D plotArea = plot.getCursorsPlotArea();
                if (plotArea != null && !plotArea.contains(event.getX(), event.getY())) {
                    // Hide cursor when tooltip drags outside bounds
                    cursorOverlay.cursorVisible = false;
                    cursorOverlay.repaint();
                }
            }
        }

        return tooltipText;
    }

    // === Override mouseDragged to handle tooltip dragging ===
    @Override
    public void mouseDragged(MouseEvent event) {
        // If tooltip is visible and we're dragging outside bounds, don't update cursors
        if (tooltipVisible) {
            SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
            if (plot != null) {
                Rectangle2D plotArea = plot.getCursorsPlotArea();
                if (plotArea != null && !plotArea.contains(event.getX(), event.getY())) {
                    // Suppress cursor updates when dragging tooltip outside bounds
                    if (cursorOverlay != null) {
                        cursorOverlay.cursorVisible = false;
                        cursorOverlay.repaint();
                    }
                    // Still process other drag events
                    super.mouseDragged(event);
                    return;
                }
            }
        }

        // Normal processing
        super.mouseDragged(event);
    }

    /**
     * {@inheritDoc}
     */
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

    /**
     * Debug method to print spatial index state
     */
    public void debugSpatialIndex() {
        LOG_NMA.info("Sphere " + sphereHeaderIndex.getDebugInfo());
        LOG_NMA.info("Mode " + modeHeaderIndex.getDebugInfo());
        LOG_NMA.info("Current rendering panel in ThreadLocal: " + (RENDERING_PANEL.get() != null ? "Set" : "Null"));
    }
}
