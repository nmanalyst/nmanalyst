package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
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
import org.openide.util.Lookup;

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
        super.mouseClicked(event);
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
        return super.getToolTipText(e);
    }

    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        return new PropertyFilterPanel(controller.getDataset(NMADataType.COMBINE),
                NMAPropertyID.MODE, NMAPropertyID.SPHERE_RADIUS, NMAPropertyID.SPHERE_RADIUS_CHANGE,
                NMAPropertyID.SPHERE_OVERLAP, NMAPropertyID.SPHERE_FLUCTUATION, NMAPropertyID.SPHERE_ID);
    }
}