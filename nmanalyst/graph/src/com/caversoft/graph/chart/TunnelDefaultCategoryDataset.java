package com.caversoft.graph.chart;

import com.caversoft.tunnel.model.Tunnel;
import java.util.HashMap;
import java.util.Map;
import org.jfree.data.category.DefaultCategoryDataset;

/**
 *
 * @author petr
 */
public class TunnelDefaultCategoryDataset extends DefaultCategoryDataset {
    
    private Map<Comparable<?>, Map<Comparable<?>, Tunnel>> directory = new HashMap<>();

    public void addTunnel(Comparable<?> rowKey, Comparable<?> columnKey, Tunnel t) {
        Map<Comparable<?>, Tunnel> inner = directory.get(rowKey);
        if (inner == null) {
            inner = new HashMap<>();
            directory.put(rowKey, inner);
        }
        inner.put(columnKey, t);
    }

    public Tunnel getTunnel(Comparable<?> rowKey, Comparable<?> columnKey) {
        Map<Comparable<?>, Tunnel> inner = directory.get(rowKey);
        if (inner != null) {
            return inner.get(columnKey);
        } 
        return null;
    }

}
