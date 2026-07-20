package cz.caver.nma.verify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import cz.caver.nma.SphereOverlapPair;
import org.junit.Test;

/**
 * Unit test for the SPHERE OVERLAP Pass-2 deformation arithmetic, fully
 * automated with no app.
 *
 * <p><b>Coverage boundary, stated plainly.</b> The production method
 * {@code NMAController.calculateSphereOverlapCleanPair} cannot be constructed in
 * a plain unit test: it reads {@code getSphereAtomMap()}, resolves a snapshot id
 * via {@code getActiveInitialStructureSnapshotIdByStruct(...)}, and iterates live
 * {@code Atom} objects ({@code getResidue().isAminoAcid()}, {@code getId()},
 * {@code getPosition(snapId)}) off a live controller and structure. So this test
 * exercises the lowest isolable pieces:</p>
 *
 * <ul>
 * <li>the production averaging tail {@link SphereOverlapPair#fromSums} directly
 * (this is the real code the compute path calls to turn summed squares into the
 * per-sphere mean), and</li>
 * <li>a hand-verified reference of the Pass-2 projection arithmetic
 * ({@link #referencePass2}) that mirrors the production loop operation for
 * operation (float per-atom deltas, a float per-sphere mean, a float radial dot
 * widened to double, squared, then divided through the same
 * {@code fromSums}).</li>
 * </ul>
 *
 * <p>What is NOT covered here, and is covered instead end-to-end by the live
 * pipeline plus {@link NMAChartGoldenRegressionTest}: the platform data
 * marshalling (amino-acid filtering, snapshot resolution, sphere-to-atom
 * mapping) and the exact production bit-identity, which the Task 3 CRC gate
 * already proved for the shipping build.</p>
 *
 * @author pierreb
 */
public class Pass2DeformationKernelTest {

    /** These values are exactly representable, so bit-equality is the right assertion. */
    private static final double EXACT = 0.0;

    /**
     * Faithful reference of the Pass-2 arithmetic. Given, per wall atom, the
     * undeformed original position, the displaced position, and the undeformed
     * outward radial unit vector, it removes the per-sphere mean displacement,
     * projects onto the radial direction, squares, and averages, returning both
     * the deformation variant (mean removed) and the total variant (mean kept).
     * Types and operation order mirror the production loop: float per-atom
     * deltas, a float mean cast from a double sum, a float radial dot widened to
     * double, and the shared {@link SphereOverlapPair#fromSums} tail.
     *
     * @param original per-atom undeformed position [x,y,z]
     * @param displaced per-atom displaced position [x,y,z]
     * @param rhatUnit per-atom undeformed outward radial unit vector [x,y,z]
     * @return the deformation and total variants
     */
    private static SphereOverlapPair referencePass2(float[][] original, float[][] displaced,
            float[][] rhatUnit) {
        int n = original.length;
        if (n == 0) {
            return SphereOverlapPair.fromSums(0.0, 0.0, 0);
        }

        double mxSum = 0.0;
        double mySum = 0.0;
        double mzSum = 0.0;
        for (int i = 0; i < n; i++) {
            mxSum += displaced[i][0] - original[i][0];
            mySum += displaced[i][1] - original[i][1];
            mzSum += displaced[i][2] - original[i][2];
        }
        final float meanDx = (float) (mxSum / n);
        final float meanDy = (float) (mySum / n);
        final float meanDz = (float) (mzSum / n);

        double sum = 0.0;
        double sumTotal = 0.0;
        for (int i = 0; i < n; i++) {
            float dx = displaced[i][0] - original[i][0];
            float dy = displaced[i][1] - original[i][1];
            float dz = displaced[i][2] - original[i][2];
            float rx = rhatUnit[i][0];
            float ry = rhatUnit[i][1];
            float rz = rhatUnit[i][2];

            float defDot = rx * (dx - meanDx) + ry * (dy - meanDy) + rz * (dz - meanDz);
            double radial = defDot;
            sum += radial * radial;

            float totDot = rx * dx + ry * dy + rz * dz;
            double radialTotal = totDot;
            sumTotal += radialTotal * radialTotal;
        }
        return SphereOverlapPair.fromSums(sum, sumTotal, n);
    }

    /**
     * Two orthogonal wall atoms. Displacements (2,0,0) and (0,4,0), radial units
     * (1,0,0) and (0,1,0). Mean = (1,2,0). Deformation: (1)^2 + (2)^2 = 5 over 2
     * = 2.5. Total: (2)^2 + (4)^2 = 20 over 2 = 10.
     */
    @Test
    public void radialDeformationAndTotalTwoAtoms() {
        float[][] original = {{0, 0, 0}, {0, 0, 0}};
        float[][] displaced = {{2, 0, 0}, {0, 4, 0}};
        float[][] rhat = {{1, 0, 0}, {0, 1, 0}};

        SphereOverlapPair pair = referencePass2(original, displaced, rhat);
        assertTrue(pair.hasTotal());
        assertEquals(2.5, pair.getDeformation(), EXACT);
        assertEquals(10.0, pair.getTotal(), EXACT);
    }

    /**
     * Pure rigid translation: every atom moves by (3,0,0). The mean equals that
     * translation, so the deformation variant is exactly zero, while the total
     * variant keeps it: radial units (1,0,0) and (0,1,0) give (3)^2 + (0)^2 = 9
     * over 2 = 4.5. This is the deformation-vs-total distinction in one case.
     */
    @Test
    public void pureTranslationDeformationZeroTotalPositive() {
        float[][] original = {{0, 0, 0}, {0, 0, 0}};
        float[][] displaced = {{3, 0, 0}, {3, 0, 0}};
        float[][] rhat = {{1, 0, 0}, {0, 1, 0}};

        SphereOverlapPair pair = referencePass2(original, displaced, rhat);
        assertTrue(pair.hasTotal());
        assertEquals(0.0, pair.getDeformation(), EXACT);
        assertEquals(4.5, pair.getTotal(), EXACT);
    }

    /**
     * A sphere with no wall atoms yields zero for both variants, and both still
     * count as computed. This exercises the same production zero-count guard the
     * compute path relies on.
     */
    @Test
    public void zeroAtomsBothZero() {
        SphereOverlapPair pair = referencePass2(new float[0][], new float[0][], new float[0][]);
        assertTrue(pair.hasTotal());
        assertEquals(0.0, pair.getDeformation(), EXACT);
        assertEquals(0.0, pair.getTotal(), EXACT);
    }

    /**
     * The production averaging tail directly: summed squares divided by the atom
     * count. This is the exact call the compute path makes at the end of Pass 2.
     */
    @Test
    public void productionFromSumsAveragesBothColumns() {
        SphereOverlapPair pair = SphereOverlapPair.fromSums(5.0, 20.0, 2);
        assertTrue(pair.hasTotal());
        assertEquals(2.5, pair.getDeformation(), EXACT);
        assertEquals(10.0, pair.getTotal(), EXACT);
    }
}
