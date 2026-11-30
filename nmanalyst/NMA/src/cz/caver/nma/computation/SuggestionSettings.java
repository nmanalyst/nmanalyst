package cz.caver.nma.computation;

import cz.caver.nma.model.ModeTrajectory;

/**
 * Configuration settings for the mode combination suggestion computation.
 *
 * <p>
 * This immutable class holds all user-configurable parameters for the tiered
 * overlap computation algorithm.</p>
 *
 * <p>
 * Three algorithm modes are supported:</p>
 * <ul>
 * <li>{@link AlgorithmMode#AUTOMATIC} — Smart tiered approach with
 * validation</li>
 * <li>{@link AlgorithmMode#CALPHA_ONLY} — Fast Cα-only computation</li>
 * <li>{@link AlgorithmMode#FULL_SIDECHAIN} — Precise full side-chain
 * computation</li>
 * </ul>
 */
public class SuggestionSettings {

    // ==================== Algorithm Mode ====================
    /**
     * Algorithm mode for the suggestion computation.
     */
    public enum AlgorithmMode {
        /**
         * Automatic tiered approach (recommended). Runs Tier 1 (Cα-only), then
         * Tier 2 (SC refinement) on selected modes, validates correlation, and
         * merges results if needed.
         */
        AUTOMATIC("Automatic (recommended)"),
        /**
         * Cα-only fast computation. Uses only backbone Cα atoms. Fast but
         * approximate. No side-chain refinement, no suspicious detection, no
         * validation.
         */
        CALPHA_ONLY("Cα-only (fast, approximate)"),
        /**
         * Full side-chain computation. Uses all atoms including side chains.
         * Precise but slower. Single-pass computation without tiering.
         */
        FULL_SIDECHAIN("Full side-chain (precise, slower)");

        private final String displayName;

        AlgorithmMode(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    // ==================== Default Values ====================
    public static final int DEFAULT_NEIGHBOR_SPAN = ModeTrajectory.DEFAULT_NEIGHBOR_SPAN; // 2
    private final int neighborSpan;

    public int getNeighborSpan() {
        return neighborSpan;
    }

    /**
     * Default algorithm mode.
     */
    public static final AlgorithmMode DEFAULT_ALGORITHM_MODE = AlgorithmMode.FULL_SIDECHAIN;
    
    /**
     * Default cumulative contribution threshold (80%).
     */
    public static final double DEFAULT_CUMULATIVE_CONTRIBUTION = 0.80;

    /**
     * Default sphere coverage threshold for suspicious detection (50%).
     */
    public static final double DEFAULT_SPHERE_COVERAGE_THRESHOLD = 0.50;

    /**
     * Default tangentiality threshold for suspicious mode detection.
     */
    public static final double DEFAULT_SUSPICIOUS_THRESHOLD = 0.20;

    /**
     * Default reliability threshold for Tier 1 vs Tier 2 correlation.
     */
    public static final double DEFAULT_RELIABILITY_THRESHOLD = 0.85;

    // ==================== Fields ====================
    private final AlgorithmMode algorithmMode;
    private final double cumulativeContributionThreshold;
    private final double sphereCoverageThreshold;
    private final double suspiciousThreshold;
    private final double reliabilityThreshold;

    /** The spheres ranked over, or null for the whole tunnel (the default, the ranking as it always was). */
    private final SphereRange sphereRange;

    // ==================== Constructor ====================
    private SuggestionSettings(Builder builder) {
        this.algorithmMode = builder.algorithmMode;
        this.cumulativeContributionThreshold = builder.cumulativeContributionThreshold;
        this.sphereCoverageThreshold = builder.sphereCoverageThreshold;
        this.suspiciousThreshold = builder.suspiciousThreshold;
        this.reliabilityThreshold = builder.reliabilityThreshold;
        this.neighborSpan = builder.neighborSpan;
        this.sphereRange = builder.sphereRange;
    }

    // ==================== Accessors ====================
    public AlgorithmMode getAlgorithmMode() {
        return algorithmMode;
    }

    /**
     * Returns the cumulative contribution threshold for Tier 2 mode selection.
     * Modes contributing to this fraction of total |overlap| are selected.
     *
     * @return Threshold between 0.5 and 0.99 (default 0.80)
     */
    public double getCumulativeContributionThreshold() {
        return cumulativeContributionThreshold;
    }

    /**
     * Returns the sphere coverage threshold for activating suspicious
     * detection. Detection activates only if this fraction of spheres have Cα
     * atoms.
     *
     * @return Threshold between 0.3 and 0.8 (default 0.50)
     */
    public double getSphereCoverageThreshold() {
        return sphereCoverageThreshold;
    }

    /**
     * Returns the tangentiality ratio threshold for suspicious mode detection.
     * Modes with |overlap|/displacement < this threshold are flagged. @return
     * Threshold bet
     *
     * ween 0.1 and 0.5 (default 0.20)
     */
    public double getSuspiciousThreshold() {
        return suspiciousThreshold;
    }

    /**
     * Returns the Spearman correlation threshold for Tier 1 reliability. If
     * Tier 1 vs Tier 2 correlation >= this, Tier 1 is considered reliable.
     *
     * @return Threshold between 0.7 and 0.95 (default 0.85)
     */
    public double getReliabilityThreshold() {
        return reliabilityThreshold;
    }

    /** @return the spheres the ranking is taken over, or null for the whole tunnel */
    public SphereRange getSphereRange() {
        return sphereRange;
    }

    // ==================== Convenience Methods ====================
    /**
     * Returns true if this configuration uses the automatic tiered approach.
     */
    public boolean isAutomatic() {
        return algorithmMode == AlgorithmMode.AUTOMATIC;
    }

    /**
     * Returns true if this configuration uses Cα-only computation.
     */
    public boolean isCalphaOnly() {
        return algorithmMode == AlgorithmMode.CALPHA_ONLY;
    }

    /**
     * Returns true if this configuration uses full side-chain computation.
     */
    public boolean isFullSidechain() {
        return algorithmMode == AlgorithmMode.FULL_SIDECHAIN;
    }

    // ==================== Factory Methods ====================
    /**
     * Returns default settings (Automatic mode with default thresholds).
     */
    public static SuggestionSettings defaults() {
        return new Builder().build();
    }

    /**
     * Returns settings for fast Cα-only computation.
     */
    public static SuggestionSettings calphaOnly() {
        return new Builder().algorithmMode(AlgorithmMode.CALPHA_ONLY).build();
    }

    /**
     * Returns settings for precise full side-chain computation.
     */
    public static SuggestionSettings fullSidechain() {
        return new Builder().algorithmMode(AlgorithmMode.FULL_SIDECHAIN).build();
    }

    // ==================== Builder ====================
    public static class Builder {

        private AlgorithmMode algorithmMode = DEFAULT_ALGORITHM_MODE;
        private double cumulativeContributionThreshold = DEFAULT_CUMULATIVE_CONTRIBUTION;
        private double sphereCoverageThreshold = DEFAULT_SPHERE_COVERAGE_THRESHOLD;
        private double suspiciousThreshold = DEFAULT_SUSPICIOUS_THRESHOLD;
        private double reliabilityThreshold = DEFAULT_RELIABILITY_THRESHOLD;
        private int neighborSpan = DEFAULT_NEIGHBOR_SPAN;
        private SphereRange sphereRange = null;

        public Builder algorithmMode(AlgorithmMode mode) {
            this.algorithmMode = mode != null ? mode : DEFAULT_ALGORITHM_MODE;
            return this;
        }

        public Builder cumulativeContributionThreshold(double threshold) {
            this.cumulativeContributionThreshold = clamp(threshold, 0.5, 0.99);
            return this;
        }

        public Builder sphereCoverageThreshold(double threshold) {
            this.sphereCoverageThreshold = clamp(threshold, 0.3, 0.8);
            return this;
        }

        public Builder suspiciousThreshold(double threshold) {
            this.suspiciousThreshold = clamp(threshold, 0.1, 0.5);
            return this;
        }

        public Builder reliabilityThreshold(double threshold) {
            this.reliabilityThreshold = clamp(threshold, 0.7, 0.95);
            return this;
        }

        public Builder neighborSpan(int span) {
            this.neighborSpan = Math.max(ModeTrajectory.MIN_NEIGHBOR_SPAN,
                    Math.min(ModeTrajectory.MAX_NEIGHBOR_SPAN, span));
            return this;
        }

        /** @param range the spheres to rank over, or null for the whole tunnel */
        public Builder sphereRange(SphereRange range) {
            this.sphereRange = range;
            return this;
        }

        public SuggestionSettings build() {
            return new SuggestionSettings(this);
        }

        private static double clamp(double value, double min, double max) {
            return Math.max(min, Math.min(max, value));
        }
    }

    // ==================== Object Methods ====================
    @Override
    public String toString() {
        String text = wholeTunnelText();
        return sphereRange == null ? text
                : text.substring(0, text.length() - 1) + ", spheres=" + sphereRange.getFirst() + " to " + sphereRange.getLast() + "]";
    }

    /** The settings' text as it always read, the sphere range left out. */
    private String wholeTunnelText() {
        if (algorithmMode == AlgorithmMode.CALPHA_ONLY) {
            return "SuggestionSettings[mode=CALPHA_ONLY]";
        } else if (algorithmMode == AlgorithmMode.FULL_SIDECHAIN) {
            return "SuggestionSettings[mode=FULL_SIDECHAIN]";
        } else {
            return String.format("SuggestionSettings[mode=AUTOMATIC, cumulative=%.0f%%, "
                    + "sphereCoverage=%.0f%%, suspicious=%.2f, reliability=%.2f]",
                    cumulativeContributionThreshold * 100,
                    sphereCoverageThreshold * 100,
                    suspiciousThreshold,
                    reliabilityThreshold);
        }
    }
}
