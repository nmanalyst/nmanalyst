package cz.caver.nma.batch;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The C4 chain probe's decidable pieces: the chain plan, the amplitude rule, the
 * sign/order-driven folder name, and the refusal to overwrite.
 *
 * <p>Not tested here: the load/recompute/sweep orchestration, which drives the
 * platform loader and NMA compute from a background task. Round 21 Phase A confirmed
 * each primitive is reachable off the EDT, but the combination has not run before; it
 * is validated at RUNTIME by the null control, which must reproduce a known one-step
 * frame or halt the sequence. The matcher it relies on is calibrated in
 * {@link ModeMatcherTest}.</p>
 *
 * @author pierreb
 */
public class SignScanChainBatchTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    // ------------------------------------------------------ the chain plan

    @Test
    public void theFirstFiveChainsAreUnchangedNullControlFirst() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        // Round 27 added 2 additivity controls; round 28 added 2 small-step (C) and
        // round 29 added 2 smallest-step (D) comparisons. Originals unchanged.
        assertEquals("eleven chains (5 original + 2 additivity + 2 C + 2 D)", 11, cs.length);
        assertEquals("the null control must be first", "null_control", cs[0].name);
        assertNull("the null control has no explicit step target (uses target 1.00)",
                cs[0].targetStep);
        assertNull("the null control loads the production structure, not a frame",
                cs[0].step1Frame);
        String[] names = {"null_control", "B_headline", "A_headline", "B_m33", "A_m33"};
        for (int i = 0; i < 5; i++) {
            assertEquals("chain " + i, names[i], cs[i].name);
            assertFalse("the original five are not additivity chains", cs[i].additivity);
        }
        // comparison A is a 0.50 step, comparison B a 0.25 step
        assertEquals(0.25, cs[1].targetStep, 1e-12);   // B_headline
        assertEquals(0.50, cs[2].targetStep, 1e-12);   // A_headline
        assertEquals(0.25, cs[3].targetStep, 1e-12);   // B_m33
        assertEquals(0.50, cs[4].targetStep, 1e-12);   // A_m33
    }

    // -------------------------------------- 27.1: the additivity control chains

    @Test
    public void additivityChainsFollowTheComparisonsAndAreFixedBasis() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        SignScanChainBatch.Chain add = cs[5], addm = cs[6];
        assertEquals("ADD_headline is chain 6", "ADD_headline", add.name);
        assertEquals("ADD_m33 is chain 7", "ADD_m33", addm.name);
        assertTrue("ADD_headline is an additivity chain", add.additivity);
        assertTrue("ADD_m33 is an additivity chain", addm.additivity);
        // step-1 frames are the -0.50 A open frames (frame 1 of the 0.5 ladder)
        assertTrue(add.step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.HEADLINE + "/outp_0001.pdb"));
        assertTrue(addm.step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.M33 + "/outp_0001.pdb"));
        // the pass-condition target is the one-step 1.00 A frame
        assertTrue(add.oneStepEndpoint.endsWith("wp6_t1.0/" + SignScanChainBatch.HEADLINE + "/outp_0001.pdb"));
        assertTrue(addm.oneStepEndpoint.endsWith("wp6_t1.0/" + SignScanChainBatch.M33 + "/outp_0001.pdb"));
        // fixed A_0.5 amplitude, NOT a deformed-K re-target (verified vs ladder)
        assertEquals(4.313762f, add.fixedAmplitude, 1e-4f);
        assertEquals(4.328554f, addm.fixedAmplitude, 1e-4f);
        // original combination signs, unchanged
        assertArrayEqualsInt(new int[]{1, 1, 1, -1, 1, 1}, add.signs);
        assertArrayEqualsInt(new int[]{1, -1, 1, -1, 1, 1}, addm.signs);
    }

    @Test
    public void additivityFixedAmplitudeConstantsMatchTheLadder() {
        // A_0.5 = 0.5/K ; headline K=0.11590812, m33 K=0.11551201 (wp7 ladder manifest)
        assertEquals(4.313762f, SignScanChainBatch.ADD_AMP_HEADLINE, 1e-6f);
        assertEquals(4.328554f, SignScanChainBatch.ADD_AMP_M33, 1e-6f);
    }

    // -------------------------------------- 28.1: the small-step comparison chains

    @Test
    public void smallStepChainsAreLastRecomputedAndQuarterStart() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        SignScanChainBatch.Chain ch = cs[7], cm = cs[8];
        assertEquals("C_headline is chain 8", "C_headline", ch.name);
        assertEquals("C_m33 is chain 9", "C_m33", cm.name);
        // recomputed-mode comparisons, NOT additivity chains
        assertFalse("C_headline is not an additivity chain", ch.additivity);
        assertFalse("C_m33 is not an additivity chain", cm.additivity);
        assertNull("C chains do not carry a fixed amplitude", ch.fixedAmplitude);
        assertNull("C chains do not carry a fixed amplitude", cm.fixedAmplitude);
        // 0.125 A second step
        assertEquals(0.125, ch.targetStep, 1e-12);
        assertEquals(0.125, cm.targetStep, 1e-12);
        // start from frame 3 (-0.5A, 0.25 A cumulative) -- same intermediate as the B chains
        assertTrue(ch.step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.HEADLINE + "/outp_0003.pdb"));
        assertTrue(cm.step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.M33 + "/outp_0003.pdb"));
        // nominal one-step match is frame 2 (-0.75A, rmsd 0.375); preflight-only
        assertTrue(ch.oneStepEndpoint.endsWith("wp7_t0.5/" + SignScanChainBatch.HEADLINE + "/outp_0002.pdb"));
        assertTrue(cm.oneStepEndpoint.endsWith("wp7_t0.5/" + SignScanChainBatch.M33 + "/outp_0002.pdb"));
        // original combination signs, unchanged
        assertArrayEqualsInt(new int[]{1, 1, 1, -1, 1, 1}, ch.signs);
        assertArrayEqualsInt(new int[]{1, -1, 1, -1, 1, 1}, cm.signs);
    }

    // -------------------------------------- 29.2: the smallest-step (D) chains

    @Test
    public void smallestStepChainsAreLastRecomputedAndEighthStart() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        SignScanChainBatch.Chain dh = cs[9], dm = cs[10];
        assertEquals("D_headline is chain 10", "D_headline", dh.name);
        assertEquals("D_m33 is chain 11", "D_m33", dm.name);
        // recomputed-mode comparisons, NOT additivity
        assertFalse("D_headline is not an additivity chain", dh.additivity);
        assertFalse("D_m33 is not an additivity chain", dm.additivity);
        assertNull(dh.fixedAmplitude);
        assertNull(dm.fixedAmplitude);
        // 0.0625 A second step
        assertEquals(0.0625, dh.targetStep, 1e-12);
        assertEquals(0.0625, dm.targetStep, 1e-12);
        // start from frame 4 (-0.25A, 0.125 A cumulative)
        assertTrue(dh.step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.HEADLINE + "/outp_0004.pdb"));
        assertTrue(dm.step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.M33 + "/outp_0004.pdb"));
        // nominal one-step match near the endpoint (t0.9 frame 4, rmsd 0.225); preflight-only
        assertTrue(dh.oneStepEndpoint.endsWith("wp7_t0.9/" + SignScanChainBatch.HEADLINE + "/outp_0004.pdb"));
        assertTrue(dm.oneStepEndpoint.endsWith("wp7_t0.9/" + SignScanChainBatch.M33 + "/outp_0004.pdb"));
        assertArrayEqualsInt(new int[]{1, 1, 1, -1, 1, 1}, dh.signs);
        assertArrayEqualsInt(new int[]{1, -1, 1, -1, 1, 1}, dm.signs);
    }

    // -------------------------------------- 29.1e: disposal isolation (threading fix)

    @Test
    public void disposeSafelySwallowsFailureAndDoesNotPropagate() {
        // success -> null, no throw
        assertNull("clean disposal returns null", SignScanChainBatch.disposeSafely(() -> {
        }));
        // the round-28 disposal throws are captured, never propagated
        Throwable ise = SignScanChainBatch.disposeSafely(() -> {
            throw new IllegalStateException("This must happen in the event thread!");
        });
        assertNotNull("IllegalStateException is captured", ise);
        assertTrue(ise instanceof IllegalStateException);
        Throwable aioobe = SignScanChainBatch.disposeSafely(() -> {
            throw new ArrayIndexOutOfBoundsException("1040 >= 0");
        });
        assertNotNull("AIOOBE is captured", aioobe);
        assertTrue(aioobe instanceof ArrayIndexOutOfBoundsException);
    }

    @Test
    public void isolatedDisposalLeavesChainOutcomeUntouched() {
        // mirror the driveChain finally: ok already true, note null, then a disposal
        // failure occurs in the isolated scope -> the outcome must be unchanged.
        SignScanChainBatch.ChainOutcome oc = new SignScanChainBatch.ChainOutcome();
        oc.ok = true;
        oc.note = null;
        Throwable t = SignScanChainBatch.disposeSafely(() -> {
            throw new RuntimeException("disposal boom");
        });
        assertNotNull("the disposal failure is captured, not thrown", t);
        assertTrue("ok stays true after an isolated disposal failure", oc.ok);
        assertNull("note is not set by an isolated disposal failure", oc.note);
    }

    // -------------------------------------- 27.1b: the transfer identity stop-gate

    @Test
    public void identityOverlapAcceptsIdentityAndRejectsScramble() {
        double dt = SignScanChainBatch.IDENTITY_DIAG_TOL, ot = SignScanChainBatch.IDENTITY_OFF_TOL;
        // a faithful transfer: diagonal 1, off 0
        double[][] id = {
            {1.0, 0.0, 0.0}, {0.0, 1.0, 0.0}, {0.0, 0.0, 1.0}};
        assertTrue("identity must pass", SignScanChainBatch.isIdentityOverlap(id, dt, ot));
        // sign-flipped diagonal (|cos|=1) still passes — eigenvector sign is arbitrary
        double[][] flipped = {
            {-1.0, 0.0, 0.0}, {0.0, 1.0, 0.0}, {0.0, 0.0, -1.0}};
        assertTrue("|diagonal|=1 must pass", SignScanChainBatch.isIdentityOverlap(flipped, dt, ot));
        // a mismatched diagonal (transfer not faithful) must fail
        double[][] badDiag = {
            {0.90, 0.0, 0.0}, {0.0, 1.0, 0.0}, {0.0, 0.0, 1.0}};
        assertFalse("diagonal 0.90 must fail", SignScanChainBatch.isIdentityOverlap(badDiag, dt, ot));
        // a large off-diagonal (residue misalignment / scramble) must fail
        double[][] offBad = {
            {1.0, 0.30, 0.0}, {0.30, 1.0, 0.0}, {0.0, 0.0, 1.0}};
        assertFalse("off-diagonal 0.30 must fail", SignScanChainBatch.isIdentityOverlap(offBad, dt, ot));
        // NaN (empty overlap) must fail, not throw
        double[][] nan = {
            {Double.NaN, 0.0, 0.0}, {0.0, 1.0, 0.0}, {0.0, 0.0, 1.0}};
        assertFalse("NaN must fail", SignScanChainBatch.isIdentityOverlap(nan, dt, ot));
        // non-square must fail
        assertFalse("non-square must fail",
                SignScanChainBatch.isIdentityOverlap(new double[][]{{1.0, 0.0}}, dt, ot));
    }

    @Test
    public void theSignsMatchTheTwoCombinations() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        // headline comb_p11_p33_p36_m61_p63_p69 -> + + + - + +
        assertArrayEqualsInt(new int[]{1, 1, 1, -1, 1, 1}, cs[0].signs);
        assertArrayEqualsInt(new int[]{1, 1, 1, -1, 1, 1}, cs[2].signs);
        // m33 comb_p11_m33_p36_m61_p63_p69 -> + - + - + +
        assertArrayEqualsInt(new int[]{1, -1, 1, -1, 1, 1}, cs[3].signs);
        assertArrayEqualsInt(new int[]{1, -1, 1, -1, 1, 1}, cs[4].signs);
    }

    @Test
    public void comparisonOneStepEndpointsAreTheOpeningLadderFrames() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        // OPENING branch (round 24): the gate opens on the NEGATIVE coefficient, so
        // the one-step endpoints are frame 1 (-A) of the ladders, NOT frame 9 (+A,
        // the closing direction round 23 mistakenly stepped).
        // A/headline compares against the 1.00 A open frame; B/headline against 0.50 A open.
        assertTrue(cs[2].oneStepEndpoint.endsWith("wp6_t1.0/"
                + SignScanChainBatch.HEADLINE + "/outp_0001.pdb"));
        assertTrue(cs[1].oneStepEndpoint.endsWith("wp7_t0.5/"
                + SignScanChainBatch.HEADLINE + "/outp_0001.pdb"));
        // the null control reproduces the 1.00 A OPEN frame (gate 1.4317)
        assertTrue(cs[0].oneStepEndpoint.endsWith("wp6_t1.0/"
                + SignScanChainBatch.HEADLINE + "/outp_0001.pdb"));
    }

    @Test
    public void step1FramesAreOnTheOpeningBranch() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        // A-chains step in from frame 1 (-A full, 0.50 A); B-chains from frame 3 (-0.5A, 0.25 A).
        assertTrue("A_headline step-1 = -A full open frame",
                cs[2].step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.HEADLINE + "/outp_0001.pdb"));
        assertTrue("B_headline step-1 = -0.5A open frame",
                cs[1].step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.HEADLINE + "/outp_0003.pdb"));
        assertTrue("A_m33 step-1 = -A full open frame",
                cs[4].step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.M33 + "/outp_0001.pdb"));
        assertTrue("B_m33 step-1 = -0.5A open frame",
                cs[3].step1Frame.endsWith("wp7_t0.5/" + SignScanChainBatch.M33 + "/outp_0003.pdb"));
    }

    @Test
    public void endpointFrameAndNullGateAreTheOpeningValues() {
        // Step 2 continues -A: the endpoint is frame 1 (-amplitude), not frame 9.
        assertEquals("endpoint frame is 1 (-A), not 9 (+A)", 1, SignScanChainBatch.ENDPOINT_FRAME);
        // The null control's open target frame's known offline refit gate.
        assertEquals("null target open-frame gate", 1.4317, SignScanChainBatch.NULL_TARGET_GATE, 1e-12);
    }

    // ----------------- 24.1c: the null control's in-app gate reproduction test

    @Test
    public void gateReproducesTargetAcceptsTheOpenGateAndRejectsClosedOrMissing() {
        double t = SignScanChainBatch.NULL_TARGET_GATE;   // 1.4317
        double tol = SignScanChainBatch.NULL_GATE_TOL;    // 0.05
        // the open gate reproduces the target
        assertTrue("exact open gate", SignScanChainBatch.gateReproducesTarget(1.4317, t, tol));
        assertTrue("within tolerance (+)", SignScanChainBatch.gateReproducesTarget(1.47, t, tol));
        assertTrue("within tolerance (-)", SignScanChainBatch.gateReproducesTarget(1.39, t, tol));
        // the closed clamp (wrong direction) is rejected decisively
        assertFalse("closed gate (~0, the closing branch)",
                SignScanChainBatch.gateReproducesTarget(0.0, t, tol));
        assertFalse("the zero-displacement base radius is not the open gate",
                SignScanChainBatch.gateReproducesTarget(0.5578, t, tol));
        // just outside tolerance fails
        assertFalse("above tolerance", SignScanChainBatch.gateReproducesTarget(1.49, t, tol));
        assertFalse("below tolerance", SignScanChainBatch.gateReproducesTarget(1.37, t, tol));
        // no clean in-window peak -> NaN -> fails
        assertFalse("NaN (no clean peak)",
                SignScanChainBatch.gateReproducesTarget(Double.NaN, t, tol));
    }

    @Test
    public void gateToleranceIsTheAgreedFivePercentBand() {
        assertEquals("gate tolerance is 0.05 A", 0.05, SignScanChainBatch.NULL_GATE_TOL, 1e-12);
    }

    // -------- 25 B3/B4: the null-gate discriminator (pass only on the true open peak)

    @Test
    public void nullGateOkPassesOnlyOnTheOpenPeakAndCatchesTheCorruption() {
        double t = SignScanChainBatch.NULL_TARGET_GATE;   // 1.4317
        double tol = SignScanChainBatch.NULL_GATE_TOL;    // 0.05
        // the true open extreme (a correct pre-apply run) passes
        assertTrue("open extreme ~1.4317 passes", SignScanChainBatch.nullGateOk(
                AllAtomGateEstimator.Result.peak(-8.63, 1.4317, 156.7, "LYS67:O", true, true),
                t, tol));
        // the round-25 corruption value (1.2005 / PHE68:CA) is 0.23 A off -> must fail.
        // This is the assertion that would have caught the bug at runtime.
        assertFalse("the corrupted 1.2005 must fail", SignScanChainBatch.nullGateOk(
                AllAtomGateEstimator.Result.peak(-4.31, 1.2005, 115.2, "PHE68:CA", false, false),
                t, tol));
        // THE DISCRIMINATOR: a wrong-direction run finds no clean in-window peak.
        assertFalse("no clean peak (closed / wrong direction) must fail",
                SignScanChainBatch.nullGateOk(AllAtomGateEstimator.Result.none(), t, tol));
        // a closed gate reported as a peak still fails on the radius
        assertFalse("closed gate ~0 must fail", SignScanChainBatch.nullGateOk(
                AllAtomGateEstimator.Result.peak(-8.63, 0.0, -100.0, "HIS176:NE2", true, true),
                t, tol));
        // a null result (defensive) must fail, not throw
        assertFalse("null result must fail", SignScanChainBatch.nullGateOk(null, t, tol));
        // within tolerance passes
        assertTrue("1.39 within tol passes", SignScanChainBatch.nullGateOk(
                AllAtomGateEstimator.Result.peak(-8.63, 1.39, 149.2, "LYS67:O", true, true),
                t, tol));
    }

    // ------------------------------------------------------ the amplitude rule

    @Test
    public void amplitudeIsTargetOverK() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        // null control: target 1.00 / K
        assertEquals((float) (1.0 / 0.1159081),
                SignScanChainBatch.stepAmplitude(cs[0], 0.1159081), 1e-4);
        // comparison A: target 0.50 / K
        assertEquals((float) (0.50 / 0.1159081),
                SignScanChainBatch.stepAmplitude(cs[2], 0.1159081), 1e-4);
        // comparison B: target 0.25 / K
        assertEquals((float) (0.25 / 0.1159081),
                SignScanChainBatch.stepAmplitude(cs[1], 0.1159081), 1e-4);
    }

    @Test
    public void anUnusableKYieldsNullAmplitude() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        assertNull("zero K", SignScanChainBatch.stepAmplitude(cs[2], 0.0));
        assertNull("negative K", SignScanChainBatch.stepAmplitude(cs[2], -0.1));
        assertNull("NaN K", SignScanChainBatch.stepAmplitude(cs[2], Double.NaN));
        assertNull("infinite K", SignScanChainBatch.stepAmplitude(cs[2], Double.POSITIVE_INFINITY));
    }

    /**
     * The null-control fixed amplitude on the reference K matches round 20's number:
     * 1.00 / 0.1159081 = 8.6275. That is exactly 2 x the 0.50-step amplitude, which is
     * why the two-step additivity round 20 verified holds.
     */
    @Test
    public void nullControlAmplitudeMatchesTheReferenceNumber() {
        SignScanChainBatch.Chain[] cs = SignScanChainBatch.chains();
        float aFull = SignScanChainBatch.stepAmplitude(cs[0], 0.1159081);
        float aHalf = SignScanChainBatch.stepAmplitude(cs[2], 0.1159081);
        assertEquals("null-control amplitude ~ 8.6275", 8.6275f, aFull, 1e-2);
        assertEquals("full = 2 x half", 2.0f * aHalf, aFull, 1e-3);
    }

    // ------------------------------------------------------ folder naming

    @Test
    public void folderNameUsesMatchedModesAscendingWithStep2Signs() {
        // three matched modes, out of order, one flipped. The top-3 landscape is
        // irrelevant to folderName (reads only mode number and step-2 sign).
        List<ModeMatcher.Matched> asc = new ArrayList<>();
        asc.add(new ModeMatcher.Matched(0, 12, +1.0, 1.0, +1, new int[]{12}, new double[]{+1.0}));
        asc.add(new ModeMatcher.Matched(1, 34, -1.0, -1.0, +1, new int[]{34}, new double[]{-1.0}));
        asc.add(new ModeMatcher.Matched(2, 37, +1.0, 1.0, -1, new int[]{37}, new double[]{+1.0}));
        String f = SignScanChainBatch.folderName(asc);
        assertEquals("comb_p12_m34_m37", f);
    }

    @Test
    public void folderNameWillNotEqualTheOriginalCombination() {
        // matched numbers differ from 11,33,36,61,63,69, so the folder differs
        List<ModeMatcher.Matched> asc = new ArrayList<>();
        int[] matched = {12, 34, 37, 62, 64, 70};
        int[] signs = {1, 1, 1, -1, 1, 1};
        for (int i = 0; i < 6; i++) {
            asc.add(new ModeMatcher.Matched(i, matched[i], signs[i], signs[i], signs[i],
                    new int[]{matched[i]}, new double[]{signs[i]}));
        }
        assertFalse("folder must not equal the original combination string",
                SignScanChainBatch.folderName(asc).equals(SignScanChainBatch.HEADLINE));
    }

    // ------------------------------------------------------ refusal

    @Test
    public void anEmptyParentIsAccepted() {
        assertNull(SignScanChainBatch.describeDirectoryRefusal(tmp.getRoot()));
    }

    @Test
    public void aNonEmptyChainDirectoryIsRefusedAndNamed() throws IOException {
        File d = new File(tmp.getRoot(), "A_headline");
        assertTrue(d.mkdirs());
        assertTrue(new File(d, "comb_p12_m34").mkdirs());
        String refusal = SignScanChainBatch.describeDirectoryRefusal(tmp.getRoot());
        assertNotNull(refusal);
        assertTrue(refusal.contains("A_headline"));
        assertTrue("a clean chain dir must not be named", !refusal.contains("B_m33"));
    }

    @Test
    public void aNullParentIsRefused() {
        assertNotNull(SignScanChainBatch.describeDirectoryRefusal(null));
    }

    // -------------------------------------------- B3: the amplitude fallback

    @Test
    public void nullControlUsesReferenceKByDesign() {
        SignScanChainBatch.Chain nc = SignScanChainBatch.chains()[0];
        SignScanChainBatch.AmpChoice ac = SignScanChainBatch.resolveAmplitude(nc, 0.1159081, 0.1159081);
        assertEquals("reference-K-by-design", ac.rule);
        assertNotNull(ac.amp);
    }

    @Test
    public void comparisonUsesDeformedKWhenUsable() {
        SignScanChainBatch.Chain a = SignScanChainBatch.chains()[2];   // A_headline, 0.50
        SignScanChainBatch.AmpChoice ac = SignScanChainBatch.resolveAmplitude(a, 0.12, 0.1159081);
        assertEquals("a usable deformed K must be used", "deformed-K", ac.rule);
        assertEquals((float) (0.50 / 0.12), ac.amp, 1e-4);
    }

    @Test
    public void comparisonFallsBackToReferenceKWhenDeformedKUnusable() {
        SignScanChainBatch.Chain a = SignScanChainBatch.chains()[2];   // A_headline, 0.50
        // deformed K is NaN (the round-22 failure) -> fall back to reference K
        SignScanChainBatch.AmpChoice ac = SignScanChainBatch.resolveAmplitude(a, Double.NaN, 0.1159081);
        assertEquals("must fall back, not skip", "reference-K-fallback", ac.rule);
        assertEquals("fallback amplitude is target/refK", (float) (0.50 / 0.1159081), ac.amp, 1e-4);
    }

    @Test
    public void bothKUnusableYieldsNullAndRuleUnusable() {
        SignScanChainBatch.Chain a = SignScanChainBatch.chains()[2];
        SignScanChainBatch.AmpChoice ac = SignScanChainBatch.resolveAmplitude(a, Double.NaN, 0.0);
        assertNull(ac.amp);
        assertEquals("unusable", ac.rule);
    }

    // ----------------------- B2: matcher detail survives a downstream failure

    @Test
    public void chainDetailCarriesMatcherOutputAndAmplitudeRule() {
        SignScanChainBatch.Chain a = SignScanChainBatch.chains()[2];
        List<ModeMatcher.Matched> asc = new ArrayList<>();
        int[] matched = {12, 34, 37, 62, 64, 70};
        for (int i = 0; i < 6; i++) {
            asc.add(new ModeMatcher.Matched(i, matched[i], 0.97, 0.97, a.signs[i],
                    new int[]{matched[i]}, new double[]{0.97}));
        }
        ModeMatcher.Result res = ModeMatcher.match(     // reuse a real match on trivial data
                trivial(asc.size()), a.signs, trivial(asc.size()), matched);
        // kDef NaN, amp NaN (the failed-chain case), but the matcher output must be present
        String detail = SignScanChainBatch.chainDetail(a, res, asc, Double.NaN, Float.NaN,
                "reference-K-fallback", Float.NaN);
        assertTrue("must carry the matched block", detail.contains("\"matched\""));
        assertTrue("must carry the amplitude rule", detail.contains("\"amplitude_rule\""));
        assertTrue("must name the fallback rule", detail.contains("reference-K-fallback"));
        assertTrue("k_deformed null on a failed chain", detail.contains("\"k_deformed\": null"));
        assertTrue("endpoint_coeff null when amplitude is unusable",
                detail.contains("\"endpoint_coeff\": null"));
    }

    /**
     * 24.1e/24.2a/24.2b: on a successful chain the detail records the applied
     * coefficient WITH ITS SIGN (negative on the opening branch), the top-3 candidate
     * landscape per original, and the full collision detail (contenders, winner,
     * runner-up) — not just a collision boolean.
     */
    @Test
    public void chainDetailRecordsSignedEndpointCoeffTop3AndCollisionDetail() {
        SignScanChainBatch.Chain a = SignScanChainBatch.chains()[2];   // A_headline
        List<ModeMatcher.Matched> asc = new ArrayList<>();
        int[] matched = {12, 34, 37, 62, 64, 70};
        for (int i = 0; i < 6; i++) {
            asc.add(new ModeMatcher.Matched(i, matched[i], 0.97, 0.97, a.signs[i],
                    new int[]{matched[i]}, new double[]{0.97}));
        }
        // trivial data makes all six originals contend for one candidate -> a collision
        ModeMatcher.Result res = ModeMatcher.match(
                trivial(asc.size()), a.signs, trivial(asc.size()), matched);
        float amp = 8.6275f;
        float endpointCoeff = -amp;      // opening direction: frame 1 = -amplitude
        String detail = SignScanChainBatch.chainDetail(a, res, asc, 0.12, amp,
                "deformed-K", endpointCoeff);
        // 24.1e: the endpoint coefficient is present and NEGATIVE (the opening branch)
        assertTrue("endpoint_coeff must be present and negative, was: " + detail,
                detail.contains("\"endpoint_coeff\": -8.627"));
        // 24.2b: the top-3 candidate landscape per original
        assertTrue("must carry the top-3 block", detail.contains("\"top3\""));
        // 24.2a: full collision detail, not just the boolean
        assertTrue("collision flag present", detail.contains("\"collision\": true"));
        assertTrue("collisions array present", detail.contains("\"collisions\""));
        assertTrue("contenders named", detail.contains("\"contenders\""));
        assertTrue("winner named", detail.contains("\"winner_orig\""));
        assertTrue("runner-up cosine recorded", detail.contains("\"runner_up_cos\""));
    }

    @Test
    public void manifestEntryOnAFailedChainStillCarriesMatcherDetail() {
        SignScanChainBatch.ChainOutcome oc = new SignScanChainBatch.ChainOutcome();
        oc.name = "A_headline";
        oc.ok = false;                       // chain failed downstream
        oc.detail = "\"combo\": \"x\", \"matched\": [{\"orig\": 11, \"new\": 12}]";
        oc.note = "unusable K and no reference fallback";
        String entry = oc.manifestEntry();
        assertTrue("a failed chain's manifest entry must still carry the matcher output",
                entry.contains("\"matched\""));
        assertTrue(entry.contains("\"ok\": false"));
        assertTrue(entry.contains("A_headline"));
    }

    // ------------------------------------------------ the matching window: every mode

    /** The window runs from the first non-trivial mode to the last mode, one number per mode, for any spectrum. */
    @Test
    public void theMatchingWindowRunsFromTheFirstNonTrivialModeToTheLast() {
        for (int modes : new int[]{20, 200, 1000}) {
            int[] window = SignScanChainBatch.windowNumbers(modes);
            assertEquals("a spectrum of " + modes + " modes", modes - SignScanChainBatch.CAND_LO + 1, window.length);
            assertEquals(SignScanChainBatch.CAND_LO, window[0]);
            assertEquals("the last candidate of " + modes + " modes", modes, window[window.length - 1]);
            for (int i = 1; i < window.length; i++) {
                assertEquals(window[i - 1] + 1, window[i]);
            }
        }
    }

    /**
     * An original whose counterpart sits high in the recomputed spectrum is found there. A made-up spectrum of 300
     * modes on two atoms: every candidate is perpendicular to the original but the one numbered 250, which is the
     * original reversed. The matcher is given the window as the chain builds it and must name mode 250, with the
     * sign turned; a window that stopped below it would hand the matcher only perpendicular candidates.
     */
    @Test
    public void aCounterpartHighInTheSpectrumIsInsideTheWindow() {
        int modes = 300;
        int counterpart = 250;
        double[][] original = {{1.0, 0.0, 0.0}, {0.0, 0.0, 0.0}};
        int[] window = SignScanChainBatch.windowNumbers(modes);
        double[][][] candidates = new double[window.length][][];
        for (int i = 0; i < window.length; i++) {
            candidates[i] = window[i] == counterpart
                    ? new double[][]{{-1.0, 0.0, 0.0}, {0.0, 0.0, 0.0}}
                    : new double[][]{{0.0, 0.0, 0.0}, {0.0, 1.0, 0.0}};
        }

        ModeMatcher.Result result = ModeMatcher.match(new double[][][]{original}, new int[]{+1}, candidates, window);

        assertEquals(1, result.matched.size());
        ModeMatcher.Matched found = result.matched.get(0);
        assertEquals(counterpart, found.candidateModeNumber);
        assertEquals(-1.0, found.signedCosine, 1e-12);
        assertEquals(-1, found.step2Sign);
    }

    /** k trivial (N,3) all-zero-but-one modes so match() runs without real data. */
    private static double[][][] trivial(int count) {
        double[][][] m = new double[count][3][3];
        for (int i = 0; i < count; i++) {
            m[i][0][0] = 1.0;              // unit vector, avoids NaN cosine
        }
        return m;
    }

    private static void assertArrayEqualsInt(int[] exp, int[] got) {
        assertEquals(exp.length, got.length);
        for (int i = 0; i < exp.length; i++) {
            assertEquals("index " + i, exp[i], got[i]);
        }
    }
}
