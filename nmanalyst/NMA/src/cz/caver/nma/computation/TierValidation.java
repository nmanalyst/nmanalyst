package cz.caver.nma.computation;

import cz.caver.nma.model.NMA;

import java.util.*;

/**
 * Utilities for validating Tier 1 vs Tier 2 rankings and computing
 * correlations.
 *
 * <p>
 * The correlation is a <i>tie-corrected</i> Spearman coefficient: ranks are
 * assigned with tie averaging and the coefficient is the Pearson correlation of
 * the rank vectors. This is equivalent to {@code 1 - 6*sum(d^2)/(n*(n^2-1))}
 * when no values are tied, but unbiased when ties are present - which they
 * routinely are here, since clusters of weakly-overlapping modes share values
 * near zero.</p>
 *
 * <p>
 * Two comparison entry points are provided:</p>
 * <ul>
 * <li>{@link #compare} - plain Spearman over <i>all</i> supplied modes. Kept
 * for backward compatibility and diagnostics.</li>
 * <li>{@link #compareTopK} - the decision metric. Restricts the comparison to
 * the signal-carrying modes (top-k by Tier 1 |overlap|, above a relative floor,
 * clamped to a stable range) and uses a <i>weighted</i> Spearman so that
 * agreement on the modes a user will act on dominates the score. This avoids
 * the dilution where a long tail of nearly-tied, near-zero overlaps drags the
 * correlation toward zero regardless of whether the important modes agree.</li>
 * </ul>
 */
public class TierValidation {

    /**
     * Result of tier comparison.
     */
    public static class ValidationResult {

        /**
         * (Weighted) Spearman correlation coefficient (-1 to 1), or NaN if
         * undefined.
         */
        public final double spearmanCorrelation;

        /**
         * Number of modes the correlation was computed over.
         */
        public final int modesCompared;

        /**
         * Whether Tier 1 ranking is considered reliable.
         */
        public final boolean tier1Reliable;

        /**
         * Threshold used for reliability determination.
         */
        public final double reliabilityThreshold;

        /**
         * Modes whose ranking changed significantly within the compared set.
         */
        public final List<NMA> rankChangedModes;

        /**
         * Human-readable summary.
         */
        public final String summary;

        public ValidationResult(double correlation, int modesCompared, boolean reliable,
                double threshold, List<NMA> rankChanged, String summary) {
            this.spearmanCorrelation = correlation;
            this.modesCompared = modesCompared;
            this.tier1Reliable = reliable;
            this.reliabilityThreshold = threshold;
            this.rankChangedModes = rankChanged;
            this.summary = summary;
        }
    }

    /**
     * Default correlation threshold for considering Tier 1 reliable.
     */
    public static final double DEFAULT_RELIABILITY_THRESHOLD = 0.85;

    /**
     * Minimum number of modes to validate on (keeps the correlation stable on
     * peaked tunnels).
     */
    public static final int DEFAULT_MIN_VALIDATION_MODES = 10;

    /**
     * Maximum number of modes to validate on (keeps the noise tail from
     * diluting on flat tunnels).
     */
    public static final int DEFAULT_MAX_VALIDATION_MODES = 40;

    /**
     * Signal floor: include modes whose |Tier 1 overlap| is at least this
     * fraction of the maximum.
     */
    public static final double DEFAULT_SIGNAL_FLOOR_FRACTION = 0.10;

    // ==================== Top-k weighted comparison (decision metric) ====================
    /**
     * Compares Tier 1 and Tier 2 rankings on the signal-carrying modes, using a
     * signal-weighted tie-corrected Spearman correlation. This is the metric
     * the Automatic-mode reliability decision should use.
     *
     * @param tier1Scores Tier 1 overlap scores (signed; magnitudes are used)
     * @param tier2Scores Tier 2 overlap scores (signed; magnitudes are used)
     * @param reliabilityThreshold Correlation threshold for considering Tier 1
     * reliable
     * @param minK Minimum number of modes to validate on
     * @param maxK Maximum number of modes to validate on
     * @param signalFloorFraction Keep modes with |Tier1| >= this fraction of
     * the max |Tier1|
     * @return ValidationResult with the weighted correlation and metadata
     */
    public static ValidationResult compareTopK(
            Map<NMA, Double> tier1Scores,
            Map<NMA, Double> tier2Scores,
            double reliabilityThreshold,
            int minK,
            int maxK,
            double signalFloorFraction) {

        // Common modes between the tiers.
        Set<NMA> commonSet = new HashSet<>(tier1Scores.keySet());
        commonSet.retainAll(tier2Scores.keySet());
        List<NMA> common = new ArrayList<>(commonSet);
        int available = common.size();

        if (available < 3) {
            return new ValidationResult(
                    Double.NaN, available, false, reliabilityThreshold,
                    Collections.emptyList(),
                    "Insufficient modes for comparison (need >=3, have " + available + ")");
        }

        // Sort common modes by descending |Tier 1 overlap| (Tier 1 is what we are validating); equal scores by
        // ascending mode number, so a tie at the cut gives one result in every session (T40)
        common.sort((a, b) -> {
            int byScore = Double.compare(Math.abs(tier1Scores.get(b)), Math.abs(tier1Scores.get(a)));
            return byScore != 0 ? byScore : Integer.compare(a.getNumber(), b.getNumber());
        });

        double maxAbsTier1 = Math.abs(tier1Scores.get(common.get(0)));

        // Determine k from the signal floor, then clamp to [minK, maxK] and availability.
        int kFloor;
        if (maxAbsTier1 < 1e-12) {
            // No Tier 1 signal at all - validate on everything (will almost certainly be unreliable).
            kFloor = available;
        } else {
            double floor = signalFloorFraction * maxAbsTier1;
            int count = 0;
            for (NMA m : common) {
                if (Math.abs(tier1Scores.get(m)) >= floor) {
                    count++;
                } else {
                    break; // sorted descending: once below the floor, all the rest are too
                }
            }
            kFloor = count;
        }

        int k = Math.max(minK, Math.min(maxK, kFloor));
        k = Math.min(k, available);
        if (k < 3) {
            k = Math.min(3, available);
        }

        List<NMA> topK = common.subList(0, k);

        // Build magnitude arrays and weights (weight by Tier 1 signal magnitude).
        double[] s1 = new double[k];
        double[] s2 = new double[k];
        double[] w = new double[k];
        for (int i = 0; i < k; i++) {
            NMA m = topK.get(i);
            s1[i] = Math.abs(tier1Scores.get(m));
            s2[i] = Math.abs(tier2Scores.get(m));
            w[i] = s1[i];
        }

        double[] r1 = computeRanks(s1);
        double[] r2 = computeRanks(s2);
        double weightedRho = weightedPearson(r1, r2, w);

        // Full-set unweighted rho, reported for transparency (shows what the dilution was costing).
        double[] fullS1 = new double[available];
        double[] fullS2 = new double[available];
        for (int i = 0; i < available; i++) {
            NMA m = common.get(i);
            fullS1[i] = Math.abs(tier1Scores.get(m));
            fullS2[i] = Math.abs(tier2Scores.get(m));
        }
        double fullRho = spearmanCorrelation(computeRanks(fullS1), computeRanks(fullS2));

        // Significant rank changes within the validated (top-k) set.
        List<NMA> rankChanged = new ArrayList<>();
        int significantChange = Math.max(3, k / 5);
        for (int i = 0; i < k; i++) {
            if (Math.abs(r1[i] - r2[i]) >= significantChange) {
                rankChanged.add(topK.get(i));
            }
        }

        boolean reliable = !Double.isNaN(weightedRho) && weightedRho >= reliabilityThreshold;

        String summary;
        if (Double.isNaN(weightedRho)) {
            summary = String.format(
                    "Tier correlation undefined on top-%d signal modes (insufficient rank variance); "
                    + "treating Tier 1 as unreliable. [full-set rho=%.3f over %d modes]",
                    k, fullRho, available);
        } else if (reliable) {
            summary = String.format(
                    "Tier 1 ranking reliable on signal modes (weighted rho=%.3f >= %.2f; k=%d of %d, "
                    + "floor=%.0f%%). [full-set rho=%.3f]",
                    weightedRho, reliabilityThreshold, k, available, signalFloorFraction * 100, fullRho);
        } else {
            summary = String.format(
                    "Tier 1 unreliable on signal modes (weighted rho=%.3f < %.2f; k=%d of %d, "
                    + "%d of top-%d changed rank). [full-set rho=%.3f]",
                    weightedRho, reliabilityThreshold, k, available, rankChanged.size(), k, fullRho);
        }

        return new ValidationResult(weightedRho, k, reliable, reliabilityThreshold, rankChanged, summary);
    }

    /**
     * Convenience overload using the default range and floor.
     */
    public static ValidationResult compareTopK(
            Map<NMA, Double> tier1Scores,
            Map<NMA, Double> tier2Scores,
            double reliabilityThreshold) {
        return compareTopK(tier1Scores, tier2Scores, reliabilityThreshold,
                DEFAULT_MIN_VALIDATION_MODES, DEFAULT_MAX_VALIDATION_MODES, DEFAULT_SIGNAL_FLOOR_FRACTION);
    }

    // ==================== Plain comparison (backward compatible / diagnostic) ====================
    /**
     * Compares Tier 1 and Tier 2 rankings using a tie-corrected Spearman
     * correlation over ALL supplied modes. Kept for diagnostics; the decision
     * path should use {@link #compareTopK}.
     */
    public static ValidationResult compare(
            Map<NMA, Double> tier1Scores,
            Map<NMA, Double> tier2Scores,
            double reliabilityThreshold) {

        Set<NMA> commonModes = new HashSet<>(tier1Scores.keySet());
        commonModes.retainAll(tier2Scores.keySet());

        if (commonModes.size() < 3) {
            return new ValidationResult(
                    Double.NaN, commonModes.size(), false, reliabilityThreshold,
                    Collections.emptyList(),
                    "Insufficient modes for comparison (need >=3, have " + commonModes.size() + ")");
        }

        List<NMA> modeList = new ArrayList<>(commonModes);
        double[] scores1 = new double[modeList.size()];
        double[] scores2 = new double[modeList.size()];

        for (int i = 0; i < modeList.size(); i++) {
            NMA mode = modeList.get(i);
            scores1[i] = Math.abs(tier1Scores.get(mode));
            scores2[i] = Math.abs(tier2Scores.get(mode));
        }

        double[] ranks1 = computeRanks(scores1);
        double[] ranks2 = computeRanks(scores2);
        double correlation = spearmanCorrelation(ranks1, ranks2);

        List<NMA> rankChanged = new ArrayList<>();
        int n = modeList.size();
        int significantChange = Math.max(3, n / 5);
        for (int i = 0; i < n; i++) {
            if (Math.abs(ranks1[i] - ranks2[i]) >= significantChange) {
                rankChanged.add(modeList.get(i));
            }
        }

        boolean reliable = !Double.isNaN(correlation) && correlation >= reliabilityThreshold;

        String summary;
        if (Double.isNaN(correlation)) {
            summary = String.format("Tier correlation undefined (insufficient rank variance among "
                    + "%d compared modes); treating Tier 1 as unreliable.", n);
        } else if (reliable) {
            summary = String.format("Tier 1 ranking is reliable (rho=%.3f, threshold=%.2f). "
                    + "%d modes compared.", correlation, reliabilityThreshold, n);
        } else {
            summary = String.format("Significant rotational effects detected (rho=%.3f < %.2f). "
                    + "%d modes compared, %d with significant rank changes. "
                    + "Consider using Tier 2 results.",
                    correlation, reliabilityThreshold, n, rankChanged.size());
        }

        return new ValidationResult(correlation, n, reliable, reliabilityThreshold,
                rankChanged, summary);
    }

    /**
     * Convenience method with default threshold.
     */
    public static ValidationResult compare(Map<NMA, Double> tier1Scores, Map<NMA, Double> tier2Scores) {
        return compare(tier1Scores, tier2Scores, DEFAULT_RELIABILITY_THRESHOLD);
    }

    // ==================== Rank / correlation helpers ====================
    /**
     * Computes fractional (tie-averaged) ranks for an array of values. Highest
     * value gets rank 1; tied values share the average of the ranks they span.
     *
     * <p>
     * Example: values [9, 5, 5, 2] -> ranks [1, 2.5, 2.5, 4].</p>
     */
    private static double[] computeRanks(double[] values) {
        int n = values.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }

        // Sort indices by descending value
        Arrays.sort(order, (a, b) -> Double.compare(values[b], values[a]));

        double[] ranks = new double[n];
        int i = 0;
        while (i < n) {
            int j = i;
            while (j + 1 < n && values[order[j + 1]] == values[order[i]]) {
                j++;
            }
            double avgRank = ((i + 1) + (j + 1)) / 2.0;
            for (int k = i; k <= j; k++) {
                ranks[order[k]] = avgRank;
            }
            i = j + 1;
        }

        return ranks;
    }

    /**
     * Tie-corrected Spearman correlation: Pearson correlation of the
     * (tie-averaged) rank vectors.
     *
     * @return rho in [-1, 1], or {@link Double#NaN} if either ranking has no
     * variance.
     */
    private static double spearmanCorrelation(double[] ranks1, double[] ranks2) {
        int n = ranks1.length;
        if (n < 2) {
            return Double.NaN;
        }

        double mean1 = 0, mean2 = 0;
        for (int i = 0; i < n; i++) {
            mean1 += ranks1[i];
            mean2 += ranks2[i];
        }
        mean1 /= n;
        mean2 /= n;

        double cov = 0, var1 = 0, var2 = 0;
        for (int i = 0; i < n; i++) {
            double d1 = ranks1[i] - mean1;
            double d2 = ranks2[i] - mean2;
            cov += d1 * d2;
            var1 += d1 * d1;
            var2 += d2 * d2;
        }

        if (var1 < 1e-12 || var2 < 1e-12) {
            return Double.NaN;
        }

        return cov / Math.sqrt(var1 * var2);
    }

    /**
     * Weighted Pearson correlation of two rank vectors. Combined with
     * tie-averaged ranks this yields a weighted tie-corrected Spearman
     * coefficient. Weights emphasise the modes that carry the most Tier 1
     * signal, so agreement on the modes a user will act on dominates.
     *
     * @return rho_w in [-1, 1], or {@link Double#NaN} if variance is
     * degenerate.
     */
    private static double weightedPearson(double[] x, double[] y, double[] w) {
        int n = x.length;
        if (n < 2) {
            return Double.NaN;
        }

        double sumW = 0;
        for (double wi : w) {
            sumW += wi;
        }
        if (sumW < 1e-12) {
            // No usable weights - fall back to the unweighted coefficient.
            return spearmanCorrelation(x, y);
        }

        double mx = 0, my = 0;
        for (int i = 0; i < n; i++) {
            mx += w[i] * x[i];
            my += w[i] * y[i];
        }
        mx /= sumW;
        my /= sumW;

        double cov = 0, vx = 0, vy = 0;
        for (int i = 0; i < n; i++) {
            double dx = x[i] - mx;
            double dy = y[i] - my;
            cov += w[i] * dx * dy;
            vx += w[i] * dx * dx;
            vy += w[i] * dy * dy;
        }

        if (vx < 1e-12 || vy < 1e-12) {
            return Double.NaN;
        }

        return cov / Math.sqrt(vx * vy);
    }
}
