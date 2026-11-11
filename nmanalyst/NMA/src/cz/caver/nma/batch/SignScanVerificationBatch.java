package cz.caver.nma.batch;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.util.Lookup;

/**
 * WP6 verification: the three sweeps that check the per-combination amplitude
 * against the fixed one, produced by a single action with no parameters to type.
 *
 * <p><b>WHY THIS EXISTS AS ITS OWN ENTRY POINT.</b> Round 15 verified C2 (default
 * behaviour unchanged) and C3 (two targets sharing coefficients must give the
 * same geometry) from the code and the arithmetic. Neither was run. Running them
 * needs three batches at three settings with nothing touching the structure in
 * between, and the comparison afterwards is a file diff, not an interface task.
 * So the interface part is reduced to one folder chooser and one click, and every
 * value the offline comparison needs is written to a manifest rather than being
 * recovered from the log.</p>
 *
 * <p><b>THE THREE RUNS ARE NOT INTERCHANGEABLE.</b> Run 1 is the control: no
 * target, so the historical fixed amplitude. Runs 2 and 3 are the pair whose
 * arithmetic makes the check possible — with amplitude {@code target / K}, the
 * outermost-frame fraction 0.75 of target 1.0 and the fraction 0.25 of target 3.0
 * are the SAME coefficient, so those frames must be the same structure, not
 * merely structures of equal RMSD. That is a geometry identity a floating-point
 * tolerance cannot fake.</p>
 *
 * <p>Nothing here computes anything. It sequences {@link SignScanBatch#runBatch}
 * three times and records what happened.</p>
 *
 * @author pierreb
 */
public final class SignScanVerificationBatch {

    private static final Logger LOG = Logger.getLogger("NMAnalyst.SignScan");

    /**
     * The three runs, in order. Directory name paired with its target so the two
     * cannot drift: a folder called {@code wp6_t1.0} holding a sweep at some
     * other target would be undetectable afterwards.
     */
    static final Run[] RUNS = {
        new Run("wp6_default", null),
        new Run("wp6_t1.0", 1.0),
        new Run("wp6_t3.0", 3.0)
    };

    /** One planned run: the subdirectory it writes to, and its target. */
    static final class Run {

        final String dirName;
        /** Null means the historical fixed amplitude. */
        final Double target;

        Run(String dirName, Double target) {
            this.dirName = dirName;
            this.target = target;
        }
    }

    private SignScanVerificationBatch() {
    }

    // ------------------------------------------------------------ preflight

    /**
     * Every precondition {@link SignScanBatch#runBatch} requires, checked BEFORE
     * anything is created or written.
     *
     * <p>runBatch checks these too and returns quietly when one fails. That is
     * right for a single run — the log says why — but wrong for a triple: the
     * first run would create a directory, stop, and the caller would have to work
     * out from the log which of six conditions was missing. Checking up front
     * lets the refusal name the one thing to fix.</p>
     *
     * <p>PURE READ. Every call below is a controller getter; nothing is written,
     * no trajectory is computed, and {@code compSphereVecLocal} is not reached.</p>
     *
     * @return the missing precondition in words, or null when all hold
     */
    static String preflight() {
        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller == null) {
            return "The NMA controller is not available. The module is not loaded.";
        }
        Structure selected = controller.getSelectedStructure();
        if (selected == null) {
            return "No structure is selected. Select one in the 3D view first.";
        }
        ModeTrajectory modeTraj = controller.getTopCompModeTrajectory(selected);
        if (modeTraj == null) {
            return "No mode trajectory exists for " + selected.getName()
                    + ". Open the Combined Normal Mode View for it first.";
        }
        // The trajectory's own structure, never the selected one -- the same
        // substitution runBatch makes, and for the same reason.
        Structure structure = modeTraj.getStructure();

        Optional<NMAResult> nmaRes
                = controller.getLatestCompletedNMAResultByStructure(structure);
        if (!nmaRes.isPresent()) {
            return "No completed NMA result for " + structure.getName()
                    + ". Compute the normal modes first.";
        }

        NMACombination comb = controller.getActiveCombinationByStruct(structure);
        if (comb == null || comb.getNmaSet() == null || comb.getNmaSet().isEmpty()) {
            return "No active mode combination for " + structure.getName()
                    + ". Select a combination column in the Combined Normal Mode View.";
        }
        int k = comb.getNmaSet().size();
        if (k < SignScanBatch.MIN_MODES || k > SignScanBatch.MAX_MODES) {
            return "The active combination carries " + k + " modes. The sweep needs"
                    + " between " + SignScanBatch.MIN_MODES + " and "
                    + SignScanBatch.MAX_MODES + ".";
        }

        Tunnel tunnel = controller.getActiveTunnelByStruct(structure);
        if (tunnel == null) {
            return "No tunnel is active for " + structure.getName()
                    + ". Load and select the tunnel first.";
        }

        // The one precondition runBatch does NOT check up front, because the
        // fixed-amplitude path never needs it. Two of the three runs here derive
        // their amplitude from K, so an unresolvable Calpha set would halt run 2
        // after run 1 had already written 32 folders.
        List<Atom> calphas = controller.getCalphaAtomsForPredictedK(structure);
        if (calphas == null || calphas.isEmpty()) {
            return "No C-alpha set could be resolved for " + structure.getName()
                    + ", so the per-combination amplitude cannot be derived."
                    + " The modes may not be converted to vibrational.";
        }
        return null;
    }

    // ------------------------------------------------ directory preparation

    /**
     * Why the parent directory cannot be used, or null when it can.
     *
     * <p>REFUSE, never overwrite. A half-overwritten run is the worst outcome
     * available here: the folder names and file counts would look right and the
     * coordinates would be a mixture of two sweeps, which no later comparison
     * could detect.</p>
     *
     * <p>An existing but EMPTY directory is fine — that is what a chooser leaves
     * behind when someone creates the folder in the dialog.</p>
     *
     * @param parent the directory the chooser returned
     * @return the refusal in words, or null when all three subdirectories are
     * absent or empty
     */
    static String describeDirectoryRefusal(File parent) {
        return describeDirectoryRefusal(parent, RUNS);
    }

    /**
     * The same refusal, for any run set. {@link SignScanLadderBatch} writes its
     * own four directories under the same rule.
     */
    static String describeDirectoryRefusal(File parent, Run[] runs) {
        if (parent == null) {
            return "No parent directory was given.";
        }
        if (parent.exists() && !parent.isDirectory()) {
            return parent.getAbsolutePath() + " exists and is not a directory.";
        }
        List<String> blocked = new ArrayList<>();
        for (Run r : runs) {
            File d = new File(parent, r.dirName);
            if (!d.exists()) {
                continue;
            }
            if (!d.isDirectory()) {
                blocked.add(r.dirName + " (exists and is not a directory)");
                continue;
            }
            String[] kids = d.list();
            if (kids != null && kids.length > 0) {
                blocked.add(r.dirName + " (already holds " + kids.length + " entries)");
            }
        }
        if (blocked.isEmpty()) {
            return null;
        }
        return "Refusing to overwrite. Already present and non-empty under "
                + parent.getAbsolutePath() + ": " + String.join(", ", blocked)
                + ". Choose an empty parent directory, or move these aside.";
    }

    // ------------------------------------------------------------ the driver

    /**
     * Runs the three sweeps back to back on the single sweep worker and writes
     * the manifest. Returns immediately; the work happens off the calling thread.
     *
     * <p>ONE posted task, not three. The sweeps mutate one shared structure, so
     * three separate posts would leave gaps on the queue where anything else
     * could run against it.</p>
     */
    public static void submit(final File parent) {
        submit(parent, SignScanBatch.BatchRun.withBar("Verification triple"));
    }

    /** The triple with its own run (B2g): its Cancel and every trigger of its sweeps' work stop it, as a stop. */
    public static org.openide.util.RequestProcessor.Task submit(final File parent, final SignScanBatch.BatchRun run) {
        return SignScanBatch.postToWorker(new Runnable() {
            @Override
            public void run() {
                try {
                    runTriple(parent, run);
                } catch (Exception ex) {
                    LOG.log(Level.SEVERE, "WP6VERIFY aborted", ex);
                } finally {
                    run.finishBar();
                }
            }
        });
    }

    static void runTriple(File parent) throws Exception {
        runTriple(parent, new SignScanBatch.BatchRun());
    }

    static void runTriple(File parent, SignScanBatch.BatchRun run) throws Exception {
        runSequence(parent, RUNS, "WP6VERIFY", "wp6_manifest.json",
                "1 control at the fixed amplitude, 2 targeted",
                "WP6 verification triple. Written by"
                + " cz.caver.nma.batch.SignScanVerificationBatch. Run 1 is the"
                + " fixed-amplitude control; runs 2 and 3 are the targeted pair"
                + " whose shared coefficients make the geometry identity check"
                + " possible.", null, run);
    }

    /**
     * Runs a set of sweeps back to back and writes a manifest.
     *
     * <p>The triple and the ladder differ only in WHICH targets they run and what
     * they call the result. The sequencing, the halt rule, the folder creation and
     * the manifest are the same job, so they are one implementation: a second copy
     * would be a second place for the halt rule to drift.</p>
     *
     * @param runs the sweeps, in order
     * @param tag the log marker prefix, e.g. {@code WP6VERIFY}
     * @param manifestName the manifest file name, written under {@code parent}
     * @param blurb a short parenthetical for the BEGIN line
     * @param about the manifest's {@code _about} text
     * @param extraManifestFields raw JSON key/value lines to splice into the
     * manifest before {@code runs}, or null; each must end with a comma
     */
    static void runSequence(File parent, Run[] runs, String tag, String manifestName,
            String blurb, String about, String extraManifestFields) throws Exception {
        runSequence(parent, runs, tag, manifestName, blurb, about, extraManifestFields, new SignScanBatch.BatchRun());
    }

    /**
     * The sequence under one run's stop (B2g): a stop ends the run in progress, starts no other, and the manifest says
     * stopped; nothing of a stopped sequence reads as complete.
     */
    static void runSequence(File parent, Run[] runs, String tag, String manifestName,
            String blurb, String about, String extraManifestFields, SignScanBatch.BatchRun run) throws Exception {
        LOG.info(tag + "_BEGIN parent=" + parent.getAbsolutePath()
                + " runs=" + runs.length
                + " (" + blurb + ")"
                + " log=" + logFilePath());

        List<String> entries = new ArrayList<>();
        boolean allCompleted = true;
        String structureName = null;
        String tunnelName = null;
        List<Integer> modeNumbers = Collections.emptyList();
        String stopped = null;

        for (int i = 0; i < runs.length; i++) {
            Run r = runs[i];
            if (run.isStopRequested()) {
                stopped = "cancelled from its progress bar";
                LOG.info(tag + "_STOPPED before run " + (i + 1) + "/" + runs.length + ": " + stopped
                        + ". The remaining runs were not started.");
                allCompleted = false;
                break;
            }
            File dir = new File(parent, r.dirName);
            if (!dir.isDirectory() && !dir.mkdirs()) {
                LOG.severe(tag + "_HALT cannot create " + dir.getAbsolutePath());
                allCompleted = false;
                break;
            }

            long t0 = System.currentTimeMillis();
            LOG.info(tag + "_RUN_BEGIN " + (i + 1) + "/" + runs.length
                    + " name=" + r.dirName
                    + " target=" + (r.target == null ? "none (fixed amplitude)"
                            : String.format(Locale.US, "%.6g", r.target))
                    + " dir=" + dir.getAbsolutePath());

            SignScanBatch.BatchOutcome outcome = SignScanBatch.runBatch(dir, r.target, run);
            long t1 = System.currentTimeMillis();

            if (outcome.structureName != null) {
                structureName = outcome.structureName;
                tunnelName = outcome.tunnelName;
                modeNumbers = outcome.modeNumbers;
            }
            entries.add(manifestEntry(r, dir, t0, t1, outcome));

            LOG.info(tag + "_RUN_END " + (i + 1) + "/" + runs.length
                    + " name=" + r.dirName
                    + " completed=" + outcome.completed
                    + " combinations=" + outcome.combinations.size()
                    + " folders=" + countCombinationFolders(dir)
                    + String.format(Locale.US, " elapsedSeconds=%.1f", (t1 - t0) / 1000.0)
                    + (outcome.completed ? "" : " haltReason=" + outcome.haltReason));

            if (outcome.isStopped()) {
                // a stop, not a finding (B2g): logged as a stop, and the manifest says so
                stopped = outcome.haltReason;
                LOG.info(tag + "_STOPPED run " + (i + 1) + "/" + runs.length
                        + " (" + r.dirName + "): " + stopped
                        + ". The remaining runs were not started; each folder on disk is whole.");
                allCompleted = false;
                break;
            }
            if (!outcome.completed) {
                // A partial result is a finding. Stop the sequence: the runs are
                // only comparable against each other if all of them are complete,
                // and continuing would produce a directory that looks like a
                // usable run and is not.
                LOG.severe(tag + "_HALT run " + (i + 1) + "/" + runs.length
                        + " (" + r.dirName + ") did not complete: "
                        + outcome.haltReason
                        + ". The remaining runs were NOT started. What is on disk"
                        + " up to this point is valid and can be inspected.");
                allCompleted = false;
                break;
            }
        }

        File manifest = new File(parent, manifestName);
        writeManifest(manifest, parent, allCompleted, structureName, tunnelName,
                modeNumbers, entries, about, extraManifestFields, stopped);
        LOG.info(tag + "_END allCompleted=" + allCompleted
                + " runs=" + entries.size() + "/" + runs.length
                + " manifest=" + manifest.getAbsolutePath());
    }

    // ------------------------------------------------------------- manifest

    /** Counts {@code comb_*} subdirectories, and the PDBs in the first of them. */
    private static int countCombinationFolders(File dir) {
        File[] kids = dir.listFiles();
        if (kids == null) {
            return 0;
        }
        int n = 0;
        for (File f : kids) {
            if (f.isDirectory() && f.getName().startsWith("comb_")) {
                n++;
            }
        }
        return n;
    }

    /** PDB counts per combination folder, as a sorted distinct list. */
    private static List<Integer> pdbCountsPerFolder(File dir) {
        File[] kids = dir.listFiles();
        List<Integer> counts = new ArrayList<>();
        if (kids == null) {
            return counts;
        }
        for (File f : kids) {
            if (!f.isDirectory() || !f.getName().startsWith("comb_")) {
                continue;
            }
            String[] pdbs = f.list((d, name) -> name.endsWith(".pdb"));
            counts.add(pdbs == null ? 0 : pdbs.length);
        }
        Collections.sort(counts);
        List<Integer> distinct = new ArrayList<>();
        for (Integer c : counts) {
            if (distinct.isEmpty() || !distinct.get(distinct.size() - 1).equals(c)) {
                distinct.add(c);
            }
        }
        return distinct;
    }

    static String manifestEntry(Run r, File dir, long t0, long t1,
            SignScanBatch.BatchOutcome outcome) {
        StringBuilder sb = new StringBuilder();
        sb.append("    {\n");
        sb.append("      \"name\": ").append(json(r.dirName)).append(",\n");
        sb.append("      \"target_rmsd_ca\": ")
                .append(r.target == null ? "null" : String.format(Locale.US, "%.10g", r.target))
                .append(",\n");
        sb.append("      \"directory\": ").append(json(dir.getAbsolutePath())).append(",\n");
        sb.append("      \"started\": ").append(json(iso(t0))).append(",\n");
        sb.append("      \"ended\": ").append(json(iso(t1))).append(",\n");
        sb.append("      \"elapsed_seconds\": ")
                .append(String.format(Locale.US, "%.3f", (t1 - t0) / 1000.0)).append(",\n");
        sb.append("      \"completed\": ").append(outcome.completed).append(",\n");
        sb.append("      \"halt_reason\": ")
                .append(outcome.haltReason == null ? "null" : json(outcome.haltReason))
                .append(",\n");
        sb.append("      \"combination_folders\": ").append(countCombinationFolders(dir)).append(",\n");
        sb.append("      \"pdbs_per_folder_distinct\": ")
                .append(pdbCountsPerFolder(dir).toString()).append(",\n");
        sb.append("      \"combinations\": [\n");
        for (int i = 0; i < outcome.combinations.size(); i++) {
            SignScanBatch.CombinationRecord c = outcome.combinations.get(i);
            sb.append("        {\"mask\": ").append(c.mask)
                    .append(", \"folder\": ").append(json(c.folder))
                    .append(", \"k\": ")
                    .append(c.k == null ? "null" : String.format(Locale.US, "%.10g", c.k))
                    .append(", \"amplitude\": ")
                    .append(String.format(Locale.US, "%.10g", c.amplitude))
                    .append("}").append(i + 1 < outcome.combinations.size() ? "," : "")
                    .append("\n");
        }
        sb.append("      ]\n");
        sb.append("    }");
        return sb.toString();
    }

    static void writeManifest(File manifest, File parent, boolean allCompleted,
            String structureName, String tunnelName, List<Integer> modeNumbers,
            List<String> entries) {
        writeManifest(manifest, parent, allCompleted, structureName, tunnelName,
                modeNumbers, entries,
                "WP6 verification triple. Written by"
                + " cz.caver.nma.batch.SignScanVerificationBatch. Run 1 is the"
                + " fixed-amplitude control; runs 2 and 3 are the targeted pair"
                + " whose shared coefficients make the geometry identity check"
                + " possible.", null);
    }

    static void writeManifest(File manifest, File parent, boolean allCompleted,
            String structureName, String tunnelName, List<Integer> modeNumbers,
            List<String> entries, String about, String extraFields) {
        writeManifest(manifest, parent, allCompleted, structureName, tunnelName, modeNumbers, entries, about,
                extraFields, null);
    }

    /** The manifest; a stopped sequence's names its stop (B2g), which a completed one does not carry. */
    static void writeManifest(File manifest, File parent, boolean allCompleted,
            String structureName, String tunnelName, List<Integer> modeNumbers,
            List<String> entries, String about, String extraFields, String stopped) {
        try (Writer w = new OutputStreamWriter(
                Files.newOutputStream(manifest.toPath()), StandardCharsets.UTF_8)) {
            w.write("{\n");
            w.write("  \"_about\": " + json(about) + ",\n");
            w.write("  \"generated\": " + json(iso(System.currentTimeMillis())) + ",\n");
            w.write("  \"build\": " + json(cz.caver.nma.BuildInfo.line()) + ",\n");
            w.write("  \"parent\": " + json(parent.getAbsolutePath()) + ",\n");
            w.write("  \"all_runs_completed\": " + allCompleted + ",\n");
            if (stopped != null) {
                w.write("  \"stopped\": " + json(stopped) + ",\n");
            }
            w.write("  \"structure\": "
                    + (structureName == null ? "null" : json(structureName)) + ",\n");
            w.write("  \"tunnel\": "
                    + (tunnelName == null ? "null" : json(tunnelName)) + ",\n");
            w.write("  \"_modes_note\": " + json("mode numbers are 1-based and in"
                    + " getNmaSet() iteration order, which is the order buildSignMap"
                    + " walks and therefore the order the sign vectors index")
                    + ",\n");
            w.write("  \"modes\": " + modeNumbers.toString() + ",\n");
            w.write("  \"fixed_amplitude\": "
                    + String.format(Locale.US, "%.10g", SignScanBatch.AMPLITUDE) + ",\n");
            w.write("  \"rmsd_window\": "
                    + String.format(Locale.US, "%.10g",
                            AllAtomGateEstimator.RMSD_WINDOW) + ",\n");
            w.write("  \"log_file\": " + json(logFilePath()) + ",\n");
            if (extraFields != null && !extraFields.isEmpty()) {
                w.write(extraFields);
            }
            w.write("  \"runs\": [\n");
            w.write(String.join(",\n", entries));
            w.write("\n  ]\n");
            w.write("}\n");
        } catch (IOException ex) {
            LOG.log(Level.SEVERE, "WP6VERIFY: manifest not written to "
                    + manifest.getAbsolutePath(), ex);
        }
    }

    /** Where the platform writes {@code messages.log} for this user directory. */
    static String logFilePath() {
        String userDir = System.getProperty("netbeans.user");
        if (userDir == null || userDir.isEmpty()) {
            return "unknown (netbeans.user is not set)";
        }
        return new File(new File(new File(userDir, "var"), "log"), "messages.log")
                .getAbsolutePath();
    }

    private static String iso(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(millis));
    }

    /** Minimal JSON string escaping: the values here are paths and names. */
    static String json(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    /** For the action's refusal dialog: the three directory names, in order. */
    static List<String> runDirectoryNames(Run[] runs) {
        List<String> out = new ArrayList<>(runs.length);
        for (Run r : runs) {
            out.add(r.dirName);
        }
        return Collections.unmodifiableList(out);
    }

    /** For the action's refusal dialog: the three directory names, in order. */
    static List<String> runDirectoryNames() {
        List<String> out = new ArrayList<>(RUNS.length);
        for (Run r : RUNS) {
            out.add(r.dirName);
        }
        return Collections.unmodifiableList(out);
    }

    static {
        // The pairing the whole check rests on, asserted at class load so a
        // future edit to RUNS cannot quietly break it: the two targeted runs must
        // differ by a factor of three, which is what makes fraction 0.75 of the
        // first equal fraction 0.25 of the second.
        List<Double> targets = new ArrayList<>();
        for (Run r : RUNS) {
            if (r.target != null) {
                targets.add(r.target);
            }
        }
        if (targets.size() != 2 || Math.abs(targets.get(1) - 3.0 * targets.get(0)) > 1e-12) {
            throw new IllegalStateException("WP6 verification targets must be t and 3t,"
                    + " otherwise the shared-coefficient identity does not hold: "
                    + Arrays.toString(targets.toArray()));
        }
    }
}
