package cz.caver.nma.computation;

import cz.caver.nma.model.NMA;

import java.util.*;

/**
 * Container for Tier 1 (Cα-only) computation results including metrics for mode
 * selection and suspicious mode detection.
 *
 * <p>
 * For each mode, stores:</p>
 * <ul>
 * <li>Radial overlap score (average across spheres)</li>
 * <li>Displacement magnitude (sum of |vibrational vector| for tunnel Cα
 * atoms)</li>
 * </ul>
 *
 * <p>
 * Provides methods for:</p>
 * <ul>
 * <li>Sorting modes by overlap</li>
 * <li>Selecting modes by cumulative contribution</li>
 * <li>Detecting suspicious (tangential) modes</li>
 * </ul>
 */
public class Tier1Result {

    // ==================== Per-Mode Data ====================
    /**
     * Modes in original order.
     */
    private final List<NMA> modes;

    /**
     * Radial overlap per mode (averaged across spheres).
     */
    private final double[] overlapScores;

    /**
     * Displacement magnitude per mode (sum of |vibration| for tunnel Cα).
     */
    private final double[] displacementMagnitudes;

    // ==================== Context Data ====================
    /**
     * Number of spheres used for averaging.
     */
    private final int sphereCount;

    /**
     * Number of unique Cα atoms in the computation.
     */
    private final int uniqueCalphaCount;

    /**
     * Number of spheres that contain at least one Cα atom.
     */
    private final int spheresWithCalpha;

    /**
     * Computation time in milliseconds.
     */
    private final long computationTimeMs;

    // ==================== Derived Data (computed lazily) ====================
    /**
     * Modes sorted by |overlap| ascending (least impactful first).
     */
    private LinkedHashMap<NMA, Double> sortedByOverlap;

    /**
     * Indices of suspicious modes (high displacement, low radial overlap).
     */
    private Set<Integer> suspiciousModeIndices;

    /**
     * Settings used for suspicious detection (may be null).
     */
    private SuggestionSettings settings;

    // ==================== Constructor ====================
    public Tier1Result(List<NMA> modes, double[] overlapScores, double[] displacementMagnitudes,
            int sphereCount, int uniqueCalphaCount, int spheresWithCalpha,
            long computationTimeMs) {
        this.modes = modes;
        this.overlapScores = overlapScores;
        this.displacementMagnitudes = displacementMagnitudes;
        this.sphereCount = sphereCount;
        this.uniqueCalphaCount = uniqueCalphaCount;
        this.spheresWithCalpha = spheresWithCalpha;
        this.computationTimeMs = computationTimeMs;
    }

    // ==================== Settings ====================
    /**
     * Sets the suggestion settings (for threshold values). Call this before
     * using suspicious detection or cumulative selection.
     */
    public void setSettings(SuggestionSettings settings) {
        this.settings = settings;
        // Reset cached values that depend on settings
        this.suspiciousModeIndices = null;
    }

    // ==================== Accessors ====================
    public List<NMA> getModes() {
        return modes;
    }

    public int getModeCount() {
        return modes.size();
    }

    public double getOverlapScore(int modeIdx) {
        return overlapScores[modeIdx];
    }

    public double getDisplacementMagnitude(int modeIdx) {
        return displacementMagnitudes[modeIdx];
    }

    public int getSphereCount() {
        return sphereCount;
    }

    public int getUniqueCalphaCount() {
        return uniqueCalphaCount;
    }

    public int getSpheresWithCalpha() {
        return spheresWithCalpha;
    }

    /**
     * Returns the sphere coverage ratio: fraction of spheres containing Cα
     * atoms.
     */
    public double getSphereCoverageRatio() {
        if (sphereCount == 0) {
            return 0.0;
        }
        return (double) spheresWithCalpha / sphereCount;
    }

    public long getComputationTimeMs() {
        return computationTimeMs;
    }

    // ==================== Sorted Results ====================
    /**
     * Returns modes sorted by ascending absolute overlap value. The last
     * entries are the most impactful modes.
     */
    public LinkedHashMap<NMA, Double> getSortedByOverlap() {
        if (sortedByOverlap == null) {
            sortedByOverlap = new LinkedHashMap<>();

            // Create index array for sorting
            Integer[] indices = new Integer[modes.size()];
            for (int i = 0; i < indices.length; i++) {
                indices[i] = i;
            }

            // Sort by ascending |overlap|
            Arrays.sort(indices, Comparator.comparingDouble(i -> Math.abs(overlapScores[i])));

            // Build LinkedHashMap preserving sort order
            for (int idx : indices) {
                sortedByOverlap.put(modes.get(idx), overlapScores[idx]);
            }
        }
        return sortedByOverlap;
    }

    // ==================== Cumulative Contribution Selection (A.1) ====================
    /**
     * Returns mode indices that cumulatively contribute to the specified
     * fraction of the total absolute overlap.
     *
     * <p>
     * This is a standard selection criterion in normal mode analysis: select
     * the minimum set of modes that together explain X% of the total
     * effect.</p>
     *
     * @param contributionThreshold Fraction of total |overlap| to capture
     * (e.g., 0.8 for 80%)
     * @return List of mode indices sorted by descending |overlap| (most
     * impactful first)
     */
    public List<Integer> getModesByCumulativeContribution(double contributionThreshold) {
        // Compute total absolute overlap
        double totalAbsOverlap = 0;
        for (double score : overlapScores) {
            totalAbsOverlap += Math.abs(score);
        }

        if (totalAbsOverlap < 1e-10) {
            // No overlap signal — return empty list
            return new ArrayList<>();
        }

        // Create index array sorted by descending |overlap|
        Integer[] indices = new Integer[modes.size()];
        for (int i = 0; i < indices.length; i++) {
            indices[i] = i;
        }
        Arrays.sort(indices, (a, b) -> Double.compare(
                Math.abs(overlapScores[b]), Math.abs(overlapScores[a])));

        // Accumulate until we reach the threshold
        double targetContribution = totalAbsOverlap * contributionThreshold;
        double accumulated = 0;
        List<Integer> selectedIndices = new ArrayList<>();

        for (int idx : indices) {
            selectedIndices.add(idx);
            accumulated += Math.abs(overlapScores[idx]);

            if (accumulated >= targetContribution) {
                break;
            }
        }

        // Ensure at least 5 modes are selected (minimum meaningful set)
        int minModes = Math.min(5, modes.size());
        while (selectedIndices.size() < minModes && selectedIndices.size() < modes.size()) {
            // Add next highest mode not already in list
            for (int idx : indices) {
                if (!selectedIndices.contains(idx)) {
                    selectedIndices.add(idx);
                    break;
                }
            }
        }

        return selectedIndices;
    }

    /**
     * Returns the actual cumulative contribution achieved by the selected
     * modes.
     *
     * @param modeIndices The selected mode indices
     * @return Fraction of total |overlap| covered by these modes
     */
    public double getCumulativeContribution(Collection<Integer> modeIndices) {
        double totalAbsOverlap = 0;
        double selectedAbsOverlap = 0;

        for (int i = 0; i < overlapScores.length; i++) {
            double absOverlap = Math.abs(overlapScores[i]);
            totalAbsOverlap += absOverlap;
            if (modeIndices.contains(i)) {
                selectedAbsOverlap += absOverlap;
            }
        }

        if (totalAbsOverlap < 1e-10) {
            return 0.0;
        }
        return selectedAbsOverlap / totalAbsOverlap;
    }

    // ==================== Suspicious Mode Detection (A.2) ====================
    /**
     * Checks if suspicious mode detection should be active based on sphere
     * coverage.
     *
     * @param coverageThreshold Minimum fraction of spheres that must have Cα
     * atoms
     * @return true if detection should be active
     */
    public boolean isSuspiciousDetectionActive(double coverageThreshold) {
        return getSphereCoverageRatio() >= coverageThreshold;
    }

    /**
     * Returns mode indices to promote to Tier 2: cumulative contribution
     * selection plus suspicious modes.
     *
     * @param contributionThreshold Cumulative contribution threshold (e.g.,
     * 0.8)
     * @return Combined set of mode indices for Tier 2
     */
    public Set<Integer> getModesForTier2(double contributionThreshold) {
        Set<Integer> tier2Modes = new HashSet<>(getModesByCumulativeContribution(contributionThreshold));
        tier2Modes.addAll(getSuspiciousModeIndices());
        return tier2Modes;
    }

    /**
     * Returns the tangentiality ratio for a mode, properly normalized for
     * coverage.
     *
     * <p>
     * This ratio compares the radial overlap to the total displacement
     * magnitude. A low ratio indicates tangential/twisting motion.</p>
     *
     * <p>
     * The overlap is normalized by sphere coverage to account for spheres
     * without Cα atoms (which contribute zero to overlap but shouldn't penalize
     * the ratio).</p>
     *
     * @param modeIdx Mode index
     * @return Tangentiality ratio in range [0, 1], where 1 = fully radial, 0 =
     * fully tangential
     */
    public double getTangentialityRatio(int modeIdx) {
        double displacement = displacementMagnitudes[modeIdx];
        if (displacement < 1e-10) {
            return 1.0;  // No displacement = not tangential
        }

        double absOverlap = Math.abs(overlapScores[modeIdx]);

        // The stored overlap is averaged over ALL spheres, but only spheresWithCalpha
        // contribute non-zero values. We need to "undo" the averaging to get comparable scales.
        //
        // overlap_stored = total_overlap_sum / sphereCount
        // effective_overlap = total_overlap_sum / spheresWithCalpha
        //                   = overlap_stored * sphereCount / spheresWithCalpha
        //
        // This gives us the average overlap per sphere that ACTUALLY HAS Cα atoms.
        if (spheresWithCalpha == 0) {
            return 1.0;
        }

        double coverageNormalization = (double) sphereCount / spheresWithCalpha;
        double effectiveOverlap = absOverlap * coverageNormalization;

        // Now both effectiveOverlap and displacement are on comparable scales:
        // - effectiveOverlap ≈ average of (radial · vib) across covered spheres
        // - displacement = sum of |vib| across unique atoms
        //
        // For the ratio to be meaningful, we also need to account for the fact that
        // each atom may appear in multiple spheres. The average number of spheres
        // per atom is: sphereAtomPairs / uniqueCalphaCount
        //
        // But actually, let's think about this differently:
        // If all motion is radial and each atom appears in avgSpheresPerAtom spheres:
        //   total_overlap_sum ≈ avgSpheresPerAtom * sum(|vib|)
        //   effectiveOverlap = total_overlap_sum / spheresWithCalpha
        //                    ≈ (avgSpheresPerAtom / spheresWithCalpha) * displacement
        //
        // So we expect ratio ≈ avgSpheresPerAtom / spheresWithCalpha for fully radial motion.
        // This is typically < 1, which is fine as a baseline.
        return effectiveOverlap / displacement;
    }

    /**
     * Detects suspicious modes: high displacement but low radial overlap.
     */
    public Set<Integer> getSuspiciousModeIndices() {
        if (suspiciousModeIndices == null) {
            suspiciousModeIndices = new HashSet<>();

            // Get thresholds from settings, or use defaults
            double coverageThreshold = settings != null
                    ? settings.getSphereCoverageThreshold()
                    : SuggestionSettings.DEFAULT_SPHERE_COVERAGE_THRESHOLD;

            double suspiciousThreshold = settings != null
                    ? settings.getSuspiciousThreshold()
                    : SuggestionSettings.DEFAULT_SUSPICIOUS_THRESHOLD;

            // Check if detection should be active based on coverage
            if (!isSuspiciousDetectionActive(coverageThreshold)) {
                return suspiciousModeIndices;
            }

            // Additional guard: need minimum Cα atoms for statistically reliable detection.
            // With fewer than 15 atoms, the ratio variance is too high.
            final int MIN_CALPHA_FOR_SUSPICIOUS_DETECTION = 15;
            if (uniqueCalphaCount < MIN_CALPHA_FOR_SUSPICIOUS_DETECTION) {
                return suspiciousModeIndices;
            }

            // Compute tangentiality ratios and find baseline
            double[] ratios = new double[overlapScores.length];
            double maxRatio = 0;
            double sumRatio = 0;
            int validCount = 0;

            for (int i = 0; i < overlapScores.length; i++) {
                ratios[i] = getTangentialityRatio(i);
                if (displacementMagnitudes[i] > 1e-10) {
                    maxRatio = Math.max(maxRatio, ratios[i]);
                    sumRatio += ratios[i];
                    validCount++;
                }
            }

            // Adaptive threshold: modes with ratio significantly below average are suspicious
            double avgRatio = validCount > 0 ? sumRatio / validCount : 0;
            double adaptiveThreshold = Math.min(suspiciousThreshold, avgRatio * 0.5);

            // Compute statistics for displacement filtering
            double maxDisplacement = 0;
            for (double d : displacementMagnitudes) {
                maxDisplacement = Math.max(maxDisplacement, d);
            }
            double minSignificantDisplacement = maxDisplacement * 0.1;

            // Find max overlap for filtering top modes
            double maxAbsOverlap = 0;
            for (double score : overlapScores) {
                maxAbsOverlap = Math.max(maxAbsOverlap, Math.abs(score));
            }

            for (int i = 0; i < overlapScores.length; i++) {
                double displacement = displacementMagnitudes[i];
                double absOverlap = Math.abs(overlapScores[i]);

                // Skip modes with negligible displacement
                if (displacement < minSignificantDisplacement) {
                    continue;
                }

                // Skip modes that are already in the top by overlap
                if (absOverlap > maxAbsOverlap * 0.5) {
                    continue;
                }

                // Check if ratio is below threshold
                if (ratios[i] < adaptiveThreshold) {
                    suspiciousModeIndices.add(i);
                }
            }
        }
        return suspiciousModeIndices;
    }

    // ==================== Statistics ====================
    /**
     * Returns summary statistics for logging/debugging.
     */
    public String getStatistics() {
        // Get thresholds
        double coverageThreshold = settings != null
                ? settings.getSphereCoverageThreshold()
                : SuggestionSettings.DEFAULT_SPHERE_COVERAGE_THRESHOLD;

        final int MIN_CALPHA_FOR_SUSPICIOUS_DETECTION = 15;

        int suspiciousCount = getSuspiciousModeIndices().size();
        String suspiciousStatus;

        if (!isSuspiciousDetectionActive(coverageThreshold)) {
            suspiciousStatus = "disabled (coverage " + String.format("%.1f%%", getSphereCoverageRatio() * 100)
                    + " < " + String.format("%.0f%%", coverageThreshold * 100) + ")";
        } else if (uniqueCalphaCount < MIN_CALPHA_FOR_SUSPICIOUS_DETECTION) {
            suspiciousStatus = "disabled (only " + uniqueCalphaCount + " Cα atoms, need ≥"
                    + MIN_CALPHA_FOR_SUSPICIOUS_DETECTION + ")";
        } else {
            suspiciousStatus = String.valueOf(suspiciousCount);
        }

        // Find max overlap mode
        int maxOverlapIdx = 0;
        for (int i = 1; i < overlapScores.length; i++) {
            if (Math.abs(overlapScores[i]) > Math.abs(overlapScores[maxOverlapIdx])) {
                maxOverlapIdx = i;
            }
        }

        return String.format("Tier1Result[modes=%d, spheres=%d, calphas=%d, "
                + "coverage=%.1f%%, suspicious=%s, maxOverlap=%.4f (mode %d), time=%dms]",
                modes.size(), sphereCount, uniqueCalphaCount,
                getSphereCoverageRatio() * 100, suspiciousStatus,
                overlapScores[maxOverlapIdx], modes.get(maxOverlapIdx).getNumber(),
                computationTimeMs);
    }
}
