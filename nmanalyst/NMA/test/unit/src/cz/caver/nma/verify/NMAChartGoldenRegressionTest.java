package cz.caver.nma.verify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import cz.caver.nma.verify.NMAChartDatComparator.ComparisonResult;
import cz.caver.nma.verify.NMAChartDatComparator.ParsedChart;
import java.io.File;
import org.junit.Assume;
import org.junit.Test;

/**
 * Fixture-driven regression test for NMA chart data. It compares a candidate
 * chart (produced by the app and copied in) against a committed golden chart,
 * using the platform-free {@link NMAChartDatComparator}. It runs without a
 * controller, a chart, or the NetBeans runtime.
 *
 * <p>The full 4096-cell chart cannot be recomputed inside a plain unit test: the
 * computation is bound to the live controller and the exported {@code .dat}
 * stores only outputs, not the per-atom displacement inputs. So this test is
 * comparison-only. The per-cell deformation arithmetic is exercised separately
 * by {@link Pass2DeformationKernelTest}.</p>
 *
 * <p>Usage: produce a candidate by loading the workspace, recomputing the CNMV at
 * amplitude 6, and saving; copy the {@code .dat} (its {@code .dat.sphere} is
 * inferred) to a path; run with
 * {@code -Dnma.candidate.dat=/abs/path/to/outp_combine-nma_tunnel_2.dat}. Without
 * that property the suite stays green: it self-checks the golden and passes. The
 * golden path can be overridden with {@code -Dnma.golden.dat}.</p>
 *
 * @author pierreb
 */
public class NMAChartGoldenRegressionTest {

    /** The committed golden, relative to the suite root (build-nma.sh cwd). */
    private static final String GOLDEN_RELATIVE_PATH
            = "NMA/test/unit/src/cz/caver/nma/verify/golden/golden_cnmv_4tpo_tun002_amp6.dat";

    /** Recorded provenance of the golden (the Task 3 gate-verified amplitude-6 CNMV). */
    private static final int GOLDEN_RECORD_COUNT = 4096;
    // Regenerated at commit d3dc7bef, when the chart path switched from the
    // algebraic sphere fit to the maximal inscribed radius. Only the .dat moved:
    // the radius and radiusChange columns changed while overlap, fluctuation and
    // the .sphere geometry stayed bit-identical, so the sphere CRC is unchanged.
    // See golden/golden_cnmv_4tpo_tun002_amp6.properties for the full note.
    private static final long GOLDEN_DAT_CRC = 3156577585L;
    private static final long GOLDEN_SPHERE_CRC = 4253687419L;

    private static final String CANDIDATE_PROPERTY = "nma.candidate.dat";
    private static final String GOLDEN_PROPERTY = "nma.golden.dat";

    /**
     * Resolves the golden {@code .dat}. Order: {@code -Dnma.golden.dat}, then the
     * suite-root relative path, then a path derived from this class's code source
     * by walking up to the module root. Returns null if none exists.
     */
    private static File resolveGolden() {
        String override = System.getProperty(GOLDEN_PROPERTY);
        if (override != null && !override.isEmpty()) {
            File f = new File(override);
            return f.isFile() ? f : null;
        }

        File fromCwd = new File(System.getProperty("user.dir"), GOLDEN_RELATIVE_PATH);
        if (fromCwd.isFile()) {
            return fromCwd;
        }

        try {
            File dir = new File(NMAChartGoldenRegressionTest.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            for (int up = 0; up < 8 && dir != null; up++) {
                File candidate = new File(dir, GOLDEN_RELATIVE_PATH);
                if (candidate.isFile()) {
                    return candidate;
                }
                dir = dir.getParentFile();
            }
        } catch (Exception ignored) {
            // fall through to null
        }
        return null;
    }

    private static File resolveCandidate() {
        String path = System.getProperty(CANDIDATE_PROPERTY);
        if (path == null || path.isEmpty()) {
            return null;
        }
        return new File(path);
    }

    /**
     * Self-integrity of the committed golden: it parses, has the expected record
     * count, and its {@code .dat} and {@code .sphere} CRC32 match the recorded
     * constants. Skips cleanly until the golden is committed.
     */
    @Test
    public void goldenSelfIntegrity() throws Exception {
        File golden = resolveGolden();
        Assume.assumeTrue("golden fixture not committed yet: " + GOLDEN_RELATIVE_PATH, golden != null);

        ParsedChart parsed = NMAChartDatComparator.parseDat(golden);
        assertEquals("golden record count", GOLDEN_RECORD_COUNT, parsed.itemCount);
        assertEquals("golden .dat CRC32", GOLDEN_DAT_CRC, NMAChartDatComparator.crc32(golden));

        File goldenSphere = new File(golden.getPath() + ".sphere");
        assertTrue("golden .sphere present next to .dat", goldenSphere.isFile());
        assertEquals("golden .sphere CRC32", GOLDEN_SPHERE_CRC, NMAChartDatComparator.crc32(goldenSphere));
    }

    /**
     * Compares a supplied candidate against the golden. Geometry is checked first:
     * a sphere mismatch means a different tunnel or reference frame and is
     * reported as such. Only then is the overlap (deformation) column checked, with
     * the full per-column diagnostic on failure. Skips cleanly when either the
     * golden or the candidate is absent.
     */
    @Test
    public void candidateMatchesGolden() throws Exception {
        File golden = resolveGolden();
        Assume.assumeTrue("golden fixture not committed yet: " + GOLDEN_RELATIVE_PATH, golden != null);

        File candidate = resolveCandidate();
        Assume.assumeTrue("no candidate supplied (set -D" + CANDIDATE_PROPERTY + "=/abs/path.dat)",
                candidate != null);
        assertTrue("candidate .dat does not exist: " + candidate, candidate.isFile());
        assertTrue("candidate .sphere missing next to .dat: " + candidate.getPath() + ".sphere",
                new File(candidate.getPath() + ".sphere").isFile());

        ComparisonResult result = NMAChartDatComparator.compare(candidate, golden);

        // Geometry first. A mismatch here means the wrong tunnel or reference frame.
        if (!result.sphereBitIdentical()) {
            fail("SPHERE geometry differs from golden: the candidate was computed on a different"
                    + " tunnel or a different reference frame. Check that the reference snapshot is"
                    + " the undeformed frame (ID 4 on the standard 4TPO tunnel_002 trajectory).\n"
                    + result.report());
        }

        // Then the overlap (deformation) column.
        if (!result.recordCountMatches || !result.overlap.bitIdentical) {
            fail("SPHERE OVERLAP (deformation) differs from golden. An overlap-only difference means"
                    + " the overlap computation changed; a control-column difference"
                    + " (radius/radiusChange/fluctuation) means a broader geometry or pipeline"
                    + " difference.\n" + result.report());
        }
    }
}
