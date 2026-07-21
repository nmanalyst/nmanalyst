package cz.caver.nma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Unit tests for the SPHERE OVERLAP value holder and its display-variant
 * selection rule ({@link SphereOverlapPair}). Both are pure, so they can be
 * exercised without a chart, controller, or NetBeans runtime.
 *
 * NMADataItem.getSphereOverlapDisplayed is the single dispatch point that feeds
 * this rule with the shared flag; it is not exercised here because touching that
 * class pulls in the platform Lookup.
 *
 * Note: no test here asserts that the total variant is greater than or equal to
 * the deformation variant. That inequality holds for the overwhelming majority
 * of spheres but is not an invariant: with a_i = rhat_i . d_i and
 * b_i = rhat_i . dbar, total - deformation = (2/N) sum(a_i b_i) - (1/N) sum(b_i^2),
 * which has no fixed sign because b_i is not the mean of a_i (rhat varies per atom).
 */
public class NMADataItemOverlapVariantTest {

    /** The selection and the divisions under test are exact, so no tolerance. */
    private static final double EXACT = 0.0;

    @Test
    public void flagOffReturnsDeformation() {
        assertEquals(0.25, SphereOverlapPair.selectVariant(false, true, 0.75, 0.25), EXACT);
    }

    @Test
    public void flagOnWithTotalReturnsTotal() {
        assertEquals(0.75, SphereOverlapPair.selectVariant(true, true, 0.75, 0.25), EXACT);
    }

    /**
     * The total variant is absent for cells restored from a workspace (the binary
     * chart format carries the deformation value only) and for the legacy flag
     * compute path. Falling back to the deformation value keeps the chart honest
     * instead of painting a flat field of zeros.
     */
    @Test
    public void flagOnWithoutTotalFallsBackToDeformation() {
        assertEquals(0.25, SphereOverlapPair.selectVariant(true, false, 0.0, 0.25), EXACT);
    }

    @Test
    public void deformationOnlyPairReportsNoTotal() {
        SphereOverlapPair pair = SphereOverlapPair.deformationOnly(0.25);
        assertFalse(pair.hasTotal());
        assertEquals(0.25, pair.getDeformation(), EXACT);
    }

    @Test
    public void fromSumsDividesBothSumsByAtomCount() {
        SphereOverlapPair pair = SphereOverlapPair.fromSums(1.0, 3.0, 4);
        assertTrue(pair.hasTotal());
        assertEquals(0.25, pair.getDeformation(), EXACT);
        assertEquals(0.75, pair.getTotal(), EXACT);
    }

    /**
     * A sphere with no contributing wall atoms yields zero for both variants, and
     * still counts as computed: both were evaluated and both are legitimately zero.
     * This must not be confused with the "total unavailable" case above.
     */
    @Test
    public void fromSumsWithNoAtomsReturnsZeroAndStillHasTotal() {
        SphereOverlapPair pair = SphereOverlapPair.fromSums(0.0, 0.0, 0);
        assertTrue(pair.hasTotal());
        assertEquals(0.0, pair.getDeformation(), EXACT);
        assertEquals(0.0, pair.getTotal(), EXACT);
    }
}
