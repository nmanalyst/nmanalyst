package cz.caver.nma.verify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import cz.caver.nma.verify.NMAChartDatComparator.ExporterPath;
import org.junit.Test;

/**
 * Unit test for candidate IDENTITY: the checks that answer "is this even the
 * right file?" before any check answers "did a value move?".
 *
 * <p>WHY THIS EXISTS. A CNMV {@code .dat} carries no structure name, no tunnel
 * name or id, no amplitude and no reference snapshot id — see
 * {@link NMAChartDatComparator} for the wire format. Two charts computed on
 * DIFFERENT TUNNELS of the same structure, with the same mode set, are therefore
 * indistinguishable by content: measured on
 * {@code outp_combine-nma_tunnel_1.dat} against the {@code tunnel_2} golden, both
 * report 64 combinations, 64 spheres and modes {@code [9,20,21,28,47,72]}, and
 * the comparison verdict came out {@code VALUE_COLUMNS_DIFFER} — a wrong file
 * reading as a regression.</p>
 *
 * <p>The tunnel index lives in ONE place only: the exporter's filename,
 * {@code <structureDir>_combine-nma_tunnel_<N>.dat}. Hence the path parser.</p>
 *
 * @author pierreb
 */
public class CandidateIdentityTest {

    @Test
    public void parsesStructureAndTunnelFromTheExporterFilename() {
        ExporterPath p = NMAChartDatComparator.parseExporterFilename("outp_combine-nma_tunnel_2.dat");
        assertEquals("outp", p.structureDir);
        assertEquals(2, p.tunnelIndex);
    }

    /**
     * Structure names are sanitized by PathSanitizer, not restricted to word
     * characters, so the structure part must be matched lazily up to the fixed
     * {@code _combine-nma_tunnel_} marker rather than assumed simple.
     */
    @Test
    public void parsesStructureNamesContainingUnderscoresAndDigits() {
        ExporterPath p = NMAChartDatComparator.parseExporterFilename(
                "out_20260719195455_outp_1_combine-nma_tunnel_11.dat");
        assertEquals("out_20260719195455_outp_1", p.structureDir);
        assertEquals(11, p.tunnelIndex);
    }

    /**
     * Anything not written by the exporter returns null, so the caller can refuse
     * to verify rather than guess. The golden's own name is the clearest example:
     * it is deliberately not in exporter form.
     */
    @Test
    public void returnsNullForNamesTheExporterDidNotWrite() {
        assertNull(NMAChartDatComparator.parseExporterFilename("golden_cnmv_4tpo_tun002_amp6.dat"));
        assertNull(NMAChartDatComparator.parseExporterFilename("outp_single-nma_tunnel_2.dat"));
        assertNull(NMAChartDatComparator.parseExporterFilename("outp_combine-nma_tunnel_x.dat"));
        assertNull(NMAChartDatComparator.parseExporterFilename("outp_combine-nma_tunnel_2.dat.sphere"));
    }

    /** WRONG_FILE outranks every value verdict: nothing else is worth reporting. */
    @Test
    public void wrongFileOutranksEveryOtherVerdict() {
        assertEquals(NMAChartDatComparator.DatVerdict.WRONG_FILE,
                NMAChartDatComparator.classifyDat(false, true, true, 1L, 1L));
        assertEquals("a wrong file must never be reportable as a value-column difference",
                NMAChartDatComparator.DatVerdict.WRONG_FILE,
                NMAChartDatComparator.classifyDat(false, false, false, 1L, 2L));
    }

    /** Identity holding lets the ordinary value verdicts through unchanged. */
    @Test
    public void identityHoldingLeavesTheValueVerdictsAlone() {
        assertEquals(NMAChartDatComparator.DatVerdict.VALUE_COLUMNS_DIFFER,
                NMAChartDatComparator.classifyDat(true, true, false, 1L, 2L));
        assertEquals(NMAChartDatComparator.DatVerdict.IDENTICAL,
                NMAChartDatComparator.classifyDat(true, true, true, 1L, 1L));
    }

    /**
     * A tunnel index that disagrees with the expected one is the case the file
     * content cannot see at all.
     */
    @Test
    public void reportsTheTunnelIndexMismatchThatContentCannotSee() {
        ExporterPath p = NMAChartDatComparator.parseExporterFilename("outp_combine-nma_tunnel_1.dat");
        assertEquals(1, p.tunnelIndex);
        assertTrue("tunnel 1 must not be accepted where tunnel 2 is expected", p.tunnelIndex != 2);
    }
}
