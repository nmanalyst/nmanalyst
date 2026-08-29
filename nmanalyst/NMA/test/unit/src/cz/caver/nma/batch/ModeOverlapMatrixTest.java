package cz.caver.nma.batch;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.structure.primary.Atom;
import cz.caver.nma.model.NMA;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The per-scan mode self-overlap matrix: are the six modes being combined
 * actually independent directions at the reference?
 *
 * <p>WHAT THE DIAGNOSTIC CLAIMS, AND WHAT IT DOES NOT. It is a self-overlap of
 * the reference eigenvectors against each other, computed once before any sweep.
 * It is NOT a decay measurement — nothing is compared against a displaced
 * geometry and no mode is recomputed along the trajectory. A clean matrix says
 * the decomposition is orthonormal where it was computed; it says nothing about
 * whether the modes remain meaningful at amplitude.</p>
 *
 * <p>WHY THE DIAGONAL IS REPORTED RAW. {@code initModeAtomMapFromVectors} copies
 * eigenvector components verbatim and normalises nothing, so whether the stored
 * vectors are unit length is a property of the decomposition library, not of this
 * codebase. Rescaling the diagonal to 1.0 would hide exactly the fact worth
 * knowing. The matrix therefore returns raw dot products; the log divides the
 * off-diagonals by {@code sqrt(d_i d_j)} so they stay bounded whatever the scale.
 * These tests pin both halves of that contract.</p>
 *
 * @author pierreb
 */
public class ModeOverlapMatrixTest {

    private static final int ATOMS = 4;

    /**
     * Loose enough for float, deliberately. {@code initModeAtomMapFromVectors}
     * casts each component to {@code float} before storing it, so a perfectly
     * orthonormal double matrix comes back with a diagonal of 1.0000000476837165
     * rather than 1.0. That ~5e-8 is the storage type, not the decomposition, and
     * the production log prints six decimals for the same reason: a diagonal that
     * reads 1.000000 is as close to unity as this representation can report.
     */
    private static final double TOL = 1e-6;

    /**
     * Orthonormal columns: the diagonal is exactly 1 and every off-diagonal
     * exactly 0. This is what a healthy Cα-only elastic-network decomposition
     * should produce, since its eigenvectors span the same space they are
     * measured in — there is no filtering step that could break orthogonality.
     */
    @Test
    public void orthonormalModesGiveAUnitDiagonalAndZeroOffDiagonals() throws Exception {
        // Three modes over four atoms (12 components). Columns 0 and 1 are an
        // orthonormal pair that overlaps in support, so the zero is a genuine
        // cancellation rather than disjoint components. Column 2 is elsewhere.
        double[][] eigen = new double[3 * ATOMS][3];
        double s = 1.0 / Math.sqrt(2.0);
        eigen[0][0] = s;
        eigen[3][0] = s;      // mode 0 = (a0.x + a1.x)/sqrt2
        eigen[0][1] = s;
        eigen[3][1] = -s;     // mode 1 = (a0.x - a1.x)/sqrt2
        eigen[7][2] = 1.0;    // mode 2 = a2.y

        double[][] m = SignScanBatch.modeOverlapMatrix(modes(eigen, 3));

        for (int i = 0; i < 3; i++) {
            assertEquals("diagonal " + i, 1.0, m[i][i], TOL);
        }
        assertEquals("modes 0-1 overlap in support and must still cancel",
                0.0, m[0][1], TOL);
        assertEquals(0.0, m[0][2], TOL);
        assertEquals(0.0, m[1][2], TOL);
    }

    /**
     * The matrix is symmetric — the same pair read either way round. Cheap to
     * assert and it catches an index transposition in the double loop, which
     * would otherwise show up as a plausible but wrong off-diagonal.
     */
    @Test
    public void theMatrixIsSymmetric() throws Exception {
        double[][] eigen = new double[3 * ATOMS][3];
        eigen[0][0] = 0.6;
        eigen[1][0] = 0.8;
        eigen[0][1] = 0.8;
        eigen[4][1] = 0.6;
        eigen[8][2] = 1.0;

        double[][] m = SignScanBatch.modeOverlapMatrix(modes(eigen, 3));
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                assertEquals(i + "," + j, m[i][j], m[j][i], 0.0);
            }
        }
    }

    /**
     * A deliberately non-orthogonal pair must register. Without this the suite
     * would pass on a matrix that returned zeros unconditionally.
     */
    @Test
    public void nonOrthogonalModesRegisterAnOffDiagonal() throws Exception {
        double[][] eigen = new double[3 * ATOMS][2];
        eigen[0][0] = 1.0;                       // mode 0 = a0.x
        eigen[0][1] = 0.6;
        eigen[1][1] = 0.8;                       // mode 1 = 0.6 a0.x + 0.8 a0.y

        double[][] m = SignScanBatch.modeOverlapMatrix(modes(eigen, 2));

        assertEquals(1.0, m[0][0], TOL);
        assertEquals(1.0, m[1][1], TOL);
        double cosine = m[0][1] / Math.sqrt(m[0][0] * m[1][1]);
        assertEquals("cos of the angle between them", 0.6, cosine, TOL);
    }

    /**
     * The scale contract. Multiply one mode by three: its raw diagonal becomes
     * nine — visible, not hidden — while the cosine the log reports is unchanged.
     * That is the whole reason the matrix is returned unnormalised.
     */
    @Test
    public void theDiagonalReportsScaleWhileTheCosineStaysBounded() throws Exception {
        double[][] eigen = new double[3 * ATOMS][2];
        eigen[0][0] = 3.0;                       // mode 0, three times unit length
        eigen[0][1] = 0.6;
        eigen[1][1] = 0.8;

        double[][] m = SignScanBatch.modeOverlapMatrix(modes(eigen, 2));

        assertEquals("raw scale is reported, not normalised away", 9.0, m[0][0], TOL);
        assertEquals(1.0, m[1][1], TOL);
        double cosine = m[0][1] / Math.sqrt(m[0][0] * m[1][1]);
        assertEquals("bounded regardless of the stored scale", 0.6, cosine, TOL);
        assertTrue(Math.abs(cosine) <= 1.0 + TOL);
    }

    /** No modes, or a mode with no eigenvector map: no matrix, no exception. */
    @Test
    public void missingInputYieldsNullRatherThanThrowing() throws Exception {
        assertNull(SignScanBatch.modeOverlapMatrix(null));
        assertNull(SignScanBatch.modeOverlapMatrix(new ArrayList<NMA>()));
        assertNull("a mode that was never initialised has an empty map",
                SignScanBatch.modeOverlapMatrix(Arrays.<NMA>asList(new NMA(0, 0, null))));
    }

    // =====================================================================
    // Fixture
    // =====================================================================
    /**
     * {@code count} modes sharing one atom list, exactly as production does: the
     * controller passes the SAME {@code caAtomListFilter} to every mode, so the
     * maps share their keys by identity and a per-atom lookup is unambiguous.
     */
    private static List<NMA> modes(double[][] eigen, int count) throws IncompleteDataException {
        List<Atom> atoms = new ArrayList<>(ATOMS);
        for (int i = 0; i < ATOMS; i++) {
            Atom atom = new Atom();
            // Atom.equals compares id and hashCode mixes serialNumber and name.
            // Four default-constructed atoms are therefore ONE map key, and the
            // whole fixture silently collapses to a single zero vector. Found
            // exactly that way; the same trap as the alpha-carbon flag in the
            // oracle harness.
            atom.setId(i + 1);
            atom.setSerialNumber(i + 1);
            atom.setName("CA" + i);
            atoms.add(atom);
        }
        List<NMA> out = new ArrayList<>(count);
        for (int number = 0; number < count; number++) {
            NMA mode = new NMA(number, number, null);
            mode.initModeAtomMapFromVectors(eigen, atoms);
            out.add(mode);
        }
        return out;
    }
}
