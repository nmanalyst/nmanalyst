package cz.caver.visualization.tunnel.molecollar.v2;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.asymmetric.crosssection.BoundingCone;
import cz.caver.asymmetric.tools.Tools;
import cz.caver.controller.algorithm.marchingcubes.CubeConfiguration;
import cz.caver.visualization.newAPI.dataitem.molecule.ResidueDataItem;
import cz.caver.visualization.newAPI.dataprovider.AbstractDataProvider;
import cz.caver.visualization.tunnel.molecollar.VolumeComputation;
import cz.caver.visualization.tunnel.options.TunnelVisualizationOptionsPanelController;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import lombok.NonNull;
import org.apache.commons.io.FilenameUtils;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * This controller is responsible for storing data and various settings needed for MoleCollar visualization.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = MoleCollarController_v2.class)
public class MoleCollarController_v2 extends AbstractDataProvider<MoleCollarArgs> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The name of a folder where all computed tunnel volumes are stored.
     */
    private static final String SURFACES_DIR = "tunnel_surfaces";
    /**
     * The map of folders with precomputed volumes for each tunnel.
     */
    private final Map<Tunnel, File> folders = new HashMap<>();

//==============================================================================
// Factory
//==============================================================================
    /**
     * Returns a default instance of this controller using the lookup API.
     *
     * @return instance of this controller
     */
    public static final MoleCollarController_v2 getDefault() {
        return Lookup.getDefault().lookup(MoleCollarController_v2.class);
    }

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link MoleCollarController_v2} with default values.
     */
    public MoleCollarController_v2() {
        super(Runtime.getRuntime().availableProcessors());
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Computes a common up-vector for a set of vectors.
     *
     * @param vectors the collection of vectors for which the common up-vector will be computed
     *
     * @return the common up-vector
     */
    private Vector3f computeCommonDir(Collection<Vector3f> vectors) {
        // Computes a common up dir vector.
        BoundingCone bc = new BoundingCone(vectors);
        Vector3f commonDir = Tools.toVector3f(bc.getCone());
        Vector3f dirUp = new Vector3f(0f, 1f, 0f);
        if (commonDir.y > 0.9f) {
            if (commonDir.x > 0.9f) {
                dirUp.z = 1f;
            } else {
                dirUp.x = 1f;
            }
        }
        return dirUp;
    }

    /**
     * Computes MoleCollar cross sections for a given tunnel.
     *
     * @param tunnel   the tunnel for which the cross sections should be computed
     * @param residues the map of all residues that should be used in computation
     * @param indices  the list of sphere indices for each keyframe
     *
     * @return the list of computed MoleCollar data items
     */
    private /*Promise<List<MoleCollarDataItem>>*/ List<MoleCollarDataItem_v2> computeCrossSections(
                    @NonNull Tunnel tunnel,
                    @NonNull Map<Integer, Set<ResidueDataItem>> residues,
                    @NonNull Map<Integer, Integer> indices) {

        Map<Integer, Point3f> positions = new HashMap<>();
        Map<Integer, Vector3f> normals = new HashMap<>();

        // init visualization with empty dataset
        //MoleCollarDataset dataset = new MoleCollarDataset();
        //setDataset(TunnelDataType.MC, dataset);
        // Initializes the MarchingCubes on AWT thread as the async could result in unpredictable behavirour.
        CubeConfiguration.initialize();

        Map<Integer, File> volumes = getVolumeFiles(tunnel);

        // Skips keyframes that we do not have a volume for.
        List<Integer> keyframes = new ArrayList<>();
        indices.keySet().stream().
                filter((keyframe) -> (volumes.containsKey(keyframe))).
                forEachOrdered((keyframe) -> {
                    keyframes.add(keyframe);
                });

        // Get tunnel direction spheres from Application Settings
        int spheres = TunnelVisualizationOptionsPanelController.getTunnelDirectionSpheres();

        // Computes the cutting plane normal for each keyframe.
        keyframes.forEach((keyframe) -> {
            TunnelSnapshot ts = tunnel.getTunnelSnapshotById(keyframe);
            Vector3f dir = TunnelUtils.tunnelDirection(ts, indices.get(keyframe), spheres);
            normals.put(keyframe, dir);
            positions.put(keyframe, VecmathUtils.asPoint3f(ts.getSphere(indices.get(keyframe))));
        });

        // Computes a common up dir vector.
        Vector3f dirUp = computeCommonDir(normals.values());

        // Setups parallel computation of cross-sections.
        int processors = Runtime.getRuntime().availableProcessors();
        List<List<Integer>> keyframesPerProcessor = new ArrayList<>(processors);
        for (int i = 0; i < processors; i++) {
            keyframesPerProcessor.add(new ArrayList<>());
        }

        // Assigns a keyframe to a processor.
        keyframes.stream().forEach((keyframe) -> {
            int processor = keyframe % processors;
            keyframesPerProcessor.get(processor).add(keyframe);
        });

        // Creates the individual tasks for each processor.
        List<ContourComputation_v2> computations = keyframesPerProcessor.stream()
                .map(kfs -> {
                    ContourComputation_v2 cc = new ContourComputation_v2(kfs, tunnel, positions, dirUp, residues, normals);
                    // add chunk listeners
                    //cc.addChunkListener(this::addContours);
                    return cc;
                }).collect(Collectors.toList());

        // Runs the computation on multiple processors.
        List<MoleCollarDataItem_v2> list = null;
        try {
            // Computes cross-sections.
            list = computeAsyncTask(
                    "Computing cross-section for " + keyframes.size() + " snapshots.", computations)
                    .thenApply(all -> {
                        return all.stream()
                                .flatMap(Collection::stream)
                                .collect(Collectors.toList());
                    }).get();
        } catch (InterruptedException | ExecutionException ex) {
            Exceptions.printStackTrace(ex);
        }

        // Makes sure that we do not return null.
        if (list == null) {
            return new ArrayList<>();
        }
        return list;
    }

    /**
     * Loads and returns the pre-computed volumes files for a given tunnel.
     *
     * @param tunnel the tunnel
     */
    private HashMap<Integer, File> getVolumeFiles(Tunnel tunnel) {
        HashMap<Integer, File> files = new HashMap<>();
        for (File file : folders.get(tunnel).listFiles()) {
            if (!file.isDirectory()) {
                String[] parts = file.getName().split("_");
                int keyframe = Integer.parseInt(FilenameUtils.removeExtension(parts[parts.length - 1]));
                files.put(keyframe, file);
            }
        }
        return files;
    }

    /**
     * Adds a given contours on EDT into a currently stored dataset.
     *
     * @param contours the contours to be added
     */
    private void addContours(List<MoleCollarDataItem_v2> contours) {
        // TODO coallesce events, do this in a similar way as requestRefresh is done
        //EventQueue.invokeLater(() -> {
        //    this.<MoleCollarDataset>getDataset(TunnelDataType.MC).addDataItems(contours);
        //});
    }

//==============================================================================
// IDataProvider
//==============================================================================    
    /**
     * {@inheritDoc}
     * <p>
     * @throws IllegalStateException if the computation files to create directory for storing the volumes.
     */
    @Override
    protected void compute(MoleCollarArgs args) {
        if (!folders.containsKey(args.getTunnel())) {
            String caverDir = (String) Configuration.getDefault().getParameter(Configuration.PARAM_CAVER_HOME_DIR);
            File surfacesDir = new File(caverDir, SURFACES_DIR);

            Calendar calendar = Calendar.getInstance();
            String dateString = new SimpleDateFormat("yyyyddMMHHmmss").format(calendar.getTime());
            File dir = new File(surfacesDir, dateString + '_' + args.getTunnel().getStructure().getName());

            if (!dir.mkdirs()) {
                throw new IllegalStateException("Failed to create a directory (" + dir + ") for storing the volumes.");
            }

            int startFrame = 0;
            int endFrame = args.getTunnel().getStructure().getKeyframeCount() - 1;

            // Setups parallel computation.
            int processors = Runtime.getRuntime().availableProcessors();

            List<List<TunnelSnapshot>> processorSnapshots = new ArrayList<>(processors);
            for (int i = 0; i < processors; i++) {
                processorSnapshots.add(new ArrayList<>());
            }

            args.getTunnel().getTunnelSnapshots().forEach((ts) -> {
                int frame = ts.getSnapshotId();
                if (!(frame < startFrame || frame > endFrame)) {
                    // Assigns a tunnel snapshot to a processor.
                    int processor = frame % processors;
                    processorSnapshots.get(processor).add(ts);
                }
            });

            Set<VolumeComputation> computations = processorSnapshots.stream()
                    .map(tss -> new VolumeComputation(dir, args.getTunnel(), tss))
                    .collect(Collectors.toSet());

            String message = "Computing tunnel surfaces for " + args.getTunnel().getTunnelSnapshotCount() + " snapshots.";

            try {
                computeAsyncTask(message, computations).get();
            } catch (InterruptedException ex) {
                Exceptions.printStackTrace(ex);
            } catch (ExecutionException ex) {
                Exceptions.printStackTrace(ex);
            }
        } else {
            // volumes are already computed
            //List<MoleCollarDataItem_v2> items = computeCrossSections(args.getTunnel(), args.getResidues(), args.getIndices());
        }
    }

//==============================================================================
// OLD
//==============================================================================
//    
//    /**
//     * Log.
//     */
//    private Log log = new Log(MoleCollarController_v2.class);
//    /**
//     * The name of a folder where all computed tunnel volumes are stored.
//     */
//    private static final String SURFACES_DIR = "tunnel_surfaces";
//    /**
//     * The map with stored volume files for each keyframe for the current tunnel.
//     */
//    //private final SortedMap<Integer, Volume> volumes = new TreeMap<>();
//    private final SortedMap<Integer, File> volumes = new TreeMap<>();
//    /**
//     * The map of folders with precomputed volumes for each tunnel.
//     */
//    private final Map<Tunnel, File> folders = new HashMap<>();
//    /**
//     * The set of registered contour properties.
//     */
//    private final Set<GenericProperty> contourProperties = new HashSet<>();
//    /**
//     * The map of cutting plane positions for each keyframe.
//     */
//    private final Map<Integer, Point3f> positions = new HashMap<>();
//    /**
//     * The map of cutting plane normals for each keyframe.
//     */
//    private final Map<Integer, Vector3f> normals = new HashMap<>();
//    /**
//     * The clip plane used for 3D visualization.
//     */
//    private ClipPlane clipPlane = null;
//    /**
//     * The clip plane update flag.
//     */
//    private boolean clipPlaneEnabled = false;
//    /**
//     * The clip plane image supplier.
//     */
//    private Supplier<ClipPlaneImage> clipPlaneImageSupplier = null;
//
//    /**
//     * Constructs a new MoleCollar controller and registers required biochemical properties.
//     */
//    public MoleCollarController_v2() {
//        super(Runtime.getRuntime().availableProcessors());
//        DynamicsController dc = Lookup.getDefault().lookup(DynamicsController.class);
//        dc.registerListener(this);
//    }
//
//    /**
//     * Returns a map of all stored volume files.
//     *
//     * @return the map of all stored volume files
//     */
//    public SortedMap<Integer, File> getVolumes() {
//        return volumes;
//    }
//
//    /**
//     * Stores a new volume for the given keyframe.
//     *
//     * @param keyframe the associated keyframe
//     * @param volume   the new volume to store
//     */
////    public void addVolume(int keyframe, Volume volume) {
////        volumes.put(keyframe, volume);
////    }
//    /**
//     * Sets a folder as a source for tunnel volumes.
//     *
//     * @param tunnel the tunnel for which the source folder will be set
//     * @param folder the folder with tunnel volumes
//     *
//     * @throws IllegalArgumentException if {@code tunnel} is {@code null}
//     * @throws IllegalArgumentException if {@code folder} is {@code null}
//     */
//    public void setSourceFolder(Tunnel tunnel, File folder) throws IllegalArgumentException {
//        folders.put(
//                CodeUtils.requireNonNull(tunnel, "tunnel"),
//                CodeUtils.requireNonNull(folder, "folder"));
//    }
//
//    /**
//     * Returns source folders for tunnel volumes.
//     */
//    public Map<Tunnel, File> getSourceFolders() {
//        return folders;
//    }
//
//    /**
//     * Computes data for MoleCollar visualization on a separate thread.
//     *
//     * @param tunnel              the corresponding tunnel
//     * @param precomputedResidues the map of precomputed residues for each keyframe
//     * @param sphereIndices       the map of sphere indices (i.e., place where to cut) for each keyframe
//     *
//     * @throws IOException when making of {CAVER_HOME}/tunnel_surfaces dir failed
//     */
//    public Promise<List<MoleCollarDataItem>> compute(
//            Tunnel tunnel,
//            Map<Integer, Set<TunnelLiningResidueDataItem>> precomputedResidues,
//            Map<Integer, Integer> sphereIndices) throws IOException {
//
//        clear();
//
//        if (!folders.containsKey(tunnel)) {
//            String caverDir = (String) Configuration.getDefault().getParameter(Configuration.PARAM_CAVER_HOME_DIR);
//            File surfacesDir = new File(caverDir, MoleCollarController_v2.SURFACES_DIR);
//
//            Calendar calendar = Calendar.getInstance();
//            String dateString = new SimpleDateFormat("yyyyddMMHHmmss").format(calendar.getTime());
//            File dir = new File(surfacesDir, dateString + '_' + tunnel.getStructure().getName());
//
//            if (!dir.mkdirs()) {
//                throw new IOException("Failed to create directory " + dir);
//            }
//
//            int startFrame = 0;
//            int endFrame = tunnel.getStructure().getKeyframeCount() - 1;
//
//            // Setups parallel computation.
//            int processors = Runtime.getRuntime().availableProcessors();
//
//            List<List<TunnelSnapshot>> processorSnapshots = new ArrayList<>(processors);
//            for (int i = 0; i < processors; i++) {
//                processorSnapshots.add(new ArrayList<>());
//            }
//
//            tunnel.getTunnelSnapshots().forEach((ts) -> {
//                int frame = ts.getSnapshotId();
//                if (!(frame < startFrame || frame > endFrame)) {
//                    // Assigns a tunnel snapshot to a processor.
//                    int processor = frame % processors;
//                    processorSnapshots.get(processor).add(ts);
//                }
//            });
//
//            Set<VolumeComputation> computations = processorSnapshots.stream()
//                    .map(tss -> new VolumeComputation(dir, tunnel, tss))
//                    .collect(Collectors.toSet());
//
//            String message = "Computing tunnel surfaces for " + tunnel.getTunnelSnapshotCount() + " snapshots.";
//
//            return computeAsyncTask(message, computations)
//                    .thenCompose(r -> {
//                        // Schedule when volume computations completed successfuly
//                        folders.put(tunnel, dir);
//                        return computeCrossSections(tunnel, precomputedResidues, sphereIndices);
//                    });
//        } else {
//            // volumes are already computed
//            return computeCrossSections(tunnel, precomputedResidues, sphereIndices);
//        }
//    }
//
//    /**
//     * Returns {@code true} if there is a pending MoleCollar computation or {@code false} otherwise.
//     *
//     * @return {@code true} if there is a pending computation, {@code false} otherwise
//     */
//    public boolean isComputationPending() {
//        return isAsyncTaskPending();
//    }
//
//    /**
//     * Cancels a pending MoleCollar computation if any.
//     */
//    public void cancelComputation() {
//        cancelAsyncTask();
//    }
//
//    /**
//     * Loads the pre-computed volumes files a given tunnel.
//     *
//     * @param tunnel the tunnel
//     */
//    private void setVolumeFiles(Tunnel tunnel) {
//        for (File file : folders.get(tunnel).listFiles()) {
//            if (!file.isDirectory()) {
//                String[] parts = file.getName().split("_");
//                int keyframe = Integer.parseInt(FilenameUtils.removeExtension(parts[parts.length - 1]));
//                volumes.put(keyframe, file);
//            }
//        }
//    }
//
//    /**
//     * Computes the MoleCollar cross sections for a given tunnel.
//     *
//     * @param ph                  the progress handle that will be updated in order to inform user about current status
//     * @param tunnel              the tunnel for which the cross sections should be computed
//     * @param precomputedResidues a map of all residues that should be used in visualization
//     * @param sphereIndices       the list of sphereIndices for each keyframe
//     *
//     * @return the list of computed MoleCollar data items
//     */
//    private Promise<List<MoleCollarDataItem>> computeCrossSections(
//            Tunnel tunnel,
//            Map<Integer, Set<TunnelLiningResidueDataItem>> precomputedResidues,
//            Map<Integer, Integer> sphereIndices) {
//
//        normals.clear();
//        positions.clear();
//
//        // init visualization with empty dataset
//        MoleCollarDataset dataset = new MoleCollarDataset();
//        setDataset(TunnelDataType.MC, dataset);
//
//        // Initializes the MarchingCubes on AWT thread as the async could result in unpredictable behavirour.
//        CubeConfiguration.initialize();
//
//        // AJ: no more need to do it async (setVolumeFiles = fast, other is async)
//        setVolumeFiles(tunnel);
//
//        // Skips keyframes that we do not have a volume for.
//        List<Integer> keyframes = new ArrayList<>();
//        sphereIndices.keySet().stream().
//                filter((keyframe) -> (volumes.containsKey(keyframe))).
//                forEachOrdered((keyframe) -> {
//                    keyframes.add(keyframe);
//                });
//
//        // Get tunnel direction spheres from Application Settings
//        int spheres = TunnelVisualizationOptionsPanelController.getTunnelDirectionSpheres();
//
//        // Computes the cutting plane normal for each keyframe.
//        keyframes.forEach((keyframe) -> {
//            TunnelSnapshot ts = tunnel.getTunnelSnapshotById(keyframe);
//            Vector3f dir = TunnelUtils.tunnelDirection(ts, sphereIndices.get(keyframe), spheres);
//            normals.put(keyframe, dir);
//            positions.put(keyframe, VecmathUtils.asPoint3f(ts.getSphere(sphereIndices.get(keyframe))));
//        });
//
//        // Computes a common up dir vector.
//        BoundingCone bc = new BoundingCone(normals.values());
//        Vector3f commonDir = Tools.toVector3f(bc.getCone());
//        Vector3f dirUp = new Vector3f(0f, 1f, 0f);
//        if (commonDir.y > 0.9f) {
//            if (commonDir.x > 0.9f) {
//                dirUp.z = 1f;
//            } else {
//                dirUp.x = 1f;
//            }
//        }
//
//        // Setups parallel computation of cross-sections.
//        int processors = Runtime.getRuntime().availableProcessors();
//        List<List<Integer>> keyframesPerProcessor = new ArrayList<>(processors);
//        for (int i = 0; i < processors; i++) {
//            keyframesPerProcessor.add(new ArrayList<>());
//        }
//
//        // Assigns a keyframe to a processor.
//        keyframes.stream().forEach((keyframe) -> {
//            int processor = keyframe % processors;
//            keyframesPerProcessor.get(processor).add(keyframe);
//        });
//
//        // Creates the individual tasks for each processor.
//        List<ContourComputation> computations = keyframesPerProcessor.stream()
//                .map(kfs -> {
//                    ContourComputation cc = new ContourComputation(kfs, tunnel, positions, dirUp,
//                            precomputedResidues, normals);
//                    // add chunk listeners
//                    cc.addChunkListener(this::addContours);
//                    return cc;
//                }).collect(Collectors.toList());
//
//        // Computes cross-sections.
//        Promise<List<MoleCollarDataItem>> promise = computeAsyncTask(
//                "Computing cross-section for " + keyframes.size() + " snapshots.", computations)
//                .thenApply(all -> {
//                    return all.stream()
//                            .flatMap(Collection::stream)
//                            .collect(Collectors.toList());
//                });
//
//        return promise;
//    }
//
//    /**
//     * Adds given contours on EDT into a currently stored dataset.
//     *
//     * @param contours the contours to be added
//     */
//    private void addContours(List<MoleCollarDataItem> contours) {
//        // add contour on EDT
//        // TODO coallesce events, do this in a similar way as requestRefresh is done
//        EventQueue.invokeLater(() -> {
//            this.<MoleCollarDataset>getDataset(TunnelDataType.MC).addDataItems(contours);
//        });
//    }
//
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public void clear() {
//        clearDataset(TunnelDataType.MC);
//        volumes.clear();
//        normals.clear();
//        positions.clear();
//
//        // Clears clip plane
//        clearClipPlaneImage();
//        setClipPlaneEnabled(false);
//        if (clipPlane != null) {
//            // AJ: clip plane was left behind if not removed
//            // TODO hide and re-use, correct transformation has to be set
//            removeClipPlane(clipPlane);
//        }
//        clipPlane = null;
//
//        //removeAllClusters();
//        //removeAllContours();
//        //resetScales();
//    }
//
//    /**
//     * Updates the clip plane.
//     *
//     * @param enabled if {@code true} clip plane will be activated; if {@code false} the clip plane will be deactivated
//     *                (hidden)
//     */
//    public void setClipPlaneEnabled(boolean enabled) {
//        boolean oldEnabled = clipPlaneEnabled;
//        clipPlaneEnabled = enabled;
//
//        if (clipPlaneEnabled) {
//            MoleCollarDataset dataset = getFirstDataset();
//            if (dataset == null || dataset.isEmpty()) {
//                return;
//            }
//
//            Structure structure = getStructure(dataset);
//
//            int keyframe = 0;
//            if (structure.isDynamic()) {
//                int current = structure.getCurrentKeyFrameSafe();
//                // find nearest tunnel snapshot
//                Tunnel tunnel = getTunnel(dataset); // AJ: should I use getActiveTunnel() ???
//
//                int[] dist = tunnel.getTunnelSnapshots().stream()
//                        .mapToInt(ts -> Math.abs(current - ts.getSnapshotId()))
//                        .toArray();
//
//                int min = dist[0];
//                int minIdx = 0;
//                for (int i = 1; i < dist.length; i++) {
//                    if (dist[i] < min) {
//                        min = dist[i];
//                        minIdx = i;
//                    }
//                }
//
//                DynamicsController dc = Lookup.getDefault().lookup(DynamicsController.class);
//
//                // update structure's keyframe
//                int nearest = tunnel.getTunnelSnapshotByIndex(minIdx).getSnapshotId();
//                if (structure.equals(dc.getStructure())) {
//                    // structure is active in DynamicsController, use it
//                    dc.setCurentFrame(nearest);
//                } else {
//                    structure.setCurrentFrame(nearest);
//                }
//
//                keyframe = nearest;
//            }
//
//            updateClipPlane(keyframe, oldEnabled == false);
//        } else {
//            if (clipPlane != null) {
//                clipPlane.setVisible(false);
//
//                ClipPlaneManager cpm = Lookup.getDefault().lookup(ClipPlaneManager.class);
//                cpm.updateClipPlane(clipPlane);
//            }
//        }
//    }
//
//    private void removeClipPlane(ClipPlane clipPlane) {
//        ClipPlaneManager cpm = Lookup.getDefault().lookup(ClipPlaneManager.class);
//        cpm.removeClipPlane(clipPlane);
//    }
//
//    /**
//     * Returns the {@link Structure} associated with the {@code dataset}.
//     *
//     * @param dataset dataset
//     *
//     * @return structure or {@code null} if the dataset is empty
//     */
//    private Structure getStructure(MoleCollarDataset dataset) {
//        if (dataset.isEmpty()) {
//            return null;
//        }
//        return getTunnel(dataset).getStructure();
//    }
//
//    private Tunnel getTunnel(MoleCollarDataset dataset) {
//        if (dataset.isEmpty()) {
//            return null;
//        }
//        // AJ: there is only one MC dataset for only one tunnel available at a
//        // time, am I right?
//        return dataset.getDataItem(0).getTunnel();
//    }
//
//    /**
//     * Constructs a clip plane in 3D corresponding to the cutting planed used for computing MoleCollar visualization a
//     * specified keyframe.
//     *
//     * @param keyframe the keyframe.
//     */
//    private void updateClipPlane(int keyframe, boolean updateImage) {
//        MoleCollarDataset dataset = getFirstDataset();
//
//        if (dataset != null && !dataset.isEmpty()) {
//            RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
//            ClipPlaneManager cpm = Lookup.getDefault().lookup(ClipPlaneManager.class);
//            ClipPlaneImageManager cpim = Lookup.getDefault().lookup(ClipPlaneImageManager.class);
//
//            Structure structure = getStructure(dataset);
//
//            if (!positions.containsKey(keyframe) || !normals.containsKey(keyframe)) {
//                if (clipPlane != null
//                        && cpm.getStructureClipPlanes(structure).contains(clipPlane)) {
//                    // hide clip plane
//                    clipPlane.setVisible(false);
//                    cpm.updateClipPlane(clipPlane);
//                }
//                return;
//            }
//
//            RenderableStructure rs = rm.getRenderableStructure(structure);
//
//            DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
//            Camera camera = dm.getCamera(DisplayType.DEFAULT);
//            camera.setRotationMatrixToIdentity();
//            camera.computeFromRotationMatrix();
//            // TODO zoom to clip plane
//            CenteringUtils.center(new Point3f(), 17.5f); // AJ: introduce setting or a constant is enough?
//
//            Point3f pos = positions.get(keyframe);
//            Vector3f dir = normals.get(keyframe);
//            Vector3f translation = new Vector3f(pos);
//            translation.negate();
//            rs.setCenteringTranslation(translation); // puts bottleneck as a center of the structure
//            rs.setTranslation(new Vector3f());       // resets the others translations to 0,0,0
//
//            Plane3f plane = new Plane3f(dir, pos);
//            Matrix3f basis = plane.getBasis();
//            basis.transpose();
//
//            Matrix4f rotation = new Matrix4f();
//            rotation.setIdentity();
//            rotation.setRotation(basis);
//            rs.setRotation(rotation);
//
//            if (clipPlane == null
//                    || !cpm.getStructureClipPlanes(structure).contains(clipPlane)) {
//                // create clip plane if not existing or invalid
//                clipPlane = cpm.createClipPlane(structure);
//                updateImage = true;
//            }
//
//            if (updateImage && clipPlaneImageSupplier != null) {
//                // set clip plane image if provided
//                ClipPlaneImage cpi = clipPlaneImageSupplier.get();
//                cpim.setClipPlaneImage(clipPlane, cpi.image, cpi.scale);
//            }
//
//            // TODO re-design where to keep matrices or their updating
//            setClipPlaneMatrices(clipPlane, rs);
//
//            clipPlane.setClipTunnels(true);
//            clipPlane.setEnabled(true);
//            clipPlane.setVisible(true);
//            clipPlane.setLocked(true);
//            cpm.updateClipPlane(clipPlane);
//        }
//    }
//
//    private void setClipPlaneMatrices(ClipPlane cp, RenderableStructure rs) {
//        Camera camera = DisplayManager.getDefault().getCamera(DisplayType.DEFAULT);
//
//        Matrix4f rotation = new Matrix4f(rs.getRotation());
//        Matrix4f translation = new Matrix4f();
//        translation.setIdentity();
//        translation.setTranslation(rs.getTranslation());
//        translation.transpose();
//
//        Vector3f sceneCenter = rs.getSceneCenter();
//        Matrix4f m = new Matrix4f();
//        m.setIdentity();
//        m.mul(rotation);
//        m.mul(translation);
//        m.m30 -= sceneCenter.x;
//        m.m31 -= sceneCenter.y;
//        m.m32 -= sceneCenter.z;
//
//        cp.setCameraRotation(camera.getRotationMatrix());
//        cp.setStructureTransformation(m);
//    }
//
//    /**
//     * Sets an image for a clip plane in 3D.
//     */
//    public void setClipPlaneImage(Supplier<ClipPlaneImage> imageSupplier) {
//        clipPlaneImageSupplier = imageSupplier;
//    }
//
//    /**
//     * Removes the current image from a clip plane in 3D.
//     */
//    public void clearClipPlaneImage() {
//        clipPlaneImageSupplier = null;
//
//        if (clipPlane != null) {
//            ClipPlaneImageManager cpim = Lookup.getDefault().lookup(ClipPlaneImageManager.class);
//            cpim.clearClipPlaneImage(clipPlane);
//        }
//
//        RenderingRefresher.requestRefresh();
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * When invoked the clip plane will be updated.
//     */
//    @Override
//    public void onDynamicsStateChanged(Structure structure) {
//        if (clipPlaneEnabled) {
//            updateClipPlane(structure.getCurrentKeyframe(), false);
//        }
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * Stores the current AnimoAminoMiner settings.
//     */
//    @Override
//    public Object save(SaveContext context) throws Exception {
//        StorableMoleCollarSettings storableSettings = new StorableMoleCollarSettings();
//
//        if (getFirstDataset() != null) {
//            storableSettings.dataset = Optional.of(new StorableDataset(getFirstDataset(), context));
//        }
//        return storableSettings;
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * Loads stored AnimoAminoMiner settings and starts computation of the visualization for an active tunnel.
//     */
//    @Override
//    public void load(Object data, LoadContext context) throws Exception {
//        StorableMoleCollarSettings storableSettings = (StorableMoleCollarSettings) data;
//        if (storableSettings.dataset.isPresent()) {
//            storableSettings.dataset.get().restore(getFirstDataset(), context);
//        }
//    }
//
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public List<List<File>> saveExtraData(boolean saveInputData) throws Exception {
//        return null;
//    }
//
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public void loadExtraData(File directory) throws Exception {
//    }
//
//    /**
//     * The helper clip plane image class used to display the image on a clip plane.
//     */
//    public static class ClipPlaneImage {
//
//        /**
//         * The actual image.
//         */
//        private BufferedImage image;
//        /**
//         * The scaling factor.
//         */
//        private float scale;
//
//        /**
//         * Constructs a new clip plane image.
//         *
//         * @param image the image to be shown
//         * @param scale the scaling factor
//         */
//        public ClipPlaneImage(BufferedImage image, float scale) {
//            this.image = image;
//            this.scale = scale;
//        }
//
//    }
//
//}
}
