package com.caversoft.graph.chart.item;

import com.caversoft.tunnel.model.Tunnel;
import java.awt.Shape;
import org.jfree.chart.entity.CategoryItemEntity;
import org.jfree.data.category.CategoryDataset;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class TunnelCategoryItemEntity extends CategoryItemEntity {

    private Tunnel tunnel;
    private int snapshot;

    public TunnelCategoryItemEntity(Shape area, String toolTipText, String urlText,
            CategoryDataset dataset, Comparable<?> rowKey, Comparable<?> columnKey, Tunnel tunnel, int snapshot) {
        super(area, toolTipText, urlText, dataset, rowKey, columnKey);

        this.tunnel = tunnel;
        this.snapshot = snapshot;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public void setTunnel(Tunnel tunnel) {
        this.tunnel = tunnel;
    }

    public int getSnapshot() {
        return snapshot;
    }

    public void setSnapshot(int snapshot) {
        this.snapshot = snapshot;
    }
    
}
