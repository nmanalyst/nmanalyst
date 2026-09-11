package cz.caver.nma.batch;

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
 * The verification triple's two decidable parts: what it refuses to overwrite,
 * and what the three runs actually are.
 *
 * <p><b>WHAT IS DELIBERATELY NOT TESTED HERE.</b> The batch execution itself.
 * {@code runBatch} needs a controller, a structure, a computed NMA result and a
 * tunnel, and no existing test exercises it — {@code SignScanBatchTest} covers
 * only the pure guards for the same reason. A test that can only run with the
 * platform booted is a test nobody runs, so the two pieces that CAN be decided
 * from values alone are the two tested.</p>
 *
 * @author pierreb
 */
public class SignScanVerificationBatchTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    // -------------------------------------------------- the run definition

    /**
     * The triple is one control plus a 1:3 pair, and the ratio is what the whole
     * geometry check rests on.
     *
     * <p>With amplitude {@code target / K}, frame fraction 0.75 of the first
     * target and fraction 0.25 of the second are the same coefficient only when
     * the second target is three times the first. At any other ratio the frames
     * being compared would be different structures and the check would be
     * meaningless while still appearing to run.</p>
     */
    @Test
    public void theTripleIsOneControlAndAOneToThreePair() {
        assertEquals("three runs, no more and no fewer",
                3, SignScanVerificationBatch.RUNS.length);

        assertEquals("run 1 is the control directory",
                "wp6_default", SignScanVerificationBatch.RUNS[0].dirName);
        assertNull("run 1 must carry NO target -- it is the historical-behaviour"
                + " control, and a target would make it something else",
                SignScanVerificationBatch.RUNS[0].target);

        assertNotNull("run 2 must be targeted", SignScanVerificationBatch.RUNS[1].target);
        assertNotNull("run 3 must be targeted", SignScanVerificationBatch.RUNS[2].target);

        double t1 = SignScanVerificationBatch.RUNS[1].target;
        double t2 = SignScanVerificationBatch.RUNS[2].target;
        assertEquals("the second target must be exactly three times the first,"
                + " or fraction 0.75 of one is not fraction 0.25 of the other"
                + " and the shared-coefficient identity does not hold",
                3.0 * t1, t2, 1e-12);
    }

    /**
     * The directory name must state the target it holds.
     *
     * <p>The manifest records the target too, but the directory name is what a
     * later comparison actually navigates by. A folder called {@code wp6_t3.0}
     * holding a sweep at some other target would be undetectable from the files
     * alone.</p>
     */
    @Test
    public void everyRunDirectoryNamesWhatItHolds() {
        List<String> names = SignScanVerificationBatch.runDirectoryNames();
        assertEquals(3, names.size());
        for (SignScanVerificationBatch.Run r : SignScanVerificationBatch.RUNS) {
            assertTrue("every run directory must be distinguishable by name: " + r.dirName,
                    names.contains(r.dirName));
            if (r.target != null) {
                assertTrue("a targeted run's directory must carry its target: "
                        + r.dirName + " for target " + r.target,
                        r.dirName.contains(String.valueOf(r.target)));
            }
        }
        assertEquals("the three names must be distinct", 3, new java.util.HashSet<>(names).size());
    }

    // ------------------------------------------------ the refusal to overwrite

    /** A parent with none of the three subdirectories present is usable. */
    @Test
    public void anEmptyParentIsAccepted() {
        assertNull("a fresh directory must be accepted",
                SignScanVerificationBatch.describeDirectoryRefusal(tmp.getRoot()));
    }

    /**
     * An existing but EMPTY run directory is accepted — that is exactly what a
     * file chooser leaves behind when someone creates the folder in the dialog,
     * and refusing it would send them away to delete an empty directory.
     */
    @Test
    public void anExistingButEmptyRunDirectoryIsAccepted() throws IOException {
        for (String name : SignScanVerificationBatch.runDirectoryNames()) {
            assertTrue(new File(tmp.getRoot(), name).mkdirs());
        }
        assertNull("empty directories hold no data to destroy",
                SignScanVerificationBatch.describeDirectoryRefusal(tmp.getRoot()));
    }

    /**
     * A NON-EMPTY run directory is refused, and the refusal names it.
     *
     * <p>This is the case that matters. Overwriting in place would leave the
     * folder names and the file counts looking correct while the coordinates
     * were a mixture of two sweeps — a state no later comparison could detect,
     * because every file it checks would be present and well formed.</p>
     */
    @Test
    public void aNonEmptyRunDirectoryIsRefusedAndNamed() throws IOException {
        List<String> names = SignScanVerificationBatch.runDirectoryNames();
        File occupied = new File(tmp.getRoot(), names.get(1));
        assertTrue(occupied.mkdirs());
        assertTrue(new File(occupied, "comb_p11_p33").mkdirs());

        String refusal = SignScanVerificationBatch.describeDirectoryRefusal(tmp.getRoot());
        assertNotNull("a non-empty run directory must be refused, not overwritten", refusal);
        assertTrue("the refusal must name the directory that blocks it, so the"
                + " reader does not have to check all three: " + refusal,
                refusal.contains(names.get(1)));
        assertTrue("the refusal must not name a directory that is fine: " + refusal,
                !refusal.contains(names.get(2)));
    }

    /** Every blocked directory is named, not just the first one found. */
    @Test
    public void allBlockedDirectoriesAreNamed() throws IOException {
        List<String> names = SignScanVerificationBatch.runDirectoryNames();
        List<String> occupied = new ArrayList<>();
        for (String n : names) {
            File d = new File(tmp.getRoot(), n);
            assertTrue(d.mkdirs());
            assertTrue(new File(d, "something").createNewFile());
            occupied.add(n);
        }
        String refusal = SignScanVerificationBatch.describeDirectoryRefusal(tmp.getRoot());
        assertNotNull(refusal);
        for (String n : occupied) {
            assertTrue("all three must be reported at once, or the reader clears"
                    + " one and is refused again: " + refusal, refusal.contains(n));
        }
    }

    /** A path that exists and is not a directory is refused. */
    @Test
    public void aFileWhereTheParentShouldBeIsRefused() throws IOException {
        File notADir = tmp.newFile("parent-is-a-file");
        String refusal = SignScanVerificationBatch.describeDirectoryRefusal(notADir);
        assertNotNull("a file cannot hold the three run directories", refusal);
        assertTrue(refusal.contains("not a directory"));
    }

    /** A null parent is refused rather than throwing. */
    @Test
    public void aNullParentIsRefused() {
        assertNotNull(SignScanVerificationBatch.describeDirectoryRefusal(null));
    }

    // --------------------------------------------------------------- manifest

    /**
     * The manifest must be PARSEABLE JSON, not merely JSON-shaped.
     *
     * <p>Everything the offline comparison does is driven from this file. It is
     * assembled by string concatenation, so a missing comma or an unescaped
     * backslash in a Windows path would produce a file that looks right in an
     * editor and cannot be loaded — and that would only be discovered after the
     * three sweeps had already been run. Parsed here with the JDK's own script
     * engine so no parser dependency is added.</p>
     */
    @Test
    public void theManifestParsesAsJsonAndCarriesTheThreeRuns() throws Exception {
        ScriptEngine js = new ScriptEngineManager().getEngineByName("nashorn");
        Assume.assumeNotNull("no JDK script engine on this JVM; parse not checked", js);

        List<SignScanBatch.CombinationRecord> recs = new ArrayList<>();
        recs.add(new SignScanBatch.CombinationRecord(
                0, "comb_p11_p33_p36_p61_p63_p69", 0.0372615, 26.837352f));
        recs.add(new SignScanBatch.CombinationRecord(
                1, "comb_p11_m33_p36_p61_p63_p69", 0.0411900, 24.277737f));
        SignScanBatch.BatchOutcome done = new SignScanBatch.BatchOutcome(
                true, null, "output(1)_4tpo-2-2", "tun_cl_025_1",
                Arrays.asList(11, 33, 36, 61, 63, 69), recs);
        SignScanBatch.BatchOutcome halted = new SignScanBatch.BatchOutcome(
                false, "G4: applied-versus-requested mismatch at mask=7",
                null, null, java.util.Collections.<Integer>emptyList(),
                java.util.Collections.<SignScanBatch.CombinationRecord>emptyList());

        List<String> entries = new ArrayList<>();
        entries.add(SignScanVerificationBatch.manifestEntry(
                SignScanVerificationBatch.RUNS[0], tmp.getRoot(), 1000L, 20000L, done));
        entries.add(SignScanVerificationBatch.manifestEntry(
                SignScanVerificationBatch.RUNS[1], tmp.getRoot(), 20000L, 39000L, halted));

        File manifest = new File(tmp.getRoot(), "wp6_manifest.json");
        SignScanVerificationBatch.writeManifest(manifest, tmp.getRoot(), false,
                "output(1)_4tpo-2-2", "tun_cl_025_1",
                Arrays.asList(11, 33, 36, 61, 63, 69), entries);

        assertTrue("the manifest must be written", manifest.isFile());
        String text = new String(java.nio.file.Files.readAllBytes(manifest.toPath()),
                java.nio.charset.StandardCharsets.UTF_8);

        // Parses at all. JSON.parse throws on any malformed input.
        js.put("t", text);
        Object runs = js.eval("var o = JSON.parse(t);"
                + " o.runs.length + '/' + o.runs[0].combinations.length"
                + " + '/' + o.runs[0].combinations[0].k"
                + " + '/' + o.runs[1].completed"
                + " + '/' + o.structure"
                + " + '/' + o.modes.length"
                + " + '/' + (o.runs[0].target_rmsd_ca === null)");
        assertEquals("two runs, two combinations in the first, K preserved,"
                + " the halted run flagged, structure and modes carried, and the"
                + " control's target recorded as null rather than as a number",
                "2/2/0.0372615/false/output(1)_4tpo-2-2/6/true", String.valueOf(runs));

        // A halt reason must survive as a readable string, not be dropped.
        js.eval("var reason = JSON.parse(t).runs[1].halt_reason;");
        assertTrue("the halt reason must reach the manifest",
                String.valueOf(js.eval("reason")).contains("applied-versus-requested"));
    }

    /** The manifest is JSON, so the values it embeds must be escaped. */
    @Test
    public void manifestStringsAreEscaped() {
        assertEquals("\"plain\"", SignScanVerificationBatch.json("plain"));
        assertEquals("a Windows path is the realistic case",
                "\"C:\\\\runs\\\\wp6\"", SignScanVerificationBatch.json("C:\\runs\\wp6"));
        assertEquals("\"say \\\"hi\\\"\"", SignScanVerificationBatch.json("say \"hi\""));
        assertEquals("\"line\\nbreak\"", SignScanVerificationBatch.json("line\nbreak"));
        assertEquals("null", SignScanVerificationBatch.json(null));
    }
}
