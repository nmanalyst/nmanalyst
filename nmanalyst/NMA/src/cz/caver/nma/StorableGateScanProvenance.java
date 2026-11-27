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
            "gateSphereIndex", "refBaseR", "rederiveSha256", "modeSignature"})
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
     * The in-application gate ranking ({@code SignScanBatch.computeGateRanking})
     * sets it from {@code NMAController.resolveGateIndexAndBaseRadius}. At a
     * workspace's load, {@code NMAController.restoreGateScanTable} only logs a
     * warning when it is missing, negative or beyond the active tunnel's
     * reference spheres, and restores the table either way; nothing compares it
     * with {@code NMAController.resolveGateSphereIndex}, which has no caller.
     */
    @XStreamAlias("gateSphereIndex")
    public Integer gateSphereIndex;

    /** Zero-displacement estimator radius at the gate, Angstrom. The baseline every opening is against. */
    @XStreamAlias("refBaseR")
    public Double refBaseR;

    /** sha256 of the offline estimator (rederive.py) that produced the radii. */
    @XStreamAlias("rederiveSha256")
    public String rederiveSha256;

    /**
     * The sign of each of {@link #modes} as the modes the table was made with had it (apply 97 B2-1): per mode, the
     * 1-based row of its largest component, negative when that component is negative. The rows are named by signs, so
     * modes with the other sign at a stored row describe other combinations and must not read the table. Only that
     * sign is compared, so a file's six-decimal modes cannot trip it. Absent (null) in a workspace saved before it:
     * {@code NMAController.restoreGateScanTable} gives such a table the signature of the modes loaded beside it.
     */
    @XStreamAlias("modeSignature")
    public List<Integer> modeSignature;

    public StorableGateScanProvenance() {
        // For deserialization
    }

    /** A mode's signature: the 1-based row of its largest component (the first of equals), negative when that is; 0 for none. */
    public static int signatureOf(cz.caver.nma.model.NMA mode) {
        List<javax.vecmath.Vector3f> vectors = mode == null ? null : mode.getModeArrayList();
        int row = 0;
        float largest = 0;
        float sign = 1;
        for (int a = 0; vectors != null && a < vectors.size(); a++) {
            javax.vecmath.Vector3f v = vectors.get(a);
            float[] xyz = {v.x, v.y, v.z};
            for (int k = 0; k < 3; k++) {
                if (Math.abs(xyz[k]) > largest) {
                    largest = Math.abs(xyz[k]);
                    row = a * 3 + k + 1;
                    sign = Math.signum(xyz[k]);
                }
            }
        }
        return (int) (row * sign);
    }

    /** The modes' signatures, in their order: each as computed when its modes were published, else computed here. */
    public static List<Integer> signatureOf(java.util.Collection<cz.caver.nma.model.NMA> modes) {
        NMAController controller = NMAController.getDefault();
        List<Integer> signatures = new java.util.ArrayList<>(modes.size());
        for (cz.caver.nma.model.NMA mode : modes) {
            Integer published = controller == null ? null : controller.getPublishedModeSignature(mode);
            signatures.add(published != null ? published : signatureOf(mode));
        }
        return signatures;
    }

    /** True when the mode has, at the signature's row, the signature's sign (0, no signature: nothing to compare). */
    public static boolean signAgrees(int signature, cz.caver.nma.model.NMA mode) {
        if (signature == 0) {
            return true;
        }
        int row = Math.abs(signature) - 1;
        List<javax.vecmath.Vector3f> vectors = mode == null ? null : mode.getModeArrayList();
        if (vectors == null || row / 3 >= vectors.size()) {
            return false;
        }
        javax.vecmath.Vector3f v = vectors.get(row / 3);
        float component = row % 3 == 0 ? v.x : row % 3 == 1 ? v.y : v.z;
        return component != 0 && (component > 0) == (signature > 0);
    }
}
