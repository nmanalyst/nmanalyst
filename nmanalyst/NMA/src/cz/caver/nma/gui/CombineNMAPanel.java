package cz.caver.nma.gui;

import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import java.awt.Container;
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

    private final NMAController nmaController;

    private CombineNMACursorOverlay cursorOverlay;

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
        // Delegate cursor rendering to the overlay. Snapping to the cell grid
        // and plot-area bounds checking happen inside updateCursorFromPoint.
        // The overlay fires its own narrow repaint (only the overlay layer)
        // when the cursor moves, which is why we no longer need
        // fireChartChangeEvent() here — the chart buffer stays reused and
        // entities registered during the last Plot.draw() remain valid.
        if (cursorOverlay != null) {
            cursorOverlay.updateCursorFromPoint(event.getX(), event.getY());
        }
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
