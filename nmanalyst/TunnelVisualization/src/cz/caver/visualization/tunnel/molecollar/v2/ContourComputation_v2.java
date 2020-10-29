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
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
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
 * A helper class for computation of contours.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ContourComputation_v2 extends ListenableCallable<MoleCollarDataItem_v2> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * Log.
     */
    private Log log = new Log(ContourComputation_v2.class);
    /**
     * The list of keyframes that should be evaluated by this runnable.
     */
    private final List<Integer> keyframes;
    /**
     * The tunnel for which the contours should be computed.
     */
    private final Tunnel tunnel;
    /**
     * The precomputed center for cutting plane for each keyframe.
     */
    private final Map<Integer, Point3f> positions;
    /**
     * The common up vector.
     */
    private final Vector3f dirUp;
    /**
     * The precomputed tunnel lining residues for each keyframe.
     */
    private final Map<Integer, Set<ResidueDataItem>> residues;
    /**
     * The precomputed cutting plane normals for each keyframe.
     */
    private final Map<Integer, Vector3f> normals;
     /**
     * The map with stored volume files for each keyframe for the current
     * tunnel.
     */
    private final SortedMap<Integer, File> volumes = new TreeMap<>();
    /**
     * Lock that is used to sync access to angles in TunnelLiningResidue DI.
     */
    private static final Object lock = new Object();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ContourComputation_v2} for specified parameters.
     *
     * @param keyframes the list of keyframes that should be evaluated by this runnable
     * @param tunnel    the tunnel for which the contours should be computed
     * @param positions the precomputed center for cutting plane for each keyframe
     * @param dirUp     the common up vector
     * @param residue   the precomputed tunnel lining residues for each keyframe
     * @param normals   the precomputed cutting plane normals for each keyframe
     */
    public ContourComputation_v2(
            @NonNull List<Integer> keyframes,
            @NonNull Tunnel tunnel,
            @NonNull Map<Integer, Point3f> positions,
            @NonNull Vector3f dirUp,
            @NonNull Map<Integer, Set<ResidueDataItem>> residue,
            @NonNull Map<Integer, Vector3f> normals) {

        super(keyframes.size());

        this.keyframes = keyframes;
        this.tunnel = tunnel;
        this.positions = positions;
        this.dirUp = dirUp;
        this.residues = residue;
        this.normals = normals;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked it computes the MoleCollar data items.
     */
    @Override
    public List<MoleCollarDataItem_v2> call() throws Exception {
        List<MoleCollarDataItem_v2> items = new ArrayList<>();

        for (Integer keyframe : keyframes) {
            // Checks for cancellation.
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }

            // Loads a volume from the file.
            Volume volume = null;
            try {
                if (volumes.get(keyframe) != null) {
                    volume = Volume.load(volumes.get(keyframe));
                }
            } catch (IOException ex) {
                log.error(String.format("Failed to load surface of %s for snapshot %s", tunnel.getName(), keyframe), ex);
            }

            // AJ: it CAN happen that volume == null
            // by IOException or simply by not having volume file for keyframe
            if (volume == null) {
                log.warn(String.format("Skipping keyframe %s. Surface not available", keyframe));
                continue;
            }

            // TunnelSnapshot ts = tunnel.getTunnelSnapshotById(keyframe);
            Vector3f dir = normals.get(keyframe);

            computeResiduesAngles(residues.get(keyframe), keyframe, dir, dirUp, positions.get(keyframe));
            MoleCollarDataItem_v2 item = computeContour(tunnel, keyframe, volume, positions.get(keyframe), dir, dirUp, residues.get(keyframe));
            if (item != null) {
                // AJ: What can happen here? Could you please comment on that JB?
                // JB: The 'computeContour' can return null in case that there is no contour found.
                items.add(item);
            }

            // report progress
            if (item != null) {
                // AJ: See above
                // JB: See above :)
                publish(Collections.singletonList(item));
            }
            progress(1);
        }

        return items;
    }

    /**
     * Evaluates an angle (i.e., a position around tunnel) for each residue in a given keyframe.
     *
     * @param residues the list of precomputed residues
     * @param keyframe the keyframe in witch we need to compute the residues
     * @param dir      the direction vector of a cutting plane
     * @param dirUp    the up vector for the cutting plane
     * @param position the position of a cutting plane
     *
     * @return the given residues with computed angles
     */
    private void computeResiduesAngles(Set<ResidueDataItem> residues, int keyframe, Tuple3f dir, Vector3f dirUp, Tuple3f position) {
        //Vector4f bs = ts.getSphere(bottleneck);
        //Point3f pos = VecmathUtils.asPoint3f(bs);
        // Vector3f dir = TunnelUtils.tunnelDirection(ts, bottleneck, getSamples());

        Plane3f plane = new Plane3f(dir, position);

        // AJ: There was a memory race when accessing angles (HashMap) in TLRDI
        // from multiple ContourComputation-s concurrently, resulted in getting
        // nulls (nothing found) from angles
        List<ResidueDataItem> ordered = new ArrayList<>(residues);
        float[] angles = new float[ordered.size()];

        for (int i = 0; i < residues.size(); i++) {
            ResidueDataItem residueDataItem = ordered.get(i);

            // Projects a center point on the plane.
            // q_proj = q - dot(q - p, n) * n where q = center; p = s1
            Vector3f center = StructureHelper.getCenterOfAtoms(residueDataItem.getResidue().getAtoms(), keyframe);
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
                //rdi.setKeyframeAngle(keyframe, angles[i]);
            }
        }
    }

    /**
     * Computes a contour. It can return {@code null} if there is no cross-section.
     *
     * @param tunnel   the tunnel representation
     * @param keyframe the keyframe
     * @param volume   the precomputed tunnel volume to cut
     * @param position the position of the cutting plane
     * @param dir      the direction vector for the cutting plane
     * @param dirUp    the up vector for the cutting plane
     * @param residues the list of precomputed residues
     *
     * @return the computed MoleCollar data item.
     */
    private MoleCollarDataItem_v2 computeContour(final Tunnel tunnel, final int keyframe, Volume volume, Point3f position, Vector3f dir, Vector3f dirUp, final Set<ResidueDataItem> residues) {
        MutableInt contourPoints = new MutableInt();
        MutableFloat excircleRadius = new MutableFloat();
        MutableFloat incircleRadius = new MutableFloat();

        Path2D.Float contour = volume.crossSection(position, dir, dirUp, contourPoints, incircleRadius, excircleRadius);
        if (contour == null) {
            return null;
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

        // TODO
        return new MoleCollarDataItem_v2(/*tunnel, crosssection, incircleRadius.getValue(), excircleRadius.getValue(), keyframe, residues*/);
    }

}
