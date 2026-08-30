package cz.caver.nma.batch;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.AssumptionViolatedException;
import org.junit.Test;

/**
 * HARNESS SELF-CHECK for the data gates in {@link AllAtomGateEstimatorOracleTest}.
 *
 * <h2>WHY THIS CLASS EXISTS AT ALL</h2>
 *
 * The oracle test gates on the 4TPO batch data in {@code @BeforeClass}, and a
 * class-level assumption is the WORST-BEHAVED kind of skip this suite has. A
 * method-level {@code Assume} at least starts its test, so JUnit4 still counts it
 * inside {@code OK (N tests)}; a {@code @BeforeClass} one fires before any test
 * method begins, so the whole class drops OUT of the executed count and JUnit
 * prints nothing whatsoever -- no banner, no skip notice, no ignored count. A
 * reader who reconciles "Tests run: N" against the declared {@code @Test} count
 * sees an unexplained shortfall; a reader who does not reconcile sees green.
 *
 * <p>That is why the gate must announce itself, and why the announcement is
 * ASSERTED here rather than merely hoped for. This is the same rule
 * {@code NMAChartGoldenRegressionTest.missingGoldenFailsRatherThanSkipping}
 * applies to the golden fixture.</p>
 *
 * <h2>WHY IT IS A SEPARATE CLASS</h2>
 *
 * It cannot live in {@link AllAtomGateEstimatorOracleTest}: that class's own
 * {@code @BeforeClass} gate would skip these checks on exactly the machines where
 * they matter -- the ones without the data. This class has no class-level gate and
 * touches no fixture, so it runs everywhere, always.
 *
 * @author pierreb
 */
public class AllAtomGateEstimatorOracleGateTest {

    /** Must match the property {@code build-nma.sh} forwards for {@code BATCH_REQUIRED=1}. */
    private static final String BATCH_REQUIRED_PROPERTY = "nma.batch.required";

    /** A path that cannot exist, so the "missing" state needs no fixture to be moved. */
    private static final File ABSENT
            = new File("no-such-directory-4tpo", "gate_scan_table.json");

    /** The Run 2 folder the direction-rule test reads, under a root that cannot exist. */
    private static final File ABSENT_FOLDER
            = new File("no-such-directory-4tpo", "comb_p11_m33_m36_m61_p63_p69");

    // ------------------------------------------------------ the class-level gate

    /**
     * The load-bearing one: an absent fixture must be ANNOUNCED on stderr, and must
     * SKIP rather than fail by default.
     *
     * <p>Skipping is right here -- unlike the golden, the 4TPO batch corpus is not
     * committed and is legitimately absent on a fresh checkout, which is the
     * environmental condition an {@code Assume} exists for. What is not right is
     * doing it silently.</p>
     */
    @Test
    public void absentFixtureIsAnnouncedOnStderrThenSkips() throws Exception {
        GateRun run = runGate(null, () ->
                AllAtomGateEstimatorOracleTest.requireBatchFixture(
                        Collections.singletonList(ABSENT)));

        assertTrue("the absence must be ANNOUNCED on stderr, not merely thrown: a class-level"
                + " assumption prints NOTHING of its own, so the banner is the only thing a"
                + " reader ever sees (stderr was: '" + run.announced + "')",
                run.announced.contains("4TPO BATCH ORACLE DATA IS NOT ON THIS MACHINE"));
        assertTrue("the banner must name the file it could not find, so the absence can be"
                + " repaired without reading this test's source (stderr was: '"
                + run.announced + "')",
                run.announced.contains(ABSENT.getAbsolutePath()));

        assertNotNull("an absent fixture must not be accepted silently", run.thrown);
        assertTrue("the default run must SKIP, not fail: the batch corpus is not committed and is"
                + " legitimately absent on a fresh checkout (was: " + run.thrown + ")",
                run.thrown instanceof AssumptionViolatedException);
    }

    /**
     * The banner must say how many tests are being lost, and the number must be the
     * real one. A hardcoded count would drift the first time a test is added to the
     * oracle class -- and an undercount is worse than no count, because it makes the
     * shortfall in the executed total look explained when it is not.
     *
     * <p>Counted independently here, by this test's own reflection scan, so the
     * assertion compares two derivations rather than restating one.</p>
     */
    @Test
    public void theBannerSaysHowManyTestsWillNotRun() throws Exception {
        int declared = 0;
        for (Method m : AllAtomGateEstimatorOracleTest.class.getDeclaredMethods()) {
            if (m.getAnnotation(Test.class) != null) {
                declared++;
            }
        }
        assertTrue("the oracle class must declare some @Test methods, or this whole gate is moot",
                declared > 0);

        GateRun run = runGate(null, () ->
                AllAtomGateEstimatorOracleTest.requireBatchFixture(
                        Collections.singletonList(ABSENT)));
        assertTrue("the banner must state how many @Test methods do not start -- the executed"
                + " count silently drops by exactly that many. Expected it to say 'All "
                + declared + " @Test methods' (stderr was: '" + run.announced + "')",
                run.announced.contains("All " + declared + " @Test methods"));
    }

    /** Every missing input must be named, not just the first one found. */
    @Test
    public void theBannerNamesEveryMissingInput() throws Exception {
        List<File> missing = new ArrayList<>();
        missing.add(new File("no-such-directory-4tpo", "gate_scan_table.json"));
        missing.add(new File("no-such-directory-4tpo", "reference.pdb"));
        missing.add(new File("no-such-directory-4tpo", "tunnel_profiles.csv"));

        GateRun run = runGate(null, () ->
                AllAtomGateEstimatorOracleTest.requireBatchFixture(missing));
        for (File f : missing) {
            assertTrue("the banner must name every missing input, not only the first: "
                    + f.getAbsolutePath() + " (stderr was: '" + run.announced + "')",
                    run.announced.contains(f.getAbsolutePath()));
        }
    }

    /**
     * Opt-in strictness, mirroring {@code nma.candidate.required}: a release gate
     * must be able to make the absence FATAL.
     *
     * <p>Why opt-in rather than the default: {@code MODULE=NMA bash build-nma.sh
     * test} is the routine command, run many times a day on machines that
     * legitimately lack a 32-folder conformer corpus. A permanently red suite is one
     * nobody reads.</p>
     */
    @Test
    public void absentFixtureFailsWhenTheStrictnessPropertyIsSet() throws Exception {
        GateRun run = runGate("true", () ->
                AllAtomGateEstimatorOracleTest.requireBatchFixture(
                        Collections.singletonList(ABSENT)));

        assertNotNull("with the strictness property set, an absent fixture must not be accepted",
                run.thrown);
        assertFalse("-D" + BATCH_REQUIRED_PROPERTY + " exists to make the absence FATAL; a skip"
                + " leaves the release gate reporting green having measured nothing (was: "
                + run.thrown + ")",
                run.thrown instanceof AssumptionViolatedException);
        assertTrue("expected an AssertionError, got " + run.thrown,
                run.thrown instanceof AssertionError);
        assertTrue("the failure must name the property that made it fatal, so it can be dropped"
                + " without guessing (was: " + String.valueOf(run.thrown.getMessage()) + ")",
                String.valueOf(run.thrown.getMessage()).contains(BATCH_REQUIRED_PROPERTY));
        assertTrue("the banner must still be printed when the gate FAILS, not only when it skips"
                + " (stderr was: '" + run.announced + "')",
                run.announced.contains("4TPO BATCH ORACLE DATA IS NOT ON THIS MACHINE"));
    }

    /**
     * The other half of the contract: with nothing missing the gate returns and the
     * class runs. Without this, a gate that threw unconditionally would satisfy
     * every test above while disabling all six oracle tests on every machine.
     */
    @Test
    public void presentFixtureIsAcceptedInSilence() throws Exception {
        GateRun run = runGate(null, () ->
                AllAtomGateEstimatorOracleTest.requireBatchFixture(Collections.<File>emptyList()));

        assertNull("a complete fixture must pass the gate", run.thrown);
        assertEquals("a complete fixture must pass the gate WITHOUT printing: a banner on every"
                + " healthy run is how a reader is taught to skip past the real one",
                "", run.announced.trim());
    }

    /**
     * The gate must read the real fixture paths, not a stand-in. This is what goes
     * red if {@code missingFixtureFiles} stops covering one of the three inputs the
     * {@code @BeforeClass} actually needs.
     */
    @Test
    public void theGateChecksEveryInputTheFixtureNeeds() {
        List<File> required = AllAtomGateEstimatorOracleTest.requiredFixtureFiles();
        assertEquals("the fixture reads an oracle table, a reference PDB and a CAVER profile",
                3, required.size());
        for (File f : required) {
            assertNotNull(f);
        }
        for (File f : AllAtomGateEstimatorOracleTest.missingFixtureFiles()) {
            assertFalse("missingFixtureFiles must report only files that are genuinely absent: "
                    + f.getAbsolutePath(), f.isFile());
            assertTrue("every reported absence must be one of the required inputs: "
                    + f.getAbsolutePath(), required.contains(f));
        }
    }

    // ----------------------------------------------------- the method-level gate

    /**
     * The second gate, on the single Run 2 folder the direction-rule test reads.
     *
     * <p>This one does NOT cost the executed count -- the test method starts, so
     * JUnit counts it inside {@code OK (N tests)} either way. That makes it quieter
     * still: there is no shortfall for anyone to notice. Hence the same banner
     * treatment.</p>
     */
    @Test
    public void absentCombinationFolderIsAnnouncedThenSkips() throws Exception {
        GateRun run = runGate(null, () ->
                AllAtomGateEstimatorOracleTest.requireCombinationFolder(ABSENT_FOLDER));

        assertTrue("an absent combination folder must be announced (stderr was: '"
                + run.announced + "')",
                run.announced.contains("4TPO COMBINATION FOLDER IS NOT ON THIS MACHINE"));
        assertTrue("the banner must name the folder it looked for (stderr was: '"
                + run.announced + "')",
                run.announced.contains(ABSENT_FOLDER.getAbsolutePath()));
        assertNotNull("an absent folder must not be accepted silently", run.thrown);
        assertTrue("the default run must skip (was: " + run.thrown + ")",
                run.thrown instanceof AssumptionViolatedException);
    }

    /** The method-level gate honours the same release-gate strictness. */
    @Test
    public void absentCombinationFolderFailsWhenTheStrictnessPropertyIsSet() throws Exception {
        GateRun run = runGate("true", () ->
                AllAtomGateEstimatorOracleTest.requireCombinationFolder(ABSENT_FOLDER));

        assertNotNull("with the strictness property set, an absent folder must not be accepted",
                run.thrown);
        assertTrue("both gates must answer to the same release-gate flag, or a strict run"
                + " silently keeps one skip (was: " + run.thrown + ")",
                run.thrown instanceof AssertionError);
    }

    /** A folder that IS there is accepted, silently. */
    @Test
    public void presentCombinationFolderIsAcceptedInSilence() throws Exception {
        File folder = Files.createTempDirectory("nma-gate-selfcheck").toFile();
        folder.deleteOnExit();

        GateRun run = runGate(null, () ->
                AllAtomGateEstimatorOracleTest.requireCombinationFolder(folder));

        assertNull("a present folder must pass the gate", run.thrown);
        assertEquals("a present folder must pass the gate without printing",
                "", run.announced.trim());
    }

    // --------------------------------------------------------------- helpers

    /** What one gate call did: what it threw, if anything, and what it announced. */
    private static final class GateRun {

        final Throwable thrown;
        final String announced;

        GateRun(Throwable thrown, String announced) {
            this.thrown = thrown;
            this.announced = announced;
        }
    }

    /**
     * Runs a gate with the strictness property forced to a known state and stderr
     * captured, restoring both afterwards.
     *
     * <p>The property is FORCED rather than merely read, because these checks assert
     * what the default and the strict run each do, and both must hold whichever way
     * the suite was invoked. Without that, {@code BATCH_REQUIRED=1} -- the release
     * gate whose whole purpose is to be run -- would turn the default-behaviour
     * checks red for a reason that has nothing to do with them.</p>
     *
     * <p>stderr is redirected for two reasons. It keeps these deliberate absences
     * from printing their banners on every healthy run, since a false alarm in a
     * green run is how a reader is taught to skip past the real one. And it turns
     * the announcement into something asserted rather than merely hoped for.</p>
     *
     * <p>The throwable is captured rather than caught around a {@code fail()}: a
     * {@code catch} wrapped round the call would swallow the very {@code fail()}
     * that reports the gate threw nothing at all.</p>
     *
     * @param strictness value to force {@code nma.batch.required} to, or null to
     *                   clear it and exercise the default
     */
    private static GateRun runGate(String strictness, Runnable gate) throws Exception {
        String saved = System.getProperty(BATCH_REQUIRED_PROPERTY);
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        PrintStream savedErr = System.err;
        Throwable thrown = null;
        if (strictness == null) {
            System.clearProperty(BATCH_REQUIRED_PROPERTY);
        } else {
            System.setProperty(BATCH_REQUIRED_PROPERTY, strictness);
        }
        System.setErr(new PrintStream(captured, true, "UTF-8"));
        try {
            gate.run();
        } catch (Throwable t) {
            thrown = t;
        } finally {
            System.setErr(savedErr);
            if (saved == null) {
                System.clearProperty(BATCH_REQUIRED_PROPERTY);
            } else {
                System.setProperty(BATCH_REQUIRED_PROPERTY, saved);
            }
        }
        return new GateRun(thrown, captured.toString("UTF-8"));
    }
}
