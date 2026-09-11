package cz.caver.nma.batch;

import java.util.Random;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Calibration of the mode matcher on known-answer cases.
 *
 * <p><b>WHY SYNTHETIC ORTHONORMAL DATA.</b> The round-20 calibration ran the same
 * arithmetic on the real reference {@code _nma.dat} and returned the identity for
 * modes 11,33,36,61,63,69 (diagonal 1.0, off-diagonal < 1e-6) — that offline result
 * stands. Committing the 14 MB production mode file as a test fixture is not
 * warranted, so the in-tree test proves the matcher LOGIC on a random orthonormal
 * basis with a known answer: self-overlap is the identity, a flipped-and-reordered
 * subset is recovered exactly with the right signs, and a deliberate collision is
 * detected rather than hidden. The chain itself re-runs the identity calibration at
 * runtime on the active structure's real modes and refuses to run if it fails, so
 * the real-data check is not lost.</p>
 *
 * @author pierreb
 */
public class ModeMatcherTest {

    /** A random orthonormal set of `count` modes over `n` residues (3n DOF). */
    private static double[][][] orthonormalModes(int count, int n, long seed) {
        Random r = new Random(seed);
        int dof = 3 * n;
        double[][] v = new double[count][dof];
        for (int i = 0; i < count; i++) {
            for (int d = 0; d < dof; d++) {
                v[i][d] = r.nextGaussian();
            }
            // Gram-Schmidt against the previous, then normalise
            for (int j = 0; j < i; j++) {
                double proj = 0;
                for (int d = 0; d < dof; d++) {
                    proj += v[i][d] * v[j][d];
                }
                for (int d = 0; d < dof; d++) {
                    v[i][d] -= proj * v[j][d];
                }
            }
            double nrm = 0;
            for (int d = 0; d < dof; d++) {
                nrm += v[i][d] * v[i][d];
            }
            nrm = Math.sqrt(nrm);
            for (int d = 0; d < dof; d++) {
                v[i][d] /= nrm;
            }
        }
        // reshape to (count, n, 3)
        double[][][] out = new double[count][n][3];
        for (int i = 0; i < count; i++) {
            for (int a = 0; a < n; a++) {
                out[i][a][0] = v[i][3 * a];
                out[i][a][1] = v[i][3 * a + 1];
                out[i][a][2] = v[i][3 * a + 2];
            }
        }
        return out;
    }

    private static double[][] flip(double[][] m) {
        double[][] o = new double[m.length][3];
        for (int a = 0; a < m.length; a++) {
            o[a][0] = -m[a][0];
            o[a][1] = -m[a][1];
            o[a][2] = -m[a][2];
        }
        return o;
    }

    // ----------------------------------------------------------- identity

    /**
     * Self-overlap of an orthonormal set is the identity: diagonal dot 1.0,
     * off-diagonal cosine ~0. This is the calibration stop gate in logic form.
     */
    @Test
    public void selfOverlapIsTheIdentity() {
        double[][][] modes = orthonormalModes(6, 407, 11L);
        assertTrue("an orthonormal set must pass the identity check",
                ModeMatcher.isOrthonormal(modes, 1e-9, 1e-9));
        for (int i = 0; i < 6; i++) {
            double[] diag = ModeMatcher.overlapPair(modes[i], modes[i]);
            assertEquals("diagonal dot must be 1.0", 1.0, diag[0], 1e-9);
            for (int j = i + 1; j < 6; j++) {
                double[] off = ModeMatcher.overlapPair(modes[i], modes[j]);
                assertTrue("off-diagonal cosine must be ~0, was " + off[1],
                        Math.abs(off[1]) < 1e-9);
            }
        }
    }

    /** A non-orthonormal set (a repeated mode) must fail the calibration. */
    @Test
    public void aDegenerateSetFailsCalibration() {
        double[][][] modes = orthonormalModes(6, 407, 11L);
        modes[3] = modes[2];              // duplicate -> off-diagonal cosine 1.0
        assertFalse("a duplicated mode must fail the identity check",
                ModeMatcher.isOrthonormal(modes, 1e-5, 1e-3));
    }

    // ------------------------------------------------- end-to-end recovery

    /**
     * The six originals are hidden in a wide candidate window — reordered, three of
     * them sign-flipped — and must be recovered exactly, with the step-2 sign
     * flipped for the flipped ones. This is the round-20 "recover exactly those six
     * from a wide candidate window" calibration, in logic form.
     */
    @Test
    public void recoversTheSixFromAWideWindowWithSigns() {
        int n = 407;
        double[][][] spectrum = orthonormalModes(40, n, 7L);   // 40-mode "spectrum"
        // originals: spectrum indices 4, 12, 15, 25, 31, 38 (stand-ins for 11..69)
        int[] origIdx = {4, 12, 15, 25, 31, 38};
        int[] origSigns = {+1, +1, +1, -1, +1, +1};            // headline signs
        boolean[] flipInDeformed = {false, true, false, true, false, true};
        double[][][] ref = new double[6][][];
        for (int i = 0; i < 6; i++) {
            ref[i] = spectrum[origIdx[i]];
        }
        // deformed candidate window = the whole spectrum, but the six matching modes
        // are sign-flipped for the marked ones (eigenvector sign is arbitrary)
        double[][][] cand = new double[40][][];
        int[] candNums = new int[40];
        for (int c = 0; c < 40; c++) {
            cand[c] = spectrum[c];
            candNums[c] = c + 7;                                // arbitrary numbering
        }
        for (int i = 0; i < 6; i++) {
            if (flipInDeformed[i]) {
                cand[origIdx[i]] = flip(spectrum[origIdx[i]]);
            }
        }
        ModeMatcher.Result res = ModeMatcher.match(ref, origSigns, cand, candNums);
        assertFalse("clean orthonormal spectrum must not collide", res.hasCollision());
        for (int i = 0; i < 6; i++) {
            ModeMatcher.Matched m = res.matched.get(i);
            assertEquals("original " + i + " must match its own spectrum mode",
                    origIdx[i] + 7, m.candidateModeNumber);
            assertEquals("recovered |cosine| must be 1.0", 1.0, Math.abs(m.signedCosine), 1e-9);
            int expectedSignedCos = flipInDeformed[i] ? -1 : +1;
            assertEquals("cosine sign must reveal the flip",
                    expectedSignedCos, m.signedCosine >= 0 ? 1 : -1);
            int expectedStep2 = origSigns[i] * expectedSignedCos;
            assertEquals("step-2 sign = origSign * sign(cosine)",
                    expectedStep2, m.step2Sign);
        }
        assertTrue("off-target overlap must be ~0 in an orthonormal spectrum",
                res.maxOffTargetAbsCosine < 1e-9);
        assertTrue("every diagonal match must be ~1", res.minAbsCosine > 1 - 1e-9);
    }

    // ------------------------------------------------------------ collision

    /**
     * When two originals genuinely point at the same recomputed mode, the matcher
     * must REPORT the collision, not resolve it silently. Constructed by making two
     * reference modes nearly parallel to one candidate.
     */
    @Test
    public void collisionIsDetectedAndReported() {
        int n = 50;
        double[][][] sp = orthonormalModes(5, n, 3L);
        // two references both closest to candidate 0: ref A = sp[0],
        // ref B = 0.9*sp[0] + 0.1*sp[1] (still closest to sp[0])
        double[][] refA = sp[0];
        double[][] refB = new double[n][3];
        for (int a = 0; a < n; a++) {
            for (int d = 0; d < 3; d++) {
                refB[a][d] = 0.9 * sp[0][a][d] + 0.1 * sp[1][a][d];
            }
        }
        double[][][] ref = {refA, refB};
        int[] signs = {+1, +1};
        double[][][] cand = {sp[0], sp[1], sp[2]};
        int[] nums = {7, 8, 9};
        ModeMatcher.Result res = ModeMatcher.match(ref, signs, cand, nums);
        assertTrue("both references want candidate 0 -> a collision must be reported",
                res.hasCollision());
        assertEquals("the colliding candidate is mode 7", 7,
                res.collisions.get(0).candidateModeNumber);
    }

    // ------------------------------------------------- 24.2a collision detail

    /**
     * A collision must carry its full landscape, not just a boolean: which originals
     * contended, the greedy winner, and the runner-up. Same construction as
     * {@link #collisionIsDetectedAndReported} — refA is a perfect match to candidate 0,
     * refB is 0.9*sp0 + 0.1*sp1 so it also wants candidate 0 but with a lower cosine.
     */
    @Test
    public void collisionDetailNamesContendersWinnerAndRunnerUp() {
        int n = 50;
        double[][][] sp = orthonormalModes(5, n, 3L);
        double[][] refA = sp[0];
        double[][] refB = new double[n][3];
        for (int a = 0; a < n; a++) {
            for (int d = 0; d < 3; d++) {
                refB[a][d] = 0.9 * sp[0][a][d] + 0.1 * sp[1][a][d];
            }
        }
        double[][][] ref = {refA, refB};
        int[] signs = {+1, +1};
        double[][][] cand = {sp[0], sp[1], sp[2]};
        int[] nums = {7, 8, 9};
        ModeMatcher.Result res = ModeMatcher.match(ref, signs, cand, nums);
        assertEquals("exactly one collision, on candidate 7", 1, res.collisions.size());
        ModeMatcher.Collision col = res.collisions.get(0);
        assertEquals("collision candidate is mode 7", 7, col.candidateModeNumber);
        assertEquals("both originals contended", 2, col.contenderRows.length);
        // greedy assigns the perfect match (refA, row 0) the contested mode
        assertEquals("winner is row 0 (the perfect match)", 0, col.winnerRow);
        assertEquals("winner cosine ~1.0", 1.0, col.winnerCosine, 1e-9);
        // runner-up is refB's cosine to candidate 0: 0.9 / sqrt(0.9^2 + 0.1^2)
        assertEquals("runner-up ~0.9939", 0.9 / Math.sqrt(0.82), col.runnerUpCosine, 1e-6);
        assertTrue("runner-up strictly below the winner (a real collision, not a tie)",
                col.runnerUpCosine < Math.abs(col.winnerCosine));
    }

    // -------------------------------------------- 24.2b top-3 candidate landscape

    /**
     * Every matched original must carry its top-3 candidate landscape, sorted by
     * |cosine| descending, with the leader equal to the assigned mode. In an
     * orthonormal spectrum the leader is ~1 and the trailing two are ~0.
     */
    @Test
    public void topThreeCandidatesRecordedPerOriginal() {
        int n = 60;
        double[][][] sp = orthonormalModes(5, n, 5L);
        double[][][] ref = {sp[0], sp[1], sp[2]};
        int[] signs = {+1, +1, +1};
        double[][][] cand = {sp[0], sp[1], sp[2], sp[3], sp[4]};
        int[] nums = {7, 8, 9, 10, 11};
        ModeMatcher.Result res = ModeMatcher.match(ref, signs, cand, nums);
        for (int i = 0; i < 3; i++) {
            ModeMatcher.Matched m = res.matched.get(i);
            assertEquals("top-3 mode numbers recorded", 3, m.topModeNumbers.length);
            assertEquals("cosines parallel to mode numbers", 3, m.topCosines.length);
            assertEquals("leader is the assigned mode",
                    m.candidateModeNumber, m.topModeNumbers[0]);
            assertEquals("leader cosine ~1", 1.0, Math.abs(m.topCosines[0]), 1e-9);
            for (int t = 1; t < 3; t++) {
                assertTrue("|cosine| must be non-increasing",
                        Math.abs(m.topCosines[t]) <= Math.abs(m.topCosines[t - 1]) + 1e-12);
            }
            assertTrue("second-best is orthogonal (~0)", Math.abs(m.topCosines[1]) < 1e-9);
        }
    }
}
