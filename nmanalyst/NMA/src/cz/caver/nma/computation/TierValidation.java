package cz.caver.nma.computation;

import cz.caver.nma.model.NMA;

import java.util.*;

/**
 * Utilities for validating Tier 1 vs Tier 2 rankings and computing correlations.
 */
public class TierValidation {

    /**
     * Result of tier comparison.
     */
    public static class ValidationResult {
        /** Spearman rank correlation coefficient (-1 to 1). */
        public final double spearmanCorrelation;
        
        /** Number of modes compared. */
        public final int modesCompared;
        
        /** Whether Tier 1 ranking is considered reliable. */
        public final boolean tier1Reliable;
        
        /** Threshold used for reliability determination. */
        public final double reliabilityThreshold;
        
        /** Modes whose ranking changed significantly. */
        public final List<NMA> rankChangedModes;
        
        /** Human-readable summary. */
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

    /** Default correlation threshold for considering Tier 1 reliable. */
    public static final double DEFAULT_RELIABILITY_THRESHOLD = 0.85;

    /**
     * Compares Tier 1 and Tier 2 rankings using Spearman correlation.
     *
     * @param tier1Scores Tier 1 overlap scores for compared modes
     * @param tier2Scores Tier 2 overlap scores for compared modes
     * @param reliabilityThreshold Correlation threshold for considering Tier 1 reliable
     * @return ValidationResult with comparison metrics
     */
    public static ValidationResult compare(
            Map<NMA, Double> tier1Scores,
            Map<NMA, Double> tier2Scores,
            double reliabilityThreshold) {

        // Find common modes
        Set<NMA> commonModes = new HashSet<>(tier1Scores.keySet());
        commonModes.retainAll(tier2Scores.keySet());

        if (commonModes.size() < 3) {
            return new ValidationResult(
                    Double.NaN, commonModes.size(), false, reliabilityThreshold,
                    Collections.emptyList(), "Insufficient modes for comparison");
        }

        // Extract scores for common modes
        List<NMA> modeList = new ArrayList<>(commonModes);
        double[] scores1 = new double[modeList.size()];
        double[] scores2 = new double[modeList.size()];

        for (int i = 0; i < modeList.size(); i++) {
            NMA mode = modeList.get(i);
            scores1[i] = Math.abs(tier1Scores.get(mode));
            scores2[i] = Math.abs(tier2Scores.get(mode));
        }

        // Compute ranks
        int[] ranks1 = computeRanks(scores1);
        int[] ranks2 = computeRanks(scores2);

        // Compute Spearman correlation
        double correlation = spearmanCorrelation(ranks1, ranks2);

        // Find modes with significant rank changes
        List<NMA> rankChanged = new ArrayList<>();
        int n = modeList.size();
        int significantChange = Math.max(3, n / 5);  // Top/bottom 20% or at least 3 positions

        for (int i = 0; i < n; i++) {
            if (Math.abs(ranks1[i] - ranks2[i]) >= significantChange) {
                rankChanged.add(modeList.get(i));
            }
        }

        boolean reliable = correlation >= reliabilityThreshold;

        String summary;
        if (reliable) {
            summary = String.format("Tier 1 ranking is reliable (ρ=%.3f, threshold=%.2f). " +
                    "%d modes compared.", correlation, reliabilityThreshold, n);
        } else {
            summary = String.format("Significant rotational effects detected (ρ=%.3f < %.2f). " +
                    "%d modes compared, %d with significant rank changes. " +
                    "Consider using Tier 2 results.",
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

    /**
     * Computes ranks for an array of values.
     * Highest value gets rank 1.
     */
    private static int[] computeRanks(double[] values) {
        int n = values.length;
        Integer[] indices = new Integer[n];
        for (int i = 0; i < n; i++) {
            indices[i] = i;
        }

        // Sort indices by descending value
        Arrays.sort(indices, (a, b) -> Double.compare(values[b], values[a]));

        // Assign ranks
        int[] ranks = new int[n];
        for (int rank = 0; rank < n; rank++) {
            ranks[indices[rank]] = rank + 1;
        }

        return ranks;
    }

    /**
     * Computes Spearman rank correlation coefficient.
     */
    private static double spearmanCorrelation(int[] ranks1, int[] ranks2) {
        int n = ranks1.length;
        if (n < 2) return 0;

        // Spearman: ρ = 1 - (6 * Σd²) / (n * (n² - 1))
        long sumDiffSq = 0;
        for (int i = 0; i < n; i++) {
            int d = ranks1[i] - ranks2[i];
            sumDiffSq += (long) d * d;
        }

        return 1.0 - (6.0 * sumDiffSq) / (n * ((long) n * n - 1));
    }
}