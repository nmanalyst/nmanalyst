package com.caversoft.graph.renderer;

import com.caversoft.graph.Graph;
import org.jfree.data.category.CategoryDataset;

/**
 *
 * @author xbezdeka
 */
public class TunnelBarChartLabelGenerator extends BarChartLabelGenerator {

    public TunnelBarChartLabelGenerator(Graph graph) {
        super(graph);
    }

    public String getSnapshotId(CategoryDataset dataset, int row, int column) {
        return String.valueOf(graph.getCurrentSnapshots().get(row) + 1);
    }
}
