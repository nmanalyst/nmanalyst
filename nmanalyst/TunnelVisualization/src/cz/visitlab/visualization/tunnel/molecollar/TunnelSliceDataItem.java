package cz.visitlab.visualization.tunnel.molecollar;

import com.caversoft.structure.StructureHelper;
import cz.visitlab.visualization.dataitem.ComposedDataItem;
import cz.visitlab.visualization.dataitem.molecule.ResidueDataItem;
import cz.visitlab.visualization.properties.PropertyID;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import cz.visitlab.core.math.VecmathUtils;
import cz.visitlab.core.math.geometry.Plane3f;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Matrix3f;
import javax.vecmath.Point2d;
import javax.vecmath.Point3f;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector2f;
import javax.vecmath.Vector3f;
import lombok.NonNull;

/**
 * A data item describing a perpendicular slice of a tunnel and surrounding amino acids.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 */
public class TunnelSliceDataItem extends ComposedDataItem {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The position of the slice in the 3D space.
     */
    private Point3f position;
    /**
     * The normal of the slice in the 3D space.
     */
    private Vector3f normal;
    /**
     * The up vector of the slice in the 3D space.
     */
    private Vector3f dirUp;
    /**
     * The list of points defining the tunnel slice contour.
     */
    private List<Point2d> points;
    /**
     * The set of lining residues around the slice.
     */
    private Set<ResidueDataItem> residues = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs an empty {@link TunnelSliceDataItem}.
     *
     * @param sliceID  the identifier of the slice within the tunnel
     * @param position the position of the slice in the 3D space
     * @param normal   the normal of the slice in the 3D space
     * @param dirUp    the up vector of the slice in the 3D space
     */
    public TunnelSliceDataItem(
            int sliceID,
            @NonNull Point3f position,
            @NonNull Vector3f normal,
            @NonNull Vector3f dirUp) {
        this.position = position;
        this.normal = normal;
        this.dirUp = dirUp;
        setPropertyValue(AAMPropertyID.TUNNEL_SLICE_ID, sliceID);
    }

    /**
     * Constructs a new {@link TunnelSliceDataItem} from specified values.
     *
     * @param sliceID  the identifier of the slice within the tunnel
     * @param position the position of the slice in the 3D space
     * @param normal   the normal of the slice in the 3D space
     * @param dirUp    the up vector of the slice in the 3D space
     * @param snapshot the snapshot from which the slice was obtained
     * @param radius   the circular radius of the slice
     * @param points   the list of points defining the tunnel slice contour
     * @param residues the set of residues around the slice
     */
    public TunnelSliceDataItem(
            int sliceID,
            @NonNull Point3f position,
            @NonNull Vector3f normal,
            @NonNull Vector3f dirUp,
            int snapshot,
            float radius,
            @NonNull List<Point2d> points,
            @NonNull Set<ResidueDataItem> residues) {
        this.position = position;
        this.normal = normal;
        this.dirUp = dirUp;
        this.points = points;

        setPropertyValue(AAMPropertyID.TUNNEL_SLICE_ID, sliceID);
        setPropertyValue(AAMPropertyID.TUNNEL_SLICE_RADIUS, radius);
        setPropertyValue(PropertyID.TIME, snapshot);

        for (ResidueDataItem residue : residues) {
            TunnelSliceResidueDataItem sliceResidue = new TunnelSliceResidueDataItem(
                    residue,
                    this,
                    computeResidueAngle(residue, 0, new Plane3f(normal, position), dirUp, position));
            this.residues.add(residue);
            expose(sliceResidue);
        }
    }

    /**
     * Constructs a new {@link TunnelSliceDataItem} from another tunnel slice using a shallow copy.
     *
     * @param other the other tunnel slice item
     */
    public TunnelSliceDataItem(TunnelSliceDataItem other) {
        this(other.getID(), other.position, other.normal, other.dirUp, other.getSnapshot(), other.getRadius(), other.points, other.residues);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Evaluates an angle (i.e., a position around a tunnel) for a specified residue in a specified snapshot.
     *
     * @param residue  the residue to evaluate
     * @param snapshot the snapshot in witch we need to compute the residues
     * @param plane    the cutting plane
     * @param dirUp    the up vector for the cutting plane
     * @param position the position of a cutting plane
     *
     * @return the given residues with computed angles
     */
    private float computeResidueAngle(ResidueDataItem residue, int snapshot, Plane3f plane, Vector3f dirUp, Tuple3f position) {
        // Projects a center point on the plane.
        // q_proj = q - dot(q - p, n) * n where q = center; p = s1
        Vector3f center = StructureHelper.getCenterOfAtoms(residue.getResidue().getAtoms(), snapshot);
        Vector3f tmp = new Vector3f(center);
        tmp.sub(position);
        float dot = tmp.dot(plane.n);
        tmp.set(plane.n);
        tmp.scale(dot);
        center.sub(tmp);

        // Expresses the projected point in the plane basis.
        Matrix3f basis = plane.getBasis(dirUp);
        Vector3f up = new Vector3f();
        Vector3f right = new Vector3f();

        basis.getRow(0, right);
        basis.getRow(1, up);

        // Computes the position-to-center vector.
        Vector3f centered = new Vector3f(center);
        centered.sub(position);

        float x = VecmathUtils.dot(centered, right);
        float y = VecmathUtils.dot(centered, up);

        Vector2f transformed = new Vector2f(x, y);
        float angle = transformed.angle(new Vector2f(0, 1));
        if (transformed.x < 0f) {
            angle = (float) (2 * Math.PI) - angle;
        }
        return angle;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the disc identifier.
     *
     * @return the disc identifier
     */
    public int getID() {
        return getPropertyValue(AAMPropertyID.TUNNEL_SLICE_ID).intValue();
    }

    /**
     * Returns the slice snapshot.
     *
     * @return the slice snapshot
     */
    public int getSnapshot() {
        return getPropertyValue(PropertyID.TIME).intValue();
    }

    /**
     * Returns the slice radius.
     *
     * @return the slice radius
     */
    public float getRadius() {
        return getPropertyValue(AAMPropertyID.TUNNEL_SLICE_RADIUS).floatValue();
    }

    /**
     * Returns the slice position in world.
     *
     * @return the slice position
     */
    public Point3f getPosition() {
        return position;
    }

    /**
     * Returns the slice normal.
     *
     * @return the slice normal
     */
    public Vector3f getNormal() {
        return normal;
    }

    /**
     * Returns the list of points defining the tunnel slice contour.
     *
     * @return the list of points defining the tunnel slice contour
     */
    public List<Point2d> getPoints() {
        return points;
    }

}
