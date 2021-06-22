package com.caversoft.graph.renderer;

import java.awt.Paint;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class TunnelBarChartRenderer extends BarChartRenderer {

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
        return this.colors.get(column % this.colors.size());
        //return this.colors.get(column);
    }

    @Override
    public String getTooltip() {
        // multiline tooltips are supported only if we use it within html
        return "<html>Snapshot: {0}<br>Tunnel: {1}<br>{2}</html>";
    }
}
