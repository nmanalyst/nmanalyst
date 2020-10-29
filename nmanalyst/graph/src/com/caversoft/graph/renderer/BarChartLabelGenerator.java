package com.caversoft.graph.renderer;

import com.caversoft.graph.Graph;
import org.jfree.chart.labels.StandardCategoryItemLabelGenerator;
import org.jfree.data.category.CategoryDataset;

/**
 *
 * @author xbezdeka
 */
public abstract class BarChartLabelGenerator extends StandardCategoryItemLabelGenerator {

    protected Graph graph;

    public BarChartLabelGenerator(Graph graph) {
        super();
        this.graph = graph;
    }

    public abstract String getSnapshotId(CategoryDataset dataset, int row, int column);
}
