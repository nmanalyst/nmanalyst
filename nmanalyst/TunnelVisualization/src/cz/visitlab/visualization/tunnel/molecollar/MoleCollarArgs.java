package cz.visitlab.visualization.tunnel.molecollar;

import com.caversoft.tunnel.model.Tunnel;
import cz.visitlab.visualization.data.provider.DefaultDataProviderArgs;
import java.util.Collection;
import lombok.NonNull;

/**
 * The class providing arguments necessary for MoleCollar computation.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MoleCollarArgs extends DefaultDataProviderArgs {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The tunnel that should be used for the computation.
     */
    private final Tunnel tunnel;
    /**
     * The tunnel slices for which the contours should be computed.
     */
    private final Collection<? extends TunnelSliceDataItem> slices;

//    /**
//     * The map of positions (values) for each cutting plane represented by its index (key).
//     */
//    private final Map<Integer, List<Point3f>> positions;
//    /**
//     * The map of normals (values) for each cutting plane represented by its index (key).
//     */
//    private final Map<Integer, List<Vector3f>> normals;
//    /**
//     * The map of residues (values) for each snapshot (keys) that should be used during the evaluation.
//     */
//    private final NestedHashMap<Integer, Integer, Set<ResidueDataItem>> residues;
//    /**
//     * The map of tunnel sphere indices, i.e., places where to cut the tunnel (values) for each snapshot (keys).
//     */
//    private final Map<Integer, Integer> indices;
//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link MoleCollarArgs} from specific values. This constructors is supposed to be used when
     * computing contours for CaverDock module.
     *
     * @param tunnel the tunnel that should be used for the computation
     * @param slices the tunnel slices for which the contours should be computed
     *
     */
    public MoleCollarArgs(
            @NonNull Tunnel tunnel,
            @NonNull Collection<? extends TunnelSliceDataItem> slices) {
        this.tunnel = tunnel;
        this.slices = slices;
    }

    /**
     * Constructs a new {@link MoleCollarArgs} from specific values. This constructors is supposed to be used when
     * computing contours from standard residue graph.
     *
     * @param tunnel   the tunnel that should be used for the computation
     * @param residues the map of residues (values) for each snapshot (keys) that should be used during the evaluation
     * @param indices  the map of tunnel sphere indices, i.e., places where to cut the tunnel (values) for each snapshot
     *                 (keys)
     */
    /*public MoleCollarArgs(
            @NonNull Tunnel tunnel,
            @NonNull Map<Integer, Set<ResidueDataItem>> residues,
            @NonNull Map<Integer, Integer> indices) {
        this.tunnel = tunnel;
        this.residues = residues;
        this.indices = indices;
    }*/
//    /**
//     * Constructs a new {@link MoleCollarArgs} from specific values.This constructors is supposed to be used when
//     * computing contours for CaverDock module.
//     *
//     * @param tunnel    the tunnel that should be used for the computation
//     * @param positions the map of positions (values) for each cutting plane represented by its index (key)
//     * @param normals   the map of normals (values) for each cutting plane represented by its index (key)
//     * @param residues  the map of residues (values) for each snapshot (keys) that should be used during the evaluation
//     *
//     */
//    public MoleCollarArgs(
//            @NonNull Tunnel tunnel,
//            @NonNull Map<Integer, List<Point3f>> positions,
//            @NonNull Map<Integer, List<Vector3f>> normals,
//            @NonNull NestedHashMap<Integer, Integer, Set<ResidueDataItem>> residues) {
//        this.tunnel = tunnel;
//        this.residues = residues;
//        this.normals = normals;
//        this.positions = positions;
//    }
//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a tunnel that should be used for the computation.
     *
     * @return the tunnel
     */
    public Tunnel getTunnel() {
        return tunnel;
    }

    /**
     * Returns tunnel slices for which the contours should be computed.
     *
     * @return the tunnel slices
     */
    public Collection<? extends TunnelSliceDataItem> getTunnelSlices() {
        return slices;
    }

//    /**
//     * Returns the map of positions for each cutting plane represented by its index.
//     *
//     * @return
//     */
//    public Map<Integer, List<Point3f>> getPositions() {
//        return positions;
//    }
//
//    /**
//     * Returns the map of normals for each cutting plane represented by its index.
//     *
//     * @return
//     */
//    public Map<Integer, List<Vector3f>> getNormals() {
//        return normals;
//    }
//
//    /**
//     * Returns a map of precomputed tunnel lining residues for each snapshot.
//     *
//     * @rerturn the precomputed residues
//     */
//    public NestedHashMap<Integer, Integer, Set<ResidueDataItem>> getResidues() {
//        return residues;
//    }
    /**
     * Returns a map of tunnel sphere indices (i.e., places where to cut) for each snapshot.
     *
     * @return the tunnel sphere indices
     */
    /*public Map<Integer, Integer> getIndices() {
        return indices;
    }*/
}
