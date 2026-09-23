package cz.caver.nma;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import org.junit.Test;

/**
 * Unit tests for the key under which {@code NMAController.getFluctuationsByStruct} caches its
 * per-structure fluctuation map.
 * <p>
 * WHY THIS CLASS EXISTS. The map that method returns depends on TWO things: the mode selection and
 * the list of chains the computation covered. The normalization cache beneath it is keyed by the
 * mode selection alone, which is correct for what it holds -- raw normalized values -- but the
 * displayed map is additionally filtered to the active chains. Keying the filtered map by the modes
 * alone would serve a map filtered for one chain selection after the selection had changed, and the
 * symptom would not be a crash: it would be residues quietly coloured from a computation that never
 * covered them, or residues quietly missing their colour. That is a data-fidelity bug in a tool
 * used to produce figures, so the key is pinned here rather than trusted.
 * <p>
 * The mode half of the key is pinned separately by {@code FluctuationModeKeyTest}.
 */
public class FluctuationDisplayCacheKeyTest {

    private static Set<Integer> modes(int... numbers) {
        Set<Integer> selection = new LinkedHashSet<>();
        for (int number : numbers) {
            selection.add(number);
        }
        return selection;
    }

    @Test
    public void differentModeSelectionsGetDifferentKeys() {
        assertNotEquals(
                NMAController.displayCacheKey(modes(7), Arrays.asList("A")),
                NMAController.displayCacheKey(modes(8), Arrays.asList("A")));
    }

    /** The case a mode-only key could not express, and the reason this key exists. */
    @Test
    public void differentChainSelectionsGetDifferentKeys() {
        assertNotEquals(
                NMAController.displayCacheKey(modes(1, 2), Arrays.asList("A")),
                NMAController.displayCacheKey(modes(1, 2), Arrays.asList("A", "B")));
    }

    @Test
    public void aDroppedChainGetsADifferentKey() {
        assertNotEquals(
                NMAController.displayCacheKey(modes(1, 2), Arrays.asList("A", "B")),
                NMAController.displayCacheKey(modes(1, 2), Arrays.asList("B")));
    }

    /**
     * Both halves arrive from map-backed collections, so their iteration order is not something to
     * rely on. Two spellings of the same pair of selections must not each occupy a cache slot, or
     * the cache would miss on alternate calls and recompute the very thing it exists to avoid.
     */
    @Test
    public void chainOrderDoesNotMatter() {
        assertEquals(
                NMAController.displayCacheKey(modes(1, 2), Arrays.asList("A", "B", "C")),
                NMAController.displayCacheKey(modes(1, 2), Arrays.asList("C", "A", "B")));
    }

    @Test
    public void modeOrderDoesNotMatter() {
        assertEquals(
                NMAController.displayCacheKey(modes(1, 2, 3), Arrays.asList("A")),
                NMAController.displayCacheKey(modes(3, 1, 2), Arrays.asList("A")));
    }

    @Test
    public void aRepeatedChainDoesNotChangeTheSelection() {
        assertEquals(
                NMAController.displayCacheKey(modes(3), Arrays.asList("A", "B")),
                NMAController.displayCacheKey(modes(3), Arrays.asList("A", "B", "A")));
    }

    @Test
    public void noChainsIsDistinctFromSomeChains() {
        assertNotEquals(
                NMAController.displayCacheKey(modes(3), Collections.<String>emptyList()),
                NMAController.displayCacheKey(modes(3), Arrays.asList("A")));
    }

    /** Any collection of identifiers is acceptable, not just a list. */
    @Test
    public void theKeyDoesNotDependOnTheCollectionType() {
        assertEquals(
                NMAController.displayCacheKey(modes(3), Arrays.asList("A", "B")),
                NMAController.displayCacheKey(modes(3), new HashSet<>(Arrays.asList("B", "A"))));
    }

    /**
     * The key is used in a {@code HashMap}, so equal keys must agree on their hash; a value object
     * that overrides only one of the pair is a cache that never hits.
     */
    @Test
    public void equalKeysAgreeOnTheirHash() {
        assertEquals(
                NMAController.displayCacheKey(modes(1, 2), Arrays.asList("A", "B")).hashCode(),
                NMAController.displayCacheKey(modes(2, 1), Arrays.asList("B", "A")).hashCode());
    }

    /** Nothing the caller holds afterwards can mutate a key already in the cache. */
    @Test
    public void theKeyDoesNotAliasTheCallersCollections() {
        Set<Integer> modeSelection = modes(1, 2);
        Set<String> chains = new LinkedHashSet<>(Arrays.asList("A"));
        Object key = NMAController.displayCacheKey(modeSelection, chains);

        modeSelection.add(99);
        chains.add("Z");

        assertEquals(key, NMAController.displayCacheKey(modes(1, 2), Arrays.asList("A")));
    }
}
