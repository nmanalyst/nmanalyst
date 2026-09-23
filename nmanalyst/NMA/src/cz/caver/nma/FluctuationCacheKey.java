package cz.caver.nma;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

/**
 * Identifies the fluctuation map that {@code NMAController.getFluctuationsByStruct} caches: which
 * modes were selected, and which chains the computation covered.
 * <p>
 * WHY IT IS A VALUE OBJECT AND NOT A STRING. The key it replaces was built as
 * {@code "combo_" + smallest + "_to_" + largest} for any selection of more than five modes, which
 * discarded which modes were actually chosen. Every selection spanning the same two endpoints
 * therefore shared one cache entry, and the later selection was silently served the earlier one's
 * numbers -- in the chart and in the 3D colouring alike, with nothing to announce it. Holding the
 * selection itself makes that collision unrepresentable rather than merely tested against.
 * <p>
 * It is also the cheaper of the two. Building the old key sorted the whole mode set and joined it
 * into a string on every call, on a path measured at ~473us per call and entered once per residue;
 * the set of mode numbers has to be derived anyway, so using it directly removes that work instead
 * of adding to it.
 * <p>
 * Both components are held as unmodifiable sets: order-independent, duplicate-free, and safe to use
 * as a map key because nothing can mutate them afterwards.
 */
final class FluctuationCacheKey {

    private final Set<Integer> modeNumbers;
    private final Set<String> chainIdentifiers;

    private FluctuationCacheKey(Set<Integer> modeNumbers, Set<String> chainIdentifiers) {
        this.modeNumbers = modeNumbers;
        this.chainIdentifiers = chainIdentifiers;
    }

    /**
     * @param modeSelection    mode numbers, as returned by {@code NMAController.modeSelectionKey}
     * @param chainIdentifiers identifiers of the chains the computation covered
     *
     * @return key identifying that combination of selections
     */
    static FluctuationCacheKey of(Set<Integer> modeSelection, Collection<String> chainIdentifiers) {
        return new FluctuationCacheKey(
                Collections.unmodifiableSet(new HashSet<>(modeSelection)),
                Collections.unmodifiableSet(new HashSet<>(chainIdentifiers)));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof FluctuationCacheKey)) {
            return false;
        }
        FluctuationCacheKey other = (FluctuationCacheKey) obj;
        return modeNumbers.equals(other.modeNumbers)
                && chainIdentifiers.equals(other.chainIdentifiers);
    }

    @Override
    public int hashCode() {
        return 31 * modeNumbers.hashCode() + chainIdentifiers.hashCode();
    }

    /** Sorted, so a logged or debugged key reads in mode order rather than hash order. */
    @Override
    public String toString() {
        return "modes=" + new TreeSet<>(modeNumbers) + " chains=" + new TreeSet<>(chainIdentifiers);
    }
}
