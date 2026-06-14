package cz.caver.nma.computation;

import cz.caver.nma.model.NMA;

import java.util.*;

/**
 * Container for Tier 1 (Cα-only) computation results, including metrics for
 * mode selection and suspicious (tangential) mode detection.
 *
 * <p>
 * For each mode this stores two independent groups of data:</p>
 *
 * <ol>
 * <li><b>Ranking signal</b> — {@link #overlapScores}: the signed radial overlap
 * per mode (your "SPHERE OVERLAP" metric). This is what sorts modes and drives
 * cumulative-contribution selection. Its convention is unchanged.</li>
 *
 * <li><b>Geometry signal for tangential detection</b> — three sums accumulated
 * over the <i>same sphere–atom pairs</i> used to build the overlap, at the
 * innermost atom level:
 * <ul>
 * <li>{@link #radialAbsSum} = Σ |d·r̂| (radial motion, absolute per pair)</li>
 * <li>{@link #tangentialSum} = Σ |d×r̂| = Σ sqrt(|d|² − (d·r̂)²) (tangential
 * motion)</li>
 * <li>{@link #pairDisplacementSum} = Σ |d| (total motion over the same
 * pairs)</li>
 * </ul>
 * </li>
 * </ol>
 *
 * <p>
 * The radial/tangential split is exact for a unit radial vector r̂, since |d|²
 * = (d·r̂)² + |d×r̂|². Because the three sums share one basis (the same pairs),
 * the geometry factors cancel and the derived ratios are true, dimensionless
 * quantities in [0, 1]:</p>
 *
 * <ul>
 * <li>{@link #getRadiality(int)} = radialAbsSum / pairDisplacementSum =
 * displacement-weighted ⟨|cos θ|⟩ — 1 means fully radial.</li>
 * <li>{@link #getTangentiality(int)} = tangentialSum / pairDisplacementSum =
 * displacement-weighted ⟨sin θ⟩ — 1 means fully tangential.</li>
 * </ul>
 *
 * <p>
 * Using the absolute per-pair radial projection (|d·r̂|) rather than a signed
 * sum is deliberate: it prevents a genuinely radial mode that expands one wall
 * and contracts the opposite wall from cancelling to a near-zero overlap and
 * being mislabelled as tangential.</p>
 */
public class Tier1Result {

    // ==================== Per-Mode Data ====================
    /**
     * Modes in original order.
     */
    private final List<NMA> modes;

    /**
     * Signed radial overlap per mode (the ranking signal). Convention is
     * defined by the Tier 1 kernel and is unchanged by this class.
     */
    private final double[] overlapScores;

    /**
     * Legacy: displacement magnitude per mode, summed over UNIQUE Cα atoms.
     * Retained for compatibility and logging. NOTE: this is on a different
     * basis (unique atoms) than the tangentiality sums below (sphere–atom
     * pairs), so it must NOT be mixed with the overlap to form a ratio — that
     * was the original bug.
     */
    private final double[] displacementMagnitudes;

    // ============ Per-pair geometry sums (for tangential detection) ============
    /**
     * Σ |d·r̂| over all sphere–atom pairs, per mode. Absolute value per pair.
     */
    private final double[] radialAbsSum;

    /**
     * Σ |d×r̂| = Σ sqrt(|d|² − (d·r̂)²) over all sphere–atom pairs, per mode.
     */
    private final double[] tangentialSum;

    /**
     * Σ |d| over all sphere–atom pairs, per mode. Shares the basis of the two
     * sums above so the derived ratios are well-defined fractions.
     */
    private final double[] pairDisplacementSum;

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
     * Indices of suspicious modes (significant motion, low radial fraction).
     */
    private Set<Integer> suspiciousModeIndices;

    /**
     * Settings used for suspicious detection (may be null → defaults used).
     */
    private SuggestionSettings settings;

    // ==================== Constructor ====================
    /**
     * Creates a Tier 1 result.
     *
     * @param modes Modes in original order
     * @param overlapScores Signed radial overlap per mode (ranking signal)
     * @param displacementMagnitudes Legacy per-mode displacement over unique Cα
     * atoms (kept for compatibility/logging)
     * @param radialAbsSum Σ |d·r̂| over sphere–atom pairs, per mode
     * @param tangentialSum Σ |d×r̂| over sphere–atom pairs, per mode
     * @param pairDisplacementSum Σ |d| over sphere–atom pairs, per mode
     * @param sphereCount Total number of spheres
     * @param uniqueCalphaCount Number of unique Cα atoms
     * @param spheresWithCalpha Number of spheres containing ≥1 Cα atom
     * @param computationTimeMs Wall-clock time for the Tier 1 scan
     */
    public Tier1Result(List<NMA> modes,
            double[] overlapScores,
            double[] displacementMagnitudes,
            double[] radialAbsSum,
            double[] tangentialSum,
            double[] pairDisplacementSum,
            int sphereCount,
            int uniqueCalphaCount,
            int spheresWithCalpha,
            long computationTimeMs) {
        this.modes = modes;
        this.overlapScores = overlapScores;
        this.displacementMagnitudes = displacementMagnitudes;
        this.radialAbsSum = radialAbsSum;
        this.tangentialSum = tangentialSum;
        this.pairDisplacementSum = pairDisplacementSum;
        this.sphereCount = sphereCount;
        this.uniqueCalphaCount = uniqueCalphaCount;
        this.spheresWithCalpha = spheresWithCalpha;
        this.computationTimeMs = computationTimeMs;
    }

    // ==================== Settings ====================
    /**
     * Sets the suggestion settings (for threshold values). Call this before
     * using suspicious detection or cumulative selection. Resets the cached
     * suspicious set so new thresholds take effect.
     */
    public void setSettings(SuggestionSettings settings) {
        this.settings = settings;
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

            Integer[] indices = new Integer[modes.size()];
            for (int i = 0; i < indices.length; i++) {
                indices[i] = i;
            }

            // Sort by ascending |overlap|
            Arrays.sort(indices, Comparator.comparingDouble(i -> Math.abs(overlapScores[i])));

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
     * @param contributionThreshold Fraction of total |overlap| to capture
     * (e.g., 0.8 for 80%)
     * @return List of mode indices sorted by descending |overlap| (most
     * impactful first)
     */
    public List<Integer> getModesByCumulativeContribution(double contributionThreshold) {
        double totalAbsOverlap = 0;
        for (double score : overlapScores) {
            totalAbsOverlap += Math.abs(score);
        }

        if (totalAbsOverlap < 1e-10) {
            return new ArrayList<>();
        }

        Integer[] indices = new Integer[modes.size()];
        for (int i = 0; i < indices.length; i++) {
            indices[i] = i;
        }
        Arrays.sort(indices, (a, b) -> Double.compare(
                Math.abs(overlapScores[b]), Math.abs(overlapScores[a])));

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

    // ==================== Radial / Tangential Geometry ====================
    /**
     * Radial fraction of motion for a mode: the displacement-weighted average
     * of |cos θ| over all sphere–atom pairs, where θ is the angle between the
     * atom displacement and the sphere's radial (expansion) axis.
     *
     * <p>
     * 1.0 means motion is entirely radial (pure expansion/constriction); 0.0
     * means motion is entirely tangential (sliding/twisting around the tunnel
     * wall, no change in tunnel radius).</p>
     *
     * @param modeIdx Mode index
     * @return Radial fraction in [0, 1]
     */
    public double getRadiality(int modeIdx) {
        double disp = pairDisplacementSum[modeIdx];
        if (disp < 1e-10) {
            // No motion over the tunnel pairs → direction is undefined; treat
            // as non-tangential so it is never flagged suspicious.
            return 1.0;
        }
        double r = radialAbsSum[modeIdx] / disp;
        if (r < 0.0) {
            return 0.0;
        }
        if (r > 1.0) {
            return 1.0;
        }
        return r;
    }

    /**
     * Tangential fraction of motion for a mode: the displacement-weighted
     * average of sin θ over all sphere–atom pairs.
     *
     * <p>
     * 1.0 means motion is entirely tangential; 0.0 means entirely radial. This
     * is the complement of {@link #getRadiality(int)} in the per-pair sense
     * (cos² + sin² = 1).</p>
     *
     * @param modeIdx Mode index
     * @return Tangential fraction in [0, 1]
     */
    public double getTangentiality(int modeIdx) {
        double disp = pairDisplacementSum[modeIdx];
        if (disp < 1e-10) {
            return 0.0;
        }
        double t = tangentialSum[modeIdx] / disp;
        if (t < 0.0) {
            return 0.0;
        }
        if (t > 1.0) {
            return 1.0;
        }
        return t;
    }

    /**
     * Historical name. Returns the RADIAL fraction (1 = fully radial, 0 = fully
     * tangential), matching the original call-site comparison
     * {@code ratio < threshold ⇒ tangential}.
     *
     * @deprecated Use {@link #getRadiality(int)} (clearer name) or
     * {@link #getTangentiality(int)} (the actual tangential fraction).
     */
    @Deprecated
    public double getTangentialityRatio(int modeIdx) {
        return getRadiality(modeIdx);
    }

    // ==================== Suspicious Mode Detection (A.2) ====================
    /**
     * Checks if suspicious mode detection should be active based on sphere
     * coverage. Below this coverage the radial geometry is too sparse to trust.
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
     * selection plus suspicious (tangential) modes.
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
     * Detects suspicious modes: modes with significant motion whose radial
     * fraction is below the configured tangentiality threshold.
     *
     * <p>
     * These are precisely the modes the Cα-only overlap is likely to
     * underestimate: the backbone slides tangentially (low radial overlap) but
     * the attached side chains can still swing into the tunnel and change its
     * radius. Promoting them to Tier 2 is the entire point of the tiered
     * approach.</p>
     *
     * <p>
     * Because {@link #getRadiality(int)} is now a true fraction in [0, 1], the
     * {@code suspiciousThreshold} from settings is applied directly as an
     * absolute radial floor (default 0.20 = "less than 20% of the motion is
     * radial"). No adaptive rescaling is needed.</p>
     */
    public Set<Integer> getSuspiciousModeIndices() {
        if (suspiciousModeIndices != null) {
            return suspiciousModeIndices;
        }
        suspiciousModeIndices = new HashSet<>();

        double coverageThreshold = settings != null
                ? settings.getSphereCoverageThreshold()
                : SuggestionSettings.DEFAULT_SPHERE_COVERAGE_THRESHOLD;

        double suspiciousThreshold = settings != null
                ? settings.getSuspiciousThreshold()
                : SuggestionSettings.DEFAULT_SUSPICIOUS_THRESHOLD;

        // Gate 1: enough spheres actually have Cα atoms for the radial geometry
        // to be meaningful.
        if (!isSuspiciousDetectionActive(coverageThreshold)) {
            return suspiciousModeIndices;
        }

        // Gate 2: enough atoms for the per-pair averages to be statistically
        // stable. With very few atoms the directional average is too noisy.
        final int MIN_CALPHA_FOR_SUSPICIOUS_DETECTION = 15;
        if (uniqueCalphaCount < MIN_CALPHA_FOR_SUSPICIOUS_DETECTION) {
            return suspiciousModeIndices;
        }

        // Displacement scale (over pairs) for filtering out near-stationary
        // modes — a tiny vector has an ill-defined direction.
        double maxPairDisplacement = 0;
        for (double d : pairDisplacementSum) {
            maxPairDisplacement = Math.max(maxPairDisplacement, d);
        }
        double minSignificantDisplacement = maxPairDisplacement * 0.1;

        // Overlap scale for skipping modes that already rank high by radial
        // overlap (they are captured by cumulative-contribution selection
        // anyway, so flagging them as "suspicious" adds nothing).
        double maxAbsOverlap = 0;
        for (double score : overlapScores) {
            maxAbsOverlap = Math.max(maxAbsOverlap, Math.abs(score));
        }

        for (int i = 0; i < modes.size(); i++) {
            // Skip near-stationary modes.
            if (pairDisplacementSum[i] < minSignificantDisplacement) {
                continue;
            }
            // Skip strong radial contributors (already selected elsewhere).
            if (Math.abs(overlapScores[i]) > maxAbsOverlap * 0.5) {
                continue;
            }
            // Flag modes whose radial fraction is below the threshold, i.e.
            // mostly tangential motion.
            if (getRadiality(i) < suspiciousThreshold) {
                suspiciousModeIndices.add(i);
            }
        }
        return suspiciousModeIndices;
    }

    // ==================== Statistics ====================
    /**
     * Returns summary statistics for logging/debugging.
     */
    public String getStatistics() {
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
