package cz.caver.visualization.tunnel.molecollar.v2;

import cz.caver.visualization.newAPI.data.DefaultDataContainer;
import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.dataitem.ComposedDataItem;
import cz.caver.visualization.newAPI.dataitem.molecule.ResidueDataItem;
import cz.caver.visualization.newAPI.properties.values.ComposedValue;
import cz.caver.visualization.newAPI.properties.values.ScalarValue;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import java.util.ArrayList;
import java.util.Set;
import javax.vecmath.Vector3f;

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
     * The position of the disc in the 3D space.
     */
    private Vector3f position;
    /**
     * The normal of the disc in the 3D space.
     */
    private Vector3f normal;
    /**
     * The set of lining residues around the disc.
     */
   // private IDataContainer<TunnelSliceResidueDataItem> residues = new DefaultDataContainer<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelSliceDataItem} from specified values.
     *
     * @param position the position of the slice in the 3D space
     * @param normal   the normal of the slice in the 3D space
     * @param radius   the radius of the slice
     * @param residues the set of residues around the slice
     */
    public TunnelSliceDataItem(Vector3f position, Vector3f normal, float radius, Set<ResidueDataItem> residues) {
        this.position = position;
        this.normal = normal;
        setPropertyValue(AAMPropertyID.TUNNEL_SLICE_RADIUS, radius);

        for (ResidueDataItem residue : residues) {
            TunnelSliceResidueDataItem sliceResidue = new TunnelSliceResidueDataItem(residue, this, residue.getResidue().getSequenceNumber());
            //this.residues.add(sliceResidue);
            compose(sliceResidue);
        }

    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the container with the residues around the disc.
     *
     * @return the set of lining residues
     */
   // public Set<TunnelSliceResidueDataItem> getResidues() {
   //     return residues.getUnsorted();
   // }

    /**
     * Returns the disc radius.
     *
     * @return the disc radius
     */
    public float getRadius() {
        return getPropertyValue(AAMPropertyID.TUNNEL_SLICE_RADIUS).floatValue();
    }

    /**
     * Returns the disc position in world.
     *
     * @return the disc position
     */
    public Vector3f getPosition() {
        return position;
    }

    /**
     * Returns the disc normal.
     *
     * @return the disc normal
     */
    public Vector3f getNormal() {
        return normal;
    }
}
