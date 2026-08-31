package cz.caver.nma.batch;

import com.caversoft.structure.Structure;
import cz.caver.nma.GateScanTable;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Pins the gate-scan table key to ONE definition, across the write side (the
 * batch's per-combination folder) and the read side (the chart rebuilding a key
 * from a live combination to look a row up).
 *
 * <p>WHY THIS TEST EXISTS. A key mismatch does not throw. {@code getRow} returns
 * null, which is exactly what "this combination has no clean in-window peak"
 * looks like — so a drifted format would present as a chart where every column
 * is unranked and hatched, with nothing in any log to say why. The failure mode
 * is silence, so the guard has to be structural.</p>
 *
 * <p>The 32 expected strings below are the canonical half of the fold for the
 * 4TPO mode set [11, 33, 36, 61, 63, 69] — the folder names the batch actually
 * wrote under {@code 4tpo_sing-scan_batch}. They are literals on purpose: a test
 * that regenerated them from the same code it is checking would agree with any
 * change, including a wrong one.</p>
 *
 * <p>In the batch's package so it can reach the package-private
 * {@code folderName} and {@code signsForMask} without widening either.</p>
 *
 * @author pierreb
 */
public class GateScanCanonicalKeyTest {

    /** The 4TPO mode set, 1-based as displayed. */
    private static final int[] MODES = {11, 33, 36, 61, 63, 69};

    // =====================================================================
    // The format, pinned against literals
    // =====================================================================
    /**
     * All 32 canonical keys, mask 0..31, first mode fixed positive — the
     * enumeration {@code signsForMask} produces and the batch writes.
     */
    @Test
    public void thirtyTwoCanonicalKeysMatchTheBatchFolderNames() {
        String[] expected = {
            "comb_p11_p33_p36_p61_p63_p69", "comb_p11_m33_p36_p61_p63_p69",
            "comb_p11_p33_m36_p61_p63_p69", "comb_p11_m33_m36_p61_p63_p69",
            "comb_p11_p33_p36_m61_p63_p69", "comb_p11_m33_p36_m61_p63_p69",
            "comb_p11_p33_m36_m61_p63_p69", "comb_p11_m33_m36_m61_p63_p69",
            "comb_p11_p33_p36_p61_m63_p69", "comb_p11_m33_p36_p61_m63_p69",
            "comb_p11_p33_m36_p61_m63_p69", "comb_p11_m33_m36_p61_m63_p69",
            "comb_p11_p33_p36_m61_m63_p69", "comb_p11_m33_p36_m61_m63_p69",
            "comb_p11_p33_m36_m61_m63_p69", "comb_p11_m33_m36_m61_m63_p69",
            "comb_p11_p33_p36_p61_p63_m69", "comb_p11_m33_p36_p61_p63_m69",
            "comb_p11_p33_m36_p61_p63_m69", "comb_p11_m33_m36_p61_p63_m69",
            "comb_p11_p33_p36_m61_p63_m69", "comb_p11_m33_p36_m61_p63_m69",
            "comb_p11_p33_m36_m61_p63_m69", "comb_p11_m33_m36_m61_p63_m69",
            "comb_p11_p33_p36_p61_m63_m69", "comb_p11_m33_p36_p61_m63_m69",
            "comb_p11_p33_m36_p61_m63_m69", "comb_p11_m33_m36_p61_m63_m69",
            "comb_p11_p33_p36_m61_m63_m69", "comb_p11_m33_p36_m61_m63_m69",
            "comb_p11_p33_m36_m61_m63_m69", "comb_p11_m33_m36_m61_m63_m69"
        };

        for (int mask = 0; mask < 32; mask++) {
            float[] signs = SignScanBatch.signsForMask(mask, MODES.length);
            assertEquals("mask " + mask, expected[mask],
                    GateScanTable.canonicalKey(MODES, signs));
        }
    }

    /**
     * The batch's own call site must produce the identical string. This is the
     * delegation, asserted rather than assumed: if {@code folderName} ever grows
     * its own implementation again, this fails.
     */
    @Test
    public void folderNameAndCanonicalKeyAgreeOnAllThirtyTwoMasks() {
        for (int mask = 0; mask < 32; mask++) {
            float[] signs = SignScanBatch.signsForMask(mask, MODES.length);
            assertEquals("mask " + mask,
                    GateScanTable.canonicalKey(MODES, signs),
                    SignScanBatch.folderName(MODES, signs));
        }
    }

    /** The first sign is never negative in the enumeration, so 32 keys, not 64. */
    @Test
    public void everyCanonicalKeyHasItsFirstModePositive() {
        for (int mask = 0; mask < 32; mask++) {
            float[] signs = SignScanBatch.signsForMask(mask, MODES.length);
            assertTrue("mask " + mask,
                    GateScanTable.canonicalKey(MODES, signs).startsWith("comb_p11_"));
        }
    }

    // =====================================================================
    // The live-combination walk, and the fold
    // =====================================================================
    /**
     * A live column rebuilds exactly the key the batch wrote — the whole point
     * of the read side. Walks {@code getNmaSet()} paired with {@code getPhases()}.
     */
    @Test
    public void aLiveCombinationRebuildsTheBatchKey() throws Exception {
        NMACombination combo = combination(new float[]{1, -1, 1, -1, 1, 1});
        assertEquals("comb_p11_m33_p36_m61_p63_p69", GateScanTable.canonicalKey(combo));
        assertFalse(GateScanTable.isFolded(combo));
        assertEquals("an unfolded column looks itself up",
                GateScanTable.canonicalKey(combo), GateScanTable.foldedKey(combo));
    }

    /**
     * The fold (R1). A column whose first phase is negative has no row of its
     * own — the batch never enumerated that half — so it must resolve under its
     * all-negated key, which IS in the table.
     */
    @Test
    public void aMirrorColumnFoldsOntoItsCanonicalHalf() throws Exception {
        NMACombination mirror = combination(new float[]{-1, 1, -1, 1, -1, -1});
        assertTrue(GateScanTable.isFolded(mirror));
        assertEquals("comb_m11_p33_m36_p61_m63_m69", GateScanTable.canonicalKey(mirror));
        assertEquals("folds onto the half the batch wrote",
                "comb_p11_m33_p36_m61_p63_p69", GateScanTable.foldedKey(mirror));
    }

    /** Every one of the 64 live columns resolves to one of the 32 table keys. */
    @Test
    public void allSixtyFourLiveColumnsFoldIntoTheThirtyTwoTableKeys() throws Exception {
        List<String> canonical = new ArrayList<>();
        for (int mask = 0; mask < 32; mask++) {
            canonical.add(GateScanTable.canonicalKey(MODES,
                    SignScanBatch.signsForMask(mask, MODES.length)));
        }
        for (int bits = 0; bits < 64; bits++) {
            float[] phases = new float[6];
            for (int i = 0; i < 6; i++) {
                phases[i] = ((bits >> i) & 1) == 0 ? 1f : -1f;
            }
            String folded = GateScanTable.foldedKey(combination(phases));
            assertTrue("column " + bits + " -> " + folded, canonical.contains(folded));
        }
    }

    // =====================================================================
    // The same three properties at k=3
    // =====================================================================
    /**
     * The key builder is driven by the mode set it is handed, so a three-mode
     * scan produces three-segment keys and exactly four of them.
     *
     * <p>Keys are the join between the batch that writes a table and the chart
     * that reads it. If the builder ever grew a fixed width, a k=3 table would
     * stamp keys the chart could not look up and the ranking would silently
     * show nothing — which is why the count, the format and the round trip are
     * all asserted here rather than only the count.</p>
     */
    @Test
    public void threeModesProduceFourThreeSegmentKeys() throws Exception {
        final int[] modes3 = {11, 33, 36};
        final int total = SignScanBatch.combinationCount(modes3.length);
        assertEquals(4, total);

        List<String> canonical = new ArrayList<>();
        for (int mask = 0; mask < total; mask++) {
            float[] signs = SignScanBatch.signsForMask(mask, modes3.length);
            String key = GateScanTable.canonicalKey(modes3, signs);
            assertTrue("mask " + mask + " must keep mode 1 positive: " + key,
                    key.startsWith("comb_p11_"));
            assertFalse("a three-mode key must not carry a fourth segment: " + key,
                    key.matches("^(comb(_[pm]\\d+){4,})$"));
            canonical.add(key);
        }
        assertEquals("the four keys must be distinct",
                4, new java.util.HashSet<>(canonical).size());
        assertEquals(Arrays.asList(
                "comb_p11_p33_p36",
                "comb_p11_m33_p36",
                "comb_p11_p33_m36",
                "comb_p11_m33_m36"), canonical);

        // The read side: all 2^3 live columns fold onto those four rows.
        for (int bits = 0; bits < 8; bits++) {
            float[] phases = new float[modes3.length];
            for (int i = 0; i < modes3.length; i++) {
                phases[i] = ((bits >> i) & 1) == 0 ? 1f : -1f;
            }
            String folded = GateScanTable.foldedKey(combination(modes3, asList(phases)));
            assertTrue("column " + bits + " -> " + folded, canonical.contains(folded));
        }
    }

    private static List<Float> asList(float[] phases) {
        List<Float> list = new ArrayList<>(phases.length);
        for (float p : phases) {
            list.add(p);
        }
        return list;
    }

    /**
     * A null or NaN phase counts as positive, matching {@code binaryPhaseValue}'s
     * guard, so an odd state produces a key rather than an exception.
     */
    @Test
    public void nullAndNaNPhasesCountAsPositive() throws Exception {
        NMACombination nan = combination(new float[]{1, Float.NaN, 1, 1, 1, 1});
        assertEquals("comb_p11_p33_p36_p61_p63_p69", GateScanTable.canonicalKey(nan));

        List<Float> withNull = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            withNull.add(i == 1 ? null : 1f);
        }
        assertEquals("comb_p11_p33_p36_p61_p63_p69",
                GateScanTable.canonicalKey(combination(withNull)));
    }

    /** Degenerate input returns null rather than a half-built key. */
    @Test
    public void missingInputReturnsNull() {
        assertNull(GateScanTable.canonicalKey((NMACombination) null));
        assertFalse(GateScanTable.isFolded(null));
    }

    // =====================================================================
    // Fixture
    // =====================================================================
    private static NMACombination combination(float[] phases) throws Exception {
        List<Float> list = new ArrayList<>(phases.length);
        for (float p : phases) {
            list.add(p);
        }
        return combination(list);
    }

    /**
     * A combination over the 4TPO mode set. {@code NMA.getStructure()} walks
     * {@code getNmas().getNMAResult()}, which a synthetic mode has none of, so
     * the fixture overrides it — the combination's constructor checks every
     * mode's structure matches.
     */
    private static NMACombination combination(List<Float> phases) throws Exception {
        return combination(MODES, phases);
    }

    /** The same fixture over an arbitrary mode set, for the non-six cases. */
    private static NMACombination combination(int[] modeNumbers, List<Float> phases)
            throws Exception {
        Structure structure = new Structure();
        LinkedHashSet<NMA> modes = new LinkedHashSet<>();
        for (int i = 0; i < modeNumbers.length; i++) {
            modes.add(new FixedStructureNMA(i, modeNumbers[i] - 1, structure));
        }
        NMACombination combo = new NMACombination(1, structure, modes, null);
        combo.setPhases(phases);
        return combo;
    }

    private static final class FixedStructureNMA extends NMA {

        private final Structure fixedStructure;

        FixedStructureNMA(int id, int number, Structure structure) throws IncompleteDataException {
            super(id, number, null);
            this.fixedStructure = structure;
        }

        @Override
        public Structure getStructure() {
            return fixedStructure;
        }
    }
}
