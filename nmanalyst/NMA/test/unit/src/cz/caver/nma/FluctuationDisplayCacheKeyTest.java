package cz.caver.nma;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import org.junit.Test;

/**
 * Unit tests for the key under which {@code NMAController.getFluctuationsByStruct} caches its
 * per-structure fluctuation map.
 * <p>
 * WHY THIS CLASS EXISTS. The map that method returns depends on TWO things: the mode selection and
 * the list of chains the computation covered. The pre-existing normalization cache is keyed by the
 * mode selection alone, which is correct for what it holds -- raw normalized values -- but the
 * displayed map is additionally filtered to the active chains. Keying the filtered map by the modes
 * alone would serve a map filtered for one chain selection after the selection had changed, and the
 * symptom would not be a crash: it would be residues quietly coloured from a computation that never
 * covered them, or residues quietly missing their colour. That is a data-fidelity bug in a tool
 * used to produce figures, so the key is pinned here rather than trusted.
 * <p>
 * The key is a string because it lives beside the existing string-keyed normalization cache; these
 * tests care only that it separates what must be separated and unifies what must be unified.
 */
public class FluctuationDisplayCacheKeyTest {

    @Test
    public void differentModeSelectionsGetDifferentKeys() {
        assertNotEquals(
                NMAController.displayCacheKey("single_7", Arrays.asList("A")),
                NMAController.displayCacheKey("single_8", Arrays.asList("A")));
    }

    /** The case the mode-only key could not express, and the reason this key exists. */
    @Test
    public void differentChainSelectionsGetDifferentKeys() {
        assertNotEquals(
                NMAController.displayCacheKey("combo_1_2", Arrays.asList("A")),
                NMAController.displayCacheKey("combo_1_2", Arrays.asList("A", "B")));
    }

    @Test
    public void aDroppedChainGetsADifferentKey() {
        assertNotEquals(
                NMAController.displayCacheKey("combo_1_2", Arrays.asList("A", "B")),
                NMAController.displayCacheKey("combo_1_2", Arrays.asList("B")));
    }

    /**
     * The chain list arrives from a map-backed collection, so its iteration order is not something
     * to rely on. Two spellings of the same selection must not each occupy a cache slot, or the
     * cache would miss on alternate calls and recompute the very thing it exists to avoid.
     */
    @Test
    public void chainOrderDoesNotMatter() {
        assertEquals(
                NMAController.displayCacheKey("combo_1_2", Arrays.asList("A", "B", "C")),
                NMAController.displayCacheKey("combo_1_2", Arrays.asList("C", "A", "B")));
    }

    @Test
    public void aRepeatedChainDoesNotChangeTheSelection() {
        assertEquals(
                NMAController.displayCacheKey("single_3", Arrays.asList("A", "B")),
                NMAController.displayCacheKey("single_3", Arrays.asList("A", "B", "A")));
    }

    @Test
    public void noChainsIsDistinctFromSomeChains() {
        assertNotEquals(
                NMAController.displayCacheKey("single_3", Collections.<String>emptyList()),
                NMAController.displayCacheKey("single_3", Arrays.asList("A")));
    }

    /** Any collection of identifiers is acceptable, not just a list. */
    @Test
    public void theKeyDoesNotDependOnTheCollectionType() {
        assertEquals(
                NMAController.displayCacheKey("single_3", Arrays.asList("A", "B")),
                NMAController.displayCacheKey("single_3",
                        new LinkedHashSet<>(Arrays.asList("B", "A"))));
    }
}
