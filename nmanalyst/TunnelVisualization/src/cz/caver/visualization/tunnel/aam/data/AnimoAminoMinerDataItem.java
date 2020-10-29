package cz.caver.visualization.tunnel.aam.data;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.visualization.newAPI.properties.PropertyID;
import cz.caver.visualization.tunnel.data.AAMMCDataItem;
import cz.caver.visualization.tunnel.molecollar.MoleCollarController;
import cz.caver.visualization.tunnel.molecollar.MoleCollarDataset;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector3f;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;

/**
 * The AnimoAminoMiner data item, i.e., a representation of tunnel radius and
 * surrounding amino acids over time.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AnimoAminoMinerDataItem extends AAMMCDataItem {

    /**
     * The corresponding tunnel snapshot.
     */
    private final TunnelSnapshot tunnelSnapshot;
    /**
     * The array storing precomputed distance from active site for each sphere
     * in a tunnel.
     */
    private final float[] distances;
    /**
     * The set of residues surrounding the tunnel with corresponding sphere
     * indices (i.e., locations where the residue surrounds the tunnel).
     * <p>
     * TODO redo this using intervals instead of integers
     */
    private final Map<TunnelLiningResidueDataItem, ArrayList<Integer>> residues;
    /**
     * The maximum sphere radius in this data item.
     */
    private final float maxSphereRadius;

    /**
     * Constructs a new AnimoAminoMiner data item from specified values.
     *
     * @param tunnel the corresponding tunnel representation
     * @param keyframe the corresponding keyframe
     * @param the set of residues surrounding the tunnel with corresponding
     * sphere indices
     */
    public AnimoAminoMinerDataItem(Tunnel tunnel, int keyframe, Map<TunnelLiningResidueDataItem, ArrayList<Integer>> residues) throws IllegalStateException {
        super(tunnel, keyframe, PropertyID.TIME, AAMPropertyID.TUNNEL_LENGTH, AAMPropertyID.TUNNEL_MAXRADIUS, AAMPropertyID.TUNNEL_ID);

        // Computes the distances from active site.
        this.distances = new float[tunnel.getTunnelSnapshotById(keyframe).getSphereCount()];

        float distanceToActiveSite = 0;
        float maxRadius = 0;

        this.distances[0] = distanceToActiveSite;
        for (int i = 1; i < tunnel.getTunnelSnapshotById(keyframe).getSphereCount(); i++) {
            distanceToActiveSite += VecmathUtils.distance(tunnel.getTunnelSnapshotById(keyframe).getSphere(i - 1), tunnel.getTunnelSnapshotById(keyframe).getSphere(i));
            this.distances[i] = distanceToActiveSite;
            maxRadius = Math.max(maxRadius, tunnel.getTunnelSnapshotById(keyframe).getSphere(i).w);
        }

        this.maxSphereRadius = maxRadius;
        this.tunnelSnapshot = tunnel.getTunnelSnapshotById(getKeyframe());

        this.residues = residues;
        // Computes the indices.
//        residues.forEach((residue) -> {
//            computeIndices(residue);
//        });
    }

    /**
     * Returns a number of sphere in the corresponding tunnel.
     */
    public int getSpheresCount() {
        return tunnelSnapshot.getSphereCount();
    }

    /**
     * Returns a distance of a sphere identified by a given index.
     * <p>
     * The sphere indices start from 0.
     *
     * @param sphereIndex the sphere index
     * @return the distance
     */
    public float getDistance(int sphereIndex) {
        return distances[sphereIndex];
    }

    /**
     * Returns a radius of a sphere identified by a given index.
     * <p>
     * The sphere indices start from 0.
     *
     * @param sphereIndex the sphere index
     * @return the radius
     */
    public float getRadius(int sphereIndex) {
        return tunnelSnapshot.getSphere(sphereIndex).w;
    }

    /**
     * Returns position of a sphere identified by a given index.
     * <p>
     * The sphere indices start from 0.
     *
     * @param sphereIndex the sphere index
     * @return the sphere representation
     */
    private Vector3f getPosition(int sphereIndex) {
        return VecmathUtils.asVector3f(tunnelSnapshot.getSphere(sphereIndex));
    }

    /**
     * Returns the tunnel length, i.e. the distance to the active site from the
     * last sphere.
     *
     * @return the tunnel length
     */
    public float getTunnelLength() {
        return distances[distances.length - 1];
    }

    /**
     * Returns the maximum sphere radius in this data item.
     */
    public float getMaxSphereRadius() {
        return maxSphereRadius;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<TunnelLiningResidueDataItem> getResidues() {
        return residues.keySet();
    }

    /**
     * Returns a list of sphere indices at which a given residue surrounds the
     * tunnel.
     *
     * @param residue the residue
     * @return the list of sphere indices
     */
    public List<Integer> getSphereIndices(TunnelLiningResidueDataItem residue) {
        if (!residues.containsKey(residue)) {
            return new ArrayList<>();
        }
        return residues.get(residue);
    }

    /**
     * Check whether this item contains a given residue, i.e., whether the
     * residue was in a vicinity of the tunnel in represented time.
     */
    public boolean containsResidueDataItem(TunnelLiningResidueDataItem residue) {
        return residues.containsKey(residue) && residues.get(residue).size() > 0;
    }

    /**
     * Computes a set of sphere indices around which the residue is presented.
     * <p>
     * PREVIOUS SOLUTION DESCRIBED IN THE PAPER
     *
     * @param residue the residue from which the new {@link Residue} will be
     * created
     */
    private void computeIndices(TunnelLiningResidueDataItem residue) {
        ArrayList<Integer> indices = new ArrayList<>(), filled = new ArrayList<>();

        // Finds minimum distance.
        for (Atom atom : residue.getResidue().getAtoms()) {

            float mindist = Float.POSITIVE_INFINITY, newdist;
            int index = -1;
            for (int sphereIndex = 0; sphereIndex < getSpheresCount(); sphereIndex++) {
                newdist = VecmathUtils.distance(atom.getPosition(), getPosition(sphereIndex)) - getRadius(sphereIndex);
                if (mindist > newdist) {
                    mindist = newdist;
                    index = sphereIndex;
                }
            }
            if (index >= 0 && !indices.contains(index)) {
                indices.add(index);
            }
        }

        // Fills missing indices.
        Collections.sort(indices);
        if (indices.size() > 1) {
            int start, end = -1;
            for (int i = 0; i < indices.size() - 1; i++) {
                start = indices.get(i);
                end = indices.get(i + 1);
                if (getDistance(end) - getDistance(start) < 3) {
                    for (int j = start; j < end; j++) {
                        filled.add(j);
                    }
                } else {
                    filled.add(start);
                }
            }
            // add last end
            if (end >= 0) {
                filled.add(end);
            }
        } else if (indices.size() == 1) {
            filled.add(indices.get(0));
        }

        if (!filled.isEmpty()) {
            residues.put(residue, indices);
        }
    }

    /**
     * Returns an index of a sphere which distance from active site is as close
     * as possible to a requested distance.
     *
     * @param distance the distance to active site
     * @return the index of closes sphere
     */
    public int getSphereIndexWithinDistance(double distance) {
        int index = 0;
        // Finds an index of sphere which distance is as close as possible from bottom.
        while (index < distances.length - 1 && distances[index + 1] <= distance) {
            index++;
        }

        // Check also the one more sphere from the other side (if possible).
        if (index + 1 < distances.length) {
            if (Math.abs(distances[index] - distance) > Math.abs(distances[index + 1] - distance)) {
                return index + 1;
            }
        }
        return index;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When this data item is selected or unselected the corresponding data item
     * im MoleCollar will be also selected or unselected, respectively.
     */
    @Override
    protected void onSelectionChanged() {
        GenericProperty property = PropertyController_OLD.getDefault().getProperty(PropertyID.TIME);
        MoleCollarDataset MCDataset = MoleCollarController.getDefault().getFirstDataset();
        if (MCDataset != null) {
            if (isSelected()) {
                MCDataset.selectDataItems(property, getPropertyValue(property));
            } else {
                MCDataset.deselectDataItems(property, getPropertyValue(property));
            }
        }
    }

}
