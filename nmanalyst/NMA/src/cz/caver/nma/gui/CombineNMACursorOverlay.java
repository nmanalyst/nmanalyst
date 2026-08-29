package cz.caver.nma.gui;

import cz.caver.nma.GateScanLookup;
import cz.caver.nma.StorableGateScanRow;
import cz.caver.nma.model.NMACombination;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.event.EventListenerList;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.event.OverlayChangeEvent;
import org.jfree.chart.event.OverlayChangeListener;
import org.jfree.chart.panel.Overlay;

/**
 * Cursor overlay for the Combined NMA view.
 * <p>
 * Implements JFreeChart's {@link Overlay} contract so the cursor is drawn on
 * top of the chart's rendered buffer without triggering a full chart redraw for
 * every mouse move. Entity registration (which happens during the plot's
 * {@code draw()} call) is unaffected: the chart buffer is reused while only the
 * overlay layer repaints.
 * <p>
 * The overlay draws a 4-sided rectangle around the cell under the cursor,
 * snapping to the matrix grid defined by the plot's {@code BLOCK_WIDTH} /
 * {@code BLOCK_HEIGHT}. Cursor lines are strictly clipped to the plot's
 * {@code cursorsPlotArea} so they never spill into the legend, mode-label
 * strip, or other decoration regions.
 * <p>
 * Repaints are throttled to roughly 30ms to keep fast mouse motion cheap.
 *
 * @author Jan Byska
 */
public class CombineNMACursorOverlay implements Overlay {

    /**
     * Minimum milliseconds between repaints. Chosen to cap cursor update
     * frequency at roughly 30 Hz — fast enough to feel responsive, slow enough
     * that rapid mouse motion doesn't flood the EDT.
     */
    private static final long REPAINT_THROTTLE_MS = 30L;

    /**
     * JFreeChart Overlay listener list. We manage it directly because the
     * Overlay interface is trivial to implement and adding a dependency on
     * {@code AbstractOverlay} would pull in JFreeChart version-specific
     * behavior we don't need.
     */
    private final EventListenerList listeners = new EventListenerList();

    /**
     * The plot whose cursor values and grid dimensions drive the overlay. Kept
     * as a reference (not looked up each paint) so the overlay can respond to
     * {@link #updateCursorFromPoint} without a round-trip through
     * {@code getChart()}.
     */
    private final CombineNMAPlot plot;

    /**
     * Whether the cursor should currently paint. Set to {@code false} by
     * {@link #hideCursor()} (e.g. on mouseExited) and on any position update
     * that falls outside the plot area.
     */
    private volatile boolean cursorVisible = false;

    /**
     * The cell-sized rectangle the cursor currently outlines, in chart-panel
     * coordinates. Updated by {@link #updateCursorFromPoint}.
     */
    private final Rectangle2D.Double cursorCell = new Rectangle2D.Double();

    /**
     * Timestamp of the last fired overlay-changed event. Used for throttling.
     */
    private long lastRepaintTime = 0L;

    /**
     * The unsnapped pointer position, kept alongside {@link #cursorCell}.
     * <p>
     * The crosshair wants the grid-snapped cell; a tooltip that followed the
     * same value would jump a whole cell at a time instead of following the
     * cursor. Which column the tooltip DESCRIBES is still decided by the
     * snapped cell, so the box and the crosshair can never disagree about
     * which column is being read.
     */
    private volatile double pointerX = 0d;
    private volatile double pointerY = 0d;

    public CombineNMACursorOverlay(CombineNMAPlot plot) {
        if (plot == null) {
            throw new IllegalArgumentException("plot must not be null");
        }
        this.plot = plot;
    }

    /**
     * Updates the cursor position from a mouse event's coordinates. The point
     * is snapped to the cell grid and the overlay repaints (throttled).
     * <p>
     * If the point falls outside {@link CombineNMAPlot#getCursorsPlotArea()},
     * the cursor is hidden.
     *
     * @param x mouse X in chart-panel coordinates
     * @param y mouse Y in chart-panel coordinates
     */
    public void updateCursorFromPoint(double x, double y) {
        Rectangle2D plotArea = plot.getCursorsPlotArea();
        if (plotArea == null || plotArea.isEmpty()) {
            hideCursor();
            return;
        }

        if (!plotArea.contains(x, y)) {
            // Mouse is outside the matrix proper — hide the cursor so it
            // doesn't appear to "stick" on the last cell.
            hideCursor();
            return;
        }

        double cellWidth = plot.getBLOCK_WIDTH();
        double cellHeight = plot.getBLOCK_HEIGHT();
        if (cellWidth <= 0 || cellHeight <= 0) {
            hideCursor();
            return;
        }

        // Snap point to grid. Offsets are taken from the plot area so the grid
        // aligns with the data cells, not with the panel origin.
        double relX = x - plotArea.getX();
        double relY = y - plotArea.getY();
        int col = (int) Math.floor(relX / cellWidth);
        int row = (int) Math.floor(relY / cellHeight);

        // Clamp to the number of cells that actually fit in the plot area.
        int maxCols = Math.max(1, (int) Math.floor(plotArea.getWidth() / cellWidth));
        int maxRows = Math.max(1, (int) Math.floor(plotArea.getHeight() / cellHeight));
        col = Math.max(0, Math.min(col, maxCols - 1));
        row = Math.max(0, Math.min(row, maxRows - 1));

        double cellX = plotArea.getX() + col * cellWidth;
        double cellY = plotArea.getY() + row * cellHeight;

        cursorCell.setRect(cellX, cellY, cellWidth, cellHeight);
        pointerX = x;
        pointerY = y;
        cursorVisible = true;

        // Throttle: don't fire more often than REPAINT_THROTTLE_MS.
        long now = System.currentTimeMillis();
        if (now - lastRepaintTime >= REPAINT_THROTTLE_MS) {
            lastRepaintTime = now;
            fireOverlayChanged();
        }
    }

    /**
     * Hides the cursor and fires an overlay-changed event so the panel repaints
     * without it. Safe to call repeatedly; only fires when the cursor was
     * actually visible.
     */
    public void hideCursor() {
        if (cursorVisible) {
            cursorVisible = false;
            fireOverlayChanged();
        }
    }

    // ========================================================================
    // Overlay interface
    // ========================================================================
    @Override
    public void paintOverlay(Graphics2D g2, ChartPanel chartPanel) {
        if (!cursorVisible || cursorCell.isEmpty()) {
            return;
        }
        Rectangle2D plotArea = plot.getCursorsPlotArea();
        if (plotArea == null || plotArea.isEmpty()) {
            return;
        }

        // Work on a defensive copy of the graphics so our rendering hints and
        // clip don't leak back to the caller.
        Graphics2D g = (Graphics2D) g2.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            // Intersect any existing clip with the plot area so we cannot
            // draw into the legend, mode-label strip, or any other region
            // outside the matrix.
            Shape existingClip = g.getClip();
            Area clip = new Area(plotArea);
            if (existingClip != null) {
                clip.intersect(new Area(existingClip));
            }
            if (clip.isEmpty()) {
                return;
            }
            g.setClip(clip);

            g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Color.BLACK);

            double x0 = cursorCell.getX();
            double y0 = cursorCell.getY();
            double x1 = cursorCell.getX() + cursorCell.getWidth();
            double y1 = cursorCell.getY() + cursorCell.getHeight();

            double plotTop = plotArea.getY();
            double plotBottom = plotArea.getY() + plotArea.getHeight();
            double plotLeft = plotArea.getX();
            double plotRight = plotArea.getX() + plotArea.getWidth();

// Two vertical lines: the left and right edges of the hovered cell,
// extended to span the full plot height → highlights the whole column.
            g.draw(new Line2D.Double(x0, plotTop, x0, plotBottom));
            g.draw(new Line2D.Double(x1, plotTop, x1, plotBottom));

// Two horizontal lines: the top and bottom edges of the hovered cell,
// extended to span the full plot width → highlights the whole row.
            g.draw(new Line2D.Double(plotLeft, y0, plotRight, y0));
            g.draw(new Line2D.Double(plotLeft, y1, plotRight, y1));
        } finally {
            g.dispose();
        }

        // Deliberately on the ORIGINAL graphics, not the copy above: that copy
        // is clipped to cursorsPlotArea, whose height is a bottom coordinate
        // used as a height and so does not describe the matrix. The tooltip is
        // clamped to the real matrix rectangle instead, which is a stricter
        // bound than that clip would have been.
        drawSelectedColumnTooltip(g2);
    }

    // ========================================================================
    // Selected-column gate tooltip
    // ========================================================================
    /** Offset from the pointer to the box's top-left, before clamping. */
    private static final double TOOLTIP_OFFSET = 12d;

    private static final int TOOLTIP_PAD = 7;

    private static final Color TOOLTIP_BACKGROUND = new Color(255, 253, 240);
    private static final Color TOOLTIP_BORDER = new Color(130, 130, 130);

    /**
     * The gate-scan readout for a selected column, following the cursor over
     * that column's cells.
     *
     * <p>WHY IT IS DRAWN RATHER THAN SHOWN. The per-cell property tooltip is a
     * {@code ToolTipManager} popup in its own window, so it floats above
     * anything this overlay paints; z-order cannot settle which one wins.
     * Precedence is therefore arranged at the other end —
     * {@code CombineNMAPanel.getToolTipText} returns null inside a selected
     * column — and both sides ask {@code ColumnLayout.isInSelectedColumn}, so
     * there is no boundary pixel at which both or neither appears.</p>
     *
     * <p>No flicker mitigation is needed here: the overlay repaints at most
     * every 30ms and does not regenerate the chart buffer, so the box is
     * redrawn on the same cadence the crosshair already used.</p>
     */
    private void drawSelectedColumnTooltip(Graphics2D g2) {
        CombineNMAPlot.ColumnLayout layout = plot.getLastColumnLayout();
        if (layout == null) {
            return;
        }
        // Hit-tested on the SNAPPED cell, so the box describes the same column
        // the crosshair is outlining even when the pointer sits on a boundary.
        double hitX = cursorCell.getCenterX();
        double hitY = cursorCell.getCenterY();
        if (!layout.isInSelectedColumn(hitX, hitY)) {
            return;
        }
        NMACombination combination = layout.combinationAt(hitX);
        if (combination == null) {
            return;
        }

        List<String> lines = buildTooltipLines(combination);
        if (lines.isEmpty()) {
            return;
        }

        Graphics2D g = (Graphics2D) g2.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Font base = g.getFont().deriveFont(Font.PLAIN, 11f);
            Font head = base.deriveFont(Font.BOLD);
            FontMetrics fmBase = g.getFontMetrics(base);
            FontMetrics fmHead = g.getFontMetrics(head);

            int lineHeight = Math.max(fmBase.getHeight(), fmHead.getHeight());
            int textWidth = fmHead.stringWidth(lines.get(0));
            for (int i = 1; i < lines.size(); i++) {
                textWidth = Math.max(textWidth, fmBase.stringWidth(lines.get(i)));
            }
            double boxW = textWidth + 2 * TOOLTIP_PAD;
            double boxH = lines.size() * lineHeight + 2 * TOOLTIP_PAD;

            Rectangle2D matrix = layout.getMatrixArea();
            // Flip to the other side of the pointer rather than sliding along
            // the edge: sliding would park the box over the very cells being
            // read, which is worse than moving it.
            double boxX = pointerX + TOOLTIP_OFFSET;
            if (boxX + boxW > matrix.getMaxX()) {
                boxX = pointerX - TOOLTIP_OFFSET - boxW;
            }
            double boxY = pointerY + TOOLTIP_OFFSET;
            if (boxY + boxH > matrix.getMaxY()) {
                boxY = pointerY - TOOLTIP_OFFSET - boxH;
            }
            // A box too large for the matrix has nowhere legal to sit; keep it
            // on screen rather than letting a flip push it off the top or left.
            boxX = Math.max(matrix.getX(), boxX);
            boxY = Math.max(matrix.getY(), boxY);

            Rectangle2D box = new Rectangle2D.Double(boxX, boxY, boxW, boxH);
            g.setColor(TOOLTIP_BACKGROUND);
            g.fill(box);
            g.setColor(TOOLTIP_BORDER);
            g.setStroke(new BasicStroke(1f));
            g.draw(box);

            g.setColor(Color.BLACK);
            float textX = (float) (boxX + TOOLTIP_PAD);
            float textY = (float) (boxY + TOOLTIP_PAD + fmHead.getAscent());
            g.setFont(head);
            g.drawString(lines.get(0), textX, textY);
            g.setFont(base);
            for (int i = 1; i < lines.size(); i++) {
                textY += lineHeight;
                g.drawString(lines.get(i), textX, textY);
            }
        } finally {
            g.dispose();
        }
    }

    /**
     * The tooltip's text, first line first. Always returns at least the phase
     * list, so a column with no usable row still identifies itself and says
     * why there is nothing else — showing an empty box, or none at all, would
     * read as the tooltip being broken rather than the data being absent.
     */
    private List<String> buildTooltipLines(NMACombination combination) {
        List<String> lines = new ArrayList<>(7);
        lines.add(plot.formatCombination(combination));

        GateScanLookup.Result result = GateScanLookup.resolve(combination);
        if (!result.hasRow()) {
            lines.add(result.unavailableReason);
            return lines;
        }
        StorableGateScanRow row = result.row;
        if (!Boolean.TRUE.equals(row.cleanInWindow)) {
            // The same condition that hatches the column in the chart: a peak
            // exists in the record but not inside the harmonic window, so its
            // numbers describe a geometry the model does not vouch for.
            lines.add("No clean in-window peak");
            return lines;
        }

        lines.add("Gate opening: " + (row.openingPct == null
                ? "—" : CombineNMAPlot.formatPercent(row.openingPct)));
        lines.add("Gate radius: " + (row.gateRadius == null
                ? "—" : String.format(Locale.US, "%.4f Å", row.gateRadius)));
        Double peak = result.displayPeakCoeff();
        lines.add("Peak amplitude: " + (peak == null
                ? "—" : String.format(Locale.US, "%+.2f", peak)));
        lines.add("Constraining atom: "
                + (row.constraintAtom == null ? "—" : row.constraintAtom));
        if (Boolean.TRUE.equals(row.windowEdge)) {
            lines.add("Window edge: opening is a lower bound");
        }
        if (Boolean.FALSE.equals(row.inLining)) {
            lines.add("Constraining atom is not tunnel-lining");
        }
        return lines;
    }

    @Override
    public void addChangeListener(OverlayChangeListener listener) {
        if (listener != null) {
            listeners.add(OverlayChangeListener.class, listener);
        }
    }

    @Override
    public void removeChangeListener(OverlayChangeListener listener) {
        if (listener != null) {
            listeners.remove(OverlayChangeListener.class, listener);
        }
    }

    /**
     * Notifies registered listeners (typically the owning {@link ChartPanel})
     * that the overlay needs to be redrawn. Listeners respond by scheduling a
     * repaint of just the overlay layer — the chart buffer is not regenerated.
     */
    protected void fireOverlayChanged() {
        OverlayChangeEvent event = new OverlayChangeEvent(this);
        OverlayChangeListener[] array = listeners.getListeners(OverlayChangeListener.class);
        for (OverlayChangeListener l : array) {
            l.overlayChanged(event);
        }
    }
}
