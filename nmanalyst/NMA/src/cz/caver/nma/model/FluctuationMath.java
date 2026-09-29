package cz.caver.nma.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Per-residue mean-square fluctuation weighting, matching WEBnma3 v3.6
 * (fluc_disp.calc_fluc, https://github.com/reuter-group/webnma3).
 *
 * <p>The per-residue mean-square fluctuation is
 * F_i = sum over the selected modes of |u_ki|^2 / (f_k^2 * m_i), normalized to a sum of 100,
 * where u_ki is the raw mass-weighted eigenvector of mode k at residue i, m_i is the residue
 * mass, and f_k = sqrt(|omega_k^2|) / (2 * pi) is the mode frequency. f_k is exactly the output
 * of {@link NMA#omegaSqToLambda(java.util.ArrayList)} (the same quantity WEBnma3 calls
 * omega_to_lambda). Because f_k is the frequency, dividing by its square gives 1 / omega_k^2, the
 * classical equipartition mean-square fluctuation; the k_B*T prefactor is a global constant that
 * cancels under the sum-to-100 normalization. This is the correction of commit 98ee53a2, which
 * divided by f_k once.</p>
 */
public final class FluctuationMath {

    private FluctuationMath() {
    }

    /**
     * Per-mode contribution of one residue: |u|^2 / f^2, with f the mode frequency
     * (omegaSqToLambda's output). WEBnma3 v3.6 fluc_disp.calc_fluc uses sum(coord**2) / e**2.
     */
    public static double perModeContribution(double lengthSquared, double frequency) {
        return lengthSquared / (frequency * frequency);
    }

    /**
     * Divides a residue's summed contribution by its mass, with the same missing-mass handling as
     * the fluctuation chart: a null or zero mass leaves the value undivided.
     */
    public static double byMass(double value, Double mass) {
        return (mass != null && mass != 0) ? value / mass : value;
    }

    /**
     * Linear normalization to a sum of 100 (WEBnma3 v3.6 flucs_norm); returns 0 when the total is
     * not positive.
     */
    public static double normalizedToSum100(double value, double total) {
        return total > 0 ? 100.0 * value / total : 0.0;
    }

    /**
     * Whether the mode numbers form a contiguous run: last minus first plus one equals the count.
     * Assumes the list is sorted ascending.
     */
    public static boolean isContiguous(List<Integer> sortedModeNumbers) {
        int n = sortedModeNumbers.size();
        return n > 0 && sortedModeNumbers.get(n - 1) - sortedModeNumbers.get(0) + 1 == n;
    }

    /** Up to this many modes are printed one by one, with no run compression, as before. */
    public static final int MAX_LISTED_MODES = 5;

    /** A maximal run of this many consecutive modes or more is collapsed to "a to b". */
    public static final int RUN_COLLAPSE_MIN = 3;

    /** Above this many printed items (a run counting as one) the title is summarised. */
    public static final int MAX_LABEL_ITEMS = 8;

    /**
     * The chart-title label for a set of (1-based) mode numbers. Up to {@value #MAX_LISTED_MODES}
     * modes are listed one by one. A larger set has each maximal run of {@value #RUN_COLLAPSE_MIN}
     * or more consecutive modes printed as "a to b" and every other mode as a number, joined by
     * commas (for example "7, 11, 33 to 106" or "7 to 11, 33 to 106"). Above {@value #MAX_LABEL_ITEMS}
     * printed items the title reads "N modes between A and B, not contiguous".
     */
    public static String modeRangeLabel(List<Integer> modeNumbers) {
        if (modeNumbers.isEmpty()) {
            return "";
        }
        List<Integer> sorted = new ArrayList<>(modeNumbers);
        Collections.sort(sorted);
        if (sorted.size() <= MAX_LISTED_MODES) {
            return sorted.stream().map(String::valueOf).collect(Collectors.joining(", "));
        }
        List<String> items = compressRuns(sorted);
        if (items.size() > MAX_LABEL_ITEMS) {
            return sorted.size() + " modes between " + sorted.get(0)
                    + " and " + sorted.get(sorted.size() - 1) + ", not contiguous";
        }
        return String.join(", ", items);
    }

    /** Follows the modes on the Fluctuation Chart title when nothing is active. */
    public static final String ALL_MODES_NONE_ACTIVE = "(all modes, none active)";

    /**
     * The mode part of the Fluctuation Chart titles, from 1-based mode numbers. With an active set,
     * its {@link #modeRangeLabel}. With nothing active the curve falls back to every computed mode
     * (NMAController.determineModesToUse), so the title names the modes the curve uses, by the same
     * rule, followed by {@value #ALL_MODES_NONE_ACTIVE}. Empty when neither list holds a mode.
     *
     * @param activeModeNumbers the active set's modes (empty when nothing is active)
     * @param curveModeNumbers the modes the curve uses (read only when nothing is active)
     */
    public static String fluctuationTitleModes(List<Integer> activeModeNumbers, List<Integer> curveModeNumbers) {
        if (!activeModeNumbers.isEmpty()) {
            return modeRangeLabel(activeModeNumbers);
        }
        if (curveModeNumbers.isEmpty()) {
            return "";
        }
        return modeRangeLabel(curveModeNumbers) + " " + ALL_MODES_NONE_ACTIVE;
    }

    /**
     * The full compressed list a summarised title stands for, with no item cap: the same run
     * compression as {@link #modeRangeLabel} but never the "not contiguous" summary. Used to keep
     * the individual modes reachable (in the log) when the title summarises them.
     */
    public static String modeRangeLabelFull(List<Integer> modeNumbers) {
        if (modeNumbers.isEmpty()) {
            return "";
        }
        List<Integer> sorted = new ArrayList<>(modeNumbers);
        Collections.sort(sorted);
        if (sorted.size() <= MAX_LISTED_MODES) {
            return sorted.stream().map(String::valueOf).collect(Collectors.joining(", "));
        }
        return String.join(", ", compressRuns(sorted));
    }

    /**
     * Renders a sorted (ascending) mode-number list as items: a maximal run of
     * {@value #RUN_COLLAPSE_MIN} or more consecutive modes becomes one "a to b" item, every other
     * mode becomes its own number item (e.g. {7, 11, 33..106} to ["7", "11", "33 to 106"]). Assumes
     * the input is sorted ascending. Shared by the chart title and NMATopComponent.formatModeInfo.
     */
    public static List<String> compressRuns(List<Integer> sortedModeNumbers) {
        List<String> items = new ArrayList<>();
        int n = sortedModeNumbers.size();
        int i = 0;
        while (i < n) {
            int runStart = i;
            while (i + 1 < n && sortedModeNumbers.get(i + 1).intValue() == sortedModeNumbers.get(i).intValue() + 1) {
                i++;
            }
            int runLen = i - runStart + 1;
            if (runLen >= RUN_COLLAPSE_MIN) {
                items.add(sortedModeNumbers.get(runStart) + " to " + sortedModeNumbers.get(i));
            } else {
                for (int j = runStart; j <= i; j++) {
                    items.add(String.valueOf(sortedModeNumbers.get(j)));
                }
            }
            i++;
        }
        return items;
    }
}
