package com.caversoft.graph.renderer;

import com.caversoft.graph.Graph;
import org.jfree.data.category.CategoryDataset;

/**
 *
 * @author xbezdeka
 */
public class SnapshotBarChartLabelGenerator extends BarChartLabelGenerator {

    public SnapshotBarChartLabelGenerator(Graph graph) {
        super(graph);
    }

    public String getSnapshotId(CategoryDataset dataset, int row, int column) {
        return String.valueOf(graph.getCurrentSnapshots().get(column) + 1);
    }
}
