package cz.caver.nma.verify;

import static org.junit.Assert.assertEquals;
import cz.caver.nma.verify.NMAChartDatComparator.DatVerdict;
import org.junit.Test;

/**
 * Unit test for {@link NMAChartDatComparator#classifyDat}, the pure classifier
 * that decides WHAT KIND of difference a candidate {@code .dat} has against the
 * golden.
 *
 * <p>The classifier exists because the parser reads and discards the CNMV
 * per-record phase floats, so a change confined to them cannot be seen in any
 * value column. It is nevertheless a real difference, and it is exactly the
 * difference the explicit phase-ordering change could produce. The only evidence
 * of it is that every value column is bit-identical while the whole-file CRC32
 * moved, which is what {@code NON_COLUMN_BYTES_DIFFER} names.</p>
 *
 * <p>Pure primitives in, enum out: no fixture, no file, no controller. The
 * leading argument is identity: see {@link CandidateIdentityTest} for that half.</p>
 *
 * @author pierreb
 */
public class DatDifferenceVerdictTest {

    private static final long CRC_A = 3156577585L;
    private static final long CRC_B = 3935186639L;

    /** Everything agrees: the candidate reproduces the golden byte for byte. */
    @Test
    public void identicalWhenColumnsAndCrcAgree() {
        assertEquals(DatVerdict.IDENTICAL,
                NMAChartDatComparator.classifyDat(true, true, true, CRC_A, CRC_A));
    }

    /**
     * A record-count difference outranks everything else: the columns are not
     * even comparable cell for cell, so reporting a column verdict would mislead.
     */
    @Test
    public void recordCountOutranksColumnAndCrcVerdicts() {
        assertEquals(DatVerdict.RECORD_COUNT_DIFFERS,
                NMAChartDatComparator.classifyDat(true, false, false, CRC_A, CRC_B));
        assertEquals("a matching CRC cannot excuse a record-count mismatch",
                DatVerdict.RECORD_COUNT_DIFFERS,
                NMAChartDatComparator.classifyDat(true, false, true, CRC_A, CRC_A));
    }

    /** A moved value column is the headline, whatever the CRC says. */
    @Test
    public void valueColumnsOutrankTheCrcVerdict() {
        assertEquals(DatVerdict.VALUE_COLUMNS_DIFFER,
                NMAChartDatComparator.classifyDat(true, true, false, CRC_A, CRC_B));
    }

    /**
     * The case the column comparison alone cannot see: every value column is
     * bit-identical, the record count agrees, and the file still differs. For a
     * CNMV {@code .dat} the bytes that can do that are the per-record phase
     * floats, the combination's mode-number ints, and the header strings.
     */
    @Test
    public void nonColumnBytesWhenColumnsAgreeButCrcMoved() {
        assertEquals(DatVerdict.NON_COLUMN_BYTES_DIFFER,
                NMAChartDatComparator.classifyDat(true, true, true, CRC_A, CRC_B));
    }

    /**
     * The classifier must not treat CRC equality as proof on its own: identical
     * CRCs with a differing column still report the column. Guards against a
     * future reordering of the branches.
     */
    @Test
    public void crcEqualityDoesNotMaskADifferingColumn() {
        assertEquals(DatVerdict.VALUE_COLUMNS_DIFFER,
                NMAChartDatComparator.classifyDat(true, true, false, CRC_A, CRC_A));
    }

    // =====================================================================
    // Triage of a VALUE_COLUMNS_DIFFER, calibrated on measured cases.
    //
    // Amplitude, reference snapshot and wall-sway state are NOT in the .dat, so
    // no gate can check them and the commonest operator error — computing the
    // candidate at the wrong screening amplitude — arrives looking like a
    // regression. Triage reads the PATTERN instead.
    //
    // Measured against this golden:
    //   wrong amplitude    4 of 4 columns, weakest relative difference 0.489
    //   wrong tunnel       4 of 4 columns, weakest 0.520
    //   code change d3dc7bef  2 of 4 columns (radius, radiusChange), weakest 0.582
    //   one mutated byte   1 of 4 columns
    //
    // So the COLUMN COUNT is the discriminator, not the magnitude: the real code
    // change is LARGER than either parameter mismatch (0.582 vs 0.489). The
    // magnitude floor is only a safety valve so a uniform but tiny shift across
    // all four — a numerical refinement — is not shouted at as a parameter error.
    // =====================================================================
    @Test
    public void allFourColumnsMovingLargelyReadsAsAParameterMismatch() {
        assertEquals("measured wrong-amplitude case",
                NMAChartDatComparator.ColumnPattern.PARAMETER_MISMATCH_LIKELY,
                NMAChartDatComparator.classifyColumnPattern(4, 4, 0.489));
        assertEquals("measured wrong-tunnel case",
                NMAChartDatComparator.ColumnPattern.PARAMETER_MISMATCH_LIKELY,
                NMAChartDatComparator.classifyColumnPattern(4, 4, 0.520));
    }

    /**
     * The d3dc7bef radius-convention change: a genuine code change, larger than
     * either parameter mismatch, but confined to two columns. It must NOT be
     * triaged as an operator error.
     */
    @Test
    public void aSubsetOfColumnsReadsAsACodeChangeHoweverLarge() {
        assertEquals(NMAChartDatComparator.ColumnPattern.CODE_CHANGE_LIKELY,
                NMAChartDatComparator.classifyColumnPattern(2, 4, 0.582));
        assertEquals(NMAChartDatComparator.ColumnPattern.CODE_CHANGE_LIKELY,
                NMAChartDatComparator.classifyColumnPattern(1, 4, 1.999));
    }

    /** All four moving by a hair is a refinement, not a wrong parameter. */
    @Test
    public void allFourColumnsMovingSlightlyReadsAsACodeChange() {
        assertEquals(NMAChartDatComparator.ColumnPattern.CODE_CHANGE_LIKELY,
                NMAChartDatComparator.classifyColumnPattern(4, 4, 1e-9));
        assertEquals("just under the floor",
                NMAChartDatComparator.ColumnPattern.CODE_CHANGE_LIKELY,
                NMAChartDatComparator.classifyColumnPattern(4, 4, 0.099));
    }
}
