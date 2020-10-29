package cz.caver.visualization.tunnel.aam.data;

import cz.caver.visualization.dataitem.interfaces.ITunnelDataItem;
import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * This class extends {@link ResidueDataItem} with possibility to store
 * information about time when a residue is lining a tunnel (i.e., when it is in
 * the vicinity of a tunnel)
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelLiningResidueDataItem extends ResidueDataItem implements ITunnelDataItem {

    /**
     * The corresponding tunnel representation.
     */
    private final Tunnel tunnel;
    /**
     * The collection of keyframes indicating when the represented residue is in
     * the vicinity of the tunnel.
     */
    //private final Set<Integer> keyframes = new HashSet<>();
    /**
     * The map storing information about location of a residue along the tunnel
     * for each keyframe as a list of sphere indices.
     * <p>
     * TODO: redo this using intervals instead of individual integers
     */
    private final Map<Integer, List<Integer>> locations = new HashMap<>();
    /**
     * The map storing information about location of a residue around the tunnel
     * for each keyframe as an angle (in radians).
     * <p>
     */
    private final Map<Integer, Float> angles = new HashMap<>();

    /**
     * Constructs a new lining residue data item with specified values.
     *
     * @param residue the corresponding residue
     * @param tunnel the corresponding tunnel
     * @throws IllegalArgumentException if {@code residue} is {@code null}
     * @throws IllegalArgumentException if {@code tunnel} is {@code null}
     */
    public TunnelLiningResidueDataItem(Residue residue, Tunnel tunnel) throws IllegalArgumentException {
        super(residue, AAMPropertyID.RESIDUE_INFLUENCE, AAMPropertyID.TUNNEL_ID, AAMPropertyID.RESIDUE_POSITION);
        this.tunnel = CodeUtils.requireNonNull(tunnel, "tunnel");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Tunnel getTunnel() {
        return tunnel;
    }

    /**
     * Returns a list of keyframes indicating when this residue is in the
     * vicinity of the tunnel.
     *
     * @return
     */
    public Set<Integer> getLocationKeyframes() {
        return locations.keySet();
    }

    /**
     * Returns a list of indices representing spheres in which vicinity this
     * residue is presented at a given keyframe.
     *
     * @param keyframe the keyframe
     * @return the list of sphere indices
     */
    public List<Integer> getSphereIndices(int keyframe) {
        return locations.get(keyframe);
    }

    /**
     * Returns a map storing positions of this residue around the tunnel.
     *
     *
     * @return the map with positions of this residue around the tunnel
     */
    public Map<Integer, Float> getAngles() {
        return angles;
    }

    /**
     * Returns a position of this residue around the tunnel in a given keyframe
     * as an angle (in radians).
     *
     * @param keyframe the keyframe
     * @return the angle
     */
    public float getAngle(int keyframe) {
        return angles.get(keyframe);
    }

    /**
     * Sets a list of sphere indices for a specified keyframe.
     *
     * @param keyframe the keyframe
     * @param sphereIndices the list of sphere indices
     */
    public void setKeyframeIndices(int keyframe, List<Integer> sphereIndices) {
        locations.put(keyframe, sphereIndices);
    }

    /**
     * Sets an angle (in radians) for a specified keyframe.
     *
     * @param keyframe the keyframe
     * @param angles the angle (in radians)
     */
    public void setKeyframeAngle(int keyframe, float angle) {
        angles.put(keyframe, angle);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        int hash = 13 * 7 + Objects.hashCode(this.getResidue()) + Objects.hashCode(this.tunnel);
        return hash;
    }

    /**
     * Indicates whether some other object is "equal to" this object.
     * <p>
     * The two tunnel lining residues data items are considered to be equal if
     * they represent the same residue in the vicinity of the same tunnel.
     *
     * @param object the reference object with which to compare
     * @return {@code true} if this object is the same as the {@code object}
     * argument; {@code false} otherwise.
     */
    @Override
    public boolean equals(Object object) {
        if (object == null) {
            return false;
        }
        if (getClass() != object.getClass()) {
            return false;
        }
        final TunnelLiningResidueDataItem other = (TunnelLiningResidueDataItem) object;
        return super.equals(object) && Objects.equals(this.tunnel, other.tunnel);
    }
}
