package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.computation.SphereRange;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.computation.SuggestionSettings.AlgorithmMode;
import cz.caver.nma.model.NMA;

import java.util.LinkedHashMap;
import java.util.Objects;

/**
 * Immutable container for mode combination suggestion results.
 *
 * <p>
 * Stores the ranked modes along with computation metadata for reproducibility
 * and debugging.</p>
 */
public class SuggestionResult {

    // ==================== Computation Tier ====================
    /**
     * Indicates which computation tier produced the final results.
     */
    public enum Tier {
        /**
         * Cα-only computation (Tier 1).
         */
        CALPHA_ONLY("Cα-only"),
        /**
         * Intermediate SC with Kabsch alignment (Tier 2).
         */
        INTERMEDIATE_SC("Intermediate SC"),
        /**
         * Full side-chain computation (Tier 3).
         */
        FULL_SC("Full SC");

        private final String displayName;

        Tier(String displayName) {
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

    // ==================== Core Fields ====================
    /**
     * The structure this result belongs to.
     */
    private final Structure structure;

    /**
     * Internal ID of the tunnel analyzed.
     */
    private final int tunnelInternalId;

    /**
     * Name of the tunnel analyzed.
     */
    private final String tunnelName;

    /**
     * Snapshot ID used for the analysis.
     */
    private final int snapshotId;

    /**
     * Modes ranked by overlap (ascending order: least impactful first).
     */
    private final LinkedHashMap<NMA, Double> rankedModes;

    /**
     * Which computation tier produced these results.
     */
    private final Tier computationTier;

    /**
     * Total number of modes scanned.
     */
    private final int totalModesScanned;

    /**
     * Timestamp when computation completed.
     */
    private final long computationTimestamp;

    /**
     * Duration of computation in milliseconds.
     */
    private final long computationDurationMs;

    // ==================== Extended Metadata (E.1) ====================
    /**
     * Algorithm mode selected by user.
     */
    private final AlgorithmMode algorithmMode;

    /**
     * Settings used for this computation (may be null for legacy results).
     */
    private final SuggestionSettings settingsUsed;

    /**
     * Number of modes processed in Tier 2 (0 if Tier 2 was skipped).
     */
    private final int tier2ModeCount;

    /**
     * Whether suspicious mode detection was active.
     */
    private final boolean suspiciousDetectionActive;

    /**
     * Number of suspicious modes detected (0 if detection was inactive).
     */
    private final int suspiciousModeCount;

    /**
     * Sphere coverage ratio (fraction of spheres with Cα atoms).
     */
    private final Double sphereCoverageRatio;

    /**
     * Cα atom fraction (Cα atoms / total tunnel atoms).
     */
    private final Double calphaFraction;

    /**
     * Spearman correlation between Tier 1 and Tier 2 (null if not computed).
     */
    private final Double tierCorrelation;

    /**
     * Whether Tier 1 was considered reliable based on validation.
     */
    private final Boolean tier1Reliable;

    /**
     * Reason for algorithm path taken (for logging/debugging).
     */
    private final String algorithmPathReason;

    /**
     * Number of spheres in the tunnel.
     */
    private final int sphereCount;

    /** The spheres this ranking was taken over, or null for the whole tunnel. */
    private final SphereRange sphereRange;

    // ==================== Constructor ====================
    private SuggestionResult(Builder builder) {
        this.structure = Objects.requireNonNull(builder.structure, "structure");
        this.tunnelInternalId = builder.tunnelInternalId;
        this.tunnelName = builder.tunnelName;
        this.snapshotId = builder.snapshotId;
        this.rankedModes = builder.rankedModes;
        this.computationTier = builder.computationTier;
        this.totalModesScanned = builder.totalModesScanned;
        this.computationTimestamp = builder.computationTimestamp;
        this.computationDurationMs = builder.computationDurationMs;

        // Extended metadata
        this.algorithmMode = builder.algorithmMode;
        this.settingsUsed = builder.settingsUsed;
        this.tier2ModeCount = builder.tier2ModeCount;
        this.suspiciousDetectionActive = builder.suspiciousDetectionActive;
        this.suspiciousModeCount = builder.suspiciousModeCount;
        this.sphereCoverageRatio = builder.sphereCoverageRatio;
        this.calphaFraction = builder.calphaFraction;
        this.tierCorrelation = builder.tierCorrelation;
        this.tier1Reliable = builder.tier1Reliable;
        this.algorithmPathReason = builder.algorithmPathReason;
        this.sphereCount = builder.sphereCount;
        this.sphereRange = builder.sphereRange;
    }

    // ==================== Core Accessors ====================
    public int getSphereCount() {
        return sphereCount;
    }

    /** @return the spheres this ranking was taken over, or null for the whole tunnel */
    public SphereRange getSphereRange() {
        return sphereRange;
    }

    /**
     * Returns the ranked modes as a LinkedHashMap for backward compatibility
     * with existing chart rendering and property code.
     *
     * <p>
     * Returns a defensive copy to prevent external mutation.</p>
     *
     * @return A new LinkedHashMap with the same ordering, or null if empty
     */
    public LinkedHashMap<NMA, Double> getRankedModesAsLinkedHashMap() {
        if (rankedModes.isEmpty()) {
            return null;
        }
        return new LinkedHashMap<>(rankedModes);
    }

    public Structure getStructure() {
        return structure;
    }

    public int getTunnelInternalId() {
        return tunnelInternalId;
    }

    public String getTunnelName() {
        return tunnelName;
    }

    public int getSnapshotId() {
        return snapshotId;
    }

    public LinkedHashMap<NMA, Double> getRankedModes() {
        return rankedModes;
    }

    public Tier getComputationTier() {
        return computationTier;
    }

    public int getTotalModesScanned() {
        return totalModesScanned;
    }

    public long getComputationTimestamp() {
        return computationTimestamp;
    }

    public long getComputationDurationMs() {
        return computationDurationMs;
    }

    // ==================== Extended Metadata Accessors ====================
    public AlgorithmMode getAlgorithmMode() {
        return algorithmMode;
    }

    public SuggestionSettings getSettingsUsed() {
        return settingsUsed;
    }

    public int getTier2ModeCount() {
        return tier2ModeCount;
    }

    public boolean isSuspiciousDetectionActive() {
        return suspiciousDetectionActive;
    }

    public int getSuspiciousModeCount() {
        return suspiciousModeCount;
    }

    public Double getSphereCoverageRatio() {
        return sphereCoverageRatio;
    }

    public Double getCalphaFraction() {
        return calphaFraction;
    }

    public Double getTierCorrelation() {
        return tierCorrelation;
    }

    public Boolean isTier1Reliable() {
        return tier1Reliable;
    }

    public String getAlgorithmPathReason() {
        return algorithmPathReason;
    }

    // ==================== Validation ====================
    /**
     * Validates that the result is for the expected tunnel.
     */
    public boolean isValidForTunnel(int expectedTunnelId) {
        return tunnelInternalId == expectedTunnelId;
    }

    /**
     * Checks if results are stale (older than specified age).
     */
    public boolean isOlderThan(long maxAgeMs) {
        return (System.currentTimeMillis() - computationTimestamp) > maxAgeMs;
    }

    // ==================== Logging Support (E.2) ====================
    /**
     * Returns a structured summary for logging.
     */
    public String getLogSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("\n═══ Mode Combination Suggestion Complete ═══\n");
        sb.append(String.format("Structure: %s | Tunnel: %s (%d spheres)%s\n",
                structure.getName(), tunnelName, sphereCount,
                sphereRange == null ? "" : " | Spheres: " + sphereRange.getFirst() + " to " + sphereRange.getLast()));  // ← Use sphereCount instead of snapshotId
        sb.append(String.format("Algorithm: %s | Total modes: %d\n",
                algorithmMode != null ? algorithmMode.getDisplayName() : "Unknown",
                totalModesScanned));

        if (settingsUsed != null && algorithmMode == AlgorithmMode.AUTOMATIC) {
            sb.append(String.format("Settings: cumulative=%.0f%%, sphereCoverage=%.0f%%, tangentiality=%.2f\n",
                    settingsUsed.getCumulativeContributionThreshold() * 100,
                    settingsUsed.getSphereCoverageThreshold() * 100,
                    settingsUsed.getSuspiciousThreshold()));
        }

        if (calphaFraction != null) {
            sb.append(String.format("─── Cα Coverage ───\n"));
            sb.append(String.format("  Cα fraction: %.1f%% | Sphere coverage: %.1f%%\n",
                    calphaFraction * 100,
                    sphereCoverageRatio != null ? sphereCoverageRatio * 100 : 0));
        }

        if (tier2ModeCount > 0) {
            sb.append(String.format("─── Tier 2 Refinement ───\n"));
            sb.append(String.format("  Modes refined: %d", tier2ModeCount));
            if (suspiciousDetectionActive) {
                sb.append(String.format(" (including %d suspicious)", suspiciousModeCount));
            } else {
                sb.append(" (suspicious detection: disabled)");
            }
            sb.append("\n");
        }

        if (tierCorrelation != null) {
            sb.append(String.format("─── Validation ───\n"));
            sb.append(String.format("  Spearman ρ = %.3f | Tier 1 reliable: %s\n",
                    tierCorrelation,
                    tier1Reliable != null ? (tier1Reliable ? "YES" : "NO") : "N/A"));
        }

        sb.append(String.format("─── Result ───\n"));
        sb.append(String.format("  Final tier: %s | Duration: %dms\n",
                computationTier.getDisplayName(), computationDurationMs));
        if (algorithmPathReason != null) {
            sb.append(String.format("  Reason: %s\n", algorithmPathReason));
        }

        sb.append("════════════════════════════════════════════\n");

        return sb.toString();
    }

    // ==================== Builder ====================
    public static class Builder {

        private Structure structure;
        private int tunnelInternalId;
        private String tunnelName;
        private int snapshotId;
        private LinkedHashMap<NMA, Double> rankedModes = new LinkedHashMap<>();
        private Tier computationTier = Tier.FULL_SC;
        private int totalModesScanned;
        private long computationTimestamp = System.currentTimeMillis();
        private long computationDurationMs;

        // Extended metadata
        private AlgorithmMode algorithmMode;
        private SuggestionSettings settingsUsed;
        private int tier2ModeCount = 0;
        private boolean suspiciousDetectionActive = false;
        private int suspiciousModeCount = 0;
        private Double sphereCoverageRatio;
        private Double calphaFraction;
        private Double tierCorrelation;
        private Boolean tier1Reliable;
        private String algorithmPathReason;
        private int sphereCount = 0;
        private SphereRange sphereRange = null;

        /** @param range the spheres the ranking was taken over, or null for the whole tunnel */
        public Builder sphereRange(SphereRange range) {
            this.sphereRange = range;
            return this;
        }

        public Builder sphereCount(int count) {
            this.sphereCount = count;
            return this;
        }

        public Builder structure(Structure structure) {
            this.structure = structure;
            return this;
        }

        public Builder tunnelInternalId(int id) {
            this.tunnelInternalId = id;
            return this;
        }

        public Builder tunnelName(String name) {
            this.tunnelName = name;
            return this;
        }

        public Builder snapshotId(int id) {
            this.snapshotId = id;
            return this;
        }

        public Builder rankedModes(LinkedHashMap<NMA, Double> modes) {
            this.rankedModes = modes != null ? modes : new LinkedHashMap<>();
            return this;
        }

        public Builder computationTier(Tier tier) {
            this.computationTier = tier;
            return this;
        }

        public Builder totalModesScanned(int count) {
            this.totalModesScanned = count;
            return this;
        }

        public Builder computationTimestamp(long timestamp) {
            this.computationTimestamp = timestamp;
            return this;
        }

        public Builder computationDurationMs(long duration) {
            this.computationDurationMs = duration;
            return this;
        }

        // Extended metadata builders
        public Builder algorithmMode(AlgorithmMode mode) {
            this.algorithmMode = mode;
            return this;
        }

        public Builder settingsUsed(SuggestionSettings settings) {
            this.settingsUsed = settings;
            return this;
        }

        public Builder tier2ModeCount(int count) {
            this.tier2ModeCount = count;
            return this;
        }

        public Builder suspiciousDetectionActive(boolean active) {
            this.suspiciousDetectionActive = active;
            return this;
        }

        public Builder suspiciousModeCount(int count) {
            this.suspiciousModeCount = count;
            return this;
        }

        public Builder sphereCoverageRatio(double ratio) {
            this.sphereCoverageRatio = ratio;
            return this;
        }

        public Builder calphaFraction(double fraction) {
            this.calphaFraction = fraction;
            return this;
        }

        public Builder tierCorrelation(double correlation) {
            this.tierCorrelation = correlation;
            return this;
        }

        public Builder tier1Reliable(boolean reliable) {
            this.tier1Reliable = reliable;
            return this;
        }

        public Builder algorithmPathReason(String reason) {
            this.algorithmPathReason = reason;
            return this;
        }

        public SuggestionResult build() {
            return new SuggestionResult(this);
        }
    }
}
