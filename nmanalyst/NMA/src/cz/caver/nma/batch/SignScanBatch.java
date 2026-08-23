package cz.caver.nma.batch;

import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.loader.pdb.PDBStructureExporter;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.util.EDTStructureModifier;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;

/**
 * Batch tool: sweep every distinct sign combination of the active mode set and
 * export one conformer trajectory per combination, in a single session.
 *
 * <p><b>THIS IS A BATCH TOOL, NOT A PRODUCTION PATH.</b> Nothing in the shipped
 * UI reaches it; it is invoked only from its own clearly-labelled action. It
 * modifies no existing method — {@code computeCombineFromChart},
 * {@code computeCombine} and {@code compTrajectoryUnified} are untouched.</p>
 *
 * <h2>Why it replicates path (a) instead of calling it</h2>
 *
 * {@code NMAController.computeCombineFromChart} reads
 * {@code activeCnmvPhaseSelection} and, when a stale CNMV column selection is
 * present with a matching mode count, OVERWRITES the caller's phases with it.
 * Over 32 iterations that would silently compute the same GUI-selected sign
 * vector 32 times. So this driver replicates that method's load-bearing
 * preparation and never calls it. It also nulls the selection once before the
 * loop so no other path can reintroduce the contamination.
 *
 * <h2>The 32, and the fold rule</h2>
 *
 * Six modes give 64 sign vectors. A vector {@code v} and its all-flipped
 * negation {@code -v} produce the SAME set of frames, so only 32 are distinct.
 * That is exact, not approximate: at coefficient {@code -c} the C-alpha
 * displacement under {@code v} is {@code -c * sum(s_i * v_i)}, and at
 * {@code +c} under {@code -v} it is {@code +c * sum(-s_i * v_i)} — the same
 * vector — and the side-chain rebuild is a pure function of that C-alpha map.
 * The two sweeps are therefore bit-identical, one traversed in reverse.
 *
 * <p>The canonical 32 are enumerated by FIXING THE SIGN OF THE FIRST MODE
 * POSITIVE and varying the other five: mask bits 0..4 of {@code 0..31} give the
 * signs of modes 2..6 in {@code getNmaSet()} iteration order. A combination
 * recorded elsewhere with a negative first mode folds into this set by negating
 * all six.</p>
 *
 * <h2>Guards, and what they do not cover</h2>
 *
 * <ul>
 *   <li><b>G1, precondition, HALTS the batch.</b> The phase list must be
 *       non-empty and the same size as the mode set. That mismatch is the sole
 *       trigger of {@code buildSignMap}'s silent all-positive fallback, which
 *       would produce a valid-looking trajectory for the wrong signs. A failure
 *       here is a driver bug, so the batch stops rather than continuing.</li>
 *   <li><b>G2, post-sweep readback, FAILS one combination.</b> The phases are
 *       re-read after the sweep and compared to what was requested, which
 *       catches any path that overwrote them.</li>
 *   <li><b>G3, frame count, FAILS one combination.</b> A partially-computed
 *       sweep is fatal for that combination: {@code currSnapMapBySnapId} is
 *       never cleared and is shared across combinations, so a short write
 *       leaves the PREVIOUS combination's frames readable under the missing
 *       indices. No salvage is attempted.</li>
 * </ul>
 *
 * <p><b>Residual not covered in-process:</b> a defect inside
 * {@code buildSignMap} itself. Its computed echo is written through
 * {@code com.caversoft.log.Log}, which cannot be intercepted from here, so this
 * driver emits its own REQUESTED echo in the identical format and the two lines
 * are diffed offline. That diff, plus the seven-run reproduction, are the
 * backstops.</p>
 *
 * @author pierreb
 */
public final class SignScanBatch {

    /**
     * Ungated, and on the same JUL bridge as the benchmark taps. The batch
     * record must not be silenced by {@code log.cz.caver.nma=OFF}, which
     * already suppresses {@code [CONFORMER_PROVENANCE]}.
     */
    private static final Logger LOG = Logger.getLogger("NMAnalyst.SignScan");

    /** Single worker: the sweeps mutate one structure and must not overlap. */
    private static final RequestProcessor RP
            = new RequestProcessor("NMA-sign-scan", 1, true);

    /** Conformer amplitude for every combination, matching the documented runs. */
    static final float AMPLITUDE = 25.0f;

    /** Six modes: 2^5 canonical vectors after the fold. */
    static final int EXPECTED_MODES = 6;

    /** Nine forward frames plus eight mirrored. A short sweep is G3. */
    static final int EXPECTED_FRAMES = 17;

    private SignScanBatch() {
    }

    /**
     * Submits the batch to a background thread and returns immediately.
     *
     * <p>NOT run inline. The sweep blocks on
     * {@code applyTrajectoryModifications(...).get()}, whose future can only be
     * completed by the EDT; calling that from the EDT would deadlock.</p>
     */
    public static void submit(final File batchRoot) {
        RP.post(new Runnable() {
            @Override
            public void run() {
                try {
                    runBatch(batchRoot);
                } catch (Exception ex) {
                    LOG.log(Level.SEVERE, "SIGNSCAN aborted", ex);
                }
            }
        });
    }

    // ------------------------------------------------------------ the batch

    static void runBatch(File batchRoot) throws Exception {
        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        StructureController structureController
                = Lookup.getDefault().lookup(StructureController.class);
        if (controller == null || structureController == null) {
            LOG.severe("SIGNSCAN: controllers unavailable — nothing done.");
            return;
        }

        Structure structure = controller.getSelectedStructure();
        if (structure == null) {
            LOG.severe("SIGNSCAN: no selected structure — nothing done.");
            return;
        }
        ModeTrajectory modeTraj = controller.getTopCompModeTrajectory(structure);
        if (modeTraj == null) {
            LOG.severe("SIGNSCAN: no mode trajectory for " + structure.getName());
            return;
        }
        // Every later step uses the trajectory's own structure, never the
        // selected one: computeCombineFromChart mixes the two, and if the
        // selection drifts mid-batch the phases land on a different structure's
        // combination than the one being swept.
        structure = modeTraj.getStructure();

        NMACombination comb = controller.getActiveCombinationByStruct(structure);
        if (comb == null || comb.getNmaSet().size() != EXPECTED_MODES) {
            LOG.severe("SIGNSCAN: active combination is null or not "
                    + EXPECTED_MODES + " modes — nothing done.");
            return;
        }
        Tunnel tunnel = controller.getActiveTunnelByStruct(structure);
        if (tunnel == null) {
            LOG.severe("SIGNSCAN: no active tunnel — the gate line would never be"
                    + " emitted. Select the tunnel first.");
            return;
        }
        if (!batchRoot.isDirectory() && !batchRoot.mkdirs()) {
            LOG.severe("SIGNSCAN: cannot create batch root " + batchRoot);
            return;
        }

        // Modes in getNmaSet() order. That order is insertion order (the set is
        // a LinkedHashSet) and is the order buildSignMap will iterate, so a
        // phase list built by walking it is positionally aligned by
        // construction rather than by an assumption about sorting.
        List<NMA> modes = new ArrayList<>(comb.getNmaSet());
        int[] display = new int[modes.size()];
        for (int i = 0; i < modes.size(); i++) {
            display[i] = modes.get(i).getNumber() + 1;
        }

        // Belt-and-braces: no path may reintroduce the CNMV selection.
        controller.setActiveCnmvPhaseSelection(null);

        Optional<NMAResult> nmaRes
                = controller.getLatestCompletedNMAResultByStructure(structure);
        if (nmaRes.isPresent()
                && nmaRes.get().getNMAs().getResidueMassHashMap().isEmpty()) {
            nmaRes.get().getNMAs().loadMassesDataFromFile();
        }

        LOG.info("SIGNSCAN_BEGIN structure=" + structure.getName()
                + " tunnel=" + tunnel.getName()
                + " modes=" + Arrays.toString(display)
                + " amplitude=" + AMPLITUDE
                + " combinations=32"
                + " root=" + batchRoot.getAbsolutePath()
                + " enumeration=first-mode-fixed-positive,bits0..4=modes2..6;"
                + " v and -v are the same sweep reversed"
                + " guards=G1-halt,G2-readback,G3-framecount"
                + " residual=a defect inside buildSignMap is NOT covered in process;"
                + " diff SIGNSCAN_REQUESTED against the computed echo offline");

        List<String> passed = new ArrayList<>();
        List<String> failed = new ArrayList<>();

        for (int mask = 0; mask < 32; mask++) {
            float[] signs = signsForMask(mask, modes.size());
            String label = folderName(display, signs);
            String echo = echoOf(display, signs);

            LOG.info("SIGNSCAN_REQUESTED mask=" + mask + " " + echo + " folder=" + label);

            // Loop hygiene. These three controller maps are unguarded shared
            // state that the trajectory path never clears, so a sphere that
            // takes the empty-atom-list branch would keep the previous
            // combination's entry. Free, and correct in advance of any tap
            // change that starts reading them.
            controller.clearSphereComputationMaps();

            EDTStructureModifier.TrajectoryModificationResult result;
            structureController.lockStructureWrite(structure);
            try {
                // Fresh list every iteration: setPhases stores BY REFERENCE, so
                // a reused list would be mutated under the combination and
                // under any deferred read of it.
                List<Float> phases = new ArrayList<>(signs.length);
                for (float s : signs) {
                    phases.add(s);
                }
                comb.setPhases(phases);

                if (!phasePreconditionHolds(comb)) {
                    LOG.severe("SIGNSCAN_HALT G1 failed at mask=" + mask
                            + ": phases=" + comb.getPhases()
                            + " modes=" + comb.getNmaSet().size()
                            + " — this is a driver bug, not a data problem.");
                    return;
                }

                modeTraj.setConformerAmplitude(AMPLITUDE);
                result = modeTraj.compTrajectoryUnified(comb.getNmaSet(), null);
            } finally {
                structureController.unlockStructureWrite(structure);
            }

            if (result == null) {
                failed.add(label + " (compute returned null)");
                LOG.warning("SIGNSCAN_FAILED mask=" + mask + " reason=null-result");
                continue;
            }
            if (!frameCountAcceptable(result.getSnapshots().size())) {
                // G3. In-memory equivalent of skipped>0: a short sweep means
                // frames were dropped, and the stale ones from the previous
                // combination remain readable under the missing indices.
                failed.add(label + " (G3 frames=" + result.getSnapshots().size() + ")");
                LOG.warning("SIGNSCAN_FAILED mask=" + mask + " reason=G3 frames="
                        + result.getSnapshots().size() + " expected=" + EXPECTED_FRAMES);
                continue;
            }
            if (!requestedSignsSurvived(comb, signs)) {
                // G2. Something overwrote the phases between setPhases and here.
                failed.add(label + " (G2 phases overwritten -> " + comb.getPhases() + ")");
                LOG.warning("SIGNSCAN_FAILED mask=" + mask + " reason=G2 phases="
                        + comb.getPhases());
                continue;
            }

            // Step 8: frames reach the structure. Blocking, off the EDT.
            EDTStructureModifier.applyTrajectoryModifications(structure, result).get();

            // Step 9: this is what reaches addTunnelSnapshsotFromTrajectory and
            // therefore emits TRAJ_GATE / TRAJ_FRAME. buildTrajFrameGate does
            // its own zero-displacement argmin per sweep, so no gate index is
            // carried between combinations.
            controller.fixTunnelSnapshotOnTrajectory(modeTraj, structure, false);

            File dir = new File(batchRoot, label);
            int written = exportSnapshots(structure, dir);
            if (written != EXPECTED_FRAMES) {
                failed.add(label + " (export wrote " + written + ")");
                LOG.warning("SIGNSCAN_FAILED mask=" + mask + " reason=export written="
                        + written);
                continue;
            }

            passed.add(label);
            LOG.info("SIGNSCAN_PASSED mask=" + mask + " " + echo
                    + " frames=" + written + " folder=" + dir.getAbsolutePath());
        }

        LOG.info("SIGNSCAN_END passed=" + passed.size() + " failed=" + failed.size());
        for (String p : passed) {
            LOG.info("SIGNSCAN_SUMMARY PASSED " + p);
        }
        for (String f : failed) {
            LOG.info("SIGNSCAN_SUMMARY FAILED " + f);
        }
    }

    // ------------------------------------------------------------- helpers

    /**
     * G1. The sole trigger of {@code buildSignMap}'s silent all-positive
     * fallback: a null, empty, or wrong-sized phase list.
     */
    static boolean phasePreconditionHolds(NMACombination comb) {
        return comb != null
                && phasePreconditionHolds(comb.getPhases(), comb.getNmaSet().size());
    }

    /** G1, on the two values that decide it, so it is testable without the app. */
    static boolean phasePreconditionHolds(List<Float> phases, int modeCount) {
        return phases != null && !phases.isEmpty() && phases.size() == modeCount;
    }

    /**
     * G3. A sweep that produced fewer than every frame is fatal for that
     * combination — the stale frames of the previous one stay readable under
     * the missing indices.
     */
    static boolean frameCountAcceptable(int produced) {
        return produced == EXPECTED_FRAMES;
    }

    /** G2. Did the phases this driver set survive the sweep unchanged? */
    static boolean requestedSignsSurvived(NMACombination comb, float[] requested) {
        return requestedSignsSurvived(comb == null ? null : comb.getPhases(), requested);
    }

    /** G2, on the phase list alone, so it is testable without the app. */
    static boolean requestedSignsSurvived(List<Float> now, float[] requested) {
        if (now == null || now.size() != requested.length) {
            return false;
        }
        for (int i = 0; i < requested.length; i++) {
            Float f = now.get(i);
            if (f == null || Math.signum(f) != Math.signum(requested[i])) {
                return false;
            }
        }
        return true;
    }

    /**
     * Canonical enumeration: mode 1 is always positive; bits 0..4 of the mask
     * give the signs of modes 2..6 in {@code getNmaSet()} order.
     */
    static float[] signsForMask(int mask, int modeCount) {
        float[] signs = new float[modeCount];
        signs[0] = 1f;
        for (int i = 1; i < modeCount; i++) {
            signs[i] = ((mask >> (i - 1)) & 1) == 0 ? 1f : -1f;
        }
        return signs;
    }

    /** {@code [11, 33, 36, 61, -63, -69]} — the format the app's echo uses. */
    static String echoOf(int[] display, float[] signs) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < display.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            if (signs[i] < 0f) {
                sb.append('-');
            }
            sb.append(display[i]);
        }
        return sb.append(']').toString();
    }

    /**
     * {@code comb_p11_m33_p36_p61_m63_m69} — signed mode vector in mode order,
     * so a folder maps back to its combination without consulting the log.
     */
    static String folderName(int[] display, float[] signs) {
        StringBuilder sb = new StringBuilder("comb");
        for (int i = 0; i < display.length; i++) {
            sb.append('_').append(signs[i] < 0f ? 'm' : 'p').append(display[i]);
        }
        return sb.toString();
    }

    /**
     * Writes every snapshot of the structure as {@code <name>_%04d.pdb}, the
     * same naming the interactive export produces.
     *
     * <p>Calls {@code PDBStructureExporter} directly and synchronously.
     * {@code Functions.exportStructureTrajectoryToPDB} is asynchronous
     * fire-and-forget with a static task handle overwritten per call, so a
     * 32-iteration loop could not wait on any particular export.</p>
     */
    static int exportSnapshots(Structure structure, File dir) {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            LOG.warning("SIGNSCAN: cannot create " + dir);
            return -1;
        }
        int written = 0;
        PDBStructureExporter exporter = new PDBStructureExporter();
        for (int s = 0; s < structure.getSnapshotCount(); s++) {
            File file = new File(dir, structure.toString() + String.format("_%04d.pdb", s + 1));
            try {
                exporter.exportStructure(structure, s, file, false);
                written++;
            } catch (StructureExportException ex) {
                LOG.log(Level.WARNING, "SIGNSCAN: export failed for snapshot " + s, ex);
                return written;
            }
        }
        return written;
    }

    /** The canonical 32, for tests and for the offline ranker's expectations. */
    static List<float[]> canonicalVectors(int modeCount) {
        List<float[]> out = new ArrayList<>(32);
        for (int mask = 0; mask < 32; mask++) {
            out.add(signsForMask(mask, modeCount));
        }
        return Collections.unmodifiableList(out);
    }
}
