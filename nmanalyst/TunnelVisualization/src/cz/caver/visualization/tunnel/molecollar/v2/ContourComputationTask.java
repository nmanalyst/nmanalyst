package cz.caver.visualization.tunnel.molecollar.v2;

import com.caversoft.core.vecmath.Plane3f;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.StructureHelper;
import com.caversoft.tunnel.model.Tunnel;
import com.vividsolutions.jts.geom.Coordinate;
import com.vividsolutions.jts.geom.GeometryFactory;
import com.vividsolutions.jts.geom.LinearRing;
import com.vividsolutions.jts.simplify.DouglasPeuckerSimplifier;
import cz.caver.asymmetric.crosssection.Volume;
import cz.caver.core.controller.ListenableCallable;
import cz.caver.visualization.newAPI.dataitem.molecule.ResidueDataItem;
import cz.visitlab.core.utils.collections.NestedHashMap;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Matrix3f;
import javax.vecmath.Point2d;
import javax.vecmath.Point3f;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector2f;
import javax.vecmath.Vector3f;
import lombok.NonNull;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.apache.commons.lang3.mutable.MutableInt;

/**
 * A task for computation of tunnel slice data items with contours. The task is designed such that it enables to run
 * multiple computation in parallel.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ContourComputationTask extends ListenableCallable<TunnelSliceDataItem> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * Log.
     */
    private Log log = new Log(ContourComputationTask.class);
    /**
     * The tunnel for which the contours should be computed.
     */
    private final Tunnel tunnel;
    /**
     * The list of snapshots that should be evaluated.
     */
    private final List<Integer> snapshots;
    /**
     * The map with (multiple) positions of the cutting plane for each snapshot
     */
    private final Map<Integer, List<Point3f>> positions;
    /**
     * The map of with (multiple) normals of the cutting plane for each snapshot
     */
    private final Map<Integer, List<Vector3f>> normals;
    /**
     * The common up vector for all computations.
     */
    private final Vector3f dirUp;
    /**
     * The set of tunnel lining residues for each snapshot (first key) and position (second key).
     */
    private final NestedHashMap<Integer, Integer, Set<ResidueDataItem>> residues;
    /**
     * The the map with files containing tunnel volumes for each snapshot.
     */
    private final Map<Integer, File> volumes;
    /**
     * Lock that is used to sync access to angles in TunnelLiningResidue DI.
     */
    private static final Object lock = new Object();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ContourComputation_v2} for specified parameters. The tasks is capable of computing
     * multiple positions along the tunnel per snapshots but these are computed in serial manner.
     *
     * @param tunnel    the tunnel for which the contours should be computed
     * @param snapshots the list of snapshots that should be evaluated
     * @param positions the map of with (multiple) positions of the cutting plane for each snapshot
     * @param normals   the map of with (multiple) normals of the cutting plane for each snapshot
     * @param dirUp     the common up vector all computations
     * @param residues  the set of tunnel lining residues for each snapshot (first key) and position (second key)
     * @param volumes   the map with files containing volumes for the specified tunnel for each snapshot
     *
     */
    public ContourComputationTask(
            @NonNull Tunnel tunnel,
            @NonNull List<Integer> snapshots,
            @NonNull Map<Integer, List<Point3f>> positions,
            @NonNull Map<Integer, List<Vector3f>> normals,
            @NonNull Vector3f dirUp,
            @NonNull NestedHashMap<Integer, Integer, Set<ResidueDataItem>> residues,
            @NonNull Map<Integer, File> volumes
    ) {
        super(snapshots.size());
        this.tunnel = tunnel;
        this.snapshots = snapshots;
        this.positions = positions;
        this.normals = normals;
        this.dirUp = dirUp;
        this.residues = residues;
        this.volumes = volumes;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked it computes the MoleCollar data items.
     */
    @Override
    public List<TunnelSliceDataItem> call() throws Exception {
        List<TunnelSliceDataItem> items = new ArrayList<>();

        for (Integer snapshot : snapshots) {
            // Checks for cancellation.
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }

            // Checks if the positions and normals were correctly defined.
            if (positions.get(snapshot).size() != normals.get(snapshot).size()) {
                log.error(String.format("Skipping snapshot %s. The amount of positions and normals was different.", snapshot));
                continue;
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

            // Computes contour for each requested position along the tunnel.
            for (int index = 0; index < positions.get(snapshot).size(); index++) {
                Vector3f normal = normals.get(snapshot).get(index);
                Point3f position = positions.get(snapshot).get(index);

                computeResiduesAngles(residues.get(snapshot, index), snapshot, normal, dirUp, position);
                
                TunnelSliceDataItem item = computeContour(snapshot, index, volume, position, normal, dirUp, residues.get(snapshot, index));
                items.add(item);
                publish(Collections.singletonList(item));
                progress(1);
            }
        }

        return items;
    }

    /**
     * Evaluates an angle (i.e., a position around tunnel) for each residue in a given snapshot.
     *
     * @param residues the list of precomputed residues
     * @param snapshot the snapshot in witch we need to compute the residues
     * @param normal   the normal vector of a cutting plane
     * @param dirUp    the up vector for the cutting plane
     * @param position the position of a cutting plane
     *
     * @return the given residues with computed angles
     */
    private void computeResiduesAngles(Set<ResidueDataItem> residues, int snapshot, Tuple3f normal, Vector3f dirUp, Tuple3f position) {
        //Vector4f bs = ts.getSphere(bottleneck);
        //Point3f pos = VecmathUtils.asPoint3f(bs);
        // Vector3f dir = TunnelUtils.tunnelDirection(ts, bottleneck, getSamples());

        Plane3f plane = new Plane3f(normal, position);

        // AJ: There was a memory race when accessing angles (HashMap) in TLRDI
        // from multiple ContourComputation-s concurrently, resulted in getting
        // nulls (nothing found) from angles
        List<ResidueDataItem> ordered = new ArrayList<>(residues);
        float[] angles = new float[ordered.size()];

        for (int i = 0; i < residues.size(); i++) {
            ResidueDataItem residueDataItem = ordered.get(i);

            // Projects a center point on the plane.
            // q_proj = q - dot(q - p, n) * n where q = center; p = s1
            Vector3f center = StructureHelper.getCenterOfAtoms(residueDataItem.getResidue().getAtoms(), snapshot);
            Vector3f tmp = new Vector3f(center);
            tmp.sub(position);
            float dot = tmp.dot(plane.n);
            tmp.set(plane.n);
            tmp.scale(dot);
            center.sub(tmp);

            // Expresses the rojected point in the plane basis
            Matrix3f basis = plane.getBasis(dirUp);
            Vector3f up = new Vector3f();
            Vector3f right = new Vector3f();

            basis.getRow(0, right);
            basis.getRow(1, up);

            Vector3f centered = new Vector3f(center);
            centered.sub(position);

            float x = VecmathUtils.dot(centered, right);
            float y = VecmathUtils.dot(centered, up);

            Vector2f transformed = new Vector2f(x, y);
            float angle = transformed.angle(new Vector2f(0, 1));
            if (transformed.x < 0f) {
                angle = (float) (2 * Math.PI) - angle;
            }
            angles[i] = angle;
        }

        // AJ: Write angles synchronously w.r.t. other ContourComputation-s
        synchronized (lock) {
            for (int i = 0; i < ordered.size(); i++) {
                //ResidueDataItem rdi = ordered.get(i);
                //rdi.setKeyframeAngle(snapshot, angles[i]);
            }
        }
    }

    /**
     * Computes a contour. It can return {@code null} if there is no cross-section.
     *
     * @param tunnel   the tunnel representation
     * @param snapshot the snapshot
     * @param volume   the precomputed tunnel volume to cut
     * @param position the position of the cutting plane
     * @param normal   the normal vector for the cutting plane
     * @param dirUp    the up vector for the cutting plane
     * @param residues the list of precomputed residues
     *
     * @return the computed MoleCollar data item.
     */
    private TunnelSliceDataItem computeContour(int snapshot, int index, Volume volume, Point3f position, Vector3f normal, Vector3f dirUp, final Set<ResidueDataItem> residues) {
        MutableInt contourPoints = new MutableInt();
        MutableFloat excircleRadius = new MutableFloat();
        MutableFloat incircleRadius = new MutableFloat();

        Path2D.Float contour = volume.crossSection(position, normal, dirUp, contourPoints, incircleRadius, excircleRadius);
        if (contour == null) {
            return new TunnelSliceDataItem(index, position, normal, snapshot, /*TODO: radius*/ 10, residues);
        }

        double X[] = new double[contourPoints.getValue()];
        double Y[] = new double[contourPoints.getValue()];
        Coordinate[] coordinates = new Coordinate[contourPoints.getValue() + 1];

        int i = 0;
        PathIterator contourIt = contour.getPathIterator(null);
        while (!contourIt.isDone()) {
            float[] points = new float[6];
            int segment = contourIt.currentSegment(points);
            if (segment == PathIterator.SEG_MOVETO || segment == PathIterator.SEG_LINETO) {
                X[i] = points[0];
                Y[i] = points[1];
                coordinates[i] = new Coordinate(X[i], Y[i]);
                i++;
            }
            contourIt.next();
        }
        coordinates[i] = new Coordinate(X[0], Y[0]);

        // simplify the polygon
        GeometryFactory gf = new GeometryFactory();
        LinearRing ring = gf.createLinearRing(coordinates);
        LinearRing simplified = (LinearRing) DouglasPeuckerSimplifier.simplify(ring, 0.005);

        List<Point2d> crosssection = new ArrayList<>();
        for (Coordinate c : simplified.getCoordinates()) {
            crosssection.add(new Point2d(c.x, c.y));
        }
        crosssection.remove(crosssection.size() - 1);

        return new TunnelSliceDataItem(index, position, normal, snapshot, /*TODO: radius*/ 10, residues);
    }

}
