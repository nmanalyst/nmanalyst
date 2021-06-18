package com.caversoft.graph;

import com.caversoft.graph.axis.AxisParameter;
import com.caversoft.graph.axis.calculator.AxisDataCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotAVGRadiusCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotBottleneckCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotCurvatureCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotDistanceCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotLengthCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotMaxRadiusCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotRadiusCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotTotalDistanceCalculator;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotTotalLengthCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelAVGBottleneckCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelAVGCurvatureCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelAVGRadiusCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelAVGTotalDistanceCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelAVGTotalLengthCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelNameCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelNumberCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelSnapshotCalculator;
import com.caversoft.graph.gui.GraphPanel;
import com.caversoft.graph.gui.GraphTopComponent;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.dynamics.DynamicsListener;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Controls graph panels & present tunnels.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
@ServiceProvider(service = GraphController.class)
public class GraphController implements TunnelListener, DynamicsListener {

    TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    DynamicsController dynamicsController = Lookup.getDefault().lookup(DynamicsController.class);
    StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    /**
     * Graph controller listeners.
     */
    private List<GraphListener> listeners = new ArrayList<>();
    /**
     * Data calculators for all known axis parameters.
     */
    private Map<AxisParameter, AxisDataCalculator> dataCalculators;
    /**
     * Graph ID's for their titles.
     */
    private int graphIdCounter;
    /**
     * Graphs sorted according to tab panes.
     */
    List<Graph> graphs;
    Map<Graph, GraphPanel> graphPanels;
    /**
     * Currently active graph.
     */
    private Graph activeGraph;

    public GraphController() {
        dataCalculators = new EnumMap<>(AxisParameter.class);
        graphIdCounter = 0;
        graphs = new ArrayList<>();
        graphPanels = new HashMap<>();

        initAxisDataCalculators();
        init();
    }

    private void init() {
        tunnelController.addTunnelEventListener(this);
        dynamicsController.registerListener(this);
    }

    private void initAxisDataCalculators() {
        dataCalculators.put(AxisParameter.TUNNEL_NAME, new TunnelNameCalculator());
        dataCalculators.put(AxisParameter.TUNNEL_NUMBER, new TunnelNumberCalculator());
        dataCalculators.put(AxisParameter.SNAPSHOT_NUMBER, new TunnelSnapshotCalculator());

        dataCalculators.put(AxisParameter.SNAPSHOT_LENGTH, new SnapshotLengthCalculator());
        dataCalculators.put(AxisParameter.SNAPSHOT_DISTANCE, new SnapshotDistanceCalculator());
        dataCalculators.put(AxisParameter.SNAPSHOT_RADIUS, new SnapshotRadiusCalculator());

        dataCalculators.put(AxisParameter.SNAPSHOT_BOTTLENECK, new SnapshotBottleneckCalculator());
        dataCalculators.put(AxisParameter.SNAPSHOT_MAXIMUM, new SnapshotMaxRadiusCalculator());
        dataCalculators.put(AxisParameter.SNAPSHOT_AVG_RADIUS, new SnapshotAVGRadiusCalculator());
        dataCalculators.put(AxisParameter.SNAPSHOT_TOTAL_DISTANCE, new SnapshotTotalDistanceCalculator());
        dataCalculators.put(AxisParameter.SNAPSHOT_TOTAL_LENGTH, new SnapshotTotalLengthCalculator());
        dataCalculators.put(AxisParameter.SNAPSHOT_CURVATURE, new SnapshotCurvatureCalculator());

        dataCalculators.put(AxisParameter.TUNNEL_AVG_RADIUS, new TunnelAVGRadiusCalculator());
        dataCalculators.put(AxisParameter.TUNNEL_AVG_LENGTH, new TunnelAVGTotalLengthCalculator());
        dataCalculators.put(AxisParameter.TUNNEL_AVG_DISTANCE, new TunnelAVGTotalDistanceCalculator());
        dataCalculators.put(AxisParameter.TUNNEL_AVG_BOTTLENECK, new TunnelAVGBottleneckCalculator());
        dataCalculators.put(AxisParameter.TUNNEL_AVG_CURVATURE, new TunnelAVGCurvatureCalculator());
    }

    public AxisDataCalculator getDataCalculator(AxisParameter parameter) {
        return dataCalculators.get(parameter);
    }

    public void addGraph() {
        graphIdCounter++;
        Graph graph = new Graph("Graph " + (graphIdCounter));
        graphs.add(graph);
        GraphPanel panel = new GraphPanel(graph);
        graphPanels.put(graph, panel);
        getGraphTopComponent().addClosableTab(panel);
        setActiveGraph(graphIdCounter);
        //panel.refresh();
    }

    public void copyGraph() {
        graphIdCounter++;
        Graph graph = new Graph(activeGraph, "Graph " + (graphIdCounter));
        graphs.add(graph);
        GraphPanel panel = new GraphPanel(graph);
        graphPanels.put(graph, panel);
        getGraphTopComponent().addClosableTab(panel);
        setActiveGraph(graphIdCounter);
        //panel.refresh();
    }

    public void removeGraph(Graph graph) {
        graphs.remove(graph);
        graphPanels.remove(graph);
    }

    public void setActiveGraph(int index) {
        if (activeGraph != null) {
            fireTunnelsRemovedFromGraphEvent(new ArrayList<>(activeGraph.getTunnels()));
        }
        // if not last graph or removed graph
        if ((index != -1) && (graphs.size() >= (index + 1))) {
            activeGraph = graphs.get(index);
            fireTunnelsAddedToGraphEvent(new ArrayList<>(activeGraph.getTunnels()));
        } else if (graphsEmpty()) {
            activeGraph = null;
        }
    }

    public boolean isActive(Graph graph) {
        return activeGraph == graph;
    }

    public SortedSet<Tunnel> getTunnels() {
        return activeGraph.getTunnels();
    }

    public void addTunnel(Tunnel tunnel) {
        fireTunnelsAddedToGraphEvent(Arrays.asList(tunnel));
        if (noActiveGraph()) {
            addGraph();
        }
        activeGraph.addTunnel(tunnel);
        refreshData();
        refreshGUI();
    }

    public void addTunnels(List<Tunnel> tunnels) {
        fireTunnelsAddedToGraphEvent(tunnels);
        if (noActiveGraph()) {
            addGraph();
        }
        activeGraph.addTunnels(tunnels);
        refreshData();
        refreshGUI();
    }

    public void removeTunnel(Tunnel tunnel) {
        if (activeGraph != null) {
            fireTunnelsRemovedFromGraphEvent(Arrays.asList(tunnel));
            activeGraph.removeTunnel(tunnel);
            refreshData();
            refreshGUI();
        }
    }

    public void removeTunnels(List<Tunnel> tunnels) {
        if (activeGraph != null) {
            fireTunnelsRemovedFromGraphEvent(tunnels);
            activeGraph.removeTunnels(tunnels);
            refreshData();
            refreshGUI();
        }
    }

    private void refreshData() {
        graphPanels.get(activeGraph).refreshData();
    }

    private void refreshGUI() {
        graphPanels.get(activeGraph).refreshGUI();
    }

    public boolean noActiveGraph() {
        return activeGraph == null;
    }

    private boolean graphsEmpty() {
        return graphs.isEmpty();
    }

    private int graphCount() {
        return graphs.size();
    }

    private GraphTopComponent getGraphTopComponent() {
        return (GraphTopComponent) WindowManager.getDefault().findTopComponent(GraphTopComponent.ID);
    }

    public void requestGraphTopComponentOpen() {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                TopComponent tc = getGraphTopComponent();
                if (!tc.isOpened()) {
                    tc.open();
                }
                tc.requestActive();
            }
        });
    }

    public void addListener(GraphListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(GraphListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void fireTunnelsAddedToGraphEvent(List<Tunnel> tunnels) {
        for (GraphListener listener : listeners) {
            listener.tunnelsAddedToGraph(tunnels);
        }
    }

    private void fireTunnelsRemovedFromGraphEvent(List<Tunnel> tunnels) {
        for (GraphListener listener : listeners) {
            listener.tunnelsRemovedFromGraph(tunnels);
        }
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        removeTunnels(e.getTunnelResult().getTunnels());
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        removeTunnel(e.getTunnel());
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void activeTunnelSetsChanged() {
        // no reaction
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onDynamicsStateChanged(Structure structure) {
        if ((activeGraph != null) && (activeGraph.getSnapshotMode() == GraphSnapshotMode.SINGLE_SYNC)) {
            if (structure.getCurrentFrame() < structure.getSnapshotCount()) {
                activeGraph.setCurrentSnapshot((int) Math.floor(structure.getCurrentFrame()) + 1);
                graphPanels.get(activeGraph).refreshDynamics();
                refreshData();
            } else {
                activeGraph.setCurrentSnapshot(structure.getSnapshotCount() + 1);
                graphPanels.get(activeGraph).refreshDynamics();
                refreshData();
            }
        }
    }
}
