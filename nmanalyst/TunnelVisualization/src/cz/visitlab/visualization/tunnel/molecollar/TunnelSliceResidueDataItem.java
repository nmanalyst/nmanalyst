package cz.visitlab.visualization.tunnel.molecollar;

import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.primary.Residue;
import cz.visitlab.visualization.dataitem.ComposedDataItem;
import cz.visitlab.visualization.dataitem.molecule.ResidueDataItem;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import cz.visitlab.core.math.VecmathUtils;
import cz.visitlab.core.math.geometry.Plane3f;
import cz.visitlab.visualization.properties.values.AngularValue;
import javax.vecmath.Matrix3f;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector2f;
import javax.vecmath.Vector3f;

/**
 * A data item storing the information about a position of a particular residue along a tunnel slice.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelSliceResidueDataItem extends ComposedDataItem {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The corresponding residue data item.
     */
    protected ResidueDataItem residue;
    /**
     * The corresponding tunnel slice.
     */
    protected TunnelSliceDataItem slice;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelSliceResidueDataItem} from a residue and slice.
     *
     * @param residue the corresponding residue data item
     * @param slice   the corresponding tunnel slice
     */
    public TunnelSliceResidueDataItem(ResidueDataItem residue, TunnelSliceDataItem slice) {
        this(residue, slice, TunnelSliceResidueDataItem.computeResidueAngle(
                residue, 0,
                new Plane3f(slice.getNormal(), slice.getPosition()),
                slice.getDirUp(), slice.getPosition()));
    }

    /**
     * Constructs a new {@link TunnelSliceResidueDataItem} from a residue and slice while defining the custom angle.
     *
     * @param residue the corresponding residue data item
     * @param slice   the corresponding tunnel slice
     * @param angle   the angle
     */
    public TunnelSliceResidueDataItem(ResidueDataItem residue, TunnelSliceDataItem slice, float angle) {
        copy(residue); // 'copy' as we want the residue to take priority and replace the combined values defined in the tunnel slice
        compose(slice);
        setPropertyValue(AAMPropertyID.RESIDUE_ANGLE, new AngularValue(angle));

        this.slice = slice;
        this.residue = residue;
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
    private static float computeResidueAngle(ResidueDataItem residue, int snapshot, Plane3f plane, Vector3f dirUp, Tuple3f position) {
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
     * Returns a corresponding residue data item.
     *
     * @return the residue data item
     */
    public ResidueDataItem getResidueDataItem() {
        return residue;
    }
}
