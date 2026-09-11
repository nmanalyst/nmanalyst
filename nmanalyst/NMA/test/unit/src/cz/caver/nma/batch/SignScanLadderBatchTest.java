package cz.caver.nma.batch;

import cz.caver.nma.batch.SignScanVerificationBatch.Run;
import java.io.File;
import java.util.Arrays;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import org.junit.Assume;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The ladder's run definition and its refusal to overwrite.
 *
 * <p>Deliberately NOT tested here, for the same reason as the triple: the batch
 * execution itself, which needs a controller, a structure, a computed NMA result
 * and a tunnel. What can be decided from values alone is tested; what cannot is
 * left to the run.</p>
 *
 * @author pierreb
 */
public class SignScanLadderBatchTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    // -------------------------------------------------- the run definition

    /**
     * Four targets, strictly increasing, all positive, no fixed-amplitude control.
     *
     * <p>The ordering matters beyond tidiness: the runs are written in target
     * order, so a later reader can pair a directory with its position in the
     * ladder without consulting the manifest.</p>
     */
    @Test
    public void theLadderIsFourStrictlyIncreasingPositiveTargets() {
        assertEquals("four runs, no more and no fewer", 4, SignScanLadderBatch.RUNS.length);
        double[] want = {0.5, 0.9, 1.2, 1.6};
        for (int i = 0; i < want.length; i++) {
            Run r = SignScanLadderBatch.RUNS[i];
            assertNotNull("every ladder run is targeted; there is no control here",
                    r.target);
            assertEquals("target " + i, want[i], r.target, 1e-12);
            assertTrue("targets must be positive", r.target > 0);
            if (i > 0) {
                assertTrue("targets must be strictly increasing: "
                        + SignScanLadderBatch.RUNS[i - 1].target + " then " + r.target,
                        r.target > SignScanLadderBatch.RUNS[i - 1].target);
            }
        }
    }

    /**
     * The duplicated levels are load-bearing and must not be optimised away.
     *
     * <p>0.90 arrives from t0.9 frame 9 and from t1.2 frame 8; 1.20 from t1.2
     * frame 9 and t1.6 frame 8. Two runs at different amplitudes landing on the
     * same coefficient must produce the same geometry, which is the only internal
     * consistency check the ladder carries. A future edit that removed the overlap
     * as waste would remove that check silently — hence the assertion.</p>
     */
    @Test
    public void theLadderKeepsItsDuplicateLevels() {
        List<Double> dup = SignScanLadderBatch.duplicateLevels();
        assertTrue("at least two duplicate levels are required, found " + dup,
                dup.size() >= 2);
        assertTrue("0.90 must be produced twice: " + dup, dup.contains(0.9));
        assertTrue("1.20 must be produced twice: " + dup, dup.contains(1.2));
    }

    /** The level set is the union of target x {0.25, 0.5, 0.75, 1.0}, ascending. */
    @Test
    public void theLevelSetIsTheUnionOfTheFourGrids() {
        List<Double> lv = SignScanLadderBatch.distinctLevels();
        Double[] want = {0.125, 0.225, 0.25, 0.3, 0.375, 0.4, 0.45, 0.5,
            0.6, 0.675, 0.8, 0.9, 1.2, 1.6};
        assertEquals("distinct levels: " + lv, want.length, lv.size());
        for (int i = 0; i < want.length; i++) {
            assertEquals("level " + i + " of " + lv, want[i], lv.get(i), 1e-9);
        }
        for (int i = 1; i < lv.size(); i++) {
            assertTrue("levels must ascend: " + lv, lv.get(i) > lv.get(i - 1));
        }
    }

    /**
     * The two gaps round 16 could not resolve are actually covered.
     *
     * <p>This is the whole point of the run, so it is asserted rather than left to
     * inspection of the target list.</p>
     */
    @Test
    public void theLevelSetFillsBothGapsRound16LeftOpen() {
        List<Double> lv = SignScanLadderBatch.distinctLevels();
        List<Double> belowQuarter = new ArrayList<>();
        List<Double> inTheLinGap = new ArrayList<>();
        for (Double d : lv) {
            if (d < 0.25) {
                belowQuarter.add(d);
            }
            if (d > 1.0 && d < 1.5) {
                inTheLinGap.add(d);
            }
        }
        assertTrue("a_geom sat at 0.16 A, below the old floor of 0.25 -- the ladder"
                + " must reach under it: " + lv, !belowQuarter.isEmpty());
        assertTrue("a_lin was bounded only to (1.00, 1.50] -- the ladder must put a"
                + " level inside that interval: " + lv, !inTheLinGap.isEmpty());
    }

    /** Every run directory names the target it holds, and the names are distinct. */
    @Test
    public void everyRunDirectoryNamesItsTarget() {
        List<String> names = SignScanLadderBatch.runDirectoryNames();
        assertEquals(4, names.size());
        for (Run r : SignScanLadderBatch.RUNS) {
            assertTrue("a run directory must carry its target: " + r.dirName
                    + " for " + r.target, r.dirName.contains(String.valueOf(r.target)));
            assertTrue(names.contains(r.dirName));
        }
        assertEquals("names must be distinct", 4, new java.util.HashSet<>(names).size());
    }

    /**
     * The triple's own invariant is untouched.
     *
     * <p>The ladder needed a different validation because its targets are not in a
     * 1:3 ratio. That must not have been achieved by loosening the triple's
     * assertion, so the triple is re-checked here.</p>
     */
    @Test
    public void theTriplesOneToThreeInvariantStillHolds() {
        assertEquals(3, SignScanVerificationBatch.RUNS.length);
        assertNull("the triple's first run is still the fixed-amplitude control",
                SignScanVerificationBatch.RUNS[0].target);
        assertEquals("and its two targets are still t and 3t",
                3.0 * SignScanVerificationBatch.RUNS[1].target,
                SignScanVerificationBatch.RUNS[2].target, 1e-12);
    }

    // ------------------------------------------------ the refusal to overwrite

    @Test
    public void anEmptyParentIsAccepted() {
        assertNull(SignScanLadderBatch.describeDirectoryRefusal(tmp.getRoot()));
    }

    @Test
    public void anExistingButEmptyRunDirectoryIsAccepted() {
        for (String n : SignScanLadderBatch.runDirectoryNames()) {
            assertTrue(new File(tmp.getRoot(), n).mkdirs());
        }
        assertNull("empty directories hold no data to destroy",
                SignScanLadderBatch.describeDirectoryRefusal(tmp.getRoot()));
    }

    /**
     * A non-empty run directory is refused and named, and a directory belonging to
     * the OTHER tool does not block the ladder.
     */
    @Test
    public void aNonEmptyLadderDirectoryIsRefusedAndTripleDirectoriesAreIgnored()
            throws IOException {
        File occupied = new File(tmp.getRoot(), SignScanLadderBatch.RUNS[2].dirName);
        assertTrue(occupied.mkdirs());
        assertTrue(new File(occupied, "comb_p11_p33").mkdirs());
        // a leftover from the verification triple in the same parent
        File other = new File(tmp.getRoot(), "wp6_t1.0");
        assertTrue(other.mkdirs());
        assertTrue(new File(other, "comb_p11_p33").mkdirs());

        String refusal = SignScanLadderBatch.describeDirectoryRefusal(tmp.getRoot());
        assertNotNull("a non-empty ladder directory must be refused", refusal);
        assertTrue("the refusal must name the blocking directory: " + refusal,
                refusal.contains(SignScanLadderBatch.RUNS[2].dirName));
        assertTrue("a directory the ladder does not write must NOT block it: " + refusal,
                !refusal.contains("wp6_t1.0"));
    }

    @Test
    public void allBlockedDirectoriesAreNamedAtOnce() throws IOException {
        List<String> names = SignScanLadderBatch.runDirectoryNames();
        for (String n : names) {
            File d = new File(tmp.getRoot(), n);
            assertTrue(d.mkdirs());
            assertTrue(new File(d, "something").createNewFile());
        }
        String refusal = SignScanLadderBatch.describeDirectoryRefusal(tmp.getRoot());
        assertNotNull(refusal);
        for (String n : names) {
            assertTrue("all four must be reported together: " + refusal,
                    refusal.contains(n));
        }
    }

    @Test
    public void aNullParentIsRefused() {
        assertNotNull(SignScanLadderBatch.describeDirectoryRefusal(null));
    }

    // --------------------------------------------------------------- manifest

    /**
     * The computed level set reaches the manifest as valid JSON fragments.
     *
     * <p>{@code levelFields} is spliced into the manifest by string
     * concatenation, so a missing comma would produce a file that cannot be
     * parsed — and that would only be discovered after four sweeps had run.</p>
     */
    @Test
    public void theLevelFieldsAreWellFormedManifestFragments() {
        String s = SignScanLadderBatch.levelFields();
        assertTrue("must declare the distinct levels: " + s,
                s.contains("\"distinct_levels\": ["));
        assertTrue("must declare the duplicated levels: " + s,
                s.contains("\"duplicate_levels\": ["));
        assertTrue("must carry the frame fractions: " + s,
                s.contains("\"frame_fractions\":"));
        assertTrue("0.1250 must appear -- it is the level that reaches under the old"
                + " floor: " + s, s.contains("0.1250"));
        assertTrue("1.2000 must appear -- it is the level inside the a_lin gap: " + s,
                s.contains("1.2000"));
        for (String line : s.split("\n")) {
            assertTrue("every spliced line must end with a comma so the manifest"
                    + " stays valid JSON: '" + line + "'", line.endsWith(","));
        }
    }

    /**
     * The ladder manifest must PARSE, with the level fields spliced in.
     *
     * <p>Round 15b proved the triple's manifest parses. The ladder adds three
     * concatenated fields ahead of {@code runs}, which is exactly the kind of edit
     * that produces a file that looks right and cannot be loaded. Part 3 of this
     * round reads nothing else, so it is checked before the sweeps are run rather
     * than after.</p>
     */
    @Test
    public void theLadderManifestParsesWithItsLevelFields() throws Exception {
        ScriptEngine js = new ScriptEngineManager().getEngineByName("nashorn");
        Assume.assumeNotNull("no JDK script engine on this JVM; parse not checked", js);

        List<SignScanBatch.CombinationRecord> recs = new ArrayList<>();
        recs.add(new SignScanBatch.CombinationRecord(
                0, "comb_p11_p33_p36_p61_p63_p69", 0.1159016708, 4.313998f));
        SignScanBatch.BatchOutcome done = new SignScanBatch.BatchOutcome(
                true, null, "outp", "tun_cl_025_1",
                Arrays.asList(11, 33, 36, 61, 63, 69), recs);

        List<String> entries = new ArrayList<>();
        for (Run r : SignScanLadderBatch.RUNS) {
            entries.add(SignScanVerificationBatch.manifestEntry(
                    r, tmp.getRoot(), 1000L, 30000L, done));
        }
        File manifest = new File(tmp.getRoot(), "wp7_ladder_manifest.json");
        SignScanVerificationBatch.writeManifest(manifest, tmp.getRoot(), true,
                "outp", "tun_cl_025_1", Arrays.asList(11, 33, 36, 61, 63, 69),
                entries, "ladder test", SignScanLadderBatch.levelFields());

        assertTrue(manifest.isFile());
        String text = new String(java.nio.file.Files.readAllBytes(manifest.toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        js.put("t", text);
        Object got = js.eval("var o = JSON.parse(t);"
                + " o.runs.length + '/' + o.distinct_levels.length"
                + " + '/' + o.duplicate_levels.join(',')"
                + " + '/' + o.distinct_levels[0]"
                + " + '/' + o.runs[3].target_rmsd_ca");
        assertEquals("four runs, fourteen distinct levels, the two duplicates,"
                + " the sub-0.25 floor level and the last target",
                "4/14/0.9,1.2/0.125/1.6", String.valueOf(got));
    }
}
