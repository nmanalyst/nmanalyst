package cz.caver.nma;

/**
 * The two readings of the SPHERE OVERLAP metric for a single sphere, computed in
 * one pass because they share every input.
 *
 * <p>
 * Both are a mean-square radial projection of the tunnel wall atoms'
 * displacement, and they differ only in whether the sphere's bulk translation
 * {@code dbar} (the mean wall displacement) is removed first:</p>
 *
 * <ul>
 * <li>{@code deformation} = (1/N) sum (rhat . (d - dbar))^2, which isolates
 * tunnel radius change and is the shipped default.</li>
 * <li>{@code total} = (1/N) sum (rhat . d)^2, which keeps rigid wall motion, so a
 * cross-section that merely shifts or sways also contributes.</li>
 * </ul>
 *
 * <p>
 * The two are not ordered. {@code total >= deformation} holds for the
 * overwhelming majority of spheres, but it is not an invariant: with
 * a_i = rhat_i . d_i and b_i = rhat_i . dbar,
 * total - deformation = (2/N) sum(a_i b_i) - (1/N) sum(b_i^2), which has no fixed
 * sign because b_i is not the mean of a_i (rhat varies per atom).</p>
 *
 * <p>
 * {@link #hasTotal()} distinguishes "the total was computed and happens to be
 * zero" from "the total is unavailable". It is false for the legacy flag compute
 * path and for cells restored from a workspace, since the binary chart format
 * carries the deformation value only. Consumers fall back to the deformation
 * value in that case.</p>
 *
 * @author pierreb
 */
public final class SphereOverlapPair {

    /**
     * A sphere with no contributing wall atoms: both variants are legitimately
     * zero, and both count as computed.
     */
    public static final SphereOverlapPair ZERO = new SphereOverlapPair(0d, 0d, true);

    private final double deformation;
    private final double total;
    private final boolean hasTotal;

    private SphereOverlapPair(double deformation, double total, boolean hasTotal) {
        this.deformation = deformation;
        this.total = total;
        this.hasTotal = hasTotal;
    }

    /**
     * Both variants, divided by the contributing atom count. Mirrors the
     * per-sphere equalization of the compute passes: a zero count yields
     * {@link #ZERO} rather than a division by zero.
     *
     * @param sumDeformation summed squared radial projection with dbar removed
     * @param sumTotal summed squared radial projection with dbar kept
     * @param validAtomCount number of wall atoms that contributed
     * @return both variants
     */
    public static SphereOverlapPair fromSums(double sumDeformation, double sumTotal, int validAtomCount) {
        if (validAtomCount == 0) {
            return ZERO;
        }
        return new SphereOverlapPair(sumDeformation / validAtomCount, sumTotal / validAtomCount, true);
    }

    /**
     * The deformation variant only, with no total available.
     *
     * @param deformation the deformation variant
     * @return a pair reporting {@link #hasTotal()} as false
     */
    public static SphereOverlapPair deformationOnly(double deformation) {
        return new SphereOverlapPair(deformation, 0d, false);
    }

    /**
     * Chooses which variant a chart displays. Lives here, on the type that models
     * the two variants, so that the rule stays pure: no controller, no chart and
     * no NetBeans runtime.
     *
     * The fallback matters: when the user asks for the total but the cell has none
     * (restored workspace, legacy compute path), showing the deformation value is
     * honest, whereas showing the unset zero would paint a flat chart.
     *
     * @param includeRigid whether the user asked to include rigid wall motion
     * @param hasTotal whether the total variant is available on the cell
     * @param total the total variant
     * @param deformation the deformation variant
     * @return the value to display
     */
    public static double selectVariant(boolean includeRigid, boolean hasTotal,
            double total, double deformation) {
        return (includeRigid && hasTotal) ? total : deformation;
    }

    /**
     * @return the bulk-translation-removed variant, the shipped default
     */
    public double getDeformation() {
        return deformation;
    }

    /**
     * @return the variant that keeps rigid wall motion. Meaningful only when
     * {@link #hasTotal()} is true.
     */
    public double getTotal() {
        return total;
    }

    /**
     * @return whether the total variant was computed for this sphere
     */
    public boolean hasTotal() {
        return hasTotal;
    }

    @Override
    public String toString() {
        return "SphereOverlapPair{deformation=" + deformation
                + ", total=" + (hasTotal ? String.valueOf(total) : "n/a") + "}";
    }
}
