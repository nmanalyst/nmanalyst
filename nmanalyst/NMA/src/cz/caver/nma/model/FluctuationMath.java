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

    /**
     * The chart-title label for a set of (1-based) mode numbers: "a to b" only for more than five
     * contiguous modes; otherwise the modes listed, comma separated, as for five or fewer.
     */
    public static String modeRangeLabel(List<Integer> modeNumbers) {
        if (modeNumbers.isEmpty()) {
            return "";
        }
        List<Integer> sorted = new ArrayList<>(modeNumbers);
        Collections.sort(sorted);
        int n = sorted.size();
        if (n > 5 && isContiguous(sorted)) {
            return sorted.get(0) + " to " + sorted.get(n - 1);
        }
        return sorted.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }
}
