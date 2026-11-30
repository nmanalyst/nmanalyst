package cz.caver.nma;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * The SNMV average-overlap ranking, as it goes into a workspace.
 *
 * <p><b>WHY THIS EXISTS.</b> {@code SuggestionResult} is a computed artifact
 * that lived only in memory. The three chart flags that SELECT the ranking
 * ({@code sortByAverageOverlapCheckBoxState} and friends on
 * {@link StorableNMAChart}) were already persisted, so a reloaded workspace
 * restored the flags and then found no ranking behind them: the columns fell
 * back to mode order and the headers to the default grey, with the UI still
 * claiming the ranking was on.
 *
 * <p><b>WHY MODE NUMBERS RATHER THAN MODES.</b> {@code SuggestionResult} keys
 * its ranking by {@code NMA} instances, which belong to the loaded
 * {@code NMAs} and cannot be meaningfully serialised on their own — a restored
 * {@code NMA} is a different object. The mode NUMBER is the stable identity
 * across a save, so the map is stored by number and re-bound to the restored
 * {@code NMA} instances on load. Insertion order carries the ranking, so a
 * {@link LinkedHashMap} is used at both ends.
 *
 * <p><b>WHY THE TUNNEL IS RECORDED.</b> A ranking is only meaningful for the
 * tunnel it was computed against — the controller memoises results per
 * (structure, tunnel). Both the internal id and the name are kept: the id is
 * the lookup key, and the name is what lets the restore notice that the id was
 * renumbered by the load and correct itself.
 *
 * @author pierreb
 */
@WorkspaceType(uuid = StorableSuggestionResult.UUID,
        fieldOrder = {"tunnelInternalId", "tunnelName", "snapshotId",
            "totalModesScanned", "computationTimestamp", "rankedModeNumbers", "sphereRange"})
public class StorableSuggestionResult {

    public static final String UUID = "46434da3-1aed-4e15-86c4-9bfe11b53ac8";

    /** Internal id of the tunnel the ranking was computed against. */
    @XStreamAlias("tunnelInternalId")
    public int tunnelInternalId;

    /** Name of that tunnel, used to re-resolve the id if it was renumbered. */
    @XStreamAlias("tunnelName")
    public String tunnelName;

    @XStreamAlias("snapshotId")
    public int snapshotId;

    @XStreamAlias("totalModesScanned")
    public int totalModesScanned;

    @XStreamAlias("computationTimestamp")
    public long computationTimestamp;

    /**
     * Mode number to overlap score, in ranked order. Variable length: one entry
     * per ranked mode, so any mode count round-trips.
     */
    @XStreamAlias("rankedModeNumbers")
    public LinkedHashMap<Integer, Double> rankedModeNumbers = new LinkedHashMap<>();

    /**
     * The spheres the ranking was taken over: its first and last sphere, in the Single Mode Chart's row numbers. Null,
     * and so not written, for the whole tunnel: a workspace saved before the field reopens as the whole tunnel, and a
     * whole-tunnel ranking's data are as before. Older builds cannot open a workspace whose ranking carries it.
     */
    @XStreamAlias("sphereRange")
    public List<Integer> sphereRange;
}
