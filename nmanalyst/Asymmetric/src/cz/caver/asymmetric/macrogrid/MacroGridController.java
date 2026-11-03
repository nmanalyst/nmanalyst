package cz.caver.asymmetric.macrogrid;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.asymmetric.labeling.Labeling;
import cz.caver.controller.algorithm.lsms.LevelSetSurface;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.marchingcubes.MarchingCubes;
import java.awt.EventQueue;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;

/**
 * Singleton class for controlling multi-level grids and related events.
 * <<singleton>>
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = MacroGridController.class)
public final class MacroGridController implements StructureListener {

    public enum ROITYPE {

        AUTOMATIC_SPHERES,
        ONLY_ROI,
        MANUAL_EXTRUDE;

        @Override
        public String toString() {
            switch (this) {
                case ONLY_ROI:
                    return "Show only ROI";
                case AUTOMATIC_SPHERES:
                    return "Automatic";
                case MANUAL_EXTRUDE:
                    return "Manual extrude";
                default:
                    return "NONE";
            }
        }
    }

    // Map of loaded tunnels and corresponded MacroGrids.
    private Map<Tunnel, Map<Integer, MacroGrid>> macrogrids;
    // Map of loaded tunnels and computed probability in dynamics.
    private Map<Tunnel, int[][][]> probability;
    // Map of loaded structures and corresponded LevelSetSurfaces.
    private Map<Structure, Map<Integer, LevelSetSurface>> surfaces;
    // Map of computed macrogrids and its relevant similarity graphs.
    private Map<Tunnel, List<Number>> graph;
    // List of listeners.
    private List<MacroGridEventListener> listeners;
    // Mesh mapping
    public Map<MacroGrid, Map<MacroGrid, Map<Vertex, Move>>> meshMapping;
    // Map of computed unions of macrogrids meshes.
    private Map<Set<MacroGrid>, Mesh> unimeshes;
    // Map of computed macrogrids and their relevant meshes.
    private Map<MacroGrid, Mesh> meshes;
    // The async tasks
    private static RequestProcessor requestProcessor;
    // The multi-level grid parametrs.
    private static int SMOOTHNESS = 3;
    private float extrude;
    private float cubeSize;
    private float probe;
    private ROITYPE ROIType;
    private boolean useSurface;
    private boolean useLabeling;
    private boolean automaticProbe;
    private float eleMax, eleMin;
    private float threshold;
    private boolean dirtyColors;

    public MacroGridController() {
        macrogrids = new HashMap<>();
        probability = new HashMap<>();
        surfaces = new HashMap<>();
        listeners = new ArrayList<>();
        graph = new HashMap<>();
        meshMapping = new HashMap<>();
        unimeshes = new HashMap<>();
        meshes = new HashMap<>();
        setParameters(2.0f, 0.2f, 0.9f, ROITYPE.AUTOMATIC_SPHERES, true, true, true);
        threshold = 12f;
        // a removed structure's computed surfaces are dropped (structureRemoved)
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        if (structureController != null) {
            structureController.addStructureListener(this);
        }
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // a surface is computed when a grid or a search first needs it
    }

    /**
     * Drops the removed structure's computed surfaces; those of the structures
     * still open stay in the cache.
     */
    @Override
    public void structureRemoved(StructureEvent e) {
        surfaces.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing: the cache keeps a structure's surfaces until setParameters or the structure's removal
    }

    /**
     * Sets the new parameters for the multi-level grid and clear all computed
     * grids.
     */
    public void setParameters(float extrude, float density, float probe, MacroGridController.ROITYPE ROIType, boolean useSurface, boolean useLabeling, boolean automaticProbe) {
        // stop all tasks,
        if (requestProcessor != null) {
            requestProcessor.shutdownNow();
        }
        // notify listenres grids will be removed
        for (Tunnel tunnel : new HashSet<>(macrogrids.keySet())) {
            removeComputedGrids(tunnel);
        }
        // clear maps
        macrogrids.clear();
        probability.clear();
        surfaces.clear();
        graph.clear();

        // set new parameters
        this.extrude = extrude > 0 ? extrude : 0f;
        this.cubeSize = density > 0 ? density : 0.2f;
        this.probe = probe;
        this.useSurface = useSurface;
        this.useLabeling = useLabeling;
        this.ROIType = ROIType;
        if (automaticProbe || probe < 0) {
            this.automaticProbe = automaticProbe;
        } else {
            this.automaticProbe = false;
        }
        // create new RequestProcessor
        requestProcessor = new RequestProcessor("multi-level grid tasks", 1, true);
    }

    public void setSetThreshold(float treshold, boolean use) {
        if (use) {
            this.threshold = treshold;
        } else {
            this.threshold = Float.MAX_VALUE;
        }
    }

    public void setDirtyColors(boolean value) {
        this.dirtyColors = value;
    }

    public boolean isDirtyColors() {
        return dirtyColors;
    }

    /**
     * Asynchronous computation of the multi-level grid.
     *
     * @param tunnel
     * @param snapshot
     */
    public void asyncGridComputaion(Tunnel tunnel, int snapshot) {
        // insert empty grids to avoid multiple running of the thread
        save(tunnel, null, snapshot);

        if (tunnel.getTunnelSnapshotById(snapshot) == null) {
            // this tunnel is not present in snapshot
            return;
        }
        
        // init progress bar
        ProgressHandle ph = ProgressHandleFactory.createHandle("Computing surface of structure " + tunnel.getStructure().getName() + " (frame: " + (snapshot + 1) + ").");

        Runnable runnable = () -> {
            computeGrid(tunnel, snapshot, ph);
            ph.finish();
        };
        
        // create task on requestProcessor
        RequestProcessor.Task task = requestProcessor.create(runnable);
        task.schedule(0);
    }

    public Mesh interpolate(Tunnel tunnel, MacroGrid g1, MacroGrid g2, float t) {
        // compute union mesh
        Set<MacroGrid> grids = new HashSet<>();
        grids.add(g1);
        grids.add(g2);

        Mesh union_mesh = unimeshes.get(grids);
        if (union_mesh == null) {
            union_mesh = computeMesh(MacroGrid.union(grids));
            unimeshes.put(grids, union_mesh);
        }

        // compute mapping
        if (!meshMapping.containsKey(g1) || !meshMapping.get(g1).containsKey(g2)) {
            // define the mapping structure
            Map<Vertex, Move> vertexes = new HashMap<>();

            Vector3f vector = new Vector3f();
            float minDist;
            Vertex minVertex;

            // map vertexes one way - expanding
            for (Vertex v1 : union_mesh.getVertices()) {
                minDist = Float.MAX_VALUE;
                minVertex = null;
                for (Vertex v2 : meshes.get(g1).getVertices()) {
                    vector.set(v2.x - v1.x, v2.y - v1.y, v2.z - v1.z);
                    if (minDist > vector.length()) {
                        minDist = vector.length();
                        minVertex = v2;
                    }
                }
                if (minDist > 0.001) {
                    vertexes.put(v1, new Move(minVertex.getPosition(), v1.getPosition()));
                }
            }

            // map second way - shrinking
            for (Vertex v1 : union_mesh.getVertices()) {
                minDist = Float.MAX_VALUE;
                minVertex = null;
                for (Vertex v2 : meshes.get(g2).getVertices()) {
                    vector.set(v2.x - v1.x, v2.y - v1.y, v2.z - v1.z);
                    if (minDist > vector.length()) {
                        minDist = vector.length();
                        minVertex = v2;
                    }
                }
                if (minDist > 0.001) {
                    vertexes.put(v1, new Move(v1.getPosition(), minVertex.getPosition()));
                }
            }
            if (!meshMapping.containsKey(g1)) {
                meshMapping.put(g1, new HashMap<MacroGrid, Map<Vertex, Move>>());
            }
            meshMapping.get(g1).put(g2, vertexes);
        }

        // get meshes
        Mesh m1 = unimeshes.get(grids);
        if (m1 == null) {
            // mesh is not computed yet
            return null;
        }
        Mesh result = new Mesh(m1);
        for (Vertex v : result.getVertices()) {
            if (meshMapping.get(g1).get(g2).get(v) == null) {
                continue;
            }
            Vector3f start = meshMapping.get(g1).get(g2).get(v).start;
            Vector3f end = meshMapping.get(g1).get(g2).get(v).end;

            // linear interpolation
            Vector3f pos = v.getPosition();
            pos.set(
                    start.x + (end.x - start.x) * t,
                    start.y + (end.y - start.y) * t,
                    start.z + (end.z - start.z) * t);
            v.setPosition(pos);
        }
        return result;
    }

    /**
     * Asynchronous computation of intersection of given tunnels
     *
     * @param tunnel
     * @param tunnels
     */
    public void asyncIntersection(final Tunnel tunnel, final List<Tunnel> tunnels) {
        RequestProcessor.Task task;
        // init progress bar
        final ProgressHandle ph = ProgressHandleFactory.createHandle("Retrieving volumetric data for " + tunnels.toString() + ".");

        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                ph.start();
                ph.switchToIndeterminate();
                List<MacroGrid> grids = new ArrayList<>();
                for (Tunnel tunnel : tunnels) {
                    if (!macrogrids.containsKey(tunnel)) {
                        computeGrid(tunnel, 0, ph);
                    }
                    grids.add(macrogrids.get(tunnel).get(0));
                }
                ph.setDisplayName("Computing intersection of " + tunnels.toString() + ".");
                MacroGrid intersection = MacroGrid.intersection(grids);
                save(tunnel, intersection, 0);
                // compute the mesh
                ph.setDisplayName("Computing mesh representation for " + tunnel.getName() + ".");
                final Mesh mesh = computeMesh(macrogrids.get(tunnel).get(0));
                EventQueue.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        for (MacroGridEventListener listener : listeners) {
                            listener.gridComputed(new MacroGridEvent(tunnel, macrogrids.get(tunnel).get(0), mesh, 0));
                        }
                    }
                });
                ph.finish();
            }
        };

        // insert empty grid to avoid multiple running of the thread
        save(tunnel, null, 0);

        // create task on requestProcessor
        task = requestProcessor.create(runnable);
        task.schedule(0);
    }

    /**
     * Asynchronous computation of union of tunnels.
     *
     * @param tunnel
     * @param tunnels
     */
    public void asyncUnion(final Tunnel tunnel, final List<Tunnel> tunnels) {
        RequestProcessor.Task task;
        // init progress bar
        final ProgressHandle ph = ProgressHandleFactory.createHandle("Retrieving volumetric data for " + tunnels.toString() + ".");

        // async task
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                ph.start();
                ph.switchToIndeterminate();
                Set<MacroGrid> grids = new HashSet<>();
                for (Tunnel tunnel : tunnels) {
                    if (!macrogrids.containsKey(tunnel)) {
                        computeGrid(tunnel, 0, ph);
                    }
                    grids.add(macrogrids.get(tunnel).get(0));
                }
                ph.setDisplayName("Computing union of " + tunnels.toString() + ".");
                MacroGrid union = MacroGrid.union(grids);
                save(tunnel, union, 0);
                // compute the mesh
                ph.setDisplayName("Computing mesh representation for " + tunnel.getName() + ".");
                final Mesh mesh = computeMesh(macrogrids.get(tunnel).get(0));
                EventQueue.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        for (MacroGridEventListener listener : listeners) {
                            listener.gridComputed(new MacroGridEvent(tunnel, macrogrids.get(tunnel).get(0), mesh, 0));
                        }
                    }
                });
                ph.finish();
            }
        };

        // insert empty grid to avoid multiple running of the thread
        save(tunnel, null, 0);

        // create task on requestProcessor
        task = requestProcessor.create(runnable);
        task.schedule(0);
    }

    /**
     * Asynchronous computation of intersection matrix of given tunnels
     *
     * @param tunnel
     * @param tunnels
     */
    public void asyncIntersectionMatrix(
            final List<Tunnel> tunnels, final Map<Tunnel, AbstractMap.SimpleEntry<Tunnel, Tunnel>> mapping,
            final boolean findComponents, final boolean useThreshold, final float threshold) {
        RequestProcessor.Task task;
        // init progress bar
        final ProgressHandle ph = ProgressHandleFactory.createHandle("Retrieving volumetric data.");
        final TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

        // async task
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                ph.start();
                ph.switchToIndeterminate();
                List<MacroGrid> grids = new ArrayList<>();
                for (Tunnel tunnel : tunnels) {
                    if (!macrogrids.containsKey(tunnel)) {
                        computeGrid(tunnel, 0, ph);
                    }
                    grids.add(macrogrids.get(tunnel).get(0));
                }
                // compute the cavity volume
                MacroGrid cavity = MacroGrid.intersection(grids);
                Tunnel t1, t2;
                List<MacroGrid> pair = new ArrayList<>();
                for (final Tunnel tunnel : mapping.keySet()) {
                    t1 = mapping.get(tunnel).getKey();
                    t2 = mapping.get(tunnel).getValue();

                    // create a new pair of grids
                    pair.clear();
                    pair.add(macrogrids.get(t1).get(0));
                    pair.add(macrogrids.get(t2).get(0));

                    // compute the intersection
                    ph.setDisplayName("Computing intersection of " + t1.getName() + " " + t2.getName() + ".");
                    MacroGrid intersection = MacroGrid.intersection(pair);

                    // add intersection
                    macrogrids.get(tunnel).put(0, intersection);

                    // compute labeling
                    String components = "not computed";
                    if (findComponents) {
                        ph.setDisplayName("Computing labeling for intersection of " + t1.getName() + " " + t2.getName() + ".");
                        Labeling labeling = new Labeling();
                        labeling.compute(intersection);
                        components = String.valueOf(labeling.getLabelCount());
                    }

                    // compute the union of volumes
                    float union = pair.get(0).getVolume() + pair.get(1).getVolume() - intersection.getVolume();

                    // save info for tunnel naming
                    tunnel.setName(String.format("%.2f %% | %.2f %% | %d Å^3 | %s || %s, %s ",
                            (intersection.getVolume() / union) * 100.0,
                            (((intersection.getVolume() - cavity.getVolume()) / (union - cavity.getVolume())) * 100.0),
                            intersection.getVolume(),
                            components,
                            t1.getName(),
                            t2.getName()));

                    // use threshold rule
                    boolean removed = false;
                    if (useThreshold) {
                        if (threshold > (intersection.getVolume() / union) * 100.0) {
                            removed = true;
                            tunnelController.removeTunnel(tunnel);
                        }
                    }

                    // compute the mesh
                    if (!removed) {
                        ph.setDisplayName("Computing mesh representation for " + tunnel.getName() + ".");
                        final Mesh mesh = computeMesh(macrogrids.get(tunnel).get(0));
                        EventQueue.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                for (MacroGridEventListener listener : listeners) {
                                    listener.gridComputed(new MacroGridEvent(tunnel, macrogrids.get(tunnel).get(0), mesh, 0));
                                }
                            }
                        });
                    }
                    ph.finish();
                }
            }
        };

        // insert empty grids to avoid multiple running of the thread
        for (Tunnel tunnel : mapping.keySet()) {
            macrogrids.put(tunnel, null);
        }
        // create task on requestProcessor
        task = requestProcessor.create(runnable);
        task.schedule(0);
    }

    /**
     * Computes an union of channels
     *
     * @param tunnel
     * @param channels
     */
    public void computeProbability(final Tunnel tunnel) {
        RequestProcessor.Task task;
        // init progress bar
        final ProgressHandle ph = ProgressHandleFactory.createHandle("Computing probability for " + tunnel.toString() + ".");

        // async task
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                ph.start();
                ph.switchToIndeterminate();
                List<MacroGrid> grids = new ArrayList<>();
                for (int keyframe = 0; keyframe < tunnel.getStructure().getSnapshotCount(); keyframe++) {
                    ph.setDisplayName("Retreaving voxel data for frame " + keyframe + ".");
                    if (!macrogrids.containsKey(tunnel) || macrogrids.get(tunnel).get(keyframe) == null) {
                        computeGrid(tunnel, keyframe, ph);
                    }
                    grids.add(macrogrids.get(tunnel).get(keyframe));
                }
                ph.setDisplayName("Computing probability for " + tunnel.toString() + ".");
                probability.put(tunnel, MacroGrid.probability(grids));
                ph.finish();
            }
        };

        // start a new task
        task = requestProcessor.create(runnable);
        task.schedule(0);
    }

    /**
     * Compute the graph information for given tunnels
     *
     * @param tunnels
     */
    public void asyncSimilarity(final List<Tunnel> tunnels, final float threshold) {
        RequestProcessor.Task task;
        // init progress bar
        final ProgressHandle ph = ProgressHandleFactory.createHandle("Retrieving volumentric data for " + tunnels.toString() + ".");

        // async task
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                ph.start();
                ph.switchToIndeterminate();

                for (int i = 0; i < tunnels.size(); i++) {
                    for (int j = i + 1; j < tunnels.size(); j++) {
                        Tunnel t1 = tunnels.get(i);
                        Tunnel t2 = tunnels.get(j);

                        // compute macrogrids
                        if (!macrogrids.containsKey(t1)) {
                            computeGrid(t1, 0, ph);
                        }
                        if (!macrogrids.containsKey(t2)) {
                            computeGrid(t2, 0, ph);
                        }

                        // compute the intersection
                        List<MacroGrid> pair = new ArrayList<>();
                        pair.add(macrogrids.get(t1).get(0));
                        pair.add(macrogrids.get(t2).get(0));
                        ph.setDisplayName("Computing intersection of " + t1.getName() + " and " + t2.getName() + ".");
                        MacroGrid intersection = MacroGrid.intersection(pair);

                        computeSimilarityGraphs(t1, t2, intersection, threshold, ph);
                        computeSimilarityGraphs(t2, t1, intersection, threshold, ph);
                    }
                }
                ph.finish();
            }
        };

        // create task on requestProcessor
        task = requestProcessor.create(runnable);
        task.schedule(0);
    }

    public void asyncResidueSimilarity(final List<Tunnel> tunnels, final float threshold) {
        RequestProcessor.Task task;
        // init progress bar
        final ProgressHandle ph = ProgressHandleFactory.createHandle("Calculating residues data for " + tunnels.toString() + ".");
        // async task
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                ph.start();
                ph.switchToIndeterminate();
                // compute for all tunnels
                for (int i = 0; i < tunnels.size(); i++) {
                    for (int j = i + 1; j < tunnels.size(); j++) {
                        Tunnel t1 = tunnels.get(i);
                        Tunnel t2 = tunnels.get(j);
                        // compute the similarity
                        ph.setDisplayName("Computing similarity of " + t1.getName() + " and " + t2.getName() + ".");
                        computeResidueSimilarity(t1, t2);
                    }
                }
                ph.finish();
            }
        };
        // create task on requestProcessor
        task = requestProcessor.create(runnable);
        task.schedule(0);
    }

    /**
     * Compute the similarity graph
     */
    private void computeSimilarityGraphs(final Tunnel t1, final Tunnel t2, final MacroGrid intersection, final float threshold, ProgressHandle ph) {
        ph.setDisplayName("Computing similarity of tunnel " + t1.getName() + " with tunnel " + t2.getName() + ".");
        // create centerline information
        Map<Vector4f, CenterLineSegment> centerline = new HashMap<>();

        /**
         * VOLUME
         */
        // intersection
        for (MacroGridNode node : intersection.getLowLevel()) {
            // find min distance
            int voxels = node.getVolume();
            CenterLineDistanceComparator comparator = new CenterLineDistanceComparator();
            PriorityQueue<CenterLineSegment> queue = new PriorityQueue<>(t1.getTunnelSnapshotByIndex(0).getSphereCount(), comparator);
            CenterLineSegment segment;
            // computes distances and adds segmets to priority queue
            for (Vector4f point : t1.getTunnelSnapshotByIndex(0).getSpheres()) {
                segment = centerline.get(point);
                if (segment == null) {
                    segment = new CenterLineSegment(point);
                    centerline.put(point, segment);
                }
                segment.setDistance(VecmathUtils.distance(node.getCenter(), point));
                queue.add(segment);
            }

            // assign the intersection volumes - the nearest ceterline segment get all voxels
            segment = queue.poll();
            segment.addIntersectionVoxels(voxels);
        }

        // union
        for (MacroGridNode node : macrogrids.get(t1).get(0).getLowLevel()) {
            // find min distance
            int voxels = node.getVolume();
            CenterLineDistanceComparator comparator = new CenterLineDistanceComparator();
            PriorityQueue<CenterLineSegment> queue = new PriorityQueue<>(t1.getTunnelSnapshotByIndex(0).getSphereCount(), comparator);
            CenterLineSegment segment;
            // computes distances and adds segmets to priority queue
            for (Vector4f point : t1.getTunnelSnapshotByIndex(0).getSpheres()) {
                segment = centerline.get(point);
                if (segment == null) {
                    segment = new CenterLineSegment(point);
                    centerline.put(point, segment);
                }
                segment.setDistance(VecmathUtils.distance(node.getCenter(), point));
                queue.add(segment);
            }

            // assign the union volumes - the nearest ceterline segment get all voxels
            segment = queue.poll();
            segment.addUnionVoxels(voxels);
        }

        /**
         * GRAPH
         */
        // compute similarity graph
        List<Interval> same = new ArrayList<>();
        float length = 0, same_length = 0;

        if (!graph.containsKey(t1)) {
            graph.put(t1, new ArrayList<Number>());
        } else {
            graph.get(t1).clear();
        }
        TunnelSnapshot tunnelSnapshot = t1.getTunnelSnapshotByIndex(0);
        Vector4f s1, s2 = tunnelSnapshot.getSphere(0);
        float x = 0, y = 0;
        for (Vector4f index : tunnelSnapshot.getSpheres()) {
            s1 = s2;
            s2 = index;
            float probability = centerline.get(index).getProbability();
            length += VecmathUtils.distance(s1, s2);
            if (probability < threshold) {
                if (x != y) {
                    same.add(new Interval(x, y));
                    same_length += y - x;
                }
                x = length;
            }
            y = length;
            graph.get(t1).add(probability);
        }
        if (x != y) {
            same.add(new Interval(x, y));
            same_length += y - x;
        }

        fireSimilarityEvent(t1, t2, String.format("%.2f", (100 * same_length / length), 2) + "%", same.toString());
    }

    private void computeResidueSimilarity(final Tunnel t1, final Tunnel t2) {
//        ElementSearch rs = new ElementSearch(16);
//
//        List<SearchResult<Residue>> rr1 = rs.findElements(t1, 0, 0.02);
//        List<SearchResult<Residue>> rr2 = rs.findElements(t2, 0, 0.02);
//
//        Set<Integer> intersection = new HashSet<Integer>();
//        for (SearchResult r1 : rr1) {
//            for (SearchResult r2 : rr2) {
//                int rId1 = r1.getResidue().getId();
//                int rId2 = r2.getResidue().getId();
//                if (rId1 == rId2) {
//                    intersection.add(rId1);
//                }
//            }
//        }
//
//        float similarity = 0.5f * ((float) intersection.size() / rr1.size())
//                + 0.5f * ((float) intersection.size() / rr2.size());
//
//        fireResidueSimilarityEvent(t1, t2, String.format("%.2f%%", 100.0f * similarity));
    }

    /**
     * Computes the multi-level grid for the given tunnel
     *
     * @param tunnel
     */
    private void computeGrid(Tunnel tunnel, int keyframe, ProgressHandle ph) {
        Structure structure = tunnel.getStructure();

        ph.start();
        ph.switchToIndeterminate();
        // compute surface if not avaible yet
        LevelSetSurface surface = null;
        if (useSurface) {
            ph.setDisplayName("Computing surface for " + structure.getName() + " (frame: " + (keyframe + 1) + ").");
            // map does not contains structure at all
            if (!surfaces.containsKey(structure)) {
                surfaces.put(structure, new HashMap<>());
            }
            surface = surfaces.get(structure).get(keyframe);
            // compute surface if not exists
            if (surface == null) {
                surface = computeSurface(structure, keyframe);
            }
        }

        // compute automatic probe
        float bottleneck = Float.MAX_VALUE;
        if (automaticProbe) {
            ph.setDisplayName("Computing probe size for " + tunnel.getName() + " (frame: " + (keyframe + 1) + ").");
            if (tunnel.getTunnelSnapshotById(keyframe) != null) {
                for (Vector4f sphere : tunnel.getTunnelSnapshotById(keyframe).getSpheres()) {
                    if (sphere.w < bottleneck) {
                        bottleneck = sphere.w;
                    }
                }
            } else {
                // Why?
                bottleneck = 1.2f;
            }
        }

        ph.setDisplayName("Computing multi-level grid for " + tunnel.getName() + " (frame: " + (keyframe + 1) + ").");
        
        MacroGrid grid = new MacroGrid(extrude, cubeSize, automaticProbe ? bottleneck - cubeSize : probe);
        
        switch (ROIType) {
            case ONLY_ROI:
                grid.computeUsingResidues(tunnel, surface, useLabeling, keyframe, true);
                break;
            case AUTOMATIC_SPHERES:
                grid.computeUsingResidues(tunnel, surface, useLabeling, keyframe, false);
                break;
            case MANUAL_EXTRUDE:
                grid.compute(tunnel, surface, keyframe);
                // use labeling to remove small not-connected parts
                if (useLabeling && grid.getVolume() > 0) {
                    Labeling labeling = new Labeling();
                    labeling.compute(grid);
                    if (labeling.getLabelCount() > 1) {
                        for (int x = 0; x < grid.getVoxelsCount().x; x++) {
                            for (int y = 0; y < grid.getVoxelsCount().y; y++) {
                                for (int z = 0; z < grid.getVoxelsCount().z; z++) {
                                    if (grid.getVoxel(x, y, z) && labeling.getLabel(x, y, z) != null) {
                                        if (labeling.getLabel(x, y, z).getId() != 1) {
                                            grid.setVoxel(x, y, z, false);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                break;
        }

        // save computed macrogrid
        save(tunnel, grid, keyframe);

        // compute the mesh
        ph.setDisplayName("Computing mesh representation for " + tunnel.getName() + " (frame: " + (keyframe + 1) + ").");
        
        Mesh mesh = computeMesh(macrogrids.get(tunnel).get(keyframe));
        EventQueue.invokeLater(() -> {
            for (MacroGridEventListener l : listeners) {
                l.gridComputed(new MacroGridEvent(tunnel, macrogrids.get(tunnel).get(keyframe), mesh, keyframe));
            }
        });
    }

    /**
     * Computes a level set surface of a given structure at a given keyframe and
     * with the default probe 1.4Å.
     *
     * @param structure the structure
     * @param keyframe the keyframe
     * @return the computed level set surface
     */
    public LevelSetSurface computeSurface(Structure structure, int keyframe) {
        return computeSurface(structure, keyframe, 1.4f);
    }

    /**
     * Computes a level set surface of a given structure at a given keyframe and
     * with a given probe size.
     *
     * @param structure the structure
     * @param keyframe the keyframe
     * @param probe the probe size
     * @return the computed level set surface
     */
    public LevelSetSurface computeSurface(Structure structure, int keyframe, float probe) {
        // compute the surface if needed
        List<Vector4f> spheres = new ArrayList<>();
        List<Vector3f> positions = structure.getAtomPositions().getSnapshot(keyframe);
        for (Atom atom : structure.getAtoms()) {
            if (!atom.getResidue().isSolvent()) {
                Vector4f sphere = new Vector4f();
                Vector3f pos = positions.get(atom.getId());
                sphere.x = pos.x;
                sphere.y = pos.y;
                sphere.z = pos.z;
                sphere.w = Chemistry.getElementVDWRadius(atom);
                spheres.add(sphere);
            }
        }
        LevelSetSurface surface = new LevelSetSurface(200, probe, spheres, LevelSetSurfaceMode.STRUCTURE, null);
        // map does not contains structure at all
        if (!surfaces.containsKey(structure)) {
            surfaces.put(structure, new HashMap<>());
        }
        // save computed surface
        surfaces.get(structure).put(keyframe, surface);
        // return surface for current frame
        return surface;
    }

    /**
     * Computes a mesh of given grid and save it to given mesh object
     *
     * @param grid
     * @param mesh
     */
    private Mesh computeMesh(MacroGrid grid) {
        Mesh mesh;
        if (grid.getVolume() > 0) {
            MarchingCubes mc = new MarchingCubes(grid.getBitMatrix(), SMOOTHNESS);
            mesh = new Mesh(mc.generateMesh(grid.getCellSize(), grid.getMin()));
        } else {
            mesh = new Mesh();
        }
        //meshes.put(grid, mesh);
        return mesh;
    }

    private List<Color> electrostaticsColoring(Tunnel tunnel, Mesh mesh) {
        List<Color> colors = new ArrayList<>();
        Structure structure = tunnel.getStructure();

        float permittivity = 80.f /*water*/;

        List<Float> charges = new ArrayList<>();

        eleMin = Float.MAX_VALUE;
        eleMax = Float.MIN_VALUE;

        float constant = 1 / (4 * (float) Math.PI * permittivity);
        for (Vertex v : mesh.getVertices()) {
            Vector3f chargeVector = new Vector3f();
            float charge;
            float distance;
            for (Atom atom : structure.getAtoms()) {
                distance = VecmathUtils.distance(atom.getPosition(), v.getPosition());
                if (distance < threshold) {
                    chargeVector.x += (atom.getPartialCharge() / Math.pow(distance, 3)) * (v.getPosition().x - atom.getPosition().x);
                    chargeVector.y += (atom.getPartialCharge() / Math.pow(distance, 3)) * (v.getPosition().y - atom.getPosition().y);
                    chargeVector.z += (atom.getPartialCharge() / Math.pow(distance, 3)) * (v.getPosition().z - atom.getPosition().z);
                }
            }
            chargeVector.scale(constant);
            charge = chargeVector.length();

            if (eleMin > charge) {
                eleMin = charge;
            }
            if (eleMax < charge) {
                eleMax = charge;
            }
            charges.add(charge);
        }

        for (int i = 0; i < mesh.getVertices().size(); i++) {
            float charge = charges.get(i);
            if (charge >= 0) {
                float t = charge / eleMax; // charge - min (0) / max - min (0)
                colors.add(new Color(1.f, 1 - t, 1 - t));
            } else {
                float t = (charge - eleMin) / (-eleMin); // charge - min / max (0) - min
                colors.add(new Color(t, t, 1.f));
            }
        }

        return colors;
    }

    private List<Color> hydrophobicityColoring(Tunnel tunnel, Mesh mesh) {
        List<Color> colors = new ArrayList<>();
        Structure structure = tunnel.getStructure();

//        LiningResidues liningResidues = new LiningResidues();
//        Set<Atom> atoms = liningResidues.getAtoms(tunnel.getStructure(), tunnel, 0);
        List<Float> charges = new ArrayList<>();

        eleMin = Float.MAX_VALUE;
        eleMax = Float.MIN_VALUE;

        for (Vertex v : mesh.getVertices()) {
            float charge = 0.f;
            float distance, sum = 0f;
            for (Atom atom : structure.getAtoms() /*atoms*/) {
                distance = VecmathUtils.distance(atom.getPosition(), v.getPosition());
                if (atom.getResidue().getType() != null && distance < threshold) {
                    charge += atom.getResidue().getType().getHydrophobicity();
                    sum++;
                }
            }
            if (sum == 0) {
                charge = 0;
            } else {
                charge /= sum;
            }
            if (eleMin > charge) {
                eleMin = charge;
            }
            if (eleMax < charge) {
                eleMax = charge;
            }
            charges.add(charge);
        }

        for (int i = 0; i < mesh.getVertices().size(); i++) {
            float charge = charges.get(i);
            if (charge >= 0) {
                float t = charge / eleMax; // charge - min (0) / max - min (0)
                colors.add(new Color(1 - t, 1.f, 1 - t));
            } else {
                float t = (charge - eleMin) / (-eleMin); // charge - min / max (0) - min
                colors.add(new Color(t, t, 1.f));
            }
        }

        return colors;
    }

    public List<Color> computeAtomsColoring(Tunnel tunnel, Mesh mesh) {
        List<Color> colors = new ArrayList<>();
//
//        LiningResidues liningResidues = new LiningResidues();
//        Set<Atom> atoms = liningResidues.getAtoms(tunnel.getStructure(), tunnel, 0);
//
//        StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
//        StructureColorProfile colorProfile = (StructureColorProfile) colorController.getColorProfile(tunnel.getStructure());
//
//        for (Vertex v : mesh.getVertices()) {
//            float distance, r = 0, g = 0, b = 0, max = Float.MIN_VALUE, weight, sumWeights = 0;
//            Color atomColor;
//            float range = 5;
//
//            for (Atom atom : atoms) {
//                atomColor = colorProfile.getColor(atom);
//                distance = Tools.distance(atom.getPosition(), v.getPosition());
//                if (distance < range) {
//                    weight = (range - distance) / range;
//                    r += atomColor.getR() * weight;
//                    g += atomColor.getG() * weight;
//                    b += atomColor.getB() * weight;
//                    sumWeights += weight;
//                }
//            }
//            colors.add(new Color(r / sumWeights, g / sumWeights, b / sumWeights));
//        }
        return colors;
    }

    private void save(Tunnel tunnel, MacroGrid grid, int snapshot) {
        if (!macrogrids.containsKey(tunnel) || macrogrids.get(tunnel) == null) {
            macrogrids.put(tunnel, new HashMap<>());
        }
        macrogrids.get(tunnel).put(snapshot, grid);
    }

    public List<Number> getGraph(Tunnel tunnel) {
        return graph.get(tunnel);
    }

    public int[][][] getProbability(Tunnel tunnel) {
        return probability.get(tunnel);
    }

    public LevelSetSurface getSurface(Structure structure, int keyframe) {
        if (surfaces.get(structure) != null) {
            return surfaces.get(structure).get(keyframe);
        }
        return null;
    }

    /**
     * Registers event listeners
     *
     * @param listener
     */
    public void registerEventListener(MacroGridEventListener listener) {
        listeners.add(listener);
    }

    /**
     * Removes the computed multi-level grids for the given tunnel.
     *
     * @param tunnel
     * @param keyframe
     */
    public void removeComputedGrids(Tunnel tunnel) {
        if (macrogrids.containsKey(tunnel)) {
            for (Integer keyframe : new HashSet<>(macrogrids.get(tunnel).keySet())) {
                removeComputedGrid(tunnel, keyframe);
            }
        }
        macrogrids.remove(tunnel);
    }

    /**
     * Removes the computed multi-level grid for the given tunnel and
     * keyframeframe.
     *
     * @param tunnel
     * @param keyframe
     */
    public void removeComputedGrid(Tunnel tunnel, Integer keyframe) {
        if (macrogrids.containsKey(tunnel)) {
            macrogrids.get(tunnel).remove(keyframe);
            fireGridRemoveEvent(tunnel, keyframe);
        }
    }

    /**
     * Notify all listeners that a grid was removed.
     *
     * @param tunnel
     */
    private void fireGridRemoveEvent(Tunnel tunnel, Integer keyframe) {
        for (MacroGridEventListener listener : listeners) {
            listener.gridRemoved(new MacroGridEvent(tunnel, keyframe));
        }
    }

    /**
     * Notify all listeners that a similarity of two tunnels was computed.
     *
     * @param t1
     * @param t2
     * @param result
     */
    private void fireSimilarityEvent(Tunnel t1, Tunnel t2, String similarity, String intervals) {
        for (MacroGridEventListener listener : listeners) {
            listener.similarityComputed(new MacroGridSimilarityEvent(t1, t2, similarity, intervals));
        }
    }

    private void fireResidueSimilarityEvent(Tunnel t1, Tunnel t2, String similarity) {
        for (MacroGridEventListener listener : listeners) {
            listener.residueSimilarityComputed(new MacroGridSimilarityEvent(t1, t2, similarity, ""));
        }
    }

    public boolean isGridComputed(Tunnel tunnel, int snapshot) {
        return macrogrids
                .getOrDefault(tunnel, Collections.emptyMap())
                .containsKey(snapshot);
    }

    public MacroGrid getComputedGrid(Tunnel tunnel, int snapshot) {
        return macrogrids
                .getOrDefault(tunnel, Collections.emptyMap())
                .get(snapshot);
    }

    public float getExtrude() {
        return extrude;
    }

    public float getCubeSize() {
        return cubeSize;
    }

    public float getProbe() {
        return probe;
    }

    public boolean isUseSurface() {
        return useSurface;
    }

    public boolean isUseLabeling() {
        return useLabeling;
    }

    public boolean isAutomaticProbe() {
        return automaticProbe;
    }

    public ROITYPE getROIType() {
        return ROIType;
    }

    public Map<Tunnel, Map<Integer, MacroGrid>> getMacrogrids() {
        return macrogrids;
    }

    public float getEleMax() {
        return eleMax;
    }

    public float getEleMin() {
        return eleMin;
    }

    public float getThreshold() {
        return threshold;
    }

    /**
     * CentrLineSeghemt, CentrilineComparator and Interval classes for
     * similarity computations
     */
    private class CenterLineSegment {

        private Point3f location;
        private float distance;
        private float intersection;
        private float union;
        private float charge;

        public CenterLineSegment(Vector4f sphere, float distance) {
            this.distance = distance;
            this.location = new Point3f(sphere.x, sphere.y, sphere.z);
        }

        public CenterLineSegment(Vector4f sphere) {
            this(sphere, 0);
        }

        public float getDistance() {
            return distance;
        }

        public Point3f getLocation() {
            return location;
        }

        private void setDistance(float distance) {
            this.distance = distance;
        }

        private void addIntersectionVoxels(float voxels) {
            this.intersection += voxels;
        }

        private void addUnionVoxels(float voxels) {
            this.union += voxels;
        }

        private void addCharge(float charge) {
            this.charge += charge;
        }

        private float getCharge() {
            return this.charge;
        }

        private float getProbability() {
            if (union == 0) {
                return 0;
            } else {
                return (intersection / union) * 100.0f;
            }
        }

        @Override
        public boolean equals(Object obj) {
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final CenterLineSegment other = (CenterLineSegment) obj;
            if (this.location != other.location && (this.location == null || !this.location.equals(other.location))) {
                return false;
            }
            return true;
        }

        @Override
        public int hashCode() {
            int hash = 7;
            hash = 83 * hash + (this.location != null ? this.location.hashCode() : 0);
            return hash;
        }
    }

    public class CenterLineDistanceComparator implements Comparator<CenterLineSegment> {

        @Override
        public int compare(CenterLineSegment x, CenterLineSegment y) {
            // -1 go first
            if (x.getDistance() < y.getDistance()) {
                return -1;
            }
            if (x.getDistance() > y.getDistance()) {
                return 1;
            }
            return 0;
        }
    }

    private class Interval {

        public float x, y;

        public Interval(float x, float y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public String toString() {
            return "[" + x + ", " + y + "]";
        }
    }

    /**
     * Represents the trajectory of the vertex during the interpolation
     */
    public class Move {

        public Vector3f start;
        public Vector3f end;

        public Move(Vector3f start, Vector3f end) {
            this.start = new Vector3f(start);
            this.end = new Vector3f(end);
        }
    }
}
