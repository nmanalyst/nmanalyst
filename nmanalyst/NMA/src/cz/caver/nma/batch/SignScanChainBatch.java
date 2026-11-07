package cz.caver.nma.batch;

import com.caversoft.loader.LoaderController;
import com.caversoft.loader.StructureFileFormat;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * WP-C4: the automated iterated-path probe. One action runs five chains — a null
 * control plus comparison B and comparison A on each of two combinations — with one
 * folder chooser and no other input, replacing round 20's ~40-60 minute manual route.
 *
 * <p><b>WHAT EACH CHAIN DOES.</b> Load a step-1 frame as a fresh structure, recompute
 * NMA on it, match its modes to the six originals ({@link ModeMatcher}), build a
 * combination from the matched modes with the matched signs in ascending order, sweep
 * one step, export, and record the endpoint's cumulative Calpha RMSD from the
 * production reference. The gate radius is measured OFFLINE against the fixed
 * production reference (round-10 refit), so no tunnel is attached here — the
 * single-combination path needs none (round 19 R19.2c, round 21 A1b).</p>
 *
 * <p><b>THE NULL CONTROL, AND WHY IT DIFFERS FROM ROUND 20's.</b> Round 20's manual
 * null applied the ORIGINAL modes to the 0.50 frame and relied on 2*A_0.5 = A_1.0
 * additivity — which is arithmetic, already confirmed offline. What automation risks
 * is the APP chain: load, recompute, match, build, sweep, export. So the automated
 * null loads the PRODUCTION structure fresh, recomputes (deterministic -> the original
 * modes), self-checks the matcher (must return the identity), builds the headline,
 * sweeps at target 1.00, and must reproduce the known one-step frame
 * {@code wp6_t1.0/<headline>/outp_0001.pdb}. It exercises exactly the path A/B use,
 * differing only in which PDB is loaded. If it does not reproduce the known frame,
 * the sequence halts: the other four are meaningless if the machinery cannot
 * reproduce a case whose answer is known.</p>
 *
 * <p><b>AMPLITUDE.</b> Null control: sweep at target 1.00 on the freshly recomputed
 * (reference) K, reproducing the production amplitude. Comparisons: re-target on the
 * DEFORMED structure's K, from the matched modes and signs via the static
 * {@link NMAController#predictedKFromCalphas}, so each step is a genuine step of its
 * stated size on its own structure. Both K values and both amplitudes are logged.</p>
 *
 * @author pierreb
 */
public final class SignScanChainBatch {

    private static final Logger LOG = Logger.getLogger("NMAnalyst.SignScan");

    static final String HEADLINE = "comb_p11_p33_p36_m61_p63_p69";
    static final String M33 = "comb_p11_m33_p36_m61_p63_p69";
    static final int[] MODES = {11, 33, 36, 61, 63, 69};
    static final int[] SIGNS_HEADLINE = {+1, +1, +1, -1, +1, +1};
    static final int[] SIGNS_M33 = {+1, -1, +1, -1, +1, +1};

    /** Production inputs, fixed. */
    static final String PROD_PDB
            = System.getProperty("user.home") + "/nmanalyst/output(1)_4tpo-2-2.pdb";
    static final String WP7 = System.getProperty("user.home") + "/nmanalyst/wp7_ladder";
    static final String WP6
            = System.getProperty("user.home") + "/nmanalyst/wp6_verify/wp6_verify";

    /**
     * The window of the deformed spectrum searched for each original: every
     * non-trivial mode, from this one to the last. An original's counterpart can
     * lie anywhere in the recomputed spectrum, and an upper bound hides the ones
     * beyond it, so none is set.
     */
    static final int CAND_LO = 7;       // display; first non-trivial

    /**
     * Round 27 additivity control: the FIXED step-1 amplitude (A_0.5 = 0.5/K), NOT a
     * deformed-K re-target (round 20 R20.4d). Verified against wp7_ladder/ladder.csv:
     * headline K=0.11590812 -> 0.5/K = 4.313762; m33 K=0.11551201 -> 0.5/K = 4.328554
     * (both equal the ladder's own `amplitude` column at target 0.5).
     */
    static final float ADD_AMP_HEADLINE = 4.313762f;
    static final float ADD_AMP_M33 = 4.328554f;
    /** Identity stop-gate tolerances: transferred modes vs production must be the identity. */
    static final double IDENTITY_DIAG_TOL = 1e-3;   // |diagonal cosine - 1|
    static final double IDENTITY_OFF_TOL = 1e-2;    // |off-diagonal cosine|

    /** One planned chain. */
    static final class Chain {

        final String name;
        final String comboTag;          // HEADLINE or M33
        final int[] signs;
        final String step1Frame;        // PDB loaded as step-1 endpoint (null => production)
        final String oneStepEndpoint;   // the linear-path frame to compare against
        final Double targetStep;        // step size in A; null => null control (target 1.00)
        /** Round 27: additivity control — step 2 uses the FIXED production basis. */
        final boolean additivity;
        /** Round 27: the fixed A_0.5 amplitude for an additivity chain (else null). */
        final Float fixedAmplitude;

        Chain(String name, String comboTag, int[] signs, String step1Frame,
                String oneStepEndpoint, Double targetStep) {
            this(name, comboTag, signs, step1Frame, oneStepEndpoint, targetStep, false, null);
        }

        Chain(String name, String comboTag, int[] signs, String step1Frame,
                String oneStepEndpoint, Double targetStep, boolean additivity,
                Float fixedAmplitude) {
            this.name = name;
            this.comboTag = comboTag;
            this.signs = signs;
            this.step1Frame = step1Frame;
            this.oneStepEndpoint = oneStepEndpoint;
            this.targetStep = targetStep;
            this.additivity = additivity;
            this.fixedAmplitude = fixedAmplitude;
        }
    }

    static Chain[] chains() {
        // OPENING branch (round 24). The gate opens on the NEGATIVE coefficient
        // (peak at -12.50), so step 1 loads a -A frame: frame 1 = -A (0.50 A),
        // frame 3 = -0.5A (0.25 A). Frame 9 (+A) is the CLOSING direction (gate 0)
        // that round 23 mistakenly stepped. The null control's target is now the
        // OPEN frame 1 (gate 1.4317), so a control cannot pass on a closed frame.
        return new Chain[]{
            new Chain("null_control", HEADLINE, SIGNS_HEADLINE, null,
                    WP6 + "/wp6_t1.0/" + HEADLINE + "/outp_0001.pdb", null),
            new Chain("B_headline", HEADLINE, SIGNS_HEADLINE,
                    WP7 + "/wp7_t0.5/" + HEADLINE + "/outp_0003.pdb",
                    WP7 + "/wp7_t0.5/" + HEADLINE + "/outp_0001.pdb", 0.25),
            new Chain("A_headline", HEADLINE, SIGNS_HEADLINE,
                    WP7 + "/wp7_t0.5/" + HEADLINE + "/outp_0001.pdb",
                    WP6 + "/wp6_t1.0/" + HEADLINE + "/outp_0001.pdb", 0.50),
            new Chain("B_m33", M33, SIGNS_M33,
                    WP7 + "/wp7_t0.5/" + M33 + "/outp_0003.pdb",
                    WP7 + "/wp7_t0.5/" + M33 + "/outp_0001.pdb", 0.25),
            new Chain("A_m33", M33, SIGNS_M33,
                    WP7 + "/wp7_t0.5/" + M33 + "/outp_0001.pdb",
                    WP6 + "/wp6_t1.0/" + M33 + "/outp_0001.pdb", 0.50),
            // Round 27 additivity controls, run AFTER the five above. Step 2 uses the
            // FIXED production basis (transferred, not recomputed) at the fixed A_0.5
            // amplitude, so two half-steps MUST reproduce the one-step 1.00 A endpoint
            // if the load/sweep/export machinery is sound. Distinguishes genuine path
            // dependence from matcher error. Tunnel-free; no in-app gate estimate.
            new Chain("ADD_headline", HEADLINE, SIGNS_HEADLINE,
                    WP7 + "/wp7_t0.5/" + HEADLINE + "/outp_0001.pdb",
                    WP6 + "/wp6_t1.0/" + HEADLINE + "/outp_0001.pdb", 0.50, true, ADD_AMP_HEADLINE),
            new Chain("ADD_m33", M33, SIGNS_M33,
                    WP7 + "/wp7_t0.5/" + M33 + "/outp_0001.pdb",
                    WP6 + "/wp6_t1.0/" + M33 + "/outp_0001.pdb", 0.50, true, ADD_AMP_M33),
            // Round 28 small-step comparisons, run AFTER the seven above. Recomputed-mode
            // comparisons exactly like B and A (matcher, deformed-K, matched signs), just
            // a smaller 0.125 A second step from the same frame-3 (-0.5A, 0.25 A) start,
            // to add a third bracket point per combination near ~0.375 A cumulative and
            // show the approach to zero. oneStepEndpoint is the nominal one-step match
            // (frame 2, -0.75A, rmsd 0.375); it is preflight-only, the offline analysis
            // interpolates the ladder at the MEASURED endpoint RMSD.
            new Chain("C_headline", HEADLINE, SIGNS_HEADLINE,
                    WP7 + "/wp7_t0.5/" + HEADLINE + "/outp_0003.pdb",
                    WP7 + "/wp7_t0.5/" + HEADLINE + "/outp_0002.pdb", 0.125),
            new Chain("C_m33", M33, SIGNS_M33,
                    WP7 + "/wp7_t0.5/" + M33 + "/outp_0003.pdb",
                    WP7 + "/wp7_t0.5/" + M33 + "/outp_0002.pdb", 0.125),
            // Round 29 smallest-step comparisons, run AFTER the nine above. Recomputed-mode
            // comparisons on the driveChain path (like B/A/C), a 0.0625 A second step from
            // frame 4 (-0.25A, 0.125 A cumulative), landing near ~0.1875 A -- half the
            // previous lowest -- to show whether the deficit persists approaching zero.
            // oneStepEndpoint is the nominal one-step match near the endpoint (t0.9 frame 4,
            // -0.25A of the 0.9 level, rmsd 0.225); preflight-only, the offline analysis
            // interpolates the ladder at the MEASURED endpoint RMSD.
            new Chain("D_headline", HEADLINE, SIGNS_HEADLINE,
                    WP7 + "/wp7_t0.5/" + HEADLINE + "/outp_0004.pdb",
                    WP7 + "/wp7_t0.9/" + HEADLINE + "/outp_0004.pdb", 0.0625),
            new Chain("D_m33", M33, SIGNS_M33,
                    WP7 + "/wp7_t0.5/" + M33 + "/outp_0004.pdb",
                    WP7 + "/wp7_t0.9/" + M33 + "/outp_0004.pdb", 0.0625)
        };
    }

    /**
     * The endpoint frame. Step 1 moves along -A (the opening direction), so step 2
     * must continue -A: the endpoint is the step-2 trajectory's NEGATIVE full-amplitude
     * frame, frame 1 (coefficient -amplitude), NOT frame 9 (+amplitude, which would
     * reverse). Round 24.1d fixed this from frame 9.
     */
    static final int ENDPOINT_FRAME = 1;
    /** The known offline refit gate of the null control's OPEN target frame. */
    static final double NULL_TARGET_GATE = 1.4317;
    /**
     * Tolerance for the null control's IN-APP gate reproduction (round 24.1c,
     * Pierre's call). The in-app all-atom estimator must land within this of the
     * published open gate. Open (1.4317) vs the closed clamp (~0) differ by ~1.43 A,
     * so this still discriminates direction by ~28x while pinning reproduction of the
     * published value to ~3.5%.
     */
    static final double NULL_GATE_TOL = 0.05;

    private SignScanChainBatch() {
    }

    /**
     * The null control's numeric gate test: the in-app estimator's peak gate radius
     * must reproduce the open target within tolerance. NaN (no clean in-window peak,
     * or a closed gate) fails. Pure arithmetic, so it is unit-tested; the gate VALUE
     * itself is produced in-app against the live tunnel and proven at runtime.
     */
    static boolean gateReproducesTarget(double gateRadius, double target, double tol) {
        return !Double.isNaN(gateRadius) && Math.abs(gateRadius - target) <= tol;
    }

    /**
     * The gate's reference snapshot id, resolved the way the gate-scan batch does
     * (round 24.1c). Delegates entirely to the controller, which owns the rule
     * (single-snapshot tunnels take their own id, swept ones the validated midpoint);
     * returns -1 when none can be resolved. Replicated here rather than shared so this
     * batch stays independently revertible from {@code SignScanBatch}.
     */
    static int resolveGateRefSnapshotId(NMAController controller, Tunnel tunnel) {
        OptionalInt fromMap = controller.getActiveInitialTunnelSnapshotIdByTunnelOptional(tunnel);
        if (fromMap.isPresent()) {
            return fromMap.getAsInt();
        }
        controller.setActiveInitialTunnelSnapshotId(tunnel);
        OptionalInt resolved = controller.getActiveInitialTunnelSnapshotIdByTunnelOptional(tunnel);
        return resolved.isPresent() ? resolved.getAsInt() : -1;
    }

    /**
     * The null control's gate PASS test, extracted so the discriminator is decidable
     * and unit-tested (round 25 B3/B4). It holds iff the estimator found a clean
     * in-window peak whose radius reproduces the open target within tolerance. A
     * wrong-direction run lands on the closed frame (gate ~0) -> no clean in-window
     * peak -> {@link AllAtomGateEstimator.Result#none()} -> false; the round-25
     * corruption value 1.2005 is 0.23 A off target -> false. Only the true open
     * extreme (~1.4317) passes.
     */
    static boolean nullGateOk(AllAtomGateEstimator.Result gr, double target, double tol) {
        return gr != null && gr.cleanInWindow
                && gateReproducesTarget(gr.gateRadius, target, tol);
    }

    /**
     * Round 25 B2: log every one of the null control's forward frames -- key,
     * coefficient, rmsdCA, gate radius, constraint atom, in-window and gate-clean
     * flags -- then what selectPeak chose and why. Round 25 could not confirm the
     * mechanism because nothing was logged; a re-run now can, and a future
     * mis-selection can never be silent.
     */
    static void logNullGateFrames(Chain c, List<AllAtomGateEstimator.FrameValue> frames,
            AllAtomGateEstimator.Result gr) {
        List<AllAtomGateEstimator.FrameValue> sorted = new ArrayList<>(frames);
        sorted.sort((a, b) -> Integer.compare(a.frameIndex, b.frameIndex));
        for (AllAtomGateEstimator.FrameValue f : sorted) {
            LOG.info(String.format(Locale.US, "WP_C4CHAIN_NULLFRAME name=%s key=%d"
                    + " coeff=%+.4f rmsdCA=%.4f gate=%.4f atom=%s inWindow=%b clean=%b",
                    c.name, f.frameIndex, f.coeff, f.rmsdCA, f.gateRadius,
                    f.constraintAtom == null ? "none" : f.constraintAtom,
                    f.inWindow, f.gateRadius > 0.0));
        }
        if (gr != null && gr.cleanInWindow) {
            LOG.info(String.format(Locale.US, "WP_C4CHAIN_NULLPEAK name=%s selected"
                    + " coeff=%+.4f gate=%.4f atom=%s opening=%+.1f%% (criterion: largest"
                    + " gate radius among in-window gate-clean frames)", c.name,
                    gr.peakCoeff, gr.gateRadius,
                    gr.constraintAtom == null ? "none" : gr.constraintAtom, gr.openingPct));
        } else {
            LOG.info("WP_C4CHAIN_NULLPEAK name=" + c.name + " selected NONE (no in-window"
                    + " gate-clean frame -- where a wrong-direction/closed run lands)");
        }
    }

    // ------------------------------------------------------------ decidable logic

    /** Step-2 amplitude for a given K: target / K, or null when K is unusable. */
    static Float stepAmplitude(Chain c, double k) {
        if (k <= 0 || Double.isNaN(k) || Double.isInfinite(k)) {
            return null;
        }
        double target = (c.targetStep == null) ? 1.0 : c.targetStep;
        return (float) (target / k);
    }

    /** The amplitude and the rule that produced it. */
    static final class AmpChoice {

        final Float amp;
        final String rule;

        AmpChoice(Float amp, String rule) {
            this.amp = amp;
            this.rule = rule;
        }
    }

    /**
     * B2a/B3. Null control uses the reference K by design. Comparisons use the
     * DEFORMED K; if it is unusable, they FALL BACK to the reference amplitude for
     * that step size rather than skipping the comparison — round 21 correction (b)
     * measures the endpoint's actual cumulative Ca RMSD anyway, so the step need not
     * hit its nominal size, only be known. A comparison on the fallback is usable; a
     * comparison not run is not. The rule is recorded so the manifest says which was
     * used.
     */
    static AmpChoice resolveAmplitude(Chain c, double kDeformed, double kRef) {
        if (c.targetStep == null) {
            Float a = stepAmplitude(c, kRef);
            return new AmpChoice(a, a == null ? "reference-K-by-design(unusable)"
                    : "reference-K-by-design");
        }
        Float a = stepAmplitude(c, kDeformed);
        if (a != null) {
            return new AmpChoice(a, "deformed-K");
        }
        Float fb = stepAmplitude(c, kRef);
        return new AmpChoice(fb, fb == null ? "unusable" : "reference-K-fallback");
    }

    /** Folder name over the matched modes, ascending, with the step-2 signs. It will
     * NOT equal the original combination string, since the matched numbers differ. */
    static String folderName(List<ModeMatcher.Matched> ascending) {
        StringBuilder sb = new StringBuilder("comb");
        for (ModeMatcher.Matched m : ascending) {
            sb.append("_").append(m.step2Sign > 0 ? "p" : "m").append(m.candidateModeNumber);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------ preflight

    static String preflight() {
        String base = SignScanVerificationBatch.preflight();
        if (base != null) {
            return base;
        }
        if (!new File(PROD_PDB).isFile()) {
            return "Production PDB not found at " + PROD_PDB;
        }
        for (Chain c : chains()) {
            if (c.step1Frame != null && !new File(c.step1Frame).isFile()) {
                return "Missing step-1 frame for chain " + c.name + ": " + c.step1Frame;
            }
            if (!new File(c.oneStepEndpoint).isFile()) {
                return "Missing one-step endpoint for chain " + c.name + ": " + c.oneStepEndpoint;
            }
        }
        return null;
    }

    static String describeDirectoryRefusal(File parent) {
        if (parent == null) {
            return "No parent directory was given.";
        }
        if (parent.exists() && !parent.isDirectory()) {
            return parent.getAbsolutePath() + " exists and is not a directory.";
        }
        List<String> blocked = new ArrayList<>();
        for (Chain c : chains()) {
            File d = new File(parent, c.name);
            if (d.isDirectory()) {
                String[] kids = d.list();
                if (kids != null && kids.length > 0) {
                    blocked.add(c.name + " (holds " + kids.length + " entries)");
                }
            } else if (d.exists()) {
                blocked.add(c.name + " (exists and is not a directory)");
            }
        }
        return blocked.isEmpty() ? null
                : "Refusing to overwrite. Non-empty under " + parent.getAbsolutePath()
                + ": " + String.join(", ", blocked);
    }

    static List<String> chainNames() {
        List<String> out = new ArrayList<>();
        for (Chain c : chains()) {
            out.add(c.name);
        }
        return out;
    }

    // ------------------------------------------------------------ the driver

    public static void submit(final File parent) {
        SignScanBatch.postToWorker(new Runnable() {
            @Override
            public void run() {
                try {
                    runChains(parent);
                } catch (Exception ex) {
                    LOG.log(Level.SEVERE, "WP_C4CHAIN aborted", ex);
                }
            }
        });
    }

    static void runChains(File parent) throws Exception {
        LOG.info("WP_C4CHAIN_BEGIN parent=" + parent.getAbsolutePath()
                + " chains=" + chains().length
                + " (1 null control, 8 comparisons, 2 additivity controls)");

        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        LoaderController loader = Lookup.getDefault().lookup(LoaderController.class);
        if (controller == null || structureController == null || loader == null) {
            LOG.severe("WP_C4CHAIN_HALT controllers unavailable");
            return;
        }

        // Reference: the active production structure and its modes, captured once.
        Structure refStruct = controller.getSelectedStructure();
        Optional<NMAResult> refRes = controller.getLatestCompletedNMAResultByStructure(refStruct);
        if (refStruct == null || !refRes.isPresent()) {
            LOG.severe("WP_C4CHAIN_HALT no active structure / NMA result to use as reference");
            return;
        }
        List<NMA> refModes = refRes.get().getNMAs().getNMAList();

        // Round 24.1c: the null control now asserts the gate NUMERICALLY in-app, so a
        // tunnel is required. It comes from the reference (production) structure; the
        // freshly loaded null structure shares its PDB coordinates (the loader does no
        // re-centering), so the tunnel's frozen sphere geometry is coordinate-compatible
        // with the null's swept frames. If no tunnel/gate can be established, HALT before
        // running anything: the null cannot certify the machinery without it (Pierre's
        // call). The comparisons A/B stay tunnel-free -- their gate work is the 24.4
        // offline refit, per the round 19/21 decision.
        Tunnel refTunnel = controller.getActiveTunnelByStruct(refStruct);
        if (refTunnel == null) {
            LOG.severe("WP_C4CHAIN_HALT no active tunnel on the reference structure;"
                    + " the null control's in-app gate assertion (round 24.1c) cannot be"
                    + " made. Load the manuscript tunnel on the production structure and"
                    + " re-run. No chains were run.");
            writeManifest(new File(parent, "wp_c4chain_manifest.json"), parent, false,
                    new ArrayList<>());
            return;
        }
        int refSnapshotId = resolveGateRefSnapshotId(controller, refTunnel);
        float[] gate = controller.resolveGateIndexAndBaseRadius(refTunnel, refSnapshotId);
        if (gate == null || refSnapshotId < 0) {
            LOG.severe("WP_C4CHAIN_HALT the gate could not be established on tunnel "
                    + refTunnel.getName() + " (refSnapshotId=" + refSnapshotId + "); the"
                    + " null control's in-app gate assertion cannot be made. No chains"
                    + " were run.");
            writeManifest(new File(parent, "wp_c4chain_manifest.json"), parent, false,
                    new ArrayList<>());
            return;
        }
        final int gateIndex = (int) gate[0];
        final double refBaseR = gate[1];
        LOG.info(String.format(Locale.US, "WP_C4CHAIN_GATE tunnel=%s refSnapshotId=%d"
                + " gateIndex=%d refBaseR=%.4f (null-control in-app gate target=%.4f"
                + " tol=%.2f)", refTunnel.getName(), refSnapshotId, gateIndex, refBaseR,
                NULL_TARGET_GATE, NULL_GATE_TOL));

        // The C4 orchestration proper (load / recompute / match / build / sweep /
        // export / measure) is driven per chain by driveChain(); it is validated at
        // runtime by the null control, which must reproduce a known one-step frame
        // AND reproduce the open gate radius in-app.
        boolean nullOk = false;
        List<String> entries = new ArrayList<>();
        for (int i = 0; i < chains().length; i++) {
            Chain c = chains()[i];
            File dir = new File(parent, c.name);
            if (!dir.isDirectory() && !dir.mkdirs()) {
                LOG.severe("WP_C4CHAIN_HALT cannot create " + dir.getAbsolutePath());
                break;
            }
            LOG.info("WP_C4CHAIN_RUN_BEGIN " + (i + 1) + "/" + chains().length
                    + " name=" + c.name + " combo=" + c.comboTag
                    + " step=" + (c.targetStep == null ? "null-control(target 1.00)"
                            : String.format(Locale.US, "%.2f", c.targetStep))
                    + " dir=" + dir.getAbsolutePath());

            ChainOutcome oc = c.additivity
                    ? driveAdditivityChain(controller, structureController, loader,
                            refStruct, refModes, c, dir)
                    : driveChain(controller, structureController, loader,
                            refStruct, refModes, c, dir, refTunnel, gateIndex, refBaseR);
            entries.add(oc.manifestEntry());
            LOG.info("WP_C4CHAIN_RUN_END " + (i + 1) + "/" + chains().length
                    + " name=" + c.name + " ok=" + oc.ok
                    + " endpointRmsd=" + String.format(Locale.US, "%.4f", oc.endpointRmsd)
                    + (oc.note == null ? "" : " note=" + oc.note));

            if (c.targetStep == null) {           // the null control
                nullOk = oc.ok && oc.nullReproduced;
                if (!nullOk) {
                    LOG.severe("WP_C4CHAIN_HALT null control did not reproduce the known"
                            + " one-step frame (" + oc.note + "). The chain machinery is"
                            + " not trustworthy; the remaining chains were NOT run.");
                    break;
                }
            } else if (!oc.ok) {
                LOG.warning("WP_C4CHAIN chain " + c.name + " did not complete: " + oc.note
                        + " (continuing; each comparison stands alone)");
            }
        }

        writeManifest(new File(parent, "wp_c4chain_manifest.json"), parent, nullOk, entries);
        LOG.info("WP_C4CHAIN_END nullControlPassed=" + nullOk
                + " manifest=" + new File(parent, "wp_c4chain_manifest.json").getAbsolutePath());
    }

    /** Per-chain outcome carried to the manifest. Fields filled by driveChain. */
    static final class ChainOutcome {

        String name;
        boolean ok;
        boolean nullReproduced;
        double endpointRmsd = Double.NaN;
        String note;
        String detail = "";     // manifest JSON body assembled by driveChain

        String manifestEntry() {
            return "    {\"chain\": " + SignScanVerificationBatch.json(name)
                    + ", \"ok\": " + ok
                    + ", \"endpoint_ca_rmsd\": "
                    + (Double.isNaN(endpointRmsd) ? "null"
                            : String.format(Locale.US, "%.6f", endpointRmsd))
                    + (detail.isEmpty() ? "" : ", " + detail)
                    + (note == null ? "" : ", \"note\": " + SignScanVerificationBatch.json(note))
                    + "}";
        }
    }

    /**
     * Run a disposal action, swallowing ANY throwable so it cannot propagate to the
     * chain's outcome ({@code oc.ok}/{@code oc.note}). Returns the swallowed throwable,
     * or null on success. No logging side effect, so it is a pure decidable unit
     * (round 29.1e); the caller logs.
     */
    static Throwable disposeSafely(Runnable disposal) {
        try {
            disposal.run();
            return null;
        } catch (Throwable t) {
            return t;
        }
    }

    /**
     * Dispose the per-chain loaded structure ON THE EDT (round 29.1 threading fix).
     * {@code StructureController.removeStructure} is synchronous and fires listeners
     * that require the event thread; calling it on the RP worker threw "This must
     * happen in the event thread!" and, non-deterministically, a GUI reindex
     * ArrayIndexOutOfBounds that was recorded as a chain "exception:" note (round 28.3
     * Phase A). Marshal with {@code invokeAndWait} so the listeners run on the EDT, and
     * isolate any failure via {@link #disposeSafely} so it can never reach the outcome.
     *
     * <p>No deadlock: the chain runs on the single-throughput RP worker, never the EDT,
     * and nothing in the removal path waits on or re-enters that worker, so the EDT is
     * always free to run the marshalled task.</p>
     */
    static void disposeStructureOnEdt(StructureController sc, Structure s, String chainName) {
        Throwable t = disposeSafely(() -> {
            if (javax.swing.SwingUtilities.isEventDispatchThread()) {
                sc.removeStructure(s);
                return;
            }
            try {
                javax.swing.SwingUtilities.invokeAndWait(() -> sc.removeStructure(s));
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            } catch (java.lang.reflect.InvocationTargetException ite) {
                throw new RuntimeException(ite.getCause() != null ? ite.getCause() : ite);
            }
        });
        if (t != null) {
            LOG.log(Level.WARNING, "WP_C4CHAIN disposal for " + chainName
                    + " was isolated on the EDT (no effect on the chain outcome)", t);
        }
    }

    /**
     * Drive one chain. IMPLEMENTATION NOTE: this method sequences the platform loader,
     * NMA recompute, matcher, combination build, single-combination sweep, export and
     * the endpoint RMSD. Those primitives were each confirmed reachable off the EDT in
     * round 21 Phase A, but this combination has not run before; correctness is
     * established by the null control at runtime. Kept as one method so the sequence is
     * readable and separately revertible from the matcher (B1) and the plan (above).
     */
    static ChainOutcome driveChain(NMAController controller,
            StructureController structureController, LoaderController loader,
            Structure refStruct, List<NMA> refModes, Chain c, File dir,
            Tunnel refTunnel, int gateIndex, double refBaseR) {
        ChainOutcome oc = new ChainOutcome();
        oc.name = c.name;
        try {
            String toLoad = (c.step1Frame == null) ? PROD_PDB : c.step1Frame;
            List<Structure> loaded = loader.loadStructure(new File(toLoad),
                    StructureFileFormat.PDB).get();
            if (loaded == null || loaded.isEmpty()) {
                oc.note = "load returned no structure for " + toLoad;
                return oc;
            }
            Structure s = loaded.get(0);
            try {
                controller.computeNormalModesAsync(s, null).get();
                Optional<NMAResult> res = controller.getLatestCompletedNMAResultByStructure(s);
                if (!res.isPresent()) {
                    oc.note = "no NMA result after compute on " + s.getName();
                    return oc;
                }
                List<NMA> defModes = res.get().getNMAs().getNMAList();

                // Build residue-aligned arrays for the matcher.
                double[][][] ref6 = alignedSelected(refModes, MODES);
                int[] window = windowNumbers(defModes.size());
                double[][][] cand = alignedSelected(defModes, window);
                ModeMatcher.Result m = ModeMatcher.match(ref6, c.signs, cand, window);

                // ascending by matched mode number
                List<ModeMatcher.Matched> asc = new ArrayList<>(m.matched);
                asc.sort((a, b) -> Integer.compare(a.candidateModeNumber, b.candidateModeNumber));

                // build the combination on the loaded structure in ascending order
                LinkedHashSet<NMA> set = new LinkedHashSet<>();
                List<Float> phases = new ArrayList<>();
                for (ModeMatcher.Matched mm : asc) {
                    set.add(defModes.get(numberToIndex(defModes, mm.candidateModeNumber)));
                    phases.add((float) mm.step2Sign);
                }
                NMACombination comb = new NMACombination(9001, s, set, null);
                comb.setPhases(phases);
                controller.setActiveCombinationByStruct(s, comb, false, false);

                // amplitude. B1 (round 22): the matched modes are RAW on a freshly
                // computed structure -- getVibrationalAtomMap() is empty and has no
                // lazy conversion, so predictedKFromCalphas returns null (used==0).
                // Convert them first, via the existing ensureVibrationalFormat.
                List<NMA> orderedModes = new ArrayList<>(set);
                List<Float> signList = new ArrayList<>();
                for (ModeMatcher.Matched mm : asc) {
                    signList.add((float) mm.step2Sign);
                }
                controller.ensureModesVibrational(orderedModes, res.get().getNMAs());
                List<Atom> calphas = controller.getCalphaAtomsForPredictedK(s);
                double[] kPair = NMAController.predictedKFromCalphas(orderedModes, signList, calphas);
                double kDef = (kPair == null) ? Double.NaN : kPair[0];
                int vibCount = 0;
                for (NMA nm : orderedModes) {
                    if (nm.getVibrationalAtomMap() != null && !nm.getVibrationalAtomMap().isEmpty()) {
                        vibCount++;
                    }
                }
                double refKval = refK(refModes, c);
                AmpChoice ac = resolveAmplitude(c, kDef, refKval);
                // Endpoint coefficient is NEGATIVE: frame 1 = -amplitude, continuing
                // step 1's -A opening direction (round 24.1d/e).
                float endpointCoeff = (ac.amp == null) ? Float.NaN : -ac.amp;
                LOG.info("WP_C4CHAIN_K name=" + c.name
                        + " kDeformed=" + (Double.isNaN(kDef) ? "NaN"
                                : String.format(Locale.US, "%.8g", kDef))
                        + " calphaCount=" + (calphas == null ? 0 : calphas.size())
                        + " modesVibrational=" + vibCount + "/" + orderedModes.size()
                        + " amplitudeRule=" + ac.rule
                        + " amplitude=" + (ac.amp == null ? "null"
                                : String.format(Locale.US, "%.8g", ac.amp))
                        + " endpointCoeff=" + (Float.isNaN(endpointCoeff) ? "null"
                                : String.format(Locale.US, "%+.8g", endpointCoeff))
                        + " (frame " + ENDPOINT_FRAME + ", -A opening direction)");

                // B2: record the matcher output NOW, before any later failure can
                // drop it. The 6x6 overlap is a measurement in its own right.
                oc.detail = chainDetail(c, m, asc, kDef,
                        ac.amp == null ? Float.NaN : ac.amp, ac.rule, endpointCoeff);

                if (ac.amp == null) {
                    oc.note = "unusable K and no reference fallback for " + c.name
                            + " (kDeformed=" + kDef + " refK=" + refKval + ")";
                    return oc;   // detail preserved above
                }
                Float amp = ac.amp;

                // trajectory + sweep, single combination, no tunnel
                List<com.caversoft.structure.primary.Chain> chainList
                        = controller.getActiveChainListByStruct(s);
                if (chainList == null || chainList.isEmpty()) {
                    chainList = s.getChains();     // single-chain fallback (4TPO)
                }
                ModeTrajectory traj = new ModeTrajectory.Builder(s, null)
                        .chains(chainList).amplitude(amp).build();
                traj.setConformerAmplitude(amp);
                cz.caver.nma.util.EDTStructureModifier.TrajectoryModificationResult r
                        = traj.compTrajectoryUnified(comb.getNmaSet(), null);
                if (r == null) {
                    oc.note = "compTrajectoryUnified returned null";
                    return oc;
                }

                // Round 25 FIX: the null control's in-app gate estimate MUST run on the
                // PRE-APPLY reference. compTrajectoryUnified computed its frames against
                // s.getPosition(activeInitial) (ModeTrajectory ~:1405); the apply below
                // rewrites s's snapshots into a different coordinate frame, so a reference
                // captured after it no longer matches the frames (Phase A: the post-apply
                // 1.2005/PHE68:CA matched NO correct-reference frame). Capture the reference
                // and run estimate HERE, before the apply, with the SAME accessor the frame
                // computation used, so reference and frames share one coordinate frame.
                // Comparisons A/B are tunnel-free and do no estimation (nullGate stays null).
                AllAtomGateEstimator.Result nullGate = null;
                if (c.targetStep == null) {
                    Map<Atom, Vector3f> nullRefAllAtom
                            = AllAtomGateEstimator.buildAllAtomReference(s,
                                    controller.getActiveInitialStructureSnapshotIdByStruct(s),
                                    controller);
                    List<AllAtomGateEstimator.FrameValue> perFrame = new ArrayList<>();
                    nullGate = AllAtomGateEstimator.estimate(
                            controller, refTunnel, nullRefAllAtom,
                            traj.getCurrSnapMapBySnapId(),
                            AllAtomGateEstimator.coefficientsByFrameIndex(
                                    amp, traj.getTrajRangeNegPos()),
                            gateIndex, refBaseR, null, perFrame);
                    logNullGateFrames(c, perFrame, nullGate);
                }

                cz.caver.nma.util.EDTStructureModifier
                        .applyTrajectoryModifications(s, r).get();
                int written = SignScanBatch.exportSnapshots(s, dir);

                // endpoint = frame 1 (-amplitude), continuing step 1's -A opening.
                File endpointPdb = new File(dir,
                        s.toString() + String.format("_%04d.pdb", ENDPOINT_FRAME));
                double rmsd = endpointRmsdFromReference(controller, refStruct, endpointPdb);
                oc.endpointRmsd = rmsd;

                // null control: reproduce the known OPEN one-step frame AND reproduce
                // the open gate radius NUMERICALLY in-app (round 24.1c). The ULP-match
                // certifies the endpoint geometry is the open target frame; the in-app
                // all-atom estimator (run ABOVE, on the pre-apply reference) certifies
                // that geometry actually OPENS the gate to ~1.4317. Both must hold: a
                // wrong-direction run lands on the closed frame (gate ~0) -> no clean
                // in-window peak -> gateOk false. This is the check round 23 lacked and
                // round 25 corrected to the pre-apply reference.
                if (c.targetStep == null) {
                    double d = maxPerAtom(endpointPdb, new File(c.oneStepEndpoint));
                    boolean ulpOk = d <= 0.0015;   // one %8.3f ULP
                    boolean gateOk = nullGateOk(nullGate, NULL_TARGET_GATE, NULL_GATE_TOL);
                    boolean clean = nullGate != null && nullGate.cleanInWindow;

                    oc.nullReproduced = ulpOk && gateOk;
                    oc.note = "nullMaxPerAtom=" + String.format(Locale.US, "%.4f", d)
                            + " ulpMatch=" + ulpOk
                            + " nullGateRadius=" + (clean
                                    ? String.format(Locale.US, "%.4f", nullGate.gateRadius) : "none")
                            + " nullOpeningPct=" + (clean
                                    ? String.format(Locale.US, "%+.1f", nullGate.openingPct) : "none")
                            + " nullGatePeakCoeff=" + (clean
                                    ? String.format(Locale.US, "%+.4f", nullGate.peakCoeff) : "none")
                            + " nullGateAtom=" + (nullGate == null || nullGate.constraintAtom == null
                                    ? "none" : nullGate.constraintAtom)
                            + " targetOpenFrameGate=" + NULL_TARGET_GATE + " tol=" + NULL_GATE_TOL
                            + " gateReproduced=" + gateOk
                            + " (openness certified in-app on the PRE-APPLY reference)";
                }
                oc.ok = written > 0;
                // detail already recorded above (B2); no need to recompute.
            } finally {
                disposeStructureOnEdt(structureController, s, c.name);
            }
        } catch (Exception ex) {
            oc.note = "exception: " + ex;
            LOG.log(Level.WARNING, "WP_C4CHAIN chain " + c.name + " failed", ex);
        }
        return oc;
    }

    /**
     * Round 27 additivity control. Loads the step-1 frame and recomputes NMA (for the
     * structure/mass linkage only), then TRANSFERS the six production reference modes
     * onto the loaded structure by residue, regenerates their vibrational maps, and
     * RUNS AN IDENTITY STOP-GATE (the round-20 matcher: transferred vs production must
     * be the identity) before sweeping. Step two then sweeps the FIXED production basis
     * at the fixed A_0.5 amplitude (NOT a deformed-K re-target), so two half-steps must
     * reproduce the one-step 1.00 A endpoint to the ULP floor if the machinery is sound.
     * Tunnel-free; no in-app gate estimate (only the null control needs one). Kept
     * separate from driveChain so the existing five chains are untouched.
     */
    static ChainOutcome driveAdditivityChain(NMAController controller,
            StructureController structureController, LoaderController loader,
            Structure refStruct, List<NMA> refModes, Chain c, File dir) {
        ChainOutcome oc = new ChainOutcome();
        oc.name = c.name;
        try {
            List<Structure> loaded = loader.loadStructure(new File(c.step1Frame),
                    StructureFileFormat.PDB).get();
            if (loaded == null || loaded.isEmpty()) {
                oc.note = "load returned no structure for " + c.step1Frame;
                return oc;
            }
            Structure s = loaded.get(0);
            try {
                controller.computeNormalModesAsync(s, null).get();
                Optional<NMAResult> res = controller.getLatestCompletedNMAResultByStructure(s);
                if (!res.isPresent()) {
                    oc.note = "no NMA result after compute on " + s.getName();
                    return oc;
                }
                List<NMA> defModes = res.get().getNMAs().getNMAList();

                // 27.2c second reading: the matcher's view of the DEFORMED modes at
                // 0.50 A, captured BEFORE the transfer (independent of the A comparisons).
                double[][][] ref6 = alignedSelected(refModes, MODES);
                int[] window = windowNumbers(defModes.size());
                double[][][] candDef = alignedSelected(defModes, window);
                ModeMatcher.Result deformedReading = ModeMatcher.match(ref6, c.signs, candDef, window);

                // TRANSFER the six production modes onto the loaded structure by residue,
                // then force vibrational regeneration from the overwritten raw map.
                List<NMA> transferred = new ArrayList<>();
                for (int k = 0; k < MODES.length; k++) {
                    NMA target = defModes.get(numberToIndex(defModes, MODES[k]));
                    NMA source = refModes.get(numberToIndex(refModes, MODES[k]));
                    copyModeByResidue(source, target);
                    target.setIsVibrational(Boolean.FALSE);   // force regen from new raw map
                    transferred.add(target);
                }
                controller.ensureModesVibrational(transferred, res.get().getNMAs());

                // STOP GATE (round 27): transferred modes vs production must be the
                // identity — six diagonal cosines ~1, off-diagonals ~0 — or the transfer
                // is unfaithful and we HALT before the sweep (red-then-green).
                double[][][] trans6 = alignedSelected(defModes, MODES);
                double[][] idCos = crossCosines(ref6, trans6);
                boolean identityOk = isIdentityOverlap(idCos, IDENTITY_DIAG_TOL, IDENTITY_OFF_TOL);
                float amp = c.fixedAmplitude;
                float endpointCoeff = -amp;   // frame 1, -A opening, fixed basis
                oc.detail = additivityDetail(c, deformedReading, idCos, identityOk,
                        amp, endpointCoeff);
                LOG.info("WP_C4CHAIN_ADD_IDENTITY name=" + c.name
                        + " identityOk=" + identityOk
                        + " diag=" + diagString(idCos)
                        + " maxOff=" + String.format(Locale.US, "%.4f", maxOffDiagonal(idCos)));
                if (!identityOk) {
                    oc.note = "TRANSFER FAILED identity check (diag/off out of tol); no sweep run"
                            + " -- the additivity result is not interpretable until fixed";
                    return oc;   // detail preserved above
                }

                LinkedHashSet<NMA> set = new LinkedHashSet<>(transferred);
                List<Float> phases = new ArrayList<>();
                for (int k = 0; k < MODES.length; k++) {
                    phases.add((float) c.signs[k]);
                }
                NMACombination comb = new NMACombination(9002, s, set, null);
                comb.setPhases(phases);
                controller.setActiveCombinationByStruct(s, comb, false, false);

                LOG.info("WP_C4CHAIN_ADD_K name=" + c.name
                        + " amplitudeRule=fixed-step1-amplitude amplitude="
                        + String.format(Locale.US, "%.8g", amp)
                        + " endpointCoeff=" + String.format(Locale.US, "%+.8g", endpointCoeff)
                        + " (frame " + ENDPOINT_FRAME + ", -A opening, fixed production basis)");

                List<com.caversoft.structure.primary.Chain> chainList
                        = controller.getActiveChainListByStruct(s);
                if (chainList == null || chainList.isEmpty()) {
                    chainList = s.getChains();
                }
                ModeTrajectory traj = new ModeTrajectory.Builder(s, null)
                        .chains(chainList).amplitude(amp).build();
                traj.setConformerAmplitude(amp);
                cz.caver.nma.util.EDTStructureModifier.TrajectoryModificationResult r
                        = traj.compTrajectoryUnified(comb.getNmaSet(), null);
                if (r == null) {
                    oc.note = "compTrajectoryUnified returned null";
                    return oc;
                }
                cz.caver.nma.util.EDTStructureModifier
                        .applyTrajectoryModifications(s, r).get();
                int written = SignScanBatch.exportSnapshots(s, dir);
                File endpointPdb = new File(dir,
                        s.toString() + String.format("_%04d.pdb", ENDPOINT_FRAME));
                oc.endpointRmsd = endpointRmsdFromReference(controller, refStruct, endpointPdb);
                oc.ok = written > 0;
            } finally {
                disposeStructureOnEdt(structureController, s, c.name);
            }
        } catch (Exception ex) {
            oc.note = "exception: " + ex;
            LOG.log(Level.WARNING, "WP_C4CHAIN additivity chain " + c.name + " failed", ex);
        }
        return oc;
    }

    /**
     * Overwrite {@code target}'s Calpha mode field with {@code source}'s, keyed by
     * residue sequence number (robust to per-structure Calpha ordering). Writes the
     * vectors in place in target's modeAtomMap, which {@code rawModeToVibrational}
     * reads. The identity stop-gate verifies the result before it is trusted.
     */
    static void copyModeByResidue(NMA source, NMA target) {
        java.util.Map<Integer, javax.vecmath.Vector3f> bySeq = new java.util.HashMap<>();
        for (java.util.Map.Entry<Atom, javax.vecmath.Vector3f> e : source.getModeAtomMap().entrySet()) {
            if (e.getKey().getResidue() != null) {
                bySeq.put(e.getKey().getResidue().getSequenceNumber(), e.getValue());
            }
        }
        for (java.util.Map.Entry<Atom, javax.vecmath.Vector3f> e : target.getModeAtomMap().entrySet()) {
            if (e.getKey().getResidue() == null) {
                continue;
            }
            javax.vecmath.Vector3f src = bySeq.get(e.getKey().getResidue().getSequenceNumber());
            if (src != null) {
                e.getValue().set(src.x, src.y, src.z);
            }
        }
    }

    /** Cross cosines cos(a[i], b[j]) over residue-aligned (N,3) mode sets. */
    static double[][] crossCosines(double[][][] a, double[][][] b) {
        double[][] out = new double[a.length][b.length];
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < b.length; j++) {
                out[i][j] = ModeMatcher.overlapPair(a[i], b[j])[1];
            }
        }
        return out;
    }

    /**
     * True iff {@code cross} is the identity within tolerance: every diagonal
     * |cosine| within diagTol of 1, every off-diagonal |cosine| within offTol of 0.
     * DECIDABLE and unit-tested — the round-27 transfer stop-gate.
     */
    static boolean isIdentityOverlap(double[][] cross, double diagTol, double offTol) {
        if (cross == null || cross.length == 0 || cross.length != cross[0].length) {
            return false;
        }
        for (int i = 0; i < cross.length; i++) {
            for (int j = 0; j < cross.length; j++) {
                double v = cross[i][j];
                if (Double.isNaN(v)) {
                    return false;
                }
                if (i == j) {
                    if (Math.abs(Math.abs(v) - 1.0) > diagTol) {
                        return false;
                    }
                } else if (Math.abs(v) > offTol) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The six diagonal cosines of the identity check, for the log. */
    static String diagString(double[][] cross) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < cross.length; i++) {
            sb.append(String.format(Locale.US, "%.4f", cross[i][i]));
            if (i + 1 < cross.length) {
                sb.append(", ");
            }
        }
        return sb.append("]").toString();
    }

    /** Largest off-diagonal |cosine| of the identity check. */
    static double maxOffDiagonal(double[][] cross) {
        double m = 0;
        for (int i = 0; i < cross.length; i++) {
            for (int j = 0; j < cross.length; j++) {
                if (i != j) {
                    m = Math.max(m, Math.abs(cross[i][j]));
                }
            }
        }
        return m;
    }

    /** Manifest body for an additivity chain: the fixed-amplitude rule, the signed
     * endpoint coefficient, the identity-assignment flag and its stop-gate result, and
     * the deformed-mode matcher reading (27.2c second reading of 0.50 A reorganization). */
    static String additivityDetail(Chain c, ModeMatcher.Result deformedReading,
            double[][] idCos, boolean identityOk, float amp, float endpointCoeff) {
        StringBuilder sb = new StringBuilder();
        sb.append("\"combo\": ").append(SignScanVerificationBatch.json(c.comboTag));
        sb.append(", \"assignment\": \"identity\"");   // 27.2b: not a matched comparison
        sb.append(", \"amplitude_rule\": \"fixed-step1-amplitude\"");
        sb.append(", \"amplitude\": ").append(String.format(Locale.US, "%.8g", amp));
        sb.append(", \"endpoint_coeff\": ")
                .append(String.format(Locale.US, "%+.8g", endpointCoeff));
        sb.append(", \"transfer_identity_ok\": ").append(identityOk);
        sb.append(", \"transfer_diag_cosines\": ").append(diagString(idCos));
        sb.append(", \"transfer_max_offdiag\": ")
                .append(String.format(Locale.US, "%.4f", maxOffDiagonal(idCos)));
        // 27.2c: what the matcher WOULD have said about the recomputed modes at 0.50 A.
        sb.append(", \"deformed_reading_min_abs_cosine\": ")
                .append(String.format(Locale.US, "%.4f", deformedReading.minAbsCosine));
        sb.append(", \"deformed_reading_max_offtarget\": ")
                .append(String.format(Locale.US, "%.4f", deformedReading.maxOffTargetAbsCosine));
        sb.append(", \"deformed_reading\": [");
        for (int i = 0; i < deformedReading.matched.size(); i++) {
            ModeMatcher.Matched mm = deformedReading.matched.get(i);
            sb.append("{\"orig\": ").append(MODES[i])
                    .append(", \"new\": ").append(mm.candidateModeNumber)
                    .append(", \"signed_cos\": ")
                    .append(String.format(Locale.US, "%.4f", mm.signedCosine))
                    .append("}");
            if (i + 1 < deformedReading.matched.size()) {
                sb.append(", ");
            }
        }
        sb.append("]");
        return sb.toString();
    }

    // ---- helpers whose bodies read structure geometry; kept small and named

    /**
     * The display numbers of the candidate modes: {@link #CAND_LO} to the last
     * mode.
     *
     * @param nModes the number of modes of the recomputed spectrum, the six
     * trivial ones included, which is also the display number of its last mode
     */
    static int[] windowNumbers(int nModes) {
        int[] w = new int[nModes - CAND_LO + 1];
        for (int i = 0; i < w.length; i++) {
            w[i] = CAND_LO + i;
        }
        return w;
    }

    static int numberToIndex(List<NMA> modes, int displayNumber) {
        for (int i = 0; i < modes.size(); i++) {
            if (modes.get(i).getNumber() + 1 == displayNumber) {
                return i;
            }
        }
        return -1;
    }

    /** Residue-aligned (N,3) arrays for the given display mode numbers. */
    static double[][][] alignedSelected(List<NMA> modes, int[] displayNumbers) {
        double[][][] out = new double[displayNumbers.length][][];
        for (int k = 0; k < displayNumbers.length; k++) {
            int idx = numberToIndex(modes, displayNumbers[k]);
            NMA nm = modes.get(idx);
            List<java.util.Map.Entry<Atom, javax.vecmath.Vector3f>> entries
                    = new ArrayList<>(nm.getModeAtomMap().entrySet());
            entries.sort((a, b) -> Integer.compare(
                    a.getKey().getResidue().getSequenceNumber(),
                    b.getKey().getResidue().getSequenceNumber()));
            double[][] v = new double[entries.size()][3];
            for (int a = 0; a < entries.size(); a++) {
                javax.vecmath.Vector3f vec = entries.get(a).getValue();
                v[a][0] = vec.x;
                v[a][1] = vec.y;
                v[a][2] = vec.z;
            }
            out[k] = v;
        }
        return out;
    }

    static double refK(List<NMA> refModes, Chain c) {
        List<NMA> six = new ArrayList<>();
        List<Float> signs = new ArrayList<>();
        for (int i = 0; i < MODES.length; i++) {
            six.add(refModes.get(numberToIndex(refModes, MODES[i])));
            signs.add((float) c.signs[i]);
        }
        double[] kp = NMAController.predictedKFromCalphas(six, signs,
                new ArrayList<>(six.get(0).getModeAtomMap().keySet()));
        return kp == null ? Double.NaN : kp[0];
    }

    static double endpointRmsdFromReference(NMAController controller, Structure refStruct,
            File endpointPdb) {
        // Reads the endpoint PDB's Calpha and compares to the reference structure's
        // snapshot-0 Calpha by residue. Returns Ca RMSD in Angstrom.
        try {
            java.util.Map<Integer, double[]> ref = new java.util.HashMap<>();
            for (Atom a : controller.getStructureAllAtoms(refStruct)) {
                if (a.getName() != null && a.getName().trim().equals("CA")) {
                    javax.vecmath.Vector3f p = a.getPosition(0);
                    ref.put(a.getResidue().getSequenceNumber(), new double[]{p.x, p.y, p.z});
                }
            }
            double s = 0;
            int n = 0;
            for (String ln : java.nio.file.Files.readAllLines(endpointPdb.toPath())) {
                if ((ln.startsWith("ATOM") || ln.startsWith("HETATM"))
                        && ln.substring(12, 16).trim().equals("CA")) {
                    int resnum = Integer.parseInt(ln.substring(22, 26).trim());
                    double x = Double.parseDouble(ln.substring(30, 38).trim());
                    double y = Double.parseDouble(ln.substring(38, 46).trim());
                    double z = Double.parseDouble(ln.substring(46, 54).trim());
                    double[] r = ref.get(resnum);
                    if (r != null) {
                        s += (x - r[0]) * (x - r[0]) + (y - r[1]) * (y - r[1])
                                + (z - r[2]) * (z - r[2]);
                        n++;
                    }
                }
            }
            return n == 0 ? Double.NaN : Math.sqrt(s / n);
        } catch (Exception ex) {
            return Double.NaN;
        }
    }

    static double maxPerAtom(File a, File b) {
        try {
            List<double[]> pa = readAtoms(a), pb = readAtoms(b);
            if (pa.size() != pb.size() || pa.isEmpty()) {
                return Double.NaN;
            }
            double mx = 0;
            for (int i = 0; i < pa.size(); i++) {
                double d = Math.sqrt(
                        (pa.get(i)[0] - pb.get(i)[0]) * (pa.get(i)[0] - pb.get(i)[0])
                        + (pa.get(i)[1] - pb.get(i)[1]) * (pa.get(i)[1] - pb.get(i)[1])
                        + (pa.get(i)[2] - pb.get(i)[2]) * (pa.get(i)[2] - pb.get(i)[2]));
                mx = Math.max(mx, d);
            }
            return mx;
        } catch (Exception ex) {
            return Double.NaN;
        }
    }

    private static List<double[]> readAtoms(File f) throws Exception {
        List<double[]> out = new ArrayList<>();
        for (String ln : java.nio.file.Files.readAllLines(f.toPath())) {
            if (ln.startsWith("ATOM") || ln.startsWith("HETATM")) {
                out.add(new double[]{
                    Double.parseDouble(ln.substring(30, 38).trim()),
                    Double.parseDouble(ln.substring(38, 46).trim()),
                    Double.parseDouble(ln.substring(46, 54).trim())});
            }
        }
        return out;
    }

    static String chainDetail(Chain c, ModeMatcher.Result m,
            List<ModeMatcher.Matched> asc, double kDef, float amp, String amplitudeRule,
            float endpointCoeff) {
        StringBuilder sb = new StringBuilder();
        sb.append("\"combo\": ").append(SignScanVerificationBatch.json(c.comboTag));
        sb.append(", \"k_deformed\": ")
                .append(Double.isNaN(kDef) ? "null" : String.format(Locale.US, "%.8g", kDef));
        sb.append(", \"amplitude\": ")
                .append(Float.isNaN(amp) ? "null" : String.format(Locale.US, "%.8g", amp));
        // Signed coefficient actually applied at the endpoint (frame 1 = -amplitude,
        // the opening direction). Round 24.1e: readable from the record, not inferred.
        sb.append(", \"endpoint_coeff\": ")
                .append(Float.isNaN(endpointCoeff) ? "null" : String.format(Locale.US, "%+.8g", endpointCoeff));
        sb.append(", \"amplitude_rule\": ").append(SignScanVerificationBatch.json(amplitudeRule));
        sb.append(", \"folder\": ").append(SignScanVerificationBatch.json(folderName(asc)));
        sb.append(", \"min_abs_cosine\": ")
                .append(String.format(Locale.US, "%.4f", m.minAbsCosine));
        sb.append(", \"max_offtarget_cosine\": ")
                .append(String.format(Locale.US, "%.4f", m.maxOffTargetAbsCosine));
        sb.append(", \"collision\": ").append(m.hasCollision());
        // matched, in original order (row i = MODES[i]), with the top-3 landscape.
        sb.append(", \"matched\": [");
        for (int i = 0; i < m.matched.size(); i++) {
            ModeMatcher.Matched mm = m.matched.get(i);
            sb.append("{\"orig\": ").append(MODES[i])
                    .append(", \"new\": ").append(mm.candidateModeNumber)
                    .append(", \"signed_cos\": ").append(String.format(Locale.US, "%.4f", mm.signedCosine))
                    .append(", \"step2_sign\": ").append(mm.step2Sign)
                    .append(", \"top3\": [");
            for (int t = 0; t < mm.topModeNumbers.length; t++) {
                sb.append("{\"mode\": ").append(mm.topModeNumbers[t])
                        .append(", \"cos\": ").append(String.format(Locale.US, "%.4f", mm.topCosines[t]))
                        .append("}");
                if (t + 1 < mm.topModeNumbers.length) {
                    sb.append(", ");
                }
            }
            sb.append("]}");
            if (i + 1 < m.matched.size()) {
                sb.append(", ");
            }
        }
        sb.append("]");
        // collisions, in full: contenders (original mode numbers), winner, runner-up.
        sb.append(", \"collisions\": [");
        for (int ci = 0; ci < m.collisions.size(); ci++) {
            ModeMatcher.Collision col = m.collisions.get(ci);
            sb.append("{\"candidate_mode\": ").append(col.candidateModeNumber)
                    .append(", \"contenders\": [");
            for (int t = 0; t < col.contenderRows.length; t++) {
                sb.append("{\"orig\": ").append(MODES[col.contenderRows[t]])
                        .append(", \"cos\": ").append(String.format(Locale.US, "%.4f", col.contenderCosines[t]))
                        .append("}");
                if (t + 1 < col.contenderRows.length) {
                    sb.append(", ");
                }
            }
            sb.append("], \"winner_orig\": ").append(MODES[col.winnerRow])
                    .append(", \"winner_cos\": ").append(String.format(Locale.US, "%.4f", col.winnerCosine))
                    .append(", \"runner_up_cos\": ").append(String.format(Locale.US, "%.4f", col.runnerUpCosine))
                    .append("}");
            if (ci + 1 < m.collisions.size()) {
                sb.append(", ");
            }
        }
        sb.append("]");
        return sb.toString();
    }

    static void writeManifest(File manifest, File parent, boolean nullOk, List<String> entries) {
        try (java.io.Writer w = new java.io.OutputStreamWriter(
                java.nio.file.Files.newOutputStream(manifest.toPath()),
                java.nio.charset.StandardCharsets.UTF_8)) {
            w.write("{\n");
            w.write("  \"_about\": " + SignScanVerificationBatch.json(
                    "WP-C4 iterated-path probe. Null control validates the app chain by"
                    + " reproducing a known one-step frame; comparisons A/B two-step vs"
                    + " one-step. Gate radius measured OFFLINE against the fixed"
                    + " production reference. Keys are (chain), not folder name.") + ",\n");
            w.write("  \"build\": " + SignScanVerificationBatch.json(cz.caver.nma.BuildInfo.line()) + ",\n");
            w.write("  \"parent\": " + SignScanVerificationBatch.json(parent.getAbsolutePath()) + ",\n");
            w.write("  \"null_control_passed\": " + nullOk + ",\n");
            w.write("  \"chains\": [\n");
            w.write(String.join(",\n", entries));
            w.write("\n  ]\n}\n");
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "WP_C4CHAIN manifest not written", ex);
        }
    }
}
