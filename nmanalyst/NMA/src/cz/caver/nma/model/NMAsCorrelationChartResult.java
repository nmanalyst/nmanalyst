package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import cz.caver.nma.util.ChainKeyHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

/**
 * Represents a correlation chart result for a specific NMA computation. This
 * class serves as a key in various cache maps, so it implements proper
 * equals/hashCode contract including chain information.
 *
 * @author Pierre
 */
public class NMAsCorrelationChartResult implements Comparable<NMAsCorrelationChartResult> {

    private NMAs nmas;
    private Structure structure;

    /**
     * The chains that were used for this correlation computation. This field is
     * essential for cache correctness - computations with different chain
     * selections must have different cache entries.
     */
    private final List<String> computedChains;

    /**
     * Unique ID for this result instance.
     */
    private final int internalId;

    private List<HashMap<NMA, Float>> out;

    /**
     * Counter for generating unique IDs.
     */
    private static int idCounter = 0;

    /**
     * Creates a new correlation chart result.
     *
     * @param nmas The NMAs object containing the normal modes
     * @param structure The structure this result is for
     * @param chains The chain identifiers used in the computation
     */
    public NMAsCorrelationChartResult(NMAs nmas, Structure structure, List<String> chains) {
        this.internalId = ++idCounter;
        this.nmas = nmas;
        this.structure = structure;

        // Store chains as sorted, immutable list for thread safety and consistency
        this.computedChains = ChainKeyHelper.createSortedImmutableChainList(chains);

        this.out = new ArrayList<>();
    }

    /**
     * Deprecated constructor for backward compatibility. Creates a result with
     * empty chain list.
     *
     * @deprecated Use
     * {@link #NMAsCorrelationChartResult(NMAs, Structure, List)} instead
     */
    @Deprecated
    public NMAsCorrelationChartResult(NMAs nmas, Structure structure) {
        this(nmas, structure, Collections.emptyList());
    }

    /**
     * Two correlation chart results are equal if they have the same NMAs,
     * structure, AND computed chains. This ensures correct cache behavior when
     * chains differ.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof NMAsCorrelationChartResult)) {
            return false;
        }

        NMAsCorrelationChartResult other = (NMAsCorrelationChartResult) obj;

        // CRITICAL: Must check chains for proper cache separation
        return Objects.equals(nmas, other.nmas)
                && Objects.equals(structure, other.structure)
                && Objects.equals(computedChains, other.computedChains);
    }

    /**
     * Hash code must be consistent with equals(). FIXED: Now includes chains in
     * hash calculation to maintain equals/hashCode contract.
     */
    @Override
    public int hashCode() {
        // Use Objects.hash for consistent hashing that respects equals()
        return Objects.hash(nmas, structure, computedChains);
    }

    /**
     * Compares based on internal ID first, then NMAs, then structure, then
     * chains.
     */
    @Override
    public int compareTo(NMAsCorrelationChartResult o) {
        return Comparator
                .comparing(NMAsCorrelationChartResult::getInternalId)
                .thenComparing(NMAsCorrelationChartResult::getNmas)
                .thenComparing(result -> result.getStructure().getId())
                .thenComparing(result -> ChainKeyHelper.getSortedChainKey(result.getComputedChains()))
                .compare(this, o);
    }

    // Getters and Setters
    public int getInternalId() {
        return internalId;
    }

    public NMAs getNmas() {
        return nmas;
    }

    public void setNmas(NMAs nmas) {
        this.nmas = nmas;
    }

    public Structure getStructure() {
        return structure;
    }

    public void setStructure(Structure structure) {
        this.structure = structure;
    }

    /**
     * Returns an unmodifiable view of the computed chains. The list is already
     * immutable, but this makes it explicit.
     *
     * @return The chains used for this correlation computation
     */
    public List<String> getComputedChains() {
        return computedChains;
    }

    public List<HashMap<NMA, Float>> getOut() {
        return out;
    }

    public void setOut(List<HashMap<NMA, Float>> out) {
        this.out = out;
    }

    /**
     * Returns a human-readable string representation including chain
     * information.
     */
    @Override
    public String toString() {
        return "NMAsCorrelationChartResult{"
                + "internalId=" + internalId
                + ", structure=" + (structure != null ? structure.getName() : "null")
                + ", chains=" + ChainKeyHelper.getSortedChainKey(computedChains)
                + '}';
    }
}
