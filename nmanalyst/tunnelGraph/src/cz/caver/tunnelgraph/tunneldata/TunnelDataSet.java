package cz.caver.tunnelgraph.tunneldata;

import com.caversoft.log.Log;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.tunnels.TunnelGraphController;
import cz.caver.tunnelgraph.tunnels.TunnelItemLook;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.jfree.chart.LegendItem;
import org.jfree.chart.LegendItemCollection;
import org.jfree.chart.LegendItemSource;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import org.openide.util.Lookup;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 *
 * @date $Id$
 */
public class TunnelDataSet implements LegendItemSource {

    private final static Log log = new Log(TunnelDataSet.class.getName());
    private final TunnelGraphController graphTunnelController = Lookup.getDefault().lookup(TunnelGraphController.class);
    private final XYSeriesCollection seriesCollection;
    private final Param firstParam;
    private final Param secondParam;
    private final String name;
    private Map<Comparable<?>, TunnelItemLook> looks = new HashMap<>();
    private Map<Comparable<?>, Boolean> visibility = new HashMap<>();
    private Set<TunnelDataSetListener> listeners = new HashSet<>();

    public TunnelDataSet(XYSeriesCollection seriesCollection, Param firstParam, Param secondParam) {
        this(seriesCollection, firstParam, secondParam, firstParam + " - " + secondParam);
    }

    public TunnelDataSet(XYSeriesCollection seriesCollection, Param firstParam, Param secondParam, String name) {
        this.seriesCollection = seriesCollection;
        this.firstParam = firstParam;
        this.secondParam = secondParam;
        this.name = name;

        for (Tunnel tunnel : graphTunnelController.getTunnels()) {
            int i = seriesCollection.indexOf(tunnel.getInternalId());
            if (i >= 0) {
                looks.put(tunnel.getInternalId(), graphTunnelController.getLook(tunnel));
                visibility.put(tunnel.getInternalId(), true);
            }
        }
    }

    public Param getFirstParam() {
        return firstParam;
    }

    public Param getSecondParam() {
        return secondParam;
    }

    public XYSeriesCollection getSeriesCollection() {
        return seriesCollection;
    }

    public int getSeriesCount() {
        return seriesCollection.getSeriesCount();
    }

    public boolean isVisible(Comparable<?> tunnelIndex) {
        Boolean visible = visibility.get(tunnelIndex);
        if (visible == null) {
            throw new IllegalArgumentException("There isn't series with key " + tunnelIndex + ".");
        }

        return visible;
    }

    public void setVisibility(Comparable<?> tunnelIndex, boolean selected) {
        Boolean visible = visibility.get(tunnelIndex);
        if (visible == null) {
            throw new IllegalArgumentException("There isn't series with key " + tunnelIndex + ".");
        }

        if (visible != selected) {
            visibility.put(tunnelIndex, selected);
            log.info("Visibility of series [" + tunnelIndex + "] change to " + selected
                    + " in data set '" + toString() + "' [" + seriesCollection.toString() + "].");
            fireVisibilityChanged(tunnelIndex);
        }
    }

    public boolean someDataVisible() {

        for (int i = 0; i < seriesCollection.getSeriesCount(); i++) {
            XYSeries series = seriesCollection.getSeries(i);
            if (visibility.get(series.getKey()) && !series.isEmpty()) {
                return true;
            }
        }

        return false;
    }

    public void setVisibilityForAll(boolean selected) {
        for (int i = 0; i < getSeriesCount(); i++) {
            XYSeries series = seriesCollection.getSeries(i);
            setVisibility(series.getKey(), selected);
        }
    }

    public Shape getShape(Comparable<?> key) {
        TunnelItemLook look = getLook(key);
        if (look == null) {
            throw new IllegalArgumentException("There isn't series with key " + key + ".");
        }

        return look.getShape();
    }

    public Paint getPaint(Comparable<?> key) {
        TunnelItemLook look = getLook(key);
        if (look == null) {
            throw new IllegalArgumentException("There isn't series with key " + key + ".");
        }

        return look.getPaint();
    }

    private TunnelItemLook getLook(Comparable<?> key) {
        return looks.get(key);
    }

    public void addListener(TunnelDataSetListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(TunnelDataSetListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    protected void fireVisibilityChanged(Comparable<?> key) {
        TunnelDataSetEvent evt = new TunnelDataSetEvent(this, key);

        for (TunnelDataSetListener listener : listeners) {
            listener.visibilityChanged(evt);
        }
    }

    @Override
    public String toString() {
        return name;
    }

    @Override
    public LegendItemCollection getLegendItems() {
        LegendItemCollection items = new LegendItemCollection();
        LegendItem item;

        if (someDataVisible()) {
            item = new LegendItem(name + ":", null, null, null, false,
                    new Line2D.Double(0, 0, 0, 0), false, Color.WHITE, false, Color.WHITE, new BasicStroke(),
                    false, new Line2D.Double(0, 0, 0, 0), new BasicStroke(), Color.WHITE);
            items.add(item);
        }

        for (int i = 0; i < seriesCollection.getSeriesCount(); i++) {
            XYSeries series = seriesCollection.getSeries(i);
            Integer key = (Integer) series.getKey();
            if (isVisible(key)) {
                item = new LegendItem(series.getDescription(), null, null, null, true,
                        getShape(key), true, getPaint(key), false, Color.BLACK, new BasicStroke(),
                        true, new Line2D.Double(-5, 0, 5, 0), new BasicStroke(), getPaint(key));
                items.add(item);
            }
        }
        return items;
    }
    
}