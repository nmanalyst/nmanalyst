package cz.visitlab.visualization.tunnel.molecollar;

import com.caversoft.log.Log;
import com.caversoft.tunnel.model.Tunnel;
import cz.visitlab.asymmetric.crosssection.Volume;
import cz.visitlab.core.collections.CollectionUtils;
import cz.visitlab.core.controller.progress.ListenableRunnable;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;

/**
 * A task for computation of tunnel slice data items with contours. The task is designed such that it enables to run
 * multiple computation in parallel.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ContourComputationTask extends ListenableRunnable {

//==============================================================================
// Variables
//==============================================================================
    /**
     * Log.
     */
    private Log log = new Log(ContourComputationTask.class);
    /**
     * The tunnel for which the contours should be computed. This is used only for logging.
     */
    private final Tunnel tunnel;
    /**
     * The tunnel slices assigned to this task.
     */
    private final Collection<? extends TunnelSliceDataItem> slices;
    /**
     * The the map with files containing tunnel volumes for each snapshot.
     */
    private final Map<Integer, File> volumes;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ContourComputationTask} for specified list of items.
     *
     * @param tunnel  the tunnel for which the contours should be computed
     * @param slices  the list of data items whose contours will be computed in this task
     * @param volumes the map with files containing volumes for the specified tunnel for each snapshot
     */
    public ContourComputationTask(@NonNull Tunnel tunnel, @NonNull Collection<? extends TunnelSliceDataItem> slices, @NonNull Map<Integer, File> volumes) {
        super(slices.size());

        this.slices = slices;
        this.tunnel = tunnel;
        this.volumes = volumes;

    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked it computes the contours for the assigned tunnel slice items.
     */
    @Override
    public void run() throws Exception {
        // Explodes the slices to a map per snapshot.
        Map<Integer, HashSet<TunnelSliceDataItem>> slicesPerSnapshot = new HashMap<>();
        slices.forEach(slice -> {
            CollectionUtils.addToMapOfHashSets(slicesPerSnapshot, slice.getSnapshot(), slice);
        });

        for (Integer snapshot : slicesPerSnapshot.keySet()) {
            // Checks for cancellation.
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }

            // Loads a volume from the file.
            Volume volume = null;
            try {
                if (volumes.get(snapshot) != null) {
                    volume = Volume.load(volumes.get(snapshot));
                }
            } catch (IOException ex) {
                log.error(String.format("Failed to load surface of %s for snapshot %s.", tunnel.getName(), snapshot), ex);
            }

            // It can happen that volume is null, e.g., an IOException can be trown or we simply do not have the volume file for the snapshot.
            if (volume == null) {
                log.warn(String.format("Skipping snapshot %s. Surface not available.", snapshot));
                continue;
            }

            // Computes contour for each assigned tunnel slice along the tunnel.
            for (TunnelSliceDataItem slice : slicesPerSnapshot.get(snapshot)) {
                slice.computeContour(volume);
                progress(1); // notified about the progress
            }
        }
    }

//==============================================================================
// Deprecated Code
//==============================================================================
//    /**
//     * The list of snapshots that should be evaluated.
//     */
//    private final List<Integer> snapshots;
//    /**
//     * The map with (multiple) positions of the cutting plane for each snapshot
//     */
//    private final Map<Integer, List<Point3f>> positions;
//    /**
//     * The map of with (multiple) normals of the cutting plane for each snapshot
//     */
//    private final Map<Integer, List<Vector3f>> normals;
//    /**
//     * The common up vector for all computations.
//     */
//    private final Vector3f dirUp;
//    /**
//     * The set of tunnel lining residues for each snapshot (first key) and position (second key).
//     */
//    private final NestedHashMap<Integer, Integer, Set<ResidueDataItem>> residues;
//    /**
//     * Lock that is used to sync access to angles in TunnelLiningResidue DI.
//     */
//    private static final Object lock = new Object();
//
//    /**
//     * Constructs a new {@link ContourComputation_v2} for specified parameters. The tasks is capable of computing
//     * multiple positions along the tunnel per snapshots but these are computed in serial manner.
//     *
//     * @param tunnel    the tunnel for which the contours should be computed
//     * @param snapshots the list of snapshots that should be evaluated
//     * @param positions the map of with (multiple) positions of the cutting plane for each snapshot
//     * @param normals   the map of with (multiple) normals of the cutting plane for each snapshot
//     * @param dirUp     the common up vector all computations
//     * @param residues  the set of tunnel lining residues for each snapshot (first key) and position (second key)
//     * @param volumes   the map with files containing volumes for the specified tunnel for each snapshot 
//     *
//     */
//    public ContourComputationTask(
//            @NonNull Tunnel tunnel,
//            @NonNull List<Integer> snapshots,
//            @NonNull Map<Integer, List<Point3f>> positions,
//            @NonNull Map<Integer, List<Vector3f>> normals,
//            @NonNull Vector3f dirUp,
//            @NonNull NestedHashMap<Integer, Integer, Set<ResidueDataItem>> residues,
//            @NonNull Map<Integer, File> volumes
//    ) {
//        super(snapshots.size());
//        this.tunnel = tunnel;
//        this.snapshots = snapshots;
//        this.positions = positions;
//        this.normals = normals;
//        this.dirUp = dirUp;
//        this.residues = residues;
//        this.volumes = volumes;
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * When invoked it computes the MoleCollar data items.
//     */
//    @Override
//    public List<TunnelSliceDataItem> call() throws Exception {
//        List<TunnelSliceDataItem> items = new ArrayList<>();
//
//        for (Integer snapshot : snapshots) {
//            // Checks for cancellation.
//            if (Thread.interrupted()) {
//                throw new InterruptedException();
//            }
//
//            // Checks if the positions and normals were correctly defined.
//            if (positions.get(snapshot).size() != normals.get(snapshot).size()) {
//                log.error(String.format("Skipping snapshot %s. The amount of positions and normals was different.", snapshot));
//                continue;
//            }
//
//            // Loads a volume from the file.
//            Volume volume = null;
//            try {
//                if (volumes.get(snapshot) != null) {
//                    volume = Volume.load(volumes.get(snapshot));
//                }
//            } catch (IOException ex) {
//                log.error(String.format("Failed to load surface of %s for snapshot %s.", tunnel.getName(), snapshot), ex);
//            }
//
//            // It can happen that volume is null, e.g., an IOException can be trown or we simply do not have the volume file for the snapshot.
//            if (volume == null) {
//                log.warn(String.format("Skipping snapshot %s. Surface not available.", snapshot));
//                continue;
//            }
//
//            // Computes contour for each requested position along the tunnel.
//            for (int index = 0; index < positions.get(snapshot).size(); index++) {
//                Vector3f normal = normals.get(snapshot).get(index);
//                Point3f position = positions.get(snapshot).get(index);
//
//                TunnelSliceDataItem item = computeContour(snapshot, index, volume, position, normal, dirUp, residues.get(snapshot, index));
//                items.add(item);
//                publish(Collections.singletonList(item));
//            }
//            progress(1);
//        }
//
//        return items;
//    }
//
//    /**
//     * Computes a contour. It can return {@code null} if there is no cross-section.
//     *
//     * @param tunnel   the tunnel representation
//     * @param snapshot the snapshot
//     * @param volume   the precomputed tunnel volume to cut
//     * @param position the position of the cutting plane
//     * @param normal   the normal vector for the cutting plane
//     * @param dirUp    the up vector for the cutting plane
//     * @param residues the list of precomputed residues
//     *
//     * @return the computed MoleCollar data item.
//     */
//    private TunnelSliceDataItem computeContour(int snapshot, int index, Volume volume, Point3f position, Vector3f normal, Vector3f dirUp, final Set<ResidueDataItem> residues) {
//        MutableInt contourPoints = new MutableInt();
//        MutableFloat excircleRadius = new MutableFloat();
//        MutableFloat incircleRadius = new MutableFloat();
//
//        Path2D.Float contour = volume.crossSection(position, normal, dirUp, contourPoints, incircleRadius, excircleRadius);
//        if (contour == null) {
//            return new TunnelSliceDataItem(index, position, normal, dirUp, snapshot, /*TODO: radius*/ 10, new ArrayList<>(), residues);
//        }
//
//        double X[] = new double[contourPoints.getValue()];
//        double Y[] = new double[contourPoints.getValue()];
//        Coordinate[] coordinates = new Coordinate[contourPoints.getValue() + 1];
//
//        int i = 0;
//        PathIterator contourIt = contour.getPathIterator(null);
//        while (!contourIt.isDone()) {
//            float[] points = new float[6];
//            int segment = contourIt.currentSegment(points);
//            if (segment == PathIterator.SEG_MOVETO || segment == PathIterator.SEG_LINETO) {
//                X[i] = points[0];
//                Y[i] = points[1];
//                coordinates[i] = new Coordinate(X[i], Y[i]);
//                i++;
//            }
//            contourIt.next();
//        }
//        coordinates[i] = new Coordinate(X[0], Y[0]);
//
//        // Simplifies the polygon.
//        GeometryFactory gf = new GeometryFactory();
//        LinearRing ring = gf.createLinearRing(coordinates);
//        LinearRing simplified = (LinearRing) DouglasPeuckerSimplifier.simplify(ring, 0.005);
//
//        List<Point2d> crosssection = new ArrayList<>();
//        for (Coordinate c : simplified.getCoordinates()) {
//            crosssection.add(new Point2d(c.x, c.y));
//        }
//        crosssection.remove(crosssection.size() - 1);
//
//        return new TunnelSliceDataItem(index, position, normal, dirUp, snapshot, /*TODO: radius*/ 10, crosssection, residues);
//    }
}
