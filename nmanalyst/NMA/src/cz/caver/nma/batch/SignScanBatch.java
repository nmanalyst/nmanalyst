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
import cz.caver.nma.ReasonLog;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.computation.SafePoints;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.vecmath.Vector3f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;

/**
 * Batch tool: sweep every distinct sign combination of the active mode set and
 * export one conformer trajectory per combination, in a single session.
 *
 * <p><b>THE EXPORT SWEEP IS A BATCH TOOL, NOT A PRODUCTION PATH.</b> The
 * export sweep ({@code submit}, {@code runBatch}) is invoked only from this
 * package's own menu actions. The gate ranking ({@code submitRanking}) is
 * called by the CNMV's "Rank by Gate Opening" button and lives here to share
 * the sweep, the guards and the estimator call. This class
 * modifies no existing method — {@code computeCombineFromChart},
 * {@code computeCombine} (removed in B2c-3: it had no caller) and {@code compTrajectoryUnified} are untouched.</p>
 *
 * <h2>Why it replicates path (a) instead of calling it</h2>
 *
 * {@code NMAController.computeCombineFromChart} reads
 * {@code activeCnmvPhaseSelection} and, when a stale CNMV column selection is
 * present with a matching mode count, OVERWRITES the caller's phases with it.
 * Over every iteration that would silently compute the same GUI-selected sign
 * vector each time. So this driver replicates that method's load-bearing
 * preparation and never calls it. It also nulls the selection once before the
 * loop so no other path can reintroduce the contamination.
 *
 * <h2>The 2^(k-1), and the fold rule</h2>
 *
 * k modes give 2^k sign vectors. A vector {@code v} and its all-flipped
 * negation {@code -v} produce the SAME set of frames, so only 2^(k-1) are
 * distinct — 32 at the six modes this path was first built for.
 * That is exact, not approximate: at coefficient {@code -c} the C-alpha
 * displacement under {@code v} is {@code -c * sum(s_i * v_i)}, and at
 * {@code +c} under {@code -v} it is {@code +c * sum(-s_i * v_i)} — the same
 * vector — and the side-chain rebuild is a pure function of that C-alpha map.
 * The two sweeps are therefore bit-identical, one traversed in reverse.
 *
 * <p>The canonical half is enumerated by FIXING THE SIGN OF THE FIRST MODE
 * POSITIVE and varying the other {@code k-1}: mask bits {@code 0..k-2} of
 * {@code 0..2^(k-1)-1} give the signs of modes {@code 2..k} in
 * {@code getNmaSet()} iteration order. A combination recorded elsewhere with a
 * negative first mode folds into this set by negating every sign.</p>
 *
 * <p>k is whatever the active combination carries, between {@link #MIN_MODES}
 * and {@link #MAX_MODES}; {@link #combinationCount} is the one place the
 * relation is written down.</p>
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

    /**
     * Fewest modes worth scanning. At k=1 the fold leaves 2^0 = 1 vector — the
     * all-positive one — so there is no ranking to produce.
     */
    static final int MIN_MODES = 2;

    /**
     * Most modes the scan will accept.
     *
     * <p>A ceiling, not a physical limit: cost is 2^(k-1) sweeps of
     * {@link #EXPECTED_FRAMES} frames each, so k=6 is 32 sweeps and every
     * further mode doubles that. Six is the largest count this path has been
     * exercised at. Nothing below it is special-cased.</p>
     */
    static final int MAX_MODES = 6;

    /** Nine forward frames plus eight mirrored. A short sweep is G3. */
    static final int EXPECTED_FRAMES = 17;

    private SignScanBatch() {
    }

    /**
     * Distinct sign vectors for {@code modeCount} modes after the fold:
     * 2^(k-1), because {@code v} and {@code -v} are the same sweep reversed and
     * the enumeration keeps only the half whose first sign is positive.
     *
     * <p>Public because the CNMV progress bar sizes itself from it and lives in
     * another package. Pure function, no state touched.</p>
     *
     * <p>Defined for {@code modeCount >= 1}. At zero the shift count is masked
     * to five bits and {@code 1 << -1} returns {@code Integer.MIN_VALUE} rather
     * than throwing, so callers must reject an empty mode set BEFORE asking —
     * both of this class's entry points and the CNMV button already do.</p>
     */
    public static int combinationCount(int modeCount) {
        return 1 << (modeCount - 1);
    }

    /**
     * How the mask maps to signs, for the run's own log, at this mode count.
     *
     * <p>Spelled out per run rather than fixed in prose because the bit range is
     * {@code k-1} wide: a reader reconciling a k=3 log against a sentence about
     * bits 0..4 would have to work out which of the two was stale.</p>
     */
    static String enumerationDescription(int modeCount) {
        if (modeCount <= MIN_MODES) {
            return "first-mode-fixed-positive,bit0=mode2";
        }
        return "first-mode-fixed-positive,bits0.." + (modeCount - 2)
                + "=modes2.." + modeCount;
    }

    /**
     * Submits the batch to a background thread and returns immediately.
     *
     * <p>NOT run inline. The sweep blocks on
     * {@code applyTrajectoryModifications(...).get()}, whose future can only be
     * completed by the EDT; calling that from the EDT would deadlock.</p>
     */
    public static void submit(final File batchRoot) {
        submit(batchRoot, null);
    }

    /**
     * Posts one task to the SAME single worker the sweeps run on.
     * <p>
     * Exists so a caller that must run several sweeps back to back can post them
     * as ONE task. Posting them separately would put three tasks on the queue
     * with nothing preventing anything else being posted between them, and the
     * sweeps mutate one shared structure.
     */
    static RequestProcessor.Task postToWorker(Runnable task) {
        return RP.post(task);
    }

    /**
     * @param batchRoot where the 32 folders are written
     * @param targetRmsdCA the Calpha displacement RMSD every combination's
     * outermost frame should reach, in Angstrom, or null for the historical
     * fixed amplitude
     */
    public static void submit(final File batchRoot, final Double targetRmsdCA) {
        submit(batchRoot, targetRmsdCA, BatchRun.withBar("Phase scan batch"));
    }

    /**
     * The batch with its own run (B2g): its Cancel (the bar's) and every trigger of its structure's work stop it; a
     * stop ends it with its stop line, never as "aborted".
     */
    public static RequestProcessor.Task submit(final File batchRoot, final Double targetRmsdCA, final BatchRun run) {
        return RP.post(new Runnable() {
            @Override
            public void run() {
                try {
                    runBatch(batchRoot, targetRmsdCA, run);
                } catch (Exception ex) {
                    LOG.log(Level.SEVERE, "SIGNSCAN aborted", ex);
                } finally {
                    run.finishBar();
                }
            }
        });
    }

    /**
     * One batch request's stop (B2g, as RankingRun is the ranking's): its bar's Cancel, and the work handle each of its
     * sweeps of a structure runs under, stopped by that structure's removal, a workspace load and quitting. A
     * sequence of runs (the verification, the ladder) shares one, so a Cancel stops the run in progress and starts no
     * other.
     */
    public static final class BatchRun {

        private static final String CANCELLED = "cancelled from its progress bar";

        private final AtomicBoolean cancelRequested = new AtomicBoolean();
        private volatile ComputationHandle handle;
        private volatile Structure structure;
        private volatile NMAController controller;
        private volatile ProgressHandle bar;
        private volatile String what = "sign-scan batch";

        /** A run shown by a bar whose Cancel stops it. */
        static BatchRun withBar(String name) {
            final BatchRun run = new BatchRun();
            run.what = name;
            run.bar = ProgressHandleFactory.createHandle(name, () -> {
                run.cancel();
                return true;
            });
            run.bar.start();
            return run;
        }

        /** The bar's Cancel: the batch stops at its next check, between combinations, in the sweep or in the export. */
        public void cancel() {
            cancelRequested.set(true);
            ComputationHandle h = handle;
            if (h != null) {
                h.cancel(CANCELLED);
            }
            showStopping();
        }

        /** Its Cancel, or a trigger of its current sweep's work. */
        public boolean isStopRequested() {
            ComputationHandle h = handle;
            return cancelRequested.get() || (h != null && h.getToken().isCancelled());
        }

        /** The work of one run on its structure begins: stopped at once if its Cancel came first. */
        void start(NMAController controller, Structure structure) {
            ComputationHandle h = controller.startSignScanWork(structure);
            this.controller = controller;
            this.structure = structure;
            this.handle = h;
            h.onCleanup(this::showStopping);
            if (cancelRequested.get()) {
                h.cancel(CANCELLED);
            }
        }

        cz.caver.nma.computation.CancellationToken token() {
            ComputationHandle h = handle;
            return h == null ? null : h.getToken();
        }

        /** A check: once the run is no longer wanted, a CancellationException with its reason. */
        void stopIfStopped() {
            ComputationHandle h = handle;
            if (h != null && h.getToken().isCancelled()) {
                throw new CancellationException(h.getToken().getCancellationReason());
            }
            if (cancelRequested.get()) {
                throw new CancellationException(CANCELLED);
            }
        }

        /** A stop thrown inside the run (its token's, or another's such as an interrupted wait): its handle takes it. */
        String stopped(String reason) {
            ComputationHandle h = handle;
            if (h != null && !h.getToken().isCancelled()) {
                h.cancel(reason == null ? "stopped" : reason);
            }
            return h != null ? h.getToken().getCancellationReason() : (reason == null ? CANCELLED : reason);
        }

        /** The run's work ends, in its worker's finally: its stop line if it was stopped, its handle gone. */
        void end() {
            ComputationHandle h = handle;
            if (h != null) {
                handle = null;
                controller.endSignScanWork(structure, h);
            }
        }

        void progress(String message) {
            ProgressHandle b = bar;
            if (b != null && !cancelRequested.get()) {
                b.progress(message);
            }
        }

        private void showStopping() {
            ProgressHandle b = bar;
            ComputationHandle h = handle;
            if (b != null && (cancelRequested.get() || (h != null && h.getToken().isCancelled()))) {
                b.setDisplayName("Stopping " + what);
            }
        }

        void finishBar() {
            ProgressHandle b = bar;
            bar = null;
            if (b != null) {
                b.finish();
            }
        }
    }

    // ================================================================
    // The operator ranking entry point
    // ================================================================
    /**
     * Runs the gate ranking on the batch's serial worker and returns its task.
     *
     * <p>SAME WORKER AS THE BATCH, ON PURPOSE. Both drivers set phases on the one
     * live {@code NMACombination} and sweep the one {@code ModeTrajectory}; two of
     * them at once would interleave sign vectors and produce a table that
     * described no combination in particular. {@code RP} has a throughput of one,
     * so whichever is asked for second simply queues. That is correct behaviour,
     * not contention to be designed away.</p>
     *
     * <p>The returned task carries the completion hook the caller needs: add a
     * {@code TaskListener} to it rather than blocking, since the caller is the
     * EDT.</p>
     */
    public static RequestProcessor.Task submitRanking(final NMAController controller,
            final Structure structure, final Tunnel tunnel, final NMACombination comb,
            final Consumer<String> progress, final RankingRun run) {
        // its work from the request on (B2e): stopped by every trigger, superseding the structure's ranking still working
        final ComputationHandle handle = controller == null || structure == null ? null
                : controller.startGateRankingWork(structure);
        if (run != null && handle != null) {
            run.attach(handle);
        }
        return RP.post(new Runnable() {
            @Override
            public void run() {
                try {
                    computeGateRanking(controller, structure, tunnel, comb, progress, run);
                } catch (java.util.concurrent.CancellationException stopped) {
                    // stopped at one of its sweep's safe points: its stop line is logged as its work ends
                    LOG.info("GATERANK_CANCELLED inside a sweep: " + stopped.getMessage());
                } catch (Exception ex) {
                    LOG.log(Level.SEVERE, "GATERANK aborted", ex);
                } finally {
                    if (handle != null) {
                        controller.endGateRankingWork(structure, handle);
                    }
                }
            }
        });
    }

    /**
     * One ranking invocation's cancel flag and outcome, shared between the
     * caller's cancel control and the worker.
     *
     * <p>PER INVOCATION, NEVER STATIC. Two successive clicks must not see each
     * other's flag: a second ranking would start already cancelled, or a stale
     * "stamped" would let the first run's outcome decide the second one's UI.
     * The caller constructs one, hands it to {@link #submitRanking}, and keeps it
     * for the completion callback.</p>
     *
     * <p>WHY THE CALLBACK ASKS {@link #isStamped()} RATHER THAN "was it
     * cancelled". Cancellation is only one of the ways a run can end with no new
     * table: a G1 halt, a gate that could not be resolved, no measurable rows, or
     * an exception all leave the controller holding whatever table it had before.
     * Switching the chart to the ranking in any of those cases would show the
     * PREVIOUS run's order as though it were this one's. One predicate — did this
     * invocation actually stamp a table — covers them all.</p>
     */
    public static final class RankingRun {

        private final AtomicBoolean cancelRequested = new AtomicBoolean();
        private final AtomicBoolean stamped = new AtomicBoolean();

        private volatile ComputationHandle handle;

        /** The ranking's work handle (B2e): its stop token, and what its Cancel cancels. */
        void attach(ComputationHandle handle) {
            this.handle = handle;
        }

        ComputationHandle handle() {
            return handle;
        }

        /** Asks the worker to stop at its next combination boundary or sweep safe point (the bar's Cancel). */
        public void cancel() {
            cancelRequested.set(true);
            ComputationHandle h = handle;
            if (h != null) {
                h.cancel("cancelled from its progress bar");
            }
        }

        /** Its Cancel, or any trigger of its handle: removal, a workspace load, quitting, a newer request. */
        public boolean isCancelRequested() {
            ComputationHandle h = handle;
            return cancelRequested.get() || (h != null && h.getToken().isCancelled());
        }

        /** True only when this invocation installed a new gate-scan table. */
        public boolean isStamped() {
            return stamped.get();
        }

        void markStamped() {
            stamped.set(true);
        }

        private volatile String stopMessage;

        /** Records why the worker stopped before computing anything. */
        void stop(String message) {
            stopMessage = message;
        }

        /** @return what to tell the user when the worker stopped before computing anything; null otherwise */
        public String getStopMessage() {
            return stopMessage;
        }
    }

    /**
     * The ranking: {@link #combinationCount} sweeps measured in memory, nothing
     * written and nothing displaced.
     *
     * <p>WHAT IT SHARES WITH THE BATCH AND WHAT IT DELIBERATELY DOES NOT. The
     * sweep, the guards, the estimator call and every analysis line are the same
     * code — it lives in this class precisely so it can call the batch's own
     * private helpers rather than a second copy of them. What it omits are the
     * three steps that exist only to produce a visible artefact:</p>
     *
     * <ul>
     *   <li>{@code applyTrajectoryModifications} — the estimator reads
     *       {@code getCurrSnapMapBySnapId}, which {@code compTrajectoryUnified}
     *       fills from the CACHED reference positions as a pure computation. The
     *       apply exists to put frames on the displayed structure and fires
     *       {@code updateStructure} plus {@code RenderingRefresher.requestRefresh}.
     *       Skipping it is what keeps the 3D view still; the measurement is
     *       identical either way.</li>
     *   <li>{@code fixTunnelSnapshotOnTrajectory} — sweeps the tunnel's snapshots.
     *       The estimator needs none of that: its inputs are the reference pool,
     *       the frame map, the coefficient grid and the gate, all resolved before
     *       the loop. Skipping it also means the tunnel is never marked swept, so
     *       the ranking cannot perturb workspace state.</li>
     *   <li>{@code exportSnapshots} — the batch's reason for existing. The ranking
     *       writes no PDB.</li>
     * </ul>
     *
     * <p>G1 still HALTS and G2/G3 still SKIP, unchanged in meaning. G3 matters
     * more here than it looks: {@code currSnapMapBySnapId} is never cleared and is
     * shared across combinations, so a short sweep would leave the previous
     * combination's frames readable under the missing indices — and without the
     * export step there is no second signal that anything went wrong.</p>
     *
     * @param progress called once per combination with a human-readable status;
     * may be null
     */
    static void computeGateRanking(NMAController controller, Structure structure,
            Tunnel tunnel, NMACombination comb, Consumer<String> progress,
            RankingRun run) throws Exception {

        StructureController structureController
                = Lookup.getDefault().lookup(StructureController.class);
        if (controller == null || structureController == null || structure == null
                || tunnel == null || comb == null) {
            LOG.severe("GATERANK: missing context — nothing done.");
            return;
        }
        ModeTrajectory modeTraj = controller.getTopCompModeTrajectory(structure);
        if (modeTraj == null) {
            LOG.severe("GATERANK: no mode trajectory for " + structure.getName());
            return;
        }
        // The window builds the trajectory from the structures active NOW, so if
        // the selection changed since the button was pressed it can belong to
        // another structure than the one the ranking was started for. That
        // structure was swept in its place; the ranking now stops instead, before
        // anything is computed, and the caller is handed the reason.
        GateRankingGuard.Decision<Structure> sweep = GateRankingGuard.beforeSweep(
                structure, modeTraj.getStructure(), Structure::getName);
        if (!sweep.runs()) {
            LOG.warning("GATERANK_STOPPED " + sweep.getMessage().replace('\n', ' '));
            if (run != null) {
                run.stop(sweep.getMessage());
            }
            return;
        }

        if (comb.getNmaSet() == null) {
            LOG.severe("GATERANK: the active combination carries no modes"
                    + " — nothing done.");
            return;
        }
        final int k = comb.getNmaSet().size();
        if (k < MIN_MODES || k > MAX_MODES) {
            LOG.severe("GATERANK: mode count " + k + " outside ["
                    + MIN_MODES + ".." + MAX_MODES + "] — nothing done.");
            return;
        }
        final int totalCombinations = combinationCount(k);

        Optional<NMAResult> nmaRes
                = controller.getLatestCompletedNMAResultByStructure(structure);
        if (nmaRes.isPresent()
                && nmaRes.get().getNMAs().getResidueMassHashMap().isEmpty()) {
            nmaRes.get().getNMAs().loadMassesDataFromFile();
        }

        List<NMA> modes = new ArrayList<>(comb.getNmaSet());
        int[] display = new int[modes.size()];
        for (int i = 0; i < modes.size(); i++) {
            display[i] = modes.get(i).getNumber() + 1;
        }

        // the user's CNMV column stays selected: the ranking sweeps its own copy of the signs (B2e)
        LOG.info("GATERANK_BEGIN structure=" + structure.getName()
                + " tunnel=" + tunnel.getName()
                + " modes=" + Arrays.toString(display)
                + " amplitude=" + AMPLITUDE
                + " combinations=" + totalCombinations + " inMemoryOnly=true"
                + " (no frame is applied to the displayed structure and no PDB is written)");

        final int refSnapshotId = resolveGateReferenceSnapshotId(controller, tunnel);
        float[] gate = controller.resolveGateIndexAndBaseRadius(tunnel, refSnapshotId);
        if (gate == null) {
            LOG.severe("GATERANK: the gate could not be established for tunnel "
                    + tunnel.getName() + " at reference snapshot " + refSnapshotId
                    + " — no ranking is possible.");
            return;
        }
        final int gateIndex = (int) gate[0];
        final double refBaseR = gate[1];
        LOG.info(String.format("GATESCAN_GATE gateIndex=%d refBaseR=%.4f"
                + " refSnapshotId=%d tunnel=%s", gateIndex, refBaseR,
                refSnapshotId, tunnel.getName()));

        final Map<Atom, Vector3f> referenceAllAtom
                = AllAtomGateEstimator.buildAllAtomReference(structure,
                        controller.getActiveInitialStructureSnapshotIdByStruct(structure),
                        controller);
        Set<Residue> liningResidues = null;
        try {
            liningResidues = new LiningResidues().getResidues(structure, tunnel, refSnapshotId);
        } catch (RuntimeException ex) {
            LOG.warning("GATERANK: lining residues unavailable (" + ex
                    + "); in-lining flags will be reported false.");
        }
        LOG.info("GATESCAN_POOL allAtom=" + referenceAllAtom.size()
                + " liningResidues=" + (liningResidues == null ? 0 : liningResidues.size()));
        final Set<Residue> lining = liningResidues;

        final Map<String, AllAtomGateEstimator.Result> gateRows = new LinkedHashMap<>();
        final Map<String, List<Integer>> gatePhases = new LinkedHashMap<>();
        final Map<String, List<AllAtomGateEstimator.FrameValue>> gateFrames = new LinkedHashMap<>();

        logModeOverlap(modes, display);

        int skipped = 0;
        for (int mask = 0; mask < totalCombinations; mask++) {
            // Checked BEFORE the sweep, so a cancel costs at most the combination
            // already in flight. Nothing is stamped and nothing is logged as an
            // analysis result: a partial ranking is not a ranking.
            if (run != null && run.isCancelRequested()) {
                LOG.info("GATERANK_CANCELLED after " + mask + "/" + totalCombinations
                        + " combinations"
                        + " — no table was stamped and the chart is unchanged.");
                return;
            }
            float[] signs = signsForMask(mask, modes.size());
            String label = folderName(display, signs);

            if (progress != null) {
                progress.accept("Combination " + (mask + 1) + " of " + totalCombinations);
            }
            if (run != null && run.isCancelRequested()) {
                LOG.info("GATERANK_CANCELLED after " + mask + "/" + totalCombinations
                        + " combinations: no table was stamped and the chart is unchanged.");
                return;
            }
            // G0: the combination ranked is still the structure's active one, with the same modes in the same order
            if (!rankedCombinationHolds(controller, structure, comb, modes)) {
                stopRanking(structure, run, "its combination was replaced during the run");
                return;
            }

            controller.clearSphereComputationMaps();

            EDTStructureModifier.TrajectoryModificationResult result;
            Map<Integer, Map<Atom, Vector3f>> frameMaps;
            // the ranking's own copy of its inputs: the mask's signs and the ranking's amplitude. Nothing of the user's
            // is written: not the live combination's phases, the trajectory's amplitude or frames, the shared snapshot
            // id, or the CNMV column (B2e: a ranking left its last mask's signs, swept later under the column's name)
            List<Float> phases = new ArrayList<>(signs.length);
            for (float sg : signs) {
                phases.add(sg);
            }
            ModeTrajectory.RequestInputs inputs = controller.gateRankingInputs(structure, phases, AMPLITUDE);
            // the masses' preload waited for before the lock: the step's trajectory reads them (B2c-3)
            controller.awaitMassPreload(null);
            structureController.lockStructureWrite(structure);
            try {
                result = modeTraj.compTrajectoryUnified(new LinkedHashSet<>(modes), null, rankingToken(run), inputs);
                frameMaps = modeTraj.takeSweepFrames(result);
            } finally {
                structureController.unlockStructureWrite(structure);
            }

            if (result == null || frameMaps == null) {
                skipped++;
                LOG.warning("GATERANK_SKIPPED mask=" + mask + " reason=null-result");
                continue;
            }
            if (!frameCountAcceptable(result.getSnapshots().size())) {
                skipped++;
                LOG.warning("GATERANK_SKIPPED mask=" + mask + " reason=G3 frames="
                        + result.getSnapshots().size() + " expected=" + EXPECTED_FRAMES);
                continue;
            }
            // (G2, the live combination's phases still the mask's, no longer applies: the signs are the ranking's own
            // copy, which nothing else writes)

            // NO applyTrajectoryModifications and NO fixTunnelSnapshotOnTrajectory.
            // The frames the estimator reads were produced by the call above and
            // live on the trajectory, not on the displayed structure.
            try {
                List<AllAtomGateEstimator.FrameValue> frames = new ArrayList<>();
                AllAtomGateEstimator.Result r = AllAtomGateEstimator.estimate(
                        controller, tunnel, referenceAllAtom,
                        frameMaps,
                        AllAtomGateEstimator.coefficientsByFrameIndex(
                                AMPLITUDE, modeTraj.getTrajRangeNegPos()),
                        gateIndex, refBaseR, lining, frames);
                gateFrames.put(label, frames);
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
                skipped++;
                LOG.log(Level.WARNING, "GATESCAN_ROW_FAILED " + label, ex);
            }
        }

        if (gateRows.isEmpty()) {
            LOG.warning("GATERANK_NOT_STAMPED no rows were measured; the controller"
                    + " table is left as it was.");
            return;
        }
        // nothing is shown or stored for a ranking stopped, or whose combination was replaced, after its last sweep
        if (run != null && run.isCancelRequested()) {
            LOG.info("GATERANK_CANCELLED after " + totalCombinations + "/" + totalCombinations
                    + " combinations, before its table: no table was stamped.");
            return;
        }
        if (!rankedCombinationHolds(controller, structure, comb, modes)) {
            stopRanking(structure, run, "its combination was replaced during the run");
            return;
        }
        // the structure's latest ranking only: a superseded one stamps nothing
        if (run != null && run.handle() != null && !controller.isLatestGateRanking(structure, run.handle())) {
            LOG.info("GATERANK_SUPERSEDED before its table: no table was stamped.");
            return;
        }

        stampGateScanTable(controller, structure, tunnel, modes, display,
                gateIndex, refBaseR, gateRows, gatePhases);
        if (run != null) {
            run.markStamped();
        }

        if (!gateFrames.isEmpty()) {
            logWindowSensitivity(gateFrames, refBaseR);
        }

        int clean = 0;
        for (AllAtomGateEstimator.Result r : gateRows.values()) {
            if (r.cleanInWindow) {
                clean++;
            }
        }
        LOG.info("GATERANK_COMPLETED rows=" + gateRows.size()
                + " cleanInWindow=" + clean
                + " skipped=" + skipped
                + " gateIndex=" + gateIndex
                + String.format(" refBaseR=%.4f", refBaseR)
                + " structure=" + structure.getName()
                + " tunnel=" + tunnel.getName()
                + " modes=" + Arrays.toString(display));
    }

    /**
     * G0 for the ranking (B2e): the combination it ranks is still the structure's active one, with the modes it began
     * with in the same order. A mode added in place or another combination made active fails it.
     */
    private static boolean rankedCombinationHolds(NMAController controller, Structure structure, NMACombination comb,
            List<NMA> modes) {
        return controller.getActiveCombinationByStruct(structure) == comb && comb.getNmaSet() != null
                && new ArrayList<>(comb.getNmaSet()).equals(modes);
    }

    /**
     * The ranking stops with its reason line, nothing shown or stored: through its handle, whose end logs the line
     * (logStopped), or directly when it has none (a direct call).
     */
    private static void stopRanking(Structure structure, RankingRun run, String reason) {
        LOG.info("GATERANK_STOPPED " + reason);
        ComputationHandle handle = run == null ? null : run.handle();
        if (handle != null) {
            handle.cancel(reason);
        } else {
            ReasonLog.info("Stopped gate ranking of " + structure.getName() + ": " + reason);
        }
    }

    /** The ranking's stop token (its handle's), or none: its sweep then stops at the trajectory's safe points. */
    private static cz.caver.nma.computation.CancellationToken rankingToken(RankingRun run) {
        ComputationHandle handle = run == null ? null : run.handle();
        return handle == null ? null : handle.getToken();
    }

    // ------------------------------------------------------------ the outcome

    /**
     * What one {@link #runBatch} call did, so a caller that chains runs can stop
     * on the first halt instead of discovering it in the log afterwards.
     *
     * <p>Every early {@code return} inside the driver names its own reason. A
     * halted run is a FINDING: the folders written before it are valid and the
     * reason says which guard fired, so the caller reports both rather than
     * treating the run as a uniform failure.</p>
     *
     * <p>The per-combination records exist because K and the derived amplitude
     * are otherwise visible only in the log. A verification harness that must
     * assert the 32 amplitudes actually differ needs them as values.</p>
     */
    public static final class BatchOutcome {

        /** True only when all combinations were attempted without a halt. */
        public final boolean completed;
        /** Why the run stopped early, or null when it did not. */
        public final String haltReason;
        public final String structureName;
        public final String tunnelName;
        /** Mode numbers, 1-based, in {@code getNmaSet()} order. */
        public final List<Integer> modeNumbers;
        public final List<CombinationRecord> combinations;

        BatchOutcome(boolean completed, String haltReason, String structureName,
                String tunnelName, List<Integer> modeNumbers,
                List<CombinationRecord> combinations) {
            this.completed = completed;
            this.haltReason = haltReason;
            this.structureName = structureName;
            this.tunnelName = tunnelName;
            this.modeNumbers = modeNumbers;
            this.combinations = combinations;
        }

        static BatchOutcome halt(String reason) {
            return new BatchOutcome(false, reason, null, null,
                    Collections.<Integer>emptyList(),
                    Collections.<CombinationRecord>emptyList());
        }

        private boolean stopped;

        /** True when the run was stopped (its Cancel, a trigger of its work), not halted by a guard (B2g). */
        public boolean isStopped() {
            return stopped;
        }

        /** A run stopped before its end (B2g): not completed, its reason "stopped: ...". */
        static BatchOutcome stopped(String reason) {
            BatchOutcome outcome = halt("stopped: " + reason);
            outcome.stopped = true;
            return outcome;
        }
    }

    /** One combination's sweep parameters, as they were actually applied. */
    public static final class CombinationRecord {

        public final int mask;
        public final String folder;
        /** K in Angstrom per unit amplitude, or null on the fixed-amplitude path. */
        public final Double k;
        public final float amplitude;

        CombinationRecord(int mask, String folder, Double k, float amplitude) {
            this.mask = mask;
            this.folder = folder;
            this.k = k;
            this.amplitude = amplitude;
        }
    }

    // ------------------------------------------------------------ the batch

    /**
     * @param batchRoot where the 32 folders are written
     * @param targetRmsdCA the Calpha displacement RMSD every combination's
     * outermost frame should reach, in Angstrom, or null to keep the historical
     * fixed {@link #AMPLITUDE} for every combination
     * @return what the run did; never null
     */
    static BatchOutcome runBatch(File batchRoot, Double targetRmsdCA) throws Exception {
        return runBatch(batchRoot, targetRmsdCA, new BatchRun());
    }

    /**
     * The batch under its run's stop (B2g): a stop ends it as stopped, with its stop line logged as its work ends and
     * nothing of it reading as complete (no END or SUMMARY line, no gate-scan table); each folder written before it is
     * whole.
     */
    static BatchOutcome runBatch(File batchRoot, Double targetRmsdCA, BatchRun run) throws Exception {
        try {
            return sweepBatch(batchRoot, targetRmsdCA, run);
        } catch (CancellationException stop) {
            String reason = run.stopped(stop.getMessage());
            LOG.info("SIGNSCAN_STOPPED " + reason + ": the folders written before the stop are whole, no further"
                    + " combination was written, and no gate-scan table was stamped.");
            return BatchOutcome.stopped(reason);
        } finally {
            run.end();
        }
    }

    private static BatchOutcome sweepBatch(File batchRoot, Double targetRmsdCA, BatchRun run) throws Exception {
        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        StructureController structureController
                = Lookup.getDefault().lookup(StructureController.class);
        if (controller == null || structureController == null) {
            LOG.severe("SIGNSCAN: controllers unavailable — nothing done.");
            return BatchOutcome.halt("controllers unavailable");
        }

        Structure structure = controller.getSelectedStructure();
        if (structure == null) {
            LOG.severe("SIGNSCAN: no selected structure — nothing done.");
            return BatchOutcome.halt("no selected structure");
        }
        ModeTrajectory modeTraj = controller.getTopCompModeTrajectory(structure);
        if (modeTraj == null) {
            LOG.severe("SIGNSCAN: no mode trajectory for " + structure.getName());
            return BatchOutcome.halt("no mode trajectory for " + structure.getName());
        }
        // Every later step uses the trajectory's own structure, never the
        // selected one: computeCombineFromChart mixes the two, and if the
        // selection drifts mid-batch the phases land on a different structure's
        // combination than the one being swept.
        structure = modeTraj.getStructure();

        NMACombination comb = controller.getActiveCombinationByStruct(structure);
        if (comb == null || comb.getNmaSet() == null) {
            LOG.severe("SIGNSCAN: active combination is null or carries no modes"
                    + " — nothing done.");
            return BatchOutcome.halt("active combination is null or carries no modes");
        }
        final int k = comb.getNmaSet().size();
        if (k < MIN_MODES || k > MAX_MODES) {
            LOG.severe("SIGNSCAN: mode count " + k + " outside ["
                    + MIN_MODES + ".." + MAX_MODES + "] — nothing done.");
            return BatchOutcome.halt("mode count " + k + " outside [" + MIN_MODES + ".." + MAX_MODES + "]");
        }
        final int totalCombinations = combinationCount(k);
        Tunnel tunnel = controller.getActiveTunnelByStruct(structure);
        if (tunnel == null) {
            LOG.severe("SIGNSCAN: no active tunnel — the gate line would never be"
                    + " emitted. Select the tunnel first.");
            return BatchOutcome.halt("no active tunnel");
        }
        if (!batchRoot.isDirectory() && !batchRoot.mkdirs()) {
            LOG.severe("SIGNSCAN: cannot create batch root " + batchRoot);
            return BatchOutcome.halt("cannot create batch root " + batchRoot);
        }
        // its work on the structure from here (B2g): stopped by the bar's Cancel and every trigger of the structure
        run.start(controller, structure);

        // Modes in getNmaSet() order. That order is insertion order (the set is
        // a LinkedHashSet) and is the order buildSignMap will iterate, so a
        // phase list built by walking it is positionally aligned by
        // construction rather than by an assumption about sorting.
        List<NMA> modes = new ArrayList<>(comb.getNmaSet());
        int[] display = new int[modes.size()];
        for (int i = 0; i < modes.size(); i++) {
            display[i] = modes.get(i).getNumber() + 1;
        }

        // the user's CNMV column stays selected: the batch sweeps its own copy of the signs (B2g, as B2e did for the ranking)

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
                + " combinations=" + totalCombinations
                + " root=" + batchRoot.getAbsolutePath()
                + " targetRmsdCA=" + (targetRmsdCA == null ? "none (fixed amplitude)"
                        : String.format("%.6g", targetRmsdCA))
                + " enumeration=" + enumerationDescription(k) + ";"
                + " v and -v are the same sweep reversed"
                + " guards=G0-identity,G1-halt,G2-readback,G3-framecount,"
                + "G4-applied-vs-requested"
                + " residual=none in process; G4 compares the sign vector the"
                + " trajectory actually resolved against the requested one before"
                + " any PDB is written");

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

        // Per-combination frame series, kept for the sensitivity re-read after
        // the loop. The frames are measured either way -- this only stops them
        // being discarded -- so a table at another window costs no geometry.
        // Nothing here reaches GateScanTable; the stamped table is unchanged.
        final Map<String, List<AllAtomGateEstimator.FrameValue>> gateFrames = new LinkedHashMap<>();

        // Mode orthogonality, once. The eigenvectors do not change across the
        // combinations -- only the signs applied to them do -- so this is a
        // property of the mode set, not of any sweep.
        logModeOverlap(modes, display);

        // The Calpha set K is averaged over, resolved ONCE. It is a property of
        // the structure and the computed chains, not of any combination, and
        // re-resolving it per mask would only invite the two to drift.
        final List<Atom> calphasForK = (targetRmsdCA == null)
                ? null : controller.getCalphaAtomsForPredictedK(structure);
        if (targetRmsdCA != null && (calphasForK == null || calphasForK.isEmpty())) {
            LOG.severe("SIGNSCAN_HALT B4: a target Calpha RMSD of " + targetRmsdCA
                    + " A was requested, but no Calpha set could be resolved for "
                    + structure.getName() + ", so no per-combination amplitude can"
                    + " be derived. Nothing written.");
            return BatchOutcome.halt("B4: no Calpha set could be resolved for " + structure.getName());
        }

        List<String> passed = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        // The sweep parameters as APPLIED, per combination. Logged too, but a
        // harness that must assert the 32 amplitudes actually differ needs them
        // as values rather than as text to be re-parsed.
        List<CombinationRecord> records = new ArrayList<>();

        for (int mask = 0; mask < totalCombinations; mask++) {
            // stopped between combinations (B2g): what is written so far is whole, nothing further starts
            run.stopIfStopped();
            run.progress("Combination " + (mask + 1) + " of " + totalCombinations);
            float[] signs = signsForMask(mask, modes.size());
            String label = folderName(display, signs);
            String echo = echoOf(display, signs);

            LOG.info("SIGNSCAN_REQUESTED mask=" + mask + " " + echo + " folder=" + label);

            // ---- this combination's sweep amplitude
            //
            // K depends on the SIGN VECTOR, not only on the mode set: the
            // displacement summed over modes cancels differently for every
            // vector. A single fixed amplitude therefore puts the 32
            // combinations on 32 different Calpha-RMSD ladders, and a ranking
            // taken across them compares sweeps of different sizes. Deriving the
            // amplitude from a shared target RMSD puts them on ONE ladder.
            //
            // The STATIC form of predictedKFromCalphas is used deliberately: it
            // takes the signs as an argument, so nothing is written to the live
            // combination and the supersession hazard G0 guards is not engaged a
            // second time here.
            Double kForLog = null;
            if (targetRmsdCA != null) {
                List<Float> signList = new ArrayList<>(signs.length);
                for (float s : signs) {
                    signList.add(s);
                }
                double[] kPair = NMAController.predictedKFromCalphas(modes, signList, calphasForK);
                kForLog = (kPair == null) ? null : kPair[0];
            }
            Float derived = sweepAmplitudeFor(targetRmsdCA, kForLog);
            if (derived == null) {
                LOG.severe("SIGNSCAN_HALT B4 at mask=" + mask + " folder=" + label
                        + " " + echo + ": K is "
                        + (kForLog == null ? "null" : String.valueOf(kForLog))
                        + ", so target/K is not a usable amplitude. NOT falling"
                        + " back to " + AMPLITUDE + " -- that would sweep this"
                        + " combination on a different RMSD ladder than the rest"
                        + " and the ranking would be silently incomparable.");
                return BatchOutcome.halt("B4: unusable K at mask=" + mask + " folder=" + label);
            }
            float sweepAmplitude = derived;
            records.add(new CombinationRecord(mask, label, kForLog, sweepAmplitude));
            // Load-bearing for WP7: the offline scripts must be able to
            // reconstruct this folder's coefficient grid from the log alone.
            LOG.info(String.format("SIGNSCAN_AMPLITUDE mask=%d folder=%s K=%s"
                    + " targetRmsdCA=%s amplitude=%.6g",
                    mask, label,
                    kForLog == null ? "n/a" : String.format("%.6g", kForLog),
                    targetRmsdCA == null ? "none" : String.format("%.6g", targetRmsdCA),
                    sweepAmplitude));

            // Loop hygiene. These three controller maps are unguarded shared
            // state that the trajectory path never clears, so a sphere that
            // takes the empty-atom-list branch would keep the previous
            // combination's entry. Free, and correct in advance of any tap
            // change that starts reading them.
            controller.clearSphereComputationMaps();

            EDTStructureModifier.TrajectoryModificationResult result;
            // the batch's own copy of its inputs (B2g, as B2e gave the ranking): the mask's signs and its amplitude.
            // Nothing of the user's is written: not the live combination's phases, the trajectory's conformer
            // amplitude, or the CNMV column (B2e's finding B: the batch left its last mask's signs and cleared the
            // column). The shared initial snapshot id is set as the sweep set it before, since the frames it
            // indexes are the batch's.
            List<Float> phases = new ArrayList<>(signs.length);
            for (float s : signs) {
                phases.add(s);
            }
            ModeTrajectory.RequestInputs inputs = controller.gateRankingInputs(structure, phases, sweepAmplitude);
            // the masses' preload waited for before the lock: the step's trajectory reads them (B2c-3); a stop ends it
            controller.awaitMassPreload(run.token());
            structureController.lockStructureWrite(structure);
            try {
                // G0. The combination was captured once, before the loop. If the
                // controller has since swapped in a different object, setPhases
                // would write this mask's signs onto an object the trajectory no
                // longer reads, and every folder from here on would be labelled
                // with signs it was not swept at. HALT, do not skip: one
                // supersession makes the rest of the run suspect, not just this
                // iteration.
                NMACombination live = controller.getActiveCombinationByStruct(structure);
                if (!activeCombinationUnchanged(comb, live)) {
                    // the combination gone with its structure's removal or a workspace load: a stop, not a halt (B2g)
                    run.stopIfStopped();
                    LOG.severe("SIGNSCAN_HALT G0 supersession at mask=" + mask
                            + " folder=" + label
                            + ": the active combination is no longer the object this"
                            + " batch captured (captured="
                            + System.identityHashCode(comb)
                            + " live=" + (live == null ? "null"
                                    : String.valueOf(System.identityHashCode(live)))
                            + "). Every folder written so far is valid; nothing"
                            + " further is written. Re-run the batch.");
                    return BatchOutcome.halt("G0: active combination superseded at mask=" + mask + " folder=" + label);
                }

                if (!phasePreconditionHolds(inputs.phases, modes.size())) {
                    LOG.severe("SIGNSCAN_HALT G1 failed at mask=" + mask
                            + ": phases=" + inputs.phases
                            + " modes=" + modes.size()
                            + " — this is a driver bug, not a data problem.");
                    return BatchOutcome.halt("G1: phase precondition failed at mask=" + mask);
                }

                controller.setActiveInitialStructureSnapshotIdFromModeTraj(structure);
                // the sweep stops at its safe points once the batch is no longer wanted (its token)
                result = modeTraj.compTrajectoryUnified(new LinkedHashSet<>(modes), null, run.token(), inputs);
            } finally {
                structureController.unlockStructureWrite(structure);
            }
            // a stop during the sweep: this combination's frames are neither shown nor written
            run.stopIfStopped();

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
            // (G2, the live combination's phases still the mask's, no longer applies: the signs are the batch's own
            // copy, which nothing else writes; G4 below still compares the signs the sweep applied)

            // G4. APPLIED versus REQUESTED, in process, before any PDB is
            // written. G2 reads the phase list back off the combination, which
            // proves only that nothing overwrote what this driver set; it cannot
            // see what the trajectory did with it. This reads the sign vector the
            // trajectory actually resolved and compares that. It closes the
            // residual SIGNSCAN_BEGIN admits to -- a defect inside buildSignMap,
            // whose all-positive fallback produces a valid-looking sweep for the
            // wrong signs -- without waiting for an offline diff.
            //
            // HALT, not skip: buildSignMap is shared by every combination, so if
            // it resolved this one wrongly the rest of the run is not
            // trustworthy either.
            List<Float> applied = result.getAppliedSigns();
            if (applied == null) {
                LOG.severe("SIGNSCAN_HALT G4 at mask=" + mask + " folder=" + label
                        + ": the trajectory reported no applied sign vector, so"
                        + " applied-versus-requested cannot be checked. Refusing to"
                        + " export unverifiable frames.");
                return BatchOutcome.halt("G4: no applied sign vector at mask=" + mask + " folder=" + label);
            }
            if (!requestedSignsSurvived(applied, signs)) {
                LOG.severe("SIGNSCAN_HALT G4 applied-versus-requested mismatch at mask="
                        + mask + " folder=" + label
                        + ": requested=" + echo
                        + " applied=" + echoOf(display, toSignArray(applied))
                        + ". The trajectory resolved a different sign vector than"
                        + " the one requested; every folder written so far is"
                        + " valid, nothing further is written.");
                return BatchOutcome.halt("G4: applied-versus-requested mismatch at mask=" + mask + " folder=" + label);
            }

            // Step 8: frames reach the structure. Blocking, off the EDT. Its frame map becomes the trajectory's with
            // them, as the sweep made it before (the estimator below reads it).
            EDTStructureModifier.applyTrajectoryModifications(structure, result).get();
            modeTraj.publishSweepFrames(result);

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
                    List<AllAtomGateEstimator.FrameValue> frames = new ArrayList<>();
                    AllAtomGateEstimator.Result r = AllAtomGateEstimator.estimate(
                            controller, tunnel, referenceAllAtom,
                            modeTraj.getCurrSnapMapBySnapId(),
                            AllAtomGateEstimator.coefficientsByFrameIndex(
                                    sweepAmplitude, modeTraj.getTrajRangeNegPos()),
                            gateIndex, refBaseR, lining, frames);
                    gateFrames.put(label, frames);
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

            // the folder is written whole or not at all (B2g): under a temporary name, renamed when every file is in
            run.stopIfStopped();
            File dir = new File(batchRoot, label);
            int written = exportWhole(structure, batchRoot, label, run);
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

        // a stop after the last combination: no table and no END line, so nothing of the batch reads as complete
        run.stopIfStopped();

        // ---- assemble and stamp the gate-scan table
        if (gate != null && !gateRows.isEmpty()) {
            stampGateScanTable(controller, structure, tunnel, modes, display,
                    gateIndex, refBaseR, gateRows, gatePhases);
        } else if (gate != null) {
            LOG.warning("GATESCAN_NOT_STAMPED no rows were measured; the controller"
                    + " table is left as it was.");
        }

        // AFTER the stamp, so nothing above moves: GATESCAN_ROW, GATESCAN_GATE,
        // GATESCAN_POOL and GATESCAN_COMPUTED keep their content and their place
        // in the log. Pure re-read of frames already measured.
        if (gate != null && !gateFrames.isEmpty()) {
            logWindowSensitivity(gateFrames, refBaseR);
        }

        LOG.info("SIGNSCAN_END passed=" + passed.size() + " failed=" + failed.size());
        for (String p : passed) {
            LOG.info("SIGNSCAN_SUMMARY PASSED " + p);
        }
        for (String f : failed) {
            LOG.info("SIGNSCAN_SUMMARY FAILED " + f);
        }

        List<Integer> modeNumbers = new ArrayList<>(display.length);
        for (int d : display) {
            modeNumbers.add(d);
        }
        return new BatchOutcome(true, null, structure.getName(), tunnel.getName(),
                modeNumbers, records);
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

    // =====================================================================
    // Window sensitivity — log only, nothing persisted
    // =====================================================================
    /**
     * The one widening that actually admits a frame, and therefore the only
     * window worth comparing the production one against combination by
     * combination. Named rather than repeated so the array and the comparison
     * cannot drift apart.
     */
    static final double WIDENED_WINDOW = 2.18;

    /**
     * The cutoffs re-read after the scan. {@link AllAtomGateEstimator#RMSD_WINDOW}
     * is the production one and the baseline the others are compared against.
     *
     * <p>WHY 2.18 IS IN THIS LIST. A frame's Ca-RMSD is the size of its
     * coefficient times the K of its own combination, so on a 9-frame sweep at
     * amplitude 25 each combination's frames land on a coarse ladder of its
     * own: 0.72, 1.45, 2.17, 2.90 A for a 4TPO combination with K = 0.1159. A
     * cutoff only changes a combination's answer when it crosses one of that
     * combination's rungs. Where 1.5 and 2.0 sit in the same gap, the 2.00 line
     * can only restate the 1.50 line, and its "rank stable" is then true because
     * nothing was admitted rather than because the ranking is robust. 2.18 was
     * set just above the third rung of the ladder quoted and well below its
     * fourth, as the first widening that can move the answer. It does not lie
     * above the third rung of every combination: K differs from one sign
     * combination to the next, so which frames 2.18 admits beyond those of 1.5
     * is decided combination by combination, by the same test as at every other
     * cutoff (RMSD at most the cutoff).</p>
     *
     * <p>The ladder is structure-, combination- and amplitude-dependent;
     * {@code GATESCAN_RMSD_REACH} and {@code GATESCAN_FRAME_DUMP} report where
     * the rungs actually fell, so a reader can see where 2.18 landed among them
     * on THIS run rather than assuming it.</p>
     */
    private static final double[] SENSITIVITY_WINDOWS
            = {1.0, AllAtomGateEstimator.RMSD_WINDOW, 2.0, WIDENED_WINDOW};

    /**
     * How deep the ranked comparison prints — a DISPLAY CAP, not a mode count.
     *
     * <p>Its equalling {@link #MAX_MODES} is a coincidence of two unrelated
     * sixes. A scan at k=3 has four combinations in total, so the cap never
     * binds there and the printed list is simply shorter; the label reports the
     * length actually printed rather than this constant, so it cannot claim a
     * depth the run did not reach.</p>
     */
    private static final int SENSITIVITY_RANK_DEPTH = 6;

    /**
     * Which combinations change their window-edge status between the production
     * window and the one widening that admits a frame.
     *
     * <p>WHY THE PER-COMBINATION VIEW EARNS ITS OWN LINES. {@code edgeCount} on
     * the two sensitivity lines is a total, and totals hide substitution: thirteen
     * before and thirteen after can be the same thirteen or a completely different
     * thirteen. The edge flag is what marks a published opening as a FLOOR rather
     * than a maximum, so which rows carry it is the claim, not how many.</p>
     *
     * <p>Reads the {@code PeakSelection}s the sensitivity pass already computed
     * for both windows. Nothing is re-selected and no geometry is touched.</p>
     *
     * <p>A combination with no clean peak at a window has {@code windowEdge}
     * false there, so a row that gains or loses a peak between the two windows
     * shows up here as a status change — which is the right reading: it was not
     * flagged, and now it is, or the reverse.</p>
     */
    private static void logEdgeStatusChanges(WindowSummary base, WindowSummary widened) {
        if (base == null || widened == null) {
            return;
        }
        int changed = 0;
        for (Map.Entry<String, AllAtomGateEstimator.PeakSelection> e : base.byKey.entrySet()) {
            AllAtomGateEstimator.PeakSelection a = e.getValue();
            AllAtomGateEstimator.PeakSelection b = widened.byKey.get(e.getKey());
            if (b == null || a.windowEdge == b.windowEdge) {
                continue;
            }
            changed++;
            LOG.info(String.format(
                    "GATESCAN_EDGE_CHANGE key=%s edge_at_%.2f=%b peak_%.2f=%s"
                    + " edge_at_%.2f=%b peak_%.2f=%s atom_%.2f=%s atom_%.2f=%s",
                    e.getKey(),
                    AllAtomGateEstimator.RMSD_WINDOW, a.windowEdge,
                    AllAtomGateEstimator.RMSD_WINDOW, peakTriple(a),
                    WIDENED_WINDOW, b.windowEdge,
                    WIDENED_WINDOW, peakTriple(b),
                    AllAtomGateEstimator.RMSD_WINDOW, constraintAtomOf(a),
                    WIDENED_WINDOW, constraintAtomOf(b)));
        }
        if (changed == 0) {
            LOG.info(String.format("GATESCAN_EDGE_CHANGE none (all %d identical"
                    + " between window=%.2f and window=%.2f)",
                    base.byKey.size(), AllAtomGateEstimator.RMSD_WINDOW, WIDENED_WINDOW));
        }
    }

    /** {@code coeff,gate,opening%} for one selection, or {@code none} when it has no peak. */
    private static String peakTriple(AllAtomGateEstimator.PeakSelection sel) {
        if (!sel.cleanInWindow) {
            return "none";
        }
        return String.format("%+.4f,%.4f,%+.1f%%",
                sel.peak.coeff, sel.peak.gateRadius, sel.openingPct);
    }

    private static String constraintAtomOf(AllAtomGateEstimator.PeakSelection sel) {
        if (!sel.cleanInWindow || sel.peak.constraintAtom == null) {
            return "none";
        }
        return sel.peak.constraintAtom;
    }

    /** One window's answer, so they can all be compared before any is logged. */
    private static final class WindowSummary {

        String winnerKey = "none";
        double winnerGate = Double.NaN;
        double winnerOpening = Double.NaN;
        String winnerAtom = "none";
        int cleanCount = 0;
        int edgeCount = 0;
        final List<String> top = new ArrayList<>();

        /**
         * Every combination's selection at this window, clean or not, so two
         * windows can be compared per combination without re-running selectPeak.
         */
        final Map<String, AllAtomGateEstimator.PeakSelection> byKey = new LinkedHashMap<>();
    }

    /**
     * Re-derives the ranking at each window in {@link #SENSITIVITY_WINDOWS} and
     * logs one line per window.
     *
     * <p>WHY THIS IS FREE. Every frame was already measured during the scan; the
     * window only decides which of those measurements is allowed to be the peak.
     * So this is arithmetic over {@code FrameValue}s already in memory — no
     * re-sweep, no {@code compSphereVecLocal} call, no geometry of any kind.</p>
     *
     * <p>WHAT IT IS FOR. The 1.5 A window is a modelling choice, not a
     * measurement. A reader is entitled to know whether the winner and the
     * leading order survive moving it. If the top of the ranking is stable from
     * 1.0 to 2.0 A the choice is not doing the work; if it is not stable, that
     * has to be stated rather than discovered later.</p>
     *
     * <p>The 1.5 A line is emitted by exactly the same code as the other two, so
     * it doubles as a self-check: it must reproduce what {@code GATESCAN_ROW} and
     * {@code GATESCAN_COMPUTED} already reported for this run.</p>
     */
    private static void logWindowSensitivity(
            Map<String, List<AllAtomGateEstimator.FrameValue>> framesByKey, double refBaseR) {

        Map<Double, WindowSummary> byWindow = new LinkedHashMap<>();
        for (double window : SENSITIVITY_WINDOWS) {
            byWindow.put(window, summariseWindow(framesByKey, window, refBaseR));
        }
        List<String> baseTop = byWindow.get(AllAtomGateEstimator.RMSD_WINDOW).top;

        for (double window : SENSITIVITY_WINDOWS) {
            WindowSummary s = byWindow.get(window);
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("GATESCAN_SENSITIVITY window=%.2f winner=%s", window, s.winnerKey));
            if (s.cleanCount > 0) {
                sb.append(String.format(" winnerGate=%.4f winnerOpening=%+.1f%% winnerAtom=%s",
                        s.winnerGate, s.winnerOpening, s.winnerAtom));
            } else {
                sb.append(" winnerGate=none winnerOpening=none winnerAtom=none");
            }
            sb.append(" cleanCount=").append(s.cleanCount).append('/').append(framesByKey.size());
            sb.append(" edgeCount=").append(s.edgeCount);
            sb.append(" top").append(s.top.size()).append('=').append(s.top);

            if (window != AllAtomGateEstimator.RMSD_WINDOW) {
                int divergence = firstDivergenceRank(s.top, baseTop);
                sb.append(" rankStableTop").append(s.top.size())
                        .append(String.format("VsBase%.2f=", AllAtomGateEstimator.RMSD_WINDOW))
                        .append(divergence < 0);
                sb.append(" firstDivergenceRank=")
                        .append(divergence < 0 ? "none" : String.valueOf(divergence));
            }
            LOG.info(sb.toString());
        }

        logEdgeStatusChanges(byWindow.get(AllAtomGateEstimator.RMSD_WINDOW),
                byWindow.get(WIDENED_WINDOW));
        logRmsdReach(framesByKey);
        logFrameSeriesDump(framesByKey);
    }

    /**
     * Every retained frame of ONE combination, unsummarised.
     *
     * <p>WHY A DUMP AND NOT A STATISTIC. Every other line here reports a maximum,
     * a count or a rank — all of which are the same whether the series holds nine
     * frames or nine hundred, and all of which would look identical if the
     * capture were silently dropping frames. This prints the series itself so the
     * grid can be read directly: how many frames were retained, at which
     * coefficients, and how far each one travelled. It is the line that would
     * expose a short or misaligned capture, which no aggregate can.</p>
     *
     * <p>The FIRST combination in insertion order, i.e. mask 0, so the choice does
     * not depend on the results and the same combination is dumped every run.
     * Ordered by coefficient rather than by frame index: the grid runs
     * {@code -A .. 0 .. +A} and reading it that way makes a gap obvious.</p>
     *
     * <p>NOTE the count here is the MEASUREMENT series — the forward frames the
     * estimator saw. It is NOT the {@code frames=} in {@code SIGNSCAN_PASSED},
     * which counts PDB files written over the whole structure trajectory,
     * mirrored leg included, and is roughly twice as large.</p>
     */
    private static void logFrameSeriesDump(
            Map<String, List<AllAtomGateEstimator.FrameValue>> framesByKey) {

        Map.Entry<String, List<AllAtomGateEstimator.FrameValue>> first
                = framesByKey.entrySet().iterator().next();
        String key = first.getKey();
        List<AllAtomGateEstimator.FrameValue> values
                = new ArrayList<>(first.getValue());

        Collections.sort(values, new Comparator<AllAtomGateEstimator.FrameValue>() {
            @Override
            public int compare(AllAtomGateEstimator.FrameValue a, AllAtomGateEstimator.FrameValue b) {
                return Double.compare(a.coeff, b.coeff);
            }
        });

        LOG.info("GATESCAN_FRAME_DUMP key=" + key + " retainedFrames=" + values.size()
                + " (the measurement series; SIGNSCAN_PASSED frames= counts exported"
                + " PDBs over the whole trajectory and is a different number)");
        for (AllAtomGateEstimator.FrameValue v : values) {
            // constraintAtom is the estimator's own argmin for this frame, and the
            // zero-coefficient row is the only place the undeformed tangent atom
            // becomes observable in-app: nothing else prints it.
            LOG.info(String.format("GATESCAN_FRAME_DUMP_ROW key=%s frameIndex=%d"
                    + " coeff=%+.2f rmsdCA=%.4f gateRadius=%.4f constraintAtom=%s",
                    key, v.frameIndex, v.coeff, v.rmsdCA, v.gateRadius,
                    v.constraintAtom == null ? "n/a" : v.constraintAtom));
        }
    }

    /**
     * How far the sweep actually travelled, over EVERY frame of every
     * combination — in-window or not.
     *
     * <p>WHY THIS SITS BESIDE THE SENSITIVITY LINES. Widening the window from 1.5
     * to 2.0 A can only change the answer if frames exist out there to be
     * admitted. If no combination ever reaches beyond 1.5 A then the 2.00 line is
     * identical to the 1.50 line for a trivial reason — nothing was excluded —
     * and reporting it as "rank stable" would overstate the evidence. This line
     * says which of the two it is, and it is the only place the out-of-window
     * frames are described at all.</p>
     *
     * <p>{@code minOfPerComboMax} answers the companion question: is every
     * combination capped near the same ceiling, or does the reach vary? A tight
     * spread means the amplitude, not the mode content, sets how far the sweep
     * goes.</p>
     *
     * <p>NaN RMSDs are skipped rather than propagated: a frame that could not be
     * compared has no reach, and letting it poison the maximum would report the
     * failure as a distance.</p>
     */
    private static void logRmsdReach(
            Map<String, List<AllAtomGateEstimator.FrameValue>> framesByKey) {

        double globalMax = Double.NaN;
        double minOfPerComboMax = Double.NaN;
        int above15 = 0;
        int above20 = 0;

        for (List<AllAtomGateEstimator.FrameValue> values : framesByKey.values()) {
            double comboMax = Double.NaN;
            for (AllAtomGateEstimator.FrameValue v : values) {
                if (Double.isNaN(v.rmsdCA)) {
                    continue;
                }
                if (Double.isNaN(comboMax) || v.rmsdCA > comboMax) {
                    comboMax = v.rmsdCA;
                }
            }
            if (Double.isNaN(comboMax)) {
                continue;
            }
            if (Double.isNaN(globalMax) || comboMax > globalMax) {
                globalMax = comboMax;
            }
            if (Double.isNaN(minOfPerComboMax) || comboMax < minOfPerComboMax) {
                minOfPerComboMax = comboMax;
            }
            if (comboMax > 1.5) {
                above15++;
            }
            if (comboMax > 2.0) {
                above20++;
            }
        }

        LOG.info(String.format("GATESCAN_RMSD_REACH globalMaxRmsd=%.4f"
                + " countMaxAbove1_5=%d/%d countMaxAbove2_0=%d/%d minOfPerComboMax=%.4f",
                globalMax, above15, framesByKey.size(), above20, framesByKey.size(),
                minOfPerComboMax));
    }

    /** One window's winner, counts and ranked head, over every combination. */
    private static WindowSummary summariseWindow(
            Map<String, List<AllAtomGateEstimator.FrameValue>> framesByKey,
            double window, double refBaseR) {

        // Ranked by openingPct, which is monotone in gateRadius at a fixed
        // refBaseR, so this is the same order the stamped table ranks by.
        List<Map.Entry<String, Double>> ranked = new ArrayList<>();
        WindowSummary s = new WindowSummary();

        for (Map.Entry<String, List<AllAtomGateEstimator.FrameValue>> e : framesByKey.entrySet()) {
            AllAtomGateEstimator.PeakSelection sel
                    = AllAtomGateEstimator.selectPeak(e.getValue(), window, refBaseR);
            // Recorded before the clean check: a combination with no peak has an
            // edge status too (false), and a comparison that silently skipped it
            // could not tell "unchanged" from "not looked at".
            s.byKey.put(e.getKey(), sel);
            if (!sel.cleanInWindow) {
                continue;
            }
            s.cleanCount++;
            if (sel.windowEdge) {
                s.edgeCount++;
            }
            ranked.add(new java.util.AbstractMap.SimpleEntry<>(e.getKey(), sel.openingPct));
            if (Double.isNaN(s.winnerOpening) || sel.openingPct > s.winnerOpening) {
                s.winnerKey = e.getKey();
                s.winnerOpening = sel.openingPct;
                s.winnerGate = sel.peak.gateRadius;
                s.winnerAtom = sel.peak.constraintAtom == null ? "none" : sel.peak.constraintAtom;
            }
        }

        Collections.sort(ranked, new Comparator<Map.Entry<String, Double>>() {
            @Override
            public int compare(Map.Entry<String, Double> a, Map.Entry<String, Double> b) {
                return Double.compare(b.getValue(), a.getValue());
            }
        });
        for (int i = 0; i < Math.min(SENSITIVITY_RANK_DEPTH, ranked.size()); i++) {
            s.top.add(ranked.get(i).getKey());
        }
        return s;
    }

    /**
     * @return the 1-based rank at which two ranked heads first differ, or -1 when
     * they are identical over their common length AND the same length
     */
    private static int firstDivergenceRank(List<String> a, List<String> b) {
        int n = Math.min(a.size(), b.size());
        for (int i = 0; i < n; i++) {
            if (!a.get(i).equals(b.get(i))) {
                return i + 1;
            }
        }
        return a.size() == b.size() ? -1 : n + 1;
    }

    // =====================================================================
    // Mode orthogonality — log only, once per scan
    // =====================================================================
    /**
     * Raw pairwise dot products of the modes' own eigenvectors at the reference.
     *
     * <p>NOT NORMALISED, deliberately. The diagonal is each mode's own
     * sum-of-squares, so a reader can see whether the stored vectors are unit
     * length rather than being told they are. {@link #logModeOverlap} divides the
     * off-diagonals by {@code sqrt(d_i * d_j)} to report a bounded cosine, and
     * prints the raw diagonal beside it.</p>
     *
     * <p>The atom set is mode 0's key set. Every mode is initialised from the same
     * {@code caAtomListFilter} list, so the six maps share their keys by identity;
     * a key missing from another mode is skipped and would show up as a diagonal
     * that does not match its neighbours.</p>
     *
     * @param modes the modes in {@code getNmaSet()} order
     * @return an n x n matrix of raw dot products, or null when unavailable
     */
    static double[][] modeOverlapMatrix(List<NMA> modes) {
        if (modes == null || modes.isEmpty()) {
            return null;
        }
        int n = modes.size();
        List<Map<Atom, Vector3f>> vectors = new ArrayList<>(n);
        for (NMA mode : modes) {
            Map<Atom, Vector3f> map = mode == null ? null : mode.getModeAtomMap();
            if (map == null || map.isEmpty()) {
                return null;
            }
            vectors.add(map);
        }

        double[][] out = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = i; j < n; j++) {
                double dot = 0.0;
                for (Map.Entry<Atom, Vector3f> e : vectors.get(i).entrySet()) {
                    Vector3f other = vectors.get(j).get(e.getKey());
                    if (other == null) {
                        continue;
                    }
                    Vector3f v = e.getValue();
                    dot += (double) v.x * other.x + (double) v.y * other.y + (double) v.z * other.z;
                }
                out[i][j] = dot;
                out[j][i] = dot;
            }
        }
        return out;
    }

    /**
     * Logs the selected modes' self-overlap matrix, once, before any sweep.
     *
     * <p>WHAT THIS IS AND IS NOT. It is a self-overlap of the reference
     * eigenvectors against each other: are the selected modes being combined actually
     * independent directions? It is NOT a decay measurement — nothing is compared
     * against a displaced geometry, and no mode is recomputed anywhere along the
     * trajectory. A clean diagonal here says the decomposition is orthonormal at
     * the reference; it says nothing about whether the modes stay meaningful at
     * amplitude.</p>
     *
     * <p>The elastic network is built over Cα only, so these vectors are the whole
     * eigenvector rather than a slice of a larger decomposition, and the
     * off-diagonals are expected at numerical-noise level. A non-trivial value
     * would mean the decomposition itself is not orthogonal — which is why the
     * numbers are printed rather than asserted.</p>
     */
    private static void logModeOverlap(List<NMA> modes, int[] display) {
        double[][] m = modeOverlapMatrix(modes);
        if (m == null) {
            LOG.warning("GATESCAN_MODE_OVERLAP unavailable: a selected mode has no"
                    + " eigenvector map. The scan continues; only this diagnostic is skipped.");
            return;
        }
        int n = m.length;

        StringBuilder diag = new StringBuilder("[");
        for (int i = 0; i < n; i++) {
            diag.append(i == 0 ? "" : ",").append(String.format("%.6f", m[i][i]));
        }
        diag.append(']');

        double maxAbs = 0.0;
        int maxI = -1;
        int maxJ = -1;
        double sumAbs = 0.0;
        int pairs = 0;
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double denom = Math.sqrt(m[i][i] * m[j][j]);
                double cos = denom > 0.0 ? m[i][j] / denom : Double.NaN;
                sumAbs += Math.abs(cos);
                pairs++;
                if (Math.abs(cos) > maxAbs) {
                    maxAbs = Math.abs(cos);
                    maxI = i;
                    maxJ = j;
                }
                all.append(pairs == 1 ? "" : " ")
                        .append(display[i]).append('-').append(display[j])
                        .append('=').append(String.format("%.3e", cos));
            }
        }

        LOG.info("GATESCAN_MODE_OVERLAP modes=" + Arrays.toString(display)
                + " diag=" + diag
                + String.format(" maxOffDiag=%.3e", maxAbs)
                + " maxOffDiagPair=" + (maxI < 0 ? "none" : display[maxI] + "-" + display[maxJ])
                + String.format(" meanAbsOffDiag=%.3e", pairs == 0 ? 0.0 : sumAbs / pairs)
                + " (diag is the raw sum of squares, NOT rescaled; off-diagonals are"
                + " cosines, so they are bounded regardless of the stored scale)");
        LOG.info("GATESCAN_MODE_OVERLAP_PAIRS " + all);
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
            Tunnel tunnel, List<NMA> sweptModes, int[] display, int gateIndex, double refBaseR,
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
        // the signs of the modes it swept (apply 97 B2-1): modes with the other sign do not read the table
        prov.modeSignature = StorableGateScanProvenance.signatureOf(sweptModes);

        // made for this tunnel: a tunnel of another tunnel set with the same name and CAVER id does not read it
        GateScanTable table = new GateScanTable(prov, rows);
        table.setTunnel(tunnel);
        controller.setGateScanTableByStruct(structure, table);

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
     * G0. Is the combination the batch captured still the active one?
     * <p>
     * IDENTITY, not equality. {@code setPhases} mutates a specific object and the
     * trajectory reads whichever object the controller currently holds; if those
     * two stop being the same object mid-sweep, the signs are written to one and
     * read from another and nothing downstream notices.
     * <p>
     * {@code ==} is NOT interchangeable with {@code equals} here.
     * {@code NMACombination.equals} compares {@code internalId} ALONE, so a
     * rebuilt combination carrying the same id is {@code equals} to the captured
     * one while being a different object -- which is precisely the state this
     * guard must reject.
     * <p>
     * A null live combination is a mismatch: the batch cannot proceed against a
     * combination that no longer exists.
     *
     * @param captured the combination read once, before the mask loop
     * @param live the combination the controller holds now
     * @return true only when both are non-null and the same object
     */
    static boolean activeCombinationUnchanged(NMACombination captured, NMACombination live) {
        return captured != null && captured == live;
    }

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

    /**
     * B4. This combination's sweep amplitude, on the two values that decide it,
     * so the arithmetic is testable without the app.
     * <p>
     * With no target the answer is {@link #AMPLITUDE} exactly -- the historical
     * behaviour, bit for bit, not an approximation of it.
     * <p>
     * With a target it is {@code target / K}. K is the predicted Calpha
     * displacement RMSD per unit amplitude for THIS sign vector, so dividing by
     * it lands every combination's outermost frame on the same RMSD. K depends on
     * the vector, which is why a single fixed amplitude cannot do this.
     *
     * @param targetRmsdCA the shared target, or null for the fixed amplitude
     * @param k K for this combination, ignored when {@code targetRmsdCA} is null
     * @return the amplitude, or null when a target was asked for and K cannot
     * support it -- callers must halt rather than substitute {@link #AMPLITUDE},
     * which would sweep that combination on a different ladder than the rest
     */
    static Float sweepAmplitudeFor(Double targetRmsdCA, Double k) {
        if (targetRmsdCA == null) {
            return AMPLITUDE;
        }
        if (k == null || k <= 0d || k.isNaN() || k.isInfinite()) {
            return null;
        }
        return (float) (targetRmsdCA / k);
    }

    /**
     * G4. The applied sign list as a sign array, for echoing a mismatch in the
     * same notation as the requested vector. Null and zero both read as +1,
     * matching {@code buildSignMap}'s own semantics.
     */
    static float[] toSignArray(List<Float> applied) {
        if (applied == null) {
            return new float[0];
        }
        float[] out = new float[applied.size()];
        for (int i = 0; i < applied.size(); i++) {
            Float f = applied.get(i);
            out[i] = (f != null && f < 0f) ? -1f : 1f;
        }
        return out;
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
     * Canonical enumeration: mode 1 is always positive; bits {@code 0..k-2} of
     * the mask give the signs of modes {@code 2..k} in {@code getNmaSet()}
     * order, where {@code k} is {@code modeCount}.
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
        // Delegated so the write side and the chart's read side cannot drift:
        // GateScanTable owns the one definition.
        return GateScanTable.canonicalKey(display, signs);
    }

    /**
     * Writes every snapshot of the structure as {@code <name>_%04d.pdb}, the
     * same naming the interactive export produces.
     *
     * <p>Calls {@code PDBStructureExporter} directly and synchronously.
     * {@code Functions.exportStructureTrajectoryToPDB} is asynchronous
     * fire-and-forget with a static task handle overwritten per call, so a
     * multi-iteration loop could not wait on any particular export.</p>
     */
    static int exportSnapshots(Structure structure, File dir) {
        return exportSnapshots(structure, dir, null);
    }

    /** The export, checked for its run's stop before each file (none: nothing stops it). */
    private static int exportSnapshots(Structure structure, File dir, BatchRun run) {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            LOG.warning("SIGNSCAN: cannot create " + dir);
            return -1;
        }
        int written = 0;
        PDBStructureExporter exporter = new PDBStructureExporter();
        for (int s = 0; s < structure.getSnapshotCount(); s++) {
            if (run != null) {
                SafePoints.pass("batch.export", structure.getName());
                run.stopIfStopped();
            }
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

    /**
     * One combination's folder, whole or not at all (B2g): its files are written into a temporary folder beside it
     * ("." + label + ".partial", inside the batch's own root), which becomes the folder when every file is in. A stop
     * or a short export removes the temporary folder and its files, so no folder under a combination's name ever holds
     * part of its set. A folder of that name already there (a batch run again into the same root) is replaced whole by
     * renames (B2-2): set aside as "." + label + ".old", the new one moved in, the old one removed; a stop between the
     * renames moves the old one back, whole.
     *
     * @return the files written, as exportSnapshots counts them; the folder exists only when they are all there
     */
    static int exportWhole(Structure structure, File batchRoot, String label, BatchRun run) {
        File dir = new File(batchRoot, label);
        File temp = new File(batchRoot, "." + label + ".partial");
        removeTemporary(temp);
        int written;
        try {
            written = exportSnapshots(structure, temp, run);
        } catch (RuntimeException stop) {
            removeTemporary(temp);
            throw stop;
        }
        if (written != structure.getSnapshotCount() || written != EXPECTED_FRAMES) {
            removeTemporary(temp);
            return written;
        }
        try {
            if (!dir.exists()) {
                java.nio.file.Files.move(temp.toPath(), dir.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } else {
                File old = new File(batchRoot, "." + label + ".old");
                removeAside(old);
                java.nio.file.Files.move(dir.toPath(), old.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                try {
                    if (run != null) {
                        // between the renames: a test may hold the batch here; a stop puts the old folder back whole
                        SafePoints.pass("batch.replace", structure.getName());
                        run.stopIfStopped();
                    }
                    java.nio.file.Files.move(temp.toPath(), dir.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } catch (RuntimeException | java.io.IOException notIn) {
                    java.nio.file.Files.move(old.toPath(), dir.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                    removeTemporary(temp);
                    throw notIn;
                }
                removeAside(old);
            }
        } catch (java.io.IOException ex) {
            LOG.log(Level.WARNING, "SIGNSCAN: cannot move the whole folder into place: " + dir, ex);
            removeTemporary(temp);
            return -1;
        }
        return written;
    }

    /** A folder of the batch's own set aside by a replace, with the files in it (nothing else is ever removed). */
    private static void removeAside(File old) {
        if (!old.isDirectory() || !old.getName().endsWith(".old") || !old.getName().startsWith(".")) {
            return;
        }
        File[] files = old.listFiles();
        for (File f : files == null ? new File[0] : files) {
            if (f.isFile() && !f.delete()) {
                LOG.warning("SIGNSCAN: cannot remove " + f);
            }
        }
        if (!old.delete()) {
            LOG.warning("SIGNSCAN: cannot remove the folder set aside " + old);
        }
    }

    /** A temporary folder of the batch's own, with the files in it (nothing else is ever removed). */
    private static void removeTemporary(File temp) {
        if (!temp.isDirectory() || !temp.getName().endsWith(".partial") || !temp.getName().startsWith(".")) {
            return;
        }
        File[] files = temp.listFiles();
        for (File f : files == null ? new File[0] : files) {
            if (f.isFile() && !f.delete()) {
                LOG.warning("SIGNSCAN: cannot remove " + f);
            }
        }
        if (!temp.delete()) {
            LOG.warning("SIGNSCAN: cannot remove the temporary folder " + temp);
        }
    }

    /**
     * The canonical 2^(k-1), for tests and for the offline ranker's expectations.
     *
     * <p>The bound is {@link #combinationCount}, not a literal: {@code
     * signsForMask} reads only bits {@code 0..k-2}, so a fixed 32-mask loop
     * would return the same few vectors many times over at any k below six.</p>
     */
    static List<float[]> canonicalVectors(int modeCount) {
        final int total = combinationCount(modeCount);
        List<float[]> out = new ArrayList<>(total);
        for (int mask = 0; mask < total; mask++) {
            out.add(signsForMask(mask, modeCount));
        }
        return Collections.unmodifiableList(out);
    }
}
