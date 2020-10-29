package cz.caver.visualization.tunnel.molecollar.v2;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.newAPI.dataprovider.DefaultDataProviderArgs;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataItem;
import java.util.Map;
import java.util.Set;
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
     * The map of residues (values) for each keyframe (keys) that should be used during the evaluation.
     */
    private final Map<Integer, Set<ResidueDataItem>> residues;
    /**
     * The map of tunnel sphere indices (i.e., places where to cut) (values) for each keyframe (keys).
     */
    private final Map<Integer, Integer> indices;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link MoleCollarArgs} from specific values.
     *
     */
    public MoleCollarArgs(@NonNull Tunnel tunnel, @NonNull Map<Integer, Set<ResidueDataItem>> residues, @NonNull Map<Integer, Integer> indices) {
        this.tunnel = tunnel;
        this.residues = residues;
        this.indices = indices;
    }

//==============================================================================
// Constructors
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
     * Returns a map of precomputed tunnel lining residues for each keyframe.
     *
     * @rerturn the precomputed residues
     */
    public Map<Integer, Set<ResidueDataItem>> getResidues() {
        return residues;
    }

    /**
     * Returns a map of tunnel sphere indices (i.e., places where to cut) for each keyframe.
     *
     * @return the tunnel sphere indices
     */
    public Map<Integer, Integer> getIndices() {
        return indices;
    }

}
