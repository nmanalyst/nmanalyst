package cz.caver.nma;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.List;

/**
 * Storable counterpart of the gate-scan table's provenance block.
 *
 * <p>One per CNMV chart. It records which run the thirty-two rows describe, so
 * a table can be recognised as belonging -- or not belonging -- to the workspace
 * it is being read against.</p>
 *
 * <h2>WHAT IS DELIBERATELY NOT HERE</h2>
 *
 * <p><b>The tunnel's internal id.</b> The JSON carries {@code tunnel_id}, which
 * is {@code Tunnel.getInternalId()}. That field is {@code final private int
 * internalId} assigned {@code ++idCounter} from a per-session static counter,
 * and {@code StorableTunnel} does not persist it -- its fieldOrder is
 * {@code {priority, id, name, tunnelSnapshots, includedItems,
 * mergedTunnelsPriorities}}. It is therefore a different number on every launch
 * and matching on it would reject a correct workspace every time. The two
 * identifiers that DO survive a reload are the name and the CAVER id, and those
 * are what this class keeps. The application already knows this elsewhere:
 * {@code NMAController.locateCnmvFileForTunnel} tries the CAVER id first and the
 * internal id only as a fallback.</p>
 *
 * <p><b>The importing script's own sha256.</b> {@code signscan_sha256} in the
 * JSON identifies the script that produced the table, which is an audit fact
 * about the offline run rather than something the application matches against.
 * {@link #rederiveSha256} is kept because it identifies the ESTIMATOR that
 * produced the numbers, which is the thing a future reader needs in order to
 * know whether two tables are comparable.</p>
 *
 * <p>All fields are reference types so that a workspace saved before this class
 * existed deserializes them as null rather than as zero. See the note on
 * {@link StorableGateScanRow} for why that distinction matters.</p>
 *
 * @author pierreb
 */
@WorkspaceType(uuid = "7b58a98a-052b-405f-83d6-0529efc72dc0",
        fieldOrder = {"structure", "tunnelName", "tunnelCaverId", "modes",
            "gateSphereIndex", "refBaseR", "rederiveSha256"})
public class StorableGateScanProvenance {

    /**
     * {@code Structure.getName()} of the structure the scan was run on. This is
     * the loaded file's stem (e.g. {@code outp}), not a user-facing label.
     */
    @XStreamAlias("structure")
    public String structure;

    /** {@code Tunnel.getName()}, e.g. {@code tun_cl_025_1}. Persisted by StorableTunnel. */
    @XStreamAlias("tunnelName")
    public String tunnelName;

    /** {@code Tunnel.getId()}, the CAVER id. Persisted by StorableTunnel; stable across a reload. */
    @XStreamAlias("tunnelCaverId")
    public Integer tunnelCaverId;

    /**
     * The six mode numbers, 1-BASED, in {@code getNmaSet()} order.
     * <p>
     * ORDERED, NOT A SET. The row keys are built by walking the mode set in
     * order, so a table whose modes match as a set but not as a sequence would
     * resolve every row onto the wrong column. Note the base: this is 1-based to
     * match the JSON and the folder strings, whereas
     * {@code StorableNMACombination.nmaNumbers} stores {@code NMA.getNumber()},
     * which is 0-based. Comparing the two needs a {@code +1}.
     */
    @XStreamAlias("modes")
    public List<Integer> modes;

    /**
     * Index of the gate sphere within the reference tunnel snapshot's sphere
     * list -- the same numbering as {@code NMADataItem.getSphereId()} and as
     * {@code TRAJ_GATE}'s {@code refIdx}.
     * <p>
     * The application has no gate-index source of its own outside the
     * trajectory sweep, so this value is imported rather than derived. It is
     * cross-checked once at import against
     * {@code NMAController.resolveGateSphereIndex}, and never again.
     */
    @XStreamAlias("gateSphereIndex")
    public Integer gateSphereIndex;

    /** Zero-displacement estimator radius at the gate, Angstrom. The baseline every opening is against. */
    @XStreamAlias("refBaseR")
    public Double refBaseR;

    /** sha256 of the offline estimator (rederive.py) that produced the radii. */
    @XStreamAlias("rederiveSha256")
    public String rederiveSha256;

    public StorableGateScanProvenance() {
        // For deserialization
    }
}
