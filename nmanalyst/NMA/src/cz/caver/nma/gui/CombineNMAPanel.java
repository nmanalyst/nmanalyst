package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.Map;
import javax.swing.SwingUtilities;
import org.jfree.chart.ChartMouseEvent;
import org.jfree.chart.ChartMouseListener;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.entity.ChartEntity;
import org.jfree.chart.plot.Plot;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Panel hosting the Combined NMA chart plus a compact readout label above it.
 * <p>
 * The readout displays the phase-list form (e.g. {@code [13, -14, 15]}) of the
 * combination currently under the mouse in the column-header row. When nothing
 * is hovered, it falls back to the selected combination, and then to a
 * placeholder (em-dash) when neither exists.
 *
 * @author Jan Byska
 */
public class CombineNMAPanel extends MatrixPanel<NMACombinationDataset, NMAController> {

    private static final Log LOG_CNMV = new Log(Functions.class);

    private final NMAController nmaController;

    private CombineNMACursorOverlay cursorOverlay;

    /**
     * Edge-trigger guard for the post-super-paintComponent cleanup hook.
     * Initialised to {@code true} (the optimistic default) so that the very
     * first paint with no renderable data still produces a hideCursor()
     * call, while subsequent frames in the same no-data state do not.
     *
     * <p>Without this, the panel would call {@code hideCursor()} on every
     * single paintComponent invocation while the chart sits in a no-data
     * state. {@code hideCursor()} triggers its own narrow repaint, which
     * would re-enter paintComponent (or at minimum the overlay's paint),
     * potentially producing a feedback loop and unnecessary repaint churn.
     * The flag flips to {@code false} the first time we see no renderable
     * data, and only flips back to {@code true} once the dataset becomes
     * renderable again -- so hideCursor() runs exactly once per transition.</p>
     */
    private boolean lastFrameWasRenderable = true;

    /**
     * [CURSOR-DEBUG] State-transition guards so the high-frequency
     * mouseMoved / paintComponent paths log only on actual state changes.
     */
    private Boolean lastMouseGateLogged = null;
    private Boolean lastPaintGateLogged = null;

    public CombineNMAPanel() {
        super(NMADataType.COMBINE, NMAController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);

        addChartMouseListener(new ChartMouseListener() {
            @Override
            public void chartMouseMoved(ChartMouseEvent event) {
                if (!(getChart() != null && getChart().getPlot() instanceof CombineNMAPlot)) {
                    return;
                }
                CombineNMAPlot plot = (CombineNMAPlot) getChart().getPlot();

                ChartEntity entity = event.getEntity();
                NMACombination newHover = null;
                if (entity instanceof SimpleDataItemCombineNMALabelShape) {
                    SimpleDataItemCombineNMALabelShape hdr = (SimpleDataItemCombineNMALabelShape) entity;
                    if (hdr.getDataItem() instanceof NMACombination) {
                        newHover = (NMACombination) hdr.getDataItem();
                    }
                }

                if (newHover != plot.getHoveredCombination()) {
                    plot.setHoveredCombination(newHover);
                    // Update only the readout, not the whole chart.
                    // The readout lives on CombineNMATopComponent; find it and update directly.
                    Container c = SwingUtilities.getAncestorOfClass(
                            CombineNMATopComponent.class, CombineNMAPanel.this);
                    if (c instanceof CombineNMATopComponent) {
                        ((CombineNMATopComponent) c).updateCombinationReadout();
                    }
                }
            }

            @Override
            public void chartMouseClicked(ChartMouseEvent event) {
                // Not needed for hover tracking.
            }
        });
    }

    public void forceChartRedraw() {
        fireChartChangeEvent();
        repaint();
    }

    /**
     * Live check of whether the chart currently has data worth drawing
     * cursors over. Mirrors the same primitive used in {@code SingleNMAPanel}
     * but targets the COMBINE dataset rather than the NMA one.
     *
     * <p>Called at every overlay-update entry point and at the panel's
     * post-paint cleanup hook, so that when the active combination dataset
     * is cleared or replaced (typical when the user changes selection so
     * the cached chart is invalidated, or switches to a context with no
     * computed combinations), the cursor overlay disappears immediately --
     * even if the chart panel has not been redrawn since the dataset
     * changed.</p>
     *
     * <p>Crucial that this be a live check, not a value cached at
     * {@code CombineNMAPlot.draw()} time. The cursor overlay paints on
     * its own narrow repaint cycle (see the comment in
     * {@link #mouseMoved(MouseEvent)}: the chart buffer is reused and the
     * overlay layer alone is invalidated when the cursor moves), which
     * means any flag set during the chart's last full paint goes stale
     * the moment the controller's dataset changes between paints.</p>
     *
     * @return {@code true} if the controller's COMBINE dataset is non-null
     *         and has at least one data item; {@code false} otherwise (in
     *         which case the overlay must be hidden)
     */
    private boolean isChartDataCurrentlyRenderable() {
        if (nmaController == null) {
            return false;
        }
        NMACombinationDataset ds
                = (NMACombinationDataset) nmaController.getDataset(NMADataType.COMBINE);
        if (ds == null) {
            return false;
        }
        return ds.getDataItems() != null && !ds.getDataItems().isEmpty();
    }

    @Override
    protected Plot generatePlot(IMatrixDataset dataset) {
        CombineNMAPlot plot = new CombineNMAPlot(dataset);

        // Remove any previous overlay — generatePlot() can be invoked more
        // than once if the dataset is rebuilt. Without this guard, stale
        // overlays would accumulate on the ChartPanel.
        if (cursorOverlay != null) {
            removeOverlay(cursorOverlay);
        }

        cursorOverlay = new CombineNMACursorOverlay(plot);
        addOverlay(cursorOverlay);
        return plot;
    }

    /**
     * Post-super-paintComponent cleanup hook.
     *
     * <p>The combine cursor overlay is registered with the ChartPanel via
     * {@link ChartPanel#addOverlay}, so its {@code paintOverlay} is invoked
     * automatically as part of the chart's paint cycle inside
     * {@code super.paintComponent(g)}. If the dataset became
     * null/empty between the previous frame and this one (e.g. the user
     * changed selection causing the combine dataset to be invalidated),
     * the overlay still holds its last-frame cursor state and will paint
     * cursor lines over the no-data placeholder. We can't reach into the
     * overlay's internal state from here, but we can flip it to "hidden"
     * via the public {@code hideCursor()} call, which schedules a narrow
     * overlay repaint that will clear the stale lines on the next frame.</p>
     *
     * <p>Edge-triggered: the call fires only on the
     * renderable -> not-renderable transition, not on every paint while
     * the chart stays in a no-data state. Without this guard, every paint
     * in the no-data state would call {@code hideCursor()}, which in turn
     * triggers an overlay repaint -- a feedback loop.</p>
     */
    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);

        boolean renderable = isChartDataCurrentlyRenderable();

        // [CURSOR-DEBUG] state-transition log; quiet on repeated identical
        // frames.
        if (lastPaintGateLogged == null || lastPaintGateLogged != renderable) {
            LOG_CNMV.info("[CURSOR-DEBUG] CNMV panel.paintComponent post-super: "
                    + "isChartDataCurrentlyRenderable=" + renderable
                    + ", lastFrameWasRenderable=" + lastFrameWasRenderable);
            lastPaintGateLogged = renderable;
        }

        if (lastFrameWasRenderable && !renderable && cursorOverlay != null) {
            LOG_CNMV.info("[CURSOR-DEBUG] CNMV panel.paintComponent: data became "
                    + "non-renderable, forcing cursor overlay to hide");
            cursorOverlay.hideCursor();
        }
        lastFrameWasRenderable = renderable;
    }

    @Override
    public void mouseClicked(MouseEvent event) {
        // Ctrl+left-click on a y-axis sphere header toggles that sphere's
        // selection — the mirror of SingleNMAPanel.mouseClicked. selectionMask
        // is inherited from AbstractVisPanel (Ctrl on non-mac, Alt on mac).
        boolean isSelectionClick = (event.getModifiers() & selectionMask) == selectionMask;

        if (isSelectionClick && getChart() != null
                && getChart().getPlot() instanceof CombineNMAPlot) {
            CombineNMAPlot plot = (CombineNMAPlot) getChart().getPlot();
            DefaultStringDataItem sphereHeader
                    = hitTestSphereHeaders(plot, event.getX(), event.getY());
            if (sphereHeader != null) {
                LOG_CNMV.debug("CNMV selection click: sphere row header "
                        + sphereHeader.getName() + " at ("
                        + event.getX() + ", " + event.getY() + ")");
                if (cursorOverlay != null) {
                    cursorOverlay.hideCursor();
                }
                setSphereSelectionFromCombinePanel(sphereHeader);
                return;
            }

            // Column headers. Handled here rather than left to
            // AbstractVisPanel's shape-streaming filter so the outcome is
            // recorded either way. Toggling the item is what the streaming
            // filter did, so behaviour is unchanged for a hit -- but we must
            // NOT also fall through to super afterwards, or the item would be
            // toggled twice and the selection would never take.
            NMACombination columnHeader
                    = hitTestColumnHeaders(plot, event.getX(), event.getY());
            if (columnHeader != null) {
                LOG_CNMV.debug("CNMV selection click: column header "
                        + columnHeader + " at (" + event.getX() + ", "
                        + event.getY() + ") -- toggling selection, which starts"
                        + " the chart-based trajectory when it selects");
                if (cursorOverlay != null) {
                    cursorOverlay.hideCursor();
                }
                columnHeader.toggleSelect();
                // The conformer readout and the trajectory button are both driven
                // by which column is selected, so they have to be refreshed on the
                // same gesture that changes it.
                //
                // AFTER the toggle, and via invokeLater, because
                // NMACombination.onSelectionChanged resolves the exclusivity — it
                // clears the previously selected column — inside its OWN
                // invokeLater. Reading the selection synchronously here would see
                // the old column still flagged as selected and read out ITS peak.
                SwingUtilities.invokeLater(this::refreshConformerReadout);
                return;
            }
            // WHAT THIS return SKIPS, and why each is safe for a header hit.
            // super.mouseClicked reaches AbstractVisPanel (the shape-streaming
            // toggle we are replacing) and then ChartPanel, which does exactly
            // three things:
            //   1. sets this.anchor -- crosshair state. AbstractVisPlot.draw
            //      receives the anchor and never reads it, and nothing here
            //      calls getAnchor(). No loss.
            //   2. chart.setNotify(true) -- forces a repaint BEFORE the toggle,
            //      i.e. of the pre-toggle state. The post-toggle repaint comes
            //      from fireDataItemSelectionChangedEvent regardless, so
            //      skipping it removes a stale paint rather than a needed one.
            //   3. notifies ChartMouseListeners. The only one registered here
            //      is this panel's own, whose chartMouseClicked is empty; hover
            //      runs through chartMouseMoved, which is untouched.
            // THE ONE WAY THIS COULD BITE: register a ChartMouseListener that
            // acts on clicks and it will silently never fire for a sphere-row
            // or column-header hit, because both branches return above. Move
            // the notification out of super, or drop the early return and
            // suppress only the duplicate toggle, if that ever changes.
            // Cell and empty-space clicks are unaffected -- they fall through.
        }

        // A selection click that hit neither axis used to be completely silent
        // in this panel: no log line, no status text, nothing. That silence is
        // what made a missing [CONFORMER_PROVENANCE] record unattributable --
        // "not attempted" and "attempted and missed" produced identical logs.
        if (isSelectionClick) {
            LOG_CNMV.debug("CNMV selection click hit no header at ("
                    + event.getX() + ", " + event.getY() + "); modifiers held: "
                    + SelectionGesture.describeModifiers(event.getModifiers()));
            StatusDisplayer.getDefault().setStatusText(
                    "No chart header at this position. " + SelectionGesture.gesture()
                    + " a column header along the top to build a trajectory, or a"
                    + " sphere label to the right of the chart to select a row.");
        } else {
            // The mask was not satisfied at all. On macOS the selection
            // modifier is Option, NOT Ctrl -- Ctrl+click is turned into a popup
            // trigger by the OS and can never select. Say so rather than
            // ignoring the click, because the user has no other feedback.
            CombineNMAPlot plot = getChart() != null
                    && getChart().getPlot() instanceof CombineNMAPlot
                            ? (CombineNMAPlot) getChart().getPlot() : null;
            if (plot != null && hitTestColumnHeaders(plot, event.getX(), event.getY()) != null) {
                LOG_CNMV.debug("CNMV click on a column header WITHOUT the selection"
                        + " modifier (held: "
                        + SelectionGesture.describeModifiers(event.getModifiers())
                        + ", required: " + SelectionGesture.modifierName()
                        + ") -- ignored");
                StatusDisplayer.getDefault().setStatusText(
                        "Use " + SelectionGesture.gesture() + " on a column header to"
                        + " select it and compute its trajectory.");
            }
        }

        super.mouseClicked(event);
    }

    /**
     * Asks the owning TopComponent to re-read the selected column's conformer
     * amplitude, the same way hover already asks it to re-read the combination
     * readout. Silent when the panel is not inside one.
     */
    private void refreshConformerReadout() {
        Container c = SwingUtilities.getAncestorOfClass(
                CombineNMATopComponent.class, CombineNMAPanel.this);
        if (c instanceof CombineNMATopComponent) {
            ((CombineNMATopComponent) c).updateConformerReadout();
        }
    }

    /**
     * Returns the sphere row-header item whose bounds contain the given point,
     * or {@code null} if the point is not over any sphere header.
     */
    private DefaultStringDataItem hitTestSphereHeaders(CombineNMAPlot plot, double x, double y) {
        return hitTestSphereBounds(plot.getRowHeaderBounds(), x, y);
    }

    /**
     * Pure linear-scan hit-test over a row-header bounds map: returns the first
     * sphere item (in iteration order) whose rectangle contains {@code (x, y)},
     * or {@code null} if none do. Extracted as a static helper so the geometry
     * can be unit-tested without a chart or NetBeans runtime.
     */
    static DefaultStringDataItem hitTestSphereBounds(
            Map<DefaultStringDataItem, Rectangle2D> bounds, double x, double y) {
        return hitTestBounds(bounds, x, y);
    }

    /**
     * Returns the column-header combination whose bounds contain the given
     * point, or {@code null} if the point is not over any column header.
     * <p>
     * Column headers were previously selected only by
     * {@code AbstractVisPanel.mouseClicked}'s shape-streaming filter, which
     * reports neither a hit nor a miss. Hit-testing them here, the same way the
     * sphere row headers already are, is what makes the gesture observable.
     */
    private NMACombination hitTestColumnHeaders(CombineNMAPlot plot, double x, double y) {
        return hitTestBounds(plot.getColumnHeaderBounds(), x, y);
    }

    /**
     * Pure linear-scan hit-test over a header bounds map: returns the first
     * item (in iteration order) whose rectangle contains {@code (x, y)}, or
     * {@code null} if none do. Static and generic so both header axes share one
     * implementation and the geometry can be unit-tested without a chart or
     * NetBeans runtime.
     */
    static <T> T hitTestBounds(Map<T, Rectangle2D> bounds, double x, double y) {
        if (bounds == null || bounds.isEmpty()) {
            return null;
        }
        // Synchronized iteration — the live map is a synchronizedMap wrapper.
        synchronized (bounds) {
            for (Map.Entry<T, Rectangle2D> e : bounds.entrySet()) {
                if (e.getValue() != null && e.getValue().contains(x, y)) {
                    return e.getKey();
                }
            }
        }
        return null;
    }

    /**
     * Toggles the selection of a tunnel sphere from the CNMV y-axis — the
     * mirror of {@link SingleNMAPanel#setSphereSelectionFromNmaPanel}. Updates
     * the 3D-viewer highlight via the controller's active-sphere list, then
     * cross-syncs the selection state into the SNMV (single) view so both
     * charts agree, and repaints the COMBINE dataset for the local stripe.
     */
    public void setSphereSelectionFromCombinePanel(DefaultStringDataItem item) {
        item.toggleSelect();

        if (item.isSelected()) {
            nmaController.addActiveSphereId(Double.parseDouble(item.getName()));
        } else {
            nmaController.removeActiveSphereId(Double.parseDouble(item.getName()));
        }

        // Cross-sync into the SNMV view's matching sphere header, if present.
        //
        // NO RE-ENTRANCY LOOP IS POSSIBLE HERE, but only for three specific reasons,
        // none of which is enforced by anything in this class:
        //
        //   1. DefaultStringDataItem does not override onSelectionChanged, and the
        //      base implementation in DefaultDataItem_OLD is EMPTY. setSelection
        //      below therefore dead-ends. Contrast NMACombination, which DOES
        //      override it and launches a trajectory computation.
        //   2. CombineNMAPlot.onDatasetItemsSelectionModified is empty.
        //   3. SingleNMAPlot.onDatasetItemsSelectionModified is empty.
        //
        // IMPLEMENTING ANY OF THOSE THREE REOPENS THE QUESTION. If a future change
        // gives DefaultStringDataItem an onSelectionChanged body, or gives either
        // plot a real onDatasetItemsSelectionModified, this sync and its mirror in
        // SingleNMAPanel.setSphereSelectionFromNmaPanel can feed each other and must
        // be re-analysed before that change lands.
        if (nmaController.getDataset(NMADataType.NMA) != null) {
            WindowManager wm = Lookup.getDefault().lookup(WindowManager.class);
            SingleNMATopComponent tc = (SingleNMATopComponent) wm.findTopComponent("SingleNMATopComponent");
            if (tc != null && tc.getSingleNMAPanel2() != null
                    && tc.getSingleNMAPanel2().getChart() != null
                    && tc.getSingleNMAPanel2().getChart().getPlot() instanceof SingleNMAPlot) {
                // Direct lookup instead of getShapes(). getShapes() allocates a fresh
                // HashSet and walks the ENTIRE JFreeChart EntityCollection, one entry
                // per rendered matrix cell, so it was O(modes x spheres) per click.
                // findSphereHeaderByName scans at most one entry per sphere.
                //
                // Behaviour on a never-drawn SNMV is unchanged: the index is empty and
                // this returns null, just as the EntityCollection was empty.
                DefaultStringDataItem tempSingleItem
                        = tc.getSingleNMAPanel2().findSphereHeaderByName(item.getName());
                if (tempSingleItem != null) {
                    tempSingleItem.setSelection(item.isSelected());
                }
                scheduleCrossChartRepaint(NMADataType.NMA);
            }
        }

        if (nmaController.getDataset(NMADataType.COMBINE) != null) {
            nmaController.getDataset(NMADataType.COMBINE).repaintJFreeChart();
        }
    }

    /**
     * Guard for the coalesced cross-chart repaint.
     */
    private final java.util.concurrent.atomic.AtomicBoolean crossChartRepaintPending
            = new java.util.concurrent.atomic.AtomicBoolean(false);

    /**
     * Requests one repaint of the other chart's dataset, collapsing a burst of
     * clicks into a single redraw.
     * <p>
     * A cross-chart repaint is a full-matrix pass on the other chart, so
     * repainting synchronously per click made a run of sphere selections cost one
     * such pass each. Mirrors the AtomicBoolean-plus-invokeLater idiom that
     * RenderingRefresher already uses for the 3D view.
     * <p>
     * The CNMV's OWN repaint below is deliberately left synchronous: it is this
     * chart's only feedback that the click landed.
     */
    private void scheduleCrossChartRepaint(NMADataType type) {
        if (crossChartRepaintPending.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(() -> {
                crossChartRepaintPending.set(false);
                NMACombinationDataset target = null;
                if (nmaController.getDataset(type) instanceof NMACombinationDataset) {
                    target = (NMACombinationDataset) nmaController.getDataset(type);
                }
                if (target != null) {
                    target.repaintJFreeChart();
                } else if (nmaController.getDataset(type) != null) {
                    nmaController.getDataset(type).repaintJFreeChart();
                }
            });
        }
    }

    @Override
    public void mouseMoved(MouseEvent event) {
        super.mouseMoved(event);

        if (!(getChart() != null && getChart().getPlot() instanceof CombineNMAPlot)) {
            return;
        }
        if (cursorOverlay == null) {
            return;
        }

        // === LIVE data check, primary gate ===
        // mouseMoved is the dominant way a stale cursor gets re-armed:
        // user switches context, dataset becomes null, no chart repaint
        // happens, user moves the mouse, and without this gate
        // updateCursorFromPoint would happily compute a new cursor cell
        // and tell the overlay to display it. Asking the controller live
        // here closes that path entirely. Reading a flag cached at chart-
        // draw time would fail because the chart hasn't drawn since the
        // context switch.
        boolean renderable = isChartDataCurrentlyRenderable();

        if (lastMouseGateLogged == null || lastMouseGateLogged != renderable) {
            LOG_CNMV.info("[CURSOR-DEBUG] CNMV panel.mouseMoved gate: "
                    + "isChartDataCurrentlyRenderable=" + renderable
                    + " (at point " + event.getX() + "," + event.getY() + ")");
            lastMouseGateLogged = renderable;
        }

        if (!renderable) {
            // Belt-and-suspenders: explicitly hide the overlay rather than
            // just skipping the update call. If the overlay still holds a
            // visible cursor from a previous frame, the next overlay paint
            // (triggered by anything, not just mouse movement) would still
            // paint that stale cursor. hideCursor() forces the overlay's
            // internal state down so the next paint is clean.
            cursorOverlay.hideCursor();
            return;
        }

        // Delegate cursor rendering to the overlay. Snapping to the cell grid
        // and plot-area bounds checking happen inside updateCursorFromPoint.
        // The overlay fires its own narrow repaint (only the overlay layer)
        // when the cursor moves, which is why we no longer need
        // fireChartChangeEvent() here — the chart buffer stays reused and
        // entities registered during the last Plot.draw() remain valid.
        cursorOverlay.updateCursorFromPoint(event.getX(), event.getY());
    }

    @Override
    public void mouseExited(MouseEvent event) {
        super.mouseExited(event);
        if (cursorOverlay != null) {
            cursorOverlay.hideCursor();
        }
    }

    /**
     * Returns the combination whose header rectangle contains the given point,
     * or {@code null} if the point is not over any header.
     */
    private NMACombination hitTestHeaders(CombineNMAPlot plot, double x, double y) {
        Map<NMACombination, Rectangle2D> bounds = plot.getColumnHeaderBounds();
        if (bounds == null || bounds.isEmpty()) {
            return null;
        }
        // Synchronized iteration — the map is a synchronizedMap wrapper.
        synchronized (bounds) {
            for (Map.Entry<NMACombination, Rectangle2D> e : bounds.entrySet()) {
                if (e.getValue() != null && e.getValue().contains(x, y)) {
                    return e.getKey();
                }
            }
        }
        return null;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        ((ChartPanel) this).setDismissDelay(3000);
        ((ChartPanel) this).setReshowDelay(1000);

        // Inside a SELECTED column the cursor overlay draws its own gate-scan
        // readout, and the two must not both appear. Precedence has to be
        // settled here rather than by drawing over the other: this one is a
        // ToolTipManager popup in its own window, so it floats above anything
        // the overlay paints no matter what order they are drawn in.
        //
        // Every other column is untouched — the early return is the ONLY new
        // path. Both sides ask ColumnLayout.isInSelectedColumn on the same
        // layout, so there is no boundary pixel at which both tooltips appear.
        // The overlay additionally requires a visible cursor, which needs the
        // same mouse motion this tooltip does, so the two arm together.
        if (getChart() != null && getChart().getPlot() instanceof CombineNMAPlot) {
            CombineNMAPlot.ColumnLayout layout
                    = ((CombineNMAPlot) getChart().getPlot()).getLastColumnLayout();
            if (layout != null && layout.isInSelectedColumn(e.getX(), e.getY())) {
                return null;
            }
        }
        return super.getToolTipText(e);
    }

    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        return new PropertyFilterPanel(controller.getDataset(NMADataType.COMBINE),
                NMAPropertyID.MODE, NMAPropertyID.SPHERE_RADIUS, NMAPropertyID.SPHERE_RADIUS_CHANGE,
                NMAPropertyID.SPHERE_OVERLAP, NMAPropertyID.SPHERE_FLUCTUATION, NMAPropertyID.SPHERE_ID);
    }
}