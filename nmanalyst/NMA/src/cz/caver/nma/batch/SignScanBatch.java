package cz.caver.nma.batch;

import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.loader.pdb.PDBStructureExporter;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.asymmetric.search.LiningResidues;
import cz.caver.nma.GateScanTable;
import cz.caver.nma.NMAController;
import cz.caver.nma.StorableGateScanProvenance;
import cz.caver.nma.StorableGateScanRow;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.util.EDTStructureModifier;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.vecmath.Vector3f;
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

        // ---- the gate, once, before the loop
        //
        // THIS IS NOW THE APPLICATION'S OWN GATE DETECTION, not a cross-check
        // against anything: the argmin of the estimator's zero-displacement
        // output, which is the identification the offline instrument validated
        // against CAVER's profile and the Phe68 chemistry. Both numbers are
        // needed -- the index says which sphere the table measures, refBaseR is
        // the denominator of every opening percentage in it.
        //
        // Read the snapshot id FRESH. It can be relocated after a tunnel is
        // activated, and a value captured earlier goes stale silently; the
        // trajectory sweep's own gate call carries the same warning.
        final int refSnapshotId = resolveGateReferenceSnapshotId(controller, tunnel);
        float[] gate = controller.resolveGateIndexAndBaseRadius(tunnel, refSnapshotId);
        if (gate == null) {
            LOG.severe("SIGNSCAN: the gate could not be established for tunnel "
                    + tunnel.getName() + " at reference snapshot " + refSnapshotId
                    + " — no gate-scan table will be computed. The sweep continues.");
        }
        final int gateIndex = gate == null ? -1 : (int) gate[0];
        final double refBaseR = gate == null ? Double.NaN : gate[1];
        if (gate != null) {
            LOG.info(String.format("GATESCAN_GATE gateIndex=%d refBaseR=%.4f"
                    + " refSnapshotId=%d tunnel=%s", gateIndex, refBaseR,
                    refSnapshotId, tunnel.getName()));
        }

        // The all-atom pool and the lining set, both built once: neither depends
        // on the sign vector. The pool is every non-solvent amino-acid atom at
        // the reference; the lining set only decides the in-lining flag.
        final Map<Atom, Vector3f> referenceAllAtom = (gate == null)
                ? null
                : AllAtomGateEstimator.buildAllAtomReference(
                        structure,
                        controller.getActiveInitialStructureSnapshotIdByStruct(structure),
                        controller);
        Set<Residue> liningResidues = null;
        if (gate != null) {
            try {
                liningResidues = new LiningResidues().getResidues(structure, tunnel, refSnapshotId);
            } catch (RuntimeException ex) {
                LOG.warning("SIGNSCAN: lining residues unavailable (" + ex
                        + "); in-lining flags will be reported false.");
            }
            LOG.info("GATESCAN_POOL allAtom=" + referenceAllAtom.size()
                    + " liningResidues=" + (liningResidues == null ? 0 : liningResidues.size()));
        }
        final Set<Residue> lining = liningResidues;
        final Map<String, AllAtomGateEstimator.Result> gateRows = new LinkedHashMap<>();
        final Map<String, List<Integer>> gatePhases = new LinkedHashMap<>();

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

            // Step 9b: the all-atom gate measurement, FROM MEMORY.
            //
            // getCurrSnapMapBySnapId holds this combination's forward frames at
            // full precision, keyed 1..N in coefficient order (the mirrored leg
            // is assembled separately from them and is not in this map). Reading
            // it here rather than re-reading the PDBs about to be written avoids
            // the exporter's %8.3f quantisation entirely -- the regression
            // harness deliberately goes the other way and reads the PDBs, so that
            // it compares like for like against the offline oracle.
            //
            // Purely additive: the export below is unchanged and still runs.
            if (gate != null) {
                try {
                    AllAtomGateEstimator.Result r = AllAtomGateEstimator.estimate(
                            controller, tunnel, referenceAllAtom,
                            modeTraj.getCurrSnapMapBySnapId(),
                            AllAtomGateEstimator.coefficientsByFrameIndex(
                                    AMPLITUDE, modeTraj.getTrajRangeNegPos()),
                            gateIndex, refBaseR, lining, null);
                    gateRows.put(label, r);
                    gatePhases.put(label, signedModeNumbers(display, signs));
                    LOG.info("GATESCAN_ROW " + label
                            + (r.cleanInWindow
                                    ? String.format(" peakCoeff=%+.2f gate=%.4f opening=%+.1f%%"
                                            + " atom=%s inLining=%b edge=%b",
                                            r.peakCoeff, r.gateRadius, r.openingPct,
                                            r.constraintAtom, r.inLining, r.windowEdge)
                                    : " no clean in-window peak"));
                } catch (RuntimeException ex) {
                    LOG.log(Level.WARNING, "GATESCAN_ROW_FAILED " + label, ex);
                }
            }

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

        // ---- assemble and stamp the gate-scan table
        if (gate != null && !gateRows.isEmpty()) {
            stampGateScanTable(controller, structure, tunnel, display,
                    gateIndex, refBaseR, gateRows, gatePhases);
        } else if (gate != null) {
            LOG.warning("GATESCAN_NOT_STAMPED no rows were measured; the controller"
                    + " table is left as it was.");
        }

        LOG.info("SIGNSCAN_END passed=" + passed.size() + " failed=" + failed.size());
        for (String p : passed) {
            LOG.info("SIGNSCAN_SUMMARY PASSED " + p);
        }
        for (String f : failed) {
            LOG.info("SIGNSCAN_SUMMARY FAILED " + f);
        }
    }

    // ------------------------------------------------- the gate-scan table

    /**
     * Identity of the estimator that produced the rows, carried in the
     * provenance block where the offline table carried {@code rederive.py}'s
     * sha256.
     *
     * <p>THE FIELD MEANS SOMETHING DIFFERENT NOW AND THE VALUE SAYS SO. The
     * offline table's {@code rederive_sha256} identified the Python instrument
     * that computed the radii. Those radii are now computed in-app, so no Python
     * ran and no such sha exists for this table; putting the project's pinned
     * rederive sha here would claim a provenance the numbers do not have. What
     * goes in instead is this estimator's own identity, so a reader can tell at a
     * glance which of the two produced a given table -- and an old workspace
     * carrying a real sha256 stays distinguishable from a new one carrying this.
     * {@code rederive.py} remains the independent instrument that validated the
     * method; the regression harness is where the two are compared.</p>
     */
    static final String ESTIMATOR_IDENTITY = "in-app:cz.caver.nma.batch.AllAtomGateEstimator";

    /** The signed 1-based mode numbers for one combination, in getNmaSet order. */
    static List<Integer> signedModeNumbers(int[] display, float[] signs) {
        List<Integer> out = new ArrayList<>(display.length);
        for (int i = 0; i < display.length; i++) {
            out.add(signs[i] < 0f ? -display[i] : display[i]);
        }
        return out;
    }

    /**
     * The snapshot the gate must be detected against.
     *
     * <p>WHY THIS IS NOT A PLAIN MAP READ. The batch takes its gate ONCE, before
     * the first sweep, and {@code activeInitialTunnelSnapshotIdMapByTunnel} is
     * only written when a trajectory is applied or a workspace is loaded. On a
     * tunnel the user has not swept in this session the map has no entry at all,
     * and {@code getActiveInitialTunnelSnapshotIdByTunnel} answers a plain
     * {@code 0} for "absent" — indistinguishable from a genuine reference of 0.
     * That is what produced {@code refSnapshotId=0} in the batch log.</p>
     *
     * <p>WHY IT MATTERED LESS THAN IT LOOKS, AND WHY IT STILL HAD TO CHANGE. On
     * {@code tun_cl_025_1} the answer was right by luck: before a sweep that
     * tunnel holds one snapshot and its id happens to be 0, so the default and
     * the truth coincide. They need not. {@code buildTrajFrameGate} resolves the
     * reference with {@code Tunnel.getTunnelSnapshotById}, which matches on the
     * snapshotId FIELD rather than a list index — so a wrong id measures a
     * different snapshot's geometry, or finds nothing and fails the gate for the
     * whole table. A tunnel reloaded with swept snapshots has a reference of 4,
     * not 0, and 17 snapshots to pick the wrong one from.</p>
     *
     * <p>THE RULE IS NOT REINVENTED HERE. When the map is empty this asks
     * {@link NMAController#setActiveInitialTunnelSnapshotId}, which owns the
     * decision (single-snapshot tunnels take that snapshot's own id, swept ones
     * the validated midpoint) and writes it, then re-reads. Every branch of that
     * method writes the map, so the re-read succeeds. This mirrors what the
     * sweep's own gate call at {@code addTunnelSnapshsotFromTrajectory} already
     * does: read the map through the Optional accessor so "absent" stays
     * distinguishable from "zero".</p>
     */
    private static int resolveGateReferenceSnapshotId(NMAController controller, Tunnel tunnel) {
        OptionalInt fromMap = controller.getActiveInitialTunnelSnapshotIdByTunnelOptional(tunnel);
        if (fromMap.isPresent()) {
            return fromMap.getAsInt();
        }
        controller.setActiveInitialTunnelSnapshotId(tunnel);
        OptionalInt resolved = controller.getActiveInitialTunnelSnapshotIdByTunnelOptional(tunnel);
        if (resolved.isPresent()) {
            LOG.info("GATESCAN_REF reference snapshot " + resolved.getAsInt()
                    + " resolved for " + tunnel.getName()
                    + " (the map held no entry before the first sweep)");
            return resolved.getAsInt();
        }
        // Unreachable while setActiveInitialTunnelSnapshotId writes on every
        // branch. Fail the gate rather than measure snapshot 0 on trust: the
        // batch logs SEVERE, skips the table, and the sweep still runs.
        LOG.warning("GATESCAN_REF no reference snapshot could be resolved for "
                + tunnel.getName() + "; the gate will not be established.");
        return -1;
    }

    /**
     * Converts the measured results into storable rows plus a provenance block
     * and installs them on the controller.
     *
     * <p>The rows are emitted in DESCENDING gate radius, so the stored order is
     * the ranking and a logged dump reads like the offline table. Rows with no
     * clean in-window peak sort last, which is where they belong in a ranking and
     * matches what the offline table did with them.</p>
     */
    private static void stampGateScanTable(NMAController controller, Structure structure,
            Tunnel tunnel, int[] display, int gateIndex, double refBaseR,
            Map<String, AllAtomGateEstimator.Result> results,
            Map<String, List<Integer>> phasesByKey) {

        List<Map.Entry<String, AllAtomGateEstimator.Result>> ordered
                = new ArrayList<>(results.entrySet());
        Collections.sort(ordered, new Comparator<Map.Entry<String, AllAtomGateEstimator.Result>>() {
            @Override
            public int compare(Map.Entry<String, AllAtomGateEstimator.Result> a,
                    Map.Entry<String, AllAtomGateEstimator.Result> b) {
                double ra = a.getValue().gateRadius == null ? -1.0 : a.getValue().gateRadius;
                double rb = b.getValue().gateRadius == null ? -1.0 : b.getValue().gateRadius;
                return Double.compare(rb, ra);
            }
        });

        List<StorableGateScanRow> rows = new ArrayList<>(ordered.size());
        int clean = 0;
        for (Map.Entry<String, AllAtomGateEstimator.Result> e : ordered) {
            AllAtomGateEstimator.Result r = e.getValue();
            StorableGateScanRow row = new StorableGateScanRow();
            row.key = e.getKey();
            row.phases = phasesByKey.get(e.getKey());
            row.peakCoeff = r.peakCoeff;
            row.gateRadius = r.gateRadius;
            row.openingPct = r.openingPct;
            row.constraintAtom = r.constraintAtom;
            row.inLining = r.inLining;
            row.windowEdge = r.windowEdge;
            row.cleanInWindow = r.cleanInWindow;
            row.run = "";
            rows.add(row);
            if (r.cleanInWindow) {
                clean++;
            }
        }

        StorableGateScanProvenance prov = new StorableGateScanProvenance();
        prov.structure = structure.getName();
        prov.tunnelName = tunnel.getName();
        prov.tunnelCaverId = tunnel.getId();
        List<Integer> modes = new ArrayList<>(display.length);
        for (int d : display) {
            modes.add(d);
        }
        prov.modes = modes;
        prov.gateSphereIndex = gateIndex;
        prov.refBaseR = refBaseR;
        prov.rederiveSha256 = ESTIMATOR_IDENTITY;

        controller.setGateScanTableByStruct(structure, new GateScanTable(prov, rows));

        LOG.info("GATESCAN_COMPUTED rows=" + rows.size()
                + " cleanInWindow=" + clean
                + " gateIndex=" + gateIndex
                + String.format(" refBaseR=%.4f", refBaseR)
                + " structure=" + structure.getName()
                + " tunnel=" + tunnel.getName()
                + " modes=" + modes
                + " estimator=" + ESTIMATOR_IDENTITY);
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
