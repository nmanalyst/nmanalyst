package cz.caver.tunnelgraph.tunnels;

import com.caversoft.color.Color;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.TunnelColorProfile;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelGraphSelectionListener;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.util.TunnelUtils;
import java.awt.Paint;
import java.awt.Shape;
import java.util.*;
import org.jfree.chart.plot.DefaultDrawingSupplier;
import org.jfree.chart.plot.DrawingSupplier;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * TODO JavaDoc
 * 
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 */
@ServiceProvider(service = TunnelGraphController.class)
public class TunnelGraphController implements StructureListener, TunnelListener, TunnelGraphSelectionListener {

    private Structure currentStructure;
    private final DrawingSupplier drawingSupplier = new DefaultDrawingSupplier();
    private final static Log log = new Log(TunnelGraphController.class.getName());
    private List<GraphTunnelListener> listeners = new ArrayList<>();
    private SortedSet<Tunnel> tunnels = new TreeSet<>(new TunnelComparator());
    private Map<Tunnel, TunnelItemLook> looks = new HashMap<>();
    private TunnelController tunnelController;

    public TunnelGraphController() {
        init();
    }

    private void init() {
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        structureController.addStructureListener(this);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelController.addTunnelEventListener(this);
        tunnelController.addTunnelGraphSelectionListener(this);
    }

    private void setNewLook(Tunnel tunnel, Shape shape) {
        looks.put(tunnel, new TunnelItemLook(TunnelUtils.getColor(tunnel).toColor(), shape));
    }

    private void setNewLook(Tunnel tunnel) {
        setNewLook(tunnel, drawingSupplier.getNextShape());
    }

    /**
     * Set new looks to all tunnels that are selected to be shown in chart
     * panel.
     */
    public void newLooks() {
        for (Tunnel tunnel : tunnels) {
            setNewLook(tunnel);
        }
    }

    public TunnelItemLook getLook(Tunnel tunnel) {
        return looks.get(tunnel);
    }

    public void setLook(Tunnel tunnel, Paint color) {
        looks.get(tunnel).setColor(color);
    }

    public SortedSet<Tunnel> getTunnels() {
        return Collections.unmodifiableSortedSet(tunnels);
    }

    public Structure getCurrentStruture() {
        return currentStructure;
    }

    @Override
    public void tunnelAddedToGraph(TunnelEvent evt) {
        addTunnel(evt.getStructure(), evt.getTunnel());
    }

    @Override
    public void tunnelRemovedFromGraph(TunnelEvent e) {
        removeTunnel(e.getTunnel());
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        //NOTE: Nothing, until tunnel is selected to be shown in graph
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        removeTunnel(e.getTunnel());
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        Tunnel tunnel = e.getTunnel();
        if (tunnel != null && tunnels.contains(tunnel)) {
            setLook(tunnel, TunnelUtils.getColor(tunnel).toColor());
            fireTunnelChangedEvent(tunnel);
        }
    }

    public void addListener(GraphTunnelListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(GraphTunnelListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void fireTunnelAddEvent(Tunnel tunnel) {
        GraphTunnelEvent evt = null;
        for (GraphTunnelListener listener : listeners) {
            if (evt == null) {
                evt = new GraphTunnelEvent(this, tunnel);
            }

            listener.tunnelAdded(evt);
        }
    }

    private void fireTunnelRemovedEvent(Tunnel tunnel) {
        GraphTunnelEvent evt = null;
        for (GraphTunnelListener listener : listeners) {
            if (evt == null) {
                evt = new GraphTunnelEvent(this, tunnel);
            }

            listener.tunnelRemoved(evt);
        }
    }

    private void fireTunnelChangedEvent(Tunnel tunnel) {
        GraphTunnelEvent evt = new GraphTunnelEvent(this, tunnel);

        for (GraphTunnelListener listener : listeners) {
            listener.tunnelChanged(evt);
        }
    }

    public void removeTunnel(Tunnel tunnel) {
        if (tunnels.remove(tunnel)) {
            if (tunnels.isEmpty()) {
                currentStructure = null;
            }
            fireTunnelRemovedEvent(tunnel);
            //log.debug("Tunnel removed from graph (current state: " + tunnels.size() + ")");
        } else {
            //log.debug("Tunnel " + tunnel.getName() + " wasn't in the graph.");
        }
        looks.remove(tunnel);
    }

    private void removeTunnelResult(TunnelResult tr) {
        if (tr != null) {
            for (Tunnel t : tr.getTunnels()) {
                removeTunnel(t);
            }
            //log.debug(tr.getName() + " removed");
        }
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        removeTunnelResult(e.getTunnelResult());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        removeStructure(e.getStructure());
    }

    @Override
    public void structureAdded(StructureEvent e) {
        //NOTE: Nothing, until tunnel is selected to be shown in graph
    }

    @Override
    public void structureChanged(StructureEvent e) {
    }

    public boolean addTunnel(Structure structure, Tunnel tunnel) {
        if (!tunnels.isEmpty() && !structure.equals(currentStructure)) {
            return false;
        }
        if (tunnels.isEmpty()) {
            currentStructure = structure;
        }
        tunnels.add(tunnel);

        if (!looks.containsKey(tunnel)) {
            setNewLook(tunnel);
        }
        fireTunnelAddEvent(tunnel);
        //log.debug("Tunnel added to graph (current state: " + tunnels.size() + ")");

        return true;
    }

    public void removeStructure(Structure structure) {
        if (tunnelController.getTunnelResults(structure) != null) {
            for (TunnelResult tr : tunnelController.getTunnelResults(structure)) {
                removeTunnelResult(tr);
            }
        }
    }

    @Override
    public void activeTunnelSetsChanged() {
        // no reaction
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // no reaction
    }
    
}
