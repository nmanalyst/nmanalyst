package cz.caver.nma.gui;

import com.caversoft.color.Color;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.shapes.RectangularDataItemShape;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import org.openide.util.Lookup;

/**
 *
 * @author Jan Byska
 */
public class SimpleDataItemCombineNMALabelShape extends RectangularDataItemShape {

    private static final Color COMPACT_POSITIVE = new Color(230, 159, 0);   // Okabe-Ito orange #E69F00
    private static final Color COMPACT_NEGATIVE = new Color(86, 180, 233);  // Okabe-Ito sky blue #56B4E9

    /**
     * Thin separator between phase cells in the mini-matrix, so adjacent
     * same-sign cells don't bleed into each other.
     */
    private static final Color COMPACT_SEPARATOR = new Color(255, 255, 255);

    private final NMAController nmaController;
    private final boolean compactMode;

    /**
     * Legacy constructor. Defaults to full-text rendering mode for backward
     * compatibility with callers that don't know about the compact option.
     */
    public SimpleDataItemCombineNMALabelShape(IDataItem_OLD item, Rectangle2D shape, Paint paint, boolean displayToolTip) {
        this(item, shape, paint, displayToolTip, false);
    }

    /**
     * Constructs a new header shape.
     *
     * @param item the data item for the column — for combination columns this
     * is expected to be an {@link NMACombination}, though the shape degrades
     * gracefully if a different type is passed
     * @param shape the rectangle allocated for this header in the plot
     * @param paint legacy paint; unused by the current draw logic but kept for
     * interface compatibility with the parent class
     * @param displayToolTip passed through to the superclass
     * @param compactMode if {@code true}, render the mini-matrix header;
     * otherwise render the legacy solid background
     */
    public SimpleDataItemCombineNMALabelShape(IDataItem_OLD item, Rectangle2D shape, Paint paint,
            boolean displayToolTip, boolean compactMode) {
        super(item, shape, paint, displayToolTip);
        this.nmaController = Lookup.getDefault().lookup(NMAController.class);
        this.compactMode = compactMode;
    }

    @Override
    public void drawImpl(Graphics2D g2d) {
        if (compactMode && getDataItem() instanceof NMACombination) {
            drawCompactHeader(g2d, (NMACombination) getDataItem());
        } else {
            drawFullHeader(g2d);
        }

        // Selection highlight — same in both modes, drawn on top of the
        // phase cells / solid fill so it reads clearly either way.
        if (getDataItem().isSelected()) {
            g2d.setColor(Color.BLUE.toColor());
            g2d.fill(new Rectangle2D.Double(shape.getX(), shape.getY(), shape.getWidth(), 5));
            g2d.setColor(Color.BLACK.toColor());
            g2d.draw(new Rectangle2D.Double(shape.getX(), shape.getY(), shape.getWidth(), shape.getHeight() - 1));
        }
    }

    @Override
    public String getToolTipText() {
        return super.getToolTipText(); //To change body of generated methods, choose Tools | Templates.
    }

    /**
     * Legacy full-mode rendering: solid background coloured by the single-mode
     * average-overlap map. Preserved verbatim from the original implementation
     * so the full-text mode behaves exactly as before.
     */
    private void drawFullHeader(Graphics2D g2d) {
        // the rankings of the CNMV chart on screen, read with its own tunnel, not the active one (B2c-4, finding D)
        LinkedHashMap<NMA, Double> map;
        if (nmaController.isColoringByAverageOveralp()) {
            map = nmaController.getRankingForShownCnmvChart(nmaController.getSelectedStructure());
        } else {
            map = nmaController.getEnhancementForShownCnmvChart(nmaController.getSelectedStructure());
        }

        Color color = new Color(240, 240, 240);
        if (map != null && getDataItem() instanceof NMA) {
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (NMA nma : map.keySet()) {
                double value = 0;
                if (map.containsKey(nma)) {
                    value = Math.abs(map.get(nma));
                }
                min = Math.min(min, value);
                max = Math.max(max, value);
            }

            double value = 0;
            if (map.containsKey((NMA) getDataItem())) {
                value = Math.abs(map.get((NMA) getDataItem()));
                color = Color.interpolate(new Color(255, 237, 160), new Color(240, 59, 32), (float) ((value - min) / (max - min)));
            } else {
                color = new Color(240, 240, 240);
            }
        }

        g2d.setColor(color.toColor());
        g2d.fill(shape);
    }

    /**
     * Renders the mini-matrix header: one band per mode, coloured by phase
     * sign. The band order matches the iteration order of the combination's
     * {@code NmaSet} (a {@link java.util.LinkedHashSet} — insertion order
     * preserved), so it's consistent with the mode-label strip drawn by the
     * plot on the left edge of the header row.
     */
    private void drawCompactHeader(Graphics2D g2d, NMACombination combination) {
        List<Float> phases = combination.getPhases();
        if (phases == null || phases.isEmpty()) {
            // Defensive fallback — draw a neutral fill rather than nothing.
            g2d.setColor(new java.awt.Color(240, 240, 240));
            g2d.fill(shape);
            return;
        }

        int cellCount = phases.size();
        double cellHeight = shape.getHeight() / cellCount;

        // Iterate nmaSet and phases in lockstep. nmaSet is a LinkedHashSet so
        // insertion order is stable; phases is a List whose index matches the
        // nmaSet iteration order by construction (see NMACombination usage in
        // the controller's computeCompositionChart_2).
        Iterator<NMA> nmaIt = combination.getNmaSet() != null
                ? combination.getNmaSet().iterator()
                : Collections.<NMA>emptyIterator();

        for (int i = 0; i < cellCount; i++) {
            // Advance nmaIt in step with the phase index; we don't currently
            // use the NMA reference here, but keeping the iteration aligned
            // documents the invariant and makes future per-mode decoration
            // (e.g. highlighting a specific mode) trivial to add.
            if (nmaIt.hasNext()) {
                nmaIt.next();
            }

            Float phase = phases.get(i);
            boolean isPositive = phase != null && !Float.isNaN(phase) && phase >= 0f;
            Color fill = isPositive ? COMPACT_POSITIVE : COMPACT_NEGATIVE;

            Rectangle2D cell = new Rectangle2D.Double(
                    shape.getX(),
                    shape.getY() + i * cellHeight,
                    shape.getWidth(),
                    // Extend each cell by 1px to cover hairline sub-pixel gaps
                    // at non-integer cellHeight values; the separator drawn
                    // after the loop produces clean divisions between cells.
                    cellHeight + 1);
            g2d.setColor(fill.toColor());
            g2d.fill(cell);
        }

        // Draw thin separators between phase cells. Skipped if the column is
        // too narrow to benefit visually (<= 3px per cell horizontally);
        // JFreeChart's anti-aliasing will already produce soft edges.
        if (shape.getWidth() > 3 && cellHeight > 2) {
            g2d.setColor(COMPACT_SEPARATOR.toColor());
            for (int i = 1; i < cellCount; i++) {
                double y = shape.getY() + i * cellHeight;
                g2d.drawLine(
                        (int) shape.getX(),
                        (int) y,
                        (int) (shape.getX() + shape.getWidth()),
                        (int) y);
            }
        }
    }

}
