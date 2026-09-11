package cz.caver.nma.batch;

import java.util.ArrayList;
import java.util.List;

/**
 * Matches recomputed normal modes to the originals by displacement-field overlap,
 * for the C4 iterated-path probe. Pure arithmetic on aligned Calpha vector sets;
 * the NMA-to-array alignment lives in the caller ({@link SignScanChainBatch}).
 *
 * <p><b>WHY THIS EXISTS.</b> After recomputing NMA on a deformed structure, mode 11
 * of the new set is not necessarily mode 11 of the old. The probe's second step must
 * continue the SAME physical motion, so the six original modes have to be found among
 * the deformed spectrum, with the right sign, before a sweep can be built. This
 * reproduces {@code SignScanBatch.modeOverlapMatrix}'s arithmetic — the unnormalised
 * signed dot over the Calpha set — and adds the normalised cosine for the assignment
 * decision. It does NOT call or modify {@code modeOverlapMatrix} or any chart/estimator
 * surface.</p>
 *
 * <p><b>SIGN.</b> Eigenvector sign is arbitrary. A negative diagonal cosine means the
 * recomputed mode is the original flipped; continuing the same motion then requires the
 * opposite sign. {@link #match} carries this: the step-2 sign is the original
 * combination's sign for that mode multiplied by the sign of the cosine.</p>
 *
 * <p><b>COLLISIONS.</b> If two originals have their best match on the same recomputed
 * mode, that mixing IS path dependence in mode space, so it is reported, not silently
 * resolved. Assignment is greedy on |cosine| (largest first), which anchors the
 * confident matches; the unconstrained per-row argmax is checked separately to detect
 * and report collisions.</p>
 *
 * @author pierreb
 */
public final class ModeMatcher {

    private ModeMatcher() {
    }

    /** One matched original: which recomputed mode, the signed cosine, the step-2 sign. */
    public static final class Matched {

        /** Index into the candidate array passed to {@link #match}. */
        public final int candidateIndex;
        /** The recomputed mode's own number (1-based display), for the caller. */
        public final int candidateModeNumber;
        public final double signedCosine;
        public final double dot;
        /** original combination sign for this mode (+1/-1). */
        public final int originalSign;
        /** sign to apply at step two = originalSign * sign(cosine). */
        public final int step2Sign;

        /** Top-3 candidate mode numbers for this original, by |cosine| descending. */
        public final int[] topModeNumbers;
        /** Signed cosines parallel to {@link #topModeNumbers}. */
        public final double[] topCosines;

        Matched(int ci, int cnum, double cos, double dot, int origSign,
                int[] topModeNumbers, double[] topCosines) {
            this.candidateIndex = ci;
            this.candidateModeNumber = cnum;
            this.signedCosine = cos;
            this.dot = dot;
            this.originalSign = origSign;
            this.step2Sign = origSign * (cos >= 0 ? 1 : -1);
            this.topModeNumbers = topModeNumbers;
            this.topCosines = topCosines;
        }
    }

    /**
     * A collision: two or more originals whose unconstrained best match is the same
     * recomputed mode. Records who contended, the winner greedy chose, and the
     * runner-up, so the assignment landscape is recoverable, not just its outcome.
     */
    public static final class Collision {

        public final int candidateModeNumber;
        /** Original ROW indices that contended (0-based into the ref set). */
        public final int[] contenderRows;
        /** Signed cosines of each contender to the contested candidate. */
        public final double[] contenderCosines;
        /** The contender greedy assigned the contested mode to. */
        public final int winnerRow;
        public final double winnerCosine;
        /** Best |cosine| among the losing contenders to this same candidate. */
        public final double runnerUpCosine;

        Collision(int candidateModeNumber, int[] contenderRows, double[] contenderCosines,
                int winnerRow, double winnerCosine, double runnerUpCosine) {
            this.candidateModeNumber = candidateModeNumber;
            this.contenderRows = contenderRows;
            this.contenderCosines = contenderCosines;
            this.winnerRow = winnerRow;
            this.winnerCosine = winnerCosine;
            this.runnerUpCosine = runnerUpCosine;
        }
    }

    /** The full assignment plus any collisions and the weakest diagonal seen. */
    public static final class Result {

        public final List<Matched> matched;
        /** Full detail for each recomputed mode wanted by more than one original. */
        public final List<Collision> collisions;
        public final double minAbsCosine;
        public final double maxOffTargetAbsCosine;

        Result(List<Matched> matched, List<Collision> collisions,
                double minAbsCosine, double maxOff) {
            this.matched = matched;
            this.collisions = collisions;
            this.minAbsCosine = minAbsCosine;
            this.maxOffTargetAbsCosine = maxOff;
        }

        public boolean hasCollision() {
            return !collisions.isEmpty();
        }
    }

    /**
     * Unnormalised signed dot (the {@code modeOverlapMatrix} arithmetic) and the
     * normalised cosine, over an aligned Calpha set.
     *
     * @param vi mode i as an (N,3) array, residue-aligned with vj
     * @param vj mode j as an (N,3) array
     * @return {dot, cosine}; cosine is NaN if either norm is zero
     */
    public static double[] overlapPair(double[][] vi, double[][] vj) {
        double dot = 0, ni = 0, nj = 0;
        for (int a = 0; a < vi.length; a++) {
            double xi = vi[a][0], yi = vi[a][1], zi = vi[a][2];
            double xj = vj[a][0], yj = vj[a][1], zj = vj[a][2];
            dot += xi * xj + yi * yj + zi * zj;
            ni += xi * xi + yi * yi + zi * zi;
            nj += xj * xj + yj * yj + zj * zj;
        }
        double cos = (ni > 0 && nj > 0) ? dot / (Math.sqrt(ni) * Math.sqrt(nj)) : Double.NaN;
        return new double[]{dot, cos};
    }

    /**
     * Self-overlap identity check on a set of modes — the calibration the chain runs
     * before trusting the matcher. Every mode must be orthonormal to the others.
     *
     * @param modes each element an (N,3) residue-aligned vector set
     * @param diagTol max allowed |diagonal dot - 1|
     * @param offTol max allowed |off-diagonal cosine|
     * @return true when the set is orthonormal within tolerance
     */
    public static boolean isOrthonormal(double[][][] modes, double diagTol, double offTol) {
        for (int i = 0; i < modes.length; i++) {
            for (int j = i; j < modes.length; j++) {
                double[] o = overlapPair(modes[i], modes[j]);
                if (i == j) {
                    if (Math.abs(o[0] - 1.0) > diagTol) {
                        return false;
                    }
                } else if (Math.abs(o[1]) > offTol) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Match each original mode to a recomputed one from a candidate window.
     *
     * @param refModes the k originals, each (N,3), residue-aligned to the candidates
     * @param origSigns the original combination's sign per original mode (+1/-1)
     * @param candModes the W candidates, each (N,3)
     * @param candNumbers the candidates' own 1-based mode numbers, parallel to candModes
     * @return the assignment, greedy on |cosine|, with collisions reported
     */
    public static Result match(double[][][] refModes, int[] origSigns,
            double[][][] candModes, int[] candNumbers) {
        int k = refModes.length, w = candModes.length;
        double[][] cos = new double[k][w];
        double[][] dot = new double[k][w];
        for (int i = 0; i < k; i++) {
            for (int c = 0; c < w; c++) {
                double[] o = overlapPair(refModes[i], candModes[c]);
                dot[i][c] = o[0];
                cos[i][c] = o[1];
            }
        }
        // unconstrained per-row argmax, to detect collisions
        int[] rawBest = new int[k];
        for (int i = 0; i < k; i++) {
            int b = 0;
            for (int c = 1; c < w; c++) {
                if (Math.abs(cos[i][c]) > Math.abs(cos[i][b])) {
                    b = c;
                }
            }
            rawBest[i] = b;
        }
        // greedy assignment on |cosine|
        boolean[] usedRow = new boolean[k], usedCol = new boolean[w];
        Integer[] pick = new Integer[k];
        for (int step = 0; step < k; step++) {
            int bi = -1, bc = -1;
            double best = -1;
            for (int i = 0; i < k; i++) {
                if (usedRow[i]) {
                    continue;
                }
                for (int c = 0; c < w; c++) {
                    if (usedCol[c]) {
                        continue;
                    }
                    if (Math.abs(cos[i][c]) > best) {
                        best = Math.abs(cos[i][c]);
                        bi = i;
                        bc = c;
                    }
                }
            }
            usedRow[bi] = true;
            usedCol[bc] = true;
            pick[bi] = bc;
        }
        // collisions, WITH detail: contenders, greedy winner, runner-up. Built after
        // the greedy pass so the winner is known.
        List<Collision> collisions = new ArrayList<>();
        for (int c = 0; c < w; c++) {
            List<Integer> rows = new ArrayList<>();
            for (int i = 0; i < k; i++) {
                if (rawBest[i] == c) {
                    rows.add(i);
                }
            }
            if (rows.size() <= 1) {
                continue;
            }
            int[] cr = new int[rows.size()];
            double[] cc = new double[rows.size()];
            int winner = -1;
            double winnerCos = 0, runnerUp = 0;
            for (int t = 0; t < rows.size(); t++) {
                int row = rows.get(t);
                cr[t] = row;
                cc[t] = cos[row][c];
                if (pick[row] == c) {
                    winner = row;
                    winnerCos = cos[row][c];
                }
            }
            for (int t = 0; t < rows.size(); t++) {
                if (rows.get(t) != winner) {
                    runnerUp = Math.max(runnerUp, Math.abs(cos[rows.get(t)][c]));
                }
            }
            collisions.add(new Collision(candNumbers[c], cr, cc, winner, winnerCos, runnerUp));
        }
        // matched, with the top-3 candidate landscape per original
        List<Matched> matched = new ArrayList<>(k);
        double minAbs = Double.POSITIVE_INFINITY, maxOff = 0;
        for (int i = 0; i < k; i++) {
            int c = pick[i];
            Integer[] byAbs = new Integer[w];
            for (int cc = 0; cc < w; cc++) {
                byAbs[cc] = cc;
            }
            final int row = i;
            java.util.Arrays.sort(byAbs, (a, b)
                    -> Double.compare(Math.abs(cos[row][b]), Math.abs(cos[row][a])));
            int top = Math.min(3, w);
            int[] topNums = new int[top];
            double[] topCos = new double[top];
            for (int t = 0; t < top; t++) {
                topNums[t] = candNumbers[byAbs[t]];
                topCos[t] = cos[row][byAbs[t]];
            }
            matched.add(new Matched(c, candNumbers[c], cos[i][c], dot[i][c], origSigns[i],
                    topNums, topCos));
            minAbs = Math.min(minAbs, Math.abs(cos[i][c]));
            for (int cc = 0; cc < w; cc++) {
                if (cc != c) {
                    maxOff = Math.max(maxOff, Math.abs(cos[i][cc]));
                }
            }
        }
        return new Result(matched, collisions, minAbs, maxOff);
    }
}
