package cz.caver.nma.batch;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.IncompleteDataException;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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
     * could not reproduce the seven documented runs and the reproduction would be unprovable.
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

    // ------------------------------------------------------------ G0, halts

    /**
     * G0 rejects supersession, and it must do so by IDENTITY.
     *
     * <p>The trap this guards is quiet: the batch captures the active
     * combination once, before the mask loop, then calls {@code setPhases} on
     * that captured object 32 times. If the controller swaps in a different
     * object mid-sweep, the signs land on an object the trajectory no longer
     * reads, and every remaining folder is labelled with signs it was not swept
     * at. Nothing throws.</p>
     *
     * <p>The reason the assertion below is the load-bearing one:
     * {@code NMACombination.equals} compares {@code internalId} alone
     * ({@code NMACombination.java:126-133}). A rebuilt combination carrying the
     * same id is therefore {@code equals} to the captured one while being a
     * different object. An equality-based guard would pass on exactly the state
     * that must halt the run.</p>
     */
    @Test
    public void g0RejectsASupersedingCombinationEvenWhenEqualsSaysTheyMatch()
            throws IncompleteDataException {
        Structure structure = new Structure();
        structure.setName("g0");

        NMACombination captured = combination(1, structure);
        NMACombination rebuiltSameId = combination(1, structure);
        NMACombination different = combination(2, structure);

        assertTrue("the same object must pass",
                SignScanBatch.activeCombinationUnchanged(captured, captured));

        assertTrue("precondition: equals compares internalId alone, so these two"
                + " distinct objects ARE equal -- that is what makes the identity"
                + " check load-bearing",
                captured.equals(rebuiltSameId));
        assertFalse("a rebuilt combination with the same id is a DIFFERENT object"
                + " and must halt the run, however equals answers",
                SignScanBatch.activeCombinationUnchanged(captured, rebuiltSameId));

        assertFalse("a plainly different combination must halt the run",
                SignScanBatch.activeCombinationUnchanged(captured, different));
        assertFalse("a vanished combination must halt the run, not be treated as"
                + " unchanged",
                SignScanBatch.activeCombinationUnchanged(captured, null));
        assertFalse("a null capture is a driver bug and must not pass",
                SignScanBatch.activeCombinationUnchanged(null, captured));
        assertFalse("two nulls are not 'unchanged'",
                SignScanBatch.activeCombinationUnchanged(null, null));
    }

    // ------------------------------------------------------------ G4, halts

    /**
     * G4 fires on the state G2 is blind to: the phase list is intact, but the
     * trajectory resolved a different vector from it.
     *
     * <p>G2 reads the phases back off the combination, so it proves only that
     * nothing overwrote what the driver wrote. The all-positive fallback inside
     * {@code buildSignMap} leaves that list untouched and still sweeps the wrong
     * signs — which is exactly the residual {@code SIGNSCAN_BEGIN} used to admit
     * to and hand off to an offline diff. The applied vector is the only value
     * that distinguishes the two.</p>
     */
    @Test
    public void g4CatchesTheAllPositiveFallbackThatG2CannotSee() {
        float[] requested = {1, -1, 1, 1, -1, -1};

        assertTrue("the applied vector equalling the requested one is the pass case",
                SignScanBatch.requestedSignsSurvived(phases(1, -1, 1, 1, -1, -1), requested));

        assertFalse("buildSignMap's all-positive fallback is the defect G4 exists"
                + " for, and it leaves the phase list intact so G2 passes",
                SignScanBatch.requestedSignsSurvived(phases(1, 1, 1, 1, 1, 1), requested));
        assertFalse("a single flipped sign must halt",
                SignScanBatch.requestedSignsSurvived(phases(1, -1, 1, 1, -1, 1), requested));
        assertFalse("a short applied vector must halt, not be padded",
                SignScanBatch.requestedSignsSurvived(phases(1, -1, 1), requested));
        assertFalse("a null applied vector must halt",
                SignScanBatch.requestedSignsSurvived((List<Float>) null, requested));
    }

    /**
     * The echo of a mismatch must be readable, so {@code toSignArray} maps the
     * applied list back to the same notation the requested vector is printed in.
     * Null and zero read as +1, matching {@code buildSignMap}'s own semantics
     * ({@code ModeTrajectory.java:1189-1191}).
     */
    @Test
    public void toSignArrayReproducesBuildSignMapSemantics() {
        assertArrayEquals(new float[]{1, -1, 1, 1, -1, -1},
                SignScanBatch.toSignArray(phases(1, -1, 1, 1, -1, -1)), 0f);
        assertArrayEquals("zero is not negative, so it takes the +1 branch",
                new float[]{1, 1, -1}, SignScanBatch.toSignArray(phases(0, 5, -0.5f)), 0f);
        assertEquals("a null list yields an empty array rather than throwing",
                0, SignScanBatch.toSignArray(null).length);

        List<Float> withNull = new ArrayList<>();
        withNull.add(-1f);
        withNull.add(null);
        assertArrayEquals("a null element reads as +1, as buildSignMap does",
                new float[]{-1, 1}, SignScanBatch.toSignArray(withNull), 0f);
    }

    // ------------------------------------------------- B4, the sweep amplitude

    /**
     * No target means the historical fixed amplitude, EXACTLY — not a value that
     * rounds to it.
     *
     * <p>This is the equivalence the whole change rests on: every run made
     * before the target existed must be reproducible after it, and the only way
     * to guarantee that is for the no-target path to return the same constant
     * the driver used to read directly.</p>
     */
    @Test
    public void noTargetYieldsTheHistoricalAmplitudeExactly() {
        assertEquals("the no-target path must be bit-identical to the old constant",
                SignScanBatch.AMPLITUDE, SignScanBatch.sweepAmplitudeFor(null, null), 0f);
        assertEquals("a K is present but irrelevant without a target",
                SignScanBatch.AMPLITUDE, SignScanBatch.sweepAmplitudeFor(null, 0.0123), 0f);
        assertEquals("even an unusable K is irrelevant without a target",
                SignScanBatch.AMPLITUDE, SignScanBatch.sweepAmplitudeFor(null, -1.0), 0f);
    }

    /** With a target, the amplitude is target / K. */
    @Test
    public void aTargetYieldsTargetDividedByK() {
        assertEquals(1.0 / 0.05, SignScanBatch.sweepAmplitudeFor(1.0, 0.05), 1e-4);
        assertEquals(3.0 / 0.05, SignScanBatch.sweepAmplitudeFor(3.0, 0.05), 1e-4);
        assertEquals("K = 1 makes the amplitude the target itself",
                2.5, SignScanBatch.sweepAmplitudeFor(2.5, 1.0), 1e-6);

        // The property that is tested against real geometry: tripling the target
        // triples the amplitude, so frame 8 of the 1.0 run and frame 6 of the
        // 3.0 run land on the same coefficient and therefore the same structure.
        float a1 = SignScanBatch.sweepAmplitudeFor(1.0, 0.037);
        float a3 = SignScanBatch.sweepAmplitudeFor(3.0, 0.037);
        assertEquals("0.75 * A(target 3) must equal 0.25 * A(target 1) * 3",
                0.75f * a1, 0.25f * a3, 1e-4f);
    }

    /**
     * An unusable K must HALT, not fall back.
     *
     * <p>A fallback to the fixed amplitude would sweep that one combination on a
     * different RMSD ladder than the other 31 while producing a folder that
     * looks exactly like the rest — the same class of silent defect as the
     * all-positive fallback G1 and G4 exist for.</p>
     */
    @Test
    public void anUnusableKHaltsRatherThanFallingBack() {
        assertNull("null K cannot yield an amplitude",
                SignScanBatch.sweepAmplitudeFor(1.0, null));
        assertNull("zero K would divide by zero",
                SignScanBatch.sweepAmplitudeFor(1.0, 0.0));
        assertNull("negative K is not physical",
                SignScanBatch.sweepAmplitudeFor(1.0, -0.05));
        assertNull("NaN K must not propagate into the sweep",
                SignScanBatch.sweepAmplitudeFor(1.0, Double.NaN));
        assertNull("infinite K must not propagate into the sweep",
                SignScanBatch.sweepAmplitudeFor(1.0, Double.POSITIVE_INFINITY));
    }

    /** Minimal combination: the constructor demands at least two modes. */
    private static NMACombination combination(int id, Structure structure)
            throws IncompleteDataException {
        LinkedHashSet<NMA> modes = new LinkedHashSet<>();
        for (int i = 0; i < MODES; i++) {
            modes.add(new FixedStructureNMA(i, i, structure));
        }
        return new NMACombination(id, structure, modes, null);
    }

    /**
     * {@code NMA.getStructure()} would otherwise reach the platform. Same
     * approach as {@code GateScanProvenanceMatchTest}.
     */
    private static final class FixedStructureNMA extends NMA {

        private final Structure fixedStructure;

        FixedStructureNMA(int id, int number, Structure structure)
                throws IncompleteDataException {
            super(id, number, null);
            this.fixedStructure = structure;
        }

        @Override
        public Structure getStructure() {
            return fixedStructure;
        }
    }
}
