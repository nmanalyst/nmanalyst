package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Cache/computation key for a tunnel chart visualization (SNMV or CNMV).
 *
 * <p>
 * For CNMV, {@code activeModeIndices} captures which normal modes are combined
 * (e.g. {12, 13, 14}), so that changing the mode selection produces a distinct
 * key and triggers a fresh computation.</p>
 *
 * <p>
 * For SNMV ({@code isCombined == false}), {@code activeModeIndices} is empty —
 * the SNMV path is unaffected by this change.</p>
 */
public class TunnelChartResult {

    private final Structure structure;
    private final Tunnel tunnel;
    private final double amplitude;
    private final boolean isCombined;
    private final int modeRange;
    private final List<String> chainIds;

    /**
     * Sorted set of active normal mode numbers for CNMV. Empty for SNMV. Using
     * SortedSet guarantees deterministic equals/hashCode regardless of
     * insertion order.
     */
    private final SortedSet<Integer> activeModeIndices;

    // ==================== Constructors ====================
    /**
     * Backward-compatible constructor (SNMV path, or any caller that does not
     * need mode indices). activeModeIndices defaults to empty.
     */
    public TunnelChartResult(ModeExploration modeExpl) {
        this(modeExpl, Collections.emptySortedSet());
    }

    /**
     * Full constructor including active mode indices.
     *
     * @param modeExpl the mode exploration context
     * @param activeModeIndices sorted set of scientific mode numbers (1-based).
     * For SNMV, pass empty set.
     */
    public TunnelChartResult(ModeExploration modeExpl, SortedSet<Integer> activeModeIndices) {
        this.structure = modeExpl.getStructure();
        this.tunnel = modeExpl.getTunnel();
        this.amplitude = modeExpl.getAmplitude();
        this.isCombined = modeExpl.isIsCombined();
        this.modeRange = modeExpl.getModeRange();
        this.chainIds = modeExpl.getChains().stream()
                .map(Chain::getIdentifier)
                .collect(Collectors.toList());

        // Defensive copy into an unmodifiable sorted set
        this.activeModeIndices = Collections.unmodifiableSortedSet(
                new TreeSet<>(activeModeIndices != null ? activeModeIndices : Collections.emptySortedSet()));
    }

    // ==================== Getters ====================
    public Structure getStructure() {
        return structure;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public double getAmplitude() {
        return amplitude;
    }

    public boolean getIsCombined() {
        return isCombined;
    }

    public int getModeRange() {
        return modeRange;
    }

    public List<String> getChainIds() {
        return chainIds;
    }

    /**
     * Returns the active mode indices for this key. For CNMV: the set of
     * combined mode numbers (e.g. {12, 13, 14}). For SNMV: empty set.
     *
     * @return unmodifiable sorted set of mode numbers
     */
    public SortedSet<Integer> getActiveModeIndices() {
        return activeModeIndices;
    }

    // ==================== equals / hashCode ====================
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TunnelChartResult)) {
            return false;
        }

        TunnelChartResult that = (TunnelChartResult) o;

        // Tunnel ID comparison first (fast reject)
        if (tunnel != null && that.tunnel != null) {
            if (tunnel.getInternalId() != that.tunnel.getInternalId()) {
                return false;
            }
        } else if (tunnel != null || that.tunnel != null) {
            return false;
        }

        return Double.compare(that.amplitude, amplitude) == 0
                && isCombined == that.isCombined
                && modeRange == that.modeRange
                && Objects.equals(structure, that.structure)
                && Objects.equals(chainIds, that.chainIds)
                && Objects.equals(activeModeIndices, that.activeModeIndices);
    }

    @Override
    public int hashCode() {
        int tunnelId = tunnel != null ? tunnel.getInternalId() : 0;
        return Objects.hash(structure, tunnelId, amplitude, isCombined,
                modeRange, chainIds, activeModeIndices);
    }

    // ==================== toString ====================
    @Override
    public String toString() {
        return "TunnelChartResult{"
                + "structure=" + (structure != null ? structure.getName() : "null")
                + ", tunnel=" + (tunnel != null ? tunnel.getName() + "(ID:" + tunnel.getInternalId() + ")" : "null")
                + ", amplitude=" + amplitude
                + ", isCombined=" + isCombined
                + ", modeRange=" + modeRange
                + ", activeModes=" + activeModeIndices
                + "}";
    }

    public boolean isModeExplorationEqual(ModeExploration modeTraj) {
        return Double.compare(modeTraj.getAmplitude(), amplitude) == 0
                && Objects.equals(structure, modeTraj.getStructure())
                && Objects.equals(tunnel, modeTraj.getTunnel())
                && Objects.equals(chainIds, modeTraj.getChains().stream().map(Chain::getIdentifier).collect(Collectors.toList()))
                && Integer.compare(modeTraj.getModeRange(), modeRange) == 0;
    }
}
