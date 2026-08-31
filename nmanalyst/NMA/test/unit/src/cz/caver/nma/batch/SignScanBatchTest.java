package cz.caver.nma.batch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The batch driver's guards, and the enumeration they protect.
 *
 * <p><b>WHY THIS EXISTS.</b> The sign scan runs 32 sweeps with no human between
 * them, and both failure modes it must catch are SILENT: a wrong-sized phase
 * list makes {@code buildSignMap} fall back to all-positive and produce a
 * perfectly valid trajectory for the wrong signs, and a short sweep leaves the
 * previous combination's frames readable under the missing indices. Neither
 * throws, neither logs an error, and both yield a complete-looking export. The
 * guards are the only thing standing between that and 32 folders of quietly
 * wrong data, so they are tested rather than assumed.</p>
 *
 * <p>Everything here runs on the two decision values alone — no controller, no
 * structure, no app. That is deliberate: a guard that can only be exercised by
 * booting the platform is a guard nobody runs.</p>
 *
 * @author pierreb
 */
public class SignScanBatchTest {

    private static final int MODES = 6;

    private static List<Float> phases(float... v) {
        List<Float> out = new ArrayList<>(v.length);
        for (float f : v) {
            out.add(f);
        }
        return out;
    }

    // ------------------------------------------------------------ G1, halts

    /**
     * G1 rejects exactly the states that trigger the silent fallback: a null
     * list, an empty list, and any size other than the mode count. The
     * short-by-one case is the one that matters — it is what a driver bug
     * produces, and it is indistinguishable from success downstream.
     */
    @Test
    public void g1RejectsEveryStateThatTriggersTheSilentFallback() {
        assertFalse("null phase list must not pass",
                SignScanBatch.phasePreconditionHolds(null, MODES));
        assertFalse("empty phase list takes buildSignMap's all-positive branch",
                SignScanBatch.phasePreconditionHolds(phases(), MODES));
        assertFalse("short by one is the driver bug this guard exists for",
                SignScanBatch.phasePreconditionHolds(phases(1, -1, 1, 1, -1), MODES));
        assertFalse("long by one must not pass either",
                SignScanBatch.phasePreconditionHolds(phases(1, -1, 1, 1, -1, -1, 1), MODES));
    }

    @Test
    public void g1AcceptsAWellFormedVector() {
        assertTrue(SignScanBatch.phasePreconditionHolds(
                phases(1, 1, 1, 1, -1, -1), MODES));
    }

    // ------------------------------------------------------------ G3, fails

    /**
     * G3 accepts only a complete sweep. A short one is fatal for that
     * combination because {@code currSnapMapBySnapId} is shared and never
     * cleared, so the missing indices still resolve — to the previous
     * combination's frames.
     */
    @Test
    public void g3AcceptsOnlyTheCompleteFrameCount() {
        assertTrue("nine forward plus eight mirrored",
                SignScanBatch.frameCountAcceptable(17));
        assertFalse("one skipped snapshot must fail the combination",
                SignScanBatch.frameCountAcceptable(16));
        assertFalse("a sweep that produced nothing must fail",
                SignScanBatch.frameCountAcceptable(0));
        assertFalse("more frames than expected is equally wrong",
                SignScanBatch.frameCountAcceptable(18));
    }

    // ------------------------------------------------------------ G2, fails

    /**
     * G2 catches the {@code activeCnmvPhaseSelection} overwrite: the phases read
     * back after the sweep must still be the ones the driver set. Only the SIGN
     * is compared, because that is all {@code buildSignMap} reads.
     */
    @Test
    public void g2DetectsPhasesOverwrittenDuringTheSweep() {
        float[] requested = {1, -1, 1, 1, -1, -1};
        assertTrue("unchanged phases must pass",
                SignScanBatch.requestedSignsSurvived(phases(1, -1, 1, 1, -1, -1), requested));
        assertTrue("magnitude is irrelevant, only the sign is read",
                SignScanBatch.requestedSignsSurvived(
                        phases(0.5f, -3f, 2f, 1f, -0.1f, -9f), requested));
        assertFalse("one flipped sign is a different combination",
                SignScanBatch.requestedSignsSurvived(phases(1, 1, 1, 1, -1, -1), requested));
        assertFalse("all-positive is the fallback signature and must be caught",
                SignScanBatch.requestedSignsSurvived(phases(1, 1, 1, 1, 1, 1), requested));
        assertFalse("a cleared list must not pass",
                SignScanBatch.requestedSignsSurvived(phases(), requested));
    }

    // ------------------------------------------------- the canonical 2^(k-1)

    /**
     * The fold rule in force: mode 1 is always positive, so no vector in the set
     * is the negation of another, and the 2^(k-1) are distinct.
     */
    @Test
    public void theThirtyTwoAreDistinctAndFirstModeIsAlwaysPositive() {
        List<float[]> all = SignScanBatch.canonicalVectors(MODES);
        assertEquals("six modes fold to 2^5 distinct sweeps",
                SignScanBatch.combinationCount(MODES), all.size());

        Set<String> seen = new HashSet<>();
        for (float[] v : all) {
            assertEquals("first mode must be fixed positive", 1f, v[0], 0f);
            assertTrue("duplicate vector in the enumeration", seen.add(Arrays.toString(v)));
        }
        assertEquals(SignScanBatch.combinationCount(MODES), seen.size());

        // No member is the all-flipped negation of another, which is what makes
        // 2^(k-1) the complete distinct set rather than an arbitrary half of 2^k.
        for (float[] v : all) {
            float[] neg = new float[v.length];
            for (int i = 0; i < v.length; i++) {
                neg[i] = -v[i];
            }
            assertFalse("a vector and its negation are the same sweep reversed"
                    + " and must not both be enumerated",
                    seen.contains(Arrays.toString(neg)));
        }
    }

    // ----------------------------------------------- generalisation past k=6

    /**
     * {@code combinationCount} IS the fold rule, arithmetically.
     *
     * <p>Written out per k rather than as {@code 1 << (k-1)} restated: a test
     * that recomputes the formula under test only proves the formula equals
     * itself.</p>
     */
    @Test
    public void theCombinationCountIsTwoToTheKMinusOne() {
        assertEquals(2, SignScanBatch.combinationCount(2));
        assertEquals(4, SignScanBatch.combinationCount(3));
        assertEquals(8, SignScanBatch.combinationCount(4));
        assertEquals(16, SignScanBatch.combinationCount(5));
        assertEquals(32, SignScanBatch.combinationCount(6));
    }

    /**
     * The enumeration is complete and duplicate-free at EVERY supported k, not
     * only at six.
     *
     * <p>WHY THIS EXISTS. {@code signsForMask} reads only bits {@code 0..k-2},
     * so a loop bound that does not track k silently re-derives the same few
     * vectors: before this was fixed, {@code canonicalVectors(3)} returned
     * thirty-two entries holding four distinct sweeps, each computed eight
     * times. Nothing threw and no value was wrong — the scan was simply eight
     * times longer than the physics required, and every log line and progress
     * step said thirty-two. A count assertion is the only thing that catches
     * that class of defect.</p>
     */
    @Test
    public void everySupportedModeCountEnumeratesItsOwnFoldExactlyOnce() {
        for (int k = SignScanBatch.MIN_MODES; k <= SignScanBatch.MAX_MODES; k++) {
            int expected = SignScanBatch.combinationCount(k);

            List<float[]> all = SignScanBatch.canonicalVectors(k);
            assertEquals("k=" + k + " must enumerate 2^(k-1) vectors",
                    expected, all.size());

            Set<String> seen = new HashSet<>();
            for (int mask = 0; mask < expected; mask++) {
                float[] v = SignScanBatch.signsForMask(mask, k);
                assertEquals("k=" + k + " mask=" + mask + ": vector length is the mode count",
                        k, v.length);
                assertEquals("k=" + k + " mask=" + mask + ": first mode must be fixed positive",
                        1f, v[0], 0f);
                assertTrue("k=" + k + " mask=" + mask + ": duplicate vector",
                        seen.add(Arrays.toString(v)));
            }
            assertEquals("k=" + k + " must yield 2^(k-1) DISTINCT vectors",
                    expected, seen.size());

            // The fold is exclusive at every k, not only at six.
            for (float[] v : all) {
                float[] neg = new float[k];
                for (int i = 0; i < k; i++) {
                    neg[i] = -v[i];
                }
                assertFalse("k=" + k + ": " + Arrays.toString(v) + " and its negation"
                        + " are the same sweep reversed and must not both be enumerated",
                        seen.contains(Arrays.toString(neg)));
            }
        }
    }

    /**
     * The three-mode case end to end, at the count the recon named: four
     * combinations, four distinct folder keys, and the four sign vectors the
     * mask is supposed to produce in order.
     */
    @Test
    public void threeModesFoldToFourDistinctSweeps() {
        final int k = 3;
        assertEquals(4, SignScanBatch.combinationCount(k));

        List<float[]> all = SignScanBatch.canonicalVectors(k);
        assertEquals("three modes fold to 2^2 distinct sweeps", 4, all.size());

        int[] display = {11, 33, 36};
        Set<String> keys = new HashSet<>();
        for (float[] v : all) {
            keys.add(SignScanBatch.folderName(display, v));
        }
        assertEquals("four sweeps must give four distinct folder keys", 4, keys.size());

        // The enumeration order itself, spelled out. Nothing downstream depends
        // on it, but a change here would silently renumber every logged mask.
        assertEquals("[11, 33, 36]", SignScanBatch.echoOf(display, all.get(0)));
        assertEquals("[11, -33, 36]", SignScanBatch.echoOf(display, all.get(1)));
        assertEquals("[11, 33, -36]", SignScanBatch.echoOf(display, all.get(2)));
        assertEquals("[11, -33, -36]", SignScanBatch.echoOf(display, all.get(3)));
    }

    /** The mask-to-sign mapping the log describes must be the one in force. */
    @Test
    public void theEnumerationDescriptionTracksTheModeCount() {
        assertEquals("first-mode-fixed-positive,bit0=mode2",
                SignScanBatch.enumerationDescription(2));
        assertEquals("first-mode-fixed-positive,bits0..1=modes2..3",
                SignScanBatch.enumerationDescription(3));
        assertEquals("first-mode-fixed-positive,bits0..4=modes2..6",
                SignScanBatch.enumerationDescription(6));
    }

    /**
     * Run D is one of the 32 and is reachable by mask, and Run C — recorded with
     * a negative first mode — folds into the set. If either failed, the batch
     * could not reproduce the seven documented runs and C1 would be unprovable.
     */
    @Test
    public void theSevenDocumentedRunsFoldIntoTheEnumeration() {
        int[] display = {11, 33, 36, 61, 63, 69};

        // Run D as recorded: [11, 33, 36, 61, -63, -69]
        boolean foundD = false;
        // Run C is recorded [-11, 33, -36, 61, -63, 69]; negating all six gives
        // the canonical [11, -33, 36, -61, 63, -69].
        boolean foundC = false;
        for (float[] v : SignScanBatch.canonicalVectors(MODES)) {
            String echo = SignScanBatch.echoOf(display, v);
            if ("[11, 33, 36, 61, -63, -69]".equals(echo)) {
                foundD = true;
            }
            if ("[11, -33, 36, -61, 63, -69]".equals(echo)) {
                foundC = true;
            }
        }
        assertTrue("Run D must be one of the 32", foundD);
        assertTrue("Run C must fold into the 32 after negating all six", foundC);
    }

    /**
     * The folder name carries the signed vector, so the offline ranker maps a
     * directory back to its combination without consulting the log.
     */
    @Test
    public void folderNameCarriesTheSignedVector() {
        int[] display = {11, 33, 36, 61, 63, 69};
        assertEquals("comb_p11_p33_p36_p61_m63_m69",
                SignScanBatch.folderName(display, new float[]{1, 1, 1, 1, -1, -1}));
        assertEquals("[11, 33, 36, 61, -63, -69]",
                SignScanBatch.echoOf(display, new float[]{1, 1, 1, 1, -1, -1}));
    }
}
