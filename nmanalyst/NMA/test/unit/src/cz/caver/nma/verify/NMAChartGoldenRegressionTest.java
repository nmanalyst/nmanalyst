package cz.caver.nma.verify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import cz.caver.nma.verify.NMAChartDatComparator.ComparisonResult;
import cz.caver.nma.verify.NMAChartDatComparator.ParsedChart;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.List;
import java.util.Properties;
import org.junit.Assume;
import org.junit.AssumptionViolatedException;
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
 * fails rather than skipping. A missing committed golden fails too: it is a tracked
 * fixture, so its absence is a repository defect, not an environmental one.</p>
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

    /**
     * Machine-readable identity keys, as opposed to the prose {@code structure}
     * and {@code tunnel} keys which are for humans.
     *
     * <p>These exist because a CNMV {@code .dat} carries NO structure name and NO
     * tunnel id anywhere in its bytes. The only place the tunnel identity lives is
     * the exporter's filename, so the candidate's PATH has to be validated, and
     * these are what it is validated against.</p>
     */
    private static final String KEY_STRUCTURE_DIR = "structure.dir";
    private static final String KEY_TUNNEL_INDEX = "tunnel.index";

    private static final String DAT_SUFFIX = ".dat";
    private static final String MANIFEST_SUFFIX = ".properties";
    private static final String SPHERE_SUFFIX = ".sphere";

    private static final String CANDIDATE_PROPERTY = "nma.candidate.dat";
    private static final String GOLDEN_PROPERTY = "nma.golden.dat";

    /**
     * Opt-in strictness: with {@code -Dnma.candidate.required=true} an absent
     * candidate FAILS instead of skipping.
     *
     * <p>Why this is opt-in rather than the default: {@code MODULE=NMA bash
     * build-nma.sh test} is the routine compile-and-test command, run many times
     * a day with no candidate in hand. A permanently red suite is one nobody
     * reads. So the default run is green but LOUD (see
     * {@link #warnComparisonDidNotRun}), and this flag is what a release gate or
     * a deliberate verification run sets to make the absence fatal.</p>
     */
    private static final String CANDIDATE_REQUIRED_PROPERTY = "nma.candidate.required";

    /**
     * Whole-workspace mode: point at a {@code .cws} and let the test find the
     * right chart itself. Takes precedence over {@link #CANDIDATE_PROPERTY}.
     */
    private static final String CANDIDATE_WORKSPACE_PROPERTY = "nma.candidate.workspace";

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

    /**
     * The single decision point for "there is no golden to compare against". Takes
     * the already-resolved file so the decision can be exercised by a test without
     * the committed fixture having to be moved out of the way; see
     * {@link #missingGoldenFailsRatherThanSkipping}.
     *
     * <p>FAILS, never skips. The golden is a COMMITTED fixture, so an absence means
     * it was deleted, renamed or never checked out — a repository defect, not the
     * environmental condition an {@code Assume} is for. Skipping would be silent in
     * both channels a reader has: JUnit4 counts an assumption-skipped test inside
     * {@code OK (N tests)}, so the executed count does not move, and nothing is
     * printed unless someone asks for it. The suite would report green having
     * verified nothing.</p>
     *
     * <p>This is the same rule {@link #resolveGolden} already applies to a
     * {@code -Dnma.golden.dat} that does not resolve, and for the same reason: a
     * golden that is not there must not quietly turn the regression into a no-op.
     * A deleted tracked fixture is that defect with a worse cause, so it is not
     * treated more leniently than a typo in a path.</p>
     *
     * <p>It matters most in {@link #candidateMatchesGolden}, which calls this
     * BEFORE resolving the candidate: skipping there would step over
     * {@link #CANDIDATE_REQUIRED_PROPERTY} — the release gate that exists to make
     * an absent comparison fatal — and report green from the one run that was meant
     * to guarantee otherwise.</p>
     */
    private static File requireGolden(File resolved) {
        if (resolved != null) {
            return resolved;
        }
        String banner
                = "\n"
                + "################################################################################\n"
                + "#  NMA GOLDEN FIXTURE IS MISSING - THIS IS A REPOSITORY DEFECT                 #\n"
                + "#                                                                              #\n"
                + "#  The committed golden .dat was not found, so the chart regression has        #\n"
                + "#  nothing to compare against and nothing to self-check.                       #\n"
                + "#                                                                              #\n"
                + "#  This FAILS rather than skipping. The fixture is tracked, so its absence     #\n"
                + "#  means it was deleted, renamed or never checked out - not an environmental   #\n"
                + "#  condition. A skip would leave the suite reporting OK (N tests) having       #\n"
                + "#  verified nothing, with the executed count unchanged.                        #\n"
                + "#                                                                              #\n"
                + "#  Restore the fixture, or name another one:                                   #\n"
                + "#    GOLDEN=/abs/path/other_golden.dat MODULE=NMA bash build-nma.sh test       #\n"
                + "################################################################################\n"
                + "  expected, relative to the suite root: " + GOLDEN_RELATIVE_PATH + "\n"
                + "  suite root (user.dir):                " + System.getProperty("user.dir") + "\n";
        System.err.println(banner);

        throw new AssertionError("golden fixture missing: no -D" + GOLDEN_PROPERTY + " was given"
                + " and no committed golden was found at " + GOLDEN_RELATIVE_PATH
                + "\n  searched: '" + System.getProperty("user.dir") + "' (user.dir), then up to"
                + " eight directories above this class's code source."
                + "\nThe golden is a committed fixture, so this is a repository defect rather than"
                + " an environmental one, and it fails rather than skipping: a skip counts inside"
                + " JUnit's OK (N tests) line, so the suite would report green having compared and"
                + " self-checked nothing. Restore the fixture, or name another with -D"
                + GOLDEN_PROPERTY + "=/abs/path/other_golden.dat.");
    }

    private static File resolveCandidate() {
        String path = System.getProperty(CANDIDATE_PROPERTY);
        if (path == null || path.isEmpty()) {
            return null;
        }
        return new File(path);
    }

    /**
     * Resolves the candidate out of a whole workspace, so the path never has to be
     * picked by hand.
     *
     * <p>RESOLUTION RULE: extract every {@code *_combine-nma_tunnel_*.dat} the
     * workspace holds, then select the ONE whose structure directory and tunnel
     * index equal the manifest's {@code structure.dir} and {@code tunnel.index}.
     * A workspace holding several structures is therefore never ambiguous — the
     * manifest says which one is wanted. No match, or more than one, is a hard
     * failure listing every chart that WAS found.</p>
     *
     * <p>Accepts a {@code .cws}, a directory holding an extracted {@code data}
     * member, or a directory already containing the structure directories.</p>
     */
    private static File resolveCandidateFromWorkspace(File golden, Properties manifest)
            throws IOException {
        String path = System.getProperty(CANDIDATE_WORKSPACE_PROPERTY);
        if (path == null || path.isEmpty()) {
            return null;
        }
        File workspace = new File(path);
        if (!workspace.exists()) {
            throw new AssertionError("-D" + CANDIDATE_WORKSPACE_PROPERTY
                    + " does not exist: " + workspace.getAbsolutePath());
        }

        String structureDir = requireValue(manifest, golden, KEY_STRUCTURE_DIR);
        int tunnelIndex = requireInt(manifest, golden, KEY_TUNNEL_INDEX);

        File extractDir = Files.createTempDirectory("nma-candidate").toFile();
        extractDir.deleteOnExit();
        List<NMAChartDatComparator.WorkspaceChart> charts
                = NMAChartDatComparator.extractCharts(workspace, extractDir);

        NMAChartDatComparator.WorkspaceChart chart;
        try {
            chart = NMAChartDatComparator.selectChart(charts, structureDir, tunnelIndex);
        } catch (IOException e) {
            throw new AssertionError("cannot resolve a candidate from "
                    + workspace.getAbsolutePath() + ": " + e.getMessage()
                    + "\nExpected structure.dir='" + structureDir + "' tunnel.index="
                    + tunnelIndex + " from " + manifestFor(golden).getName() + ".", e);
        }
        System.err.println("Resolved candidate from workspace: " + chart.entryPath);
        return chart.datFile;
    }

    /**
     * Announces on stderr that the comparison did NOT run, then either fails or
     * skips depending on {@link #CANDIDATE_REQUIRED_PROPERTY}.
     *
     * <p>A green suite that compared nothing is worse than no suite: the run
     * prints {@code OK (N tests)} and the reader concludes the chart values are
     * unchanged when in fact nothing was read. The banner exists so that
     * conclusion cannot be drawn by accident, and it is printed here rather than
     * only in the shell wrapper so it survives running JUnit directly.</p>
     */
    private static void warnComparisonDidNotRun() {
        String banner
                = "\n"
                + "################################################################################\n"
                + "#  NMA GOLDEN CHART COMPARISON DID NOT RUN                                      #\n"
                + "#                                                                              #\n"
                + "#  No candidate .dat was supplied, so NO chart value was compared against the   #\n"
                + "#  golden. A passing run does NOT mean the chart data is unchanged.             #\n"
                + "#                                                                              #\n"
                + "#  To actually compare:                                                        #\n"
                + "#    CANDIDATE=/abs/path/outp_combine-nma_tunnel_2.dat \\                        #\n"
                + "#      MODULE=NMA bash build-nma.sh test                                        #\n"
                + "#                                                                              #\n"
                + "#  To make the absence fatal (release gate): CANDIDATE_REQUIRED=1               #\n"
                + "################################################################################\n";
        System.err.println(banner);

        if (Boolean.parseBoolean(System.getProperty(CANDIDATE_REQUIRED_PROPERTY))) {
            throw new AssertionError("-D" + CANDIDATE_REQUIRED_PROPERTY + " is set, but no -D"
                    + CANDIDATE_PROPERTY + " was given, so the golden comparison could not run."
                    + " Supply a candidate .dat or drop the requirement.");
        }
        Assume.assumeTrue("no candidate supplied (set -D" + CANDIDATE_PROPERTY + "=/abs/path.dat)",
                false);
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

    private static final String KEY_AMPLITUDE = "amplitude";
    private static final String KEY_MODES = "modes";
    private static final String KEY_OVERLAP_VARIANT = "overlap.variant";

    /**
     * The parameters the golden was computed at, formatted for a human to check by
     * eye. Appended to EVERY failure message.
     *
     * <p>WHY. Three of these — amplitude, reference snapshot, wall-sway state —
     * are NOT written to the {@code .dat}, so no gate can verify them. The best
     * the harness can do is put them in front of the operator at the moment a
     * failure appears, so a parameter mismatch can be recognised without opening
     * the manifest. Every value is read from the manifest, so it cannot drift
     * from the fixture it describes.</p>
     */
    private static String goldenParameters(Properties manifest, File golden) {
        return "\nThe golden was computed at these parameters — check the candidate against them:"
                + "\n  structure          " + optional(manifest, KEY_STRUCTURE_DIR)
                + "   (" + optional(manifest, KEY_STRUCTURE) + ")"
                + "\n  tunnel             " + optional(manifest, KEY_TUNNEL_INDEX)
                + "   (" + optional(manifest, KEY_TUNNEL) + ")"
                + "\n  modes              " + optional(manifest, KEY_MODES) + "   (as displayed in the UI)"
                + "\n  SCREENING amplitude " + optional(manifest, KEY_AMPLITUDE)
                + "   (the SNMV slider; the CNMV conformer amplitude does NOT affect the chart)"
                + "\n  reference snapshot " + optional(manifest, KEY_REFERENCE_SNAPSHOT)
                + "\n  wall sway          " + optional(manifest, KEY_OVERLAP_VARIANT)
                + "\nThe first three are checkable from the file; the last three are NOT stored in"
                + " the .dat and can only be confirmed by how the candidate was computed."
                + "\n  (from " + manifestFor(golden).getName() + ")";
    }

    /**
     * The headline sentence for a value-column difference: is this an operator
     * error or a code change? See
     * {@link NMAChartDatComparator#classifyColumnPattern} for the calibration.
     */
    private static String triage(ComparisonResult result) {
        if (result.columnPattern() == NMAChartDatComparator.ColumnPattern.PARAMETER_MISMATCH_LIKELY) {
            return "TRIAGE: ALL FOUR columns moved, and substantially. This pattern is far more"
                    + " consistent with a PARAMETER MISMATCH than with a code regression — the"
                    + " candidate was very likely computed at different settings than the golden."
                    + "\n  Check these three first, in this order. NONE of them is stored in the"
                    + " .dat, so no gate can verify them for you:"
                    + "\n    1. SCREENING amplitude (the SNMV slider) — the commonest error;"
                    + " computing at 7 against a golden at 6 produces exactly this pattern."
                    + "\n    2. Reference snapshot — it must be the undeformed frame."
                    + "\n    3. Wall-sway state — the golden is the deformation variant."
                    + "\n  IF ALL THREE CHECK OUT, this triage is wrong: treat the difference as a"
                    + " REGRESSION despite the pattern, and investigate the code. The triage reads"
                    + " a shape, not a fact — a code change that genuinely moved all four columns"
                    + " substantially would land here too, and this line is the way out of that"
                    + " blind spot.\n";
        }
        return "TRIAGE: the difference is confined to a subset of columns (or is uniform but"
                + " slight). This pattern is consistent with a GENUINE CODE CHANGE and should be"
                + " treated as a regression until explained. A parameter mismatch moves every"
                + " column at once; this did not.\n";
    }

    /** A manifest value for display, never failing: this is diagnostic text, not an oracle. */
    private static String optional(Properties manifest, String key) {
        String raw = manifest.getProperty(key);
        return (raw == null || raw.trim().isEmpty()) ? "<not in manifest>" : raw.trim();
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
     * HARNESS SELF-CHECK. An unresolvable golden must FAIL, never skip.
     *
     * <p>The golden is a COMMITTED fixture, so its absence is a repository defect —
     * deleted, renamed, or never checked out — and not the environmental condition
     * an {@code Assume} exists to express. A skip here would be invisible twice
     * over: JUnit4 counts an assumption-skipped test inside its {@code OK (N
     * tests)} line, so the executed count does not move, and nothing is printed for
     * a reader who is not already looking. The suite would report green having
     * verified nothing — which has happened in this suite before.</p>
     *
     * <p>The same helper guards {@link #candidateMatchesGolden}, where the stakes
     * are higher still: it runs BEFORE the candidate is resolved, so a skip there
     * would defeat {@link #CANDIDATE_REQUIRED_PROPERTY} — the release gate whose
     * whole purpose is to make an absent comparison fatal — without ever reaching
     * the check that enforces it.</p>
     *
     * <p>The throwable is captured rather than caught around a {@code fail()}: a
     * {@code catch (AssertionError)} wrapped round the call would swallow the very
     * {@code fail()} that reports the helper threw nothing at all.</p>
     *
     * <p>{@code System.err} is redirected for the duration, for two reasons. It
     * keeps this test's deliberate absence from printing the REPOSITORY DEFECT
     * banner on every healthy run — a false alarm in a green run is how a reader is
     * taught to skip past the real one. And it turns the announcement into
     * something asserted rather than merely hoped for.</p>
     */
    @Test
    public void missingGoldenFailsRatherThanSkipping() throws Exception {
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        PrintStream savedErr = System.err;
        Throwable thrown = null;
        System.setErr(new PrintStream(captured, true, "UTF-8"));
        try {
            requireGolden(null);
        } catch (Throwable t) {
            thrown = t;
        } finally {
            System.setErr(savedErr);
        }

        String announced = captured.toString("UTF-8");
        assertTrue("the absence must be ANNOUNCED on stderr, not only thrown: the banner is what"
                + " survives a runner that reports a failure count and little else (stderr was: '"
                + announced + "')",
                announced.contains("NMA GOLDEN FIXTURE IS MISSING"));
        assertTrue("the banner must name the path it looked for", announced.contains(GOLDEN_RELATIVE_PATH));

        assertNotNull("an absent golden must not be accepted silently", thrown);
        assertFalse("an absent golden must FAIL, not skip: the fixture is committed, so its"
                + " absence is a repository defect, and an assumption-skip leaves the suite"
                + " green having compared nothing (was: " + thrown + ")",
                thrown instanceof AssumptionViolatedException);
        assertTrue("expected an AssertionError, got " + thrown, thrown instanceof AssertionError);
        assertTrue("the failure must name the fixture it could not find, so the defect can be"
                + " repaired without reading this test's source (was: "
                + String.valueOf(thrown.getMessage()) + ")",
                String.valueOf(thrown.getMessage()).contains(GOLDEN_RELATIVE_PATH));
    }

    /**
     * The other half of the contract: a golden that DID resolve is handed back
     * untouched. Without this, a {@code requireGolden} that threw unconditionally
     * would satisfy the test above while disabling the entire regression.
     */
    @Test
    public void presentGoldenIsReturnedUnchanged() {
        File resolved = new File("golden-stand-in.dat");
        assertSame("a resolved golden must be passed through unchanged",
                resolved, requireGolden(resolved));
    }

    /**
     * The committed fixture is actually there. This is the check that goes red the
     * moment the golden is deleted or renamed, or {@link #GOLDEN_RELATIVE_PATH}
     * stops describing where it lives. The two tests below would then fail too, but
     * on manifest arithmetic; this one names the cause in a line.
     *
     * <p>With {@code -Dnma.golden.dat} the override is checked instead, which is
     * the point of the override — and one that does not resolve has already failed
     * inside {@link #resolveGolden} before reaching here.</p>
     */
    @Test
    public void theGoldenFixtureResolvesToAReadableFile() {
        File golden = resolveGolden();
        assertNotNull("the committed golden must be resolvable from a plain checkout: "
                + GOLDEN_RELATIVE_PATH, golden);
        assertTrue("the resolved golden must be a readable file: " + golden.getAbsolutePath(),
                golden.isFile() && golden.canRead());
    }

    /**
     * Self-integrity of the committed golden against its manifest: the manifest is
     * internally consistent, the golden parses, and its record count, byte sizes and
     * both CRC32s match what the manifest records. Never skips: an absent fixture
     * fails through {@link #requireGolden}, and so does anything to do with the
     * manifest.
     */
    @Test
    public void goldenSelfIntegrity() throws Exception {
        File golden = requireGolden(resolveGolden());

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
     * Compares a supplied candidate against the golden, in four ordered gates,
     * EACH ABLE TO FAIL ON ITS OWN:
     *
     * <ol>
     * <li>geometry — a {@code .sphere} mismatch means a different tunnel or
     * reference frame, and is checked first because it explains every downstream
     * difference;</li>
     * <li>record count — a mismatch makes the columns incomparable cell for cell;</li>
     * <li>all four value columns together — {@code overlap} is the test column but
     * {@code radiusChange} is the quantity the case study rests on, so a control
     * column moving alone must fail the test rather than only appear in the report
     * of some other failure;</li>
     * <li>non-column bytes — every column bit-identical yet the file differs, which
     * for a CNMV {@code .dat} points at the per-record phase floats.</li>
     * </ol>
     *
     * <p>An absent GOLDEN fails here rather than skipping, and fails before the
     * candidate is resolved, so it cannot step over {@link #CANDIDATE_REQUIRED_PROPERTY};
     * see {@link #requireGolden}. An absent CANDIDATE is announced loudly and skips
     * unless that property is set; see {@link #warnComparisonDidNotRun}.</p>
     */
    @Test
    public void candidateMatchesGolden() throws Exception {
        File golden = requireGolden(resolveGolden());

        // The provenance quoted in the failure advice comes from the manifest too, so
        // it cannot go stale against the fixture it describes.
        Properties manifest = loadManifest(golden);
        String structure = requireValue(manifest, golden, KEY_STRUCTURE);
        String tunnel = requireValue(manifest, golden, KEY_TUNNEL);
        String referenceSnapshot = requireValue(manifest, golden, KEY_REFERENCE_SNAPSHOT);
        String expectedStructureDir = requireValue(manifest, golden, KEY_STRUCTURE_DIR);
        int expectedTunnelIndex = requireInt(manifest, golden, KEY_TUNNEL_INDEX);

        File candidate = resolveCandidateFromWorkspace(golden, manifest);
        if (candidate == null) {
            candidate = resolveCandidate();
        }
        if (candidate == null) {
            warnComparisonDidNotRun();
        }
        assertTrue("candidate .dat does not exist: " + candidate, candidate.isFile());
        assertTrue("candidate .sphere missing next to .dat: " + candidate.getPath() + SPHERE_SUFFIX,
                new File(candidate.getPath() + SPHERE_SUFFIX).isFile());

        ComparisonResult result = NMAChartDatComparator.compare(candidate, golden);

        // GATE 0. IS THIS EVEN THE RIGHT FILE? Runs before everything, because every
        // later gate compares values, and values compared across two different charts
        // differ for a reason that has nothing to do with a regression.
        //
        // Two independent checks, because neither alone is sufficient:
        //   (a) CONTENT identity — chart type, shape and mode set, all read from the
        //       two files. Catches a wrong structure, a wrong mode set, a wrong chart
        //       type, and a tunnel with a different sphere count.
        //   (b) PATH identity — the exporter's filename. This is the ONLY thing that
        //       distinguishes two tunnels of the SAME structure with the SAME mode
        //       set: measured, outp_combine-nma_tunnel_1.dat and the tunnel_2 golden
        //       agree on every header field (64 combinations, 64 spheres, modes
        //       [10,21,22,29,48,73]) and differ only in their values, which read as a
        //       regression.
        if (!result.identityMatches()) {
            fail("WRONG FILE: the candidate is not the same chart as the golden.\n  "
                    + String.join("\n  ", result.identityMismatches)
                    + "\nExpected the CNMV of structure '" + expectedStructureDir + "' tunnel "
                    + expectedTunnelIndex + ". This is a wrong-file error, NOT a regression.\n"
                    + goldenParameters(manifest, golden) + "\n" + result.report());
        }

        NMAChartDatComparator.ExporterPath candidateId
                = NMAChartDatComparator.parseExporterFilename(candidate.getName());
        if (candidateId == null) {
            fail("WRONG FILE: cannot verify the candidate's identity from its name '"
                    + candidate.getName() + "'.\nThe tunnel index exists NOWHERE in the .dat"
                    + " bytes — only in the exporter's filename — so a renamed candidate cannot"
                    + " be told apart from the same chart on another tunnel. Keep the exported"
                    + " name <structure>_combine-nma_tunnel_<N>.dat, or use -D"
                    + CANDIDATE_WORKSPACE_PROPERTY + "=<workspace.cws> and let the test find it.");
        }
        boolean structureMatches = expectedStructureDir.equals(candidateId.structureDir);
        boolean tunnelMatches = expectedTunnelIndex == candidateId.tunnelIndex;

        // LEGACY NAMING TOLERANCE. The exporter writes tunnel.getId() — the CAVER
        // cluster id, stable across save/load — at both CNMV and SNMV export sites,
        // with no branch. But the LOADER carries an internal-id fallback documented
        // as a guard for "the case where the save side was using getInternalId()
        // (which would be a save-side bug)". A workspace written by such a build
        // would carry a volatile internal id in its filename, and this gate would
        // then raise a WRONG FILE on a file that is in fact the right tunnel.
        //
        // The .sphere settles it. It is the tunnel's sphere set at the reference
        // frame; byte-identity proves the same tunnel AND the same reference frame,
        // which no filename convention can fake. So when only the tunnel index
        // disagrees and the geometry is byte-identical, this is a legacy name, not
        // a wrong file: warn and continue. Anything else still fails.
        if (structureMatches && !tunnelMatches && result.sphereBitIdentical()) {
            System.err.println("WARNING: the candidate's filename says tunnel "
                    + candidateId.tunnelIndex + " but the golden describes tunnel "
                    + expectedTunnelIndex + ", yet the .dat.sphere geometry is BYTE-IDENTICAL."
                    + " That proves the same tunnel and the same reference frame, so this is a"
                    + " legacy filename written with Tunnel.getInternalId() instead of getId()"
                    + " (a save-side bug the loader also tolerates), not a wrong file."
                    + " Continuing with the comparison.\n  path: " + candidate.getAbsolutePath());
        } else if (!structureMatches || !tunnelMatches) {
            fail("WRONG FILE: the candidate names a different chart than the golden describes."
                    + "\n  expected: structure='" + expectedStructureDir + "' tunnel="
                    + expectedTunnelIndex
                    + "\n  given:    structure='" + candidateId.structureDir + "' tunnel="
                    + candidateId.tunnelIndex
                    + "\n  path:     " + candidate.getAbsolutePath()
                    + "\nThis is a wrong-file error, NOT a regression. The .dat carries no"
                    + " structure name and no tunnel id, so the filename is the only evidence,"
                    + " and the .dat.sphere geometry does NOT match either — so this is not the"
                    + " legacy internal-id naming case."
                    + goldenParameters(manifest, golden) + "\n" + result.report());
        }

        // GATE 1. Geometry. Identity now holds, so this can say what it means:
        // the reference frame moved. It is no longer ambiguous with a wrong tunnel.
        if (!result.sphereBitIdentical()) {
            fail("SPHERE geometry differs from golden, and the candidate IS the right structure"
                    + " and tunnel (gate 0 passed). So the reference frame moved: check that it is"
                    + " the undeformed frame (ID " + referenceSnapshot + " on structure " + structure
                    + ", tunnel " + tunnel + ").\n" + goldenParameters(manifest, golden) + "\n" + result.report());
        }

        // GATE 2. Record count, before any cell-for-cell claim is made about columns.
        if (!result.recordCountMatches) {
            fail("RECORD COUNT differs from golden: candidate=" + result.candidateItemCount
                    + " golden=" + result.goldenItemCount + ". The chart shape changed (mode"
                    + " combination count or sphere count), so the column verdicts below compare"
                    + " only the overlapping prefix and are not conclusive.\n" + goldenParameters(manifest, golden) + "\n" + result.report());
        }

        // GATE 3. ALL FOUR value columns, collected so that one message names every
        // column that moved. radiusChange is a CONTROL column but it is the quantity
        // the case study rests on, so it fails the test on its own.
        List<String> differing = result.differingColumnNames();
        if (!differing.isEmpty()) {
            fail("VALUE COLUMNS differ from golden: " + differing
                    + "\n\n" + triage(result)
                    + "\n  overlap alone       -> the deformation computation changed."
                    + "\n  radiusChange alone  -> the sphere-radius-change quantity moved; this is"
                    + " the case-study quantity, treat it as a regression until explained."
                    + "\n  radius/fluctuation  -> a broader geometry or pipeline difference."
                    + "\n" + goldenParameters(manifest, golden) + "\n" + result.report());
        }

        // GATE 4. Bytes the column comparison cannot see. The parser reads and
        // discards the CNMV per-record phase floats, so this CRC check is the ONLY
        // evidence that they, the mode-number ints, or the header moved.
        if (result.datVerdict() == NMAChartDatComparator.DatVerdict.NON_COLUMN_BYTES_DIFFER) {
            fail("NON-COLUMN BYTES differ from golden: every value column is bit-identical and the"
                    + " record count matches, yet the .dat CRC32 moved (candidate="
                    + result.candidateDatCrc + " golden=" + result.goldenDatCrc + ")."
                    + " For a CNMV .dat the bytes outside the four columns are the per-record phase"
                    + " floats, the combination's mode-number ints, and the header strings. The"
                    + " phase floats are the likely cause: they are the only per-record field the"
                    + " parser discards, and their ORDER changed in 79a6695bd (explicit"
                    + " mode-to-phase binding, replacing HashMap value order). A difference here is"
                    + " a metadata-ordering change, NOT a change to any computed value.\n"
                    + goldenParameters(manifest, golden) + "\n" + result.report());
        }
    }
}
