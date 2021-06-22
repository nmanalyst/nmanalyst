package com.caversoft.graph.renderer;

import java.awt.Paint;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class SnapshotBarChartRenderer extends BarChartRenderer {

    /**
     * Returns the paint for an item. Overrides the default behaviour inherited
     * from AbstractSeriesRenderer.
     *
     * @param row the series.
     * @param column the category.
     *
     * @return The item color.
     */
    @Override
    public Paint getItemPaint(final int row, final int column) {
        return this.colors.get(row);
    }
}
