package cz.caver.nma.verify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import cz.caver.nma.verify.NMAChartDatComparator.ComparisonResult;
import cz.caver.nma.verify.NMAChartDatComparator.ParsedChart;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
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
 * <p><b>The manifest is the single source of truth.</b> Every expected value
 * (record count, record width, file sizes, both CRC32s) is read from the
 * golden's sibling {@code .properties} manifest, not from constants here.
 * Regenerating the golden therefore means replacing the {@code .dat} and
 * {@code .dat.sphere} and updating the manifest beside them, with nothing to
 * keep in lockstep in this file. Because the manifest is load-bearing, a missing,
 * unparseable or incomplete manifest is a hard failure, never a skip.</p>
 *
 * <p>Usage: produce a candidate by loading the workspace, recomputing the CNMV at
 * amplitude 6, and saving; copy the {@code .dat} (its {@code .dat.sphere} is
 * inferred) to a path; run with
 * {@code -Dnma.candidate.dat=/abs/path/to/outp_combine-nma_tunnel_2.dat}. Without
 * that property the suite stays green: it self-checks the golden and passes. The
 * golden path can be overridden with {@code -Dnma.golden.dat}, in which case the
 * manifest is looked for beside that golden, and an override that does not resolve
 * fails rather than skipping.</p>
 *
 * @author pierreb
 */
public class NMAChartGoldenRegressionTest {

    /** The committed golden, relative to the suite root (build-nma.sh cwd). */
    private static final String GOLDEN_RELATIVE_PATH
            = "NMA/test/unit/src/cz/caver/nma/verify/golden/golden_cnmv_4tpo_tun002_amp6.dat";

    /**
     * Manifest keys this test reads. These are key NAMES, not expected values: the
     * values live in the manifest so that regenerating the golden touches the
     * fixture and the manifest only.
     */
    private static final String KEY_RECORD_COUNT = "record.count";
    private static final String KEY_RECORD_BYTES = "record.bytes";
    private static final String KEY_DAT_BYTES = "dat.bytes";
    private static final String KEY_SPHERE_BYTES = "sphere.bytes";
    private static final String KEY_DAT_CRC = "dat.crc32";
    private static final String KEY_SPHERE_CRC = "sphere.crc32";
    private static final String KEY_STRUCTURE = "structure";
    private static final String KEY_TUNNEL = "tunnel";
    private static final String KEY_REFERENCE_SNAPSHOT = "reference.snapshot.id";

    private static final String DAT_SUFFIX = ".dat";
    private static final String MANIFEST_SUFFIX = ".properties";
    private static final String SPHERE_SUFFIX = ".sphere";

    private static final String CANDIDATE_PROPERTY = "nma.candidate.dat";
    private static final String GOLDEN_PROPERTY = "nma.golden.dat";

    /**
     * Resolves the golden {@code .dat}. Order: {@code -Dnma.golden.dat}, then the
     * suite-root relative path, then a path derived from this class's code source
     * by walking up to the module root.
     *
     * <p>An override that does not resolve to a readable file is a hard failure,
     * not a skip. The caller named a specific golden, so a typo in the path must
     * not silently turn the whole regression into a no-op, and it must not quietly
     * fall back to the committed golden either. Returns null only when no override
     * was given and no golden is present, which is the one case the caller is
     * entitled to skip on.</p>
     */
    private static File resolveGolden() {
        String override = System.getProperty(GOLDEN_PROPERTY);
        if (override != null && !override.isEmpty()) {
            File f = new File(override);
            if (!f.isFile() || !f.canRead()) {
                throw new AssertionError("-D" + GOLDEN_PROPERTY + " does not resolve to a"
                        + " readable file: '" + override + "'\n  resolved to: "
                        + f.getAbsolutePath() + "\n  exists=" + f.exists()
                        + ", isFile=" + f.isFile() + ", canRead=" + f.canRead()
                        + "\nSupply a path to a golden .dat, or drop the property to use the"
                        + " committed golden at " + GOLDEN_RELATIVE_PATH + ".");
            }
            return f;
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
     * The manifest describing the given golden: the sibling file with the
     * {@code .dat} suffix replaced by {@code .properties}. Derived from the
     * resolved golden, so a {@code -Dnma.golden.dat} override brings its own
     * manifest rather than silently reusing the committed one.
     */
    private static File manifestFor(File golden) {
        String path = golden.getPath();
        if (path.endsWith(DAT_SUFFIX)) {
            path = path.substring(0, path.length() - DAT_SUFFIX.length());
        }
        return new File(path + MANIFEST_SUFFIX);
    }

    /**
     * Loads the golden's manifest, which supplies every expected value this test
     * asserts. Absent, unreadable, unparseable or key-less manifests fail loudly:
     * skipping would turn the regression into a no-op exactly when the record of
     * what the golden is has gone missing.
     */
    private static Properties loadManifest(File golden) {
        File manifest = manifestFor(golden);
        if (!manifest.isFile()) {
            throw new AssertionError("golden manifest missing: " + manifest.getPath()
                    + "\nThe manifest is the single source of truth for the golden's expected"
                    + " values (" + KEY_RECORD_COUNT + ", " + KEY_RECORD_BYTES + ", "
                    + KEY_DAT_BYTES + ", " + KEY_SPHERE_BYTES + ", " + KEY_DAT_CRC + ", "
                    + KEY_SPHERE_CRC + "). Regenerating the golden means replacing the .dat"
                    + " and .dat.sphere and updating this .properties beside them.");
        }
        Properties props = new Properties();
        try (InputStream in = new FileInputStream(manifest)) {
            props.load(in);
        } catch (IOException | IllegalArgumentException e) {
            throw new AssertionError("golden manifest unreadable or unparseable: "
                    + manifest.getPath() + " (" + e + ")");
        }
        if (props.isEmpty()) {
            throw new AssertionError("golden manifest defines no keys: " + manifest.getPath()
                    + "\nA comment-only or truncated manifest cannot describe the golden.");
        }
        return props;
    }

    /** Reads a required manifest entry, failing with the key name when it is absent. */
    private static String requireValue(Properties manifest, File golden, String key) {
        String raw = manifest.getProperty(key);
        if (raw == null || raw.trim().isEmpty()) {
            throw new AssertionError("golden manifest " + manifestFor(golden).getPath()
                    + " is missing the required key '" + key + "'."
                    + "\nThis test reads its expected values from the manifest; add the key"
                    + " there rather than hardcoding the value in the test.");
        }
        return raw.trim();
    }

    /** Reads a required manifest entry as a long, failing with the raw text when it is not one. */
    private static long requireLong(Properties manifest, File golden, String key) {
        String raw = requireValue(manifest, golden, key);
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new AssertionError("golden manifest " + manifestFor(golden).getPath()
                    + " key '" + key + "' is not an integer: '" + raw + "'");
        }
    }

    /** Reads a required manifest entry as an int, rejecting out-of-range values. */
    private static int requireInt(Properties manifest, File golden, String key) {
        long value = requireLong(manifest, golden, key);
        if (value < 0 || value > Integer.MAX_VALUE) {
            throw new AssertionError("golden manifest " + manifestFor(golden).getPath()
                    + " key '" + key + "' is out of int range: " + value);
        }
        return (int) value;
    }

    /**
     * Failure text for a golden-versus-manifest disagreement. It names the key and
     * the manifest because the fix is always on one of two sides: either the fixture
     * was replaced without updating the manifest, or the manifest was edited without
     * regenerating the fixture.
     */
    private static String mismatch(File golden, String key) {
        return "golden disagrees with its manifest on '" + key + "' ("
                + manifestFor(golden).getName() + "): the fixture was regenerated without"
                + " updating the manifest, or the manifest was edited without regenerating"
                + " the fixture.";
    }

    /**
     * Self-integrity of the committed golden against its manifest: the manifest is
     * internally consistent, the golden parses, and its record count, byte sizes and
     * both CRC32s match what the manifest records. Skips cleanly until the golden is
     * committed; does not skip for anything to do with the manifest.
     */
    @Test
    public void goldenSelfIntegrity() throws Exception {
        File golden = resolveGolden();
        Assume.assumeTrue("no -D" + GOLDEN_PROPERTY + " given and no committed golden at "
                + GOLDEN_RELATIVE_PATH, golden != null);

        Properties manifest = loadManifest(golden);
        int expectedRecordCount = requireInt(manifest, golden, KEY_RECORD_COUNT);
        int expectedRecordBytes = requireInt(manifest, golden, KEY_RECORD_BYTES);
        long expectedDatBytes = requireLong(manifest, golden, KEY_DAT_BYTES);
        long expectedSphereBytes = requireLong(manifest, golden, KEY_SPHERE_BYTES);
        long expectedDatCrc = requireLong(manifest, golden, KEY_DAT_CRC);
        long expectedSphereCrc = requireLong(manifest, golden, KEY_SPHERE_CRC);

        // The manifest has to be self-consistent before it is trusted as an oracle:
        // the fixed-width record block must fit inside the stated file size with room
        // left over for the writeUTF header the exporter always writes.
        long payloadBytes = (long) expectedRecordCount * expectedRecordBytes;
        assertTrue("golden manifest " + manifestFor(golden).getName() + " is self-inconsistent: "
                + KEY_RECORD_COUNT + " * " + KEY_RECORD_BYTES + " = " + payloadBytes
                + " does not leave room for a header inside " + KEY_DAT_BYTES + " = "
                + expectedDatBytes, payloadBytes > 0 && payloadBytes < expectedDatBytes);

        assertEquals(mismatch(golden, KEY_DAT_BYTES), expectedDatBytes, golden.length());
        assertEquals(mismatch(golden, KEY_DAT_CRC), expectedDatCrc,
                NMAChartDatComparator.crc32(golden));

        ParsedChart parsed = NMAChartDatComparator.parseDat(golden);
        assertEquals(mismatch(golden, KEY_RECORD_COUNT), expectedRecordCount, parsed.itemCount);

        File goldenSphere = new File(golden.getPath() + SPHERE_SUFFIX);
        assertTrue("golden .sphere present next to .dat: " + goldenSphere.getPath(),
                goldenSphere.isFile());
        assertEquals(mismatch(golden, KEY_SPHERE_BYTES), expectedSphereBytes, goldenSphere.length());
        assertEquals(mismatch(golden, KEY_SPHERE_CRC), expectedSphereCrc,
                NMAChartDatComparator.crc32(goldenSphere));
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
        Assume.assumeTrue("no -D" + GOLDEN_PROPERTY + " given and no committed golden at "
                + GOLDEN_RELATIVE_PATH, golden != null);

        File candidate = resolveCandidate();
        Assume.assumeTrue("no candidate supplied (set -D" + CANDIDATE_PROPERTY + "=/abs/path.dat)",
                candidate != null);
        assertTrue("candidate .dat does not exist: " + candidate, candidate.isFile());
        assertTrue("candidate .sphere missing next to .dat: " + candidate.getPath() + SPHERE_SUFFIX,
                new File(candidate.getPath() + SPHERE_SUFFIX).isFile());

        // The provenance quoted in the geometry-failure advice comes from the manifest
        // too, so it cannot go stale against the fixture it describes.
        Properties manifest = loadManifest(golden);
        String structure = requireValue(manifest, golden, KEY_STRUCTURE);
        String tunnel = requireValue(manifest, golden, KEY_TUNNEL);
        String referenceSnapshot = requireValue(manifest, golden, KEY_REFERENCE_SNAPSHOT);

        ComparisonResult result = NMAChartDatComparator.compare(candidate, golden);

        // Geometry first. A mismatch here means the wrong tunnel or reference frame.
        if (!result.sphereBitIdentical()) {
            fail("SPHERE geometry differs from golden: the candidate was computed on a different"
                    + " tunnel or a different reference frame. Check that the reference snapshot is"
                    + " the undeformed frame (ID " + referenceSnapshot + " on structure " + structure
                    + ", tunnel " + tunnel + ").\n" + result.report());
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
