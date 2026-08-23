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

    // ------------------------------------------------- the canonical 32

    /**
     * The fold rule in force: mode 1 is always positive, so no vector in the set
     * is the negation of another, and the 32 are distinct.
     */
    @Test
    public void theThirtyTwoAreDistinctAndFirstModeIsAlwaysPositive() {
        List<float[]> all = SignScanBatch.canonicalVectors(MODES);
        assertEquals("six modes fold to 2^5 distinct sweeps", 32, all.size());

        Set<String> seen = new HashSet<>();
        for (float[] v : all) {
            assertEquals("first mode must be fixed positive", 1f, v[0], 0f);
            assertTrue("duplicate vector in the enumeration", seen.add(Arrays.toString(v)));
        }
        assertEquals(32, seen.size());

        // No member is the all-flipped negation of another, which is what makes
        // 32 the complete distinct set rather than an arbitrary half of 64.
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
